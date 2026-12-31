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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.unit.dp
import com.kunvarpreet.standbymode.core.calendar.CalendarAgendaUiState
import com.kunvarpreet.standbymode.core.calendar.CalendarEventItem
import com.kunvarpreet.standbymode.core.calendar.CalendarLogic
import com.kunvarpreet.standbymode.core.configuration.WidgetInstanceConfig
import com.kunvarpreet.standbymode.core.media.MediaPlaybackInfo
import com.kunvarpreet.standbymode.core.media.MediaWidgetUiState
import com.kunvarpreet.standbymode.core.widget.DuoPanelStyle
import com.kunvarpreet.standbymode.core.widget.DuoWidgetType
import com.kunvarpreet.standbymode.core.widget.panelStyle
import com.kunvarpreet.standbymode.ui.calendar.CalendarMiniWidget
import com.kunvarpreet.standbymode.ui.calendar.ScheduleWidget
import com.kunvarpreet.standbymode.ui.system.DashboardSample
import com.kunvarpreet.standbymode.ui.media.MediaMiniWidget
import com.kunvarpreet.standbymode.ui.theme.StandByAccentOrange
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

@Composable
internal fun PanelStylePicker(widget: WidgetInstanceConfig, onApply: (DuoPanelStyle) -> Unit) {
    val type = widget.widgetType
    val choices = DuoPanelStyle.choices(type)
    if (choices.isEmpty()) return
    val initial = widget.panelStyle
    val title = "${type.displayName} style"
    var draft by rememberSaveable(widget.instanceId, type, initial) { mutableStateOf<DuoPanelStyle?>(null) }
    TextButton(onClick = { draft = initial }) { Text("$title · ${initial.label}") }
    val selected = draft ?: return
    AlertDialog(
        onDismissRequest = { draft = null },
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    choices.forEach { style ->
                        FilterChip(selected == style, { draft = style }, { Text(style.label) })
                    }
                }
                Box(Modifier.fillMaxWidth().height(286.dp).background(Color.Black),
                    contentAlignment = Alignment.Center) {
                    when (type) {
                        DuoWidgetType.MEDIA -> MediaSample(selected)
                        DuoWidgetType.SYSTEM_DASHBOARD -> DashboardSample(selected)
                        else -> CalendarSample(selected, type)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = selected != initial, onClick = {
                draft = null
                onApply(selected)
            }) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = { draft = null }) { Text("Cancel") } }
    )
}

// Samples are isolated from device calendars and active playback.
@Composable
private fun MediaSample(style: DuoPanelStyle) {
    var playing by remember { mutableStateOf(false) }
    MediaMiniWidget(
        uiState = MediaWidgetUiState.ActiveSession(MediaPlaybackInfo(
            title = "Afterglow", artist = "Sample artist", canPlayPause = true, isPlaying = playing,
            durationMillis = 218000L, positionMillis = 74000L, playbackSpeed = 0f
        )),
        isNightMode = false, accentColor = StandByAccentOrange, style = style,
        onPlayPause = { playing = !playing }, onPrevious = {}, onNext = {}
    )
}

@Composable
private fun CalendarSample(style: DuoPanelStyle, type: DuoWidgetType) {
    val locale = LocalLocale.current.platformLocale
    val sample = remember(locale) {
        val today = LocalDate.now()
        val month = YearMonth.from(today)
        val start = today.atTime(14, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val event = CalendarEventItem(1, "Design review", start, start + 3600000L)
        CalendarAgendaUiState.Loaded(
            CalendarLogic.buildMonthData(month, today, locale, setOf(today.dayOfMonth)), event,
            mapOf(today.dayOfMonth to listOf(event))
        )
    }
    if (type == DuoWidgetType.SCHEDULE) {
        val first = requireNotNull(sample.nextEvent)
        val second = CalendarEventItem(2, "Team sync", first.endMillis, first.endMillis + 1800000L)
        ScheduleWidget(sample.copy(upcoming = listOf(first, second)), style, StandByAccentOrange)
    } else CalendarMiniWidget(uiState = sample, accentColor = StandByAccentOrange, style = style)
}
