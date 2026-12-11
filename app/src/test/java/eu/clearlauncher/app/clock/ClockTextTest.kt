package eu.clearlauncher.app.clock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class ClockTextTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    private fun at(day: Int, hour: Int, minute: Int) =
        ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, berlin).toInstant().toEpochMilli()

    @Test
    fun timeIn24Hours() {
        assertEquals("22:41", timeText(at(11, 22, 41), berlin, is24h = true))
        assertEquals("07:05", timeText(at(11, 7, 5), berlin, is24h = true))
    }

    @Test
    fun timeIn12HoursWithoutLeadingZeroOrAmPm() {
        assertEquals("10:41", timeText(at(11, 22, 41), berlin, is24h = false))
        assertEquals("7:05", timeText(at(11, 7, 5), berlin, is24h = false))
        assertEquals("12:00", timeText(at(11, 0, 0), berlin, is24h = false))
    }

    @Test
    fun dateIsWrittenOut() {
        assertEquals("Freitag, 11. Dezember", dateText(LocalDate.of(2026, 12, 11)))
        assertEquals("Montag, 1. März", dateText(LocalDate.of(2027, 3, 1)))
    }

    @Test
    fun alarmShowsShortWeekdayAndTime() {
        assertEquals("Sa 07:00", alarmText(at(12, 7, 0), berlin, is24h = true))
        assertEquals("Sa 7:00", alarmText(at(12, 7, 0), berlin, is24h = false))
    }

    @Test
    fun timeFillsAWideShortCardByHeight() {
        // 4 × 2 card on the phone: about 349 × 170 dp; height is the limit.
        val sizes = clockSizes(349f, 170f, hasAlarm = true)
        assertTrue(sizes.timeSp * 3.1f + 24f <= 349f)
        assertTrue(sizes.timeSp * 1.4f + sizes.dateSp * 1.3f * 2 + 16f <= 170f) // measured: the time line is 1.4 × its size
        assertTrue(sizes.timeSp >= 60f)
    }

    @Test
    fun timeFitsANarrowCardByWidth() {
        val sizes = clockSizes(160f, 400f, hasAlarm = false)
        assertTrue(sizes.timeSp * 3.1f + 24f <= 160f)
    }

    @Test
    fun tinyCardsStayReadable() {
        val sizes = clockSizes(60f, 40f, hasAlarm = true)
        assertEquals(18f, sizes.timeSp, 0f)
        assertEquals(11f, sizes.dateSp, 0f)
    }

    @Test
    fun dateGrowsWithTheTimeButNotWithoutLimit() {
        val sizes = clockSizes(2000f, 2000f, hasAlarm = false)
        assertEquals(140f, sizes.timeSp, 0f)
        assertEquals(24f, sizes.dateSp, 0f)
    }
}
