package eu.clearlauncher.app.data

import android.graphics.Matrix
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import eu.clearlauncher.app.model.IconShape
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** Outline of [shape] filling a square of [size] px, starting at 0,0. */
fun IconShape.path(size: Float): Path = when (this) {
    IconShape.System -> systemMask(size)
    IconShape.Circle -> Path().apply { addOval(RectF(0f, 0f, size, size), Path.Direction.CW) }
    IconShape.Squircle -> superellipse(size, exponent = 3.0)
    IconShape.Rounded -> roundRect(size, 0.14f, 0.14f, 0.14f, 0.14f)
    IconShape.Square -> roundRect(size, 0.04f, 0.04f, 0.04f, 0.04f)
    IconShape.Teardrop -> roundRect(size, 0.5f, 0.5f, 0.12f, 0.5f)
}

/** The device's icon mask, as used by AdaptiveIconDrawable. */
private fun systemMask(size: Float): Path {
    val drawable = AdaptiveIconDrawable(ColorDrawable(0), null)
    drawable.setBounds(0, 0, 100, 100)
    return Path(drawable.iconMask).apply { transform(Matrix().apply { setScale(size / 100f, size / 100f) }) }
}

/** Corner radii as a fraction of [size]: top left, top right, bottom right, bottom left. */
private fun roundRect(size: Float, tl: Float, tr: Float, br: Float, bl: Float): Path = Path().apply {
    val r = floatArrayOf(tl, tl, tr, tr, br, br, bl, bl).map { it * size }.toFloatArray()
    addRoundRect(RectF(0f, 0f, size, size), r, Path.Direction.CW)
}

private fun superellipse(size: Float, exponent: Double): Path = Path().apply {
    val half = size / 2f
    val steps = 96
    for (i in 0..steps) {
        val t = 2 * Math.PI * i / steps
        val c = cos(t)
        val s = sin(t)
        val x = half + half * (abs(c).pow(2 / exponent) * sign(c)).toFloat()
        val y = half + half * (abs(s).pow(2 / exponent) * sign(s)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}
