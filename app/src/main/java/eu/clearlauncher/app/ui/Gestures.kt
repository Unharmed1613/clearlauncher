package eu.clearlauncher.app.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback

/** Callbacks of [itemGestures]. All positions are in window coordinates. */
interface ItemGestureCallbacks {
    fun onTap(bounds: Rect)
    /** Long press recognised, finger still down. Usually opens the context menu. */
    fun onLongPress(bounds: Rect)
    /** Finger moved after the long press: the drag begins. */
    fun onDragStart(pointer: Offset, bounds: Rect)
    fun onDragMove(pointer: Offset)
    fun onDragEnd(pointer: Offset)
    fun onDragCancel()
}

private enum class PressResult { Tap, Cancel }

/**
 * Tap, long press and drag-after-long-press on one launcher item. Unlike the stock
 * detectors this keeps the menu open when the finger lifts without moving, and leaves the
 * gesture to a parent (pager, drawer swipe) when the finger moves before the long press.
 */
fun Modifier.itemGestures(key: Any?, callbacks: ItemGestureCallbacks): Modifier = composed {
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val current by rememberUpdatedState(callbacks)
    val haptic = LocalHapticFeedback.current

    fun window(change: PointerInputChange): Offset =
        coords?.takeIf { it.isAttached }?.localToWindow(change.position) ?: change.position

    fun bounds(): Rect = coords?.takeIf { it.isAttached }?.boundsInWindow() ?: Rect.Zero

    onGloballyPositioned { coords = it }.pointerInput(key) {
        val slop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown()
            down.consume()
            val press = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                        ?: return@withTimeoutOrNull PressResult.Cancel
                    if (change.changedToUp()) {
                        change.consume()
                        return@withTimeoutOrNull PressResult.Tap
                    }
                    if (change.isConsumed || (change.position - down.position).getDistance() > slop) {
                        return@withTimeoutOrNull PressResult.Cancel
                    }
                }
                @Suppress("UNREACHABLE_CODE")
                PressResult.Cancel
            }
            when (press) {
                PressResult.Tap -> { current.onTap(bounds()); return@awaitEachGesture }
                PressResult.Cancel -> return@awaitEachGesture
                null -> Unit // long press
            }

            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            current.onLongPress(bounds())
            var dragging = false
            var finished = false
            try {
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    val pointer = window(change)
                    // Check before consume(): changedToUp() is false for consumed changes.
                    val released = !change.pressed
                    change.consume()
                    if (released) {
                        if (dragging) current.onDragEnd(pointer)
                        finished = true
                        break
                    }
                    if (!dragging && (change.position - down.position).getDistance() > slop) {
                        dragging = true
                        current.onDragStart(pointer, bounds())
                    }
                    if (dragging) current.onDragMove(pointer)
                }
            } finally {
                if (dragging && !finished) current.onDragCancel()
            }
        }
    }
}
