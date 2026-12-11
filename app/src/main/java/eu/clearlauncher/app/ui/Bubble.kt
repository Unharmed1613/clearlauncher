package eu.clearlauncher.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupPositionProvider
import kotlin.math.roundToInt

/* A speech-bubble popup: a rounded box with a small tip pointing at the item it belongs to. */

val BubbleTipWidth = 18.dp
val BubbleTipHeight = 9.dp
val BubbleGap = 6.dp

/** Where the bubble's tip sits: [x] from the bubble's left edge, pointing down (bubble above the anchor) or up. */
data class Tip(val x: Float, val pointsDown: Boolean)

/**
 * Places a bubble of [size] (tip included) above [anchor], or below it if there is no room, inside
 * [area]. Returns its top-left corner and where its tip must sit to point at the anchor's centre.
 */
fun placeBubble(anchor: Rect, size: IntSize, area: IntSize, gapPx: Int, tipInsetPx: Float): Pair<IntOffset, Tip> {
    val x = (anchor.center.x - size.width / 2f).roundToInt()
        .coerceIn(gapPx, (area.width - size.width - gapPx).coerceAtLeast(gapPx))
    val above = anchor.top.roundToInt() - size.height - gapPx
    val pointsDown = above > gapPx * 4
    val y = if (pointsDown) above else anchor.bottom.roundToInt() + gapPx
    val maxTip = (size.width - tipInsetPx).coerceAtLeast(tipInsetPx)
    val tip = Tip((anchor.center.x - x).coerceIn(tipInsetPx, maxTip), pointsDown)
    return IntOffset(x, y.coerceIn(0, (area.height - size.height).coerceAtLeast(0))) to tip
}

/** [placeBubble] for a [androidx.compose.ui.window.Popup]; reports the tip through [onTip]. */
class BubblePosition(
    private val anchor: Rect,
    private val gapPx: Int,
    private val tipInsetPx: Float,
    private val onTip: (Tip) -> Unit,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val (offset, tip) = placeBubble(anchor, popupContentSize, windowSize, gapPx, tipInsetPx)
        onTip(tip)
        return offset
    }
}

/** A rounded rectangle with a small triangular tip on its top or bottom edge. */
class BubbleShape(
    private val corner: Dp,
    private val tip: Tip,
    private val tipWidth: Dp = BubbleTipWidth,
    private val tipHeight: Dp = BubbleTipHeight,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { corner.toPx() }
        val tw = with(density) { tipWidth.toPx() }
        val th = with(density) { tipHeight.toPx() }
        val top = if (tip.pointsDown) 0f else th
        val bottom = if (tip.pointsDown) size.height - th else size.height
        val body = Path().apply {
            addRoundRect(RoundRect(0f, top, size.width, bottom, CornerRadius(r)))
        }
        if (tip.x < 0f) return Outline.Generic(body) // no anchor: no tip
        val cx = tip.x.coerceIn(r + tw / 2, (size.width - r - tw / 2).coerceAtLeast(r + tw / 2))
        val triangle = Path().apply {
            if (tip.pointsDown) {
                moveTo(cx - tw / 2, bottom - 1f)
                lineTo(cx, size.height)
                lineTo(cx + tw / 2, bottom - 1f)
            } else {
                moveTo(cx - tw / 2, top + 1f)
                lineTo(cx, 0f)
                lineTo(cx + tw / 2, top + 1f)
            }
            close()
        }
        return Outline.Generic(Path.combine(PathOperation.Union, body, triangle))
    }
}

/** How far the tip may move from the bubble's edges: past the rounded corner. */
fun Density.tipInsetPx(corner: Dp): Float = (corner + BubbleTipWidth / 2).toPx()

/**
 * Content padding that keeps the tip's height free on the side it is drawn on. Both sides together
 * always add [BubbleTipHeight], so the bubble's size does not change when the tip flips.
 */
fun bubblePadding(tip: Tip, horizontal: Dp, vertical: Dp) = PaddingValues(
    start = horizontal,
    end = horizontal,
    top = if (tip.pointsDown) vertical else vertical + BubbleTipHeight,
    bottom = if (tip.pointsDown) vertical + BubbleTipHeight else vertical,
)

/** The thin light outline around a bubble. */
@Composable
fun bubbleBorder() = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f))
