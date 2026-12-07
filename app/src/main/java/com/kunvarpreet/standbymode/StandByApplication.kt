package com.kunvarpreet.standbymode

import android.app.Application
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.kunvarpreet.standbymode.core.charging.ChargingReceiver

class StandByApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val powerEvents = IntentFilter(Intent.ACTION_POWER_CONNECTED).apply {
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        ContextCompat.registerReceiver(this, ChargingReceiver(), powerEvents, ContextCompat.RECEIVER_NOT_EXPORTED)
    }
}
