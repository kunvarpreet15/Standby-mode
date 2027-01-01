package com.kunvarpreet.standbymode.core.configuration

import com.kunvarpreet.standbymode.core.widget.DuoWidgetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuadLayoutPolicyTest {
    private val base = DisplayProfile.createDefaultProfile()

    @Test fun sizeAndFontFallbackNeverChangesTheSavedLayout() {
        val grid = DashboardLayout.preview(base, DisplayProfile.LAYOUT_QUAD)
        assertTrue(DashboardLayout.fits(360f, 740f, 1f))
        assertTrue(DashboardLayout.fits(740f, 360f, 1f))
        assertFalse(DashboardLayout.fits(340f, 800f, 1f))
        assertTrue(DashboardLayout.fits(800f, 304f, 1f))
        assertFalse(DashboardLayout.fits(800f, 300f, 1f))
        assertFalse(DashboardLayout.fits(360f, 740f, 1.3f))
        assertTrue(DashboardLayout.fits(900f, 700f, 2f))
        assertEquals(DuoPanes.ids, DashboardLayout.resolve(grid, false).cells.map { it.id })
        assertEquals(listOf("quad_0", "quad_1", "quad_2", "quad_3"),
            DashboardLayout.resolve(grid, true).cells.map { it.id })
        assertEquals(DisplayProfile.LAYOUT_QUAD, grid.layoutMode)
        assertEquals(DuoPanes.ids, DashboardLayout.resolve(base.copy(layoutMode = DisplayProfile.LAYOUT_SIX), true)
            .cells.map { it.id })
        val six = DashboardLayout.preview(base, DisplayProfile.LAYOUT_SIX)
        assertEquals(DuoPanes.ids, DashboardLayout.resolve(six, false).cells.map { it.id })
        assertEquals((0..5).map { "six_$it" }, DashboardLayout.resolve(six, true).cells.map { it.id })
    }

    @Test fun emptySixCellsAreNotSeededAgain() {
        val six = DashboardLayout.preview(base, DisplayProfile.LAYOUT_SIX)
            .updatePane("six_0") { it.withWidgets(emptyList()) }
            .updatePane("six_1") { it.withWidgets(emptyList()) }
        val duo = DashboardLayout.preview(six, DisplayProfile.LAYOUT_DUO)
        val restored = DashboardLayout.preview(duo, DisplayProfile.LAYOUT_SIX)
        assertEquals(six, restored)
        val active = DashboardLayout.resolve(restored, true)
        assertEquals(6, active.cells.size)
        assertTrue(active.types.isEmpty())
    }

    @Test fun sixChecksAllThreeColumnsAtTheCurrentTextScale() {
        fun fits(width: Float, height: Float, scale: Float = 1f) =
            DashboardLayout.fits(width, height, scale, DisplayProfile.LAYOUT_SIX)
        assertTrue(fits(512f, 328f))
        assertFalse(fits(511f, 800f))
        assertFalse(fits(512f, 327f))
        assertTrue(fits(780f, 360f))
        assertFalse(fits(360f, 780f))
        assertFalse(fits(780f, 360f, 1.3f))
        assertTrue(fits(1024f, 768f, 2f))
        assertTrue(fits(832f, 304f))
        assertFalse(fits(832f, 303f))
    }

    @Test fun onlyOneSelectedPhotoAnimatesInQuadAndBothCanAnimateInDuo() {
        fun photo(id: String) = PaneConfig(id, listOf(WidgetInstanceConfig(widgetType = DuoWidgetType.PHOTO_FRAME)))
        val duo = base.copy(panes = DuoPanes.ids.associateWith(::photo))
        val original = DashboardLayout.resolve(duo, true)
        assertTrue(original.cells.all { original.animatePhoto(it.id) })
        val grid = DashboardLayout.preview(duo, DisplayProfile.LAYOUT_QUAD)
        assertTrue(DashboardLayout.resolve(grid, true).animatePhoto("quad_0"))
        assertFalse(DashboardLayout.resolve(grid, true).animatePhoto("quad_1"))
        val moved = grid.updatePane("quad_0") { it.withWidgets(emptyList()) }
        assertTrue(DashboardLayout.resolve(moved, true).animatePhoto("quad_1"))
    }

    @Test fun emptyAndOpaqueCellsStaySafe() {
        val unknown = WidgetInstanceConfig(widgetType = DuoWidgetType.UNAVAILABLE, unavailableRecord = "{}")
        val source = base.updatePane(PaneConfig.PANE_LEFT) { it.withWidgets(listOf(unknown)) }
        val draft = DashboardLayout.preview(source, DisplayProfile.LAYOUT_QUAD)
        assertEquals(unknown, draft.panes.getValue(PaneConfig.PANE_LEFT).activeWidget)
        assertTrue(draft.panes.getValue("quad_0").widgets.isEmpty())
        val empty = draft.updatePane("quad_1") { it.withWidgets(emptyList()) }
        val duo = DashboardLayout.preview(empty, DisplayProfile.LAYOUT_DUO)
        assertEquals(empty, DashboardLayout.preview(duo, DisplayProfile.LAYOUT_QUAD))
        assertFalse(DashboardLayout.canSwitch(ProfileState.protected(duo)))
    }
}
