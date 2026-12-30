package eu.clearlauncher.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.border
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toAndroidRect
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.R
import eu.clearlauncher.app.notify.folderDotApp
import eu.clearlauncher.app.model.AppItem
import eu.clearlauncher.app.model.AppKey
import eu.clearlauncher.app.model.CellRect
import eu.clearlauncher.app.model.DragSource
import eu.clearlauncher.app.model.DropTarget
import eu.clearlauncher.app.model.FolderItem
import eu.clearlauncher.app.model.Layout
import eu.clearlauncher.app.model.coerced
import eu.clearlauncher.app.model.UndoKind
import eu.clearlauncher.app.model.addAppsToHome
import eu.clearlauncher.app.model.WidgetItem
import eu.clearlauncher.app.model.BuiltinKind
import eu.clearlauncher.app.model.BuiltinWidgetItem
import eu.clearlauncher.app.model.dockFolderAt
import eu.clearlauncher.app.model.folder
import eu.clearlauncher.app.model.item
import eu.clearlauncher.app.model.itemsOnPage
import eu.clearlauncher.app.model.removePage
import eu.clearlauncher.app.model.resize
import eu.clearlauncher.app.model.usesGlass
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlin.math.roundToInt

@Composable
fun LauncherScreen(
    ui: LauncherUiState,
    actions: LauncherActions,
    homeEvents: Flow<Boolean>,
    /** Whether the hint about a wallpaper set elsewhere may show. */
    wallpaperHint: Boolean = true,
) {
    val model = LocalLauncherModel.current
    val layout by model.store.layout.collectAsState()
    val pageCount = layout.pageCount + if (ui.dragging) 1 else 0
    val pager = rememberPagerState { pageCount }
    val context = LocalContext.current
    val drag = remember(pager) { DragController(ui, model, pager, context) }
    val drawer = ui.drawer

    BackHandler {
        when {
            ui.menu != null -> ui.menu = null
            ui.resizingWidgetId != null -> ui.resizingWidgetId = null
            ui.widgetPickerOpen -> ui.widgetPickerOpen = false
            ui.addAppsOpen -> ui.addAppsOpen = false
            ui.openFolderId != null -> ui.openFolderId = null
            ui.secretOpen -> ui.lockSecret()
            drawer.progress > 0f -> drawer.close()
            ui.agenda.progress > 0f -> ui.agenda.close()
        }
    }

    LaunchedEffect(homeEvents) {
        homeEvents.collect { alreadyOnHome ->
            val somethingOpen = ui.menu != null || ui.openFolderId != null || ui.widgetPickerOpen || ui.addAppsOpen ||
                ui.resizingWidgetId != null || drawer.progress > 0f || ui.agenda.progress > 0f
            ui.closeAll()
            if (alreadyOnHome && !somethingOpen && pager.currentPage != 0) pager.animateScrollToPage(0)
        }
    }

    // Pages added or removed in the menu: scroll there once the pager knows the new count.
    LaunchedEffect(pager) {
        snapshotFlow { ui.pageRequest to pager.pageCount }.collect { (page, count) ->
            if (page != null && page < count) {
                ui.pageRequest = null
                pager.animateScrollToPage(page)
            }
        }
    }

    // Leaving the page ends widget resizing.
    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPage }.collect { ui.resizingWidgetId = null }
    }

    // Holding a dragged item at the screen edge flips pages.
    val edge by remember {
        derivedStateOf {
            if (!ui.dragging) 0 else {
                val p = ui.dragPointer
                val g = ui.gridBounds
                val margin = g.width * 0.06f
                when {
                    p.y < g.top || p.y > g.bottom -> 0
                    p.x < g.left + margin -> -1
                    p.x > g.right - margin -> 1
                    else -> 0
                }
            }
        }
    }
    LaunchedEffect(edge) {
        while (edge != 0) {
            delay(550)
            val target = pager.currentPage + edge
            if (target !in 0 until pager.pageCount) break
            pager.animateScrollToPage(target)
        }
    }

    CompositionLocalProvider(
        LocalIconShape provides layout.appearance.iconShape,
        LocalFolderStyle provides layout.appearance.folder,
        LocalFolderGlass provides layout.appearance.glass.kind,
    ) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val heightPx = constraints.maxHeight.toFloat()
        val widthPx = constraints.maxWidth.toFloat()
        val agendaEnabled by model.agenda.pageEnabled.collectAsState()
        val agendaScroll = rememberAgendaScroll(ui, pager, widthPx, agendaEnabled)

        // Label colour "Auto" follows the wallpaper behind the grid.
        var gridRows by remember { mutableStateOf<ScreenRows?>(null) }
        val gridLabels = homeLabels(layout.appearance, gridRows)

        // Homescreen: pages, indicator and dock; swipe up opens the drawer.
        Column(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = 1f - drawer.progress
                    // The agenda page pushes the homescreen out to the right.
                    translationX = ui.agenda.progress * widthPx
                }
                .pointerInput(Unit) {
                    val tracker = VelocityTracker()
                    detectVerticalDragGestures(
                        onDragStart = { tracker.resetTracking() },
                        onDragEnd = { drawer.settle(tracker.calculateVelocity().y) },
                        onDragCancel = { drawer.settle(0f) },
                    ) { change, dy ->
                        tracker.addPosition(change.uptimeMillis, change.position)
                        if (drawer.progress > 0f || dy < 0f) {
                            change.consume()
                            drawer.dragBy(-dy / heightPx)
                        }
                    }
                }
                .statusBarsPadding()
                // Keep the dock clear of the system's swipe-up gesture area, even when
                // gesture navigation hides the navigation bar (inset 0).
                .windowInsetsPadding(
                    WindowInsets.navigationBars
                        .union(WindowInsets.mandatorySystemGestures)
                        .only(WindowInsetsSides.Bottom),
                )
                .padding(top = layout.appearance.homeMargins.coerced().vertical.dp),
        ) {
            // The dock is one more row of the grid: every row, the dock's included, is equally tall.
            HorizontalPager(
                state = pager,
                beyondViewportPageCount = 4,
                userScrollEnabled = !ui.dragging,
                modifier = Modifier
                    .weight(layout.rows.toFloat())
                    .fillMaxWidth()
                    .padding(horizontal = layout.appearance.homeMargins.coerced().horizontal.dp)
                    .nestedScroll(agendaScroll)
                    .onGloballyPositioned { ui.gridBounds = it.boundsInWindow() }
                    .screenRows(null) { gridRows = it },
            ) { page ->
                HomePage(page, layout, ui, drag, actions, gridLabels)
            }
            if (layout.appearance.pageIndicator) {
                PageIndicator(pageCount = pageCount, current = pager.currentPage, visible = pageCount > 1)
            }
            if (layout.appearance.dock.enabled) {
                Dock(layout, ui, drag, Modifier.weight(1f))
            } else {
                SideEffect { ui.dockBounds = Rect.Zero }
            }
        }

        if (wallpaperHint && !ui.dragging) {
            WallpaperHint(
                layout.appearance.usesGlass(),
                Modifier
                    .align(Alignment.TopCenter)
                    .graphicsLayer {
                        alpha = 1f - drawer.progress
                        translationX = ui.agenda.progress * widthPx
                    }
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }

        if (agendaEnabled) AgendaPage(ui, widthPx)

        if (ui.dragging && !ui.reorderingPinned) DragZones(ui, drag)
        DropPreview(ui, drag, layout)

        AppDrawer(ui, drag, actions, heightPx)

        ui.openFolderId?.let { id ->
            layout.folder(id)?.let { FolderOverlay(it, ui, drag) }
                ?: run { ui.openFolderId = null }
        }

        // Above an open folder (removing an app from it), below the dragged item and menus.
        UndoHost(ui, dockShown = layout.appearance.dock.enabled)

        DragShadow(ui, IconSize * (layout.appearance.home.sizePercent / 100f))

        ui.menu?.let { ItemMenu(it, ui, actions, drag) }

        if (ui.widgetPickerOpen) {
            WidgetPicker(
                app = ui.widgetPickerApp,
                cellWidthPx = ui.gridBounds.width / layout.columns,
                cellHeightPx = ui.gridBounds.height / layout.rows,
                onPick = { info, spanX, spanY ->
                    ui.widgetPickerOpen = false
                    actions.addWidget(info, spanX, spanY, pager.currentPage)
                },
                onPickBuiltin = { kind ->
                    ui.widgetPickerOpen = false
                    actions.addBuiltinWidget(kind, pager.currentPage)
                },
                onDismiss = { ui.widgetPickerOpen = false },
            )
        }

        if (ui.addAppsOpen) {
            AddAppsSheet(
                onConfirm = { keys ->
                    ui.addAppsOpen = false
                    val page = pager.currentPage
                    var first: Int? = null
                    model.homeEdits.editUndoable(UndoKind.Added, keys.size.toString()) { old ->
                        val new = old.addAppsToHome(keys, ui.addAppsPage)
                        first = new.items.getOrNull(old.items.size)?.rect?.page
                        new
                    }
                    first?.takeIf { it != page }?.let { ui.pageRequest = it }
                },
                onDismiss = { ui.addAppsOpen = false },
            )
        }

        ui.confirmRemovePage?.let { page ->
            val count = layout.itemsOnPage(page).size
            AlertDialog(
                onDismissRequest = { ui.confirmRemovePage = null },
                title = { Text(stringResource(R.string.page_remove_title)) },
                text = {
                    Text(
                        pluralStringResource(R.plurals.page_remove_text, count, count),
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        ui.confirmRemovePage = null
                        if (model.homeEdits.editUndoable(UndoKind.PageRemoved, null, page = page) { it.removePage(page) }) {
                            ui.pageRequest = (page - 1).coerceAtLeast(0)
                        }
                    }) { Text(stringResource(R.string.remove), color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = { TextButton(onClick = { ui.confirmRemovePage = null }) { Text(stringResource(R.string.cancel)) } },
            )
        }

        ui.weatherSettingsFor?.let { id ->
            (layout.item(id) as? BuiltinWidgetItem)?.let { WeatherSettingsSheet(it, actions) { ui.weatherSettingsFor = null } }
                ?: SideEffect { ui.weatherSettingsFor = null }
        }
        ui.editAppFor?.let { app -> AppEditSheet(app) { ui.editAppFor = null } }

        // Locking the homescreen (from its menu or the settings) closes what would change it. The
        // weather sheet can be opened again while locked (location access for a widget without a place).
        val homeLocked by model.locks.homeLocked.collectAsState()
        LaunchedEffect(homeLocked) {
            if (homeLocked) {
                ui.editAppFor = null
                ui.weatherSettingsFor = null
                ui.addAppsOpen = false
                ui.widgetPickerOpen = false
                ui.confirmRemovePage = null
                ui.resizingWidgetId = null
            }
        }
    }
    }
}

@Composable
private fun HomePage(page: Int, layout: Layout, ui: LauncherUiState, drag: DragController, actions: LauncherActions, labels: AreaLabels) {
    val model = LocalLauncherModel.current
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .pointerInput(page, layout) {
                // Apps and folders consume their own touches, so a press that reaches this
                // detector is beside an icon. Only widgets are excluded by cell: the widget
                // view handles its own long press and also catches presses on its padding.
                detectTapGestures(
                    onLongPress = { pos ->
                        val cx = (pos.x / (size.width / layout.columns.toFloat())).toInt()
                        val cy = (pos.y / (size.height / layout.rows.toFloat())).toInt()
                        val onWidget = layout.itemsOnPage(page).any { (it is WidgetItem || it is BuiltinWidgetItem) && it.rect.contains(cx, cy) }
                        if (!onWidget) {
                            val g = ui.gridBounds
                            val at = Offset(g.left + pos.x, g.top + pos.y)
                            ui.menu = MenuRequest(Rect(at, at), MenuKind.Home(page))
                        }
                    },
                )
            },
    ) {
        val cellW = maxWidth / layout.columns
        val cellH = maxHeight / layout.rows
        val style = layout.appearance.home
        val fontScale = LocalDensity.current.fontScale
        val iconSize = fittedIconSize(style, cellW, cellH, label = layout.appearance.homeLabel, fontScale = fontScale)
        // With very large system fonts the labels keep one line, so icons stay large enough.
        val cellLabels = labels.copy(lines = fittedLabelLines(style, cellW, cellH, label = layout.appearance.homeLabel, fontScale = fontScale))
        val items = layout.itemsOnPage(page)
        for (item in items) {
            key(item.id) {
                val hidden = (ui.dragSource as? DragSource.Home)?.itemId == item.id
                Box(
                    Modifier
                        .offset(cellW * item.rect.x, cellH * item.rect.y)
                        .size(cellW * item.rect.w, cellH * item.rect.h)
                        .alpha(if (hidden) 0f else 1f),
                    contentAlignment = Alignment.Center,
                ) {
                    when (item) {
                        is AppItem -> HomeApp(item, drag, ui, iconSize, cellLabels)
                        is FolderItem -> HomeFolder(item, DragSource.Home(item.id), drag, ui, iconSize, cellLabels)
                        is WidgetItem -> WidgetCell(item, cellW * item.rect.w, cellH * item.rect.h, ui, drag)
                        is BuiltinWidgetItem -> when (item.kind) {
                            BuiltinKind.Weather -> WeatherWidget(item, cellW * item.rect.w, cellH * item.rect.h, ui, drag)
                            BuiltinKind.Clock -> ClockWidget(item, cellW * item.rect.w, cellH * item.rect.h, ui, drag)
                            BuiltinKind.Agenda -> AgendaWidget(item, ui, drag)
                            BuiltinKind.Search -> SearchWidget(item, ui, drag)
                            BuiltinKind.Battery -> BatteryWidget(item, cellW * item.rect.w, cellH * item.rect.h, ui, drag)
                            BuiltinKind.Photo -> PhotoWidget(item, cellW * item.rect.w, cellH * item.rect.h, ui, drag, actions)
                            BuiltinKind.Music -> MusicWidget(item, cellW * item.rect.w, cellH * item.rect.h, ui, drag, actions)
                        }
                    }
                }
            }
        }

        val locked by model.locks.homeLocked.collectAsState()
        val resizing = items.firstOrNull { it.id == ui.resizingWidgetId }?.takeIf { !locked && (it is WidgetItem || it is BuiltinWidgetItem) }
        if (resizing != null) {
            Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { ui.resizingWidgetId = null } })
            ResizeFrame(
                rect = resizing.rect,
                cellW = cellW,
                cellH = cellH,
                columns = layout.columns,
                rows = layout.rows,
                resizeMode = when (resizing) {
                    is WidgetItem -> remember(resizing.appWidgetId) { model.widgetInfo(resizing.appWidgetId)?.resizeMode ?: 0 }
                    else -> android.appwidget.AppWidgetProviderInfo.RESIZE_BOTH
                },
                onCommit = { rect: CellRect -> model.homeEdits.edit { it.resize(resizing.id, rect) } },
            )
        }
    }
}

@Composable
private fun HomeApp(item: AppItem, drag: DragController, ui: LauncherUiState, iconSize: Dp, labels: AreaLabels) {
    val model = LocalLauncherModel.current
    val apps by model.apps.apps.collectAsState()
    val label = remember(apps, item.app) { model.apps.find(item.app)?.label ?: "" }
    LabeledIcon(
        label = label,
        labels = labels,
        modifier = Modifier.itemGestures(item.id, appCallbacks(item.app, DragSource.Home(item.id), ui, drag)),
    ) { WithDot(item.app, iconSize) { AppIconImage(item.app, iconSize) } }
}

@Composable
private fun HomeFolder(
    item: FolderItem,
    source: DragSource,
    drag: DragController,
    ui: LauncherUiState,
    iconSize: Dp,
    labels: AreaLabels,
    modifier: Modifier = Modifier,
) {
    val callbacks = object : ItemGestureCallbacks {
        override fun onTap(bounds: Rect) {
            ui.openFolderAnchor = bounds
            ui.openFolderId = item.id
        }
        override fun onLongPress(bounds: Rect) {
            ui.menu = MenuRequest(bounds, MenuKind.Folder(item.id, source))
        }
        override fun onDragStart(pointer: Offset, bounds: Rect) =
            drag.start(source, DragVisual.Folder(item), pointer, bounds)
        override fun onDragMove(pointer: Offset) = drag.move(pointer)
        override fun onDragEnd(pointer: Offset) = drag.end(pointer)
        override fun onDragCancel() = drag.cancel()
    }
    LabeledIcon(
        label = item.displayName(),
        labels = labels,
        modifier = modifier.itemGestures(item.id, callbacks),
    ) { WithDot(folderDotApp(item.apps, LocalNotificationDots.current), iconSize) { FolderIcon(item, iconSize) } }
}

/** Standard gestures of an app icon: tap launches, long press opens the menu, drag moves it. */
fun appCallbacks(
    app: AppKey,
    source: DragSource,
    ui: LauncherUiState,
    drag: DragController,
    afterLaunch: () -> Unit = {},
): ItemGestureCallbacks = object : ItemGestureCallbacks {
    override fun onTap(bounds: Rect) {
        drag.model.apps.launch(app, bounds.toAndroidRect())
        afterLaunch()
    }
    override fun onLongPress(bounds: Rect) {
        ui.menu = MenuRequest(bounds, MenuKind.App(app, source))
    }
    override fun onDragStart(pointer: Offset, bounds: Rect) = drag.start(source, DragVisual.App(app), pointer, bounds)
    override fun onDragMove(pointer: Offset) = drag.move(pointer)
    override fun onDragEnd(pointer: Offset) = drag.end(pointer)
    override fun onDragCancel() = drag.cancel()
}

@Composable
private fun Dock(layout: Layout, ui: LauncherUiState, drag: DragController, modifier: Modifier) {
    val model = LocalLauncherModel.current
    val apps by model.apps.apps.collectAsState()
    DockRow(layout, modifier, Modifier.onGloballyPositioned { ui.dockBounds = it.boundsInWindow() }) { slot, iconSize, labels ->
        val hidden = (ui.dragSource as? DragSource.Dock)?.slot == slot
        val app = layout.dock.getOrNull(slot)
        val folder = layout.dockFolderAt(slot)
        if (app != null) {
            val label = remember(apps, app) { model.apps.find(app)?.label ?: "" }
            LabeledIcon(
                label = label,
                labels = labels,
                modifier = Modifier
                    .alpha(if (hidden) 0f else 1f)
                    .itemGestures(app to slot, appCallbacks(app, DragSource.Dock(slot), ui, drag)),
            ) { WithDot(app, iconSize) { AppIconImage(app, iconSize) } }
        } else if (folder != null) {
            HomeFolder(folder, DragSource.Dock(slot), drag, ui, iconSize, labels, Modifier.alpha(if (hidden) 0f else 1f))
        }
    }
}

@Composable
fun PageIndicator(pageCount: Int, current: Int, visible: Boolean) {
    Row(
        Modifier.fillMaxWidth().height(16.dp).alpha(if (visible) 1f else 0f),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(pageCount) { page ->
            Box(
                Modifier
                    .padding(horizontal = 4.dp)
                    .size(if (page == current) 7.dp else 6.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (page == current) 0.95f else 0.45f)),
            )
        }
    }
}

/** "Entfernen" and "Deinstallieren" at the top of the screen while dragging. */
@Composable
private fun DragZones(ui: LauncherUiState, drag: DragController) {
    val source = ui.dragSource ?: return
    val target = drag.target()
    // A dark fade from the top edge, so the zones stand out on light wallpapers too.
    Box(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)))
            .statusBarsPadding()
            .padding(bottom = 24.dp),
    ) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .heightIn(min = 64.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (source !is DragSource.Drawer) {
            Zone(
                label = stringResource(R.string.remove),
                icon = { Icon(Icons.Outlined.Close, null, tint = Color.White, modifier = Modifier.size(26.dp)) },
                active = target == UiTarget.Drop(DropTarget.Remove),
                modifier = Modifier.weight(1f).onGloballyPositioned { ui.removeBounds = it.boundsInWindow() },
            )
        } else {
            SideEffect { ui.removeBounds = Rect.Zero }
        }
        if (drag.canUninstall(source)) {
            Zone(
                label = stringResource(R.string.uninstall),
                icon = { Icon(Icons.Outlined.Delete, null, tint = Color.White, modifier = Modifier.size(26.dp)) },
                active = target == UiTarget.Uninstall,
                modifier = Modifier.weight(1f).onGloballyPositioned { ui.uninstallBounds = it.boundsInWindow() },
            )
        } else {
            SideEffect { ui.uninstallBounds = Rect.Zero }
        }
    }
    }
}

/**
 * A drop zone while dragging: wide, dark with a light outline so it shows on any wallpaper;
 * red and a little larger while something is held over it.
 */
@Composable
private fun Zone(label: String, icon: @Composable () -> Unit, active: Boolean, modifier: Modifier) {
    val scale by animateFloatAsState(if (active) 1.06f else 1f, label = "zone")
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            // A strong red of its own: the theme's error colour is pale pink in dark mode, white text on it hard to read.
            .background(if (active) Color(0xFFC62828) else Color.Black.copy(alpha = 0.6f))
            .border(1.5.dp, Color.White.copy(alpha = if (active) 0.9f else 0.55f), shape)
            .padding(horizontal = 14.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Spacer(Modifier.size(8.dp))
        // Long words ("Deinstallieren") get smaller rather than cut when two zones share the width.
        val style = MaterialTheme.typography.titleMedium
        Text(
            label,
            color = Color.White,
            style = style,
            maxLines = 1,
            softWrap = false,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp),
        )
    }
}

/** Outline where the dragged item would land. */
@Composable
private fun DropPreview(ui: LauncherUiState, drag: DragController, layout: Layout) {
    if (!ui.dragging) return
    val target = drag.target()
    val valid = drag.isValid(target)
    val density = LocalDensity.current
    Canvas(Modifier.fillMaxSize()) {
        if (!valid || target !is UiTarget.Drop) return@Canvas
        val rect = when (val t = target.target) {
            is DropTarget.HomeCell -> {
                val g = ui.gridBounds
                val cw = g.width / layout.columns
                val ch = g.height / layout.rows
                val (w, h) = when (val s = ui.dragSource) {
                    is DragSource.Home -> layout.item(s.itemId)?.rect?.let { it.w to it.h } ?: (1 to 1)
                    else -> 1 to 1
                }
                Rect(g.left + t.x * cw, g.top + t.y * ch, g.left + (t.x + w) * cw, g.top + (t.y + h) * ch)
            }
            is DropTarget.DockSlot -> {
                val d = ui.dockBounds
                val sw = d.width / layout.dock.size
                Rect(d.left + t.slot * sw, d.top, d.left + (t.slot + 1) * sw, d.bottom)
            }
            DropTarget.Remove, is DropTarget.PinnedSlot -> return@Canvas
        }.deflate(with(density) { 4.dp.toPx() })
        val radius = CornerRadius(with(density) { 16.dp.toPx() })
        drawRoundRect(Color.White.copy(alpha = 0.18f), rect.topLeft, rect.size, radius)
        drawRoundRect(Color.White.copy(alpha = 0.8f), rect.topLeft, rect.size, radius, style = Stroke(with(density) { 2.dp.toPx() }))
    }
}

/** The item under the finger while dragging. */
@Composable
private fun DragShadow(ui: LauncherUiState, iconSize: Dp) {
    val visual = ui.dragVisual ?: return
    val density = LocalDensity.current
    when (visual) {
        is DragVisual.Widget -> {
            val size = with(density) { androidx.compose.ui.unit.DpSize(ui.dragSize.width.toDp(), ui.dragSize.height.toDp()) }
            Box(
                Modifier
                    .offset { (ui.dragPointer - ui.dragGrab).round() }
                    .size(size)
                    .graphicsLayer { alpha = 0.85f; scaleX = 1.03f; scaleY = 1.03f }
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.25f)),
            ) {
                visual.bitmap?.let { Image(it, null, Modifier.fillMaxSize()) }
            }
        }
        else -> {
            val half = with(density) { (iconSize / 2).toPx() }
            Box(
                Modifier
                    .offset { (ui.dragPointer - Offset(half, half)).round() }
                    .graphicsLayer { scaleX = 1.12f; scaleY = 1.12f },
            ) {
                when (visual) {
                    is DragVisual.App -> AppIconImage(visual.key, iconSize)
                    is DragVisual.Folder -> FolderIcon(visual.folder, iconSize)
                    else -> Unit
                }
            }
        }
    }
}

private fun Offset.round() = IntOffset(x.roundToInt(), y.roundToInt())
