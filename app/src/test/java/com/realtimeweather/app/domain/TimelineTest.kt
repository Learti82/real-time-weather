package com.realtimeweather.app.domain

import com.realtimeweather.app.TestFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class TimelineTest {

    private val bundle = TestFixtures.bundle()

    @Test
    fun `hourly strip starts with Now and covers the next 24 hours`() {
        val now = LocalDateTime.of(2026, 12, 2, 15, 20)
        val entries = Timeline.hourly(bundle, now)
        val hours = entries.filterIsInstance<HourlyEntry.Hour>()

        assertEquals(25, hours.size)
        val first = hours.first()
        assertTrue(first.isNow)
        assertEquals(LocalDateTime.of(2026, 12, 2, 15, 0), first.time)
        // "Now" shows live current conditions, not the hourly forecast value.
        assertEquals(bundle.current.temperature, first.temperature, 1e-9)
        assertEquals(LocalDateTime.of(2026, 12, 3, 15, 0), hours.last().time)
        assertTrue(hours.drop(1).none { it.isNow })
        assertEquals(entries.sortedBy { it.time }.map { it.time }, entries.map { it.time })
    }

    @Test
    fun `sunrise and sunset are inserted at their exact minute`() {
        val now = LocalDateTime.of(2026, 12, 2, 15, 20)
        val entries = Timeline.hourly(bundle, now)
        val events = entries.filterIsInstance<HourlyEntry.SunEvent>()

        assertEquals(2, events.size)
        val sunset = events.first { !it.isSunrise }
        val sunrise = events.first { it.isSunrise }
        assertEquals(LocalDateTime.of(2026, 12, 2, 16, 5), sunset.time)
        assertEquals(LocalDateTime.of(2026, 12, 3, 6, 51), sunrise.time)

        // Sunset 16:05 sits between the 16:00 and 17:00 cells.
        val index = entries.indexOf(sunset)
        assertEquals(LocalDateTime.of(2026, 12, 2, 16, 0), entries[index - 1].time)
        assertEquals(LocalDateTime.of(2026, 12, 2, 17, 0), entries[index + 1].time)

        // The interpolated temperature lies between its neighbours.
        val before = (entries[index - 1] as HourlyEntry.Hour).temperature
        val after = (entries[index + 1] as HourlyEntry.Hour).temperature
        assertTrue(sunset.temperature in minOf(before, after)..maxOf(before, after))
    }

    @Test
    fun `events already in the past are not shown`() {
        val now = LocalDateTime.of(2026, 12, 2, 16, 30) // after today's sunset
        val events = Timeline.hourly(bundle, now).filterIsInstance<HourlyEntry.SunEvent>()
        assertFalse(events.any { it.time.toLocalDate() == LocalDate.of(2026, 12, 2) && !it.isSunrise })
        assertTrue(events.any { it.isSunrise && it.time == LocalDateTime.of(2026, 12, 3, 6, 51) })
        // The window ends at 16:00 tomorrow, so tomorrow's 16:05 sunset is outside it.
        assertEquals(1, events.size)
    }

    @Test
    fun `daily list has 15 days starting today`() {
        val days = Timeline.daily(bundle, LocalDate.of(2026, 12, 2))
        assertEquals(15, days.size)
        assertEquals("2026-12-02", days.first().date)
        assertEquals("2026-12-16", days.last().date)

        val fromTomorrow = Timeline.daily(bundle, LocalDate.of(2026, 12, 3))
        assertEquals("2026-12-03", fromTomorrow.first().date)
        assertEquals("2026-12-03", Timeline.today(bundle, LocalDate.of(2026, 12, 3))!!.date)
    }
}
