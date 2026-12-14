package assistant.mobile.android

import assistant.mobile.core.dictation.DictationAudioSource
import assistant.mobile.core.dictation.DictationProblem
import assistant.mobile.core.dictation.DictationPreparationResult

/** The app's recorders share a UID: Android audio focus alone cannot arbitrate between them. */
internal class NativeDictationAudioGate(
    private val source: DictationAudioSource,
    private val callOwnsMicrophone: () -> Boolean,
    private val stopPlayback: () -> Unit,
    private val modelReady: () -> Boolean,
) : DictationAudioSource, AutoCloseable {
    private var generation = 0L

    override suspend fun prepare(): DictationPreparationResult {
        if (callOwnsMicrophone()) return DictationPreparationResult.Unavailable(DictationProblem.AUDIO_FOCUS)
        if (!modelReady()) return DictationPreparationResult.Unavailable(DictationProblem.MODEL_PENDING)
        val attempt = ++generation
        val preparation = source.prepare()
        if (attempt != generation || callOwnsMicrophone()) return DictationPreparationResult.Unavailable(DictationProblem.AUDIO_FOCUS)
        return preparation
    }

    override fun start(onFrame: (ByteArray, Float) -> Unit, onInterrupted: (DictationProblem) -> Unit) {
        if (callOwnsMicrophone()) {
            release()
            onInterrupted(DictationProblem.AUDIO_FOCUS)
            return
        }
        ++generation
        stopPlayback()
        try {
            source.start(onFrame, onInterrupted)
        } catch (failure: Exception) {
            release()
            throw failure
        }
    }

    override fun stop() {
        ++generation
        source.stop()
    }

    override fun release() {
        ++generation
        source.release()
    }

    override fun close() {
        release()
        (source as? AutoCloseable)?.close()
    }
}
