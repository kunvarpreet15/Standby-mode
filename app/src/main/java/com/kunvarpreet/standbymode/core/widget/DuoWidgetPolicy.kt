package com.kunvarpreet.standbymode.core.widget

import com.kunvarpreet.standbymode.AppScreen
import com.kunvarpreet.standbymode.core.activation.LaunchSource
import com.kunvarpreet.standbymode.core.display.DisplaySpace

/**
 * Pure policy rules governing Duo Layout widget stack availability,
 * deterministic initial selections, fallback recovery, and observer visibility decisions.
 */
object DuoWidgetPolicy {
    private fun needs(source: WidgetCatalog.Source, left: DuoWidgetType, right: DuoWidgetType) =
        WidgetCatalog.definition(left)?.source == source || WidgetCatalog.definition(right)?.source == source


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

    /**
     * Evaluates whether the MediaMiniWidget is actively visible on the user's screen.
     * Media session observation is started only when this returns true.
     */
    fun isMediaVisible(
        isPreferenceEnabled: Boolean,
        currentScreen: AppScreen,
        isActivityForeground: Boolean,
        displaySpace: DisplaySpace,
        leftPaneWidget: DuoWidgetType,
        rightPaneWidget: DuoWidgetType
    ): Boolean {
        if (!isPreferenceEnabled || currentScreen != AppScreen.CLOCK || !isActivityForeground) {
            return false
        }
        return when (displaySpace) {
            DisplaySpace.FULLSCREEN_CLOCK -> true
            DisplaySpace.DUO_LAYOUT -> {
                needs(WidgetCatalog.Source.MEDIA, leftPaneWidget, rightPaneWidget)
            }
            DisplaySpace.PHOTO_FRAME -> false
        }
    }

    /**
     * Evaluates whether battery broadcast observation is needed.
     * True if the small battery pill is enabled, keep screen awake is enabled (requiring power status),
     * auto-activation on charge is enabled, an automatic session needs unplug events,
     * or either Duo pane is displaying the dedicated battery widget.
     */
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
    ): Boolean {
        if (currentScreen != AppScreen.CLOCK || !isActivityForeground) {
            return false
        }
        if (showBatteryStatusPref || keepScreenAwakePref || autoActivatePref || launchSource == LaunchSource.AUTO_ACTIVATED) {
            return true
        }
        return displaySpace == DisplaySpace.DUO_LAYOUT && (
            needs(WidgetCatalog.Source.BATTERY, leftPaneWidget, rightPaneWidget) ||
                needs(WidgetCatalog.Source.SYSTEM, leftPaneWidget, rightPaneWidget)
        )
    }

    /**
     * Evaluates whether the Calendar & Agenda widget is actively visible on the user's screen.
     * Content observer registration and queries are active only when this returns true.
     */
    fun isCalendarVisible(
        isPreferenceEnabled: Boolean,
        currentScreen: AppScreen,
        isActivityForeground: Boolean,
        displaySpace: DisplaySpace,
        leftPaneWidget: DuoWidgetType,
        rightPaneWidget: DuoWidgetType
    ): Boolean {
        if (currentScreen != AppScreen.CLOCK || !isActivityForeground || displaySpace != DisplaySpace.DUO_LAYOUT) {
            return false
        }
        fun usesCalendar(type: DuoWidgetType): Boolean {
            if (WidgetCatalog.definition(type)?.source != WidgetCatalog.Source.CALENDAR) return false
            return if (type == DuoWidgetType.SCHEDULE) WidgetCatalog.SCHEDULE_ENABLED else isPreferenceEnabled
        }
        return usesCalendar(leftPaneWidget) || usesCalendar(rightPaneWidget)
    }

    /**
     * Evaluates whether the Weather & Forecast widget is actively visible on the user's screen.
     * Location and forecast queries are active only when this returns true.
     */
    fun isWeatherVisible(
        isPreferenceEnabled: Boolean,
        currentScreen: AppScreen,
        isActivityForeground: Boolean,
        displaySpace: DisplaySpace,
        leftPaneWidget: DuoWidgetType,
        rightPaneWidget: DuoWidgetType
    ): Boolean {
        if (!isPreferenceEnabled || currentScreen != AppScreen.CLOCK || !isActivityForeground) {
            return false
        }
        return displaySpace == DisplaySpace.DUO_LAYOUT && (
            needs(WidgetCatalog.Source.WEATHER, leftPaneWidget, rightPaneWidget)
        )
    }

    /**
     * Evaluates whether the Photo Frame widget is actively visible on the user's screen across any pane or space.
     * Slideshow intervals and image decoding are active only when this returns true.
     */
    fun isPhotoFrameVisible(
        isPreferenceEnabled: Boolean,
        currentScreen: AppScreen,
        isActivityForeground: Boolean,
        displaySpace: DisplaySpace,
        leftPaneWidget: DuoWidgetType,
        rightPaneWidget: DuoWidgetType
    ): Boolean {
        if (!isPreferenceEnabled || !isActivityForeground) {
            return false
        }
        if (currentScreen != AppScreen.CLOCK) {
            return false
        }
        return when (displaySpace) {
            DisplaySpace.PHOTO_FRAME -> true
            DisplaySpace.DUO_LAYOUT -> {
                needs(WidgetCatalog.Source.PHOTOS, leftPaneWidget, rightPaneWidget)
            }
            DisplaySpace.FULLSCREEN_CLOCK -> false
        }
    }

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
