package eu.clearlauncher.app.model

import kotlinx.serialization.Serializable

const val MIN_GRID = 3
const val MAX_GRID = 8
const val MIN_ICON_PERCENT = 50
const val MAX_ICON_PERCENT = 150

/** Form of app icons and folder previews: one for homescreen, dock and folders, one for the drawer. */
@Serializable
enum class IconShape(val label: String) {
    /** The shape the system uses (set by the device maker or in the system's styles). */
    System("System"),
    Circle("Kreis"),
    Squircle("Squircle"),
    Rounded("Abgerundet"),
    Square("Quadrat"),
    Teardrop("Tropfen"),
}

/** Size and label of icons in one area. */
@Serializable
data class IconStyle(
    /** Icon size relative to the standard size. */
    val sizePercent: Int = 100,
    val labels: Boolean = true,
) {
    fun clamped() = copy(sizePercent = sizePercent.coerceIn(MIN_ICON_PERCENT, MAX_ICON_PERCENT))
}

/** The drawer's own grid and icons, used when it does not follow the homescreen. */
@Serializable
data class DrawerStyle(
    val columns: Int = 5,
    val icons: IconStyle = IconStyle(),
    val iconShape: IconShape = IconShape.System,
)

/** Settings for how homescreen, dock and drawer look. The homescreen grid itself is [Layout.columns] × [Layout.rows]. */
@Serializable
data class Appearance(
    val iconShape: IconShape = IconShape.System,
    /** Default without labels, like Timo's Smart Launcher homescreen. */
    val home: IconStyle = IconStyle(labels = false),
    /** The dock has its own label switch. */
    val dockLabels: Boolean = false,
    val pageIndicator: Boolean = false,
    /** The drawer uses the homescreen's columns, icon size, icon shape and labels. */
    val drawerSameAsHome: Boolean = true,
    val drawer: DrawerStyle = DrawerStyle(),
    /** Opening the drawer puts the cursor into the search field and shows the keyboard. */
    val drawerKeyboard: Boolean = false,
)

/** Columns and icons the drawer actually uses. */
fun Layout.drawerStyle(): DrawerStyle =
    if (appearance.drawerSameAsHome) DrawerStyle(columns, appearance.home, appearance.iconShape) else appearance.drawer

/**
 * Changes the homescreen grid. Items keep their cell where they still fit; the others
 * (outside the new grid or now overlapping) move to the first free cells of their page,
 * then of later pages, and new pages are added when nothing is free. Widgets larger
 * than the grid shrink to fit. The dock gets one place per column: it loses empty places
 * first, and apps that still do not fit move to the homescreen.
 */
fun Layout.withGrid(columns: Int, rows: Int): Layout {
    val cols = columns.coerceIn(MIN_GRID, MAX_GRID)
    val rws = rows.coerceIn(MIN_GRID, MAX_GRID)
    if (cols == this.columns && rws == this.rows && dock.size == cols) return this

    val ordered = items.sortedWith(compareBy({ it.rect.page }, { it.rect.y }, { it.rect.x }))
        .map { it.withRect(it.rect.copy(w = it.rect.w.coerceAtMost(cols), h = it.rect.h.coerceAtMost(rws))) }
    var result = copy(columns = cols, rows = rws, items = emptyList())
    val displaced = mutableListOf<HomeItem>()
    for (item in ordered) {
        if (result.fits(item.rect)) result = result.copy(items = result.items + item) else displaced += item
    }
    for (item in displaced) {
        val r = item.rect
        var page = r.page
        var rect: CellRect? = null
        while (rect == null) {
            rect = result.firstFreeRect(page, r.w, r.h)
            if (rect == null) {
                page++
                if (page >= result.pageCount) result = result.copy(pageCount = page + 1)
            }
        }
        result = result.copy(items = result.items + item.withRect(rect))
    }
    return result.withDockSize(cols).trimPages()
}

/** Free place for a 1 × 1 item: on [page] or later, adding pages as needed. */
private fun Layout.placeFor(page: Int, w: Int, h: Int): Pair<Layout, CellRect> {
    var layout = this
    var p = page
    while (true) {
        if (p >= layout.pageCount) layout = layout.copy(pageCount = p + 1)
        layout.firstFreeRect(p, w, h)?.let { return layout to it }
        p++
    }
}

private fun Layout.withDockSize(size: Int): Layout {
    if (dock.size == size) return this
    if (dock.size < size) return copy(dock = dock + List(size - dock.size) { null })
    val slots = dock.toMutableList()
    while (slots.size > size) {
        val empty = slots.lastIndexOf(null)
        if (empty < 0) break
        slots.removeAt(empty)
    }
    var result = copy(dock = slots.take(size))
    for (app in slots.drop(size).filterNotNull()) {
        val (grown, rect) = result.placeFor(0, 1, 1)
        result = grown.copy(nextId = grown.nextId + 1, items = grown.items + AppItem(grown.nextId, rect, app))
    }
    return result
}

/**
 * Grid change while the settings are open: reflows the items of [base] (the layout when
 * the settings were opened), so trying out a smaller grid and going back restores every
 * item's place. Everything else, and items removed in the meantime, comes from this layout.
 */
fun Layout.withGridFrom(base: Layout, columns: Int, rows: Int): Layout {
    val reflowed = base.withGrid(columns, rows)
    val currentIds = items.map { it.id }.toSet()
    return copy(
        columns = reflowed.columns,
        rows = reflowed.rows,
        pageCount = reflowed.pageCount,
        dock = reflowed.dock,
        nextId = maxOf(nextId, reflowed.nextId),
        // Items moved out of the dock by the reflow are new (ids from base.nextId on).
        items = reflowed.items.filter { it.id in currentIds || it.id >= base.nextId },
    ).trimPages()
}
