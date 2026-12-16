package eu.clearlauncher.app.weather

import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherTierTest {
    @Test
    fun oneRowNarrowIsCompact() {
        assertEquals(WeatherTier.Compact, weatherTier(2, 1, 180f, 90f))
        assertEquals(WeatherTier.Compact, weatherTier(1, 1, 90f, 90f))
    }

    @Test
    fun oneRowWideShowsPlaceAndRange() {
        assertEquals(WeatherTier.Wide, weatherTier(3, 1, 270f, 90f))
        assertEquals(WeatherTier.Wide, weatherTier(4, 1, 360f, 90f))
    }

    @Test
    fun twoRowsShowHoursSideBySide() {
        assertEquals(WeatherTier.Hours(5), weatherTier(4, 2, 360f, 180f))
        assertEquals(WeatherTier.Hours(2), weatherTier(2, 2, 180f, 180f))
    }

    @Test
    fun threeRowsShowDaysAsAList() {
        // 270 dp − 108 dp large header and gap = 162 dp; rows of at least 34 dp → 4 days.
        assertEquals(WeatherTier.Days(4), weatherTier(4, 3, 360f, 270f))
    }

    @Test
    fun daysAreCappedAtSeven() {
        assertEquals(WeatherTier.Days(7), weatherTier(4, 8, 360f, 720f))
    }

    @Test
    fun atLeastOneDayOrHour() {
        assertEquals(WeatherTier.Days(1), weatherTier(4, 3, 360f, 100f))
        assertEquals(WeatherTier.Hours(1), weatherTier(1, 2, 60f, 180f))
    }

    @Test
    fun dayListLeavesAGapBelowTheHeader() {
        // 96 dp large header + 12 dp gap + 6 rows of 34 dp = 312 dp; 324 dp fit 6 days, not 7.
        assertEquals(WeatherTier.Days(6), weatherTier(4, 4, 360f, 324f))
    }

    @Test
    fun aWeekFitsAFourRowCard() {
        // Measured on the phone: the card is 349 dp tall and must still show Thursday.
        assertEquals(WeatherTier.Days(7), weatherTier(4, 4, 360f, 349f))
    }

    @Test
    fun dayRowsStretchToFillButNotWithoutLimit() {
        assertEquals(241f / 7, dayRowHeightDp(349f, 7), 0.001f)
        assertEquals(WeatherSizes.DAY_ROW_MAX_DP, dayRowHeightDp(700f, 7), 0.001f)
        assertEquals(WeatherSizes.DAY_ROW_DP, dayRowHeightDp(100f, 1), 0.001f)
    }

    @Test
    fun dayRowsFitTheSpaceLeftAndTheFontSize() {
        // Normal font: all seven days, rows stretched to fill.
        assertEquals(DayRows(7, 241f / 7), dayRows(241f, 34f, 7))
        // Very large font: rows need 56 dp, so fewer days fit, and none is cut.
        assertEquals(DayRows(4, 56f), dayRows(241f, 56f, 7))
        // Never taller than the largest row, never fewer than one day.
        assertEquals(DayRows(2, WeatherSizes.DAY_ROW_MAX_DP), dayRows(400f, 34f, 2))
        assertEquals(DayRows(1, 60f), dayRows(20f, 60f, 7))
    }

    @Test
    fun theDayListHasTheLargeHeader() {
        assertEquals(96f, WeatherSizes.DAYS_HEADER_DP, 0f)
    }
}
