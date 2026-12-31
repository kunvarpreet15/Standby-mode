package com.kunvarpreet.standbymode.core.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class ScheduleTest {
    @Test fun overlappingAndRecurringInstancesKeepTheirOwnTimesAndExpireIndividually() {
        val events = listOf(
            CalendarEventItem(1, "Repeat", 100, 210),
            CalendarEventItem(2, " ", 150, 230),
            CalendarEventItem(1, "Repeat", 300, 310),
            CalendarEventItem(3, "Fourth", 400, 410),
            CalendarEventItem(4, "Fifth", 500, 510),
            CalendarEventItem(5, "Finished", 110, 200)
        ).reversed()
        val agenda = CalendarLogic.upcomingEvents(events, 200)
        assertEquals(listOf(100L, 150L, 300L, 400L), agenda.map { it.startMillis })
        assertEquals(listOf(true, true, false, false), agenda.map { it.isOngoing })
        assertEquals("Untitled event", agenda[1].displayTitle)
        assertEquals(agenda.first(), CalendarLogic.selectNextEvent(events, 200))
        assertEquals(150L, CalendarLogic.upcomingEvents(events, 210).first().startMillis)
        assertTrue(CalendarLogic.upcomingEvents(events, 510).isEmpty())
    }

    @Test fun allDayEventsEndAtLocalMidnightAcrossBothDstTransitions() {
        val zone = ZoneId.of("America/New_York")
        for ((day, hours) in listOf("2026-03-08" to 23, "2026-11-01" to 25)) {
            val utc = Instant.parse(day + "T00:00:00Z")
            val start = CalendarLogic.providerTimeToLocalMillis(utc.toEpochMilli(), true, zone)
            val end = CalendarLogic.providerTimeToLocalMillis(utc.plusSeconds(86400).toEpochMilli(), true, zone)
            val events = listOf(CalendarEventItem(1, "Holiday", start, end, isAllDay = true))
            assertEquals(hours * 3600000L, end - start)
            assertTrue(CalendarLogic.upcomingEvents(events, end - 1).single().isOngoing)
            assertTrue(CalendarLogic.upcomingEvents(events, end).isEmpty())
        }
    }
}
