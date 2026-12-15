package eu.clearlauncher.app.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.R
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

/**
 * Round tonal button. Touch and accessibility are separate paths, so no state is shared between them:
 * a finger steps at once on touch-down and, held for 400 ms, again every 80 ms until it lifts or the
 * gesture is cancelled; an accessibility click (TalkBack, switch access) steps exactly once. A drag that
 * starts on the button and scrolls the page still steps once on touch-down.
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
    // The loop outlives recompositions, so it reads the newest value and callback.
    val current by rememberUpdatedState(value)
    val change by rememberUpdatedState(onChange)
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }
    val colors = IconButtonDefaults.filledTonalIconButtonColors()
    val container = if (enabled) colors.containerColor else colors.disabledContainerColor
    val content = if (enabled) colors.contentColor else colors.disabledContentColor
    fun stepOnce() = change(stepValue(current, delta, step, range))
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(container)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                if (enabled) onClick { stepOnce(); true } else disabled()
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    stepOnce()
                    pressed = true
                    val hold = scope.launch {
                        delay(REPEAT_DELAY_MS)
                        while (true) {
                            stepOnce()
                            delay(REPEAT_INTERVAL_MS)
                        }
                    }
                    try {
                        waitForUpOrCancellation()
                    } finally {
                        hold.cancel()
                        pressed = false
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (pressed) Box(Modifier.matchParentSize().background(content.copy(alpha = 0.12f)))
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
