package assistant.mobile.android.ambient

object AmbientAccountPolicy {
    const val NOT_AUTHENTICATED = "not_authenticated"

    fun afterConfirmed(current: String?): String? =
        if (current == NOT_AUTHENTICATED) null else current

    /** A stored binding whose session has ended: an error only while it still owns queued audio. */
    fun afterExpiry(queuedBatches: Int): String? =
        if (queuedBatches > 0) NOT_AUTHENTICATED else null
}
