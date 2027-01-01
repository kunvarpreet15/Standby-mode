package com.kunvarpreet.standbymode.ui.duo

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.kunvarpreet.standbymode.core.battery.BatteryState
import com.kunvarpreet.standbymode.core.configuration.ClockAppearanceConfig
import com.kunvarpreet.standbymode.core.configuration.ClockSize
import com.kunvarpreet.standbymode.core.configuration.DashboardLayout
import com.kunvarpreet.standbymode.core.configuration.ProfileState
import com.kunvarpreet.standbymode.core.configuration.DisplayProfileRepository
import com.kunvarpreet.standbymode.core.configuration.DuoPanes
import com.kunvarpreet.standbymode.core.configuration.PaneConfig
import com.kunvarpreet.standbymode.core.configuration.WidgetInstanceConfig
import com.kunvarpreet.standbymode.core.preferences.ClockFaceType
import com.kunvarpreet.standbymode.core.widget.BatteryStyle
import com.kunvarpreet.standbymode.core.widget.DuoClockStyle
import com.kunvarpreet.standbymode.core.widget.DuoWidgetType
import com.kunvarpreet.standbymode.core.widget.WidgetCatalog
import com.kunvarpreet.standbymode.core.widget.duoClockStyle
import com.kunvarpreet.standbymode.ui.battery.BatteryWidgetView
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
    allowExtended: Boolean = true,
    label: String = DuoPanes.cell(pane).label,
    layoutState: ProfileState? = null,
    quadFits: Boolean = false,
    sixFits: Boolean = false,
    onDismiss: () -> Unit
) {
    val id = pane.paneId
    val active = pane.activeWidget
    var undo by remember(id) { mutableStateOf<DisplayProfileRepository.PaneUndo?>(null) }
    var editFailed by remember(id) { mutableStateOf(false) }
    fun change(instanceId: String, replacement: WidgetInstanceConfig? = null) {
        scope.launch {
            undo = try {
                repository.changeFromEditor(pane, layoutState?.slot, instanceId, replacement)
            } catch (_: java.io.IOException) {
                null
            }
            editFailed = undo == null
        }
    }
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var choosing by rememberSaveable(id) { mutableStateOf(false) }
    if (choosing && layoutState != null && DashboardLayout.canSwitch(layoutState)) {
        var saving by remember { mutableStateOf(false) }
        var failed by remember { mutableStateOf(false) }
        DashboardLayoutPicker(
            profile = layoutState.profile,
            quadFits = quadFits,
            sixFits = sixFits,
            saving = saving,
            failed = failed,
            onCancel = { choosing = false },
            onApply = { choice ->
                if (!saving) {
                    saving = true
                    scope.launch {
                        val applied = try {
                            repository.applyLayout(layoutState, choice)
                        } catch (_: java.io.IOException) {
                            false
                        }
                        saving = false
                        failed = !applied
                        if (applied) onDismiss()
                    }
                }
            }
        )
        return
    }
    var styling by rememberSaveable(id, active?.instanceId) { mutableStateOf<String?>(null) }
    if (styling != null && active != null && styling == active.instanceId &&
        active.widgetType == DuoWidgetType.BATTERY_STATUS && WidgetCatalog.BATTERY_STYLES_ENABLED
    ) {
        BatteryStyleDialog(
            initial = WidgetCatalog.batteryStyle(active),
            onDismiss = { styling = null },
            onApply = { style ->
                scope.launch { repository.updateBatteryStyle(id, active.instanceId, style) }
                styling = null
            }
        )
        return
    }

    var adding by rememberSaveable(id, active?.instanceId) { mutableStateOf(false) }
    var replacing by rememberSaveable(id, active?.instanceId) { mutableStateOf<String?>(null) }

    if (adding || replacing != null) {
        var experimental by rememberSaveable(id, active?.instanceId) { mutableStateOf(false) }
        fun closePicker() {
            adding = false
            replacing = null
        }
        AlertDialog(
            onDismissRequest = ::closePicker,
            title = { Text(if (adding) "Add widget" else "Replace widget") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    WidgetCatalog.entries.forEach { entry ->
                        if (entry == WidgetCatalog.SYSTEM_DASHBOARD || entry == WidgetCatalog.NOTIFICATION_COUNT) {
                            if (!allowExtended) return@forEach
                            if (entry == WidgetCatalog.SYSTEM_DASHBOARD && !WidgetCatalog.DASHBOARD_ENABLED) return@forEach
                            if (!experimental) {
                                if (entry == WidgetCatalog.NOTIFICATION_COUNT) {
                                    TextButton(onClick = { experimental = true }) { Text("Show experimental widgets") }
                                }
                                return@forEach
                            }
                        }
                        if (entry == WidgetCatalog.SCHEDULE) {
                            if (!WidgetCatalog.SCHEDULE_ENABLED) return@forEach
                            if (!allowExtended) {
                                Text("Switch to the newer layout in Settings to add Schedule, System Dashboard or Notification count.")
                                return@forEach
                            }
                        }
                        val type = entry.type
                        TextButton(onClick = {
                            val widget = WidgetInstanceConfig(widgetType = type)
                            val oldId = replacing
                            if (oldId == null) scope.launch { repository.addWidgetToPane(id, widget, select = true) }
                            else change(oldId, widget)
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
        modifier = if (isLandscape) {
            Modifier.padding(horizontal = 24.dp).widthIn(max = 560.dp).fillMaxWidth()
        } else {
            Modifier
        },
        properties = DialogProperties(usePlatformDefaultWidth = !isLandscape),
        title = { Text("Edit ${label.replaceFirstChar { it.lowercase() }}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (layoutState != null && DashboardLayout.canSwitch(layoutState)) {
                    val layout = layoutState.profile.layoutMode
                    val name = DashboardLayout.name(layout)
                    TextButton(onClick = { choosing = true }) { Text("Dashboard layout · $name") }
                    if (DashboardLayout.columns(layout) > 0 && id in DuoPanes.ids) {
                        Text("$name is saved. You’re editing Duo while the window is small.")
                    }
                } else if (!allowExtended) {
                    Text("Switch to the newer layout in Settings to use Quad or Six.")
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    pane.widgets.forEachIndexed { index, widget ->
                        FilterChip(
                            selected = widget.instanceId == active?.instanceId,
                            onClick = { scope.launch { repository.selectWidget(id, widget.instanceId) } },
                            label = { Text("${index + 1}. ${widget.widgetType.displayName}") }
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TextButton(onClick = { adding = true }) { Text("Add widget") }
                    if (active != null) {
                        TextButton(onClick = { replacing = active.instanceId }) { Text("Replace") }
                        TextButton(onClick = { change(active.instanceId) }) {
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
                if (active?.widgetType == DuoWidgetType.BATTERY_STATUS && WidgetCatalog.BATTERY_STYLES_ENABLED) {
                    TextButton(onClick = { styling = active.instanceId }) {
                        Text("Battery style · " + WidgetCatalog.batteryStyle(active).label)
                    }
                }
                if (active != null) {
                    PanelStylePicker(active) { style ->
                        scope.launch { repository.updatePanelStyle(id, active.instanceId, active.widgetType, style) }
                    }
                }
                if (active?.widgetType == DuoWidgetType.CLOCK) {
                    ClockEditor(active, onStyle = { face, style ->
                        scope.launch { repository.updateClockStyle(id, active.instanceId, face, style) }
                    }) { change ->
                        scope.launch { repository.updateWidgetClockAppearance(id, active.instanceId, change) }
                    }
                }
            }
        },
        dismissButton = {
            if (editFailed) Text("Couldn’t apply the edit.")
            undo?.takeIf { it.after == pane }?.let { change ->
                TextButton(onClick = {
                    scope.launch {
                        editFailed = try {
                            !repository.undoPaneChange(change)
                        } catch (_: java.io.IOException) {
                            true
                        }
                        if (!editFailed) undo = null
                    }
                }) { Text("Undo") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
private fun ClockEditor(
    widget: WidgetInstanceConfig,
    onStyle: (ClockFaceType, DuoClockStyle) -> Unit,
    update: ((ClockAppearanceConfig) -> ClockAppearanceConfig) -> Unit
) {
    val appearance = widget.clockAppearance ?: ClockAppearanceConfig()
    val color = appearance.accentColor.color
    Text("Clock face")
    ClockFaceSelector(appearance.clockFaceType, color, { face -> update { it.copy(clockFaceType = face) } })
    ClockStylePicker(widget) { onStyle(appearance.clockFaceType, it) }
    Box(
        modifier = Modifier.fillMaxWidth().height(96.dp),
        contentAlignment = Alignment.Center
    ) {
        DuoClockFace(
            appearance = appearance,
            style = widget.duoClockStyle,
            formattedTime = sampleClockTime(appearance),
            accentColor = color
        )
    }
    if (appearance.clockFaceType != ClockFaceType.ANALOG) {
        Text("Clock font")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ClockAppearanceConfig.SUPPORTED_FONTS.forEach { font ->
                FilterChip(
                    selected = appearance.fontFamily == font,
                    onClick = { update { it.copy(fontFamily = font) } },
                    label = { Text(font, fontFamily = duoClockFontFamily(font)) }
                )
            }
        }
    }
    Text("Clock size")
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ClockSize.entries.forEach { size ->
            FilterChip(
                selected = appearance.size == size,
                onClick = { update { it.copy(size = size) } },
                label = { Text(size.name.lowercase().replaceFirstChar { it.titlecase() }) }
            )
        }
    }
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

private val condensedClockFont = FontFamily(
    android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.NORMAL)
)

internal fun duoClockFontFamily(font: String): FontFamily = when (font) {
    ClockAppearanceConfig.SERIF_FONT -> FontFamily.Serif
    ClockAppearanceConfig.MONOSPACE_FONT -> FontFamily.Monospace
    ClockAppearanceConfig.CONDENSED_FONT -> condensedClockFont
    else -> FontFamily.SansSerif
}

@Composable
internal fun BatteryStyleDialog(
    initial: BatteryStyle,
    onDismiss: () -> Unit,
    onApply: (BatteryStyle) -> Unit
) {
    var selected by rememberSaveable(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Battery style") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BatteryStyle.entries.forEach { style ->
                        FilterChip(selected == style, { selected = style }, { Text(style.label) })
                    }
                }
                Box(
                    Modifier.fillMaxWidth().height(220.dp).background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    BatteryWidgetView(
                        batteryState = BatteryState(percentage = 72, isAvailable = true, isCharging = true),
                        accentColor = Color(0xFFFFA040),
                        style = selected
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = selected != initial, onClick = { onApply(selected) }) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
