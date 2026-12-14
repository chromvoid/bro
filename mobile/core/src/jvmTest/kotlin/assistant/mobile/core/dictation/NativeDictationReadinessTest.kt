package assistant.mobile.core.dictation

import assistant.mobile.core.AccountNamespace
import assistant.mobile.core.NativeIdentity
import assistant.mobile.core.SessionManager
import assistant.mobile.core.SessionSecretStore
import assistant.mobile.core.StoredSession
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class NativeDictationReadinessTest {
    @Test
    fun localDictationRequiresSessionButNoNetwork() = runTest {
        val sessions = sessions()
        val readiness = NativeDictationReadiness(sessions)
        assertEquals(DictationReadinessResult.Unavailable(DictationProblem.SESSION_EXPIRED), readiness.check())
        sessions.restore()
        assertEquals(DictationReadinessResult.Configured, readiness.check())
    }
}

private const val ORIGIN = "https://assistant.invalid"

private fun sessions(): SessionManager {
    val identity = NativeIdentity("synthetic-owner", "fixture", "Synthetic", "ru", "UTC", false,
        1, "synthetic-device", "2099-01-01T00:00:00Z")
    val stored = StoredSession(AccountNamespace("synthetic", ORIGIN, identity.id), "synthetic-credential",
        identity, identity.deviceId, "synthetic-session", identity.sessionExpiresAt)
    return SessionManager("synthetic", ORIGIN, object : SessionSecretStore {
        override suspend fun load(instance: String, origin: String) = stored
        override suspend fun save(session: StoredSession) = Unit
        override suspend fun delete(instance: String, origin: String) = Unit
    }, {}, { 0 })
}
