package eu.clearlauncher.app.ui

import androidx.compose.ui.res.stringResource
import eu.clearlauncher.app.R
import eu.clearlauncher.app.model.Appearance
import eu.clearlauncher.app.model.coerced
import eu.clearlauncher.app.model.GlassKind
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import android.os.Build
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.MenuDefaults
import androidx.compose.runtime.SideEffect
import eu.clearlauncher.app.model.DrawerColor
import eu.clearlauncher.app.model.PanelColor
import eu.clearlauncher.app.model.drawerGlass
import eu.clearlauncher.app.model.drawerPaint
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Constraints
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.toArgb
import eu.clearlauncher.app.data.AppInfo
import eu.clearlauncher.app.data.darken
import eu.clearlauncher.app.data.darkContentOn
import eu.clearlauncher.app.model.AppKey
import eu.clearlauncher.app.model.DragSource
import eu.clearlauncher.app.model.DrawerSort
import eu.clearlauncher.app.model.DrawerStyle
import eu.clearlauncher.app.model.drawerStyle
import eu.clearlauncher.app.model.drawerLabelStyle
import eu.clearlauncher.app.model.DefaultAppearance
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onInterceptKeyBeforeSoftKeyboard
import androidx.compose.ui.input.key.type
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import eu.clearlauncher.app.model.DropTarget
import eu.clearlauncher.app.model.homeApps
import eu.clearlauncher.app.model.sortForDrawer
import java.text.Collator
import eu.clearlauncher.app.data.matchesQuery
import eu.clearlauncher.app.data.searchable
import eu.clearlauncher.app.data.MIN_SEARCH_CHARS
import eu.clearlauncher.app.data.matchShortcuts
import eu.clearlauncher.app.model.EnterAction
import eu.clearlauncher.app.model.ResultGroup
import eu.clearlauncher.app.model.enterAction
import eu.clearlauncher.app.model.playStoreQuery
import eu.clearlauncher.app.model.resultGroups
import eu.clearlauncher.app.text.calculate
import eu.clearlauncher.app.text.formatResult
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.PointerInputChange
import eu.clearlauncher.app.model.DrawerSection
import eu.clearlauncher.app.model.drawerSections
import eu.clearlauncher.app.model.hasDrawerScrollbar
import eu.clearlauncher.app.model.pinnedCell
import eu.clearlauncher.app.model.pinnedRows
import eu.clearlauncher.app.model.scrollIndex
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch


@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppDrawer(ui: LauncherUiState, drag: DragController, actions: LauncherActions, heightPx: Float) {
    // The drawer stays composed even when closed (moved off-screen), so opening it
    // costs no composition. drawer.progress is only read in graphicsLayer and effects:
    // reading it here would recompose the whole grid on every animation frame.
    val drawer = ui.drawer

    val model = LocalLauncherModel.current
    val apps by model.apps.apps.collectAsState()
    val layout by model.store.layout.collectAsState()
    val query = ui.drawerQuery
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val gridState = rememberLazyGridState()
    var gridOrigin by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(ui.drawerSortRequest) {
        if (ui.drawerSortRequest) {
            // To the top first, so the dropdown opens under a fully visible header.
            gridState.animateScrollToItem(0)
            ui.drawerSortOpen = true
            ui.drawerSortRequest = false
        }
    }
    val searchFocus = remember { FocusRequester() }
    val style = layout.drawerStyle()
    val keyboardOnOpen = layout.appearance.drawerKeyboard

    LaunchedEffect(drawer) {
        // Not while an app from the drawer is dragged: scrolling the list or clearing the search
        // would drop the dragged cell, whose position the drag still reads (it flew off the top).
        snapshotFlow { drawer.progress == 0f && !ui.dragging }.distinctUntilChanged().filter { it }.collect {
            ui.drawerSearch.clearText()
            ui.drawerKeyboardOnce = false
            ui.drawerSortRequest = false
            ui.drawerSortOpen = false
            focus.clearFocus()
            ui.lockSecret()
            gridState.scrollToItem(0)
        }
    }

    // Setting "Tastatur sofort öffnen" or the search widget: once the drawer is fully open, go to the search field.
    LaunchedEffect(drawer, keyboardOnOpen) {
        snapshotFlow { drawer.progress == 1f }.distinctUntilChanged().filter { it }.collect {
            if (!keyboardOnOpen && !ui.drawerKeyboardOnce) return@collect
            ui.drawerKeyboardOnce = false
            runCatching { searchFocus.requestFocus() }
            keyboard?.show()
        }
    }

    // Back while the keyboard is up: the keyboard takes Back before the app, so the first Back
    // would only hide it and leave the drawer open. Since Android 13, Back reaches neither the
    // search field nor BackHandler as a key; a callback above the keyboard's closes both at once.
    val drawerOpen by remember { derivedStateOf { drawer.progress > 0f } }
    val imeVisible = WindowInsets.isImeVisible
    val view = LocalView.current
    val context = LocalContext.current
    DisposableEffect(drawerOpen && imeVisible) {
        val backDispatcher = if (drawerOpen && imeVisible && Build.VERSION.SDK_INT >= 33) {
            view.findOnBackInvokedDispatcher()
        } else null
        val callback = backDispatcher?.let {
            OnBackInvokedCallback {
                keyboard?.hide()
                focus.clearFocus()
                drawer.close()
            }.also { cb -> it.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_OVERLAY, cb) }
        }
        onDispose { if (callback != null) backDispatcher?.unregisterOnBackInvokedCallback(callback) }
    }

    val usage by model.apps.usage.collectAsState()
    val usageAccess by model.apps.usageAccess.collectAsState()
    val sort = layout.drawerSort
    val colourKeys by model.apps.colourKeys.collectAsState()
    val iconVersion by model.apps.iconVersion.collectAsState()
    if (sort == DrawerSort.Colour) {
        LaunchedEffect(apps, style.iconShape, iconVersion) { model.apps.loadColourKeys(apps, style.iconShape) }
    }
    val sorted = remember(apps, sort, usage, colourKeys) {
        sortForDrawer(
            apps, sort, { it.label }, { it.installedAt }, { usage[it.key.packageName] ?: 0L }, Collator.getInstance(),
            colour = { colourKeys[it.key] ?: Float.MAX_VALUE },
        )
    }
    val needsUsageAccess = sort == DrawerSort.MostUsed && !usageAccess && query.isBlank()

    // Secret apps appear only in the protected folder, never in the list or the search.
    val secretKeys = remember(layout.secretApps) { layout.secretApps.toHashSet() }
    // Apps left out of the list (not of the search): hidden ones and, if enabled, those on the homescreen.
    val leftOut = remember(layout) {
        buildSet {
            addAll(layout.drawerHidden)
            if (layout.hideHomeApps) addAll(layout.homeApps())
        }
    }
    val secret = remember(apps, layout.secretApps) {
        val byKey = apps.associateBy { it.key }
        layout.secretApps.mapNotNull(byKey::get).sortedWith(compareBy(Collator.getInstance()) { it.label })
    }

    val filtered = remember(sorted, query, secretKeys, leftOut) {
        if (query.isBlank()) sorted.filter { it.key !in secretKeys && it.key !in leftOut } else {
            val q = query.trim().searchable()
            apps.filter { it.key !in secretKeys && matchesQuery(it.label, it.originalLabel, q) }
                .sortedBy { if (it.label.searchable().startsWith(q)) 0 else 1 }
        }
    }
    // Pinned apps sit above the A-Z list and only there; a search shows every match.
    val pinned = remember(apps, layout.drawerPinned, query) {
        if (query.isNotBlank()) emptyList() else {
            val byKey = apps.associateBy { it.key }
            layout.drawerPinned.mapNotNull(byKey::get)
        }
    }
    val pinnedKeys = remember(pinned) { pinned.mapTo(HashSet()) { it.key } }
    // Beyond apps the search calculates and finds shortcuts and, if the user wants it, contacts.
    val locale = LocalConfiguration.current.locales[0]
    val calculation = remember(query) { calculate(query) }
    val hits by produceState(SearchHits(), query, apps, secretKeys, layout.searchContacts) {
        value = if (query.trim().length < MIN_SEARCH_CHARS) SearchHits(query) else {
            val shortcuts = withContext(Dispatchers.Default) {
                val all = model.apps.allShortcuts().toMap()
                matchShortcuts(all.keys.toList(), query, secretKeys).map { it to all.getValue(it) }
            }
            SearchHits(query, shortcuts, if (layout.searchContacts) model.contacts.find(query) else emptyList())
        }
    }
    // Without a search the apps are the only group. Always exactly one list decides what is shown:
    // asking for the text again below could add the apps twice, which crashes the grid.
    val groups = if (query.isBlank()) listOf(ResultGroup.Apps) else {
        resultGroups(calculation != null, filtered.isNotEmpty(), hits.shortcuts.isNotEmpty(), hits.contacts.isNotEmpty())
    }
    val hasPlayStore = remember { model.apps.hasPlayStore() }
    val storeQuery = remember(query, hasPlayStore) { playStoreQuery(query, hasPlayStore) }
    // The list keeps its place by the row on top, so a better hit would appear out of sight.
    LaunchedEffect(query) { gridState.scrollToItem(0) }
    val personal = filtered.filter { !it.isWork && it.key !in pinnedKeys }
    val work = filtered.filter { it.isWork && it.key !in pinnedKeys }

    val fromBottom = layout.appearance.drawerFromBottom
    val nested = remember(heightPx, fromBottom) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && drawer.progress < 1f) {
                    drawer.dragBy(-available.y / heightPx)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (!fromBottom && source == NestedScrollSource.UserInput && available.y > 0f) {
                    focus.clearFocus()
                    drawer.dragBy(-available.y / heightPx)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (drawer.progress < 1f) {
                    drawer.settle(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    // Background: glass (fixed to the screen, so it lies under the drawer as it slides up) or a colour.
    val appearance = layout.appearance
    val glassKind = appearance.drawerGlass()
    val glass = glassActive(glassKind)
    val panelColor = drawerPanelColor(appearance)
    val darkContent = drawerDarkContent(appearance)
    SideEffect { ui.drawerDarkContent = darkContent }
    if (glass) {
        GlassBackdrop(
            glassKind,
            top = { (1f - drawer.progress) * heightPx },
            alpha = { (drawer.progress * 2.5f).coerceAtMost(1f) },
            modifier = Modifier.fillMaxSize(),
        )
    }

    CompositionLocalProvider(LocalIconShape provides style.iconShape, LocalDrawerLabel provides appearance.drawerLabelStyle()) {
    DrawerContentColors(darkContent) {
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val progress = drawer.progress
                translationY = (1f - progress) * heightPx
                alpha = (progress * 2.5f).coerceAtMost(1f)
            }
            .background(if (glass) drawerDimColor(appearance) else panelColor),
    ) {
        // The search field with the buttons next to it: the first item of the list (scrolls with it),
        // or with the drawer from the bottom fixed below the list, where a swipe down on it closes.
        val header: @Composable (Modifier) -> Unit = { modifier ->
            Row(
                modifier.fillMaxWidth().padding(start = 12.dp, top = DrawerHeaderPadding, bottom = DrawerHeaderPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    SearchField(
                        focus = searchFocus,
                        state = ui.drawerSearch,
                        // Android 12: Back still comes as a key, before the keyboard.
                        onBack = {
                            keyboard?.hide()
                            focus.clearFocus()
                            drawer.close()
                        },
                        onGo = {
                            when (val action = enterAction(ui.drawerQuery, filtered.firstOrNull()?.key)) {
                                is EnterAction.Copy -> context.copyResult(action.value, locale)
                                is EnterAction.Launch -> {
                                    keyboard?.hide()
                                    model.apps.launch(action.app, null)
                                }
                                EnterAction.Nothing -> {}
                            }
                        },
                    )
                }
                Spacer(Modifier.width(4.dp))
                SortButton(sort, ui) { choice -> model.store.update { it.copy(drawerSort = choice) } }
                if (hasPlayStore) HeaderButton(PlayStoreSymbol, "Play Store") { model.apps.openPlayStore() }
                HeaderButton(Icons.Outlined.Settings, stringResource(R.string.settings)) { model.apps.openSystemSettings() }
            }
        }
        val sections = drawerSections(
            hasPinned = pinned.isNotEmpty(),
            usageHint = needsUsageAccess,
            hasWork = work.isNotEmpty(),
            hasSecret = query.isBlank() && secret.isNotEmpty(),
            fromBottom = fromBottom,
        )
        // A heading above its group, also where the list is laid out in reverse.
        fun LazyGridScope.titled(key: String, title: Int, rows: LazyGridScope.() -> Unit) {
            if (fromBottom) rows()
            item(span = { GridItemSpan(maxLineSpan) }, key = key) { GroupTitle(stringResource(title)) }
            if (!fromBottom) rows()
        }
        fun LazyGridScope.appSections() {
            for (section in sections) when (section) {
                DrawerSection.Pinned ->
                    item(span = { GridItemSpan(maxLineSpan) }, key = "pinned") { PinnedSection(pinned, ui, drag, style, fromBottom) }
                DrawerSection.UsageHint ->
                    item(span = { GridItemSpan(maxLineSpan) }, key = "usage-access") {
                        UsageAccessHint { model.apps.openUsageAccessSettings() }
                    }
                DrawerSection.Personal ->
                    items(personal, key = { it.key.toString() }) { app -> DrawerApp(app, ui, drag, style, showDot = query.isBlank()) }
                DrawerSection.WorkHeader ->
                    item(span = { GridItemSpan(maxLineSpan) }, key = "work-header") {
                        Text(
                            stringResource(R.string.work),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 12.dp, top = 24.dp, bottom = 8.dp),
                        )
                    }
                DrawerSection.Work ->
                    items(work, key = { it.key.toString() }) { app -> DrawerApp(app, ui, drag, style, showDot = query.isBlank()) }
                DrawerSection.SecretDivider ->
                    item(span = { GridItemSpan(maxLineSpan) }, key = "secret-divider") { DrawerDivider() }
                DrawerSection.Secret ->
                    item(key = "secret") {
                        val lockTitle = stringResource(R.string.private_apps)
                        SecretFolderTile(style) {
                            if (ui.secretUnlocked) ui.secretOpen = true
                            else actions.authenticate(lockTitle) {
                                ui.secretUnlocked = true
                                ui.secretOpen = true
                            }
                        }
                    }
            }
        }
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .then(if (fromBottom) Modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)) else Modifier),
        ) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(style.columns),
                state = gridState,
                reverseLayout = fromBottom,
                contentPadding = drawerPadding(layout),
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { gridOrigin = it.positionInWindow() }
                    .pointerInput(gridState) {
                        // Apps, tiles and the search field consume their own touches. What is left
                        // is free space: not the header, which holds the search field and buttons.
                        detectTapGestures(onLongPress = { pos ->
                            val header = gridState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "header" }
                            val onHeader = header != null && pos.y < header.offset.y + header.size.height
                            if (!onHeader && drawer.progress >= 1f) {
                                val at = gridOrigin + pos
                                ui.menu = MenuRequest(Rect(at, at), MenuKind.Drawer)
                            }
                        })
                    }
                    .nestedScroll(nested),
            ) {
                // Header scrolls with the list. Pulling down at the top of the list
                // closes the drawer through the nested scroll connection above.
                if (!fromBottom) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "header") { header(Modifier) }
                }
                // Always next to the search field, so it stays in place while the hits change.
                if (storeQuery != null) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "play-store") {
                        PlayStoreSearchButton(searchBarColor()) {
                            keyboard?.hide()
                            model.apps.searchPlayStore(storeQuery)
                        }
                    }
                }
                for (group in groups) when (group) {
                    ResultGroup.Calculation ->
                        item(span = { GridItemSpan(maxLineSpan) }, key = "calculation") {
                            calculation?.let { CalculationRow(formatResult(it, locale)) { context.copyResult(it, locale) } }
                        }
                    ResultGroup.Apps -> appSections()
                    ResultGroup.Shortcuts -> {
                        titled("shortcuts-header", R.string.shortcuts) {
                            items(hits.shortcuts, span = { GridItemSpan(maxLineSpan) }, key = { (entry, _) -> "shortcut ${entry.app} ${entry.id}" }) { (entry, shortcut) ->
                                ShortcutHitRow(entry, entry.shownLabel(query), shortcut) {
                                    keyboard?.hide()
                                    model.apps.startShortcut(shortcut, null)
                                }
                            }
                        }
                    }
                    ResultGroup.Contacts -> {
                        titled("contacts-header", R.string.contacts) {
                            items(hits.contacts, span = { GridItemSpan(maxLineSpan) }, key = { "contact ${it.lookupUri}" }) { hit ->
                                fun start(intent: android.content.Intent?) {
                                    keyboard?.hide()
                                    context.startOutside(intent)
                                }
                                ContactRow(hit, { start(hit.openIntent()) }, { start(hit.dialIntent()) }, { start(hit.messageIntent()) })
                            }
                        }
                    }
                }
                // Only once the search for exactly this text is through.
                if (groups.isEmpty() && hits.query == query) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "no-results") { NoResults() }
                }
                if (!fromBottom) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "bottom") {
                        // Room for the keyboard too: without it the last hits could not be scrolled clear of it.
                        Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars.union(WindowInsets.ime)))
                    }
                }
            }
            if (layout.hasDrawerScrollbar() && query.isBlank()) {
                val letters = remember(personal, locale) { scrollIndex(personal.map { it.label }, locale) }
                // Grid items before the first personal app: the header (drawer from the top) and
                // the single-item sections above the list.
                val before = (if (fromBottom) 0 else 1) +
                    sections.takeWhile { it != DrawerSection.Personal }.size
                val scope = rememberCoroutineScope()
                AlphabetScrollBar(
                    letters,
                    reversed = fromBottom,
                    onLetter = { letter -> scope.launch { gridState.scrollToItem(before + letter.firstIndex) } },
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
            }
            }
            if (fromBottom) {
                // Swiping down on the search field closes the drawer; the list itself only scrolls.
                header(
                    Modifier.pointerInput(heightPx) {
                        // The header moves with the drawer, so local positions shift under the finger:
                        // follow the finger on the screen instead (local y plus the drawer's offset).
                        val tracker = VelocityTracker()
                        var lastScreenY = 0f
                        fun screenY(change: PointerInputChange) = change.position.y + (1f - drawer.progress) * heightPx
                        detectVerticalDragGestures(
                            onDragStart = { start ->
                                tracker.resetTracking()
                                lastScreenY = start.y + (1f - drawer.progress) * heightPx
                                keyboard?.hide()
                                focus.clearFocus()
                            },
                            onVerticalDrag = { change, _ ->
                                val y = screenY(change)
                                tracker.addPosition(change.uptimeMillis, Offset(0f, y))
                                change.consume()
                                drawer.dragBy(-(y - lastScreenY) / heightPx)
                                lastScreenY = y
                            },
                            onDragEnd = { drawer.settle(tracker.calculateVelocity().y) },
                            onDragCancel = { drawer.settle(0f) },
                        )
                    },
                )
            }
        }
        if (ui.secretOpen && ui.secretUnlocked) SecretFolderOverlay(secret, ui, style)
    }
    }
    }
}

/**
 * Space around the drawer's list. The A–Z bar gets its own strip at the end edge, so its letters
 * never lie on app names; also during a search, so nothing moves sideways while typing.
 */
internal fun drawerPadding(layout: eu.clearlauncher.app.model.Layout): PaddingValues {
    val margins = layout.appearance.drawerMargins.coerced()
    val side = margins.horizontal.dp
    return PaddingValues(
        start = side,
        end = if (layout.hasDrawerScrollbar()) maxOf(side, ScrollBarWidth) else side,
        top = margins.vertical.dp,
        bottom = margins.vertical.dp,
    )
}

/** The drawer's colour when it is not glass. */
@Composable
internal fun drawerPanelColor(appearance: Appearance): Color {
    val paint = appearance.drawerPaint(glassActive(appearance.drawerGlass())) ?: return Color.Transparent
    return when (paint.color) {
        // Like the Pixel Launcher's all-apps background (allAppsScrimColor = surfaceDim).
        DrawerColor.Auto -> MaterialTheme.colorScheme.surfaceDim.copy(alpha = paint.opacity.coerceIn(0, 100) / 100f)
        DrawerColor.Wallpaper -> PanelColor.Wallpaper.color(paint.opacity)
        DrawerColor.Light -> PanelColor.Light.color(paint.opacity)
        DrawerColor.Dark -> PanelColor.Dark.color(paint.opacity)
    }
}

/** The black film over the drawer's glass. */
internal fun drawerDimColor(appearance: Appearance): Color = Color.Black.copy(alpha = appearance.drawerDim.coerceIn(0, 100) / 100f)

/** Whether the drawer's text is dark, light, or (null) the theme's: after what is actually painted. */
@Composable
internal fun drawerDarkContent(appearance: Appearance): Boolean? {
    val paint = appearance.drawerPaint(glassActive(appearance.drawerGlass()))
        ?: return LocalGlass.current?.let { env ->
            // After what is painted: the drawer's film lies over tint and wallpaper alike.
            env.image?.let { darkContentOn(darken(env.tint.toArgb(), appearance.drawerDim), env.tint.alpha, darken(it.average, appearance.drawerDim)) }
        }
    return when (paint.color) {
        DrawerColor.Light -> true
        DrawerColor.Dark -> false
        else -> null
    }
}

/** Whether the drawer has its own look (glass or an own colour), so the search bar is a faint film. */
@Composable
internal fun drawerOwnLook(appearance: Appearance): Boolean =
    appearance.drawerPaint(glassActive(appearance.drawerGlass()))?.color != DrawerColor.Auto

/** Dark or light text when the drawer's background is not the theme's, otherwise the theme's. */
@Composable
internal fun DrawerContentColors(dark: Boolean?, content: @Composable () -> Unit) {
    if (dark == null) content() else OnPanel(dark, content)
}

/**
 * Thin line between the drawer's sections. Made from the text colour, so like the text it is
 * dark on a light background and light on a dark one; the theme's outline knows nothing of the glass.
 */
@Composable
internal fun DrawerDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

/** Round icon button, as tall as the search field. */
@Composable
private fun HeaderButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(52.dp).clip(CircleShape).clickable(onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun SortButton(current: DrawerSort, ui: LauncherUiState, onChoose: (DrawerSort) -> Unit) {
    var open by ui::drawerSortOpen
    Box {
        HeaderButton(SortSymbol, stringResource(R.string.sort)) { open = true }
        val kind = LocalLauncherModel.current.store.layout.collectAsState().value.appearance.glass.kind
        val glass = glassActive(kind)
        val shape = RoundedCornerShape(16.dp)
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            shape = if (glass) shape else MenuDefaults.shape,
            containerColor = if (glass) Color.Transparent else PixelRole.Menu.color(),
            shadowElevation = if (glass) 0.dp else MenuDefaults.ShadowElevation,
            modifier = Modifier.glass(LocalGlass.current, shape, kind),
        ) {
          GlassContent(kind) {
            DrawerSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(stringResource(option.label)) },
                    trailingIcon = { if (option == current) Icon(Icons.Outlined.Check, null) },
                    onClick = {
                        open = false
                        onChoose(option)
                    },
                )
            }
          }
        }
    }
}

@Composable
private fun UsageAccessHint(onAllow: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surfaceContainerHighest)
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.usage_access_needed),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurface,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onAllow) { Text(stringResource(R.string.allow)) }
    }
}

/**
 * Pinned apps in rows as wide as the drawer grid. While a pinned app is dragged inside this
 * section the others make room at the drop position. Children keep their composition
 * when they move, so the dragged app's gesture is never interrupted. With the drawer from the
 * bottom the first row is the lowest, and the line to the A–Z list lies above.
 */
@Composable
private fun PinnedSection(pinned: List<AppInfo>, ui: LauncherUiState, drag: DragController, style: DrawerStyle, fromBottom: Boolean) {
    val columns = style.columns
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val dragged = (ui.dragSource as? DragSource.Drawer)?.app?.takeIf { ui.reorderingPinned }
    val dropIndex by remember(drag) {
        derivedStateOf { ((drag.target() as? UiTarget.Drop)?.target as? DropTarget.PinnedSlot)?.index }
    }
    val order: List<AppKey> = pinned.map { it.key }.let { keys ->
        val index = dropIndex
        if (dragged == null || index == null || dragged !in keys) keys
        else (keys - dragged).toMutableList().apply { add(index.coerceIn(0, size), dragged) }
    }

    Column(Modifier.fillMaxWidth()) {
        if (fromBottom) DrawerDivider()
        Layout(
            content = {
                pinned.forEach { app ->
                    key(app.key) { DrawerApp(app, ui, drag, style, showDot = true, Modifier.alpha(if (app.key == dragged) 0f else 1f)) }
                }
            },
            modifier = Modifier.fillMaxWidth().onGloballyPositioned {
                ui.pinnedBounds = it.boundsInWindow()
                ui.pinnedRtl = rtl
            },
        ) { measurables, constraints ->
            val cellWidth = constraints.maxWidth / columns
            val placeables = measurables.map { it.measure(Constraints.fixedWidth(cellWidth)) }
            val rowHeight = placeables.maxOfOrNull { it.height } ?: 0
            val rows = pinnedRows(columns, placeables.size)
            layout(constraints.maxWidth, rowHeight * rows) {
                placeables.forEachIndexed { i, placeable ->
                    val slot = order.indexOf(pinned[i].key).coerceAtLeast(0)
                    val cell = pinnedCell(slot, columns, placeables.size, fromBottom)
                    placeable.placeRelative(cell.column * cellWidth, cell.row * rowHeight)
                }
            }
        }
        if (!fromBottom) DrawerDivider()
    }
}

@Composable
private fun DrawerApp(
    app: AppInfo,
    ui: LauncherUiState,
    drag: DragController,
    style: DrawerStyle,
    /** Search results show no dots. */
    showDot: Boolean,
    modifier: Modifier = Modifier,
) {
    DrawerCell(app.label, style, modifier.itemGestures(app.key, appCallbacks(app.key, DragSource.Drawer(app.key), ui, drag))) { size ->
        WithDot(app.key.takeIf { showDot }, size) { AppIconImage(app.key, size) }
    }
}

/** Label details of the drawer being drawn ([drawerLabelStyle]). */
val LocalDrawerLabel = staticCompositionLocalOf { DefaultAppearance.drawerLabel }

/** One cell of the drawer grid, also used by the settings preview. */
@Composable
fun DrawerCell(label: String, style: DrawerStyle, modifier: Modifier = Modifier, icon: @Composable (Dp) -> Unit) {
    val width = LocalConfiguration.current.screenWidthDp.dp
    val labelStyle = LocalDrawerLabel.current
    val size = fittedIconSize(style.icons, (width - 16.dp) / style.columns, label = labelStyle, fontScale = LocalDensity.current.fontScale)
    LabeledIcon(
        label = label,
        labelStyle = labelStyle.panelTextStyle(),
        showLabel = style.icons.labels,
        lines = labelStyle.clamped().lines,
        modifier = modifier.padding(vertical = 10.dp),
    ) { icon(size) }
}

/** The search bar: a little lighter than the drawer; on glass or an own colour a faint film of the text colour. */
@Composable
private fun searchBarColor(): Color {
    val colors = MaterialTheme.colorScheme
    val layout by LocalLauncherModel.current.store.layout.collectAsState()
    return if (drawerOwnLook(layout.appearance)) colors.onSurface.copy(alpha = 0.12f) else colors.surfaceContainerHighest
}

private val DrawerHeaderPadding = 12.dp
private val SearchFieldHeight = 52.dp

/** Height of the row with the search field, fixed at the bottom with the drawer from the bottom. */
internal val DrawerHeaderHeight = SearchFieldHeight + DrawerHeaderPadding * 2

@Composable
private fun SearchField(
    focus: FocusRequester,
    state: TextFieldState,
    onBack: () -> Unit,
    onGo: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    BasicTextField(
        state = state,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
        onKeyboardAction = { onGo() },
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focus)
            .onInterceptKeyBeforeSoftKeyboard { event ->
                if (event.key != Key.Back) return@onInterceptKeyBeforeSoftKeyboard false
                if (event.type == KeyEventType.KeyUp) onBack()
                true
            },
        decorator = { inner ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(SearchFieldHeight)
                    .clip(RoundedCornerShape(26.dp))
                    .background(searchBarColor())
                    .padding(start = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Search, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f)) {
                    if (state.text.isEmpty()) {
                        Text(
                            stringResource(R.string.search),
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    inner()
                }
                // Empties the field; the keyboard stays as it is.
                if (state.text.isEmpty()) {
                    Spacer(Modifier.width(18.dp))
                } else {
                    HeaderButton(Icons.Outlined.Close, stringResource(R.string.search_clear)) { state.clearText() }
                }
            }
        },
    )
}
