package com.lightpotion.app.notify

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.lightpotion.app.ble.BleConnectionManager

/**
 * Turns incoming notifications into [category, urgency] payloads.
 *
 * Privacy: reads only `category`, `flags` and `priority`. The notification
 * title, text, sender and extras are never touched, stored or logged.
 */
class LightPotionNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val notification = sbn.notification ?: return

        if (NotificationMapper.shouldSkip(sbn.packageName, packageName, notification.flags)) {
            return
        }

        @Suppress("DEPRECATION") // priority is the documented signal for urgency here
        val payload = NotificationMapper.map(notification.category, notification.priority)
        BleConnectionManager.send(payload.category, payload.urgency)
    }
}
