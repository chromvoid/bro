package assistant.mobile.android

import assistant.mobile.ui.Destination
import assistant.mobile.ui.FamilyScreen

/** The web shared view accepts only a resource identity and an optional ISO owner-day. */
internal fun sharedProjectionDestination(id: String?, day: String?): Destination? {
    if (id == null) return if (day == null) Destination.Section(FamilyScreen.Shared) else null
    if (id.isBlank() || id.length > 128 || id in setOf(".", "..") || id.any { it.isISOControl() || it in "/?#\\" }) return null
    if (day != null && runCatching { java.time.LocalDate.parse(day).toString() == day }.getOrDefault(false) != true) return null
    return Destination.SharedProjection(id, day)
}
