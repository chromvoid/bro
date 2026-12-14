package assistant.mobile.android

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InterruptedIOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal data class WeightStatus(val file: File? = null, val percent: Int? = null, val failed: Boolean = false) {
    val ready get() = file != null
    val current get() = file?.name == BuildConfig.ASR_SHA256
}

/** Only files atomically published by this app live here. Bump the directory for incompatible formats. */
internal object AsrWeights {
    private val mutable = MutableStateFlow(WeightStatus())
    val status = mutable.asStateFlow()
    fun directory(context: Context) = File(context.noBackupFilesDir, "tinyasr-en-ru-uk-v1")

    fun start(context: Context) {
        CoroutineScope(Dispatchers.IO).launch {
            if (!restore(directory(context))) schedule(context)
        }
    }

    @Synchronized
    fun restore(root: File): Boolean {
        if (status.value.current) return true
        val current = File(root, BuildConfig.ASR_SHA256)
        val installed = root.listFiles().orEmpty().filter { it.name.length == 64 && it.isFile }
        if (current.length() == BuildConfig.ASR_BYTES.toLong() && current.verified()) {
            mutable.value = WeightStatus(current)
            installed.filter { it != current }.forEach { it.delete() }
            return true
        }
        val previous = installed.sortedByDescending { it.lastModified() }.firstOrNull {
            it != current && it.verified()
        }
        mutable.value = WeightStatus(previous)
        return false
    }

    private fun File.verified() = try { digest() == name } catch (_: IOException) { false }

    fun schedule(context: Context, retry: Boolean = false) {
        if (retry) mutable.value = status.value.copy(failed = false)
        val request = OneTimeWorkRequestBuilder<AsrWeightWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("tinyasr-weights",
            if (retry) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP, request)
    }

    @Synchronized
    fun download(context: Context, stopped: () -> Boolean) {
        val root = directory(context)
        if (restore(root)) return
        try {
            fetchWeights(root, stopped = stopped) { percent -> mutable.value = status.value.copy(percent = percent) }
            mutable.value = WeightStatus(File(root, BuildConfig.ASR_SHA256))
        } catch (error: IOException) {
            mutable.value = status.value.copy(percent = null, failed = !stopped())
            throw error
        }
    }
}

class AsrWeightWorker(context: Context, parameters: WorkerParameters) : Worker(context, parameters) {
    override fun doWork(): Result = try {
        AsrWeights.download(applicationContext) { isStopped }
        Result.success()
    } catch (_: IOException) {
        if (runAttemptCount < 5) Result.retry() else Result.failure()
    }
}

private fun File.digest(): String {
    val digest = MessageDigest.getInstance("SHA-256")
    inputStream().buffered().use { stream ->
        val buffer = ByteArray(65536)
        while (true) {
            val n = stream.read(buffer)
            if (n < 0) break
            digest.update(buffer, 0, n)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

internal fun fetchWeights(
    root: File,
    url: URL = URL("https://raw.githubusercontent.com/dkaraush/tinyasr/${BuildConfig.ASR_REVISION}/models/en-ru-uk.tzf.gz"),
    stopped: () -> Boolean,
    progress: (Int) -> Unit,
) {
    val size = BuildConfig.ASR_BYTES.toLong()
    val partial = File(root, "${BuildConfig.ASR_SHA256}.part")
    if (!root.isDirectory && !root.mkdirs()) throw IOException("Cannot create model directory")
    if (partial.length() > size && !partial.delete()) throw IOException("Cannot reset oversized model")
    var offset = partial.length()
    if (offset < size) {
        progress((offset * 100 / size).toInt())
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15000
            connection.readTimeout = 30000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Accept-Encoding", "identity")
            if (offset > 0) connection.setRequestProperty("Range", "bytes=$offset-")
            when (connection.responseCode) {
                200 -> offset = 0L
                206 -> if (connection.getHeaderField("Content-Range") != "bytes $offset-${size - 1}/$size")
                    throw IOException("Unexpected model range")
                else -> throw IOException("Model download failed: HTTP ${connection.responseCode}")
            }
            connection.inputStream.use { input ->
                FileOutputStream(partial, offset > 0).use { output ->
                    val buffer = ByteArray(65536)
                    while (true) {
                        if (stopped()) throw InterruptedIOException("Model download stopped")
                        val n = input.read(buffer)
                        if (n < 0) break
                        if (offset + n > size) throw IOException("Oversized model")
                        output.write(buffer, 0, n)
                        offset += n
                        progress((offset * 100 / size).toInt().coerceAtMost(99))
                    }
                    output.fd.sync()
                }
            }
        } finally {
            connection.disconnect()
        }
    }
    if (partial.length() != size) throw IOException("Incomplete model")
    if (partial.digest() != BuildConfig.ASR_SHA256) {
        partial.delete()
        throw IOException("Model SHA-256 mismatch")
    }
    if (!partial.renameTo(File(root, BuildConfig.ASR_SHA256))) throw IOException("Cannot publish model")
}
