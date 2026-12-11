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
        // 84 dp header + 12 dp gap + 5 rows of 40 dp = 296 dp; 324 dp fit 5 days, not 6.
        assertEquals(WeatherTier.Days(5), weatherTier(4, 4, 360f, 324f))
    }
}
