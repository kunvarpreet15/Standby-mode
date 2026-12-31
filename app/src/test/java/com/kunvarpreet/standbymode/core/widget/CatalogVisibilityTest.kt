package com.kunvarpreet.standbymode.core.widget

import com.kunvarpreet.standbymode.AppScreen
import com.kunvarpreet.standbymode.core.display.DisplaySpace
import org.junit.Assert.assertEquals
import org.junit.Test

class CatalogVisibilityTest {
    @Test fun catalogMatchesOriginalObserverRulesForEveryPanePair() {
        for (left in DuoWidgetType.entries) for (right in DuoWidgetType.entries) {
            for (screen in AppScreen.entries) for (page in DisplaySpace.entries) {
                for (foreground in listOf(true, false)) for (enabled in listOf(true, false)) {
                    val active = foreground && screen == AppScreen.CLOCK
                    fun duo(type: DuoWidgetType) = page == DisplaySpace.DUO_LAYOUT && (left == type || right == type)
                    with(DuoWidgetPolicy) {
                        assertEquals(active && enabled && (page == DisplaySpace.FULLSCREEN_CLOCK || duo(DuoWidgetType.MEDIA)),
                            isMediaVisible(enabled, screen, foreground, page, left, right))
                        assertEquals(active && (enabled || duo(DuoWidgetType.BATTERY_STATUS) || duo(DuoWidgetType.SYSTEM_DASHBOARD)),
                            isBatteryObservationNeeded(enabled, false, false, screen, foreground, page, left, right))
                        assertEquals(active && ((enabled && duo(DuoWidgetType.CALENDAR)) || duo(DuoWidgetType.SCHEDULE)),
                            isCalendarVisible(enabled, screen, foreground, page, left, right))
                        assertEquals(active && enabled && duo(DuoWidgetType.WEATHER),
                            isWeatherVisible(enabled, screen, foreground, page, left, right))
                        assertEquals(active && enabled && (page == DisplaySpace.PHOTO_FRAME || duo(DuoWidgetType.PHOTO_FRAME)),
                            isPhotoFrameVisible(enabled, screen, foreground, page, left, right))
                    }
                }
            }
        }
    }
}
