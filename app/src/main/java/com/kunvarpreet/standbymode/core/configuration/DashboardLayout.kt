package com.kunvarpreet.standbymode.core.configuration

import com.kunvarpreet.standbymode.core.configuration.DisplayProfile.Companion.LAYOUT_DUO
import com.kunvarpreet.standbymode.core.configuration.DisplayProfile.Companion.LAYOUT_QUAD
import com.kunvarpreet.standbymode.core.widget.DuoWidgetType
import java.util.UUID

internal object DashboardLayout {
    const val GAP = 8
    const val FOOTER = 48
    private val quadIds = List(4) { "quad_$it" }

    // Bounds are in dp after safe drawing insets. Leave the page indicators below the cells.
    fun fits(width: Float, height: Float, fontScale: Float): Boolean {
        val scale = fontScale.coerceAtLeast(1f)
        val cellWidth = (width - 3 * GAP) / 2
        val cellHeight = (height - 2 * GAP - FOOTER) / 2
        // Wide cells fit the transport and edit buttons side by side.
        val minimumHeight = if (cellWidth >= 260 * scale) 120 else 132
        return cellWidth >= 160 * scale && cellHeight >= minimumHeight * scale
    }

    fun resolve(profile: DisplayProfile, fits: Boolean) =
        ActivePanes.resolve(profile, gridsEnabled = fits && profile.layoutMode == LAYOUT_QUAD)

    fun canSwitch(state: ProfileState) = !state.profile.isReadOnly &&
        (state.slot == ProfileSlot.EXTENDED || state.alternative == null) &&
        state.profile.layoutMode in listOf(LAYOUT_DUO, LAYOUT_QUAD)

    /** A draft never mutates either saved stack. An intentionally emptied grid stays empty. */
    fun preview(profile: DisplayProfile, layout: String): DisplayProfile {
        require(layout == LAYOUT_DUO || layout == LAYOUT_QUAD)
        if (layout == LAYOUT_DUO || quadIds.any { it in profile.panes }) {
            return profile.copy(layoutMode = layout)
        }
        val cells = quadIds.mapIndexed { index, id ->
            val original = DuoPanes.ids.getOrNull(index)?.let { profile.getPane(it)?.activeWidget }
            // External host IDs and opaque records belong exclusively to the original instance.
            val copy = original?.takeIf { it.widgetType != DuoWidgetType.UNAVAILABLE && it.appWidgetId == null }
                ?.copy(instanceId = UUID.randomUUID().toString())
            id to PaneConfig(id, listOfNotNull(copy))
        }
        return profile.copy(layoutMode = layout, panes = profile.panes + cells)
    }
}
