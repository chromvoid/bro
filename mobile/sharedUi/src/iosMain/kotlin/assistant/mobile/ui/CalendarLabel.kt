package assistant.mobile.ui

import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale
import platform.Foundation.NSTimeZone
import platform.Foundation.timeZoneForSecondsFromGMT

internal actual fun calendarLabel(day: String, pattern: String, locale: String): String {
    // A ledger day is already in the account's zone. Never shift it to the device's zone.
    val formatter = NSDateFormatter()
    formatter.locale = NSLocale(localeIdentifier = "en_US_POSIX")
    formatter.timeZone = NSTimeZone.timeZoneForSecondsFromGMT(0)
    formatter.dateFormat = "yyyy-MM-dd"
    val date = requireNotNull(formatter.dateFromString(day)) { "Invalid calendar day" }
    formatter.locale = NSLocale(localeIdentifier = locale)
    formatter.dateFormat = pattern
    return formatter.stringFromDate(date)
}
