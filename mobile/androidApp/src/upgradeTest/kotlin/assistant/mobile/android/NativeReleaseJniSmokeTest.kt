package assistant.mobile.android

import android.Manifest
import android.os.Build
import android.os.SystemClock
import android.util.Base64
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import assistant.mobile.android.body.BodyFilamentView
import assistant.mobile.core.calls.CallIceConfiguration
import assistant.mobile.core.calls.CallMediaConnection
import assistant.mobile.core.calls.CallMediaListener
import assistant.mobile.core.dictation.DictationProblem
import assistant.mobile.core.dictation.DictationSessionListener
import assistant.mobile.design.GeneratedColors
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import assistant.mobile.platform.AndroidCallMediaFactory
import assistant.mobile.platform.ring.NativeRing
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/** Application entry points only: the tested release owns every third-party JNI class. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class NativeReleaseJniSmokeTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    @Test
    fun androidCompilesDictationShadersAndBindsTheirUniformsWithoutAWindow() {
        if (Build.VERSION.SDK_INT < 33) return
        val shaders = DictationShaders(GeneratedColors.light)
        shaders.wave(720f, 80f, 16f, 1f, 2f)
        shaders.ink(120f, 240f, 0.5f, 2f)
    }

    @Test
    fun filamentAndGltfioLoadTheRealBodyWithoutAWindow() {
        val context = instrumentation.targetContext
        val directory = context.cacheDir.resolve("release-jni-body-${SystemClock.elapsedRealtimeNanos()}")
        check(directory.mkdirs())
        try {
            val model = directory.resolve("male.glb")
            val lookaround = directory.resolve("male-lookaround.glb")
            for (file in listOf(model, lookaround)) {
                instrumentation.context.assets.open("body/${file.name}").use { source ->
                    file.outputStream().use { destination -> source.copyTo(destination) }
                }
            }
            var failure: Throwable? = null
            instrumentation.runOnMainSync {
                runCatching {
                    // Loading creates the EGL engine and native resources synchronously. An
                    // unattached, inactive view needs no window, swapchain or frame callback.
                    BodyFilamentView(context).use { view ->
                        runBlocking { view.loadFiles(model, lookaround) }
                        assertNull("Filament/gltfio loading failed", view.diagnostics.failure)
                        assertTrue("The real body must finish loading", view.diagnostics.ready)
                        assertNotNull("Framing must cross getAxisAlignedBoundingBox JNI", view.diagnostics.orbitTarget)
                        assertTrue("The real body's morph targets must load", view.diagnostics.loadedMorphTargetCount > 0)
                    }
                }.onFailure { failure = it }
            }
            failure?.let { throw it }
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun webRtcNativeOfferAndAnswerCallbacksReturnThroughTheAppFactory() = runBlocking {
        val context = instrumentation.targetContext
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.RECORD_AUDIO)
        // The production factory acquires audio focus only while the app is in the foreground.
        ActivityScenario.launch(MainActivity::class.java).use {
            AndroidCallMediaFactory(context, requestPermission = { true }).use { factory ->
                val listener = object : CallMediaListener {
                    override fun connection(state: CallMediaConnection) = Unit
                }
                val caller = factory.create(listener)
                val offer = try {
                    caller.acquire()
                    caller.configure(CallIceConfiguration(emptyList()))
                    withTimeout(20_000) { caller.createOffer() }
                } finally {
                    // Release capture and audio focus before the second production peer acquires them.
                    caller.close()
                }
                assertTrue("Native SDP creation must return through SdpObserver", offer.contains("m=audio "))
                val callee = factory.create(listener)
                try {
                    callee.acquire()
                    callee.configure(CallIceConfiguration(emptyList()))
                    // The release-upgrade emulator is offline. SDP create/set callbacks need
                    // no server, connected peer or available interface for host ICE candidates.
                    val answer = withTimeout(20_000) { callee.answerOffer(offer) }
                    assertTrue("Native SDP answer must return through SdpObserver", answer.contains("m=audio "))
                    assertNotEquals("The native answer must differ from the offer", offer, answer)
                } finally {
                    callee.close()
                }
            }
        }
    }

    @Test
    fun tinyAsrStreamsAndFinalizesRussianDictation() {
        installSpeechFixture()
        val speech = russianDictationPcm()
        val ready = CompletableFuture<Unit>()
        val partial = CompletableFuture<Unit>()
        val result = CompletableFuture<String>()
        val session = TinyAsrDictation(instrumentation.targetContext).startDictation(object : DictationSessionListener {
            override fun ready() { ready.complete(Unit) }
            override fun partial(text: String) { if (text.isNotBlank()) partial.complete(Unit) }
            override fun completed(text: String) { result.complete(text) }
            override fun failed(problem: DictationProblem) {
                val error = AssertionError(problem)
                ready.completeExceptionally(error)
                partial.completeExceptionally(error)
                result.completeExceptionally(error)
            }
        })
        try {
            ready.get(20, TimeUnit.SECONDS)
            for (offset in speech.indices step 2_560) {
                assertTrue(session.sendPcm(speech.copyOfRange(offset, minOf(offset + 2_560, speech.size))))
            }
            partial.get(20, TimeUnit.SECONDS)
            assertFalse("A partial must not finalize dictation", result.isDone)
            assertTrue(session.finish())
            val text = result.get(20, TimeUnit.SECONDS)
            assertTrue("TinyASR must finalize the synthetic sentence", text.isNotBlank())
            assertTrue("Expected the Russian greeting in the synthetic result: $text",
                text.startsWith("Привет", ignoreCase = true))
        } finally {
            session.cancel()
        }
        assertTrue("A new session cannot inherit words", TinyAsr.stream(instrumentation.targetContext) { push ->
            push(ByteArray(32_000))
        }.isBlank())
    }

    @Test
    fun ringRustSessionRoundTripsOwnedNativeBuffers() {
        assertEquals(1, NativeRing.apiVersion())
        val config = """{"generation":1,"timezone":"Europe/Moscow","local_date":"2026-10-05","history_days":30,"clock":{"year":2026,"month":10,"day":5,"hour":12,"minute":0,"second":0,"language":10},"android":{"sdk":36,"model":"Synthetic"}}"""
        val handle = NativeRing.create(config.encodeToByteArray())
        assertNotEquals(0L, handle)
        try {
            val bytes = NativeRing.dispatch(handle, """{"type":"connected","generation":1}""".encodeToByteArray(), 0)
            assertTrue("Rust must return its effects through JNI", Json.parseToJsonElement(bytes.decodeToString()) is JsonArray)
        } finally {
            NativeRing.destroy(handle)
        }
    }
}

/** The offline emulator obtains the pinned download from the instrumentation APK only. */
internal fun installSpeechFixture() = synchronized(AsrWeights) {
    if (AsrWeights.status.value.current) return@synchronized
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val root = AsrWeights.directory(instrumentation.targetContext)
    root.mkdirs()
    val partial = root.resolve("${BuildConfig.ASR_SHA256}.part")
    instrumentation.context.assets.open("en-ru-uk.tzf.gz.bin").use { source ->
        partial.outputStream().use { source.copyTo(it) }
    }
    fetchWeights(root, stopped = { false }, progress = {})
    assertTrue(AsrWeights.restore(root))
}

internal fun russianDictationPcm(): ByteArray {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val fixture = Json.parseToJsonElement(instrumentation.context.assets.open("dictation-ru.json")
        .bufferedReader().use { it.readText() }).jsonObject
    val speech = Base64.decode(fixture.getValue("pcm16le_base64").jsonPrimitive.content, Base64.DEFAULT)
    assertEquals(16_000, fixture.getValue("sample_rate").jsonPrimitive.int)
    assertEquals(fixture.getValue("sample_count").jsonPrimitive.int * 2, speech.size)
    return speech
}
