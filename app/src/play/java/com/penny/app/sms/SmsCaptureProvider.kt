package com.penny.app.sms

/**
 * Google Play distribution flavor:
 * Does NOT declare READ_SMS or RECEIVE_SMS permissions in compliance with Google Play's
 * SMS and Call Log Permissions Policy. Users capture transactions via NotificationListenerService
 * or manual paste/entry.
 */
object SmsCaptureProvider {
    const val IS_SUPPORTED: Boolean = false
    const val POLICY_EXPLANATION: String =
        "This Google Play build does not request SMS permissions. Enable Notification Access for automatic bank/UPI capture, or paste a bank alert manually."
}
