package com.kunvarpreet.standbymode.core.system

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow

internal fun Context.androidDashboard() = dashboardState(
    scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    interactive = callbackFlow {
        val power = getSystemService(PowerManager::class.java)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(intent.action == Intent.ACTION_SCREEN_ON)
            }
        }
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_SCREEN_ON) }
        ContextCompat.registerReceiver(this@androidDashboard, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        trySend(power?.isInteractive == true)
        awaitClose { unregisterReceiver(receiver) }
    },
    connection = connectionTypes(),
    ram = {
        try {
            val info = ActivityManager.MemoryInfo()
            getSystemService(ActivityManager::class.java)?.getMemoryInfo(info)
            Capacity.from(info.totalMem, info.availMem)
        } catch (_: RuntimeException) {
            null
        }
    },
    storage = {
        try {
            val disk = StatFs(Environment.getDataDirectory().path)
            Capacity.from(disk.totalBytes, disk.availableBytes)
        } catch (_: RuntimeException) {
            null
        }
    }
)
