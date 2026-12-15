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
    val bins = FloatArray(BINS)
    var opaque = 0
    var colourful = 0
    var brightness = 0f
    for (argb in pixels) {
        if ((argb ushr 24) < 128) continue
        val r = (argb shr 16 and 0xFF) / 255f
        val g = (argb shr 8 and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val s = if (max == 0f) 0f else (max - min) / max
        opaque++
        brightness += max
        if (s < 0.3f || max < 0.25f) continue
        colourful++
        bins[(hue(r, g, b, max, min) / 360f * BINS).toInt().coerceIn(0, BINS - 1)] += s * max
    }
    if (opaque == 0) return EMPTY
    if (colourful < opaque * 0.05f) return GREY + (1f - brightness / opaque) * 100f

    // Strongest bin with its neighbours, averaged on the colour circle.
    val peak = bins.indices.maxBy { bins[it] }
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
private const val GREY = 1000f
private const val EMPTY = 2000f
