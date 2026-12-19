package eu.clearlauncher.app.clock

import eu.clearlauncher.app.text.FileText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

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
        assertEquals("Freitag, 11. Dezember", dateText(LocalDate.of(2026, 12, 11), FileText.German))
        assertEquals("Montag, 1. März", dateText(LocalDate.of(2027, 3, 1), FileText.German))
    }

    @Test
    fun dateInEnglish() {
        assertEquals("Friday, December 11", dateText(LocalDate.of(2026, 12, 11), FileText.English))
    }

    @Test
    fun dateStartsWithACapitalWhereWeekdaysAreLowerCase() {
        assertEquals("Sobota, 19. december", dateText(LocalDate.of(2026, 12, 19), FileText.Slovenian))
    }

    @Test
    fun alarmStartsWithACapitalWhereWeekdaysAreLowerCase() {
        assertEquals("Sob 07:00", alarmText(at(12, 7, 0), berlin, is24h = true, Locale.forLanguageTag("sl-SI")))
    }

    @Test
    fun alarmShowsShortWeekdayAndTime() {
        assertEquals("Sa 07:00", alarmText(at(12, 7, 0), berlin, is24h = true, Locale.GERMANY))
        assertEquals("Sat 07:00", alarmText(at(12, 7, 0), berlin, is24h = true, Locale.US))
    }

    @Test
    fun alarmOfAClockAppIsShown() {
        assertEquals(at(20, 9, 0), shownAlarm(at(20, 9, 0), hasAlarmPage = true))
    }

    @Test
    fun backgroundCheckWithoutAnAlarmPageIsNotShown() {
        assertEquals(null, shownAlarm(at(19, 11, 15), hasAlarmPage = false))
    }

    @Test
    fun alarmIn12HoursSaysMorningOrEvening() {
        assertEquals("Sa 7:00 AM", alarmText(at(12, 7, 0), berlin, is24h = false, Locale.GERMANY))
        assertEquals("Sa 7:00 PM", alarmText(at(12, 19, 0), berlin, is24h = false, Locale.GERMANY))
    }

/**
     * What the face needs: the time line is 1.4 × its size (measured), the date 1.3 ×; the alarm
     * pill its line plus 6 dp padding and 8 dp gap above.
     */
    private fun neededHeight(s: ClockSizes) =
        s.timeSp * 1.4f + (if (s.showDate) s.dateSp * 1.3f else 0f) +
            (if (s.showAlarm) s.alarmSp * 1.3f + 14f else 0f) + 16f

    @Test
    fun theAlarmIsSmallerThanTheDate() {
        val sizes = clockSizes(349f, 170f, hasAlarm = true)
        assertTrue(sizes.alarmSp < sizes.dateSp)
        assertTrue(sizes.alarmSp >= 10f)
    }

    @Test
    fun timeFillsAWideShortCardByHeight() {
        // 4 × 2 card on the phone: about 349 × 170 dp; height is the limit.
        val sizes = clockSizes(349f, 170f, hasAlarm = true)
        assertTrue(sizes.showDate && sizes.showAlarm)
        assertTrue(sizes.timeSp * 3.1f + 24f <= 349f)
        assertTrue(neededHeight(sizes) <= 170f)
        assertTrue(sizes.timeSp >= 60f)
    }

    @Test
    fun timeAndDateLeaveSomeAir() {
        // Timo: time a bit smaller, date a good deal smaller than the first version (72 and 20 sp).
        val sizes = clockSizes(349f, 170f, hasAlarm = true)
        assertTrue(sizes.timeSp <= 68f)
        assertTrue(sizes.dateSp <= 15f)
    }

    @Test
    fun timeFitsANarrowCardByWidth() {
        val sizes = clockSizes(160f, 400f, hasAlarm = false)
        assertTrue(sizes.timeSp * 3.1f + 24f <= 160f)
    }

    @Test
    fun theLongestDateFitsTheWidth() {
        // "Donnerstag, 30. September": 25 characters, about 12.5 × the date size.
        val sizes = clockSizes(164f, 400f, hasAlarm = false)
        assertTrue(sizes.showDate)
        assertTrue(sizes.dateSp * 12.5f + 24f <= 164f)
    }

    @Test
    fun aOneRowCardShowsOnlyTheTime() {
        val sizes = clockSizes(330f, 52f, hasAlarm = true)
        assertFalse(sizes.showDate)
        assertFalse(sizes.showAlarm)
        assertTrue(neededHeight(sizes) <= 52f)
    }

    @Test
    fun theAlarmGoesBeforeTheDate() {
        // Room for time and date, but not for the alarm as well.
        val sizes = clockSizes(330f, 66f, hasAlarm = true)
        assertTrue(sizes.showDate)
        assertFalse(sizes.showAlarm)
    }

    @Test
    fun noAlarmLineWithoutAnAlarm() {
        assertFalse(clockSizes(349f, 400f, hasAlarm = false).showAlarm)
    }

    @Test
    fun everySizeFitsItsCard() {
        for (w in 80..420 step 10) for (h in 30..420 step 10) {
            val sizes = clockSizes(w.toFloat(), h.toFloat(), hasAlarm = true)
            assertTrue("height ${w}×${h}: $sizes", neededHeight(sizes) <= h)
            if (sizes.showDate) assertTrue("date width ${w}×${h}: $sizes", sizes.dateSp * 12.5f + 24f <= w)
        }
    }

    @Test
    fun dateGrowsWithTheTimeButNotWithoutLimit() {
        val sizes = clockSizes(2000f, 2000f, hasAlarm = false)
        assertEquals(140f, sizes.timeSp, 0f)
        assertEquals(20f, sizes.dateSp, 0f)
    }
}
