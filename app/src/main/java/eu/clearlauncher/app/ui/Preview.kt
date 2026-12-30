package eu.clearlauncher.app.ui

import androidx.compose.ui.res.stringResource
import eu.clearlauncher.app.R
import eu.clearlauncher.app.data.AppInfo
import eu.clearlauncher.app.model.DrawerColor
import eu.clearlauncher.app.model.coerced
import eu.clearlauncher.app.model.coercedDock
import eu.clearlauncher.app.model.drawerGlass
import eu.clearlauncher.app.model.hasDrawerScrollbar
import eu.clearlauncher.app.model.previewFill
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import eu.clearlauncher.app.model.AppItem
import eu.clearlauncher.app.model.AppKey
import eu.clearlauncher.app.notify.DotKey
import eu.clearlauncher.app.notify.effectiveDots
import eu.clearlauncher.app.notify.folderDotApp
import eu.clearlauncher.app.model.CellRect
import eu.clearlauncher.app.model.dockFolderAt
import eu.clearlauncher.app.model.FolderItem
import eu.clearlauncher.app.model.IconStyle
import eu.clearlauncher.app.model.Layout
import eu.clearlauncher.app.model.WidgetItem
import eu.clearlauncher.app.model.BuiltinKind
import eu.clearlauncher.app.model.BuiltinWidgetItem
import eu.clearlauncher.app.model.drawerStyle
import eu.clearlauncher.app.model.drawerLabelStyle
import eu.clearlauncher.app.model.folderLabelStyle
import eu.clearlauncher.app.model.homeApps
import eu.clearlauncher.app.model.itemsOnPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator
import kotlin.math.min

/*
 * Live preview for the settings: the homescreen and the drawer laid out at full screen
 * size with the same building blocks as the real ones, then scaled down. Nothing in it
 * reacts to touches.
 */

/**
 * Lays [content] out at the size of the screen and shows it as wide as the available space
 * (on the phone itself: at its real size), without a frame. Only a window as high as the space
 * is visible: from the top of the screen below the status bar, or with [bottom] the bottom
 * edge, so each setting zooms in on its area. Behind the content lies the wallpaper, if
 * clearlauncher may read it ([LocalPreviewWallpaper]); otherwise it is transparent.
 */
@Composable
private fun ScaledScreen(
    modifier: Modifier = Modifier,
    bottom: Boolean = false,
    /** How far below the status bar the window starts, in screen dp (not with [bottom]). */
    skip: androidx.compose.ui.unit.Dp = 0.dp,
    /** How far above the bottom edge the window ends, in screen dp (only with [bottom]). */
    raise: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val density = LocalDensity.current
    val window = LocalWindowInfo.current.containerSize
    val screenW = with(density) { window.width.toDp() }
    val screenH = with(density) { window.height.toDp() }
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val wallpaper = LocalPreviewWallpaper.current
    BoxWithConstraints(modifier.clipToBounds(), contentAlignment = Alignment.Center) {
        if (screenW.value <= 0f || screenH.value <= 0f) return@BoxWithConstraints
        val scale = maxWidth / screenW
        val shownH = screenH * scale
        // Scaled about the centre, the screen first sits centred in the window: move the
        // wanted edge to the window's edge.
        // Never further than the bottom edge, so the window stays filled.
        val lowest = (maxHeight - shownH) / 2
        val shift = if (bottom) lowest + raise * scale else maxOf((shownH - maxHeight) / 2 - (statusBar + skip) * scale, lowest)
        val glassFrame = LocalGlass.current?.frame
        Box(
            Modifier
                .requiredSize(screenW, screenH)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationY = shift.toPx()
                }
                // Glass in the preview takes its part of the wallpaper from this screen-sized box.
                .then(if (glassFrame != null) Modifier.glassFrame(glassFrame) else Modifier),
        ) {
            if (wallpaper != null) {
                Image(wallpaper, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            content()
        }
    }
}

/** Example dots on [apps] while the user has the dots on. */
@Composable
private fun rememberPreviewDots(layout: Layout, apps: List<AppKey>): Set<DotKey> {
    val model = LocalLauncherModel.current
    return remember(layout.notificationDots, apps) {
        if (effectiveDots(layout.notificationDots, model.notifications.isGranted())) previewDots(apps.distinct()) else emptySet()
    }
}

/**
 * The first homescreen page with page indicator and dock, as [layout] would show them.
 * Shown from the top, it starts at the first row holding an app or folder, so widgets above
 * do not fill the whole window.
 */
@Composable
fun HomePreview(
    layout: Layout,
    modifier: Modifier = Modifier,
    bottom: Boolean = false,
    /** Show a panel (own widget, else the dock) instead of the first icons: for their corner radius. */
    panels: Boolean = false,
    /** Outline the grid's cells (the dock's places with [bottom]): while a setting moves the grid. */
    gridLines: Boolean = false,
) {
    val model = LocalLauncherModel.current
    val apps by model.apps.apps.collectAsState()
    fun label(key: eu.clearlauncher.app.model.AppKey) = apps.firstOrNull { it.key == key }?.label ?: ""

    val panelRow = if (panels) layout.itemsOnPage(0).filterIsInstance<BuiltinWidgetItem>().minOfOrNull { it.rect.y } else null
    val firstIconRow = panelRow ?: layout.itemsOnPage(0).filter { it is AppItem || it is FolderItem }.minOfOrNull { it.rect.y } ?: 0
    val density = LocalDensity.current
    val screenH = with(density) { LocalWindowInfo.current.containerSize.height.toDp() }
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = WindowInsets.navigationBars.union(WindowInsets.mandatorySystemGestures).asPaddingValues().calculateBottomPadding()
    // Grid and dock share the height as rows : 1, like the column below.
    val shares = layout.rows + if (layout.appearance.dock.enabled) 1 else 0
    val rowHeight = (screenH - statusBar - bottomInset - layout.appearance.homeMargins.coerced().vertical.dp) / shares
    val skip = if (firstIconRow > 0) rowHeight * firstIconRow else 0.dp

    // At the bottom, example apps stand above the dock, to compare its icons with.
    val showBottom = bottom || (panels && panelRow == null)
    val examples = remember(apps, layout, showBottom) {
        if (showBottom) layout.previewFill(apps.filter { !it.isWork }.map { it.key }, rows = 3) else emptyList()
    }

    val dots = rememberPreviewDots(layout, examples.map { it.second } + layout.homeApps() + layout.dock.filterNotNull())
    ScaledScreen(modifier, showBottom, skip) {
      CompositionLocalProvider(
          LocalNotificationDots provides dots,
          LocalIconShape provides layout.appearance.iconShape,
          LocalFolderStyle provides layout.appearance.folder,
          LocalFolderGlass provides layout.appearance.glass.kind,
      ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .windowInsetsPadding(
                    WindowInsets.navigationBars.union(WindowInsets.mandatorySystemGestures).only(WindowInsetsSides.Bottom),
                )
                .padding(top = layout.appearance.homeMargins.coerced().vertical.dp),
        ) {
            var gridRows by remember { mutableStateOf<ScreenRows?>(null) }
            val labels = homeLabels(layout.appearance, gridRows)
            val frame = LocalGlass.current?.frame
            BoxWithConstraints(
                Modifier.weight(layout.rows.toFloat()).fillMaxWidth().padding(horizontal = layout.appearance.homeMargins.coerced().horizontal.dp).screenRows(frame) { gridRows = it },
            ) {
                val cellW = maxWidth / layout.columns
                val cellH = maxHeight / layout.rows
                val style = layout.appearance.home
                val fontScale = LocalDensity.current.fontScale
                val iconSize = fittedIconSize(style, cellW, cellH, label = layout.appearance.homeLabel, fontScale = fontScale)
                val cellLabels = labels.copy(lines = fittedLabelLines(style, cellW, cellH, label = layout.appearance.homeLabel, fontScale = fontScale))
                if (!showBottom && gridLines) GridLines(layout.columns, layout.rows)
                for ((cell, app) in examples) {
                    Box(
                        Modifier.offset(cellW * cell.x, cellH * cell.y).size(cellW, cellH),
                        contentAlignment = Alignment.Center,
                    ) {
                        LabeledIcon(label(app), cellLabels) { WithDot(app, iconSize) { AppIconImage(app, iconSize) } }
                    }
                }
                for (item in layout.itemsOnPage(0)) {
                    Box(
                        Modifier
                            .offset(cellW * item.rect.x, cellH * item.rect.y)
                            .size(cellW * item.rect.w, cellH * item.rect.h),
                        contentAlignment = Alignment.Center,
                    ) {
                        when (item) {
                            is AppItem -> LabeledIcon(label(item.app), labels) {
                                WithDot(item.app, iconSize) { AppIconImage(item.app, iconSize) }
                            }
                            is FolderItem -> LabeledIcon(item.displayName(), labels) {
                                WithDot(folderDotApp(item.apps, dots), iconSize) { FolderIcon(item, iconSize) }
                            }
                            is WidgetItem -> WidgetPreview(item)
                            is BuiltinWidgetItem -> Box(Modifier.padding(6.dp)) {
                                val w = cellW * item.rect.w - 12.dp
                                val h = cellH * item.rect.h - 12.dp
                                when (item.kind) {
                                    BuiltinKind.Weather -> WeatherCard(item, rememberWeather(item), w, h)
                                    BuiltinKind.Clock -> ClockFace(item, w, h)
                                    BuiltinKind.Agenda -> AgendaWidgetFace(interactive = false)
                                    BuiltinKind.Search -> SearchBarFace(item.onGlass)
                                    BuiltinKind.Battery -> BatteryFace(item, w, h)
                                    BuiltinKind.Photo -> PhotoOfTheDay(item, w, h)
                                    BuiltinKind.Music -> MusicPreview(item, w, h)
                                }
                            }
                        }
                    }
                }
            }
            if (layout.appearance.pageIndicator) {
                PageIndicator(pageCount = layout.pageCount, current = 0, visible = layout.pageCount > 1)
            }
            if (layout.appearance.dock.enabled) {
                DockRow(layout, Modifier.weight(1f)) { slot, iconSize, dockLabels ->
                    val app = layout.dock.getOrNull(slot)
                    val folder = layout.dockFolderAt(slot)
                    Box(Modifier.fillMaxSize().cellLines(gridLines, if (layout.appearance.dock.background) layout.appearance.dockMargins.coercedDock().vertical.dp else 0.dp), contentAlignment = Alignment.Center) {
                        if (app != null) {
                            LabeledIcon(label(app), dockLabels) { WithDot(app, iconSize) { AppIconImage(app, iconSize) } }
                        } else if (folder != null) {
                            LabeledIcon(folder.displayName(), dockLabels) { WithDot(folderDotApp(folder.apps, dots), iconSize) { FolderIcon(folder, iconSize) } }
                        }
                    }
                }
            }
        }
      }
    }
}

/**
 * The global icon look on a full grid of the user's apps (dock and homescreen apps first),
 * so icons show even where the first homescreen page is covered by widgets.
 */
@Composable
fun IconsPreview(layout: Layout, modifier: Modifier = Modifier) {
    val model = LocalLauncherModel.current
    val apps by model.apps.apps.collectAsState()
    val icons = layout.appearance.icons
    val style = IconStyle(icons.sizePercent, icons.labels).clamped()
    val sample = remember(apps, layout) {
        val byKey = apps.associateBy { it.key }
        val favourites = (layout.dock.filterNotNull() + layout.homeApps()).mapNotNull(byKey::get)
        val rest = apps.filter { !it.isWork && it.key !in layout.secretApps }
        (favourites + rest).distinctBy { it.key }.take(layout.columns * layout.rows)
    }
    val dots = rememberPreviewDots(layout, sample.map { it.key })
    ScaledScreen(modifier) {
        CompositionLocalProvider(LocalIconShape provides icons.shape, LocalNotificationDots provides dots) {
            // The global switch with the homescreen's label details, which applying keeps.
            var rows by remember { mutableStateOf<ScreenRows?>(null) }
            val labels = homeLabels(layout.appearance.copy(home = style), rows)
            val frame = LocalGlass.current?.frame
            BoxWithConstraints(
                Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = layout.appearance.homeMargins.coerced().horizontal.dp).padding(top = layout.appearance.homeMargins.coerced().vertical.dp).screenRows(frame) { rows = it },
            ) {
                val cellW = maxWidth / layout.columns
                // Rows as high as on the homescreen, which also leaves room for the dock.
                val cellH = maxHeight / (layout.rows + 1)
                val fontScale = LocalDensity.current.fontScale
                val iconSize = fittedIconSize(style, cellW, cellH, label = layout.appearance.homeLabel, fontScale = fontScale)
                val cellLabels = labels.copy(lines = fittedLabelLines(style, cellW, cellH, label = layout.appearance.homeLabel, fontScale = fontScale))
                Column {
                    sample.chunked(layout.columns).forEach { row ->
                        Row(Modifier.fillMaxWidth().height(cellH)) {
                            row.forEach { app ->
                                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                    LabeledIcon(app.label, cellLabels) { WithDot(app.key, iconSize) { AppIconImage(app.key, iconSize) } }
                                }
                            }
                            repeat(layout.columns - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

/**
 * A folder closed (as on the homescreen) and opened, with the user's first folder or, if
 * there is none, the first apps as an example.
 */
@Composable
fun FolderSettingsPreview(layout: Layout, modifier: Modifier = Modifier) {
    val model = LocalLauncherModel.current
    val apps by model.apps.apps.collectAsState()
    val folder = remember(apps, layout) {
        (layout.items.filterIsInstance<FolderItem>() + layout.dockFolders).firstOrNull()
            ?: FolderItem(0, CellRect(0, 0, 0), "", apps.filter { !it.isWork }.take(8).map { it.key })
    }
    val style = layout.appearance.folder
    val colors = MaterialTheme.colorScheme
    val dots = rememberPreviewDots(layout, folder.apps)
    ScaledScreen(modifier) {
      CompositionLocalProvider(
          LocalNotificationDots provides dots,
          LocalIconShape provides layout.appearance.iconShape,
          LocalFolderStyle provides style,
          LocalFolderGlass provides layout.appearance.glass.kind,
      ) {
        var rows by remember { mutableStateOf<ScreenRows?>(null) }
        // The closed folder shows its label even with labels off, so it can be told apart.
        val gridLabels = homeLabels(layout.appearance, rows).copy(shown = true)
        val folderLabel = layout.appearance.folderLabelStyle().clamped()
        val frame = LocalGlass.current?.frame
        Column(
            Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LabeledIcon(folder.displayName(), gridLabels, Modifier.width(120.dp).screenRows(frame) { rows = it }) {
                val size = IconSize * (layout.appearance.home.sizePercent / 100f)
                WithDot(folderDotApp(folder.apps, dots), size) { FolderIcon(folder, size) }
            }
            Spacer(Modifier.height(24.dp))
            val kind = layout.appearance.glass.kind
            val folderShape = RoundedCornerShape(28.dp)
            GlassContent(kind) {
            BoxWithConstraints(
                Modifier
                    .fillMaxWidth(0.88f)
                    .then(
                        if (glassActive(kind)) Modifier.glass(LocalGlass.current, folderShape, kind)
                        else Modifier.clip(folderShape).background(colors.surfaceContainer),
                    )
                    .padding(horizontal = 12.dp, vertical = 20.dp),
            ) {
                val iconSize = minOf(IconSize, maxWidth / style.columns - 10.dp)
                Column {
                    Text(
                        folder.displayName(),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(16.dp))
                    folder.apps.chunked(style.columns).forEach { row ->
                        Row(Modifier.fillMaxWidth()) {
                            row.forEach { app ->
                                val label = apps.firstOrNull { it.key == app }?.label ?: ""
                                LabeledIcon(
                                    label,
                                    folderLabel.panelTextStyle(),
                                    Modifier.weight(1f).padding(vertical = 8.dp),
                                    lines = folderLabel.lines,
                                ) { WithDot(app, iconSize) { AppIconImage(app, iconSize) } }
                            }
                            repeat(style.columns - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            }
        }
      }
    }
}

/** Faint outline of one cell of the grid, when [show]; the same look as [GridLines]. */
/** [vertical] is space above and below that the cell does not use (the dock's inner margin). */
private fun Modifier.cellLines(show: Boolean, vertical: Dp = 0.dp): Modifier = if (!show) this else drawBehind {
    val inset = 4.dp.toPx()
    val extra = vertical.toPx()
    drawRoundRect(
        Color.White.copy(alpha = 0.22f),
        topLeft = Offset(inset, inset + extra),
        size = Size(size.width - 2 * inset, size.height - 2 * inset - 2 * extra),
        cornerRadius = CornerRadius(12.dp.toPx()),
        style = Stroke(1.dp.toPx()),
    )
}

/** Faint cell outlines, shown while a setting moves the grid. */
@Composable
private fun GridLines(columns: Int, rows: Int) {
    val density = LocalDensity.current
    Canvas(Modifier.fillMaxSize()) {
        val cw = size.width / columns
        val ch = size.height / rows
        val inset = with(density) { 4.dp.toPx() }
        val radius = CornerRadius(with(density) { 12.dp.toPx() })
        for (x in 0 until columns) for (y in 0 until rows) {
            drawRoundRect(
                Color.White.copy(alpha = 0.22f),
                topLeft = Offset(x * cw + inset, y * ch + inset),
                size = Size(cw - 2 * inset, ch - 2 * inset),
                cornerRadius = radius,
                style = Stroke(with(density) { 1.dp.toPx() }),
            )
        }
    }
}

/** A widget as its provider's preview picture (live widget views belong to the homescreen). */
@Composable
private fun WidgetPreview(item: WidgetItem) {
    val model = LocalLauncherModel.current
    val context = LocalContext.current
    // The provider's preview picture; widgets without one (they describe their preview as a
    // layout) show their app icon small in the middle instead.
    val image by produceState<Pair<ImageBitmap, Boolean>?>(null, item.appWidgetId) {
        value = withContext(Dispatchers.Default) {
            val info = model.widgetInfo(item.appWidgetId) ?: return@withContext null
            val dpi = context.resources.displayMetrics.densityDpi
            val preview = runCatching { info.loadPreviewImage(context, dpi) }.getOrNull()
            val drawable = preview ?: runCatching { info.loadIcon(context, dpi) }.getOrNull() ?: return@withContext null
            val w = drawable.intrinsicWidth.takeIf { it > 0 } ?: 256
            val h = drawable.intrinsicHeight.takeIf { it > 0 } ?: 256
            drawable.toBitmap(w, h).asImageBitmap() to (preview != null)
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .padding(4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
    ) {
        image?.let { (bitmap, isPreview) ->
            val size = if (isPreview) Modifier.fillMaxSize().padding(8.dp) else Modifier.size(IconSize)
            Image(bitmap, null, size, contentScale = ContentScale.Fit)
        }
    }
}

/** The opened drawer at its search bar, with the first rows of apps: the top, or with the drawer from the bottom the bottom. */
@Composable
fun DrawerPreview(layout: Layout, modifier: Modifier = Modifier, gridLines: Boolean = false) {
    val model = LocalLauncherModel.current
    val apps by model.apps.apps.collectAsState()
    val style = layout.drawerStyle()
    val (pinned, others) = remember(apps, layout) {
        val byKey = apps.associateBy { it.key }
        val pinned = layout.drawerPinned.mapNotNull(byKey::get)
        val leftOut = buildSet {
            addAll(layout.secretApps)
            addAll(layout.drawerHidden)
            addAll(layout.drawerPinned)
            if (layout.hideHomeApps) addAll(layout.homeApps())
        }
        val collator = Collator.getInstance()
        pinned to apps.filter { it.key !in leftOut && !it.isWork }.sortedWith(compareBy(collator) { it.label })
    }
    val appearance = layout.appearance
    val glassKind = appearance.drawerGlass()
    val panel = drawerPanelColor(appearance)
    val dark = drawerDarkContent(appearance)
    val dots = rememberPreviewDots(layout, (pinned + others).map { it.key })
    // With the keyboard open the search field stands above it: move up until only its top rows show.
    ScaledScreen(modifier, bottom = appearance.drawerFromBottom, raise = if (appearance.drawerKeyboard) 170.dp else 0.dp) {
      CompositionLocalProvider(LocalIconShape provides style.iconShape, LocalDrawerLabel provides appearance.drawerLabelStyle(), LocalNotificationDots provides dots) {
      DrawerContentColors(dark) {
        val colors = MaterialTheme.colorScheme
        val glass = glassActive(glassKind)
        val searchBar = if (drawerOwnLook(appearance)) colors.onSurface.copy(alpha = 0.12f) else colors.surfaceContainerHighest
        Box(
            Modifier
                .fillMaxSize()
                .then(if (glass) Modifier.glass(LocalGlass.current, RectangleShape, glassKind).background(drawerDimColor(appearance)) else Modifier.background(panel)),
        ) {
            val fromBottom = appearance.drawerFromBottom
            val header: @Composable (Modifier) -> Unit = { modifier ->
                Row(
                    modifier.fillMaxWidth().padding(start = 12.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(searchBar)
                            .padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Search, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        if (layout.appearance.drawerKeyboard) {
                            Box(Modifier.width(2.dp).height(22.dp).background(colors.primary))
                        } else {
                            Text(stringResource(R.string.search), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                    listOf(SortSymbol, PlayStoreSymbol, Icons.Outlined.Settings).forEach {
                        Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                            Icon(it, null, tint = colors.onSurface, modifier = Modifier.size(24.dp))
                        }
                    }
                }
            }
            val rows: @Composable () -> Unit = {
                // Away from the search field: pinned apps, the line, A–Z; null is the line.
                val drawn: List<List<AppInfo>?> = buildList {
                    if (pinned.isNotEmpty()) {
                        addAll(pinned.chunked(style.columns))
                        add(null)
                    }
                    addAll(others.take(style.columns * 10).chunked(style.columns))
                }
                (if (fromBottom) drawn.asReversed() else drawn).forEach { row ->
                    // No early return here: it breaks Compose's slot table when the order changes.
                    if (row == null) {
                        DrawerDivider()
                    } else {
                        Row(Modifier.fillMaxWidth()) {
                            row.forEach { app ->
                                DrawerCell(app.label, style, Modifier.weight(1f).cellLines(gridLines)) { size -> WithDot(app.key, size) { AppIconImage(app.key, size) } }
                            }
                            repeat(style.columns - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                    Column(
                        // From the bottom the list ends at the search field and runs out at the top.
                        (if (fromBottom) Modifier.align(Alignment.BottomCenter).wrapContentHeight(Alignment.Bottom, unbounded = true) else Modifier)
                            .fillMaxWidth()
                            .padding(drawerPadding(layout)),
                    ) {
                        if (!fromBottom) header(Modifier)
                        rows()
                    }
                    if (layout.hasDrawerScrollbar()) {
                        Box(
                            Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 16.dp).width(ScrollBarWidth),
                            contentAlignment = Alignment.Center,
                        ) { ScrollBarLine(share = 1f) }
                    }
                }
                if (fromBottom) {
                    header(if (appearance.drawerKeyboard) Modifier else Modifier.windowInsetsPadding(WindowInsets.navigationBars))
                    if (appearance.drawerKeyboard) KeyboardPlaceholder(Modifier)
                }
            }
            if (!fromBottom && appearance.drawerKeyboard) KeyboardPlaceholder(Modifier.align(Alignment.BottomCenter))
        }
      }
      }
    }
}

/** Stands for the on-screen keyboard when the drawer opens with it. */
@Composable
private fun KeyboardPlaceholder(modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier
            .fillMaxWidth()
            .background(colors.surfaceContainerHighest)
            .padding(horizontal = 6.dp, vertical = 10.dp)
            .windowInsetsPadding(WindowInsets.navigationBars),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        listOf(10, 9, 9, 5).forEach { keys ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                repeat(keys) {
                    Box(
                        Modifier
                            .width(if (keys == 5) 52.dp else 32.dp)
                            .height(44.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.surfaceBright),
                    )
                }
            }
        }
    }
}
