package com.kunvarpreet.standbymode.core.widget

import com.kunvarpreet.standbymode.core.configuration.WidgetInstanceConfig

/** Stable style keys for Media and Calendar. The original views remain the fallback. */
enum class DuoPanelStyle(val key: String, val label: String) {
    ORIGINAL("original", "Original"),
    COMPACT("compact", "Compact"),
    ALBUM_ART("album_art", "Album Art"),
    MINIMAL("minimal", "Minimal"),
    CLASSIC("classic", "Classic"),
    AGENDA("agenda", "Agenda");

    companion object {
        const val MEDIA_ENABLED = true
        const val CALENDAR_ENABLED = true
        private val media = listOf(ORIGINAL, COMPACT, ALBUM_ART, MINIMAL)
        private val calendar = listOf(ORIGINAL, CLASSIC, MINIMAL, AGENDA)

        fun choices(type: DuoWidgetType): List<DuoPanelStyle> = when {
            type == DuoWidgetType.MEDIA && MEDIA_ENABLED -> media
            type == DuoWidgetType.CALENDAR && CALENDAR_ENABLED -> calendar
            else -> emptyList()
        }
    }
}

private const val STYLE_KEY = "appearance.style"

val WidgetInstanceConfig.panelStyle: DuoPanelStyle
    get() = DuoPanelStyle.choices(widgetType).firstOrNull { it.key == customSettings[STYLE_KEY] }
        ?: DuoPanelStyle.ORIGINAL

internal fun WidgetInstanceConfig.withPanelStyle(type: DuoWidgetType, style: DuoPanelStyle): WidgetInstanceConfig {
    if (type != widgetType || style !in DuoPanelStyle.choices(type)) return this
    val updated = if (style == DuoPanelStyle.ORIGINAL) customSettings - STYLE_KEY
        else customSettings + (STYLE_KEY to style.key)
    return copy(customSettings = updated)
}
