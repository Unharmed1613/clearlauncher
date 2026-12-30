package eu.clearlauncher.app.model

/*
 * Pure operations on [Layout]. Every operation returns a new layout, or null when
 * the change is not possible (the caller then keeps the old layout).
 */

fun Layout.item(id: Long): HomeItem? = items.firstOrNull { it.id == id }

/** The folder in dock place [slot], if there is one. */
fun Layout.dockFolderAt(slot: Int): FolderItem? = dockFolders.firstOrNull { it.rect.x == slot }

/** A folder on the homescreen or in the dock. */
fun Layout.folder(id: Long): FolderItem? =
    (item(id) as? FolderItem) ?: dockFolders.firstOrNull { it.id == id }

fun Layout.itemsOnPage(page: Int): List<HomeItem> = items.filter { it.rect.page == page }

/** Size of whatever is being dragged from [source], or null if the source no longer exists. */
fun Layout.dragSize(source: DragSource): Pair<Int, Int>? = when (source) {
    is DragSource.Home -> item(source.itemId)?.let { it.rect.w to it.rect.h }
    is DragSource.Dock -> (dock.getOrNull(source.slot) ?: dockFolderAt(source.slot))?.let { 1 to 1 }
    else -> 1 to 1
}

fun Layout.fits(rect: CellRect, ignoreId: Long? = null): Boolean {
    if (rect.x < 0 || rect.y < 0 || rect.w < 1 || rect.h < 1) return false
    if (rect.x + rect.w > columns || rect.y + rect.h > rows) return false
    if (rect.page < 0 || rect.page > pageCount) return false
    return items.none { it.id != ignoreId && it.rect.overlaps(rect) }
}

fun Layout.firstFreeRect(page: Int, w: Int, h: Int): CellRect? {
    for (y in 0..rows - h) for (x in 0..columns - w) {
        val rect = CellRect(page, x, y, w, h)
        if (fits(rect)) return rect
    }
    return null
}

/**
 * Removes pages without items and renumbers the rest. Page 0 always stays, and so does a page
 * added with [addPage] while it is still empty; once it holds something it is an ordinary page.
 */
fun Layout.trimPages(): Layout {
    val used = items.map { it.rect.page }.toSortedSet()
    val kept = emptyPage?.takeIf { it !in used && it < pageCount }
    val keep = (0 until maxOf(pageCount, (used.maxOrNull() ?: 0) + 1))
        .filter { it == 0 || it in used || it == kept }
    val newIndex = keep.withIndex().associate { (index, page) -> page to index }
    return copy(
        pageCount = maxOf(1, keep.size),
        emptyPage = kept?.let(newIndex::getValue),
        items = items.map { it.withRect(it.rect.copy(page = newIndex.getValue(it.rect.page))) },
    )
}

/**
 * Adds an empty page right of [after] and returns it with the layout. While an added page is
 * still empty, no second one is made: the result points at the existing one.
 */
fun Layout.addPage(after: Int): Pair<Layout, Int> {
    emptyPage?.let { return this to it }
    val page = (after + 1).coerceIn(1, pageCount)
    val shifted = items.map { if (it.rect.page >= page) it.withRect(it.rect.copy(page = it.rect.page + 1)) else it }
    return copy(pageCount = pageCount + 1, emptyPage = page, items = shifted) to page
}

/**
 * Removes [page] together with everything on it (apps stay installed and in the drawer; the
 * store frees the widgets); null if it is the only page.
 */
fun Layout.removePage(page: Int): Layout? {
    if (pageCount <= 1 || page !in 0 until pageCount) return null
    val shifted = items.filter { it.rect.page != page }
        .map { if (it.rect.page > page) it.withRect(it.rect.copy(page = it.rect.page - 1)) else it }
    val empty = emptyPage?.let { if (it == page) null else if (it > page) it - 1 else it }
    return copy(pageCount = pageCount - 1, emptyPage = empty, items = shifted)
}

fun HomeItem.withRect(rect: CellRect): HomeItem = when (this) {
    is AppItem -> copy(rect = rect)
    is FolderItem -> copy(rect = rect)
    is WidgetItem -> copy(rect = rect)
    is BuiltinWidgetItem -> copy(rect = rect)
}

/** Removes [app] from a folder; a folder left with one app turns back into that app, an empty one disappears. */
internal fun Layout.removeFromFolder(folderId: Long, app: AppKey): Layout? {
    val folder = folder(folderId) ?: return null
    if (app !in folder.apps) return null
    val remaining = folder.apps - app
    if (folder.rect.page == DOCK_PAGE) {
        val slot = folder.rect.x
        val others = dockFolders.filterNot { it.id == folderId }
        return when (remaining.size) {
            0 -> copy(dockFolders = others)
            1 -> copy(dockFolders = others, dock = dock.toMutableList().also { it[slot] = remaining.single() })
            else -> copy(dockFolders = others + folder.copy(apps = remaining))
        }
    }
    val replacement: HomeItem? = when (remaining.size) {
        0 -> null
        1 -> AppItem(folder.id, folder.rect, remaining.single())
        else -> folder.copy(apps = remaining)
    }
    return copy(items = items.mapNotNull { if (it.id == folderId) replacement else it })
}

/** The layout without the dragged thing, plus the thing itself (as a home item or an app). */
private fun Layout.lift(source: DragSource): Pair<Layout, Any>? = when (source) {
    is DragSource.Drawer -> this to source.app
    is DragSource.Home -> {
        val item = item(source.itemId) ?: return null
        copy(items = items - item) to item
    }
    is DragSource.Dock -> {
        val app = dock.getOrNull(source.slot)
        val folder = dockFolderAt(source.slot)
        when {
            app != null -> copy(dock = dock.toMutableList().also { it[source.slot] = null }) to app
            folder != null -> copy(dockFolders = dockFolders - folder) to folder
            else -> return null
        }
    }
    is DragSource.Folder -> (removeFromFolder(source.folderId, source.app) ?: return null) to source.app
}

/** Applies a finished drag. Returns null when the drop is not allowed. */
fun Layout.drop(source: DragSource, target: DropTarget): Layout? {
    if (target is DropTarget.PinnedSlot) {
        val app = (source as? DragSource.Drawer)?.app ?: return null
        return if (app in drawerPinned) movePinned(app, target.index) else null
    }
    // Secret apps live only in the protected folder.
    if (source is DragSource.Drawer && source.app in secretApps) return null
    val (base, payload) = lift(source) ?: return null
    return when (target) {
        is DropTarget.PinnedSlot -> null
        DropTarget.Remove -> if (source is DragSource.Drawer) null else base.trimPages()
        is DropTarget.DockSlot -> base.dropOnDock(source, payload, target.slot)
        is DropTarget.HomeCell -> base.dropOnHome(payload, target)?.trimPages()
    }
}

/**
 * Into an empty dock place goes an app or a folder. An app on a dock app makes a folder, an
 * app on a dock folder joins it, and a folder dragged inside the dock swaps places.
 */
private fun Layout.dropOnDock(source: DragSource, payload: Any, slot: Int): Layout? {
    if (slot !in dock.indices) return null
    val app = when (payload) {
        is AppKey -> payload
        is AppItem -> payload.app
        else -> null
    }
    val occupantApp = dock[slot]
    val occupantFolder = dockFolderAt(slot)
    val newDock = dock.toMutableList()
    return when {
        occupantApp == null && occupantFolder == null -> when {
            app != null -> copy(dock = newDock.also { it[slot] = app })
            payload is FolderItem -> copy(dockFolders = dockFolders + payload.copy(rect = CellRect(DOCK_PAGE, slot, 0)))
            else -> null
        }
        app != null && occupantApp != null -> {
            if (app == occupantApp) return null
            val folder = FolderItem(nextId, CellRect(DOCK_PAGE, slot, 0), name = "", apps = listOf(occupantApp, app))
            copy(nextId = nextId + 1, dock = newDock.also { it[slot] = null }, dockFolders = dockFolders + folder)
        }
        app != null && occupantFolder != null -> {
            val updated = if (app in occupantFolder.apps) occupantFolder else occupantFolder.copy(apps = occupantFolder.apps + app)
            copy(dockFolders = dockFolders.map { if (it.id == updated.id) updated else it })
        }
        payload is FolderItem && source is DragSource.Dock -> {
            // Swap: the occupant moves to the folder's old place.
            val from = source.slot
            val moved = if (occupantApp != null) {
                copy(dock = newDock.also { it[slot] = null; it[from] = occupantApp })
            } else {
                copy(dockFolders = dockFolders.map { if (it.id == occupantFolder!!.id) it.copy(rect = CellRect(DOCK_PAGE, from, 0)) else it })
            }
            moved.copy(dockFolders = moved.dockFolders + payload.copy(rect = CellRect(DOCK_PAGE, slot, 0)))
        }
        else -> null
    }?.trimPages()
}

private fun Layout.dropOnHome(payload: Any, target: DropTarget.HomeCell): Layout? {
    val (w, h) = when (payload) {
        is HomeItem -> payload.rect.w to payload.rect.h
        else -> 1 to 1
    }
    val rect = CellRect(target.page, target.x, target.y, w, h)
    val grown = if (rect.page == pageCount) copy(pageCount = pageCount + 1) else this
    if (grown.fits(rect)) {
        val (layout, item) = when (payload) {
            is HomeItem -> grown to payload.withRect(rect)
            is AppKey -> grown.copy(nextId = nextId + 1) to AppItem(nextId, rect, payload)
            else -> return null
        }
        return layout.copy(items = layout.items + item)
    }

    // Occupied: only a single app may land on an app (new folder) or a folder (add to it).
    val app = when (payload) {
        is AppKey -> payload
        is AppItem -> payload.app
        else -> return null
    }
    val occupant = items.firstOrNull { it.rect.page == rect.page && it.rect.contains(rect.x, rect.y) }
    return when (occupant) {
        is AppItem -> {
            val folder = FolderItem(nextId, occupant.rect, name = "", apps = listOf(occupant.app, app))
            copy(nextId = nextId + 1, items = items.map { if (it.id == occupant.id) folder else it })
        }
        is FolderItem -> {
            val updated = if (app in occupant.apps) occupant else occupant.copy(apps = occupant.apps + app)
            copy(items = items.map { if (it.id == occupant.id) updated else it })
        }
        else -> null
    }
}

/** Places a new widget on [preferredPage] or the next page with room; adds a page if needed. */
fun Layout.addWidget(
    appWidgetId: Int,
    provider: String,
    userSerial: Long,
    w: Int,
    h: Int,
    preferredPage: Int,
): Layout = placeWidget(w, h, preferredPage) { id, rect -> WidgetItem(id, rect, appWidgetId, provider, userSerial) }

/** Places a new built-in widget like [addWidget]; returns the layout and the new item's id. */
fun Layout.addBuiltinWidget(kind: BuiltinKind, w: Int, h: Int, preferredPage: Int): Pair<Layout, Long> =
    placeWidget(w, h, preferredPage) { id, rect -> BuiltinWidgetItem(id, rect, kind, onGlass = kind.startsOnGlass()) } to nextId

/** Puts [app] on the first free cell of [preferredPage] or the next page with room; adds a page if needed. */
fun Layout.addAppToHome(app: AppKey, preferredPage: Int): Layout =
    placeWidget(1, 1, preferredPage.coerceIn(0, pageCount - 1)) { id, rect -> AppItem(id, rect, app) }

/**
 * Puts [apps] one after the other, in list order: from [preferredPage] on, then the following pages
 * with room, then new pages. Unlike [addAppToHome] it never goes back to pages before [preferredPage].
 */
fun Layout.addAppsToHome(apps: List<AppKey>, preferredPage: Int): Layout =
    apps.fold(this) { layout, app ->
        layout.placeWidget(1, 1, preferredPage.coerceIn(0, layout.pageCount - 1), wrap = false) { id, rect -> AppItem(id, rect, app) }
    }

/** [wrap]: after the last page, try the pages before [preferredPage] before adding a new one. */
private fun Layout.placeWidget(w: Int, h: Int, preferredPage: Int, wrap: Boolean = true, create: (Long, CellRect) -> HomeItem): Layout {
    val width = w.coerceIn(1, columns)
    val height = h.coerceIn(1, rows)
    val pages = (preferredPage until pageCount) + (if (wrap) 0 until preferredPage else IntRange.EMPTY) + pageCount
    val rect = pages.firstNotNullOf { page ->
        if (page == pageCount) CellRect(page, 0, 0, width, height) else firstFreeRect(page, width, height)
    }
    return copy(
        nextId = nextId + 1,
        pageCount = maxOf(pageCount, rect.page + 1),
        items = items + create(nextId, rect),
    )
}

/**
 * What a new user finds: clock and weather at the top of the first page, the device's default
 * apps in the [dock], a search bar right above it, [homeApps] in the row above that (missing ones
 * leave no gap, [spareApps] take their places) and clearlauncher itself ([ownApp]) pinned in the drawer. Null once done, so nothing the user removed comes back.
 */
fun Layout.firstStart(
    dock: List<AppKey?>,
    ownApp: AppKey?,
    homeApps: List<AppKey?> = emptyList(),
    spareApps: List<AppKey?> = emptyList(),
): Layout? {
    if (dockInitialized) return null
    val filled = copy(dock = dock, dockInitialized = true, drawerPinned = (drawerPinned + listOfNotNull(ownApp)).distinct())
    val withWidgets = listOf(BuiltinKind.Clock, BuiltinKind.Weather).fold(filled) { layout, kind ->
        val (w, h) = kind.defaultSize()
        val (placed, id) = layout.addBuiltinWidget(kind, w, h, preferredPage = 0)
        // The clock lies on the same panel as the weather below it.
        if (kind == BuiltinKind.Clock) placed.setBuiltinOnGlass(id, true) else placed
    }
    val rowApps = ((homeApps + spareApps).filterNotNull().distinct() - dock.filterNotNull().toSet()).take(minOf(columns, homeApps.size))
    val widgetsEnd = withWidgets.itemsOnPage(0).maxOfOrNull { it.rect.y + it.rect.h } ?: 0
    // A low grid has no room for both: then the apps stay and the search bar is left out.
    val withSearch = if (widgetsEnd + (if (rowApps.isEmpty()) 1 else 2) > rows) withWidgets else withWidgets.copy(
        items = withWidgets.items + BuiltinWidgetItem(withWidgets.nextId, CellRect(0, 0, rows - 1, columns, 1), BuiltinKind.Search, onGlass = true),
        nextId = withWidgets.nextId + 1,
    )
    val appRow = if (withSearch === withWidgets) rows - 1 else rows - 2
    val row = rowApps.mapIndexed { x, app -> AppItem(withSearch.nextId + x, CellRect(0, x, appRow), app) }
    return withSearch.copy(items = withSearch.items + row, nextId = withSearch.nextId + row.size)
}

/** The size a newly placed built-in widget starts with, in cells. */
fun BuiltinKind.defaultSize(): Pair<Int, Int> = when (this) {
    BuiltinKind.Weather -> 4 to 4
    BuiltinKind.Clock -> 4 to 2
    BuiltinKind.Agenda -> 4 to 3
    BuiltinKind.Search -> 4 to 1
    BuiltinKind.Battery, BuiltinKind.Photo -> 2 to 2
    BuiltinKind.Music -> 4 to 2
}

/** Whether a newly placed widget lies on glass; the others keep the look they always had. */
fun BuiltinKind.startsOnGlass(): Boolean = this == BuiltinKind.Battery || this == BuiltinKind.Music

/** The smallest size a built-in widget can be resized to. */
fun BuiltinKind.minSize(): Pair<Int, Int> = when (this) {
    BuiltinKind.Agenda -> 3 to 2
    BuiltinKind.Search, BuiltinKind.Music -> 2 to 1
    else -> 1 to 1
}

/** The places the weather widgets need forecasts for; clocks need none. */
fun Layout.weatherPlaces(): Set<WeatherPlace> =
    items.filterIsInstance<BuiltinWidgetItem>().filter { it.kind == BuiltinKind.Weather }.map { it.place }.toSet()

fun Layout.setBuiltinOnGlass(itemId: Long, onGlass: Boolean): Layout = copy(
    items = items.map { if (it.id == itemId && it is BuiltinWidgetItem) it.copy(onGlass = onGlass) else it },
)

fun Layout.setClockShowsAlarm(itemId: Long, show: Boolean): Layout = copy(
    items = items.map { if (it.id == itemId && it is BuiltinWidgetItem) it.copy(showAlarm = show) else it },
)

fun Layout.setWeatherPlace(itemId: Long, place: WeatherPlace): Layout = copy(
    items = items.map { if (it.id == itemId && it is BuiltinWidgetItem) it.copy(place = place) else it },
)

/** Moves/resizes an item on its page, if the new rectangle is free and inside the grid. */
fun Layout.resize(itemId: Long, rect: CellRect): Layout? {
    val item = item(itemId) ?: return null
    if (rect.page != item.rect.page || !fits(rect, ignoreId = itemId)) return null
    if (item is BuiltinWidgetItem) {
        val (minW, minH) = item.kind.minSize()
        if (rect.w < minW || rect.h < minH) return null
    }
    return copy(items = items.map { if (it.id == itemId) it.withRect(rect) else it })
}

fun Layout.removeItem(itemId: Long): Layout = copy(items = items.filterNot { it.id == itemId }).trimPages()

fun Layout.renameFolder(folderId: Long, name: String): Layout = copy(
    items = items.map { if (it.id == folderId && it is FolderItem) it.copy(name = name) else it },
    dockFolders = dockFolders.map { if (it.id == folderId) it.copy(name = name) else it },
)

/** Drops every reference to an uninstalled package of one user. */
fun Layout.removePackage(packageName: String, userSerial: Long): Layout {
    fun AppKey.matches() = this.packageName == packageName && this.userSerial == userSerial
    return removeApps({ it.matches() }) {
        it.userSerial == userSerial && it.provider.substringBefore('/') == packageName
    }.copy(
        drawerHidden = drawerHidden.filterNot { it.matches() },
        secretApps = secretApps.filterNot { it.matches() },
        appEdits = appEdits.filterNot { it.app.matches() },
    )
}

/** Removes matching apps (and widgets) from homescreen, folders, dock and pinned apps. */
internal fun Layout.removeApps(matches: (AppKey) -> Boolean, widgetMatches: (WidgetItem) -> Boolean = { false }): Layout {
    fun AppKey.matches() = matches(this)
    var result = copy(
        dock = dock.map { if (it?.matches() == true) null else it },
        drawerPinned = drawerPinned.filterNot { it.matches() },
    )
    for (folder in items.filterIsInstance<FolderItem>() + dockFolders) {
        for (app in folder.apps.filter { it.matches() }) {
            val current = result.folder(folder.id) ?: break
            result = result.removeFromFolder(current.id, app) ?: result
        }
    }
    result = result.copy(
        // Folders that shrank to one app put it into the dock above, so filter the dock again.
        dock = result.dock.map { if (it?.matches() == true) null else it },
        items = result.items.filterNot {
            (it is AppItem && it.app.matches()) ||
                (it is WidgetItem && widgetMatches(it))
        },
    )
    return result.trimPages()
}

fun Layout.pin(app: AppKey): Layout = if (app in drawerPinned) this else copy(drawerPinned = drawerPinned + app)

fun Layout.unpin(app: AppKey): Layout = copy(drawerPinned = drawerPinned - app)

/** Moves a pinned app to [index] (counted in the list without the app itself). */
fun Layout.movePinned(app: AppKey, index: Int): Layout {
    if (app !in drawerPinned) return this
    val rest = drawerPinned - app
    return copy(drawerPinned = rest.toMutableList().apply { add(index.coerceIn(0, rest.size), app) })
}

/** Apps on the homescreen (also inside its folders) and in the dock, if it is shown. */
fun Layout.homeApps(): Set<AppKey> = buildSet {
    items.forEach {
        when (it) {
            is AppItem -> add(it.app)
            is FolderItem -> addAll(it.apps)
            else -> Unit
        }
    }
    if (appearance.dock.enabled) {
        dock.filterNotNullTo(this)
        dockFolders.forEach { addAll(it.apps) }
    }
}

fun Layout.hideInDrawer(app: AppKey): Layout =
    if (app in drawerHidden) this else copy(drawerHidden = drawerHidden + app)

fun Layout.showInDrawer(app: AppKey): Layout = copy(drawerHidden = drawerHidden - app)

/** Moves an app into the protected folder: it leaves homescreen, dock, pinned and hidden apps. */
fun Layout.makeSecret(app: AppKey): Layout {
    if (app in secretApps) return this
    return removeApps({ it == app }).copy(
        drawerHidden = drawerHidden - app,
        secretApps = secretApps + app,
    )
}

fun Layout.revealSecret(app: AppKey): Layout = copy(secretApps = secretApps - app)

fun Layout.widgetIds(): Set<Int> = items.filterIsInstance<WidgetItem>().map { it.appWidgetId }.toSet()

/** Drawer back to its defaults: no pinned, hidden or secret apps, sorted A-Z. Homescreen and look stay. */
fun Layout.resetDrawer(): Layout = copy(
    drawerPinned = emptyList(),
    drawerHidden = emptyList(),
    secretApps = emptyList(),
    drawerSort = DrawerSort.Alphabetical,
)

fun Layout.appEdit(app: AppKey): AppEdit? = appEdits.firstOrNull { it.app == app }

/** Replaces the edit of [app] with [change] of it; an edit that changes nothing is dropped. */
private fun Layout.editApp(app: AppKey, change: (AppEdit) -> AppEdit): Layout {
    val edit = change(appEdit(app) ?: AppEdit(app))
    val rest = appEdits.filterNot { it.app == app }
    return copy(appEdits = if (edit == AppEdit(app)) rest else rest + edit)
}

/** Own name of [app]; blank means the app's own name. */
fun Layout.setAppLabel(app: AppKey, label: String?): Layout =
    editApp(app) { it.copy(label = label?.trim()?.takeIf { l -> l.isNotEmpty() }) }

fun Layout.setAppIcon(app: AppKey, icon: CustomIcon?): Layout = editApp(app) { it.copy(icon = icon) }

/** Background behind the normal icon of [app]; null follows the setting for all apps. */
fun Layout.setAppBackground(app: AppKey, background: IconBackground?): Layout = editApp(app) { it.copy(background = background) }

fun Layout.resetAppEdit(app: AppKey): Layout = copy(appEdits = appEdits.filterNot { it.app == app })

/**
 * Apps from [apps] for the free cells in the lowest [rows] rows of the first page, so the dock's
 * preview has icons to compare with. Hidden, private and already visible apps are left out.
 */
fun Layout.previewFill(apps: List<AppKey>, rows: Int): List<Pair<CellRect, AppKey>> {
    val leftOut = homeApps() + dock.filterNotNull() + drawerHidden + secretApps
    val taken = itemsOnPage(0).map { it.rect }
    val free = (maxOf(0, this.rows - rows) until this.rows)
        .flatMap { y -> (0 until columns).map { x -> CellRect(0, x, y) } }
        .filter { cell -> taken.none(cell::overlaps) }
    return free.zip(apps.filter { it !in leftOut })
}
