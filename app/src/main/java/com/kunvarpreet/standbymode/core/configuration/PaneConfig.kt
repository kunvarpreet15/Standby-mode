package com.kunvarpreet.standbymode.core.configuration

import com.kunvarpreet.standbymode.core.widget.DuoWidgetType

/**
 * Configuration for a distinct display pane hosting an ordered stack of widgets.
 *
 * @param paneId Stable identifier for this pane (e.g., [PANE_LEFT], [PANE_RIGHT], [PANE_FULLSCREEN]).
 * @param widgets Ordered list of widget instances in this pane's stack.
 * @param selectedIndex The index of the currently visible/active widget in the stack.
 */
data class PaneConfig(
    val paneId: String,
    val widgets: List<WidgetInstanceConfig> = emptyList(),
    val selectedIndex: Int = 0,
    internal val extraFields: String? = null,
    // Positions refer to the complete stack, including other hidden types.
    internal val hiddenWidgets: Map<Int, WidgetInstanceConfig> = emptyMap(),
    internal val hiddenSelection: String? = null
) {
    /**
     * Resolves the currently active widget instance, safely coercing bounds.
     */
    val activeWidget: WidgetInstanceConfig?
        get() = if (widgets.isEmpty()) null else widgets.getOrNull(selectedIndex.coerceIn(0, widgets.lastIndex))

    /**
     * Returns a copy with the selected index safely clamped.
     */
    fun withSafeIndex(newIndex: Int): PaneConfig {
        if (widgets.isEmpty()) return copy(selectedIndex = 0)
        return copy(selectedIndex = newIndex.coerceIn(0, widgets.lastIndex), hiddenSelection = null)
    }

    fun withWidgets(updated: List<WidgetInstanceConfig>): PaneConfig {
        val selectedId = activeWidget?.instanceId
        val index = updated.indexOfFirst { it.instanceId == selectedId }
        val next = if (index >= 0) index else selectedIndex.coerceAtMost(updated.lastIndex).coerceAtLeast(0)
        // Removing a visible item shifts the hidden positions after it. Reorders only
        // permute the visible positions, leaving hidden slots where the user put them.
        if (hiddenWidgets.isEmpty() || updated.size >= widgets.size) {
            return copy(widgets = updated, selectedIndex = next)
        }
        val remaining = updated.mapTo(mutableSetOf()) { it.instanceId } + hiddenWidgets.values.map { it.instanceId }
        val complete = completeStack().filter { it.instanceId in remaining }
        val hidden = hiddenWidgets.values.associateBy { complete.indexOf(it) }
        return copy(widgets = updated, selectedIndex = next, hiddenWidgets = hidden)
    }

    private fun completeStack() = widgets.toMutableList().apply {
        hiddenWidgets.toSortedMap().forEach { (position, widget) ->
            add(position.coerceAtMost(size), widget)
        }
    }

    internal fun setVisibility(type: DuoWidgetType, enabled: Boolean, addMissing: Boolean): PaneConfig {
        val restoring = hiddenWidgets.values.any { it.widgetType == type }
        val present = widgets.any { it.widgetType == type }
        if (enabled && !restoring) {
            return if (addMissing && !present) withWidgets(widgets + WidgetInstanceConfig(widgetType = type))
            else this
        }
        if (!enabled && !present) return this

        val complete = completeStack()
        val preferred = hiddenSelection ?: activeWidget?.instanceId
        val hidden = linkedMapOf<Int, WidgetInstanceConfig>()
        val visible = complete.filterIndexed { position, widget ->
            val hide = if (widget.widgetType == type) !enabled else widget in hiddenWidgets.values
            if (hide) hidden[position] = widget
            !hide
        }
        val selected = visible.indexOfFirst { it.instanceId == preferred }
        val fallback = visible.indexOf(activeWidget).takeIf { it >= 0 } ?: selectedIndex
        return copy(
            widgets = visible,
            selectedIndex = (if (selected >= 0) selected else fallback).coerceIn(0, visible.lastIndex.coerceAtLeast(0)),
            hiddenWidgets = hidden,
            hiddenSelection = preferred?.takeIf { id -> hidden.values.any { it.instanceId == id } }
        )
    }

    companion object {
        const val PANE_LEFT = "LEFT_PANE"
        const val PANE_RIGHT = "RIGHT_PANE"
        const val PANE_FULLSCREEN = "FULLSCREEN_PANE"
    }
}
