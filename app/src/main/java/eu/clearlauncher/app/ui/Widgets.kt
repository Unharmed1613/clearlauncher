package eu.clearlauncher.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.collectAsState
import android.appwidget.AppWidgetProviderInfo
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.util.SizeF
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import eu.clearlauncher.app.data.searchable
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import androidx.core.view.drawToBitmap
import eu.clearlauncher.app.R
import eu.clearlauncher.app.model.AppKey
import eu.clearlauncher.app.LauncherModel
import eu.clearlauncher.app.model.CellRect
import eu.clearlauncher.app.model.DragSource
import eu.clearlauncher.app.model.BuiltinKind
import eu.clearlauncher.app.model.defaultSize
import eu.clearlauncher.app.model.WidgetItem
import eu.clearlauncher.app.weather.Sky
import eu.clearlauncher.app.widget.LauncherWidgetHostView
import eu.clearlauncher.app.widget.WidgetGestureListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun WidgetCell(item: WidgetItem, width: Dp, height: Dp, ui: LauncherUiState, drag: DragController) {
    val model = LocalLauncherModel.current
    val info = remember(item.appWidgetId) { model.widgetInfo(item.appWidgetId) }
    if (info == null) {
        Box(
            Modifier.fillMaxSize().padding(8.dp).clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = 0.3f)),
            contentAlignment = Alignment.Center,
        ) { Text(stringResource(R.string.widget_unavailable), color = Color.White, style = MaterialTheme.typography.bodySmall) }
        return
    }
    val slop = with(LocalDensity.current) { 8.dp.toPx() }
    val currentItem by rememberUpdatedState(item)
    val listener = remember(item.id) {
        object : WidgetGestureListener {
            private var start = Offset.Zero
            private var dragging = false
            private var view: LauncherWidgetHostView? = null

            private fun bounds(v: LauncherWidgetHostView): Rect {
                val loc = IntArray(2).also(v::getLocationInWindow)
                return Rect(loc[0].toFloat(), loc[1].toFloat(), (loc[0] + v.width).toFloat(), (loc[1] + v.height).toFloat())
            }

            override fun onLongPress(view: LauncherWidgetHostView, window: Offset) {
                this.view = view
                start = window
                dragging = false
                ui.menu = null
            }

            override fun onDragMove(window: Offset) {
                val v = view ?: return
                if (!dragging && hypot(window.x - start.x, window.y - start.y) > slop) {
                    dragging = true
                    val bitmap = runCatching { v.drawToBitmap().asImageBitmap() }.getOrNull()
                    drag.start(DragSource.Home(currentItem.id), DragVisual.Widget(bitmap), window, bounds(v))
                }
                if (dragging) drag.move(window)
            }

            override fun onDragEnd(window: Offset) {
                if (dragging) {
                    drag.end(window)
                } else {
                    val v = view ?: return
                    // Locked: the menu only offers "Entsperren", no resize frame.
                    if (!model.locks.homeLocked.value) ui.resizingWidgetId = currentItem.id
                    ui.menu = MenuRequest(bounds(v), MenuKind.Widget(currentItem.id, currentItem.appWidgetId))
                }
                dragging = false
            }

            override fun onDragCancel() {
                if (dragging) drag.cancel()
                dragging = false
            }
        }
    }
    // A restore gives the same item a new widget id: the view must be made again for it.
    // So must it after another launcher screen made its own views (ui.widgetViews).
    key(item.appWidgetId, ui.widgetViews) {
        AndroidView(
            factory = { context ->
                (model.widgetHost.createView(context, item.appWidgetId, info) as LauncherWidgetHostView)
            },
            update = { view ->
                view.gestureListener = listener
                val size = SizeF(width.value, height.value)
                if (view.tag != size) {
                    view.tag = size
                    view.updateAppWidgetSize(Bundle(), listOf(size))
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** Frame with handles to resize a widget in whole cells. */
@Composable
fun ResizeFrame(
    rect: CellRect,
    cellW: Dp,
    cellH: Dp,
    columns: Int,
    rows: Int,
    resizeMode: Int,
    onCommit: (CellRect) -> Unit,
) {
    val density = LocalDensity.current
    val cw = with(density) { cellW.toPx() }
    val ch = with(density) { cellH.toPx() }
    val r = rect
    var dl by remember(r) { mutableFloatStateOf(0f) }
    var dr by remember(r) { mutableFloatStateOf(0f) }
    var dt by remember(r) { mutableFloatStateOf(0f) }
    var db by remember(r) { mutableFloatStateOf(0f) }

    val left = r.x * cw + dl
    val top = r.y * ch + dt
    val right = (r.x + r.w) * cw + dr
    val bottom = (r.y + r.h) * ch + db

    fun commit() {
        val nl = r.x + (dl / cw).roundToInt()
        val nr = r.x + r.w + (dr / cw).roundToInt()
        val nt = r.y + (dt / ch).roundToInt()
        val nb = r.y + r.h + (db / ch).roundToInt()
        dl = 0f; dr = 0f; dt = 0f; db = 0f
        onCommit(CellRect(r.page, nl, nt, nr - nl, nb - nt))
    }

    with(density) {
        Box(
            Modifier
                .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                .size((right - left).toDp(), (bottom - top).toDp())
                .border(2.dp, Color.White, RoundedCornerShape(16.dp)),
        )
    }

    val horizontal = resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0
    val vertical = resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0
    val handle = 40.dp
    val half = with(density) { (handle / 2).toPx() }

    @Composable
    fun Handle(cx: Float, cy: Float, key: String, onDrag: (Offset) -> Unit) {
        Box(
            Modifier
                .offset { IntOffset((cx - half).roundToInt(), (cy - half).roundToInt()) }
                .size(handle)
                // At the edge of the screen Android would take the drag for its back gesture.
                .systemGestureExclusion()
                .pointerInput(key, r) {
                    detectDragGestures(onDragEnd = { commit() }, onDragCancel = { commit() }) { change, amount ->
                        change.consume()
                        onDrag(amount)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(14.dp).clip(CircleShape).background(Color.White))
        }
    }

    if (horizontal) {
        Handle(left, (top + bottom) / 2, "l") { dl = (dl + it.x).coerceIn(-r.x * cw, (r.w - 1) * cw + dr) }
        Handle(right, (top + bottom) / 2, "r") { dr = (dr + it.x).coerceIn(-(r.w - 1) * cw + dl, (columns - r.x - r.w) * cw) }
    }
    if (vertical) {
        Handle((left + right) / 2, top, "t") { dt = (dt + it.y).coerceIn(-r.y * ch, (r.h - 1) * ch + db) }
        Handle((left + right) / 2, bottom, "b") { db = (db + it.y).coerceIn(-(r.h - 1) * ch + dt, (rows - r.y - r.h) * ch) }
    }
}

/** Default size in cells for a new widget. */
fun widgetSpan(info: AppWidgetProviderInfo, cellWidthPx: Float, cellHeightPx: Float): Pair<Int, Int> {
    if (info.targetCellWidth > 0 && info.targetCellHeight > 0) {
        return info.targetCellWidth.coerceIn(1, 5) to info.targetCellHeight.coerceIn(1, 5)
    }
    val w = if (cellWidthPx > 0) ceil(info.minWidth / cellWidthPx).toInt() else 2
    val h = if (cellHeightPx > 0) ceil(info.minHeight / cellHeightPx).toInt() else 2
    return w.coerceIn(1, 5) to h.coerceIn(1, 5)
}

/** An app's widgets in the picker; [key] is unique per app and profile. */
internal data class WidgetGroup<T>(val key: String, val name: String, val items: List<T>)

/** One row of the picker: one of our own widgets or an installed provider. */
private sealed interface PickerEntry {
    val label: String
    data class Builtin(val kind: BuiltinKind, override val label: String) : PickerEntry
    data class Provider(val info: AppWidgetProviderInfo, override val label: String) : PickerEntry
}

/**
 * Filters the picker by [query] with the drawer's rules. A group whose app name matches keeps all its
 * widgets; otherwise only the widgets whose [label] matches stay. Groups left empty drop out.
 */
internal fun <T> filterWidgetGroups(
    groups: List<WidgetGroup<T>>,
    query: String,
    label: (T) -> String,
): List<WidgetGroup<T>> {
    val q = query.trim().searchable()
    if (q.isEmpty()) return groups
    return groups.mapNotNull { g ->
        if (g.name.searchable().contains(q)) return@mapNotNull g
        val hits = g.items.filter { label(it).searchable().contains(q) }
        if (hits.isEmpty()) null else g.copy(items = hits)
    }
}

/** The widgets [app] offers in its own profile. */
internal fun LauncherModel.widgetsOf(app: AppKey): List<AppWidgetProviderInfo> {
    val user = apps.userOf(app.userSerial) ?: return emptyList()
    return runCatching { widgetManager.getInstalledProvidersForPackage(app.packageName, user) }.getOrDefault(emptyList())
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetPicker(
    /** Only this app's widgets, without the search; null for all. */
    app: AppKey?,
    cellWidthPx: Float,
    cellHeightPx: Float,
    onPick: (AppWidgetProviderInfo, Int, Int) -> Unit,
    onPickBuiltin: (BuiltinKind) -> Unit,
    onDismiss: () -> Unit,
) {
    val model = LocalLauncherModel.current
    val context = LocalContext.current
    val builtins = listOf<PickerEntry>(
        PickerEntry.Builtin(BuiltinKind.Weather, stringResource(R.string.weather)),
        PickerEntry.Builtin(BuiltinKind.Clock, stringResource(R.string.clock)),
        PickerEntry.Builtin(BuiltinKind.Agenda, stringResource(R.string.agenda)),
        PickerEntry.Builtin(BuiltinKind.Search, stringResource(R.string.search)),
        PickerEntry.Builtin(BuiltinKind.Battery, stringResource(R.string.battery)),
        PickerEntry.Builtin(BuiltinKind.Photo, stringResource(R.string.photo)),
        PickerEntry.Builtin(BuiltinKind.Music, stringResource(R.string.music)),
    )
    // Installed providers with their labels, loaded once off the main thread; null while loading.
    val providerGroups by produceState<List<WidgetGroup<PickerEntry>>?>(null) {
        value = withContext(Dispatchers.Default) {
            val pm = context.packageManager
            val launcherApps = context.getSystemService(android.content.pm.LauncherApps::class.java)
            val providers =
                if (app != null) model.widgetsOf(app)
                else launcherApps.profiles.flatMap { model.widgetManager.getInstalledProvidersForProfile(it) }
            providers
                .groupBy { it.provider.packageName to it.profile }
                .map { (key, list) ->
                    val label = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(key.first, 0)).toString() }
                        .getOrDefault(key.first)
                    WidgetGroup(
                        "p-${key.first}-${key.second}",
                        label,
                        list.map { PickerEntry.Provider(it, it.loadLabel(pm).toString()) as PickerEntry }
                            .sortedBy { it.label },
                    )
                }
                .sortedBy { it.name.lowercase() }
        }
    }
    var query by remember { mutableStateOf("") }
    val shown = remember(providerGroups, query, builtins) {
        val own = if (app == null || app.packageName == context.packageName) listOf(WidgetGroup("builtin", "clearlauncher", builtins)) else emptyList()
        filterWidgetGroups(own + providerGroups.orEmpty(), query) { it.label }
    }
    val kind = model.store.layout.collectAsState().value.appearance.glass.kind
    val glass = glassActive(kind)
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    // On glass the sheet's own surface is clear; the glass lies under the handle and the list,
    // down to the bottom edge of the screen.
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = sheetShape,
        containerColor = if (glass) Color.Transparent else wallpaperPanelColor(),
        // The panel colour is not one of the theme's, so the sheet would not find its text colour
        // and fall back to black: title, app and widget names were dark on the dark sheet.
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = if (glass) 0.dp else BottomSheetDefaults.Elevation,
        dragHandle = if (glass) null else ({ BottomSheetDefaults.DragHandle() }),
        contentWindowInsets = { if (glass) WindowInsets(0) else BottomSheetDefaults.windowInsets },
    ) {
      GlassContent(kind) {
      Column(
          // Always as tall as the sheet may be, so the title and the search field stay at the top however
          // short the results get, and are not left behind the keyboard by a sheet shrinking to its content.
          // The insets are applied here as well (the glass variant has none from the sheet), so the handle
          // and title stay below the status bar and the list ends above the keyboard; where the sheet
          // has applied them already, these add nothing.
          (if (glass) Modifier.fillMaxWidth().glass(LocalGlass.current, sheetShape, kind) else Modifier)
              .statusBarsPadding()
              .navigationBarsPadding()
              .imePadding()
              .then(if (app == null) Modifier.fillMaxHeight() else Modifier),
      ) {
        if (glass) BottomSheetDefaults.DragHandle(Modifier.align(Alignment.CenterHorizontally))
        Text(
            stringResource(R.string.widgets),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        if (app == null) OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.drawer_search)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
        )
        // Only once the providers are loaded: before that, an empty result just means "not yet".
        if (shown.isEmpty() && providerGroups != null) {
            Text(
                stringResource(R.string.widget_search_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp),
            )
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
            shown.forEach { group ->
                item(key = "h-${group.key}") {
                    Text(
                        group.name,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 8.dp),
                    )
                }
                items(group.items, key = { e ->
                    when (e) {
                        is PickerEntry.Builtin -> "builtin-" + e.kind.name
                        is PickerEntry.Provider -> "w-" + e.info.provider.flattenToString() + e.info.profile
                    }
                }) { e ->
                    when (e) {
                        is PickerEntry.Builtin -> BuiltinRow(e.kind, e.label, onPickBuiltin)
                        is PickerEntry.Provider -> {
                            val (w, h) = widgetSpan(e.info, cellWidthPx, cellHeightPx)
                            WidgetRow(e.info, "$w × $h") { onPick(e.info, w, h) }
                        }
                    }
                }
            }
        }
      }
      }
    }
}

@Composable
private fun BuiltinRow(kind: BuiltinKind, label: String, onPickBuiltin: (BuiltinKind) -> Unit) {
    PickerRow(
        label = label,
        size = kind.defaultSize().let { (w, h) -> "$w × $h" },
        preview = {
            when (kind) {
                BuiltinKind.Weather -> WeatherIcon(Sky.PartlyCloudy, false, 48.dp, MaterialTheme.colorScheme.onSurface)
                BuiltinKind.Clock -> Text("12:30", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                BuiltinKind.Search -> Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurface)
                BuiltinKind.Agenda -> Icon(Icons.Outlined.DateRange, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurface)
                BuiltinKind.Photo -> Icon(WallpaperSymbol, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurface)
                BuiltinKind.Music -> Icon(MusicSymbol, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurface)
                BuiltinKind.Battery -> Icon(BatterySymbol, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurface)
            }
        },
    ) { onPickBuiltin(kind) }
}

@Composable
private fun WidgetRow(info: AppWidgetProviderInfo, size: String, onClick: () -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val label = remember(info) { info.loadLabel(context.packageManager) }
    val preview by produceState<ImageBitmap?>(null, info) {
        value = withContext(Dispatchers.Default) {
            val drawable: Drawable? = runCatching {
                info.loadPreviewImage(context, (density * 160).toInt()) ?: info.loadIcon(context, (density * 160).toInt())
            }.getOrNull()
            drawable?.let {
                val w = it.intrinsicWidth.takeIf { v -> v > 0 } ?: 96
                val h = it.intrinsicHeight.takeIf { v -> v > 0 } ?: 96
                val scale = minOf(1f, 400f / maxOf(w, h))
                it.toBitmap((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1)).asImageBitmap()
            }
        }
    }
    PickerRow(label.toString(), size, preview = {
        preview?.let { Image(it, null, contentScale = ContentScale.Fit, modifier = Modifier.padding(6.dp).heightIn(max = 80.dp)) }
    }, onClick = onClick)
}

@Composable
private fun PickerRow(label: String, size: String, preview: @Composable () -> Unit, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(width = 120.dp, height = 88.dp)
                .clip(RoundedCornerShape(12.dp))
                // A veil over the sheet, so the tile takes on its colour, or the glass's, instead of a grey of its own.
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center,
        ) { preview() }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(size, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
