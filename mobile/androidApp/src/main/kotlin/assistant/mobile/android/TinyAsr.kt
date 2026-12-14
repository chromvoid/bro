package assistant.mobile.android

import android.content.Context
import java.io.DataInputStream
import java.io.InputStream
import java.io.RandomAccessFile
import java.util.zip.GZIPInputStream

/** One immutable model per process, one decoder per calling worker. No references to a recording
 * survive the stream. Do not suspend or move the block between threads. */
object TinyAsr {
    private var loaded = false

    private fun unpack(input: InputStream, size: Int) =
        DataInputStream(GZIPInputStream(input, 64 * 1024)).use { stream ->
            ByteArray(size).also { stream.readFully(it); check(stream.read() == -1) }
        }

    private fun vadBytes(context: Context) =
        context.assets.open("silero_vad.onnx.gz.bin").use { unpack(it, 2_204_103) }

    @Synchronized
    private fun prepare(context: Context) {
        if (loaded) return
        val weights = checkNotNull(AsrWeights.status.value.file) { "Missing speech model" }
        System.loadLibrary("bro_asr")
        // A verified previous version can have a different uncompressed length (gzip ISIZE).
        val size = if (weights.name == BuildConfig.ASR_SHA256) BuildConfig.ASR_UNPACKED else {
            RandomAccessFile(weights, "r").use { file ->
                file.seek(file.length() - 4)
                Integer.reverseBytes(file.readInt()).also { check(it in 1..64 * 1024 * 1024) }
            }
        }
        val asr = weights.inputStream().use { unpack(it, size) }
        check(load(asr, vadBytes(context))) { "TinyASR model unavailable" }
        loaded = true
    }

    fun stream(context: Context, feed: ((ByteArray) -> String?) -> Unit): String {
        prepare(context)
        check(begin()) { "TinyASR session unavailable" }
        return try {
            feed { pcm -> decode(pcm) }
            checkNotNull(decode(null))
        } finally {
            end()
        }
    }

    private external fun load(asr: ByteArray, vad: ByteArray): Boolean
    private external fun begin(): Boolean
    private external fun decode(frame: ByteArray?): String?
    private external fun end()
}
