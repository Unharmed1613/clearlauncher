package eu.clearlauncher.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import eu.clearlauncher.app.model.BuiltinWidgetItem
import eu.clearlauncher.app.model.DragSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Long press on a built-in widget, for parts of its face that take taps themselves and so keep
 * the press from the frame. Null outside a widget.
 */
val LocalBuiltinLongPress = staticCompositionLocalOf<(() -> Unit)?> { null }

/** Space between a built-in widget's cells and its face. */
val BuiltinPadding = 6.dp

/**
 * The part every built-in widget shares: tap, long press with menu and resize frame,
 * and dragging with a snapshot of its face.
 */
@Composable
fun BuiltinWidgetFrame(
    item: BuiltinWidgetItem,
    ui: LauncherUiState,
    drag: DragController,
    onTap: () -> Unit,
    content: @Composable () -> Unit,
) {
    val currentItem by rememberUpdatedState(item)
    val currentOnTap by rememberUpdatedState(onTap)
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<ImageBitmap?>(null) }
    var bounds by remember { mutableStateOf(Rect.Zero) }

    val callbacks = remember(drag, ui) {
        object : ItemGestureCallbacks {
            override fun onTap(bounds: Rect) = currentOnTap()
            override fun onLongPress(bounds: Rect) {
                scope.launch { snapshot = runCatching { layer.toImageBitmap() }.getOrNull() }
                ui.resizingWidgetId = currentItem.id
                ui.menu = MenuRequest(bounds, MenuKind.Builtin(currentItem.id))
            }
            override fun onDragStart(pointer: Offset, bounds: Rect) =
                drag.start(DragSource.Home(currentItem.id), DragVisual.Widget(snapshot), pointer, bounds)
            override fun onDragMove(pointer: Offset) = drag.move(pointer)
            override fun onDragEnd(pointer: Offset) = drag.end(pointer)
            override fun onDragCancel() = drag.cancel()
        }
    }

    val longPress = remember(callbacks) { { callbacks.onLongPress(bounds) } }

    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { bounds = it.boundsInWindow() }
            .itemGestures(item.id, callbacks)
            .padding(BuiltinPadding)
            .drawWithContent {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
            },
    ) {
        CompositionLocalProvider(LocalBuiltinLongPress provides longPress) { content() }
    }
}

/** The card behind a built-in widget: the glass from the settings, otherwise a dark tint. */
@Composable
fun BuiltinSurface(content: @Composable () -> Unit) {
    val model = LocalLauncherModel.current
    val layout by model.store.layout.collectAsState()
    val kind = layout.appearance.glass.kind
    val glass = glassActive(kind)
    val shape = RoundedCornerShape(24.dp)
    Box(
        Modifier
            .fillMaxSize()
            .then(
                if (glass) Modifier.glass(LocalGlass.current, shape, kind)
                else Modifier.clip(shape).background(Color.Black.copy(alpha = 0.35f)),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (glass) GlassContent(kind, content)
        else CompositionLocalProvider(LocalContentColor provides Color.White) { content() }
    }
}

/**
 * The current time, updated at every full minute while shown, at once when the launcher comes
 * back (a timer stands still while the phone sleeps), and when the time, zone or date change.
 */
@Composable
fun rememberMinuteClock(): Long {
    val context = LocalContext.current
    var time by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L - System.currentTimeMillis() % 60_000L)
            time = System.currentTimeMillis()
        }
    }
    LifecycleResumeEffect(Unit) {
        time = System.currentTimeMillis()
        onPauseOrDispose {}
    }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                time = System.currentTimeMillis()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED) // also when 24/12 hours is switched
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    return time
}
