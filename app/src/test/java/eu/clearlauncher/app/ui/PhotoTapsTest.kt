package eu.clearlauncher.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoTapsTest {
    @Test
    fun tapsCountPerWidgetAndEndWithTheDay() {
        val t = PhotoTaps()
        t.tap(1, 100); t.tap(1, 100); t.tap(2, 100)
        assertEquals(2, t.taps(1, 100))
        assertEquals(1, t.taps(2, 100))
        assertEquals(0, t.taps(1, 101))
        t.tap(1, 101)
        assertEquals(1, t.taps(1, 101))
    }
}
