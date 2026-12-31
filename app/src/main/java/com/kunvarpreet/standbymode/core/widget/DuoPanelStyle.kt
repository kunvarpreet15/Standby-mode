package com.kunvarpreet.standbymode.core.widget

import com.kunvarpreet.standbymode.core.configuration.WidgetInstanceConfig

/** Stable style keys for customizable panels. The original views remain the fallback. */
enum class DuoPanelStyle(val key: String, val label: String) {
    ORIGINAL("original", "Original"),
    COMPACT("compact", "Compact"),
    ALBUM_ART("album_art", "Album Art"),
    MINIMAL("minimal", "Minimal"),
    CLASSIC("classic", "Classic"),
    AGENDA("agenda", "Agenda"),
    LARGE_EVENT("large_event", "Large Event"),
    COMPACT_AGENDA("compact_agenda", "Compact Agenda"),
    TIMELINE("timeline", "Timeline"),
    RINGS("rings", "Rings"),
    GRID("grid", "Grid");

    companion object {
        const val MEDIA_ENABLED = true
        const val CALENDAR_ENABLED = true
        private val dashboard = listOf(MINIMAL, RINGS, GRID)
        private val schedule = listOf(LARGE_EVENT, COMPACT_AGENDA, TIMELINE)
        private val media = listOf(ORIGINAL, COMPACT, ALBUM_ART, MINIMAL)
        private val calendar = listOf(ORIGINAL, CLASSIC, MINIMAL, AGENDA)

        fun choices(type: DuoWidgetType): List<DuoPanelStyle> = when {
            type == DuoWidgetType.MEDIA && MEDIA_ENABLED -> media
            type == DuoWidgetType.CALENDAR && CALENDAR_ENABLED -> calendar
            type == DuoWidgetType.SCHEDULE && WidgetCatalog.SCHEDULE_ENABLED -> schedule
            type == DuoWidgetType.SYSTEM_DASHBOARD && WidgetCatalog.DASHBOARD_ENABLED -> dashboard
            else -> emptyList()
        }
    }
}

private const val STYLE_KEY = "appearance.style"

val WidgetInstanceConfig.panelStyle: DuoPanelStyle
    get() {
        val choices = DuoPanelStyle.choices(widgetType)
        return choices.firstOrNull { it.key == customSettings[STYLE_KEY] }
            ?: choices.firstOrNull() ?: DuoPanelStyle.ORIGINAL
    }

internal fun WidgetInstanceConfig.withPanelStyle(type: DuoWidgetType, style: DuoPanelStyle): WidgetInstanceConfig {
    if (type != widgetType || style !in DuoPanelStyle.choices(type)) return this
    val updated = if (style == DuoPanelStyle.ORIGINAL) customSettings - STYLE_KEY
        else customSettings + (STYLE_KEY to style.key)
    return copy(customSettings = updated)
}
