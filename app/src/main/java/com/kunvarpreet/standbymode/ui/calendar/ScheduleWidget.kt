package com.kunvarpreet.standbymode.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kunvarpreet.standbymode.core.calendar.CalendarAgendaUiState
import com.kunvarpreet.standbymode.core.calendar.CalendarEventItem
import com.kunvarpreet.standbymode.core.widget.DuoPanelStyle
import com.kunvarpreet.standbymode.ui.theme.StandByNightSurface
import com.kunvarpreet.standbymode.ui.theme.StandByNightText
import com.kunvarpreet.standbymode.ui.theme.StandByNightTextMuted
import com.kunvarpreet.standbymode.ui.theme.StandBySurfaceCard
import com.kunvarpreet.standbymode.ui.theme.StandByTextMuted
import com.kunvarpreet.standbymode.ui.theme.StandByTextPrimary
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
internal fun ScheduleWidget(
    uiState: CalendarAgendaUiState,
    style: DuoPanelStyle,
    accentColor: Color,
    modifier: Modifier = Modifier,
    isNightMode: Boolean = false,
    is24Hour: Boolean = false,
    onOpenPermissionSettings: () -> Unit = {},
    onRetry: () -> Unit = {}
) {
    if (uiState !is CalendarAgendaUiState.Loaded && uiState !is CalendarAgendaUiState.Empty) {
        CalendarMiniWidget(modifier, uiState, accentColor, isNightMode, is24Hour, onOpenPermissionSettings, onRetry)
        return
    }
    val loaded = uiState as? CalendarAgendaUiState.Loaded
    val next = loaded?.nextEvent
    val accent = if (isNightMode) StandByNightText else accentColor
    val ink = if (isNightMode) StandByNightText else StandByTextPrimary
    val muted = if (isNightMode) StandByNightTextMuted else StandByTextMuted
    val surface = if (isNightMode) StandByNightSurface else StandBySurfaceCard
    val locale = LocalLocale.current.platformLocale
    val zone = ZoneId.systemDefault()
    val date = DateTimeFormatter.ofPattern("EEE, MMM d", locale).withZone(zone)
    val time = DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", locale).withZone(zone)
    fun label(event: CalendarEventItem): String {
        val start = Instant.ofEpochMilli(event.startMillis)
        val whenText = when {
            event.isAllDay -> "All day"
            event.isOngoing -> "Until " + time.format(Instant.ofEpochMilli(event.endMillis))
            else -> time.format(start)
        }
        val point = if (event.isOngoing && !event.isAllDay) Instant.ofEpochMilli(event.endMillis) else start
        return date.format(point) + " · " + whenText
    }

    BoxWithConstraints(
        modifier.fillMaxSize().background(surface, RoundedCornerShape(24.dp)).padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        val height = maxHeight.value / LocalDensity.current.fontScale
        val count = (height / 58).toInt().coerceIn(1, 4)
        val large = style == DuoPanelStyle.LARGE_EVENT || count == 1
        val timeline = style == DuoPanelStyle.TIMELINE
        if (next == null) {
            Text("No upcoming events", color = muted, fontSize = 17.sp)
        } else if (large) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (height >= 102) {
                    Text(if (next.isOngoing) "IN PROGRESS" else "UP NEXT", color = accent,
                        fontWeight = FontWeight.Bold, letterSpacing = 2.sp, fontSize = 12.sp, lineHeight = 16.sp)
                }
                val size = if (height >= 145) 28 else 19
                Text(next.displayTitle, color = ink, fontSize = size.sp, lineHeight = (size + 4).sp,
                    fontWeight = FontWeight.SemiBold, maxLines = if (height >= 145) 2 else 1,
                    overflow = TextOverflow.Ellipsis)
                Text(label(next), color = muted, fontSize = 14.sp, lineHeight = 18.sp, maxLines = 2)
            }
        } else {
            val visible = loaded.upcoming.take(count)
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                visible.forEachIndexed { index, event ->
                    val highlight = !timeline && index == 0
                    val tint = if (highlight) accent.copy(alpha = 0.14f) else Color.Transparent
                    Row(Modifier.fillMaxWidth().background(tint, RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (timeline) {
                            Box(Modifier.size(10.dp).drawBehind {
                                // Extend each segment to the middle of the gap between rows.
                                val halfRow = 18.sp.toPx() + 8.dp.toPx()
                                val track = muted.copy(alpha = 0.5f)
                                if (index > 0) drawLine(track, center - Offset(0f, halfRow), center, 1.dp.toPx())
                                if (index < visible.lastIndex) drawLine(track, center, center + Offset(0f, halfRow), 1.dp.toPx())
                                drawCircle(if (event.isOngoing || index == 0) accent else muted)
                            })
                        }
                        Column {
                            Text(label(event), color = if (index == 0 || event.isOngoing) accent else muted,
                                fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(event.displayTitle, color = ink, fontWeight = FontWeight.Medium,
                                fontSize = 16.sp, lineHeight = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}
