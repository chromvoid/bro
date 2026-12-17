package assistant.mobile.core.today

import assistant.mobile.core.AccountNamespace
import assistant.mobile.core.LocalizedString
import assistant.mobile.core.relativeDayLabel
import assistant.mobile.core.tasks.Task
import assistant.mobile.core.tasks.TaskPage
import kotlin.time.Instant

/** Each source retains its own last successful response when a later read fails. */
data class TodayQuery<T>(
    val data: T? = null,
    val loading: Boolean = false,
    val error: LocalizedString? = null,
    val stale: Boolean = false,
) {
    fun loading(): TodayQuery<T> = copy(loading = true, error = null)
    fun loaded(value: T): TodayQuery<T> = copy(data = value, loading = false, error = null, stale = false)
    fun failed(reason: LocalizedString): TodayQuery<T> = copy(loading = false, error = reason, stale = data != null)
}

enum class TodayCard { Food, Tasks, Personal }

data class TodayState(
    val namespace: AccountNamespace,
    val day: String,
    val timezone: String,
    val scopes: List<String>,
    val locale: String = "ru",
    val food: TodayQuery<TodayFood>? = null,
    val tasks: TodayQuery<TaskPage>? = null,
    val personal: TodayQuery<TodayPersonal>? = null,
) {
    val refreshing: Boolean get() = food?.loading == true || tasks?.loading == true ||
        personal?.loading == true
}

data class TodayFood(
    val date: String,
    val empty: Boolean,
    val energyKcal: String?,
    val energyComplete: Boolean,
    val targetKcal: String?,
    /** The authoritative signed remaining_kcal, never reconstructed from a partial total. */
    val balanceKcal: String?,
    val remainingComplete: Boolean,
) {
    val goal: String? get() = targetKcal?.takeIf { (it.toDoubleOrNull() ?: 0.0) > 0 }
    val confirmedBalance: String? get() = balanceKcal?.takeIf {
        !empty && energyComplete && remainingComplete && goal != null && energyKcal != null
    }
    val over: Boolean get() = (confirmedBalance?.toDoubleOrNull() ?: 0.0) < 0
    val progress: Float? get() {
        val energy = energyKcal?.toDoubleOrNull() ?: return null
        val target = goal?.toDouble() ?: return null
        return (energy / target).coerceIn(0.0, 1.0).toFloat()
    }
    val energyText: String get() = (if (!energyComplete && energyKcal != null) "≥ " else "") +
        formatTodayAmount(energyKcal, 0)
}

const val TODAY_TASK_LIMIT = 3

val TaskPage.todayPreview: List<Task> get() = items.take(TODAY_TASK_LIMIT)

data class TodayMetric(
    val status: String,
    val value: String?,
    val unit: String,
    val target: String?,
    val complete: Boolean?,
    val measuredAt: String?,
    val partial: Boolean,
    val sources: List<TodayMetricSource> = emptyList(),
)
data class TodayMetricSource(val id: String?, val name: String?)
data class TodayPersonal(
    val date: String,
    val weight: TodayMetric,
    val steps: TodayMetric,
    val activeEnergy: TodayMetric,
    val units: assistant.mobile.core.personal.PersonalDisplayUnits = assistant.mobile.core.personal.PersonalDisplayUnits.Metric,
)

/** Decimal strings stay strings until display. Missing values never pass through Number(null). */
fun formatTodayAmount(value: String?, fraction: Int = 1, locale: String = "ru"): String {
    require(fraction in 0..6)
    val raw = value?.trim()?.takeIf { it.isNotEmpty() && it.toDoubleOrNull()?.isFinite() == true } ?: return "—"
    val negative = raw.startsWith('-')
    val unsigned = raw.removePrefix("-").removePrefix("+")
    val pieces = unsigned.split('.')
    if (pieces.size > 2 || pieces.any { part -> part.any { it !in '0'..'9' } }) return "—"
    val integer = pieces[0].trimStart('0').ifEmpty { "0" }
    val decimal = pieces.getOrElse(1) { "" }
    var digits = (integer + decimal.take(fraction).padEnd(fraction, '0')).toCharArray()
    if (decimal.getOrNull(fraction)?.let { it >= '5' } == true) {
        var index = digits.lastIndex
        while (index >= 0 && digits[index] == '9') { digits[index] = '0'; index-- }
        if (index >= 0) digits[index] = digits[index] + 1 else digits = charArrayOf('1') + digits
    }
    val rounded = digits.concatToString().padStart(fraction + 1, '0')
    val whole = rounded.dropLast(fraction)
    val tail = if (fraction == 0) "" else rounded.takeLast(fraction).trimEnd('0')
    val russian = locale.startsWith("ru")
    val grouped = whole.reversed().chunked(3).joinToString(if (russian) "\u00a0" else ",").reversed()
    val sign = if (negative && rounded.any { it != '0' }) "-" else ""
    return sign + grouped + (if (tail.isEmpty()) "" else (if (russian) "," else ".") + tail)
}

fun todayDayLabel(day: String, today: String): String =
    runCatching { relativeDayLabel(day, today, short = false) }.getOrDefault(day)

fun todayInstantDay(at: String, timezone: String): String? =
    runCatching { todayIn(timezone, Instant.parse(at).toEpochMilliseconds()) }.getOrNull()
