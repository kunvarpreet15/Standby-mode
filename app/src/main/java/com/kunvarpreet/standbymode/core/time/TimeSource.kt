package com.kunvarpreet.standbymode.core.time

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import kotlin.time.Duration.Companion.milliseconds

/**
 * Creates a cold, lifecycle-safe Flow that emits the current Instant.
 *
 * Synchronizes to second boundaries when [showSeconds] is true,
 * or minute boundaries when [showSeconds] is false.
 * Also listens for system broadcasts (time, timezone, and tick changes)
 * to immediately reflect external system clock changes.
 */
fun timeFlow(
    context: Context,
    showSeconds: Boolean = false
): Flow<Instant> = callbackFlow {
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            trySend(Instant.now())
        }
    }

    val filter = IntentFilter().apply {
        if (!showSeconds) addAction(Intent.ACTION_TIME_TICK)
        addAction(Intent.ACTION_TIME_CHANGED)
        addAction(Intent.ACTION_TIMEZONE_CHANGED)
    }

    ContextCompat.registerReceiver(
        context,
        receiver,
        filter,
        ContextCompat.RECEIVER_NOT_EXPORTED
    )

    // Initial emission on collection
    trySend(Instant.now())

    // Android supplies minute ticks. Only clocks displaying seconds need a timer.
    if (showSeconds) {
        launch {
            while (isActive) {
                val delayMillis = 1000L - System.currentTimeMillis() % 1000L
                delay(delayMillis.milliseconds)
                trySend(Instant.now())
            }
        }
    }

    awaitClose {
        try {
            context.unregisterReceiver(receiver)
        } catch (_: IllegalArgumentException) {
            // Already unregistered
        }
    }
}

/**
 * Lifecycle-aware Composable producing live [FormattedTime].
 * Automatically stops polling and unregisters receivers when UI is in background.
 */
@Composable
fun rememberLiveTime(
    showSeconds: Boolean = false,
    is24Hour: Boolean = false,
    zeroPad12Hour: Boolean = false
): State<FormattedTime> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val initialTime = remember(showSeconds, is24Hour, zeroPad12Hour) {
        TimeFormatter.format(
            is24Hour = is24Hour,
            showSeconds = showSeconds,
            zeroPad12Hour = zeroPad12Hour
        )
    }
    return produceState(
        initialValue = initialTime,
        showSeconds,
        is24Hour,
        zeroPad12Hour,
        lifecycleOwner
    ) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            timeFlow(context, showSeconds).collect { instant ->
                this@produceState.value = TimeFormatter.format(
                    instant = instant,
                    is24Hour = is24Hour,
                    showSeconds = showSeconds,
                    zeroPad12Hour = zeroPad12Hour
                )
            }
        }
    }
}
