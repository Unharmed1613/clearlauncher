package eu.clearlauncher.app.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassImageTest {
    private fun argb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    private fun red(c: Int) = (c shr 16) and 0xFF

    @Test
    fun coverScaleFillsTheScreenLikeTheSystemDoes() {
        // A wide picture on a tall screen is scaled to the screen's height.
        assertEquals(2f, coverScale(srcW = 1000, srcH = 500, dstW = 500, dstH = 1000), 0.0001f)
        // A picture already tall enough is scaled to the width.
        assertEquals(0.5f, coverScale(srcW = 1000, srcH = 3000, dstW = 500, dstH = 1000), 0.0001f)
    }

    @Test
    fun blurLeavesAnEvenColourAsItIs() {
        val pixels = IntArray(20 * 10) { argb(10, 120, 200) }
        val copy = pixels.copyOf()
        boxBlur(pixels, 20, 10, 4)
        assertArrayEquals(copy, pixels)
    }

    @Test
    fun blurSpreadsABrightPointAndKeepsItsBrightness() {
        val w = 31
        val h = 31
        val pixels = IntArray(w * h) { argb(0, 0, 0) }
        pixels[15 * w + 15] = argb(255, 255, 255)
        boxBlur(pixels, w, h, 3)
        assertTrue(red(pixels[15 * w + 15]) < 255)
        assertTrue(red(pixels[15 * w + 17]) > 0)
        val sum = pixels.sumOf { red(it) }
        // Rounding loses a little on the way.
        assertTrue("sum $sum", sum in 200..260)
    }

    @Test
    fun blurRadiusZeroChangesNothing() {
        val pixels = IntArray(9) { argb(it * 20, 0, 0) }
        val copy = pixels.copyOf()
        boxBlur(pixels, 3, 3, 0)
        assertArrayEquals(copy, pixels)
    }

    @Test
    fun blurRadiusGrowsWithThePercentage() {
        assertEquals(0, blurRadiusPx(0, 270))
        assertEquals(27, blurRadiusPx(100, 270))
        assertEquals(16, blurRadiusPx(60, 270))
    }

    @Test
    fun liquidGlassIsHalfAsBlurredButKeepsTextReadable() {
        assertEquals(0, clearBlurRadiusPx(0, 270))
        assertEquals(13, clearBlurRadiusPx(100, 270))
        assertEquals(8, clearBlurRadiusPx(60, 270))
        // At little blur it keeps 2 px, or the text on it gets hard to read.
        assertEquals(2, clearBlurRadiusPx(10, 306))
        assertEquals(1, clearBlurRadiusPx(5, 306))
    }

    @Test
    fun averageColourOfTwoHalves() {
        val pixels = IntArray(4) { if (it < 2) argb(200, 0, 0) else argb(0, 0, 100) }
        assertEquals(argb(100, 0, 50), averageColor(pixels))
    }

    @Test
    fun contentIsDarkOnLightTint() {
        val darkPicture = argb(20, 20, 30)
        val brightPicture = argb(235, 235, 225)
        // Strong white over a dark picture: dark text.
        assertTrue(darkContentOn(argb(255, 255, 255), 0.9f, darkPicture))
        // Light tint at 30 % over a dark picture stays dark: light text.
        assertFalse(darkContentOn(argb(255, 255, 255), 0.3f, darkPicture))
        // Dark tint over a bright picture at 30 %: still bright, dark text.
        assertTrue(darkContentOn(argb(0, 0, 0), 0.3f, brightPicture))
        assertFalse(darkContentOn(argb(0, 0, 0), 0.8f, brightPicture))
    }

    @Test
    fun darkenMovesAColourTowardsBlackAndKeepsItsAlpha() {
        assertEquals(argb(200, 100, 50), darken(argb(200, 100, 50), 0))
        assertEquals(argb(100, 50, 25), darken(argb(200, 100, 50), 50))
        assertEquals(argb(0, 0, 0), darken(argb(200, 100, 50), 100))
    }

    @Test
    fun fullyDarkenedGlassGetsLightTextEvenOnABrightPicture() {
        val white = argb(255, 255, 255)
        assertFalse(darkContentOn(darken(white, 100), 0.2f, darken(white, 100)))
    }

    @Test
    fun averageOfRowsTakesOnlyTheBand() {
        // 2 × 4: two white rows on top, two black rows below.
        val white = argb(255, 255, 255)
        val black = argb(0, 0, 0)
        val pixels = intArrayOf(white, white, white, white, black, black, black, black)
        assertEquals(white, averageOfRows(pixels, 2, 4, 0f, 0.5f))
        assertEquals(black, averageOfRows(pixels, 2, 4, 0.5f, 1f))
        assertEquals(127, red(averageOfRows(pixels, 2, 4, 0f, 1f)))
        // Outside the picture or empty: clamped to at least one row.
        assertEquals(black, averageOfRows(pixels, 2, 4, 1.2f, 1.5f))
        assertEquals(white, averageOfRows(pixels, 2, 4, -1f, 0f))
    }
}
