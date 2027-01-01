package com.kunvarpreet.standbymode.core.media

import android.app.Notification
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * The existing media-session access component. Media discovery needs no notification query.
 * Only an explicitly started, unlocked dashboard session can request a transient aggregate.
 * Never inspect extras, retain records, or forward notification payloads to the dashboard.
 */
class MediaNotificationListenerService : NotificationListenerService() {
    internal companion object {
        val counts = NotificationCounts()

        fun include(own: Boolean, category: String?, flags: Int): Boolean =
            !own && category != Notification.CATEGORY_TRANSPORT &&
                flags and (Notification.FLAG_GROUP_SUMMARY or Notification.FLAG_ONGOING_EVENT) == 0
    }

    private val query: () -> Int? = {
        activeNotifications?.count {
            include(it.packageName == packageName, it.notification.category, it.notification.flags)
        }
    }

    override fun onListenerConnected() = counts.connect(query)

    // Media progress updates can arrive in bursts. Queue one refresh without capturing a record.
    private val main = Handler(Looper.getMainLooper())
    private val refresh = Runnable { counts.changed() }

    private fun invalidateCount() {
        if (counts.observing && !main.hasCallbacks(refresh)) main.postDelayed(refresh, 250L)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) = invalidateCount()

    override fun onNotificationRemoved(sbn: StatusBarNotification?) = invalidateCount()

    override fun onListenerDisconnected() {
        main.removeCallbacks(refresh)
        counts.disconnect(query)
    }

    override fun onDestroy() {
        main.removeCallbacks(refresh)
        counts.disconnect(query)
        super.onDestroy()
    }
}
