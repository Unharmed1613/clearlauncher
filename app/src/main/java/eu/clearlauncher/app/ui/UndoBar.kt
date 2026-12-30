package eu.clearlauncher.app.ui

import android.content.Context
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.LauncherModel
import eu.clearlauncher.app.R
import eu.clearlauncher.app.model.AppItem
import eu.clearlauncher.app.model.AppKey
import eu.clearlauncher.app.model.BuiltinKind
import eu.clearlauncher.app.model.BuiltinWidgetItem
import eu.clearlauncher.app.model.DragSource
import eu.clearlauncher.app.model.FolderItem
import eu.clearlauncher.app.model.HomeItem
import eu.clearlauncher.app.model.Layout
import eu.clearlauncher.app.model.UndoKind
import eu.clearlauncher.app.model.UndoOffer
import eu.clearlauncher.app.model.WidgetItem
import eu.clearlauncher.app.model.dockFolderAt
import eu.clearlauncher.app.model.item
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

private const val UndoMillis = 6000L

/**
 * Where a released swipe ends: 0 (back in place) or the pill's [width] to the side it was pulled to
 * (out, then dismissed). Out when pulled further than a third of the width or flung fast.
 */
internal fun undoSwipeTarget(offset: Float, velocity: Float, width: Int): Float {
    if (abs(offset) <= width * 0.35f && abs(velocity) <= 1000f) return 0f
    val direction = if (offset != 0f) sign(offset) else sign(velocity)
    return direction * width
}

/**
 * The pill that offers to take the last step back, said in [text]. It goes after six seconds (or the
 * longer time set in Android's accessibility settings) or when swiped sideways. Each [offer] starts anew.
 */
@Composable
fun UndoBar(offer: Any, text: String, onUndo: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val a11y = LocalAccessibilityManager.current
    val timeout = remember(a11y) {
        a11y?.calculateRecommendedTimeoutMillis(UndoMillis, containsIcons = false, containsText = true, containsControls = true) ?: UndoMillis
    }
    val dismiss by rememberUpdatedState(onDismiss)
    val latestOffer by rememberUpdatedState(offer)
    LaunchedEffect(offer) {
        delay(timeout)
        dismiss()
    }

    val kind = LocalLauncherModel.current.store.layout.collectAsState().value.appearance.glass.kind
    val glass = glassActive(kind)
    val scope = rememberCoroutineScope()
    // The offset is set synchronously while dragging (no queued coroutine that could land after the
    // release and cancel the settling animation) and animated only on release, by one job that a new touch cancels.
    var swipe by remember(offer) { mutableFloatStateOf(0f) }
    var settle by remember(offer) { mutableStateOf<Job?>(null) }
    var width by remember { mutableIntStateOf(1) }
    val dragState = rememberDraggableState { delta -> swipe += delta }

    Surface(
        shape = CircleShape,
        color = if (glass) Color.Transparent else PixelRole.Menu.color(),
        border = bubbleBorder(),
        shadowElevation = if (glass) 0.dp else 6.dp,
        modifier = modifier
            .offset { IntOffset(swipe.roundToInt(), 0) }
            .graphicsLayer { alpha = (1f - abs(swipe) / width).coerceIn(0f, 1f) }
            .onSizeChanged { width = it.width.coerceAtLeast(1) }
            .widthIn(max = 480.dp)
            .heightIn(min = 52.dp)
            .glass(LocalGlass.current, CircleShape, kind)
            .draggable(
                dragState,
                Orientation.Horizontal,
                onDragStarted = { settle?.cancel() },
                onDragStopped = { velocity ->
                    val target = undoSwipeTarget(swipe, velocity, width)
                    settle = scope.launch {
                        animate(swipe, target) { value, _ -> swipe = value }
                        // Only the offer that was swiped: a newer one may have replaced it while it flew out.
                        if (target != 0f && latestOffer === offer) dismiss()
                    }
                },
            )
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        GlassContent(kind) {
            Row(Modifier.padding(start = 20.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(8.dp))
                TextButton(
                    onClick = onUndo,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = if (glass) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                    ),
                ) {
                    Text(stringResource(R.string.undo), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/** Room below the undo bar in the open drawer: with the drawer [fromBottom] it stays clear of the search field. */
internal fun undoDrawerRoom(fromBottom: Boolean): Dp = if (fromBottom) DrawerHeaderHeight + 4.dp else 16.dp

/**
 * Shows the store's undo offer: on the homescreen above the dock (without a dock above the
 * navigation bar), in the open drawer at its bottom edge or
 * above the search field there. Undoing a removed page goes back to it. A task ticked off in the
 * agenda is offered here too, on the agenda page at its bottom edge.
 */
@Composable
fun BoxScope.UndoHost(ui: LauncherUiState, dockShown: Boolean) {
    val model = LocalLauncherModel.current
    val store = model.store
    val offer = store.undo.collectAsState().value
    // The newer of the two is shown: ticking a task off ends the layout's offer, a layout step ends the task's.
    val task = model.agenda.checkedOff.collectAsState().value.takeIf { offer == null }
    LaunchedEffect(offer) { if (offer != null) model.agenda.dismissCheckedOff() }
    val layout by store.layout.collectAsState()
    val density = LocalDensity.current
    // Measured even without an offer, so a new bar starts at its place above the dock.
    var host by remember { mutableStateOf(Rect.Zero) }
    val inDrawer by remember { derivedStateOf { ui.drawer.progress > 0.5f } }
    val inAgenda by remember { derivedStateOf { ui.agenda.progress > 0.5f } }
    val dockTop = ui.dockBounds.top.takeIf { !inAgenda && dockShown && ui.dockBounds != Rect.Zero }
    val place = when {
        inDrawer -> Modifier
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime).only(WindowInsetsSides.Bottom))
            .padding(bottom = undoDrawerRoom(layout.appearance.drawerFromBottom))
        dockTop != null -> Modifier.padding(bottom = with(density) { (host.bottom - dockTop).coerceAtLeast(0f).toDp() } + 8.dp)
        else -> Modifier
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.mandatorySystemGestures).only(WindowInsetsSides.Bottom))
            .padding(bottom = 8.dp)
    }
    Box(
        Modifier
            .matchParentSize()
            .onGloballyPositioned { host = it.boundsInWindow() }
            // On the homescreen the bar moves with it when the agenda page pushes it aside; a task's
            // bar stays, the agenda is on both.
            .graphicsLayer { translationX = if (inDrawer || task != null) 0f else ui.agenda.progress * size.width },
        contentAlignment = Alignment.BottomCenter,
    ) {
        if (task != null) {
            UndoBar(
                task,
                if (task.title.isBlank()) stringResource(R.string.task_done) else stringResource(R.string.task_done_named, task.title),
                onUndo = model.agenda::undoCheckOff,
                onDismiss = model.agenda::dismissCheckedOff,
                modifier = place.padding(horizontal = 16.dp),
            )
        }
        if (offer == null) return@Box
        UndoBar(
            offer,
            offer.text(),
            onUndo = {
                // Back to a removed page only if it really came back.
                store.undo()?.takeIf { store.layout.value == it.before }?.page?.let { ui.pageRequest = it }
            },
            onDismiss = store::dismissUndo,
            modifier = place.padding(horizontal = 16.dp),
        )
    }
}

@Composable
private fun UndoOffer.text(): String = when (kind) {
    UndoKind.Removed -> stringResource(R.string.undo_removed, name.orEmpty())
    UndoKind.PageRemoved -> stringResource(R.string.undo_page_removed)
    UndoKind.Hidden -> stringResource(R.string.undo_hidden, name.orEmpty())
    UndoKind.Secret -> stringResource(R.string.undo_secret)
    UndoKind.Added -> name?.toIntOrNull().let { n -> pluralStringResource(R.plurals.apps_added, n ?: 0, n ?: 0) }
}

/** Name of an app for the undo bar: the one chosen under "Bearbeiten", else the app's own. */
internal fun LauncherModel.appName(app: AppKey): String = apps.find(app)?.label ?: app.packageName

/** Name of what [source] points at, for the undo bar's "… removed". */
internal fun LauncherModel.removedName(context: Context, layout: Layout, source: DragSource): String? = when (source) {
    is DragSource.Drawer -> appName(source.app)
    is DragSource.Folder -> appName(source.app)
    is DragSource.Dock -> layout.dock.getOrNull(source.slot)?.let(::appName)
        ?: layout.dockFolderAt(source.slot)?.let { folderName(context, it) }
    is DragSource.Home -> layout.item(source.itemId)?.let { itemName(context, it) }
}

/** Name of one of clearlauncher's own widgets. */
internal fun BuiltinKind.nameId(): Int = when (this) {
    BuiltinKind.Clock -> R.string.clock
    BuiltinKind.Agenda -> R.string.agenda
    BuiltinKind.Search -> R.string.search
    BuiltinKind.Weather -> R.string.weather
    BuiltinKind.Battery -> R.string.battery
    BuiltinKind.Photo -> R.string.photo
    BuiltinKind.Music -> R.string.music
}

/** Name of a homescreen item; a foreign widget goes by the name of the app that provides it. */
internal fun LauncherModel.itemName(context: Context, item: HomeItem): String = when (item) {
    is AppItem -> appName(item.app)
    is FolderItem -> folderName(context, item)
    is BuiltinWidgetItem -> context.getString(
        item.kind.nameId(),
    )
    is WidgetItem -> widgetAppName(context, item)
}

private fun folderName(context: Context, folder: FolderItem): String =
    folder.name.ifBlank { context.getString(R.string.folder) }

private fun LauncherModel.widgetAppName(context: Context, widget: WidgetItem): String {
    val pm = context.packageManager
    val pkg = widget.provider.substringBefore('/')
    return runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrNull()
        ?: widgetInfo(widget.appWidgetId)?.loadLabel(pm)
        ?: pkg
}
