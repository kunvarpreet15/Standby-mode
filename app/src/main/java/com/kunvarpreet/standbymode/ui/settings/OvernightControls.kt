package com.kunvarpreet.standbymode.ui.settings

import android.app.TimePickerDialog
import android.hardware.Sensor
import android.hardware.SensorManager
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.kunvarpreet.standbymode.core.preferences.PreferencesRepository
import com.kunvarpreet.standbymode.core.preferences.UserClockPreferences
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun OvernightControls(preferences: UserClockPreferences, repository: PreferencesRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val schedule = preferences.nightSchedule
    val color = preferences.accentColor.color
    var editingStart by rememberSaveable { mutableStateOf<Boolean?>(null) }
    SettingsToggleRow(
        title = "Scheduled dimming",
        subtitle = "Dim the bedside display on a daily schedule. Touch to brighten for 15 seconds.",
        checked = schedule.enabled,
        onCheckedChange = { scope.launch { repository.setScheduleEnabled(it) } },
        accentColor = color
    )
    if (schedule.enabled) {
        for (start in listOf(true, false)) {
            val minute = if (start) schedule.startMinute else schedule.endMinute
            SettingsClickableRow(
                title = if (start) "Start dimming" else "End dimming",
                subtitle = LocalTime.ofSecondOfDay(minute * 60L).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)),
                onClick = { editingStart = start },
                accentColor = color
            )
        }
        if (schedule.startMinute == schedule.endMinute) {
            androidx.compose.material3.Text("Choose different times to activate the schedule.")
        }
    }
    val hasSensor = remember(context) {
        context.getSystemService(SensorManager::class.java)?.getDefaultSensor(Sensor.TYPE_LIGHT) != null
    }
    SettingsToggleRow(
        title = "Dim in low light",
        subtitle = if (hasSensor) "Use the light sensor when the room is dark." else "This device has no light sensor. Scheduled dimming is available.",
        checked = hasSensor && schedule.useLightSensor,
        enabled = hasSensor,
        onCheckedChange = { scope.launch { repository.setLightSensorEnabled(it) } },
        accentColor = color
    )
    editingStart?.let { start ->
        DisposableEffect(context, start) {
            val minute = if (start) schedule.startMinute else schedule.endMinute
            val dialog = TimePickerDialog(context, { _, hour, minutes ->
                scope.launch { repository.setScheduleTime(start, hour * 60 + minutes) }
            }, minute / 60, minute % 60, DateFormat.is24HourFormat(context))
            dialog.setOnDismissListener { editingStart = null }
            dialog.show()
            onDispose { dialog.setOnDismissListener(null); dialog.dismiss() }
        }
    }
}
