package assistant.mobile.android.ambient

import android.Manifest
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.system.Os
import android.system.OsConstants
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import assistant.mobile.android.TinyAsr
import assistant.mobile.android.installSpeechFixture
import assistant.mobile.android.russianDictationPcm
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Required internal TinyASR assets on CI's disposable 16 KiB emulator; no microphone access. */
@RunWith(AndroidJUnit4::class)
class AmbientSileroVadSmokeTest {
    @Test
    fun packagedGraphAndLicensesHaveTheOriginalProvenance() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(16_384L, Os.sysconf(OsConstants._SC_PAGESIZE))
        val model = context.assets.open("silero_vad.onnx.gz.bin").use { it.readBytes() }
        assertFalse(context.assets.list("").orEmpty().contains("en-ru-uk.tzf.gz.bin"))
        assertEquals("4f4fd094f7d05a852d037c5c190c91fd2c0b87047f4f788da63ad7322e7fbc13", sha256(model))
        for (name in listOf("SILERO-LICENSE", "TinyASR-GPL-3.txt")) {
            val license = context.assets.open(name).bufferedReader().use { it.readText() }
            assertFalse("Missing original license $name", license.isBlank())
        }
    }

    @Test
    fun dictationNeedsAudioInputWithoutABackgroundMicrophoneService() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val info = context.packageManager.getPackageInfo(
            context.packageName, PackageManager.GET_PERMISSIONS or PackageManager.GET_SERVICES,
        )
        val permissions = info.requestedPermissions.orEmpty()
        assertTrue(Manifest.permission.RECORD_AUDIO in permissions)
        assertFalse("android.permission.FOREGROUND_SERVICE_MICROPHONE" in permissions)
        if (Build.VERSION.SDK_INT >= 30) {
            assertFalse(info.services.orEmpty().any {
                (it.foregroundServiceType and ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE) != 0
            })
        }
    }

    @Test
    fun russianSpeechAtSampleZeroSurvivesFramesShorterThanTheDecoderWindow() {
        installSpeechFixture()
        val speech = russianDictationPcm()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val text = TinyAsr.stream(context) { push ->
            // 10 ms chunks cross both internal frame boundaries.
            for (offset in speech.indices step 320) {
                push(speech.copyOfRange(offset, minOf(offset + 320, speech.size)))
            }
        }
        assertTrue("Lost the first word of the synthetic sentence: $text", text.startsWith("Привет", ignoreCase = true))
    }

    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it) }
}
