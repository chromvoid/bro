package assistant.mobile.core.dictation

import assistant.mobile.core.SessionManager

class NativeDictationReadiness(private val sessions: SessionManager) : DictationReadiness {
    override suspend fun check() = if (sessions.lease() != null) DictationReadinessResult.Configured
        else DictationReadinessResult.Unavailable(DictationProblem.SESSION_EXPIRED)
}
