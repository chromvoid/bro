package assistant.mobile.android.ambient

import android.content.Context
import assistant.mobile.core.AccountNamespace
import assistant.mobile.core.NativeHttpClient
import assistant.mobile.core.SessionManager
import assistant.mobile.core.SessionLease
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

data class AmbientState(
    val queuedBatches: Int = 0,
    val error: String? = null,
)

/** Synchronize the remaining transcript outbox and retain playback of earlier recordings. */
class AmbientRuntime private constructor(context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var session: AmbientSessionPort? = null
    private var sessionObserver: Job? = null
    @Volatile private var boundSessions: SessionManager? = null
    private val mutableState = MutableStateFlow(AmbientState())
    val state: StateFlow<AmbientState> = mutableState.asStateFlow()
    private val io = Executors.newSingleThreadScheduledExecutor()
    private val queue = AmbientQueue(File(context.filesDir, "ambient-audio"))
    private val nativeOwnershipStore = AmbientNativeOwnershipStore(File(context.noBackupFilesDir, "ambient-native-owner.json"))
    private var nativeOwnership: AmbientNativeOwnership? = null
    private val guard = Any()
    @Volatile private var generation = 0L
    @Volatile private var http: AmbientHttp? = null
    @Volatile private var hint: AmbientBinding? = null
    @Volatile private var hintKnown = false
    @Volatile var binding: AmbientBinding? = null
        private set
    @Volatile var error: String? = null
        private set
    @Volatile private var queuedCount = 0
    @Volatile private var queueDiskBytes = 0L
    private var retrySeconds = 2L
    private var pumpScheduled = false
    @Volatile private var terminal = false

    init {
        try {
            nativeOwnership = nativeOwnershipStore.load()
            binding = queue.storedBinding()
            io.execute {
                try {
                    queue.expireRecordings()
                    synchronized(guard) { refreshQueue() }
                    schedulePump(0)
                }
                catch (failure: Exception) { fail(AmbientMessages.code(failure)) }
            }
        }
        catch (failure: Exception) { fail(AmbientMessages.code(failure)) }
    }

    private fun notifyState() {
        mutableState.value = AmbientState(queuedCount, error)
    }
    private fun fail(message: String) { error = message; notifyState() }

    /** Authority stays with the native session manager even when an Activity is destroyed. */
    fun bind(sessions: SessionManager, nativeHttp: NativeHttpClient) {
        synchronized(guard) {
            if (boundSessions === sessions) return
            sessionObserver?.cancel()
            http?.cancel()
            boundSessions = sessions
            session = NativeAmbientSessionPort(sessions) { nativeHttp.serverOrigin }
        }
        sessionObserver = scope.launch {
            combine(sessions.leases, sessions.identity) { lease, identity -> lease to identity }
                .collect { (lease, _) ->
                    synchronized(guard) {
                        if (boundSessions !== sessions) return@collect
                        val identity = sessions.identity.value
                        val next = if (lease != null && sessions.isCurrent(lease) && identity != null) runCatching {
                            AmbientBinding(sessions.origin, lease.namespace.userId, identity.deviceId, identity.sessionExpiresAt)
                        }.getOrNull() else null
                        if (next != null && lease != null) {
                            // Logout invalidates the lease before its deterministic cleanup callback.
                            // Retain this exact native ownership proof when the observer later sees null.
                            val confirmed = AmbientNativeOwnership(lease.namespace, next)
                            nativeOwnershipStore.save(confirmed)
                            nativeOwnership = confirmed
                        }
                        account(next, preserveQueue = next == null)
                    }
                }
        }
    }

    /** A null lease means expiry until explicit logout separately clears that account's outbox. */
    private fun account(next: AmbientBinding?, preserveQueue: Boolean) {
        synchronized(guard) {
            val old = binding ?: hint
            val changed = next == null || (old != null && !old.matches(next))
            hintKnown = true
            hint = next
            if (changed) {
                generation++
                http?.cancel()
                if (preserveQueue || (old != null && queue.snapshot().diskBytes > 0)) {
                    terminal = true
                    // Session restoration can finish before the startup outbox scan. Inspect the
                    // durable owner now so an expired queued recording never looks empty/idle.
                    try {
                        refreshQueue()
                        error = if (next != null && old != null && !old.matches(next) && queueDiskBytes > 0)
                            "previous_queue" else AmbientAccountPolicy.afterExpiry(queuedCount)
                    } catch (failure: Exception) { error = AmbientMessages.code(failure) }
                } else {
                    queue.clear()
                    error = null
                    binding = next
                    queuedCount = 0
                    queueDiskBytes = 0
                    terminal = false
                }
            } else if (next != null) {
                terminal = false
                error = AmbientAccountPolicy.afterConfirmed(error)
            }
        }
        notifyState()
        if (!preserveQueue && !terminal) io.execute { schedulePump(0) }
    }

    suspend fun localAudio(namespace: AccountNamespace, id: String) = kotlinx.coroutines.withContext(Dispatchers.IO) {
        queue.localAudio(namespace.origin, namespace.userId, id)
    }

    suspend fun deleteLocal(namespace: AccountNamespace, id: String) = kotlinx.coroutines.withContext(Dispatchers.IO) {
        queue.deleteLocal(namespace.origin, namespace.userId, id)
    }

    fun clearAccount(namespace: AccountNamespace) {
        queue.clearArchive(namespace.origin, namespace.userId)
        synchronized(guard) {
            val owner = binding ?: hint
            if (owner != null && nativeOwnership?.permitsCleanup(namespace, owner) == true) clear()
        }
    }

    /** A server switch abandons the one global outbox even after its native lease has expired. */
    fun clearForServerSwitch() {
        synchronized(guard) {
            (binding ?: hint)?.let { queue.clearArchive(it.origin, it.userId) }
            sessionObserver?.cancel()
            sessionObserver = null
            boundSessions = null
            session = null
            clear()
        }
    }

    fun clear() {
        synchronized(guard) {
            generation++
            http?.cancel()
            queue.clear()
            binding = null
            hintKnown = true
            hint = null
            nativeOwnershipStore.clear()
            nativeOwnership = null
            queuedCount = 0
            queueDiskBytes = 0
            error = null
            terminal = false
        }
        notifyState()
    }

    private fun validToken(token: Long): Boolean = token == generation

    private fun refreshQueue() = synchronized(guard) {
        val owner = binding
        val snapshot = if (owner == null) null else queue.snapshot(owner)
        queuedCount = snapshot?.count ?: 0
        queueDiskBytes = snapshot?.diskBytes ?: 0
        notifyState()
    }

    private fun schedulePump(delay: Long) {
        if (pumpScheduled || terminal || session == null) return
        pumpScheduled = true
        io.schedule({ pumpScheduled = false; pump() }, delay, TimeUnit.SECONDS)
    }

    private fun verified(token: Long): Pair<AmbientBinding, SessionLease> {
        val authority = session ?: throw AmbientProblem("not_authenticated")
        val client = AmbientHttp(authority) { validToken(token) && session === authority }
        http = client
        val result = client.verify()
        if (!validToken(token) || (hintKnown && hint?.matches(result.first) != true)) throw AmbientProblem("not_authenticated")
        return result
    }

    private fun pump() {
        val token = generation
        val owner = binding ?: return
        try {
            if (!owner.validAt(Instant.now())) {
                // At app start after an update the stored binding may simply be old: with nothing
                // queued it is forgotten quietly instead of reporting an ended session.
                val message = AmbientAccountPolicy.afterExpiry(queue.list(owner).size)
                if (message == null) {
                    synchronized(guard) {
                        if (!validToken(token)) return
                        queue.clear(owner)
                        binding = null
                        refreshQueue()
                    }
                    return
                }
                terminal = true
                fail(message)
                return
            }
            val batch = queue.list(owner).firstOrNull() ?: return
            val (verified, credential) = verified(token)
            if (!owner.matches(verified)) {
                synchronized(guard) {
                    if (!validToken(token)) return
                    generation++
                    fail("previous_queue")
                    terminal = true
                    refreshQueue()
                }
                return
            }
            val receipt = http!!.syncTranscript(batch, credential)
            synchronized(guard) {
                if (!validToken(token)) return
                check(queue.acknowledge(receipt.id, receipt.sha256, receipt.expiresAt)) { "Подтверждение расшифровки не соответствует очереди." }
                retrySeconds = 2
                error = null
            }
            refreshQueue()
            schedulePump(0)
        } catch (failure: Exception) {
            if (!validToken(token)) return
            val status = (failure as? AmbientHttpException)?.status
            if ((status != null && !AmbientMessages.retryableStatus(status)) || failure is QueueCorruptException || failure is AmbientProblem) {
                terminal = true
                fail(AmbientMessages.code(failure))
            } else {
                fail(AmbientMessages.code(failure))
                schedulePump(retrySeconds)
                retrySeconds = minOf(300, retrySeconds * 2)
            }
        } finally { http = null }
    }

    companion object {
        @Volatile private var instance: AmbientRuntime? = null
        fun get(context: Context): AmbientRuntime = instance ?: synchronized(this) {
            instance ?: AmbientRuntime(context.applicationContext).also { instance = it }
        }
    }
}
