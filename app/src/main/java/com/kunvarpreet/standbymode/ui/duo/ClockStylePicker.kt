package com.kunvarpreet.standbymode.ui.duo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kunvarpreet.standbymode.core.configuration.ClockAppearanceConfig
import com.kunvarpreet.standbymode.core.configuration.WidgetInstanceConfig
import com.kunvarpreet.standbymode.core.preferences.ClockFaceType
import com.kunvarpreet.standbymode.core.time.TimeFormatter
import com.kunvarpreet.standbymode.core.widget.DuoClockStyle
import com.kunvarpreet.standbymode.core.widget.duoClockStyle
import java.time.LocalDateTime
import java.time.ZoneId

@Composable
internal fun ClockStylePicker(widget: WidgetInstanceConfig, onApply: (DuoClockStyle) -> Unit) {
    val appearance = widget.clockAppearance ?: ClockAppearanceConfig()
    val face = appearance.clockFaceType
    if (!DuoClockStyle.ENABLED || face == ClockFaceType.RETRO_FLIP) return
    val current = widget.duoClockStyle
    var draft by rememberSaveable(widget.instanceId, face, current) { mutableStateOf<DuoClockStyle?>(null) }
    TextButton(onClick = { draft = current }) { Text("Clock style · " + current.label) }
    val selected = draft ?: return
    AlertDialog(
        onDismissRequest = { draft = null },
        title = { Text(if (face == ClockFaceType.ANALOG) "Analog style" else "Digital style") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DuoClockStyle.choices(face).forEach { style ->
                        FilterChip(selected == style, { draft = style }, { Text(style.label) })
                    }
                }
                Box(Modifier.fillMaxWidth().height(180.dp).background(Color.Black), contentAlignment = Alignment.Center) {
                    DuoClockFace(appearance, sampleClockTime(appearance), appearance.accentColor.color, style = selected)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = selected != current, onClick = {
                draft = null
                onApply(selected)
            }) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = { draft = null }) { Text("Cancel") } }
    )
}

internal fun sampleClockTime(appearance: ClockAppearanceConfig) = TimeFormatter.format(
    instant = LocalDateTime.of(2026, 10, 18, 22, 8, 36).atZone(ZoneId.systemDefault()).toInstant(),
    is24Hour = appearance.use24HourFormat,
    showSeconds = appearance.showSeconds
)
