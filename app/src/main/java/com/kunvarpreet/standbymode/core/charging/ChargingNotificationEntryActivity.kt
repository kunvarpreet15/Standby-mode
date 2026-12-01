package com.kunvarpreet.standbymode.core.charging

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import com.kunvarpreet.standbymode.MainActivity
import com.kunvarpreet.standbymode.core.activation.AutoActivationPolicy

/**
 * Non-exported, app-private entry Activity invoked exclusively by the charging notification's
 * explicit, immutable PendingIntent.
 *
 * Mints a one-time in-memory lock request token before forwarding to [MainActivity], ensuring
 * external apps, rotation, resume, and process recreation cannot spoof or replay a lock request.
 */
class ChargingNotificationEntryActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val lockToken = ChargingNotificationManager.issueNotificationLockToken()
        val mainIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(AutoActivationPolicy.EXTRA_AUTO_ACTIVATED, true)
            putExtra(ChargingNotificationManager.EXTRA_NOTIFICATION_LOCK_TOKEN, lockToken)
        }
        startActivity(mainIntent)
        finish()
    }
}
