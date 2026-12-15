package eu.clearlauncher.app.settings

import android.os.SystemClock
import android.view.ViewConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.R
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One step from [value] up ([delta] = 1) or down (-1): lands on a multiple of [step], inside [range]. */
fun stepValue(value: Int, delta: Int, step: Int, range: IntRange): Int {
    val next = if (delta > 0) Math.floorDiv(value, step) * step + step else -Math.floorDiv(-value, step) * step - step
    return next.coerceIn(range)
}

private const val REPEAT_DELAY_MS = 400L
private const val REPEAT_INTERVAL_MS = 80L

/**
 * A value on a slider with round − and + buttons (hold to keep stepping) and, only while the value
 * differs from [default], an eraser in the header that sets it back: [onReset], or else `onChange(default)`.
 */
@Composable
fun ValueSlider(
    title: String,
    value: Int,
    default: Int,
    range: IntRange,
    step: Int,
    format: (Int) -> String,
    modifier: Modifier = Modifier,
    onReset: (() -> Unit)? = null,
    onChange: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp)) {
        // 48 dp is the eraser button's size, so the header keeps its height with or without it and nothing below moves.
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface, modifier = Modifier.weight(1f))
            if (value != default) {
                IconButton(onClick = { if (onReset != null) onReset() else onChange(default) }) {
                    Icon(EraserSymbol, stringResource(R.string.reset_value), tint = colors.onSurfaceVariant)
                }
            }
            Text(format(value), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            StepButton("−", enabled = value > range.first, value = value, delta = -1, step = step, range = range, onChange = onChange)
            // No `steps`: those make the track draw a dot for every step. Snapping happens here, and the
            // shown value always comes from the settings, so the thumb still jumps from step to step.
            Slider(
                value = value.toFloat(),
                onValueChange = { v -> onChange((Math.round(v / step) * step).coerceIn(range)) },
                valueRange = range.first.toFloat()..range.last.toFloat(),
                modifier = Modifier.weight(1f),
            )
            StepButton("+", enabled = value < range.last, value = value, delta = 1, step = step, range = range, onChange = onChange)
        }
    }
}

/** What the first part of a touch on a step button turned out to be. */
internal enum class TouchStart {
    /** Lifted before the tap timeout: one step, no repeat. */
    Tap,

    /** Taken over (a page scroll consumed it, or it left the button) before the tap timeout: no step at all. */
    Cancelled,

    /** Still down and unconsumed at the tap timeout: one step now, the repeat may follow. */
    Held,
}

/**
 * [ended] says whether the wait for up-or-cancellation finished before the tap timeout,
 * [lifted] whether it finished with an unconsumed lift (rather than a cancellation).
 */
internal fun touchStart(ended: Boolean, lifted: Boolean): TouchStart = when {
    !ended -> TouchStart.Held
    lifted -> TouchStart.Tap
    else -> TouchStart.Cancelled
}

/**
 * Time after touch-down at which a held finger makes its next step, given the [done] steps so far
 * (the first one was made at the tap timeout): 400 ms after down, then every 80 ms.
 */
internal fun nextHoldStepAt(done: Int): Long = REPEAT_DELAY_MS + (done - 1).coerceAtLeast(0) * REPEAT_INTERVAL_MS

/**
 * Round tonal button laid out like FilledTonalIconButton (40 dp circle, 48 dp touch target).
 *
 * Touch: like `clickable` inside a scrolling page, nothing happens on touch-down. Whichever comes first,
 * a lift (tap: one step) or the tap timeout (hold: one step, then from 400 ms after down every 80 ms),
 * counts only while no scroll has consumed the gesture; a scroll that starts on the button changes
 * nothing, and one that takes over during a hold stops the repeat. A lift never adds a step.
 * Accessibility clicks and Enter / D-pad centre are separate paths that step exactly once; no state is
 * shared between the paths. Press interactions are emitted only for committed steps, so the ripple
 * never flashes for a scroll.
 */
@Composable
private fun StepButton(
    label: String,
    enabled: Boolean,
    value: Int,
    delta: Int,
    step: Int,
    range: IntRange,
    onChange: (Int) -> Unit,
) {
    // Gestures and the repeat outlive recompositions, so they read the newest values and callback.
    val current by rememberUpdatedState(value)
    val currentStep by rememberUpdatedState(step)
    val currentRange by rememberUpdatedState(range)
    val change by rememberUpdatedState(onChange)
    val interactions = remember { MutableInteractionSource() }
    val colors = IconButtonDefaults.filledTonalIconButtonColors()
    val container = if (enabled) colors.containerColor else colors.disabledContainerColor
    val content = if (enabled) colors.contentColor else colors.disabledContentColor
    fun stepOnce() = change(stepValue(current, delta, currentStep, currentRange))
    // Key presses ripple from the middle of the 40 dp circle, as clickable does.
    val center = with(LocalDensity.current) { Offset(20.dp.toPx(), 20.dp.toPx()) }
    fun flash(at: Offset) {
        val press = PressInteraction.Press(at)
        interactions.tryEmit(press)
        interactions.tryEmit(PressInteraction.Release(press))
    }
    Box(
        Modifier
            .minimumInteractiveComponentSize()
            .size(40.dp)
            .clip(CircleShape)
            .background(container)
            .indication(interactions, ripple(color = content))
            .semantics(mergeDescendants = true) {
                role = Role.Button
                if (enabled) onClick { stepOnce(); true } else disabled()
            }
            .onKeyEvent { event ->
                val isClickKey = event.key == Key.Enter || event.key == Key.NumPadEnter || event.key == Key.DirectionCenter
                when {
                    !enabled || !isClickKey -> false
                    // One step per key press: auto-repeated key-downs and the key-up are swallowed.
                    event.type == KeyEventType.KeyDown -> {
                        if (event.nativeKeyEvent.repeatCount == 0) {
                            stepOnce()
                            flash(center)
                        }
                        true
                    }
                    else -> true
                }
            }
            .focusable(enabled, interactions)
            // Restarted when enabled changes: a running gesture is cancelled, its finally block stops the
            // repeat and cancels the press, so nothing lingers when the range end disables the button.
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                val tapTimeout = ViewConfiguration.getTapTimeout().toLong()
                coroutineScope {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        var ended = false
                        val early = withTimeoutOrNull(tapTimeout) { waitForUpOrCancellation().also { ended = true } }
                        when (touchStart(ended, lifted = early != null)) {
                            TouchStart.Cancelled -> Unit
                            TouchStart.Tap -> {
                                early?.consume()
                                stepOnce()
                                flash(down.position)
                            }
                            TouchStart.Held -> {
                                stepOnce()
                                val press = PressInteraction.Press(down.position)
                                interactions.tryEmit(press)
                                val repeat = launch {
                                    var done = 1
                                    while (true) {
                                        val wait = down.uptimeMillis + nextHoldStepAt(done) - SystemClock.uptimeMillis()
                                        delay(wait.coerceAtLeast(0))
                                        stepOnce()
                                        done++
                                    }
                                }
                                var released = false
                                try {
                                    val up = waitForUpOrCancellation()
                                    if (up != null) {
                                        up.consume()
                                        released = true
                                    }
                                } finally {
                                    repeat.cancel()
                                    interactions.tryEmit(
                                        if (released) PressInteraction.Release(press) else PressInteraction.Cancel(press),
                                    )
                                }
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.titleLarge, color = content)
    }
}

/** "%" values as the app writes them in the current language. */
@Composable
fun percentFormat(): (Int) -> String {
    val resources = LocalContext.current.resources
    return remember(resources) { { v: Int -> resources.getString(R.string.percent, v) } }
}

/** "ink_eraser": an eraser block, for setting one value back to its default. */
val EraserSymbol: ImageVector by lazy {
    ImageVector.Builder("Eraser", 24.dp, 24.dp, 24f, 24f)
        .addPath(
            pathData = addPathNodes(
                "M16.24,3.56l4.95,4.94c0.78,0.79 0.78,2.05 0,2.84L12,20.53a4.008,4.008 0 0 1 -5.66,0L2.81,17" +
                    "c-0.78,-0.79 -0.78,-2.05 0,-2.84l10.6,-10.6c0.79,-0.78 2.05,-0.78 2.83,0z" +
                    "M4.22,15.58l3.54,3.53c0.78,0.79 2.04,0.79 2.83,0l3.53,-3.53l-4.95,-4.95l-4.95,4.95z",
            ),
            fill = SolidColor(Color.Black),
            pathFillType = PathFillType.EvenOdd,
        )
        .build()
}
