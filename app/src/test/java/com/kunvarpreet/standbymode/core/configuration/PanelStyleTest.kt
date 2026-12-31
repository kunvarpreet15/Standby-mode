package com.kunvarpreet.standbymode.core.configuration

import com.kunvarpreet.standbymode.core.calendar.CalendarEventItem
import com.kunvarpreet.standbymode.core.calendar.CalendarLogic
import com.kunvarpreet.standbymode.core.widget.DuoPanelStyle
import com.kunvarpreet.standbymode.core.widget.DuoWidgetType
import com.kunvarpreet.standbymode.core.widget.panelStyle
import com.kunvarpreet.standbymode.core.widget.withPanelStyle
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.YearMonth
import java.time.ZoneId

class PanelStyleTest {
    private val media = DuoWidgetType.MEDIA
    private val calendar = DuoWidgetType.CALENDAR

    @Test fun choicesAreScopedAndUnknownStylesSurvive() {
        val unknown = WidgetInstanceConfig("a", media, customSettings = mapOf("appearance.style" to "future"))
        assertEquals(DuoPanelStyle.ORIGINAL, unknown.panelStyle)
        assertEquals(unknown, unknown.withPanelStyle(calendar, DuoPanelStyle.MINIMAL))
        assertEquals(unknown, unknown.withPanelStyle(media, DuoPanelStyle.AGENDA))
        val profile = DisplayProfile.createDefaultProfile().updatePane(PaneConfig.PANE_LEFT) {
            it.withWidgets(listOf(unknown))
        }
        assertEquals(profile, DisplayProfileSerializer.deserializeProfile(DisplayProfileSerializer.serializeProfile(profile)))
        assertEquals(emptyList<DuoPanelStyle>(), DuoPanelStyle.choices(DuoWidgetType.BATTERY_STATUS))
    }

    @Test fun roundTripAndResetPreserveSiblingAndSettings() {
        for (type in listOf(media, calendar)) {
            val original = WidgetInstanceConfig("first", type, customSettings = mapOf("other" to "keep"))
            val sibling = original.copy(instanceId = "second")
            for (style in DuoPanelStyle.choices(type)) {
                val styled = original.withPanelStyle(type, style)
                val id = PaneConfig.PANE_LEFT
                val profile = DisplayProfile.createDefaultProfile().updatePane(id) {
                    PaneConfig(id, listOf(styled, sibling)).withWidgets(listOf(sibling, styled))
                }
                val restored = DisplayProfileSerializer.deserializeProfile(DisplayProfileSerializer.serializeProfile(profile))
                val pane = restored.panes.getValue(id)
                assertEquals(sibling, pane.widgets.first())
                assertEquals(style, pane.activeWidget!!.panelStyle)
                assertEquals(original, pane.activeWidget!!.withPanelStyle(type, DuoPanelStyle.ORIGINAL))
            }
        }
    }

    @Test fun dayAgendaHandlesDstMonthBoundariesAndRepeatedIds() {
        val zone = ZoneId.of("America/New_York")
        val month = YearMonth.of(2026, 3)
        fun at(day: Int, hour: Int) = month.atDay(day).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
        val overnight = CalendarEventItem(1, "Overnight", at(7, 20), at(9, 0))
        val allDay = CalendarEventItem(2, "Sunday", at(8, 0), at(9, 0), isAllDay = true)
        val next = CalendarEventItem(1, "Later", at(8, 16), at(8, 17))
        val early = CalendarEventItem(3, "Early", at(1, 0) - 5000, at(1, 0))
        val spanning = CalendarEventItem(4, "End", at(31, 20), at(31, 20) + 86400000L)
        val days = CalendarLogic.eventsByDay(listOf(next, overnight, early, spanning, allDay), month, zone)
        assertEquals(setOf(7, 8, 31), days.keys)
        assertEquals(listOf(allDay, overnight, next), days[8])
        assertEquals(listOf(spanning), days[31])
        assertEquals(emptyMap<Int, List<CalendarEventItem>>(), CalendarLogic.eventsByDay(emptyList(), month, zone))
    }
}
