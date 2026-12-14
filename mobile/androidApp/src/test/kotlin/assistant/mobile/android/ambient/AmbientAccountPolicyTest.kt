package assistant.mobile.android.ambient

import assistant.mobile.android.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmbientAccountPolicyTest {
    @Test
    fun confirmingTheSameAccountClearsOnlyAStaleSessionError() {
        assertNull(AmbientAccountPolicy.afterConfirmed("not_authenticated"))
        assertEquals("server_rejected", AmbientAccountPolicy.afterConfirmed("server_rejected"))
        assertNull(AmbientAccountPolicy.afterConfirmed(null))
    }

    @Test
    fun anExpiredBindingAtAppStartMattersOnlyWithQueuedAudio() {
        assertNull(AmbientAccountPolicy.afterExpiry(queuedBatches = 0))
        assertEquals("not_authenticated", AmbientAccountPolicy.afterExpiry(queuedBatches = 1))
    }

    @Test
    fun anEndedSessionUsesTheOriginalActionableResource() {
        assertEquals(R.string.ambient_error_not_authenticated, AmbientMessages.resource("not_authenticated"))
    }
}
