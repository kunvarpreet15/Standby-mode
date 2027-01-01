package com.kunvarpreet.standbymode.core.configuration

import com.kunvarpreet.standbymode.core.configuration.DisplayProfile.Companion.LAYOUT_DUO
import com.kunvarpreet.standbymode.core.configuration.DisplayProfile.Companion.LAYOUT_QUAD
import com.kunvarpreet.standbymode.core.configuration.DisplayProfile.Companion.LAYOUT_SIX
import com.kunvarpreet.standbymode.core.widget.DuoWidgetType
import java.util.UUID

internal object DashboardLayout {
    const val GAP = 8
    const val FOOTER = 48
    val modes = listOf(LAYOUT_DUO, LAYOUT_QUAD, LAYOUT_SIX)

    fun columns(mode: String) = when (mode) {
        LAYOUT_QUAD -> 2
        LAYOUT_SIX -> 3
        else -> 0
    }

    fun name(mode: String) = when (mode) {
        LAYOUT_QUAD -> "Quad"
        LAYOUT_SIX -> "Six"
        else -> "Duo"
    }

    fun gridIds(mode: String) = List(columns(mode) * 2) { "${mode.lowercase()}_$it" }

    // Bounds are in dp after safe drawing insets. Leave the page indicators below the cells.
    fun fits(width: Float, height: Float, fontScale: Float, mode: String = LAYOUT_QUAD): Boolean {
        val columns = columns(mode)
        if (columns == 0) return mode == LAYOUT_DUO
        val scale = fontScale.coerceAtLeast(1f)
        val cellWidth = (width - (columns + 1) * GAP) / columns
        val cellHeight = (height - 2 * GAP - FOOTER) / 2
        // Wide cells fit the transport and edit buttons side by side.
        val minimumHeight = if (cellWidth >= 260 * scale) 120 else 132
        return cellWidth >= 160 * scale && cellHeight >= minimumHeight * scale
    }

    fun resolve(profile: DisplayProfile, fits: Boolean): ActivePanes {
        // A mode marker alone can come from an incomplete restore. Deliberately emptied
        // cells still have IDs and must never be seeded again.
        val missingSix = profile.layoutMode == LAYOUT_SIX && gridIds(LAYOUT_SIX).none { it in profile.panes }
        return ActivePanes.resolve(profile, gridsEnabled = fits && !missingSix)
    }

    fun canSwitch(state: ProfileState) = !state.profile.isReadOnly &&
        (state.slot == ProfileSlot.EXTENDED || state.alternative == null) &&
        state.profile.layoutMode in modes

    /** A draft never mutates either saved stack. An intentionally emptied grid stays empty. */
    fun preview(profile: DisplayProfile, layout: String): DisplayProfile {
        require(layout in modes)
        val ids = gridIds(layout)
        if (layout == LAYOUT_DUO || ids.any { it in profile.panes }) {
            return profile.copy(layoutMode = layout)
        }
        val cells = ids.mapIndexed { index, id ->
            val original = DuoPanes.ids.getOrNull(index)?.let { profile.getPane(it)?.activeWidget }
            // External host IDs and opaque records belong exclusively to the original instance.
            val copy = original?.takeIf { it.widgetType != DuoWidgetType.UNAVAILABLE && it.appWidgetId == null }
                ?.copy(instanceId = UUID.randomUUID().toString())
            id to PaneConfig(id, listOfNotNull(copy))
        }
        return profile.copy(layoutMode = layout, panes = profile.panes + cells)
    }
}
