package eu.clearlauncher.app.data

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * The colour "Hintergrundbild" stands for: the main colour of the homescreen's wallpaper itself.
 * Android's Material You palette does not do for that: it may be set to a fixed colour or to
 * grey, and its surface tones are nearly neutral. Reading the colours needs no permission.
 */

/** Below this difference between the channels a colour counts as grey. */
private const val MIN_CHROMA = 24

private fun chroma(argb: Int): Int {
    val r = (argb shr 16) and 0xFF; val g = (argb shr 8) and 0xFF; val b = argb and 0xFF
    return maxOf(r, g, b) - minOf(r, g, b)
}

/** The first of [colors] (most important first) that is not grey or black, else the first. */
fun mainColor(colors: List<Int>): Int? = colors.firstOrNull { chroma(it) >= MIN_CHROMA } ?: colors.firstOrNull()

/** [color] as a panel's tone: its hue, dark enough for white text or light enough for dark text. */
fun wallpaperTone(color: Int, dark: Boolean): Int {
    val r = ((color shr 16) and 0xFF) / 255f
    val g = ((color shr 8) and 0xFF) / 255f
    val b = (color and 0xFF) / 255f
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val span = max - min
    val lightness = (max + min) / 2
    val hue = when {
        span == 0f -> 0f
        max == r -> ((g - b) / span).mod(6f)
        max == g -> (b - r) / span + 2
        else -> (r - g) / span + 4
    }
    val saturation = if (chroma(color) < MIN_CHROMA) 0f else (span / (1 - abs(2 * lightness - 1))).coerceAtMost(0.6f)
    return hsl(hue, saturation, if (dark) 0.18f else 0.9f)
}

/** Opaque colour; [hue] in sixths of the circle. */
private fun hsl(hue: Float, saturation: Float, lightness: Float): Int {
    val c = (1 - abs(2 * lightness - 1)) * saturation
    val x = c * (1 - abs(hue.mod(2f) - 1))
    val (r, g, b) = when (hue.toInt()) {
        0 -> Triple(c, x, 0f)
        1 -> Triple(x, c, 0f)
        2 -> Triple(0f, c, x)
        3 -> Triple(0f, x, c)
        4 -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    val m = lightness - c / 2
    fun part(v: Float) = ((v + m) * 255).roundToInt().coerceIn(0, 255)
    return (0xFF shl 24) or (part(r) shl 16) or (part(g) shl 8) or part(b)
}

fun WallpaperColors.mainColor(): Int? =
    mainColor(listOfNotNull(primaryColor, secondaryColor, tertiaryColor).map { it.toArgb() })

/** Main colour of the homescreen's wallpaper; null if Android knows none (some live wallpapers). */
fun readWallpaperColor(context: Context): Int? =
    runCatching { WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.mainColor() }.getOrNull()
