package com.kunvarpreet.standbymode.core.configuration

import com.kunvarpreet.standbymode.AppScreen
import com.kunvarpreet.standbymode.core.activation.LaunchSource
import com.kunvarpreet.standbymode.core.display.DisplaySpace
import com.kunvarpreet.standbymode.core.preferences.ClockFaceType
import com.kunvarpreet.standbymode.core.widget.DuoWidgetPolicy.VisibleWidgets
import com.kunvarpreet.standbymode.core.widget.DuoWidgetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivePanesTest {
    private fun pane(id: String, type: DuoWidgetType) = PaneConfig(id, listOf(
        WidgetInstanceConfig("hidden", DuoWidgetType.MEDIA),
        WidgetInstanceConfig("selected", type)
    ), 1)

    @Test fun duoFollowsOriginalOrderAndSelectionForEveryPair() {
        for (left in DuoWidgetType.entries) for (right in DuoWidgetType.entries) {
            val first = pane(PaneConfig.PANE_LEFT, left)
            val second = pane(PaneConfig.PANE_RIGHT, right)
            val profile = DisplayProfile(panes = listOf(
                second, pane("quad_3", DuoWidgetType.WEATHER), first
            ).associateBy { it.paneId })
            val active = ActivePanes.resolve(profile)
            assertEquals(listOf(first, second), active.cells.map { it.pane })
            assertEquals(listOf(left, right), active.types)
            assertEquals(listOf("Pane 1", "Pane 2"), active.cells.map { it.label })
            assertNull(active.find("quad_3"))
            assertNull(active.clock(PaneConfig.PANE_FULLSCREEN))
        }
    }

    @Test fun missingAndNewerLayoutsAreReadOnlyProjections() {
        val original = DisplayProfile(layoutMode = "NEW", panes = mapOf("new_0" to pane("new_0", DuoWidgetType.MEDIA)))
        for (flag in listOf(false, true)) {
            val resolved = ActivePanes.resolve(original, flag)
            assertEquals(DuoPanes.ids, resolved.cells.map { it.id })
            assertTrue(resolved.types.isEmpty())
            assertTrue(resolved.clocks.isEmpty())
        }
        assertEquals(setOf("new_0"), original.panes.keys)
    }

    @Test fun lastGridCellDrivesDemandWithoutHiddenOrDormantWidgets() {
        for ((layout, count) in listOf(DisplayProfile.LAYOUT_QUAD to 4, DisplayProfile.LAYOUT_SIX to 6)) {
            val id = "${layout.lowercase()}_${count - 1}"
            for (type in DuoWidgetType.entries) {
                val profile = DisplayProfile.createDefaultProfile().copy(layoutMode = layout).updatePane(id) { pane(id, type) }
                assertNull(ActivePanes.resolve(profile).find(id))
                val grid = ActivePanes.resolve(profile, gridsEnabled = true)
                assertEquals(count, grid.cells.size)
                assertEquals("Row 2, column ${count / 2}", grid.find(id)?.label)
                assertEquals(listOf(type), grid.types)
                assertEquals(type == DuoWidgetType.CLOCK, grid.clock(id) != null)
                val demand = VisibleWidgets(AppScreen.CLOCK, true, DisplaySpace.DUO_LAYOUT, grid.types)
                assertEquals(type == DuoWidgetType.MEDIA, demand.media(true))
                assertEquals(type == DuoWidgetType.PHOTO_FRAME, demand.photos(true))
                assertEquals(type == DuoWidgetType.WEATHER, demand.weather(true))
                assertEquals(type in listOf(DuoWidgetType.CALENDAR, DuoWidgetType.SCHEDULE), demand.calendar(true))
                assertEquals(type in listOf(DuoWidgetType.BATTERY_STATUS, DuoWidgetType.SYSTEM_DASHBOARD),
                    demand.battery(false, false, false, LaunchSource.MANUAL))
            }
        }
    }

    @Test fun secondsAndTargetsFollowSelectionAndDisappearOnLayoutSwitch() {
        val id = "six_4"
        val ticking = WidgetInstanceConfig("tick", DuoWidgetType.CLOCK, ClockAppearanceConfig(showSeconds = true))
        val flip = ticking.copy(instanceId = "flip", clockAppearance =
            ClockAppearanceConfig(showSeconds = true, clockFaceType = ClockFaceType.RETRO_FLIP))
        val profile = DisplayProfile(layoutMode = DisplayProfile.LAYOUT_SIX)
            .updatePane(id) { PaneConfig(id, listOf(flip, ticking)) }
        assertFalse(ActivePanes.resolve(profile, true).needsSeconds)
        val selected = profile.updatePane(id) { it.withSafeIndex(1) }
        val active = ActivePanes.resolve(selected, true)
        assertTrue(active.needsSeconds)
        assertEquals(ticking, active.clock(id)?.selected)
        val switched = ActivePanes.resolve(selected.copy(layoutMode = DisplayProfile.LAYOUT_QUAD), true)
        assertNull(switched.find(id))
        assertNull(switched.clock(id))
        assertFalse(switched.needsSeconds)
    }

    @Test fun backgroundSettingsAndOffscreenPanesCannotRequestData() {
        val types = DuoWidgetType.entries.toList()
        for (screen in AppScreen.entries) for (space in DisplaySpace.entries) for (foreground in listOf(true, false)) {
            val live = screen == AppScreen.CLOCK && foreground
            val panes = live && space == DisplaySpace.DUO_LAYOUT
            val demand = VisibleWidgets(screen, foreground, space, types)
            assertEquals(panes, demand.panesVisible)
            assertEquals(panes, demand.calendar(false))
            assertEquals(panes, demand.weather(true))
            assertEquals(panes, demand.media(panes))
            assertEquals(panes, demand.battery(false, false, false, LaunchSource.MANUAL))
            assertEquals(live, demand.battery(false, false, false, LaunchSource.AUTO_ACTIVATED))
            assertEquals(live && space != DisplaySpace.FULLSCREEN_CLOCK, demand.photos(true))
            assertEquals(live && space == DisplaySpace.PHOTO_FRAME, demand.fullscreenPhotos(true))
            assertFalse(demand.fullscreenPhotos(false))
        }
    }
}
