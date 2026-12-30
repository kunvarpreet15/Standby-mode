package com.kunvarpreet.standbymode.core.widget

import com.kunvarpreet.standbymode.core.configuration.WidgetInstanceConfig
import com.kunvarpreet.standbymode.core.preferences.ClockFaceType

/** Duo-only choices. The fullscreen and dream preferences continue to use ClockFaceType. */
enum class DuoClockStyle(val key: String, val label: String, val family: ClockFaceType?) {
    ORIGINAL("original", "Original", null),
    MINIMAL("minimal", "Minimal", ClockFaceType.BOLD_DIGITAL),
    LARGE("large", "Large", ClockFaceType.BOLD_DIGITAL),
    MODERN("modern", "Modern", ClockFaceType.BOLD_DIGITAL),
    CLASSIC("classic", "Classic", ClockFaceType.ANALOG),
    BAUHAUS("bauhaus", "Bauhaus", ClockFaceType.ANALOG),
    CHRONOGRAPH("chronograph", "Chronograph", ClockFaceType.ANALOG);

    val hasOwnDate get() = family == ClockFaceType.BOLD_DIGITAL

    companion object {
        const val ENABLED = true

        fun choices(face: ClockFaceType) = entries.filter { it == ORIGINAL || it.family == face }
    }
}

private val ClockFaceType.styleKey: String?
    get() = when (this) {
        ClockFaceType.BOLD_DIGITAL -> "appearance.digital.style"
        ClockFaceType.ANALOG -> "appearance.analog.style"
        ClockFaceType.RETRO_FLIP -> null
    }

val WidgetInstanceConfig.duoClockStyle: DuoClockStyle
    get() {
        if (!DuoClockStyle.ENABLED || widgetType != DuoWidgetType.CLOCK) return DuoClockStyle.ORIGINAL
        val face = clockAppearance?.clockFaceType ?: ClockFaceType.BOLD_DIGITAL
        val key = face.styleKey ?: return DuoClockStyle.ORIGINAL
        val saved = customSettings[key] ?: return DuoClockStyle.ORIGINAL
        return DuoClockStyle.entries.firstOrNull { it.family == face && it.key == saved } ?: DuoClockStyle.ORIGINAL
    }

internal fun WidgetInstanceConfig.withClockStyle(face: ClockFaceType, style: DuoClockStyle): WidgetInstanceConfig {
    val key = face.styleKey ?: return this
    if (!DuoClockStyle.ENABLED || widgetType != DuoWidgetType.CLOCK ||
        (clockAppearance?.clockFaceType ?: ClockFaceType.BOLD_DIGITAL) != face ||
        (style != DuoClockStyle.ORIGINAL && style.family != face)
    ) return this
    return copy(customSettings = if (style == DuoClockStyle.ORIGINAL) customSettings - key
        else customSettings + (key to style.key))
}
