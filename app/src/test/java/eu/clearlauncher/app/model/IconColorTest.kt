package eu.clearlauncher.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IconColorTest {
    private fun solid(argb: Int, n: Int = 100) = IntArray(n) { argb }

    private val red = 0xFFE53935.toInt()
    private val orange = 0xFFFB8C00.toInt()
    private val yellow = 0xFFFDD835.toInt()
    private val green = 0xFF43A047.toInt()
    private val blue = 0xFF1E88E5.toInt()
    private val purple = 0xFF8E24AA.toInt()
    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF111111.toInt()
    private val clear = 0x00000000

    @Test
    fun spectrumRunsFromBlueToRed() {
        val keys = listOf(red, orange, yellow, green, blue, purple).associateWith { iconColorKey(solid(it)) }
        val order = keys.entries.sortedBy { it.value }.map { it.key }
        assertEquals(listOf(purple, blue, green, yellow, orange, red), order)
    }

    @Test
    fun greyIconsComeAfterAllColoursLightBeforeDark() {
        val w = iconColorKey(solid(white))
        val k = iconColorKey(solid(black))
        assertTrue(w > iconColorKey(solid(red)))
        assertTrue(k > w)
    }

    @Test
    fun whiteTileWithBlueLogoCountsAsBlue() {
        // Many icons are a white plate with a small coloured logo: the logo decides.
        val pixels = IntArray(100) { if (it < 20) blue else white }
        assertEquals(iconColorKey(solid(blue)), iconColorKey(pixels), 2f)
    }

    @Test
    fun transparentPixelsAreIgnored() {
        val pixels = IntArray(100) { if (it < 30) green else clear }
        assertEquals(iconColorKey(solid(green)), iconColorKey(pixels), 2f)
    }

    @Test
    fun emptyIconSortsLast() {
        assertTrue(iconColorKey(IntArray(0)) > iconColorKey(solid(black)))
    }

    @Test
    fun mainColourOfWhiteTileWithBlueLogoIsBlue() =
        assertEquals(blue, iconMainColor(solid(white, 80) + solid(blue, 20)))

    @Test
    fun greyOrEmptyIconHasNoMainColour() {
        assertNull(iconMainColor(solid(white)))
        assertNull(iconMainColor(solid(black)))
        assertNull(iconMainColor(solid(clear)))
    }
}
