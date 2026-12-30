package com.kunvarpreet.standbymode.core.configuration

import com.kunvarpreet.standbymode.core.preferences.AccentColorOption
import com.kunvarpreet.standbymode.core.preferences.ClockFaceType
import com.kunvarpreet.standbymode.core.preferences.UserClockPreferences

/**
 * Isolated appearance and typography configuration for an individual clock widget instance.
 * Decouples styling across distinct panes and display spaces so changes in one pane
 * do not overwrite other widgets.
 */
data class ClockAppearanceConfig(
    val clockFaceType: ClockFaceType = ClockFaceType.BOLD_DIGITAL,
    val accentColor: AccentColorOption = AccentColorOption.ORANGE,
    val fontFamily: String = DEFAULT_FONT,
    val showSeconds: Boolean = false,
    val showDateCapsule: Boolean = true,
    val use24HourFormat: Boolean = false,
    val size: ClockSize = ClockSize.STANDARD,
    internal val extraFields: String? = null
) {
    fun applyTo(preferences: UserClockPreferences) = preferences.copy(
        clockFace = clockFaceType,
        accentColor = accentColor,
        showSeconds = showSeconds,
        showDate = showDateCapsule,
        is24Hour = use24HourFormat
    )

    companion object {
        const val DEFAULT_FONT = "Default"
        const val SERIF_FONT = "Serif"
        const val MONOSPACE_FONT = "Monospace"
        const val CONDENSED_FONT = "Condensed"

        val SUPPORTED_FONTS = listOf(DEFAULT_FONT, SERIF_FONT, MONOSPACE_FONT, CONDENSED_FONT)
    }
}

enum class ClockSize(val fraction: Float) {
    COMPACT(0.70f),
    MEDIUM(0.85f),
    STANDARD(1f)
}
