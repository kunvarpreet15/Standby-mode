package com.kunvarpreet.standbymode.core.display

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NightScheduleTest {
    @Test fun overnightBoundariesAndMidnight() {
        val night = NightSchedule(enabled = true)
        assertFalse(night.includes(1319))
        assertTrue(night.includes(1320))
        assertTrue(night.includes(0))
        assertTrue(night.includes(419))
        assertFalse(night.includes(420))
        assertFalse(night.copy(enabled = false).includes(0))
    }

    @Test fun daytimeAndEmptyIntervals() {
        val daytime = NightSchedule(true, 300, 600)
        assertTrue(daytime.includes(300))
        assertFalse(daytime.includes(600))
        assertFalse(daytime.includes(0))
        assertFalse(daytime.copy(endMinute = 300).includes(300))
    }

    @Test fun noiseAroundDarkThresholdDoesNotFlicker() {
        assertTrue(NightSchedule.isDark(5f, false))
        assertTrue(NightSchedule.isDark(9f, true))
        assertFalse(NightSchedule.isDark(9f, false))
        assertFalse(NightSchedule.isDark(12f, true))
        assertTrue(NightSchedule.isDark(Float.NaN, true))
    }
}
