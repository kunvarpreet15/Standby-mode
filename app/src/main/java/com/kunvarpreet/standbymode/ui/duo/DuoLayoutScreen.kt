package com.kunvarpreet.standbymode.ui.duo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kunvarpreet.standbymode.core.battery.BatteryState
import com.kunvarpreet.standbymode.core.calendar.CalendarAgendaUiState
import com.kunvarpreet.standbymode.core.configuration.ClockAppearanceConfig
import com.kunvarpreet.standbymode.core.configuration.ActivePanes
import com.kunvarpreet.standbymode.core.configuration.DashboardLayout
import com.kunvarpreet.standbymode.core.configuration.DisplayProfile
import com.kunvarpreet.standbymode.core.widget.BatteryStyle
import com.kunvarpreet.standbymode.core.widget.DuoWidgetType
import com.kunvarpreet.standbymode.core.configuration.PaneCell
import com.kunvarpreet.standbymode.core.widget.DuoWidgetPolicy
import com.kunvarpreet.standbymode.core.configuration.WidgetInstanceConfig
import com.kunvarpreet.standbymode.core.media.MediaWidgetUiState
import com.kunvarpreet.standbymode.core.preferences.ClockFaceType
import com.kunvarpreet.standbymode.core.preferences.ClockThemePalette
import com.kunvarpreet.standbymode.core.preferences.UserClockPreferences
import com.kunvarpreet.standbymode.core.time.FormattedTime
import com.kunvarpreet.standbymode.core.time.TimeFormatter
import com.kunvarpreet.standbymode.core.weather.WeatherUiState
import com.kunvarpreet.standbymode.core.widget.DuoClockStyle
import com.kunvarpreet.standbymode.core.widget.DuoPanelStyle
import com.kunvarpreet.standbymode.core.widget.WidgetCatalog
import com.kunvarpreet.standbymode.core.widget.duoClockStyle
import com.kunvarpreet.standbymode.core.widget.panelStyle
import com.kunvarpreet.standbymode.ui.battery.BatteryWidgetView
import com.kunvarpreet.standbymode.ui.calendar.CalendarMiniWidget
import com.kunvarpreet.standbymode.ui.calendar.ScheduleWidget
import com.kunvarpreet.standbymode.ui.system.LiveDashboard
import com.kunvarpreet.standbymode.ui.clock.AnalogClockDialView
import com.kunvarpreet.standbymode.ui.clock.BatteryStatusPill
import com.kunvarpreet.standbymode.ui.clock.BoldDigitalClockView
import com.kunvarpreet.standbymode.ui.clock.DatePill
import com.kunvarpreet.standbymode.ui.clock.RetroFlipClockView
import com.kunvarpreet.standbymode.ui.media.MediaMiniWidget
import com.kunvarpreet.standbymode.ui.photoframe.PhotoFrameWidget
import com.kunvarpreet.standbymode.ui.theme.StandByBorder
import com.kunvarpreet.standbymode.ui.theme.StandByNightSurface
import com.kunvarpreet.standbymode.ui.theme.StandByNightText
import com.kunvarpreet.standbymode.ui.theme.StandByNightTextMuted
import com.kunvarpreet.standbymode.ui.theme.StandBySurfaceCard
import com.kunvarpreet.standbymode.ui.theme.StandByTextMuted
import com.kunvarpreet.standbymode.ui.theme.StandByTextPrimary
import com.kunvarpreet.standbymode.ui.weather.WeatherMiniWidget

/**
 * Duo Layout Screen displaying two independently navigable vertical widget stacks:
 * - Left Pane Stack: Supports Clock, Calendar, Weather, Battery, and Media widgets (default: Clock).
 * - Right Pane Stack: Supports Media, Calendar, Weather, Battery, and Clock widgets (default: Media if enabled, else Battery).
 *
 * Automatically adapts between side-by-side landscape layout and stacked vertical portrait fallback.
 */
@Composable
internal fun DuoLayoutScreen(
    modifier: Modifier = Modifier,
    preferences: UserClockPreferences,
    formattedTime: FormattedTime,
    batteryState: BatteryState,
    mediaWidgetUiState: MediaWidgetUiState,
    calendarUiState: CalendarAgendaUiState = CalendarAgendaUiState.Loading,
    weatherUiState: WeatherUiState = WeatherUiState.Loading,
    panes: ActivePanes,
    visible: DuoWidgetPolicy.VisibleWidgets,
    onEditPane: (String) -> Unit = {},
    onPaneWidgetChanged: (String, String) -> Unit = { _, _ -> },
    onMediaPlayPause: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaSeek: (Long) -> Unit,
    onOpenMediaPermissionSettings: () -> Unit,
    onOpenCalendarPermissionSettings: () -> Unit = {},
    onCalendarRetry: () -> Unit = {},
    onOpenWeatherPermissionSettings: () -> Unit = {},
    onWeatherRetry: () -> Unit = {},
    onLaunchPhotoPicker: () -> Unit = {},
    onOpenFullscreenPhotoFrame: (() -> Unit)? = null,
    onOpenSettings: () -> Unit
) {
    val palette = ClockThemePalette.resolve(
        isNightMode = preferences.isNightModeEnabled,
        selectedAccent = preferences.accentColor
    )

    val quad = panes.layout == DisplayProfile.LAYOUT_QUAD
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .semantics {
                contentDescription = if (quad) "Quad layout, two rows and two columns"
                    else "Duo Layout with independent vertical widget stacks"
            }
    ) {
        val isLandscape = maxWidth > maxHeight
        val gap = DashboardLayout.GAP.dp
        val footer = DashboardLayout.FOOTER.dp
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val compact = quad && ((maxWidth - gap * 3) / 2 < 300.dp * scale ||
            (maxHeight - gap * 2 - footer) / 2 < 280.dp * scale)
        val dividerColor = if (preferences.isNightModeEnabled) {
            StandByNightSurface
        } else {
            StandByBorder.copy(alpha = 0.5f)
        }

        @Composable
        fun PaneHost(cell: PaneCell, modifier: Modifier, editAlignment: Alignment) {
            key(panes.layout, cell.id) {
                DuoWidgetStackView(
                    pane = cell.pane,
                    onEdit = { onEditPane(cell.id) },
                    onWidgetSelected = { onPaneWidgetChanged(cell.id, it) },
                    paneLabel = if (isLandscape) cell.landscapeLabel else cell.portraitLabel,
                    isPortrait = !quad && !isLandscape,
                    editAlignment = editAlignment,
                    accentColor = palette.accentColor,
                    isNightMode = preferences.isNightModeEnabled,
                    modifier = modifier
                ) { widget ->
                    key(widget.instanceId) {
                        DuoWidgetRenderer(
                            widget = widget,
                            preferences = preferences,
                            formattedTime = formattedTime,
                            batteryState = batteryState,
                            palette = palette,
                            mediaWidgetUiState = mediaWidgetUiState,
                            calendarUiState = calendarUiState,
                            weatherUiState = weatherUiState,
                            compact = compact,
                            isWidgetActive = visible.panesVisible && cell.selected?.instanceId == widget.instanceId &&
                                (widget.widgetType != DuoWidgetType.PHOTO_FRAME || panes.animatePhoto(cell.id)),
                            onMediaPlayPause = onMediaPlayPause,
                            onMediaPrevious = onMediaPrevious,
                            onMediaNext = onMediaNext,
                            onMediaSeek = onMediaSeek,
                            onOpenMediaPermissionSettings = onOpenMediaPermissionSettings,
                            onOpenCalendarPermissionSettings = onOpenCalendarPermissionSettings,
                            onCalendarRetry = onCalendarRetry,
                            onOpenWeatherPermissionSettings = onOpenWeatherPermissionSettings,
                            onWeatherRetry = onWeatherRetry,
                            onLaunchPhotoPicker = onLaunchPhotoPicker,
                            onOpenFullscreenPhotoFrame = onOpenFullscreenPhotoFrame,
                            onOpenSettings = onOpenSettings,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        if (quad) {
            val surface = if (preferences.isNightModeEnabled) StandByNightSurface else StandBySurfaceCard
            Column(
                Modifier.fillMaxSize().padding(start = gap, end = gap, top = gap, bottom = footer),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                panes.cells.chunked(2).forEachIndexed { row, cells ->
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        cells.forEachIndexed { column, cell ->
                            PaneHost(cell, Modifier.weight(1f).fillMaxHeight()
                                .clip(RoundedCornerShape(20.dp)).background(surface)
                                .semantics {
                                    isTraversalGroup = true
                                    traversalIndex = (row * 2 + column).toFloat()
                                }, Alignment.BottomEnd)
                        }
                    }
                }
            }
            return@BoxWithConstraints
        }

        // Duo geometry stays local to this adapter. Every cell uses the same stack host.
        val (first, second) = panes.cells
        if (isLandscape) {
            Row(
                Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PaneHost(first, Modifier.weight(1f).fillMaxHeight(), Alignment.BottomStart)
                Box(Modifier.width(1.dp).fillMaxHeight(0.65f).background(dividerColor))
                PaneHost(second, Modifier.weight(1f).fillMaxHeight(), Alignment.BottomEnd)
            }
        } else {
            Column(
                Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PaneHost(first, Modifier.weight(1.15f).fillMaxWidth(), Alignment.BottomEnd)
                Box(Modifier.height(1.dp).fillMaxWidth(0.65f).background(dividerColor))
                PaneHost(second, Modifier.weight(0.85f).fillMaxWidth(), Alignment.BottomEnd)
            }
        }
    }
}

/**
 * Reusable content renderer delegating to the corresponding built-in widget composable.
 */
@Composable
fun DuoWidgetRenderer(
    modifier: Modifier = Modifier,
    widget: WidgetInstanceConfig,
    preferences: UserClockPreferences,
    formattedTime: FormattedTime,
    batteryState: BatteryState,
    palette: ClockThemePalette,
    mediaWidgetUiState: MediaWidgetUiState,
    calendarUiState: CalendarAgendaUiState = CalendarAgendaUiState.Loading,
    weatherUiState: WeatherUiState = WeatherUiState.Loading,
    onMediaPlayPause: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaSeek: (Long) -> Unit,
    onOpenMediaPermissionSettings: () -> Unit,
    onOpenCalendarPermissionSettings: () -> Unit = {},
    onCalendarRetry: () -> Unit = {},
    onOpenWeatherPermissionSettings: () -> Unit = {},
    onWeatherRetry: () -> Unit = {},
    isWidgetActive: Boolean = false,
    compact: Boolean = false,
    onLaunchPhotoPicker: () -> Unit = {},
    onOpenFullscreenPhotoFrame: (() -> Unit)? = null,
    onOpenSettings: () -> Unit
) {
    if (compact) {
        when (widget.widgetType) {
            DuoWidgetType.MEDIA -> return CompactMedia(mediaWidgetUiState, palette,
                onMediaPlayPause, onMediaPrevious, onMediaNext,
                onOpenMediaPermissionSettings)
            DuoWidgetType.WEATHER -> return CompactWeather(weatherUiState, palette,
                onOpenWeatherPermissionSettings, onWeatherRetry)
            DuoWidgetType.CALENDAR, DuoWidgetType.SCHEDULE -> return CompactAgenda(
                calendarUiState, preferences, palette, widget, onOpenCalendarPermissionSettings, onCalendarRetry)
            DuoWidgetType.PHOTO_FRAME -> if (preferences.photoFrameUris.isEmpty()) {
                return CompactAction("Photo Frame", "Choose photos", palette, onLaunchPhotoPicker)
            }
            else -> Unit
        }
    }
    when (WidgetCatalog.definition(widget.widgetType)) {
        null -> Text("Widget unavailable", color = palette.accentColor, modifier = modifier)
        WidgetCatalog.CLOCK -> {
            val appearance = widget.clockAppearance ?: ClockAppearanceConfig()
            DuoClockPane(
                style = widget.duoClockStyle,
                preferences = appearance.applyTo(preferences).let {
                    if (compact) it.copy(showDate = false, showBatteryStatus = false) else it
                },
                appearance = appearance,
                formattedTime = TimeFormatter.format(formattedTime.timestamp,
                    is24Hour = appearance.use24HourFormat, showSeconds = appearance.showSeconds),
                batteryState = batteryState,
                palette = ClockThemePalette.resolve(preferences.isNightModeEnabled, appearance.accentColor),
                modifier = modifier
            )
        }
        WidgetCatalog.BATTERY -> {
            BatteryWidgetView(
                style = WidgetCatalog.batteryStyle(widget).let {
                    if (compact && it == BatteryStyle.ORIGINAL) BatteryStyle.MINIMAL else it
                },
                batteryState = batteryState,
                accentColor = palette.accentColor,
                isNightMode = preferences.isNightModeEnabled,
                modifier = modifier
            )
        }
        WidgetCatalog.MEDIA -> {
            DuoSecondaryPane(
                style = widget.panelStyle,
                preferences = preferences.copy(showMediaPlayer = true),
                palette = palette,
                mediaWidgetUiState = mediaWidgetUiState,
                onMediaPlayPause = onMediaPlayPause,
                onMediaPrevious = onMediaPrevious,
                onMediaNext = onMediaNext,
                onMediaSeek = onMediaSeek,
                onOpenMediaPermissionSettings = onOpenMediaPermissionSettings,
                onOpenSettings = onOpenSettings,
                modifier = modifier
            )
        }
        WidgetCatalog.SYSTEM_DASHBOARD -> LiveDashboard(
            isWidgetActive, batteryState, widget.panelStyle, palette.accentColor,
            preferences.isNightModeEnabled, modifier
        )
        WidgetCatalog.SCHEDULE -> ScheduleWidget(
            uiState = calendarUiState,
            style = widget.panelStyle,
            accentColor = palette.accentColor,
            isNightMode = preferences.isNightModeEnabled,
            is24Hour = preferences.is24Hour,
            onOpenPermissionSettings = onOpenCalendarPermissionSettings,
            onRetry = onCalendarRetry,
            modifier = modifier
        )
        WidgetCatalog.CALENDAR -> {
            CalendarMiniWidget(
                style = widget.panelStyle,
                uiState = calendarUiState,
                accentColor = palette.accentColor,
                isNightMode = preferences.isNightModeEnabled,
                is24Hour = preferences.is24Hour,
                onOpenPermissionSettings = onOpenCalendarPermissionSettings,
                onRetry = onCalendarRetry,
                modifier = modifier
            )
        }
        WidgetCatalog.WEATHER -> {
            WeatherMiniWidget(
                uiState = weatherUiState,
                accentColor = palette.accentColor,
                isNightMode = preferences.isNightModeEnabled,
                onOpenPermissionSettings = onOpenWeatherPermissionSettings,
                onRetry = onWeatherRetry,
                modifier = modifier
            )
        }
        WidgetCatalog.PHOTOS -> {
            PhotoFrameWidget(
                photoUris = preferences.photoFrameUris,
                isSlideshowActive = isWidgetActive,
                isNightMode = preferences.isNightModeEnabled,
                accentColor = palette.accentColor,
                onChoosePhotos = onLaunchPhotoPicker,
                onOpenFullscreen = onOpenFullscreenPhotoFrame,
                modifier = modifier
            )
        }
    }
}

/**
 * Clock panel for Duo Layout: displays the active persistent clock face
 * scaled appropriately for panel bounds, along with optional Date and Battery status pills.
 */
@Composable
fun DuoClockPane(
    preferences: UserClockPreferences,
    formattedTime: FormattedTime,
    batteryState: BatteryState,
    palette: ClockThemePalette,
    modifier: Modifier = Modifier,
    appearance: ClockAppearanceConfig = ClockAppearanceConfig(),
    style: DuoClockStyle = DuoClockStyle.ORIGINAL
) {
    val showDatePill = !style.hasOwnDate && preferences.showDate && formattedTime.formattedDate.isNotBlank()
    Box(
        modifier = modifier
            .semantics {
                contentDescription = "Clock panel showing ${preferences.clockFace.displayName}"
            }
    ) {
        // Top-Start: Date Capsule and Battery Status Pill
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 12.dp, top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showDatePill) {
                DatePill(
                    dateText = formattedTime.formattedDate,
                    isNightMode = preferences.isNightModeEnabled
                )
            }

            if (preferences.showBatteryStatus && batteryState.isAvailable) {
                BatteryStatusPill(
                    batteryState = batteryState,
                    accentColor = palette.accentColor,
                    isNightMode = preferences.isNightModeEnabled
                )
            }
        }

        // Center: Active Clock Face scaled to panel bounds
        val hasTopPills = showDatePill ||
                (preferences.showBatteryStatus && batteryState.isAvailable)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = if (hasTopPills) 28.dp else 0.dp),
            contentAlignment = Alignment.Center
        ) {
            DuoClockFace(
                style = style,
                appearance = appearance,
                formattedTime = formattedTime,
                accentColor = palette.accentColor,
                isNightMode = preferences.isNightModeEnabled
            )
        }
    }
}

@Composable
internal fun DuoClockFace(
    appearance: ClockAppearanceConfig,
    formattedTime: FormattedTime,
    accentColor: Color,
    isNightMode: Boolean = false,
    style: DuoClockStyle = DuoClockStyle.ORIGINAL
) {
    val modifier = Modifier.fillMaxSize(appearance.size.fraction)
    if (style.family == appearance.clockFaceType && DuoClockStyle.ENABLED) {
        StyledClock(style, appearance, formattedTime, accentColor, isNightMode, modifier)
        return
    }
    val fontFamily = duoClockFontFamily(appearance.fontFamily)
    when (appearance.clockFaceType) {
        ClockFaceType.BOLD_DIGITAL -> {
            BoldDigitalClockView(
                hours = formattedTime.hours,
                minutes = formattedTime.minutes,
                seconds = if (appearance.showSeconds) formattedTime.seconds else null,
                amPm = formattedTime.amPm,
                accentColor = accentColor,
                isNightMode = isNightMode,
                modifier = modifier,
                fontFamily = fontFamily
            )
        }
        ClockFaceType.ANALOG -> {
            val hourInt = formattedTime.hours.toIntOrNull() ?: 0
            val minInt = formattedTime.minutes.toIntOrNull() ?: 0
            val secInt = formattedTime.seconds?.toIntOrNull()

            AnalogClockDialView(
                hours = hourInt,
                minutes = minInt,
                seconds = secInt,
                showSeconds = appearance.showSeconds,
                accentColor = accentColor,
                isNightMode = isNightMode,
                modifier = modifier
            )
        }
        ClockFaceType.RETRO_FLIP -> {
            RetroFlipClockView(
                textColor = accentColor,
                hours = formattedTime.hours,
                minutes = formattedTime.minutes,
                isNightMode = isNightMode,
                modifier = modifier,
                fontFamily = fontFamily
            )
        }
    }
}

/**
 * Media secondary panel: displays MediaMiniWidget when enabled or quiet empty state when disabled.
 */
@Composable
fun DuoSecondaryPane(
    preferences: UserClockPreferences,
    palette: ClockThemePalette,
    mediaWidgetUiState: MediaWidgetUiState,
    onMediaPlayPause: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaSeek: (Long) -> Unit,
    onOpenMediaPermissionSettings: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    style: DuoPanelStyle = DuoPanelStyle.ORIGINAL
) {
    Box(
        modifier = modifier
            .semantics {
                contentDescription = if (preferences.showMediaPlayer) {
                    "Media widget panel"
                } else {
                    "Secondary panel empty state"
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (preferences.showMediaPlayer) {
            MediaMiniWidget(
                style = style,
                uiState = mediaWidgetUiState,
                isNightMode = preferences.isNightModeEnabled,
                accentColor = palette.accentColor,
                onPlayPause = onMediaPlayPause,
                onPrevious = onMediaPrevious,
                onNext = onMediaNext,
                onSeek = onMediaSeek,
                onOpenPermissionSettings = onOpenMediaPermissionSettings,
                modifier = Modifier.padding(8.dp)
            )
        } else {
            DuoDisabledPanelCard(
                isNightMode = preferences.isNightModeEnabled,
                accentColor = palette.accentColor,
                onOpenSettings = onOpenSettings
            )
        }
    }
}

/**
 * Quiet, restrained secondary panel empty state shown when panel content (media) is disabled in Settings.
 */
@Composable
fun DuoDisabledPanelCard(
    isNightMode: Boolean,
    accentColor: Color,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val surfaceColor = if (isNightMode) StandByNightSurface else StandBySurfaceCard
    val borderColor = if (isNightMode) StandByNightSurface else StandByBorder
    val primaryTextColor = if (isNightMode) StandByNightText else StandByTextPrimary
    val mutedTextColor = if (isNightMode) StandByNightTextMuted else StandByTextMuted
    val actionColor = if (isNightMode) StandByNightText else accentColor

    Surface(
        modifier = modifier
            .widthIn(min = 260.dp, max = 380.dp)
            .padding(16.dp),
        shape = RoundedCornerShape(20.dp),
        color = surfaceColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp, horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "SECONDARY PANEL",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
                color = mutedTextColor
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "No Widget Enabled",
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = primaryTextColor
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Turn on the Media Player in Settings to display playback controls here.",
                fontSize = 13.sp,
                color = mutedTextColor,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            )
            Spacer(modifier = Modifier.height(14.dp))
            TextButton(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, borderColor)
            ) {
                Text(
                    text = "Open Settings",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = actionColor
                )
            }
        }
    }
}
