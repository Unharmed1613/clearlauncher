package eu.clearlauncher.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.size
import eu.clearlauncher.app.weather.Sky
import eu.clearlauncher.app.weather.conditionLabel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Line symbol for [sky], with a moon instead of the sun at [night]; drawn on a 24-unit grid. */
@Composable
fun WeatherIcon(sky: Sky, night: Boolean, size: Dp, color: Color, modifier: Modifier = Modifier) {
    val description = stringResource(conditionLabel(sky))
    Canvas(modifier.size(size).semantics { contentDescription = description }) {
        val u = this.size.minDimension / 24f
        val stroke = Stroke(width = 1.7f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (sky) {
            Sky.Clear -> if (night) moon(Offset(12f * u, 12f * u), 7f * u, color, stroke) else sun(Offset(12f * u, 12f * u), 4.5f * u, color, stroke)
            Sky.PartlyCloudy -> {
                val cloud = cloudPath(Rect(7f * u, 9f * u, 23f * u, 20f * u))
                // The cloud covers the sun or moon behind it.
                clipPath(cloud, ClipOp.Difference) {
                    if (night) moon(Offset(8.5f * u, 8.5f * u), 5.5f * u, color, stroke)
                    else sun(Offset(8.5f * u, 8.5f * u), 3.2f * u, color, stroke)
                }
                drawPath(cloud, color, style = stroke)
            }
            Sky.Cloudy -> drawPath(cloudPath(Rect(2.5f * u, 5f * u, 21.5f * u, 18f * u)), color, style = stroke)
            Sky.Fog -> {
                drawPath(cloudPath(Rect(4f * u, 3f * u, 20f * u, 13f * u)), color, style = stroke)
                line(4f, 16.5f, 20f, 16.5f, u, color, stroke)
                line(6f, 20.5f, 18f, 20.5f, u, color, stroke)
            }
            Sky.Rain, Sky.Sleet, Sky.Snow, Sky.Thunder -> {
                drawPath(cloudPath(Rect(3f * u, 2.5f * u, 21f * u, 14f * u)), color, style = stroke)
                when (sky) {
                    Sky.Rain -> for (x in listOf(8f, 12f, 16f)) line(x, 16.5f, x - 1.5f, 21f, u, color, stroke)
                    Sky.Snow -> for (x in listOf(8f, 12f, 16f)) dot(x, if (x == 12f) 20.5f else 18f, u, color)
                    Sky.Sleet -> {
                        line(9f, 16.5f, 7.5f, 21f, u, color, stroke)
                        dot(12.5f, 19.5f, u, color)
                        line(17f, 16.5f, 15.5f, 21f, u, color, stroke)
                    }
                    else -> {
                        val bolt = Path().apply {
                            moveTo(13f * u, 15f * u)
                            lineTo(10f * u, 19f * u)
                            lineTo(13.5f * u, 19f * u)
                            lineTo(11f * u, 23f * u)
                        }
                        drawPath(bolt, color, style = stroke)
                    }
                }
            }
        }
    }
}

private fun DrawScope.sun(center: Offset, radius: Float, color: Color, stroke: Stroke) {
    drawCircle(color, radius, center, style = stroke)
    for (i in 0 until 8) {
        val a = i * PI / 4
        val from = center + Offset(cos(a).toFloat(), sin(a).toFloat()) * (radius * 1.55f)
        val to = center + Offset(cos(a).toFloat(), sin(a).toFloat()) * (radius * 2.05f)
        drawLine(color, from, to, stroke.width, StrokeCap.Round)
    }
}

private fun DrawScope.moon(center: Offset, radius: Float, color: Color, stroke: Stroke) {
    val outer = Path().apply { addOval(Rect(center, radius)) }
    val bite = Path().apply { addOval(Rect(center + Offset(radius * 0.55f, -radius * 0.45f), radius * 0.85f)) }
    drawPath(Path.combine(PathOperation.Difference, outer, bite), color, style = stroke)
}

/** A cloud filling [box]: three bumps over a flat base. */
private fun cloudPath(box: Rect): Path {
    val w = box.width
    val h = box.height
    fun circle(cx: Float, cy: Float, r: Float) = Path().apply { addOval(Rect(Offset(box.left + cx * w, box.top + cy * h), r * h)) }
    val base = Path().apply { addRect(Rect(box.left + 0.2f * w, box.top + 0.5f * h, box.left + 0.76f * w, box.bottom)) }
    var path = Path.combine(PathOperation.Union, circle(0.2f, 0.75f, 0.25f), circle(0.47f, 0.48f, 0.42f))
    path = Path.combine(PathOperation.Union, path, circle(0.76f, 0.68f, 0.32f))
    return Path.combine(PathOperation.Union, path, base)
}

private fun DrawScope.line(x1: Float, y1: Float, x2: Float, y2: Float, u: Float, color: Color, stroke: Stroke) =
    drawLine(color, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), stroke.width, StrokeCap.Round)

private fun DrawScope.dot(x: Float, y: Float, u: Float, color: Color) =
    drawCircle(color, 1.3f * u, Offset(x * u, y * u))
