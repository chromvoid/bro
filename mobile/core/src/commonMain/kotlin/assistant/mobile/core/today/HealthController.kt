package assistant.mobile.core.today

import assistant.mobile.core.*
import assistant.mobile.core.activity.*
import assistant.mobile.core.food.*
import assistant.mobile.core.personal.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
    val nutritionDays: List<FoodStatsDay> = emptyList(),
    val minutes: String? = null,
    val metric: PersonalMetric? = null,
    val partialDays: Set<String> = emptySet(),
) {
    val nutrition: FoodStatsDay? get() = nutritionDays.lastOrNull()
}

val WidgetId.metricKey: String? get() = when (this) {
    WidgetId.Steps -> "steps"
    WidgetId.Weight -> "weight"
    WidgetId.Energy -> "active_energy"
    WidgetId.Sleep -> "sleep"
    WidgetId.Body -> "body_fat_percent"
    else -> null
}

private fun PersonalMetric.reading() = value?.toDoubleOrNull()?.takeIf { it.isFinite() && status == "available" }

val PersonalMetric.isPartialTotal: Boolean get() =
    kind in setOf("steps", "sleep", "active_energy") &&
        (complete == false || resolution?.coverage?.complete == false || resolution?.status == "partial")

internal fun HealthRange.personalSeries(rows: List<PersonalResolvedDay>, key: String): HealthSeries {
    val daily = rows.filter { it.metric.kind == key }.associate { it.date to it.metric }
    return HealthSeries(dates.map { daily[it]?.reading() }, metric = daily[end],
        partialDays = daily.filterValues { it.reading() != null && it.isPartialTotal }.keys)
}

internal fun HealthRange.workoutSeries(manual: List<ActivitySession>, devices: List<DeviceWorkout>): HealthSeries {
    // Match the journal: a manual entry supersedes overlapping device reports.
    val groups = journalGroups(manual, devices.distinctBy { it.id }, null).toMap()
    val durations = groups[end].orEmpty().map { entry ->
        when (entry) {
            is ActivityJournalEntry.Manual -> entry.session.durationMinutes?.toDoubleOrNull()
            is ActivityJournalEntry.Device -> entry.workout.durationSeconds?.div(60.0)
        }
    }
    val minutes = durations.takeIf { it.isNotEmpty() && null !in it }?.filterNotNull()?.sum()?.toString()
    return HealthSeries(dates.map { groups[it].orEmpty().size.toDouble() }, minutes = minutes)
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
        if (changed(EventDomain.Personal) || changed(EventDomain.Activity)) {
            retry(WidgetId.Workouts)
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

    fun series(lease: SessionLease, range: HealthRange, id: WidgetId, includeDevices: Boolean): Flow<TodayQuery<HealthSeries>> =
        query(lease, revisions.getValue(id), { scopes ->
            widgetCatalog.getValue(id).availableTo(scopes) && (!includeDevices || "personal.read" in scopes)
        }) {
            val from = range.start
            val to = range.end
            when (id) {
                WidgetId.Nutrition -> {
                    val response = http.request("GET", "/v1/nutrition/range?start=$from&end=$to", lease = lease)
                    require(response is HttpOutcome.Success)
                    val rows = decodeFoodStatsRange(response.body).days
                    require(rows.map { it.date } == range.dates)
                    HealthSeries(rows.map { day -> day.energy?.takeIf { day.logged && !it.unknown }?.known?.toDoubleOrNull() },
                        nutritionDays = rows, partialDays = rows.filter { it.logged && it.energy?.complete == false }
                            .mapTo(mutableSetOf()) { it.date })
                }
                WidgetId.Workouts -> coroutineScope {
                    val period = ActivityRange(from, to)
                    val manual = async { activity.sessions(period, lease) }
                    val devices = if (includeDevices) listOf("running_workouts", "workouts").map { kind ->
                        async { activity.resolved(period, kind, lease).workouts }
                    } else emptyList()
                    val page = manual.await()
                    require(!page.truncated)
                    range.workoutSeries(page.sessions, devices.flatMap { it.await() })
                }
                else -> {
                    val kind = requireNotNull(id.metricKey)
                    range.personalSeries(history.resolved(from, to, kind, lease).daily, kind)
                }
            }
        }
}
