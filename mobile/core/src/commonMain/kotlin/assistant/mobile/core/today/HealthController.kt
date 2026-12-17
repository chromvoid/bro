package assistant.mobile.core.today

import assistant.mobile.core.*
import assistant.mobile.core.activity.ActivityRange
import assistant.mobile.core.activity.NativeActivityApi
import assistant.mobile.core.food.*
import assistant.mobile.core.personal.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.withContext

data class HealthRange(val end: String, val days: Int) {
    init { require(days == 7 || days == 30) }
    val start = shiftFoodDay(end, 1 - days)
    val dates = List(days) { shiftFoodDay(start, it) }
}

data class HealthSeries(
    val values: List<Double?>,
    val nutrition: FoodStatsDay? = null,
    val minutes: String? = null,
    val metric: PersonalMetric? = null,
)

val WidgetId.metricKey: String? get() = when (this) {
    WidgetId.Steps -> "steps"
    WidgetId.Weight -> "weight"
    WidgetId.Energy -> "active_energy"
    WidgetId.Sleep -> "sleep"
    WidgetId.Body -> "body_fat_percent"
    else -> null
}

private fun PersonalMetric.reading() = value?.toDoubleOrNull()?.takeIf { it.isFinite() && status == "available" }

internal fun HealthRange.personalSeries(rows: List<PersonalResolvedDay>, key: String): HealthSeries {
    val daily = rows.filter { it.metric.kind == key }.associate { it.date to it.metric }
    return HealthSeries(dates.map { daily[it]?.reading() }, metric = daily[end])
}

/** Read-only projections. The shell's SSE subscriber owns invalidation and session lifetime. */
class HealthController(
    private val sessions: SessionManager, private val http: NativeHttpClient,
    private val compute: CoroutineDispatcher, private val clock: () -> Long,
) {
    private val history = NativePersonalHistoryApi(http)
    private val activity = NativeActivityApi(http)
    private val personal = NativePersonalApi(http)
    private val revisions = WidgetId.entries.associateWith { MutableStateFlow(0L) }
    private val overviewRevision = MutableStateFlow(0L)

    fun today(timezone: String) = todayIn(timezone, clock())
    fun days(timezone: String) = flow {
        while (true) {
            emit(today(timezone))
            delay(60_000L - clock() % 60_000L)
        }
    }.distinctUntilChanged()

    fun retry(id: WidgetId) { revisions.getValue(id).update { it + 1 } }
    fun retryOverview() { overviewRevision.update { it + 1 } }

    fun invalidate(event: EventInvalidation) {
        fun changed(domain: EventDomain) = event == EventInvalidation.All ||
            event is EventInvalidation.Domains && domain in event.values
        if (changed(EventDomain.Nutrition)) retry(WidgetId.Nutrition)
        if (changed(EventDomain.Activity)) retry(WidgetId.Workouts)
        if (changed(EventDomain.Personal) || changed(EventDomain.Activity)) {
            retryOverview()
            WidgetId.entries.filter { it.metricKey != null }.forEach(::retry)
        }
    }

    private fun <T> query(lease: SessionLease, revision: StateFlow<Long>, allowed: (List<String>) -> Boolean,
        read: suspend () -> T): Flow<TodayQuery<T>> = flow {
        var last = TodayQuery<T>()
        fun current() = sessions.isCurrent(lease) && allowed(sessions.identity.value?.scopes.orEmpty())
        revision.collect {
            if (!current()) return@collect
            emit(last.loading())
            val result = try {
                last.loaded(withContext(compute) { read() })
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                last.failed(GeneratedStrings.Errors.server)
            }
            if (current()) {
                last = result
                emit(result)
            }
        }
    }

    fun overview(lease: SessionLease, day: String) =
        query(lease, overviewRevision, { "personal.read" in it }) { personal.overview(day, lease) }

    fun series(lease: SessionLease, range: HealthRange, id: WidgetId): Flow<TodayQuery<HealthSeries>> =
        query(lease, revisions.getValue(id), widgetCatalog.getValue(id)::availableTo) {
            val from = range.start
            val to = range.end
            when (id) {
                WidgetId.Nutrition -> {
                    val response = http.request("GET", "/v1/nutrition/range?start=$from&end=$to", lease = lease)
                    require(response is HttpOutcome.Success)
                    val rows = decodeFoodStatsRange(response.body).days
                    require(rows.map { it.date } == range.dates)
                    HealthSeries(rows.map { day -> day.energy?.takeIf { day.logged && !it.unknown }?.known?.toDoubleOrNull() },
                        nutrition = rows.last())
                }
                WidgetId.Workouts -> {
                    val daily = activity.summary(ActivityRange(from, to), lease).daily.associateBy { it.date }
                    HealthSeries(range.dates.map { daily[it]?.sessions?.toDouble() }, minutes = daily[to]?.durationMinutes)
                }
                else -> {
                    val kind = requireNotNull(id.metricKey)
                    range.personalSeries(history.resolved(from, to, kind, lease).daily, kind)
                }
            }
        }
}
