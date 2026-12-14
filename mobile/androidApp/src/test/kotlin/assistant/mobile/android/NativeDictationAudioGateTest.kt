package assistant.mobile.android

import assistant.mobile.core.dictation.DictationAudioSource
import assistant.mobile.core.dictation.DictationProblem
import assistant.mobile.core.dictation.DictationPreparationResult
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLStreamHandler
import java.nio.file.Files
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeDictationAudioGateTest {
    @Test fun interruptedModelResumesOnlyAtTheRequestedByteAndPublishesAfterVerification() {
        val root = Files.createTempDirectory("speech-weights").toFile()
        try {
            val model = File(requireNotNull(System.getProperty("assistant.asr.model")))
            val published = File(root, BuildConfig.ASR_SHA256)
            val partial = File(root, "${published.name}.part")
            val offset = 65536
            val url = URL(null, "https://fixture.invalid/model", object : URLStreamHandler() {
                override fun openConnection(url: URL) = object : HttpURLConnection(url) {
                    override fun getResponseCode(): Int {
                        assertEquals("bytes=$offset-", getRequestProperty("Range"))
                        return 206
                    }
                    override fun getHeaderField(name: String) = "bytes $offset-${model.length() - 1}/${model.length()}"
                    override fun getInputStream() = model.inputStream().apply { channel.position(offset.toLong()) }
                    override fun connect() {}
                    override fun disconnect() {}
                    override fun usingProxy() = false
                }
            })
            partial.writeBytes(ByteArray(offset))
            assertTrue(runCatching { fetchWeights(root, url, { false }) {} }.exceptionOrNull() is IOException)
            assertFalse(published.exists())
            assertFalse(partial.exists())
            model.inputStream().use { partial.writeBytes(it.readNBytes(offset)) }
            fetchWeights(root, url, { false }) { assertFalse(published.exists()) }
            assertEquals(model.length(), published.length())
            assertFalse(partial.exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun streamingCorrectionsOnlyHighlightTheChangedText() {
        assertEquals(5..7, dictationChange("meet", "meet now"))
        assertEquals(5..6, dictationChange("meet me today", "meet us today"))
        assertTrue(dictationChange("meet us today", "meet today").isEmpty())
        assertEquals(0..1, dictationChange("🙂", "😉"))
    }

    @Test fun dictationRequiresWeightsAndYieldsToCalls() = runBlocking {
        var call = false
        var modelReady = false
        val order = mutableListOf<String>()
        val source = Source(order)
        val gate = NativeDictationAudioGate(source, { call }, { order += "playback.stop" }, { modelReady })
        assertEquals(DictationPreparationResult.Unavailable(DictationProblem.MODEL_PENDING), gate.prepare())
        assertTrue(order.isEmpty())
        modelReady = true
        assertEquals(DictationPreparationResult.Ready, gate.prepare())
        gate.start({ _, _ -> }, {})
        assertTrue(order.indexOf("playback.stop") < order.indexOf("source.start"))
        call = true
        gate.release()
        val starts = order.count { it == "source.start" }
        assertEquals(DictationPreparationResult.Unavailable(DictationProblem.AUDIO_FOCUS), gate.prepare())
        gate.start({ _, _ -> }, { assertEquals(DictationProblem.AUDIO_FOCUS, it) })
        assertEquals(starts, order.count { it == "source.start" })
    }

    @Test fun permissionCancellationRejectsLateReply() = runBlocking {
        val ready = CompletableDeferred<DictationPreparationResult>()
        val source = Source(mutableListOf(), ready)
        val gate = NativeDictationAudioGate(source, { false }, {}, { true })
        val attempt = launch(start = CoroutineStart.UNDISPATCHED) {
            assertEquals(DictationPreparationResult.Unavailable(DictationProblem.AUDIO_FOCUS), gate.prepare())
        }
        gate.release()
        ready.complete(DictationPreparationResult.Ready)
        attempt.join()
        assertEquals(0, source.starts)
    }

    private class Source(private val order: MutableList<String>,
        private val permission: CompletableDeferred<DictationPreparationResult>? = null) : DictationAudioSource {
        var starts = 0
        override suspend fun prepare(): DictationPreparationResult = permission?.await() ?: DictationPreparationResult.Ready
        override fun start(onFrame: (ByteArray, Float) -> Unit, onInterrupted: (DictationProblem) -> Unit) {
            starts++
            order += "source.start"
        }
        override fun stop() { order += "source.stop" }
        override fun release() { order += "source.release" }
    }
}
