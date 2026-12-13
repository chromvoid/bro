package assistant.mobile.android

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatMessageTimeTest {
    @Test
    fun serverStampsWithEitherOffsetSpellingShowTheAccountsLocalTime() {
        // Search hits carry Python's "+00:00", chat messages may carry "Z": both are the same moment.
        assertEquals("23:20", chatMessageMoment("2026-10-25T20:20:56.894799+00:00", "Europe/Moscow"))
        assertEquals("23:20", chatMessageMoment("2026-10-25T20:20:56Z", "Europe/Moscow"))
        val dated = chatMessageMoment("2026-10-25T20:20:56.894799+00:00", "Europe/Moscow", includeDate = true)
        assertTrue(dated, dated.startsWith("25 ") && dated.endsWith(", 23:20"))
    }

    @Test
    fun dayFollowsTheAccountsTimezone() {
        assertEquals(LocalDate.of(2026, 10, 26), chatMessageDay("2026-10-25T21:30:00+00:00", "Europe/Moscow"))
        assertEquals(LocalDate.of(2026, 10, 25), chatMessageDay("2026-10-25T21:30:00Z", "UTC"))
    }

    @Test
    fun unreadableStampIsShownAsItCame() {
        assertEquals("yesterday", chatMessageMoment("yesterday", "Europe/Moscow"))
    }
}
