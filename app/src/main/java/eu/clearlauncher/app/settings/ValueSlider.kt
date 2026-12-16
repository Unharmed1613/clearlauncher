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
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.focused
import androidx.compose.ui.semantics.requestFocus
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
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
    /** A finger goes down on (true) or lifts from (false) the slider or its buttons. */
    onPress: ((Boolean) -> Unit)? = null,
    onChange: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    // Locked settings: grey, a tap asks for unlocking, and nothing inside changes the value.
    val lock = LocalSettingsLock.current
    val locked = lock.locked
    Column(modifier.lockable().fillMaxWidth().then(if (onPress != null) Modifier.pressWatch(onPress) else Modifier).padding(horizontal = 24.dp, vertical = 6.dp)) {
        // 48 dp is the eraser button's size, so the header keeps its height with or without it and nothing below moves.
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface, modifier = Modifier.weight(1f))
            if (value != default) {
                IconButton(onClick = { if (locked) lock.requestUnlock() else if (onReset != null) onReset() else onChange(default) }) {
                    Icon(EraserSymbol, stringResource(R.string.reset_value), tint = colors.onSurfaceVariant)
                }
            }
            Text(format(value), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            StepButton(
                "−", stringResource(R.string.value_decrease, title),
                enabled = value > range.first, locked = locked, onLocked = lock.requestUnlock, value = value, delta = -1, step = step, range = range, onChange = onChange,
            )
            val sliderFocus = remember { FocusRequester() }
            val lockedText = stringResource(R.string.locked)
            val unlockLabel = stringResource(R.string.unlock)
            var sliderFocused by remember { mutableStateOf(false) }
            // Locked, the slider takes no touch; it keeps its colours, the whole row is greyed once.
            val sliderColors = SliderDefaults.colors().let {
                it.copy(
                    disabledThumbColor = it.thumbColor,
                    disabledActiveTrackColor = it.activeTrackColor,
                    disabledActiveTickColor = it.activeTickColor,
                    disabledInactiveTrackColor = it.inactiveTrackColor,
                    disabledInactiveTickColor = it.inactiveTickColor,
                )
            }
            // No `steps`: those make the track draw a dot for every step. Snapping happens here, and the
            // shown value always comes from the settings, so the thumb still jumps from step to step.
            Slider(
                value = value.toFloat(),
                onValueChange = { v -> if (!locked) onChange((Math.round(v / step) * step).coerceIn(range)) },
                enabled = !locked,
                colors = sliderColors,
                valueRange = range.first.toFloat()..range.last.toFloat(),
                // Without `steps` TalkBack would move by a twentieth of the range (less than one step for
                // small ranges, so nothing changes) and read a percentage. These outer semantics replace
                // the slider's own: it reads the shown value, and every swipe moves exactly one step.
                // clearAndSet: the slider keeps its own focusable node inside (merging does not reach it),
                // and TalkBack went to that one and read it as "Unbenannt", without title or value. Clearing
                // it drops its focus state too, so this node reports the slider's keyboard focus itself:
                // TalkBack follows Tab onto it and can move the focus there.
                modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { sliderFocused = it.hasFocus }
                    .focusRequester(sliderFocus)
                    .clearAndSetSemantics {
                    focused = sliderFocused
                    requestFocus { sliderFocus.requestFocus(); true }
                    contentDescription = title
                    stateDescription = format(value)
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        value.toFloat().coerceIn(range.first.toFloat(), range.last.toFloat()),
                        range.first.toFloat()..range.last.toFloat(),
                    )
                    if (locked) {
                        // TalkBack's double tap asks for unlocking; swipes change nothing.
                        stateDescription = format(value) + ", " + lockedText
                        onClick(unlockLabel) { lock.requestUnlock(); true }
                    } else setProgress { target ->
                        val next = stepValue(value, accessibilityStepDirection(value, target), step, range)
                        if (next == value) {
                            false
                        } else {
                            onChange(next)
                            true
                        }
                    }
                },
            )
            StepButton(
                "+", stringResource(R.string.value_increase, title),
                enabled = value < range.last, locked = locked, onLocked = lock.requestUnlock, value = value, delta = 1, step = step, range = range, onChange = onChange,
            )
        }
    }
}

/** Reports whether any finger is down inside, without consuming anything (looks at the initial pass). */
internal fun Modifier.pressWatch(onPress: (Boolean) -> Unit): Modifier = composed {
    val current by rememberUpdatedState(onPress)
    pointerInput(Unit) {
        awaitPointerEventScope {
            var down = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val any = event.changes.any { it.pressed }
                if (any != down) {
                    down = any
                    current(any)
                }
            }
        }
    }
}

/**
 * Direction (1, -1 or 0) of one accessibility step from [value] toward the [target] the screen reader
 * asks for; whatever the distance, the slider moves at most one step.
 */
internal fun accessibilityStepDirection(value: Int, target: Float): Int = when {
    target > value -> 1
    target < value -> -1
    else -> 0
}

/** Share of the touch slop a finger may have moved by the tap timeout and still count as holding the button. */
internal const val HOLD_SLOP_FRACTION = 0.25f

/** Whether a finger that moved [movedPx] since touch-down still holds the button (see [HOLD_SLOP_FRACTION]). */
internal fun holdsStill(movedPx: Float, touchSlopPx: Float): Boolean = movedPx < touchSlopPx * HOLD_SLOP_FRACTION

/** What the first part of a touch on a step button turned out to be. */
internal enum class TouchStart {
    /** Lifted before the tap timeout: one step, no repeat. */
    Tap,

    /** Taken over (a page scroll consumed it, or it left the button) before the tap timeout: no step at all. */
    Cancelled,

    /** Still down, unconsumed and (nearly) unmoved at the tap timeout: one step now, the repeat may follow. */
    Held,
}

/**
 * [ended] says whether the wait for up-or-cancellation finished before the tap timeout,
 * [lifted] whether it finished with an unconsumed lift (rather than a cancellation), [still] whether a
 * finger still down at the timeout has hardly moved ([holdsStill]). One that has moved is probably the
 * slow start of a scroll: no step.
 */
internal fun touchStart(ended: Boolean, lifted: Boolean, still: Boolean): TouchStart = when {
    !ended -> if (still) TouchStart.Held else TouchStart.Cancelled
    lifted -> TouchStart.Tap
    else -> TouchStart.Cancelled
}

/**
 * Whether a hold that ended after [stepsDone] steps takes its first step back: only when a scroll took the
 * gesture over ([takenOver]) before the first repeat, so a slow scroll that started on the button leaves
 * the value as it was. Once the repeat has run, a takeover just stops it.
 */
internal fun undoesFirstStep(takenOver: Boolean, stepsDone: Int): Boolean = takenOver && stepsDone <= 1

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
 * counts only while no scroll has consumed the gesture and, for the hold, the finger has hardly moved.
 * A scroll that starts on the button changes nothing: one that takes over before the first repeat takes
 * the hold's first step back, one that takes over later stops the repeat. A lift never adds a step.
 * Accessibility clicks and Enter / D-pad centre are separate paths that step exactly once; no state is
 * shared between the paths. Press interactions are emitted only for committed steps, so the ripple
 * never flashes for a scroll.
 */
@Composable
private fun StepButton(
    label: String,
    description: String,
    enabled: Boolean,
    /** Locked settings: drawn as [enabled] says, but a click only asks for unlocking ([onLocked]). */
    locked: Boolean,
    onLocked: () -> Unit,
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
    val active = enabled && !locked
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
            // First, so the name covers the whole 48 dp touch target: further in, TalkBack found the
            // outer ring as a separate element without a name ("Unbenannt").
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = description
                when {
                    locked -> onClick { onLocked(); true }
                    enabled -> onClick { stepOnce(); true }
                    else -> disabled()
                }
            }
            .minimumInteractiveComponentSize()
            .size(40.dp)
            .clip(CircleShape)
            .background(container)
            .indication(interactions, ripple(color = content))
            .onKeyEvent { event ->
                val isClickKey = event.key == Key.Enter || event.key == Key.NumPadEnter || event.key == Key.DirectionCenter
                when {
                    !active || !isClickKey -> false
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
            .focusable(active, interactions)
            // Restarted when enabled changes: a running gesture is cancelled, its finally block stops the
            // repeat and cancels the press, so nothing lingers when the range end disables the button.
            .pointerInput(active) {
                if (!active) return@pointerInput
                val tapTimeout = ViewConfiguration.getTapTimeout().toLong()
                coroutineScope {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        var ended = false
                        val early = withTimeoutOrNull(tapTimeout) { waitForUpOrCancellation().also { ended = true } }
                        // Where the finger is now: the last event seen, before or at the timeout.
                        val now = currentEvent.changes.firstOrNull { it.id == down.id }?.position ?: down.position
                        val still = holdsStill((now - down.position).getDistance(), viewConfiguration.touchSlop)
                        when (touchStart(ended, lifted = early != null, still = still)) {
                            TouchStart.Cancelled -> Unit
                            TouchStart.Tap -> {
                                early?.consume()
                                stepOnce()
                                flash(down.position)
                            }
                            TouchStart.Held -> {
                                val before = current
                                stepOnce()
                                val press = PressInteraction.Press(down.position)
                                interactions.tryEmit(press)
                                // Steps made so far; read after the gesture to decide on taking the first back.
                                var done = 1
                                val repeat = launch {
                                    while (true) {
                                        val wait = down.uptimeMillis + nextHoldStepAt(done) - SystemClock.uptimeMillis()
                                        delay(wait.coerceAtLeast(0))
                                        stepOnce()
                                        done++
                                    }
                                }
                                var released = false
                                var takenOver = false
                                try {
                                    val up = waitForUpOrCancellation()
                                    if (up != null) {
                                        up.consume()
                                        released = true
                                    } else {
                                        takenOver = true
                                    }
                                } finally {
                                    repeat.cancel()
                                    // Not when the gesture was cancelled by a restart (range end reached):
                                    // that press was real.
                                    if (undoesFirstStep(takenOver, done)) change(before)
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
        // The button reads its description, not the bare "−" / "+".
        Text(label, style = MaterialTheme.typography.titleLarge, color = content, modifier = Modifier.clearAndSetSemantics {})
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
