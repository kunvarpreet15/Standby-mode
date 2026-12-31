package com.kunvarpreet.standbymode.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kunvarpreet.standbymode.core.calendar.CalendarAgendaUiState
import com.kunvarpreet.standbymode.core.calendar.CalendarEventItem
import com.kunvarpreet.standbymode.core.calendar.CalendarLogic
import com.kunvarpreet.standbymode.core.calendar.CalendarMonthData
import com.kunvarpreet.standbymode.core.widget.DuoPanelStyle
import com.kunvarpreet.standbymode.ui.theme.StandByNightText
import com.kunvarpreet.standbymode.ui.theme.StandByNightTextMuted
import com.kunvarpreet.standbymode.ui.theme.StandByTextMuted
import com.kunvarpreet.standbymode.ui.theme.StandByTextPrimary
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
internal fun StyledCalendar(
    month: CalendarMonthData,
    loaded: CalendarAgendaUiState.Loaded?,
    style: DuoPanelStyle,
    accentColor: Color,
    night: Boolean,
    is24Hour: Boolean,
    modifier: Modifier
) {
    val accent = if (night) StandByNightText else accentColor
    val ink = if (night) StandByNightText else StandByTextPrimary
    val muted = if (night) StandByNightTextMuted else StandByTextMuted
    val locale = LocalLocale.current.platformLocale
    val minimal = style == DuoPanelStyle.MINIMAL
    val agenda = style == DuoPanelStyle.AGENDA
    val today = month.days.firstOrNull { it.isToday }?.dayOfMonth ?: 1
    var chosen by rememberSaveable(month.yearMonth, today) { mutableIntStateOf(today) }
    val day = chosen.coerceIn(1, month.yearMonth.lengthOfMonth())
    var details by rememberSaveable(month.yearMonth, day) { mutableStateOf(false) }
    val events = loaded?.eventsByDay?.get(day).orEmpty()
    val dateLabel = month.yearMonth.atDay(day).format(DateTimeFormatter.ofPattern("EEE, MMM d", locale))
    val zone = ZoneId.systemDefault()

    @Composable
    fun eventRow(event: CalendarEventItem) {
        val time = CalendarLogic.formatEventTime(event, month.yearMonth.atDay(day).atStartOfDay(zone)
            .toInstant().toEpochMilli(), is24Hour, locale, zone)
        Column(Modifier.fillMaxWidth()) {
            Text(time, color = accent, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 1)
            Text(event.displayTitle, color = ink, fontSize = 14.sp, lineHeight = 18.sp,
                fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }

    if (details) {
        AlertDialog(
            onDismissRequest = { details = false },
            title = { Text(dateLabel, color = ink) },
            containerColor = if (night) Color.Black else Color(0xFF141925),
            text = {
                if (events.isEmpty()) Text("No events", color = muted)
                else LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(events) { eventRow(it) }
                }
            },
            confirmButton = { TextButton(onClick = { details = false }) { Text("Done", color = accent) } }
        )
    }

    val shape = RoundedCornerShape(20.dp)
    val card = if (minimal || night) Modifier else Modifier.background(Color(0xFF101520), shape)
        .border(1.dp, accent.copy(alpha = 0.2f), shape)
    BoxWithConstraints(modifier.widthIn(max = 620.dp).fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp)
        .then(card).padding(12.dp)) {
        val split = agenda && maxWidth >= 360.dp
        val weeks = month.days.chunked(7)
        val tight = maxHeight < 230.dp
        val heading = if (tight) 14.sp else 18.sp

        @Composable
        fun grid(mod: Modifier) {
            Column(mod) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(month.monthLabel, Modifier.weight(1f), color = if (minimal) ink else accent,
                        fontSize = heading, lineHeight = heading * 1.2f, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (minimal) {
                        val count = loaded?.eventsByDay?.get(today).orEmpty().size
                        Text("$count today", Modifier.background(accent.copy(alpha = 0.14f), CircleShape)
                            .padding(horizontal = 8.dp, vertical = 2.dp), color = accent, fontSize = 11.sp,
                            lineHeight = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Row(Modifier.fillMaxWidth().weight(0.85f)) {
                    month.weekdayLabels.forEach {
                        Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(it, color = muted, fontSize = 11.sp, lineHeight = 13.sp)
                        }
                    }
                }
                weeks.forEach { week ->
                    Row(Modifier.fillMaxWidth().weight(1f)) {
                        week.forEach { cell ->
                            val number = cell.dayOfMonth
                            val active = cell.isCurrentMonth && number == day
                            val action = if (!cell.isCurrentMonth) Modifier else Modifier
                                .semantics {
                                    selected = active
                                    contentDescription = "${month.monthLabel} $number" +
                                        (if (cell.isToday) ", today" else "") +
                                        (if (cell.hasEvent) ", has events" else "")
                                }.clickable {
                                    chosen = number
                                    if (!agenda || active) details = true
                                }
                            Box(Modifier.weight(1f).fillMaxSize().then(action), contentAlignment = Alignment.Center) {
                                if (active) {
                                    Box(Modifier.size(30.dp).background(accent.copy(alpha = 0.22f), CircleShape))
                                }
                                if (cell.isCurrentMonth || !minimal) {
                                    BasicText(number.toString(), Modifier.padding(bottom = 3.dp),
                                        style = TextStyle(
                                            color = when {
                                                !cell.isCurrentMonth -> muted.copy(alpha = 0.45f)
                                                active || cell.isToday -> accent
                                                else -> ink
                                            },
                                            fontWeight = if (active || cell.isToday) FontWeight.Bold else FontWeight.Normal
                                        ), maxLines = 1, autoSize = TextAutoSize.StepBased(7.sp, if (minimal) 18.sp else 15.sp))
                                }
                                if (cell.hasEvent && cell.isCurrentMonth) {
                                    Box(Modifier.align(Alignment.BottomCenter).size(3.dp).background(accent, CircleShape))
                                }
                            }
                        }
                    }
                }
            }
        }

        @Composable
        fun dayAgenda(mod: Modifier) {
            val limit = if (split) ((maxHeight.value - 32) / 44).toInt().coerceAtLeast(1) else 1
            Column(mod.clickable { details = true }.padding(4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("$dateLabel · ${events.size}", color = ink, fontSize = 14.sp, lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold, maxLines = 1)
                if (events.isEmpty()) Text("No events", fontSize = 13.sp, color = muted)
                else events.take(limit).forEach { eventRow(it) }
            }
        }

        if (split) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                grid(Modifier.weight(1.4f))
                dayAgenda(Modifier.weight(1f))
            }
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                grid(Modifier.weight(1f))
                if (agenda) {
                    dayAgenda(Modifier.fillMaxWidth())
                } else if (!minimal && !tight) {
                    val next = loaded?.nextEvent
                    val label = if (next == null) "No upcoming events" else {
                        val time = CalendarLogic.formatEventTime(next, System.currentTimeMillis(), is24Hour, locale, zone)
                        "$time  ·  ${next.displayTitle}"
                    }
                    Text(label, color = muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
