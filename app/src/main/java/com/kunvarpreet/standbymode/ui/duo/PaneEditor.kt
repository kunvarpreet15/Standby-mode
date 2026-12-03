package com.kunvarpreet.standbymode.ui.duo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kunvarpreet.standbymode.core.configuration.ClockAppearanceConfig
import com.kunvarpreet.standbymode.core.configuration.DisplayProfileRepository
import com.kunvarpreet.standbymode.core.configuration.PaneConfig
import com.kunvarpreet.standbymode.core.configuration.WidgetInstanceConfig
import com.kunvarpreet.standbymode.core.preferences.ClockFaceType
import com.kunvarpreet.standbymode.core.widget.DuoWidgetType
import com.kunvarpreet.standbymode.ui.settings.AccentColorPicker
import com.kunvarpreet.standbymode.ui.settings.ClockFaceSelector
import com.kunvarpreet.standbymode.ui.settings.SettingsToggleRow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun PaneEditor(
    pane: PaneConfig,
    repository: DisplayProfileRepository,
    scope: CoroutineScope,
    onDismiss: () -> Unit
) {
    val id = pane.paneId
    val active = pane.activeWidget
    var adding by rememberSaveable(id) { mutableStateOf(false) }
    var replacing by rememberSaveable(id) { mutableStateOf<String?>(null) }

    if (adding || replacing != null) {
        fun closePicker() {
            adding = false
            replacing = null
        }
        AlertDialog(
            onDismissRequest = ::closePicker,
            title = { Text(if (adding) "Add widget" else "Replace widget") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    DuoWidgetType.entries.forEach { type ->
                        TextButton(onClick = {
                            val widget = WidgetInstanceConfig(widgetType = type)
                            val oldId = replacing
                            scope.launch {
                                if (oldId == null) repository.addWidgetToPane(id, widget, select = true)
                                else repository.replaceWidgetInPane(id, oldId, widget)
                            }
                            closePicker()
                        }) { Text(type.displayName) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = ::closePicker) { Text("Cancel") } }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (id == PaneConfig.PANE_LEFT) "Edit pane 1" else "Edit pane 2") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    pane.widgets.forEachIndexed { index, widget ->
                        FilterChip(
                            selected = widget.instanceId == active?.instanceId,
                            onClick = { scope.launch { repository.selectWidget(id, widget.instanceId) } },
                            label = { Text("${index + 1}. ${widget.widgetType.displayName}") }
                        )
                    }
                }
                FlowRow {
                    TextButton(onClick = { adding = true }) { Text("Add widget") }
                    if (active != null) {
                        TextButton(onClick = { replacing = active.instanceId }) { Text("Replace") }
                        TextButton(onClick = { scope.launch { repository.removeWidgetFromPane(id, active.instanceId) } }) {
                            Text("Remove")
                        }
                        TextButton(enabled = pane.selectedIndex > 0, onClick = {
                            scope.launch { repository.moveWidget(id, active.instanceId, -1) }
                        }) { Text("Move earlier") }
                        TextButton(enabled = pane.selectedIndex < pane.widgets.lastIndex, onClick = {
                            scope.launch { repository.moveWidget(id, active.instanceId, 1) }
                        }) { Text("Move later") }
                    }
                }
                if (active?.widgetType == DuoWidgetType.CLOCK) {
                    ClockEditor(active.clockAppearance ?: ClockAppearanceConfig()) { change ->
                        scope.launch { repository.updateWidgetClockAppearance(id, active.instanceId, change) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
private fun ClockEditor(
    appearance: ClockAppearanceConfig,
    update: ((ClockAppearanceConfig) -> ClockAppearanceConfig) -> Unit
) {
    val color = appearance.accentColor.color
    Text("Clock face")
    ClockFaceSelector(appearance.clockFaceType, color, { face -> update { it.copy(clockFaceType = face) } })
    Text("Clock color")
    AccentColorPicker(appearance.accentColor, { accent -> update { it.copy(accentColor = accent) } })
    if (appearance.clockFaceType != ClockFaceType.ANALOG) {
        SettingsToggleRow("24-hour format", appearance.use24HourFormat,
            { enabled -> update { it.copy(use24HourFormat = enabled) } }, accentColor = color)
    }
    if (appearance.clockFaceType != ClockFaceType.RETRO_FLIP) {
        SettingsToggleRow("Show seconds", appearance.showSeconds,
            { enabled -> update { it.copy(showSeconds = enabled) } }, accentColor = color)
    }
    SettingsToggleRow("Show date", appearance.showDateCapsule,
        { enabled -> update { it.copy(showDateCapsule = enabled) } }, accentColor = color)
}
