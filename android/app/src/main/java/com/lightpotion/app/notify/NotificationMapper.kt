package com.lightpotion.app.notify

/**
 * Maps a notification's metadata to the 2-byte Light Potion payload.
 *
 * Pure JVM code with no Android dependency so it can be unit tested.
 * The Android framework constants it needs are duplicated here with their
 * documented, stable values.
 *
 * Privacy: only the category string, the flags and the priority ever reach
 * this class. Title, text, sender and extras are never read anywhere.
 */
object NotificationMapper {

    // Values of the matching android.app.Notification constants.
    const val ANDROID_CATEGORY_CALL = "call" // Notification.CATEGORY_CALL
    const val ANDROID_CATEGORY_MESSAGE = "msg" // Notification.CATEGORY_MESSAGE
    const val ANDROID_CATEGORY_EMAIL = "email" // Notification.CATEGORY_EMAIL
    const val ANDROID_CATEGORY_SOCIAL = "social" // Notification.CATEGORY_SOCIAL
    const val ANDROID_PRIORITY_HIGH = 1 // Notification.PRIORITY_HIGH
    const val ANDROID_FLAG_ONGOING_EVENT = 0x00000002 // Notification.FLAG_ONGOING_EVENT
    const val ANDROID_FLAG_GROUP_SUMMARY = 0x00000200 // Notification.FLAG_GROUP_SUMMARY

    // Category bytes of the BLE contract.
    const val CATEGORY_OTHER = 0
    const val CATEGORY_CALL = 1
    const val CATEGORY_MESSAGE = 2
    const val CATEGORY_EMAIL = 3

    const val URGENCY_NORMAL = 0
    const val URGENCY_HIGH = 1

    data class Payload(val category: Int, val urgency: Int)

    /**
     * True when the notification must be ignored completely:
     * ongoing events, group summaries, and anything from this app itself
     * (which includes the foreground service's persistent notification).
     */
    fun shouldSkip(packageName: String, ownPackageName: String, flags: Int): Boolean =
        packageName == ownPackageName ||
            flags and ANDROID_FLAG_ONGOING_EVENT != 0 ||
            flags and ANDROID_FLAG_GROUP_SUMMARY != 0

    /**
     * Maps an Android notification category and priority to the payload.
     * Urgency is high for calls and for high or max priority.
     */
    fun map(androidCategory: String?, priority: Int): Payload {
        val category = when (androidCategory) {
            ANDROID_CATEGORY_CALL -> CATEGORY_CALL
            ANDROID_CATEGORY_MESSAGE, ANDROID_CATEGORY_SOCIAL -> CATEGORY_MESSAGE
            ANDROID_CATEGORY_EMAIL -> CATEGORY_EMAIL
            else -> CATEGORY_OTHER
        }
        val urgency = if (category == CATEGORY_CALL || priority >= ANDROID_PRIORITY_HIGH) {
            URGENCY_HIGH
        } else {
            URGENCY_NORMAL
        }
        return Payload(category, urgency)
    }

    /** Display name for the home screen's "last sent" line. */
    fun categoryName(category: Int): String = when (category) {
        CATEGORY_CALL -> "Call"
        CATEGORY_MESSAGE -> "Message"
        CATEGORY_EMAIL -> "Email"
        else -> "Other"
    }
}
