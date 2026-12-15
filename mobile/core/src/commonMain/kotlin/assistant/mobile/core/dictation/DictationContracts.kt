package assistant.mobile.core.dictation

const val DICTATION_SAMPLE_RATE = 16_000
const val DICTATION_BYTES_PER_SECOND = DICTATION_SAMPLE_RATE * 2
const val DICTATION_MAX_SECONDS = 120
const val DICTATION_MAX_FRAME_BYTES = DICTATION_BYTES_PER_SECOND
const val DICTATION_MAX_BACKLOG_BYTES = DICTATION_BYTES_PER_SECOND * 10L
const val DICTATION_MAX_BUFFER_BYTES = DICTATION_BYTES_PER_SECOND * 10L

enum class DictationPhase {
    IDLE, PERMISSION, RECORDING, FINALIZING, REVIEW, CANCELLED, INTERRUPTED, FAILED,
}

enum class DictationProblem {
    PERMISSION_DENIED, PERMISSION_REVOKED, UNAVAILABLE, MODEL_PENDING, DEVICE, BACKGROUNDED, AUDIO_FOCUS,
    CONNECTION, NOT_CONFIGURED, NO_ACCESS, AUTH_REQUIRED, SESSION_EXPIRED, APPLICATION_LIMIT,
    PROVIDER_LIMIT, TIMEOUT, PROVIDER_ERROR, INVALID_AUDIO, SECRET_UNAVAILABLE,
    EXECUTION_DISABLED, BUSY, LIMIT, TOO_LONG, SERVER, BACKLOG, NOT_RECOGNIZED,
}

data class DictationState(
    val phase: DictationPhase = DictationPhase.IDLE,
    val partial: String = "",
    val level: Float = 0f,
    val elapsedSeconds: Int = 0,
    val problem: DictationProblem? = null,
    val finalText: String? = null,
    val draftPreserved: Boolean = false,
    val reachedLimit: Boolean = false,
    val canRetry: Boolean = false,
) {
    val active: Boolean get() = phase == DictationPhase.PERMISSION ||
        phase == DictationPhase.RECORDING || phase == DictationPhase.FINALIZING
    override fun toString(): String = "DictationState(phase=$phase, problem=$problem, content=redacted)"
}

sealed interface DictationReadinessResult {
    data object Configured : DictationReadinessResult
    data class Unavailable(val problem: DictationProblem) : DictationReadinessResult
}

fun interface DictationReadiness {
    suspend fun check(): DictationReadinessResult
}

enum class DictationPermissionResult { Granted, NotAnswered, Blocked }

sealed interface DictationPreparationResult {
    data object Ready : DictationPreparationResult
    data object NotAnswered : DictationPreparationResult
    data class Unavailable(val problem: DictationProblem) : DictationPreparationResult
}

/** Permission is requested by prepare; capture starts before decoder readiness. */
interface DictationAudioSource {
    suspend fun prepare(): DictationPreparationResult
    /** Callbacks run on the controller's dispatcher; PCM is mono PCM16LE at 16 kHz. */
    fun start(onFrame: (ByteArray, Float) -> Unit, onInterrupted: (DictationProblem) -> Unit)
    /** Immediately stops and releases capture; never waits for another read or frame boundary. */
    fun stop()
    /** Idempotent immediate abort, including while prepare is awaiting permission. */
    fun release()
}

fun interface DictationSessionFactory {
    fun startDictation(listener: DictationSessionListener): DictationSession
}

interface DictationSessionListener {
    fun ready()
    fun partial(text: String)
    fun completed(text: String)
    fun failed(problem: DictationProblem)
}

interface DictationSession {
    val queuedBytes: Long
    fun sendPcm(bytes: ByteArray): Boolean
    fun finish(): Boolean
    /** Nonblocking cancellation of this recording only. */
    fun cancel()
}

/** No audio, transcript, credential, URL or user identifier is part of latency telemetry. */
data class DictationLatency(
    val stopToFinalMillis: Long,
    val stopToFinishMillis: Long,
    val finalDeliveryMillis: Long,
    val clientAddedMillis: Long,
)
