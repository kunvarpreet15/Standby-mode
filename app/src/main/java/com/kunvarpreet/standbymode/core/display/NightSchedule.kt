package com.kunvarpreet.standbymode.core.display

data class NightSchedule(
    val enabled: Boolean = false,
    val startMinute: Int = 22 * 60,
    val endMinute: Int = 7 * 60,
    val useLightSensor: Boolean = false
) {
    fun includes(minute: Int): Boolean = enabled && when {
        startMinute < endMinute -> minute in startMinute until endMinute
        startMinute > endMinute -> minute >= startMinute || minute < endMinute
        else -> false
    }

    companion object {
        fun isDark(lux: Float, previouslyDark: Boolean): Boolean = when {
            !lux.isFinite() || lux < 0 -> previouslyDark
            lux <= 5 -> true
            lux >= 12 -> false
            else -> previouslyDark
        }
    }
}
