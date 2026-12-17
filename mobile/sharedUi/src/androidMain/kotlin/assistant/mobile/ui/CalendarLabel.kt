package assistant.mobile.ui

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

internal actual fun calendarLabel(day: String, pattern: String, locale: String): String =
    LocalDate.parse(day).format(DateTimeFormatter.ofPattern(pattern, Locale.forLanguageTag(locale)))
