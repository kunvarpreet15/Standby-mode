package com.kunvarpreet.standbymode.core.display

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.view.Window
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import com.kunvarpreet.standbymode.core.time.timeFlow
import kotlinx.coroutines.delay
import java.time.ZoneId
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun BedsideBrightness(
    window: Window?,
    schedule: NightSchedule,
    active: Boolean,
    content: @Composable (night: Boolean, touch: Modifier) -> Unit
) {
    val context = LocalContext.current
    val minute by produceState(-1, active, schedule.enabled, context) {
        if (active && schedule.enabled) timeFlow(context).collect {
            val time = it.atZone(ZoneId.systemDefault())
            value = time.hour * 60 + time.minute
        }
    }
    var dark by remember { mutableStateOf(false) }
    DisposableEffect(active, schedule.useLightSensor, context) {
        val manager = context.getSystemService(SensorManager::class.java)
        val sensor = if (active && schedule.useLightSensor) manager?.getDefaultSensor(Sensor.TYPE_LIGHT) else null
        val listener = object : SensorEventListener {
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            override fun onSensorChanged(event: SensorEvent) {
                dark = NightSchedule.isDark(event.values[0], dark)
            }
        }
        if (sensor != null) manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        onDispose {
            if (sensor != null) manager.unregisterListener(listener)
            dark = false
        }
    }
    val night = active && ((minute >= 0 && schedule.includes(minute)) || (schedule.useLightSensor && dark))
    var brightUntil by remember(night) { mutableLongStateOf(0L) }
    LaunchedEffect(brightUntil) {
        if (brightUntil > 0) {
            delay((brightUntil - SystemClock.elapsedRealtime()).coerceAtLeast(0).milliseconds)
            brightUntil = 0
        }
    }
    DisposableEffect(window, night, brightUntil != 0L) {
        val previous = window?.attributes?.screenBrightness
        if (window != null && night && brightUntil == 0L) {
            window.attributes = window.attributes.apply { screenBrightness = 0.04f }
        }
        onDispose {
            if (window != null && night && previous != null) {
                window.attributes = window.attributes.apply { screenBrightness = previous }
            }
        }
    }
    val touch = if (night) Modifier.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            brightUntil = SystemClock.elapsedRealtime() + 15_000
        }
    } else Modifier
    content(night, touch)
}
