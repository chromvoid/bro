package assistant.mobile.android

import android.content.Context
import assistant.mobile.core.dictation.DICTATION_MAX_BACKLOG_BYTES
import assistant.mobile.core.dictation.DictationProblem
import assistant.mobile.core.dictation.DictationSession
import assistant.mobile.core.dictation.DictationSessionFactory
import assistant.mobile.core.dictation.DictationSessionListener
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.atomic.AtomicLong

internal class TinyAsrDictation(private val context: Context) : DictationSessionFactory {
    override fun startDictation(listener: DictationSessionListener) = TinyAsrWorker(
        context, listener::ready, listener::partial,
        { listener.completed(it) }, { listener.failed(DictationProblem.UNAVAILABLE) },
    )
}

/** Single producer, immutable frames. Never wait for model loading or inference on capture/UI. */
internal class TinyAsrWorker(
    context: Context,
    ready: () -> Unit,
    partial: (String) -> Unit,
    completed: (String) -> Unit,
    failed: () -> Unit,
) : DictationSession {
    private val queue = LinkedBlockingQueue<ByteArray>()
    private val backlog = AtomicLong()
    private val stop = ByteArray(0)
    private var finishing = false
    @Volatile private var cancelled = false
    override val queuedBytes get() = backlog.get()

    init {
        Thread({
            try {
                val result = TinyAsr.stream(context) { push ->
                    check(!cancelled)
                    ready()
                    while (true) {
                        val frame = queue.take()
                        check(!cancelled)
                        if (frame === stop) break
                        backlog.addAndGet(-frame.size.toLong())
                        push(frame)?.let { if (!cancelled) partial(it) }
                    }
                }
                if (!cancelled) completed(result)
            } catch (_: Exception) {
                if (!cancelled) failed()
            } catch (_: LinkageError) {
                if (!cancelled) failed()
            }
        }, "bro-tinyasr").start()
    }

    override fun sendPcm(bytes: ByteArray): Boolean {
        if (finishing || cancelled || queuedBytes + bytes.size > DICTATION_MAX_BACKLOG_BYTES) return false
        backlog.addAndGet(bytes.size.toLong())
        return queue.offer(bytes)
    }

    override fun finish(): Boolean {
        if (finishing || cancelled) return false
        finishing = true
        return queue.offer(stop)
    }

    override fun cancel() {
        cancelled = true
        queue.clear()
        queue.offer(stop)
    }
}
