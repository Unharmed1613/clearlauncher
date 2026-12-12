package eu.clearlauncher.app.data

import kotlin.math.pow

/** Contrast (WCAG) from which a part of a logo counts as visible; low, as logos are large shapes. */
private const val MIN_LOGO_CONTRAST = 1.6

/** Share of the logo that has to be visible. */
private const val MIN_VISIBLE_SHARE = 0.4

/**
 * Whether a logo stays recognisable on [background]: enough of its solid [pixels] (ARGB) differ
 * from it. A white logo on white does not, even with a small coloured accent.
 */
fun logoStandsOut(pixels: IntArray, background: Int): Boolean {
    val ground = luminance(background)
    var solid = 0
    var visible = 0
    for (pixel in pixels) {
        if (pixel ushr 24 < 128) continue
        solid++
        val l = luminance(pixel)
        if ((maxOf(l, ground) + 0.05) / (minOf(l, ground) + 0.05) >= MIN_LOGO_CONTRAST) visible++
    }
    return solid > 0 && visible >= solid * MIN_VISIBLE_SHARE
}

private fun luminance(color: Int): Double {
    fun channel(shift: Int): Double {
        val c = (color shr shift and 0xFF) / 255.0
        return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
}
