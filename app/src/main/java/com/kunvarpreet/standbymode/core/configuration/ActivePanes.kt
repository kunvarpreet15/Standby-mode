package com.kunvarpreet.standbymode.core.configuration

import com.kunvarpreet.standbymode.core.preferences.ClockFaceType
import com.kunvarpreet.standbymode.core.widget.DuoWidgetType

/** Positions are presentation metadata. Only the stored pane ID is a mutation target. */
internal data class PaneCell(
    val pane: PaneConfig,
    val label: String,
    val landscapeLabel: String = label,
    val portraitLabel: String = label
) {
    val id get() = pane.paneId
    val selected get() = pane.activeWidget
}

internal object DuoPanes {
    val ids = listOf(PaneConfig.PANE_LEFT, PaneConfig.PANE_RIGHT)

    fun cell(pane: PaneConfig) = when (pane.paneId) {
        PaneConfig.PANE_LEFT -> PaneCell(pane, "Pane 1", "Left pane", "Top pane")
        PaneConfig.PANE_RIGHT -> PaneCell(pane, "Pane 2", "Right pane", "Bottom pane")
        else -> PaneCell(pane, pane.paneId)
    }
}

/** A read-only projection. Missing slots are empty until the user adds a widget. */
internal class ActivePanes private constructor(val layout: String, val cells: List<PaneCell>) {
    val types = cells.mapNotNull { it.selected?.widgetType }
    val clocks = cells.filter { it.selected?.widgetType == DuoWidgetType.CLOCK }
    val needsSeconds = clocks.any {
        val appearance = it.selected?.clockAppearance
        appearance?.showSeconds == true && appearance.clockFaceType != ClockFaceType.RETRO_FLIP
    }

    private val firstPhoto = cells.firstOrNull { it.selected?.widgetType == DuoWidgetType.PHOTO_FRAME }?.id
    fun animatePhoto(id: String) = layout == DisplayProfile.LAYOUT_DUO || id == firstPhoto

    fun find(id: String?) = cells.firstOrNull { it.id == id }
    fun clock(id: String) = clocks.firstOrNull { it.id == id }

    companion object {
        // DashboardLayout gates production grids by mode and measured space. Six remains test-only.
        fun resolve(profile: DisplayProfile, gridsEnabled: Boolean = false): ActivePanes {
            fun pane(id: String) = profile.getPane(id) ?: PaneConfig(id)
            if (gridsEnabled) {
                val columns = when (profile.layoutMode) {
                    DisplayProfile.LAYOUT_QUAD -> 2
                    DisplayProfile.LAYOUT_SIX -> 3
                    else -> 0
                }
                if (columns > 0) {
                    val prefix = profile.layoutMode.lowercase()
                    return ActivePanes(profile.layoutMode, List(columns * 2) { index ->
                        PaneCell(pane("${prefix}_$index"), "Row ${index / columns + 1}, column ${index % columns + 1}")
                    })
                }
            }
            return ActivePanes(DisplayProfile.LAYOUT_DUO, DuoPanes.ids.map { DuoPanes.cell(pane(it)) })
        }
    }
}
