package assistant.mobile.android

import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class ReadableDatesTest {
    private val russian = Locale.forLanguageTag("ru-RU")
    private val today = LocalDate.of(2026, 10, 31)

    @Test
    fun reminderTimeReadsAsDateAndClockWithoutSeconds() {
        // The draft starts as now plus an hour with seconds and milliseconds; the field never shows them.
        assertEquals("31 октября, 23:22", reminderWhenLabel("2026-10-31T23:22:26.056", russian, today))
        assertEquals("2 января 2027, 09:00", reminderWhenLabel("2027-01-02T09:00", russian, today))
        assertEquals("", reminderWhenLabel("", russian, today))
        val now = Instant.parse("2026-10-31T20:30:00Z")
        assertEquals("2026-11-01T00:30", reminderPickerStart("2026-10-", "Europe/Moscow", now).toString())
        assertEquals("2026-11-02T09:00", reminderPickerStart("2026-11-02T09:00", "Europe/Moscow", now).toString())
    }

    @Test
    fun chartAxisShowsShortDays() {
        assertEquals("5 окт.", activityChartDate(activityDayMillis("2026-10-05")))
    }
}
