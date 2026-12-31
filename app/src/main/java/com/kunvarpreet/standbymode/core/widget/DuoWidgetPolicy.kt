package com.kunvarpreet.standbymode.core.widget

import com.kunvarpreet.standbymode.AppScreen
import com.kunvarpreet.standbymode.core.activation.LaunchSource
import com.kunvarpreet.standbymode.core.display.DisplaySpace

/**
 * Pure policy rules governing Duo Layout widget stack availability,
 * deterministic initial selections, fallback recovery, and observer visibility decisions.
 */
object DuoWidgetPolicy {
    /** Only committed, selected instances contribute. Adjacent pager pages may be composed. */
    internal class VisibleWidgets(
        currentScreen: AppScreen,
        foreground: Boolean,
        private val space: DisplaySpace,
        selected: List<DuoWidgetType>
    ) {
        private val active = foreground && currentScreen == AppScreen.CLOCK
        val panesVisible = active && space == DisplaySpace.DUO_LAYOUT
        private val types = if (panesVisible) selected else emptyList()
        private fun needs(source: WidgetCatalog.Source) = types.any { WidgetCatalog.definition(it)?.source == source }

        fun media(enabled: Boolean) = active && enabled &&
            (space == DisplaySpace.FULLSCREEN_CLOCK || needs(WidgetCatalog.Source.MEDIA))

        fun battery(pill: Boolean, keepAwake: Boolean, autoActivate: Boolean, source: LaunchSource) =
            active && (pill || keepAwake || autoActivate || source == LaunchSource.AUTO_ACTIVATED ||
                needs(WidgetCatalog.Source.BATTERY) || needs(WidgetCatalog.Source.SYSTEM))

        fun calendar(enabled: Boolean) = types.any {
            if (it == DuoWidgetType.SCHEDULE) WidgetCatalog.SCHEDULE_ENABLED
            else enabled && WidgetCatalog.definition(it)?.source == WidgetCatalog.Source.CALENDAR
        }

        fun weather(enabled: Boolean) = enabled && needs(WidgetCatalog.Source.WEATHER)

        fun fullscreenPhotos(enabled: Boolean) = active && enabled && space == DisplaySpace.PHOTO_FRAME

        fun photos(enabled: Boolean) = fullscreenPhotos(enabled) || (enabled && needs(WidgetCatalog.Source.PHOTOS))
    }

    /**
     * Resolves the list of available widgets for a given pane based on whether media player, calendar, weather, and photo frame are enabled.
     * Index 0 always corresponds to the fresh-launch default for that pane.
     */
    fun getAvailableWidgets(
        isLeftPane: Boolean,
        showMediaPlayer: Boolean,
        showCalendarAgenda: Boolean = false,
        showWeatherWidget: Boolean = false,
        showPhotoFrame: Boolean = false
    ): List<DuoWidgetType> {
        return if (isLeftPane) {
            buildList {
                add(DuoWidgetType.CLOCK)
                if (showCalendarAgenda) add(DuoWidgetType.CALENDAR)
                if (showWeatherWidget) add(DuoWidgetType.WEATHER)
                add(DuoWidgetType.BATTERY_STATUS)
                if (showPhotoFrame) add(DuoWidgetType.PHOTO_FRAME)
                if (showMediaPlayer) add(DuoWidgetType.MEDIA)
            }
        } else {
            buildList {
                if (showMediaPlayer) {
                    add(DuoWidgetType.MEDIA)
                    if (showPhotoFrame) add(DuoWidgetType.PHOTO_FRAME)
                    if (showCalendarAgenda) add(DuoWidgetType.CALENDAR)
                    if (showWeatherWidget) add(DuoWidgetType.WEATHER)
                    add(DuoWidgetType.BATTERY_STATUS)
                    add(DuoWidgetType.CLOCK)
                } else {
                    if (showPhotoFrame) add(DuoWidgetType.PHOTO_FRAME)
                    add(DuoWidgetType.BATTERY_STATUS)
                    if (showCalendarAgenda) add(DuoWidgetType.CALENDAR)
                    if (showWeatherWidget) add(DuoWidgetType.WEATHER)
                    add(DuoWidgetType.CLOCK)
                }
            }
        }
    }

    /**
     * Resolves the deterministic fresh-install default widget for a given pane.
     */
    fun getDefaultWidget(
        isLeftPane: Boolean,
        showMediaPlayer: Boolean,
        showCalendarAgenda: Boolean = false,
        showWeatherWidget: Boolean = false,
        showPhotoFrame: Boolean = false
    ): DuoWidgetType {
        return if (isLeftPane) {
            DuoWidgetType.CLOCK
        } else {
            if (showMediaPlayer) DuoWidgetType.MEDIA else DuoWidgetType.BATTERY_STATUS
        }
    }

    /**
     * Ensures a pane's selected widget remains valid when available entries change.
     * Preserves current selection if still valid; otherwise falls back to pane default or first valid entry.
     */
    fun resolveValidSelection(
        current: DuoWidgetType,
        available: List<DuoWidgetType>,
        default: DuoWidgetType
    ): DuoWidgetType {
        if (available.isEmpty()) return DuoWidgetType.CLOCK
        if (available.contains(current)) return current
        if (available.contains(default)) return default
        return available.first()
    }

    // Compatibility entry points for callers that still supply a Duo pair.
    fun isMediaVisible(
        isPreferenceEnabled: Boolean,
        currentScreen: AppScreen,
        isActivityForeground: Boolean,
        displaySpace: DisplaySpace,
        leftPaneWidget: DuoWidgetType,
        rightPaneWidget: DuoWidgetType
    ): Boolean = VisibleWidgets(
        currentScreen, isActivityForeground, displaySpace, listOf(leftPaneWidget, rightPaneWidget)
    ).media(isPreferenceEnabled)

    fun isBatteryObservationNeeded(
        showBatteryStatusPref: Boolean,
        keepScreenAwakePref: Boolean = false,
        autoActivatePref: Boolean = false,
        currentScreen: AppScreen,
        isActivityForeground: Boolean,
        displaySpace: DisplaySpace,
        leftPaneWidget: DuoWidgetType,
        rightPaneWidget: DuoWidgetType,
        launchSource: LaunchSource = LaunchSource.MANUAL
    ): Boolean = VisibleWidgets(
        currentScreen, isActivityForeground, displaySpace, listOf(leftPaneWidget, rightPaneWidget)
    ).battery(showBatteryStatusPref, keepScreenAwakePref, autoActivatePref, launchSource)

    fun isCalendarVisible(
        isPreferenceEnabled: Boolean,
        currentScreen: AppScreen,
        isActivityForeground: Boolean,
        displaySpace: DisplaySpace,
        leftPaneWidget: DuoWidgetType,
        rightPaneWidget: DuoWidgetType
    ): Boolean = VisibleWidgets(
        currentScreen, isActivityForeground, displaySpace, listOf(leftPaneWidget, rightPaneWidget)
    ).calendar(isPreferenceEnabled)

    fun isWeatherVisible(
        isPreferenceEnabled: Boolean,
        currentScreen: AppScreen,
        isActivityForeground: Boolean,
        displaySpace: DisplaySpace,
        leftPaneWidget: DuoWidgetType,
        rightPaneWidget: DuoWidgetType
    ): Boolean = VisibleWidgets(
        currentScreen, isActivityForeground, displaySpace, listOf(leftPaneWidget, rightPaneWidget)
    ).weather(isPreferenceEnabled)

    fun isPhotoFrameVisible(
        isPreferenceEnabled: Boolean,
        currentScreen: AppScreen,
        isActivityForeground: Boolean,
        displaySpace: DisplaySpace,
        leftPaneWidget: DuoWidgetType,
        rightPaneWidget: DuoWidgetType
    ): Boolean = VisibleWidgets(
        currentScreen, isActivityForeground, displaySpace, listOf(leftPaneWidget, rightPaneWidget)
    ).photos(isPreferenceEnabled)

    /**
     * Evaluates whether a specific Duo Layout pane's Photo Frame widget is actively visible.
     * Guaranteed to return true only when Photo Frame is enabled, the activity is in the foreground,
     * Duo Layout is the active display space, and the specified pane currently hosts PHOTO_FRAME.
     */
    fun isPanePhotoFrameVisible(
        isPreferenceEnabled: Boolean,
        currentScreen: AppScreen,
        isActivityForeground: Boolean,
        displaySpace: DisplaySpace,
        paneWidget: DuoWidgetType
    ): Boolean {
        if (!isPreferenceEnabled || !isActivityForeground || currentScreen != AppScreen.CLOCK) {
            return false
        }
        return displaySpace == DisplaySpace.DUO_LAYOUT && paneWidget == DuoWidgetType.PHOTO_FRAME
    }
}
