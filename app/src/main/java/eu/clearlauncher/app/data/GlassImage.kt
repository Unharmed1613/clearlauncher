package eu.clearlauncher.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/*
 * The wallpaper behind glass panels: cut to the screen the way Android shows it (centred, filling
 * the screen), made four times smaller and blurred once per wallpaper. Panels then only draw
 * their part of it, which costs next to nothing per frame.
 */

/**
 * The blurred wallpaper, covering exactly one screen, and its average colour; [clear] is the same
 * picture half as blurred, which liquid glass bends at its edge.
 */
class GlassImage(val bitmap: Bitmap, val average: Int, val clear: Bitmap = bitmap) {
    val image: ImageBitmap = bitmap.asImageBitmap()
}

object GlassImages {
    private val lock = Mutex()
    private var cached: Pair<String, GlassImage>? = null
    /** The small, sharp picture per wallpaper and screen, so moving the blur slider does not read it again. */
    private var sharp: Pair<String, IntArray>? = null

    /**
     * The blurred wallpaper for a screen of [screenW] × [screenH] pixels, or null without
     * a copy of it ([WallpaperCopy]) or with a live wallpaper.
     * Cached per wallpaper, so asking again after a resume is cheap.
     */
    suspend fun load(context: Context, screenW: Int, screenH: Int, blurPercent: Int): GlassImage? =
        withContext(Dispatchers.IO) {
            if (screenW <= 0 || screenH <= 0) return@withContext null
            lock.withLock {
                runCatching {
                    val (id, file) = WallpaperCopy.current(context) ?: return@runCatching null
                    val wallpaper = "$id/$screenW/$screenH"
                    val key = "$wallpaper/$blurPercent"
                    cached?.let { (k, image) -> if (k == key) return@runCatching image }
                    val w = (screenW / SHRINK).coerceAtLeast(1)
                    val h = (screenH / SHRINK).coerceAtLeast(1)
                    val source = sharp?.takeIf { it.first == wallpaper }?.second
                        ?: readSmall(file, w, h)?.also { sharp = wallpaper to it }
                        ?: return@runCatching null
                    val pixels = source.copyOf()
                    boxBlur(pixels, w, h, blurRadiusPx(blurPercent, w))
                    val bitmap = Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
                    val clearPixels = source.copyOf()
                    boxBlur(clearPixels, w, h, clearBlurRadiusPx(blurPercent, w))
                    val clear = Bitmap.createBitmap(clearPixels, w, h, Bitmap.Config.ARGB_8888)
                    GlassImage(bitmap, averageColor(pixels), clear).also { cached = key to it }
                }.onFailure { Log.w("GlassImages", "Cannot read the wallpaper", it) }.getOrNull()
            }
        }

    /**
     * The wallpaper sharp and four times smaller, cut to a screen of [screenW] × [screenH] pixels
     * like the glass; null without a copy or with a live wallpaper. Shares the glass's cache.
     */
    suspend fun small(context: Context, screenW: Int, screenH: Int): SmallPicture? =
        withContext(Dispatchers.IO) {
            if (screenW <= 0 || screenH <= 0) return@withContext null
            lock.withLock {
                runCatching {
                    val (id, file) = WallpaperCopy.current(context) ?: return@runCatching null
                    val wallpaper = "$id/$screenW/$screenH"
                    val w = (screenW / SHRINK).coerceAtLeast(1)
                    val h = (screenH / SHRINK).coerceAtLeast(1)
                    val pixels = sharp?.takeIf { it.first == wallpaper }?.second
                        ?: readSmall(file, w, h)?.also { sharp = wallpaper to it }
                        ?: return@runCatching null
                    SmallPicture(pixels, w, h)
                }.onFailure { Log.w("GlassImages", "Cannot read the wallpaper", it) }.getOrNull()
            }
        }

    /** The copy, [w] × [h] pixels small. */
    private fun readSmall(file: File, w: Int, h: Int): IntArray? {
        // Half the size is still twice what is needed.
        val options = BitmapFactory.Options().apply { inSampleSize = 2 }
        val bitmap = (BitmapFactory.decodeFile(file.path, options) ?: return null).cover(w, h)
        return IntArray(w * h).also { bitmap.getPixels(it, 0, w, 0, 0, w, h) }
    }

    private const val SHRINK = 4
}

/** Scale that makes a [srcW] × [srcH] picture cover [dstW] × [dstH], cutting off what sticks out. */
fun coverScale(srcW: Int, srcH: Int, dstW: Int, dstH: Int): Float =
    maxOf(dstW.toFloat() / srcW, dstH.toFloat() / srcH)

/** Blur radius in pixels of the small picture: at 100 % a tenth of its width. */
fun blurRadiusPx(percent: Int, width: Int): Int = width * percent.coerceIn(0, 100) / 1000

/**
 * Blur radius of liquid glass: half of frosted glass's, so the bent picture stays visible, but
 * at least 2 px (no more than frosted), or the text on it gets hard to read.
 */
fun clearBlurRadiusPx(percent: Int, width: Int): Int {
    val frosted = blurRadiusPx(percent, width)
    return maxOf(frosted / 2, minOf(frosted, 2))
}

/** Three box blurs in a row (close to a Gaussian blur), in place; edges repeat their pixels. */
fun boxBlur(pixels: IntArray, w: Int, h: Int, radius: Int) {
    if (radius <= 0 || w <= 0 || h <= 0) return
    val tmp = IntArray(pixels.size)
    repeat(3) {
        blurLine(pixels, tmp, w, h, radius, horizontal = true)
        blurLine(tmp, pixels, w, h, radius, horizontal = false)
    }
}

/** One box blur along rows ([horizontal]) or columns, from [src] into [dst]. */
private fun blurLine(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
    val lines = if (horizontal) h else w
    val length = if (horizontal) w else h
    val n = 2 * r + 1
    for (line in 0 until lines) {
        fun at(i: Int): Int {
            val c = i.coerceIn(0, length - 1)
            return if (horizontal) line * w + c else c * w + line
        }
        var a = 0; var red = 0; var g = 0; var b = 0
        for (i in -r..r) {
            val p = src[at(i)]
            a += p ushr 24; red += (p shr 16) and 0xFF; g += (p shr 8) and 0xFF; b += p and 0xFF
        }
        for (i in 0 until length) {
            dst[at(i)] = (((a + n / 2) / n) shl 24) or (((red + n / 2) / n) shl 16) or
                (((g + n / 2) / n) shl 8) or ((b + n / 2) / n)
            val out = src[at(i - r)]
            val inn = src[at(i + r + 1)]
            a += (inn ushr 24) - (out ushr 24)
            red += ((inn shr 16) and 0xFF) - ((out shr 16) and 0xFF)
            g += ((inn shr 8) and 0xFF) - ((out shr 8) and 0xFF)
            b += (inn and 0xFF) - (out and 0xFF)
        }
    }
}

/** Average of opaque ARGB pixels. */
fun averageColor(pixels: IntArray): Int {
    if (pixels.isEmpty()) return 0xFF000000.toInt()
    var r = 0L; var g = 0L; var b = 0L
    for (p in pixels) {
        r += (p shr 16) and 0xFF; g += (p shr 8) and 0xFF; b += p and 0xFF
    }
    val n = pixels.size
    return (0xFF shl 24) or ((r / n).toInt() shl 16) or ((g / n).toInt() shl 8) or (b / n).toInt()
}

/** A small picture of the wallpaper as one screen shows it; [pixels] must not be changed. */
class SmallPicture(val pixels: IntArray, val width: Int, val height: Int) {
    /** Average colour of the full-width band from [top] to [bottom], as fractions of the height. */
    fun averageOfRows(top: Float, bottom: Float): Int = averageOfRows(pixels, width, height, top, bottom)
}

/**
 * Average colour of the rows of a [w] × [h] picture from [top] to [bottom] (fractions of its
 * height, clamped to the picture; at least one row).
 */
fun averageOfRows(pixels: IntArray, w: Int, h: Int, top: Float, bottom: Float): Int {
    if (w <= 0 || h <= 0 || pixels.size < w * h) return averageColor(IntArray(0))
    val from = (top.coerceIn(0f, 1f) * h).toInt().coerceIn(0, h - 1)
    val to = (bottom.coerceIn(0f, 1f) * h).toInt().coerceIn(from + 1, h)
    return averageColor(pixels.copyOfRange(from * w, to * w))
}

/** [argb] under a black film of [percent] opacity; its own alpha stays. */
fun darken(argb: Int, percent: Int): Int {
    val keep = 100 - percent.coerceIn(0, 100)
    fun part(shift: Int) = (((argb shr shift) and 0xFF) * keep / 100) shl shift
    return (argb and 0xFF000000.toInt()) or part(16) or part(8) or part(0)
}

/** Whether text on [tintArgb] at [tintAlpha] over a picture of [averageArgb] should be dark. */
fun darkContentOn(tintArgb: Int, tintAlpha: Float, averageArgb: Int): Boolean {
    val alpha = tintAlpha.coerceIn(0f, 1f)
    fun mix(shift: Int) = ((tintArgb shr shift) and 0xFF) * alpha + ((averageArgb shr shift) and 0xFF) * (1 - alpha)
    val luminance = (0.2126f * mix(16) + 0.7152f * mix(8) + 0.0722f * mix(0)) / 255f
    return luminance > 0.5f
}
