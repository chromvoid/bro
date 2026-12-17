package assistant.mobile.core

import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

private val weekdays = listOf("понедельник", "вторник", "среда", "четверг", "пятница", "суббота", "воскресенье")
private val months = listOf("января", "февраля", "марта", "апреля", "мая", "июня",
    "июля", "августа", "сентября", "октября", "ноября", "декабря")
private val shortMonths = listOf("янв.", "февр.", "мар.", "апр.", "мая", "июн.",
    "июл.", "авг.", "сент.", "окт.", "нояб.", "дек.")

fun fullTodayDayLabel(day: String): String = runCatching {
    val date = LocalDate.parse(day)
    "${weekdays[date.dayOfWeek.ordinal]}, ${date.dayOfMonth} ${months[date.month.ordinal]}"
}.getOrDefault(day)

internal fun relativeDayLabel(day: String, today: String, short: Boolean): String {
    val date = LocalDate.parse(day)
    val current = LocalDate.parse(today)
    return when (current.daysUntil(date)) {
        -1 -> GeneratedStrings.Day.yesterday.text
        0 -> GeneratedStrings.Day.today.text
        1 -> GeneratedStrings.Day.tomorrow.text
        else -> {
            val month = (if (short) shortMonths else months)[date.month.ordinal]
            val year = if (date.year == current.year) "" else if (short) " ${date.year}" else " ${date.year} г."
            "${date.dayOfMonth} $month$year"
        }
    }
}
