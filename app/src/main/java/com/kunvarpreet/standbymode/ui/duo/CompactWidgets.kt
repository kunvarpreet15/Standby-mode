package com.kunvarpreet.standbymode.ui.duo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kunvarpreet.standbymode.core.calendar.CalendarAgendaUiState
import com.kunvarpreet.standbymode.core.calendar.CalendarLogic
import com.kunvarpreet.standbymode.core.configuration.WidgetInstanceConfig
import com.kunvarpreet.standbymode.core.media.MediaWidgetUiState
import com.kunvarpreet.standbymode.core.preferences.ClockThemePalette
import com.kunvarpreet.standbymode.core.preferences.UserClockPreferences
import com.kunvarpreet.standbymode.core.weather.WeatherLogic
import com.kunvarpreet.standbymode.core.weather.WeatherUiState
import com.kunvarpreet.standbymode.core.widget.DuoWidgetType
import com.kunvarpreet.standbymode.core.widget.panelStyle
import com.kunvarpreet.standbymode.ui.calendar.ScheduleWidget
import com.kunvarpreet.standbymode.ui.media.TransportControls
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// Keep tappable controls clear of the stack editor in the lower-right corner.
@Composable
private fun CompactContent(interactive: Boolean = false, content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val inset = if (interactive && maxWidth < 260.dp) 48.dp else 0.dp
        Column(
            Modifier.fillMaxSize().padding(horizontal = 8.dp).padding(bottom = inset),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) { content() }
    }
}

@Composable
private fun Line(text: String, palette: ClockThemePalette, highlight: Boolean = false) {
    Text(text, color = if (highlight) palette.accentColor else palette.primaryText,
        fontSize = if (highlight) 18.sp else 14.sp, lineHeight = if (highlight) 22.sp else 18.sp,
        fontWeight = if (highlight) FontWeight.Bold else FontWeight.Normal,
        maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
internal fun CompactAction(title: String, action: String, palette: ClockThemePalette, onClick: () -> Unit) {
    CompactContent(interactive = true) {
        Line(title, palette)
        TextButton(onClick = onClick) {
            Text(action, color = palette.accentColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun CompactMedia(
    state: MediaWidgetUiState, palette: ClockThemePalette, play: () -> Unit,
    previous: () -> Unit, next: () -> Unit, settings: () -> Unit
) {
    when (state) {
        MediaWidgetUiState.UnavailableAccess -> CompactAction("Media access", "Settings", palette, settings)
        MediaWidgetUiState.NoActiveMedia -> CompactContent { Line("No active media", palette) }
        is MediaWidgetUiState.ActiveSession -> CompactContent(interactive = true) {
            BoxWithConstraints {
                val showArtist = maxHeight >= 96.dp * LocalDensity.current.fontScale
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Line(state.info.displayTitle, palette, true)
                    if (showArtist && !state.info.artist.isNullOrBlank()) {
                        Line(state.info.displayArtist, palette)
                    }
                }
            }
            TransportControls(state.info, palette.primaryText, palette.accentColor, play, previous, next, expanded = true)
        }
    }
}

@Composable
internal fun CompactWeather(state: WeatherUiState, palette: ClockThemePalette, settings: () -> Unit, retry: () -> Unit) {
    when (state) {
        WeatherUiState.Loading -> CompactContent { Line("Loading weather", palette) }
        is WeatherUiState.PermissionRequired -> CompactAction("Location access", "Settings", palette, settings)
        is WeatherUiState.Loaded -> CompactContent {
            val forecast = state.forecast
            Line(forecast.location.localityName, palette)
            Line(WeatherLogic.formatTemperature(forecast.current.temperatureC), palette, true)
            Line(forecast.current.condition.description, palette)
            Line(WeatherLogic.formatHighLow(forecast.today.maxTempC, forecast.today.minTempC), palette)
        }
        else -> CompactAction("Weather unavailable", "Retry", palette, retry)
    }
}

@Composable
internal fun CompactAgenda(
    state: CalendarAgendaUiState, preferences: UserClockPreferences, palette: ClockThemePalette,
    widget: WidgetInstanceConfig, settings: () -> Unit, retry: () -> Unit
) {
    when (state) {
        CalendarAgendaUiState.Loading -> CompactContent { Line("Loading calendar", palette) }
        is CalendarAgendaUiState.PermissionRequired -> CompactAction("Calendar access", "Settings", palette, settings)
        is CalendarAgendaUiState.Error -> CompactAction("Calendar unavailable", "Retry", palette, retry)
        else -> if (widget.widgetType == DuoWidgetType.SCHEDULE) {
            ScheduleWidget(state, widget.panelStyle, palette.accentColor, isNightMode = palette.isNightMode,
                is24Hour = preferences.is24Hour)
        } else {
            val month = when (state) {
                is CalendarAgendaUiState.Loaded -> state.monthData
                is CalendarAgendaUiState.Empty -> state.monthData
            }
            val day = month.days.firstOrNull { it.isToday }?.dayOfMonth ?: 1
            val date = month.yearMonth.atDay(day)
            val event = (state as? CalendarAgendaUiState.Loaded)?.nextEvent
            CompactContent {
                val locale = LocalLocale.current.platformLocale
                Line(date.format(DateTimeFormatter.ofPattern("EEE, MMM d", locale)), palette, true)
                Line(event?.displayTitle ?: "No upcoming events", palette)
                if (event != null) {
                    val zone = ZoneId.systemDefault()
                    Line(CalendarLogic.formatEventTime(event, date.atStartOfDay(zone).toInstant().toEpochMilli(),
                        preferences.is24Hour, locale, zone), palette)
                }
            }
        }
    }
}
