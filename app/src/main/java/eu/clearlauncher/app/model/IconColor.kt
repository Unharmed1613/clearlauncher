package eu.clearlauncher.app.model

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Sort key for the drawer's "By colour" order, from an icon's ARGB pixels (a small scaled copy
 * is enough). Coloured icons run from purple through blue, green, yellow and orange to red
 * (0..360); icons without a clear colour follow from light to dark (1000..1100); an empty
 * icon comes last. The strongest colour decides, so a white tile with a blue logo counts as blue.
 */
fun iconColorKey(pixels: IntArray): Float {
    val colours = coloursOf(pixels)
    if (colours.opaque == 0) return EMPTY
    if (!colours.colourful) return GREY + (1f - colours.brightness / colours.opaque) * 100f
    val bins = colours.bins

    // Strongest bin with its neighbours, averaged on the colour circle.
    val peak = colours.peak
    var x = 0f
    var y = 0f
    for (d in -1..1) {
        val i = (peak + d + BINS) % BINS
        val angle = Math.toRadians(((i + 0.5f) * 360f / BINS).toDouble())
        x += (cos(angle) * bins[i]).toFloat()
        y += (sin(angle) * bins[i]).toFloat()
    }
    val h = ((Math.toDegrees(atan2(y, x).toDouble()) + 360.0) % 360.0).toFloat()
    // Red sits at the end: hues just below 360 (crimson) join it instead of starting the list.
    return 360f - (h + 30f) % 360f
}

/**
 * The colour a dot on the icon takes: the average of its strongest colour, opaque ARGB.
 * Null for an icon without a clear colour, by the same measure as [iconColorKey].
 */
fun iconMainColor(pixels: IntArray): Int? {
    val colours = coloursOf(pixels)
    if (colours.opaque == 0 || !colours.colourful) return null
    val wanted = (-1..1).map { (colours.peak + it + BINS) % BINS }
    var r = 0L
    var g = 0L
    var b = 0L
    var n = 0
    for (argb in pixels) {
        if (binOf(argb) !in wanted) continue
        r += argb shr 16 and 0xFF
        g += argb shr 8 and 0xFF
        b += argb and 0xFF
        n++
    }
    return (0xFF shl 24) or ((r / n).toInt() shl 16) or ((g / n).toInt() shl 8) or (b / n).toInt()
}

private class Colours(val bins: FloatArray, val opaque: Int, val brightness: Float, val colourful: Boolean) {
    /** The strongest bin. */
    val peak: Int get() = bins.indices.maxBy { bins[it] }
}

private fun coloursOf(pixels: IntArray): Colours {
    val bins = FloatArray(BINS)
    var opaque = 0
    var colourful = 0
    var brightness = 0f
    for (argb in pixels) {
        if ((argb ushr 24) < 128) continue
        val max = maxOf(argb shr 16 and 0xFF, argb shr 8 and 0xFF, argb and 0xFF) / 255f
        val min = minOf(argb shr 16 and 0xFF, argb shr 8 and 0xFF, argb and 0xFF) / 255f
        opaque++
        brightness += max
        val bin = binOf(argb)
        if (bin == NO_BIN) continue
        colourful++
        bins[bin] += (max - min) / max * max
    }
    return Colours(bins, opaque, brightness, opaque > 0 && colourful >= opaque * 0.05f)
}

/** The colour bin of a pixel, [NO_BIN] if it is transparent, grey or nearly black. */
private fun binOf(argb: Int): Int {
    if ((argb ushr 24) < 128) return NO_BIN
    val r = (argb shr 16 and 0xFF) / 255f
    val g = (argb shr 8 and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val s = if (max == 0f) 0f else (max - min) / max
    if (s < 0.3f || max < 0.25f) return NO_BIN
    return (hue(r, g, b, max, min) / 360f * BINS).toInt().coerceIn(0, BINS - 1)
}

private fun hue(r: Float, g: Float, b: Float, max: Float, min: Float): Float {
    val d = max - min
    if (d == 0f) return 0f
    val h = when (max) {
        r -> 60f * (((g - b) / d) % 6f)
        g -> 60f * ((b - r) / d + 2f)
        else -> 60f * ((r - g) / d + 4f)
    }
    return (h + 360f) % 360f
}

private const val BINS = 36
private const val NO_BIN = -1
private const val GREY = 1000f
private const val EMPTY = 2000f
