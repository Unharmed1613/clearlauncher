package eu.clearlauncher.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperColorTest {
    private fun argb(hex: Int) = (0xFF shl 24) or hex
    private fun r(c: Int) = (c shr 16) and 0xFF
    private fun g(c: Int) = (c shr 8) and 0xFF
    private fun b(c: Int) = c and 0xFF

    private val purple = argb(0x84296D)

    @Test
    fun darkToneKeepsTheHueAndCarriesWhiteText() {
        val tone = wallpaperTone(purple, dark = true)
        assertTrue("purple stays purple", r(tone) > b(tone) && b(tone) > g(tone))
        assertTrue("clearly not grey", r(tone) - g(tone) >= 30)
        assertFalse(darkContentOn(tone, 1f, tone))
    }

    @Test
    fun lightToneKeepsTheHueAndCarriesDarkText() {
        val tone = wallpaperTone(purple, dark = false)
        assertTrue(r(tone) > g(tone) && b(tone) > g(tone))
        assertTrue(darkContentOn(tone, 1f, tone))
    }

    @Test
    fun greyAndBlackPicturesStayGrey() {
        for (picture in listOf(0x777777, 0x060503, 0x000000, 0xFFFFFF)) {
            for (dark in listOf(true, false)) {
                val tone = wallpaperTone(argb(picture), dark)
                assertEquals(r(tone), g(tone))
                assertEquals(g(tone), b(tone))
            }
        }
    }

    @Test
    fun theFirstRealColourCountsNotTheBlackAroundIt() {
        assertEquals(purple, mainColor(listOf(argb(0x060503), purple, argb(0x2C366B))))
        assertEquals(argb(0x777777), mainColor(listOf(argb(0x777777), argb(0x060503))))
        assertEquals(null, mainColor(emptyList()))
    }
}
