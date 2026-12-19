package eu.clearlauncher.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.R
import eu.clearlauncher.app.model.IndexLetter
import eu.clearlauncher.app.model.letterStep
import kotlin.math.roundToInt

/** Width of the strip at the drawer's end edge that belongs to the A–Z bar. */
internal val ScrollBarWidth = 28.dp

/**
 * The bar at rest: a faint line, so it is there without getting in the way. [share] of the height:
 * the settings preview shows only a part of the screen and draws it all the way, to have it in view.
 */
@Composable
internal fun ScrollBarLine(modifier: Modifier = Modifier, share: Float = 0.5f) {
    Box(
        modifier
            .fillMaxHeight(share)
            .width(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)),
    )
}

/**
 * The drawer's fast scroll bar: a thin line at the end edge; touching or dragging it shows
 * the letters and a bubble with the current one, and jumps the list there ([onLetter]).
 * [letters] are in list order; with [reversed] (drawer from the bottom) the first lies at the bottom.
 */
@Composable
fun AlphabetScrollBar(letters: List<IndexLetter>, reversed: Boolean, onLetter: (IndexLetter) -> Unit, modifier: Modifier = Modifier) {
    if (letters.isEmpty()) return
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    // Top to bottom as drawn.
    val drawn = if (reversed) letters.asReversed() else letters
    var active by remember { mutableStateOf<IndexLetter?>(null) }
    var touchY by remember { mutableFloatStateOf(0f) }
    var heightPx by remember { mutableIntStateOf(1) }
    val description = stringResource(R.string.drawer_scrollbar)

    fun pick(y: Float) {
        touchY = y.coerceIn(0f, heightPx.toFloat())
        val letter = drawn[(touchY / heightPx * drawn.size).toInt().coerceIn(0, drawn.lastIndex)]
        if (letter != active) {
            active = letter
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onLetter(letter)
        }
    }

    Box(
        modifier
            .fillMaxHeight()
            .padding(vertical = 16.dp)
            .width(ScrollBarWidth)
            .onSizeChanged { heightPx = it.height.coerceAtLeast(1) }
            .pointerInput(drawn) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    pick(down.position.y)
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.consume()
                        pick(change.position.y)
                    }
                    active = null
                }
            }
            .semantics {
                contentDescription = description
                customActions = letters.map { letter -> CustomAccessibilityAction(letter.letter) { onLetter(letter); true } }
            },
    ) {
        val current = active
        // The drawer's text colour; it does not set LocalContentColor when it follows the theme.
        val color = MaterialTheme.colorScheme.onSurface
        if (current == null) {
            ScrollBarLine(Modifier.align(Alignment.Center))
        } else {
            // Sized to the bar, so the system font scale must not push letters over each other.
            val letterSize = with(density) { 11.dp.toSp() }
            val lineHeight = 14.dp
            val step = letterStep(drawn.size, heightPx.toFloat(), with(density) { lineHeight.toPx() })
            Column(Modifier.fillMaxHeight().fillMaxWidth()) {
                drawn.forEachIndexed { i, letter ->
                    // An equal share for every letter, drawn or not: the finger picks by the same shares.
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        if (i % step == 0) Text(
                            letter.letter,
                            fontSize = letterSize,
                            lineHeight = with(density) { lineHeight.toSp() },
                            fontWeight = if (letter == current) FontWeight.Bold else FontWeight.Normal,
                            color = if (letter == current) MaterialTheme.colorScheme.primary else color.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.wrapContentSize(unbounded = true),
                        )
                    }
                }
            }
            val bubble = 56.dp
            Box(
                Modifier
                    .offset {
                        IntOffset(-(bubble + 16.dp).roundToPx(), (touchY - bubble.toPx() / 2).roundToInt())
                    }
                    // Wider than the bar: without this the bar's width squeezes the circle.
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .size(bubble)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    current.letter,
                    fontSize = with(density) { 28.dp.toSp() },
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}
