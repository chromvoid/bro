package assistant.mobile.core.today

import assistant.mobile.core.EventDomain
import assistant.mobile.core.EventInvalidation
import assistant.mobile.core.GeneratedStrings
import assistant.mobile.core.HttpOutcome
import assistant.mobile.core.NativeHttpClient
import assistant.mobile.core.NativeIdentity
import assistant.mobile.core.SessionLease
import assistant.mobile.core.SessionManager
import assistant.mobile.core.nativeError
import assistant.mobile.core.tasks.decodeTaskPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.time.TimeSource

/**
 * Read-only day dashboard. The app's existing account stream calls [invalidate]; this owner never
 * opens a stream or submits a write. Queries are independent, account-bound and scope-projected.
 */
class TodayController(
    private val scope: CoroutineScope,
    private val sessions: SessionManager,
    private val http: NativeHttpClient,
    private val clockMs: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val monotonicMs: () -> Long = monotonicMillisClock(),
    private val compute: CoroutineDispatcher,
) {
    val health = HealthController(sessions, http, compute, clockMs)
    private val mutableState = MutableStateFlow<TodayState?>(null)
    val state: StateFlow<TodayState?> = mutableState.asStateFlow()
    private val visible = MutableStateFlow<Set<TodayCard>?>(null)
    private val visibilityOwners = mutableMapOf<Any, Set<TodayCard>>()
    private var boundLease: SessionLease? = null
    // Main-confined. A read that straddles an invalidation must not consume that event.
    private class CardRead {
        val lock = Mutex()
        var version = 0L
        var loadedAt: Long? = null

        fun invalidate() {
            version++
            loadedAt = null
        }
    }
    private val reads = TodayCard.entries.associateWith { CardRead() }

    init {
        scope.launch {
            combine(sessions.leases, sessions.identity, visible) { lease, identity, active ->
                Triple(lease, identity, active)
            }.collectLatest { (lease, identity, active) ->
                bind(lease, identity)
                if (lease == null || identity == null || active == null) return@collectLatest
                coroutineScope {
                    // The clock must keep moving even when any independent GET is slow. Remember
                    // the observed day separately: a late response may already have rebound it.
                    var observedDay = state.value?.day
                    launch {
                        while (sessions.isCurrent(lease)) {
                            delay(60_000L - clockMs() % 60_000L)
                            bind(lease, sessions.identity.value)
                            val day = state.value?.day
                            if (day != observedDay) {
                                observedDay = day
                                launch { refresh(active) }
                            }
                        }
                    }
                    refresh(active)
                }
            }
        }
    }

    fun activate(visibilityOwner: Any = this, cards: Set<TodayCard> = TodayCard.entries.toSet()) {
        visibilityOwners[visibilityOwner] = cards
        visible.value = visibilityOwners.values.flatten().toSet()
    }

    fun deactivate(visibilityOwner: Any = this) {
        visibilityOwners.remove(visibilityOwner)
        visible.value = if (visibilityOwners.isEmpty()) null else visibilityOwners.values.flatten().toSet()
    }

    suspend fun refresh() = refresh(visible.value.orEmpty(), force = true)

    /** Invalidations only reread the domains named by the shared SSE owner. */
    suspend fun invalidate(invalidation: EventInvalidation) {
        health.invalidate(invalidation)
        val cards = when (invalidation) {
            EventInvalidation.All -> TodayCard.entries.toSet()
            is EventInvalidation.Domains -> invalidation.values.flatMap { domain ->
                when (domain) {
                    EventDomain.Nutrition -> listOf(TodayCard.Food)
                    EventDomain.Tasks -> listOf(TodayCard.Tasks)
                    EventDomain.Personal, EventDomain.Activity -> listOf(TodayCard.Personal)
                    else -> emptyList()
                }
            }.toSet()
        }
        for (card in cards) markStale(card)
        visible.value?.let { refresh(cards.intersect(it)) }
    }

    suspend fun refreshCard(card: TodayCard) = refreshCard(card, force = true)

    private suspend fun refreshCard(card: TodayCard, force: Boolean) {
        val read = reads.getValue(card)
        val version = read.version
        read.lock.withLock {
            val lease = sessions.lease() ?: return@withLock
            bind(lease, sessions.identity.value)
            val last = read.loadedAt
            if (last != null && monotonicMs() - last in 0L until REENTRY_MS &&
                (!force || version != read.version)) return@withLock
            val started = read.version
            read.loadedAt = null
            if (loadCard(card, lease) && started == read.version && sessions.isCurrent(lease)) {
                read.loadedAt = monotonicMs()
                read.version++
            }
        }
    }

    private suspend fun loadCard(card: TodayCard, lease: SessionLease): Boolean {
        val current = state.value ?: return false
        val day = current.day
        return when (card) {
            TodayCard.Food -> read(card, lease, day, "/v1/nutrition/day?date=$day",
                { it.food }, { copy(food = it) }) { bytes -> decodeTodayFood(bytes).also { require(it.date == day) } }
            TodayCard.Tasks -> read(card, lease, day, "/v1/tasks/items?view=open&sort=created&limit=$TODAY_TASK_LIMIT",
                { it.tasks }, { copy(tasks = it) }) { bytes -> decodeTaskPage(bytes).also { require(it.today == day && it.timezone == current.timezone) } }
            TodayCard.Personal -> read(card, lease, day, "/v1/personal/overview?date=$day",
                { it.personal }, { copy(personal = it) }) { bytes -> decodeTodayPersonal(bytes).also { require(it.date == day) } }
        }
    }

    private suspend fun refresh(cards: Set<TodayCard>, force: Boolean = false) = coroutineScope {
        cards.map { card -> async { refreshCard(card, force) } }.awaitAll()
        Unit
    }

    private suspend fun <T> read(
        card: TodayCard,
        lease: SessionLease,
        day: String,
        path: String,
        query: (TodayState) -> TodayQuery<T>?,
        replace: TodayState.(TodayQuery<T>) -> TodayState,
        decode: (ByteArray) -> T,
    ): Boolean {
        if (state.value?.let(query) == null) return false
        val read = reads.getValue(card)
        val version = read.version
        val timezone = state.value?.timezone
        change(lease, day, timezone) { query(this)?.let { replace(it.loading()) } ?: this }
        try {
            val response = http.request("GET", path, lease = lease)
            if (response is HttpOutcome.Success) {
                val data = try { withContext(compute) { decode(response.body) } }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) {
                    change(lease, day, timezone) { query(this)?.let { replace(it.failed(GeneratedStrings.Today.cardError)) } ?: this }
                    return false
                }
                change(lease, day, timezone) {
                    val previous = query(this) ?: return@change this
                    if (version == read.version) replace(previous.loaded(data))
                    else replace(previous.copy(loading = false))
                }
                return version == read.version
            }
            change(lease, day, timezone) {
                query(this)?.let { replace(it.failed(nativeError(response))) } ?: this
            }
            return false
        } catch (cancelled: CancellationException) {
            change(lease, day, timezone) { query(this)?.let { replace(it.copy(loading = false)) } ?: this }
            throw cancelled
        }
    }

    private fun change(lease: SessionLease, day: String, timezone: String?, update: TodayState.() -> TodayState) {
        if (!sessions.isCurrent(lease) || boundLease !== lease) return
        bind(lease, sessions.identity.value)
        mutableState.update { before ->
            if (before == null || before.day != day || before.timezone != timezone) before
            else project(before, sessions.identity.value ?: return@update null).update()
        }
    }

    private fun bind(lease: SessionLease?, identity: NativeIdentity?) {
        if (lease == null || identity == null || identity.id != lease.namespace.userId) {
            boundLease = null
            mutableState.value = null
            return
        }
        val now = clockMs()
        val day = todayIn(identity.timezone, now)
        val before = state.value?.takeIf { boundLease === lease }
        boundLease = lease
        val next = before ?: TodayState(lease.namespace, day, identity.timezone, identity.scopes, identity.locale)
        val shifted = next.day != day || next.timezone != identity.timezone
        if (before != null && !shifted && before.scopes == identity.scopes && before.locale == identity.locale) return
        reads.values.forEach { it.invalidate() }
        mutableState.value = project(next.copy(day = day, timezone = identity.timezone,
            locale = identity.locale,
            food = if (shifted) null else next.food,
            tasks = if (shifted) null else next.tasks,
            personal = if (shifted) null else next.personal), identity)
    }

    private fun project(state: TodayState, identity: NativeIdentity): TodayState {
        val scopes = identity.scopes
        return state.copy(scopes = scopes,
            food = if ("nutrition.read" in scopes) state.food ?: TodayQuery() else null,
            tasks = if ("tasks.read" in scopes) state.tasks ?: TodayQuery() else null,
            personal = if ("personal.read" in scopes) state.personal ?: TodayQuery() else null)
    }

    private fun markStale(card: TodayCard) {
        reads.getValue(card).invalidate()
        mutableState.update { current -> current?.run {
            when (card) {
                TodayCard.Food -> copy(food = food?.copy(stale = food.data != null))
                TodayCard.Tasks -> copy(tasks = tasks?.copy(stale = tasks.data != null))
                TodayCard.Personal -> copy(personal = personal?.copy(stale = personal.data != null))
            }
        } }
    }

    private companion object {
        const val REENTRY_MS = 15_000L
    }
}

fun todayIn(timezone: String, nowMillis: Long): String =
    Instant.fromEpochMilliseconds(nowMillis).toLocalDateTime(TimeZone.of(timezone)).date.toString()

private fun monotonicMillisClock(): () -> Long {
    val origin = TimeSource.Monotonic.markNow()
    return { origin.elapsedNow().inWholeMilliseconds }
}
