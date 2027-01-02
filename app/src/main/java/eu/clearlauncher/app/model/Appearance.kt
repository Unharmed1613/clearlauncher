package eu.clearlauncher.app.model

import androidx.annotation.StringRes
import eu.clearlauncher.app.R
import kotlinx.serialization.Serializable

const val MIN_GRID = 3
const val MAX_GRID = 8
const val MIN_ICON_PERCENT = 50
const val MAX_ICON_PERCENT = 150

/**
 * Default icon size on the homescreen (and so in the dock, which follows it) and in the
 * drawer: 110 %, a little larger than the 100 % everywhere else. Without labels and with tall
 * rows, smaller icons look lost on the wallpaper.
 */
const val DEFAULT_HOME_ICON_PERCENT = 110

/** Default form of all icons, so they look the same on every device. */
val DEFAULT_ICON_SHAPE = IconShape.Squircle

/** Form of app icons and folder previews: one for homescreen, dock and folders, one for the drawer. */
@Serializable
enum class IconShape(@param:StringRes val label: Int) {
    /** The shape the system uses (set by the device maker or in the system's styles). */
    System(R.string.system),
    Circle(R.string.shape_circle),
    Squircle(R.string.shape_squircle),
    Rounded(R.string.shape_rounded),
    Square(R.string.shape_square),
    Teardrop(R.string.shape_teardrop),
}

/** What lies behind the logo of apps that keep their own icon (no icon pack, no own picture). */
@Serializable
enum class IconBackground(@param:StringRes val label: Int) {
    /** The background each app brings along. */
    App(R.string.like_app),
    White(R.string.white),
    Black(R.string.black),
    /** A light tone of the wallpaper's main colour. */
    Wallpaper(R.string.color_wallpaper),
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

const val MIN_LABEL_SP = 10
const val MAX_LABEL_SP = 18

/** Colour of icon labels. */
@Serializable
enum class LabelColor(@param:StringRes val label: Int) {
    /** Dark or light after the background of the area, decided once for the whole area. */
    Auto(R.string.automatic),
    Light(R.string.light),
    Dark(R.string.dark);

    /** Whether the text is dark; [autoDark] is what [Auto] found for the area. */
    fun dark(autoDark: Boolean): Boolean = when (this) {
        Auto -> autoDark
        Light -> false
        Dark -> true
    }
}

/** How icon labels look in one area. The defaults are the labels as they always were. */
@Serializable
data class LabelStyle(
    val sizeSp: Int = 12,
    /** One or two lines. */
    val lines: Int = 1,
    val shadow: Boolean = true,
    val color: LabelColor = LabelColor.Auto,
) {
    /** Within the sizes and lines the settings offer, whatever a file says. */
    fun clamped() = copy(sizeSp = sizeSp.coerceIn(MIN_LABEL_SP, MAX_LABEL_SP), lines = lines.coerceIn(1, 2))
}

/** The drawer's own grid and icons, used when it does not follow the homescreen. */
@Serializable
data class DrawerStyle(
    val columns: Int = 5,
    val icons: IconStyle = IconStyle(),
    val iconShape: IconShape = DEFAULT_ICON_SHAPE,
)

/** Colour of a panel behind icons (dock background, folder tile). */
@Serializable
enum class PanelColor(@param:StringRes val label: Int) {
    /** The wallpaper's main colour, darkened or lightened with the system. */
    Wallpaper(R.string.color_wallpaper),
    Light(R.string.light),
    Dark(R.string.dark),
}

const val MIN_PANEL_RADIUS = 0
const val MAX_PANEL_RADIUS = 32
const val DEFAULT_PANEL_RADIUS = 24

/** The dock: shown or not, number of places, icon size and background. */
@Serializable
data class DockStyle(
    val enabled: Boolean = true,
    /** One place per column of the grid; otherwise [places]. */
    val followGrid: Boolean = true,
    val places: Int = GRID_COLUMNS,
    /** Icon size in percent, or null for the homescreen's. */
    val iconPercent: Int? = null,
    /** Glass while glass is on ([GlassStyle]), otherwise [backgroundColor]. */
    val background: Boolean = true,
    val backgroundColor: PanelColor = PanelColor.Wallpaper,
    /** Opacity of the background in percent. */
    val backgroundOpacity: Int = 20,
    /** The dock's own radius from before all panels shared one; only [Appearance.panelRadius] reads it. */
    val cornerRadius: Int = DEFAULT_PANEL_RADIUS,
)

/** How a closed folder shows its apps. */
@Serializable
enum class FolderPreview(@param:StringRes val label: Int) { Grid(R.string.preview_grid), Stack(R.string.preview_stack), Line(R.string.preview_line) }

const val MIN_FOLDER_COLUMNS = 3
const val MAX_FOLDER_COLUMNS = 6

/** Folder icons and opened folders, on homescreen and dock. */
@Serializable
data class FolderStyle(
    val preview: FolderPreview = FolderPreview.Grid,
    val color: PanelColor = PanelColor.Wallpaper,
    /** Opacity of the tile behind the mini icons in percent; 0 = no tile. */
    val opacity: Int = 92,
    /** Columns of the opened folder. */
    val columns: Int = 4,
)

/** How panels lie over the wallpaper. */
@Serializable
enum class GlassKind(@param:StringRes val label: Int) {
    Off(R.string.off),
    /** The wallpaper blurred and tinted. */
    Frosted(R.string.glass_frosted),
    /** Blurred, bent like a lens at the edge, with a bright rim. Android 13 and later. */
    Liquid(R.string.glass_liquid);

    /** Liquid glass needs shaders (Android 13); before that it is frosted glass. */
    fun forSdk(sdk: Int): GlassKind = if (this == Liquid && sdk < 33) Frosted else this
}

/** Glass for dock, folders, menus and sheets (and the drawer, unless it has its own background). */
@Serializable
data class GlassStyle(
    val kind: GlassKind = GlassKind.Liquid,
    /** Strength of the blur in percent. */
    val blurPercent: Int = 10,
    val tint: PanelColor = PanelColor.Wallpaper,
    /** Opacity of the tint in percent. */
    val tintOpacity: Int = 20,
)

/** Background of the opened drawer. */
@Serializable
enum class DrawerBackground(@param:StringRes val label: Int) {
    /** Whatever the glass setting says; with glass off, [Appearance.drawerColor]. */
    Glass(R.string.glass_like_setting),
    Color(R.string.color),
    Frosted(R.string.glass_frosted),
    Liquid(R.string.glass_liquid),
}

/** Colour of the drawer when it is not glass. */
@Serializable
enum class DrawerColor(@param:StringRes val label: Int) {
    /** The theme's surface, light or dark with the system: the drawer as it always was. */
    Auto(R.string.automatic),
    Wallpaper(R.string.color_wallpaper),
    Light(R.string.light),
    Dark(R.string.dark),
}

/**
 * Icon look set once for all areas. It changes nothing by itself: [withGlobalIcons]
 * copies it into homescreen, dock and drawer, which can then be adjusted one by one.
 */
@Serializable
data class GlobalIcons(
    val sizePercent: Int = 100,
    val shape: IconShape = DEFAULT_ICON_SHAPE,
    val labels: Boolean = false,
)

const val MARGIN_MIN = 0
const val MARGIN_MAX = 48
const val MARGIN_STEP = 4
/** The dock's vertical margin stops at 16 dp: beyond that the icons shrink to tiny and the background almost vanishes. */
const val DOCK_MARGIN_V_MAX = 16

/** Space in dp at the sides and above/below an area; see [Appearance.homeMargins], [Appearance.dockMargins], [Appearance.drawerMargins]. */
@Serializable
data class Margins(val horizontal: Int, val vertical: Int)

/** Both values limited to [MARGIN_MIN]..[MARGIN_MAX]. */
fun Margins.coerced(): Margins = Margins(horizontal.coerceIn(MARGIN_MIN, MARGIN_MAX), vertical.coerceIn(MARGIN_MIN, MARGIN_MAX))

/** Like [coerced], but the vertical value only up to [DOCK_MARGIN_V_MAX]; stored larger values are not rewritten. */
fun Margins.coercedDock(): Margins = Margins(horizontal.coerceIn(MARGIN_MIN, MARGIN_MAX), vertical.coerceIn(MARGIN_MIN, DOCK_MARGIN_V_MAX))

/** Today's look: vertical is the space above the homescreen grid. */
val DEFAULT_HOME_MARGINS = Margins(8, 8)
/** Vertical is the dock background's inner space above and below. */
val DEFAULT_DOCK_MARGINS = Margins(8, 4)
/** Vertical is the drawer list's top and bottom content padding. */
val DEFAULT_DRAWER_MARGINS = Margins(8, 0)

/** Settings for how homescreen, dock and drawer look. The homescreen grid itself is [Layout.columns] × [Layout.rows]. */
@Serializable
data class Appearance(
    val icons: GlobalIcons = GlobalIcons(),
    val iconShape: IconShape = DEFAULT_ICON_SHAPE,
    /** Default without labels, like Timo's Smart Launcher homescreen. */
    val home: IconStyle = IconStyle(sizePercent = DEFAULT_HOME_ICON_PERCENT, labels = false),
    /** Not used any more: dock icons never have labels ([dockIcons]). Kept so old saved layouts and backups still load. */
    val dockLabels: Boolean = false,
    val pageIndicator: Boolean = false,
    /** Corner radius in dp of dock and own widgets; null until set: then the dock's old one ([panelRadius]). */
    val cornerRadius: Int? = null,
    /** The drawer uses the homescreen's columns, icon size, icon shape and labels. */
    val drawerSameAsHome: Boolean = false,
    /** Default like the homescreen, but with labels. */
    val drawer: DrawerStyle = DrawerStyle(GRID_COLUMNS, IconStyle(sizePercent = DEFAULT_HOME_ICON_PERCENT, labels = true)),
    /** Opening the drawer puts the cursor into the search field and shows the keyboard. */
    val drawerKeyboard: Boolean = false,
    /** Search field and first apps at the bottom, the list mirrored upwards (Update 3). */
    val drawerFromBottom: Boolean = false,
    /** Fast scroll bar A–Z at the drawer's edge; only with alphabetical order (Update 3). */
    val drawerScrollbar: Boolean = false,
    val dock: DockStyle = DockStyle(),
    val homeMargins: Margins = DEFAULT_HOME_MARGINS,
    val dockMargins: Margins = DEFAULT_DOCK_MARGINS,
    val drawerMargins: Margins = DEFAULT_DRAWER_MARGINS,
    val folder: FolderStyle = FolderStyle(),
    val glass: GlassStyle = GlassStyle(),
    val drawerBackground: DrawerBackground = DrawerBackground.Glass,
    val drawerColor: DrawerColor = DrawerColor.Auto,
    /** Opacity of [drawerColor] in percent. */
    val drawerOpacity: Int = 97,
    /** How much darker than other glass the drawer's glass is, in percent. */
    val drawerDim: Int = 50,
    /** Package of the icon pack for all areas, or null for the system's icons. Kept while the pack is not installed. */
    val iconPack: String? = null,
    /** Apps the pack has no icon for are put onto the pack's template (if it has one). */
    val iconPackFallback: Boolean = true,
    /** One background for all app icons, in all areas. */
    val iconBackground: IconBackground = IconBackground.App,
    /** Label details per area; [home] still switches the labels on and off. */
    val homeLabel: LabelStyle = LabelStyle(),
    /** Not used any more, like [dockLabels]. */
    val dockLabel: LabelStyle = LabelStyle(),
    /** Without shadow, as the drawer's labels always were. */
    val drawerLabel: LabelStyle = LabelStyle(shadow = false),
    /** One font for everything clearlauncher writes (Update 5). */
    val font: AppFont = AppFont.System,
    /** The user's font file; kept while another font is chosen, so it can be chosen again. */
    val ownFont: OwnFont? = null,
)

/** The drawer's labels: following the homescreen, size and lines are the homescreen's; shadow and colour stay the drawer's. */
fun Appearance.drawerLabelStyle(): LabelStyle =
    if (drawerSameAsHome) drawerLabel.copy(sizeSp = homeLabel.sizeSp, lines = homeLabel.lines) else drawerLabel

/** Labels in opened folders: size and lines of the homescreen, colour after the folder, no shadow. */
fun Appearance.folderLabelStyle(): LabelStyle =
    LabelStyle(sizeSp = homeLabel.sizeSp, lines = homeLabel.lines, shadow = false, color = LabelColor.Auto)

/** Corner radius in dp shared by the dock's background and clearlauncher's own widgets. */
fun Appearance.panelRadius(): Int = (cornerRadius ?: dock.cornerRadius).coerceIn(MIN_PANEL_RADIUS, MAX_PANEL_RADIUS)

/** The glass the drawer shows; [GlassKind.Off] means its colour. */
fun Appearance.drawerGlass(): GlassKind = when (drawerBackground) {
    DrawerBackground.Glass -> glass.kind
    DrawerBackground.Color -> GlassKind.Off
    DrawerBackground.Frosted -> GlassKind.Frosted
    DrawerBackground.Liquid -> GlassKind.Liquid
}

/** Colour and opacity the drawer is painted in. */
data class DrawerPaint(val color: DrawerColor, val opacity: Int)

/**
 * The drawer's colour, or null when it shows glass ([glassShown]). Glass that was chosen but
 * cannot be shown (no access, live wallpaper) falls back to the drawer as it always was, not to
 * a colour hidden in the settings.
 */
fun Appearance.drawerPaint(glassShown: Boolean): DrawerPaint? = when {
    drawerGlass() == GlassKind.Off -> DrawerPaint(drawerColor, drawerOpacity)
    glassShown -> null
    else -> DrawerPaint(DrawerColor.Auto, 97)
}

/** Whether any panel is glass, so the wallpaper has to be read. */
fun Appearance.usesGlass(): Boolean = glass.kind != GlassKind.Off || drawerGlass() != GlassKind.Off

/** Places the dock has with [columns] grid columns. */
fun Appearance.dockPlaces(columns: Int): Int =
    if (dock.followGrid) columns else dock.places.coerceIn(MIN_GRID, MAX_GRID)

/** Size of the dock's icons; they never have labels, whatever an old saved layout says in [dockLabels]. */
fun Appearance.dockIcons(): IconStyle = IconStyle(dock.iconPercent ?: home.sizePercent, labels = false)

/**
 * [icons] copied into every area: homescreen size, shape and labels, the dock (its icon size
 * follows the homescreen again; it has no labels) and the drawer's own icons when it does
 * not follow the homescreen anyway. Folders use the homescreen's shape. Grid, columns and
 * backgrounds stay.
 */
fun Appearance.withGlobalIcons(): Appearance {
    val style = IconStyle(icons.sizePercent, icons.labels).clamped()
    return copy(
        iconShape = icons.shape,
        home = style,
        dock = dock.copy(iconPercent = null),
        drawer = if (drawerSameAsHome) drawer else drawer.copy(icons = style, iconShape = icons.shape),
    )
}

fun Layout.resetGlobalIcons(): Layout = copy(
    appearance = appearance.copy(
        icons = GlobalIcons(),
        iconPack = DefaultAppearance.iconPack,
        iconPackFallback = DefaultAppearance.iconPackFallback,
        iconBackground = DefaultAppearance.iconBackground,
    ),
)

/** Columns and icons the drawer actually uses. */
fun Layout.drawerStyle(): DrawerStyle =
    if (appearance.drawerSameAsHome) DrawerStyle(columns, appearance.home, appearance.iconShape) else appearance.drawer

/**
 * Changes the homescreen grid. Items keep their cell where they still fit; the others
 * (outside the new grid or now overlapping) move to the first free cells of their page,
 * then of later pages, and new pages are added when nothing is free. Widgets larger
 * than the grid shrink to fit. The dock gets [Appearance.dockPlaces] places: it loses
 * empty places first, and apps and folders that still do not fit move to the homescreen.
 */
fun Layout.withGrid(columns: Int, rows: Int): Layout {
    val cols = columns.coerceIn(MIN_GRID, MAX_GRID)
    val rws = rows.coerceIn(MIN_GRID, MAX_GRID)
    val places = appearance.dockPlaces(cols)
    if (cols == this.columns && rws == this.rows && dock.size == places) return this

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
    return result.withDockSize(places).trimPages()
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
    // Each place holds an app, a folder or nothing.
    val slots: MutableList<Any?> = dock.indices.map { dockFolderAt(it) ?: dock[it] }.toMutableList()
    if (slots.size == size) return this
    while (slots.size < size) slots += null
    while (slots.size > size) {
        val empty = slots.lastIndexOf(null)
        if (empty < 0) break
        slots.removeAt(empty)
    }
    val kept = slots.take(size)
    var result = copy(
        dock = kept.map { it as? AppKey },
        dockFolders = kept.mapIndexedNotNull { i, it -> (it as? FolderItem)?.copy(rect = CellRect(DOCK_PAGE, i, 0)) },
    )
    for (entry in slots.drop(size).filterNotNull()) {
        val (grown, rect) = result.placeFor(0, 1, 1)
        result = when (entry) {
            is FolderItem -> grown.copy(items = grown.items + entry.copy(rect = rect))
            else -> grown.copy(nextId = grown.nextId + 1, items = grown.items + AppItem(grown.nextId, rect, entry as AppKey))
        }
    }
    return result
}

/**
 * Grid or dock change while the settings are open: reflows the items of [base] (the layout
 * when the settings were opened) with this layout's appearance, so trying out a smaller grid
 * and going back restores every item's place. Everything else, and items removed in the
 * meantime, comes from this layout.
 */
fun Layout.withGridFrom(base: Layout, columns: Int, rows: Int): Layout {
    val reflowed = base.copy(appearance = appearance).withGrid(columns, rows)
    val currentIds = (items + dockFolders).map { it.id }.toSet()
    fun keep(item: HomeItem) = item.id in currentIds || item.id >= base.nextId
    return copy(
        columns = reflowed.columns,
        rows = reflowed.rows,
        pageCount = reflowed.pageCount,
        dock = reflowed.dock,
        dockFolders = reflowed.dockFolders.filter(::keep),
        nextId = maxOf(nextId, reflowed.nextId),
        // Items moved out of the dock by the reflow are new (ids from base.nextId on).
        items = reflowed.items.filter(::keep),
    ).trimPages()
}

internal val DefaultAppearance = Appearance()

/** Homescreen look back to the defaults: grid, icon size, shape, labels with their details, page indicator and corner radius. Items reflow from [base]. */
fun Layout.resetHomeLook(base: Layout): Layout = copy(
    appearance = appearance.copy(
        iconShape = DefaultAppearance.iconShape,
        home = DefaultAppearance.home,
        homeLabel = DefaultAppearance.homeLabel,
        pageIndicator = DefaultAppearance.pageIndicator,
        cornerRadius = DEFAULT_PANEL_RADIUS,
        homeMargins = DEFAULT_HOME_MARGINS,
    ),
).withGridFrom(base, GRID_COLUMNS, GRID_ROWS)

/** Dock look back to the defaults; its places follow the grid again (reflowed from [base]). */
fun Layout.resetDockLook(base: Layout): Layout = copy(
    appearance = appearance.copy(
        dock = DefaultAppearance.dock,
        dockMargins = DEFAULT_DOCK_MARGINS,
        // Shared with the widgets, so it stays.
        cornerRadius = appearance.panelRadius(),
    ),
).withGridFrom(base, columns, rows)

fun Layout.resetFolderLook(): Layout = copy(appearance = appearance.copy(folder = DefaultAppearance.folder))

/** Drawer look back to the defaults; pinned, hidden and secret apps stay. */
fun Layout.resetDrawerLook(): Layout = copy(
    appearance = appearance.copy(
        drawerSameAsHome = DefaultAppearance.drawerSameAsHome,
        drawer = DefaultAppearance.drawer,
        drawerKeyboard = DefaultAppearance.drawerKeyboard,
        drawerFromBottom = DefaultAppearance.drawerFromBottom,
        drawerScrollbar = DefaultAppearance.drawerScrollbar,
        drawerBackground = DefaultAppearance.drawerBackground,
        drawerColor = DefaultAppearance.drawerColor,
        drawerOpacity = DefaultAppearance.drawerOpacity,
        drawerDim = DefaultAppearance.drawerDim,
        drawerLabel = DefaultAppearance.drawerLabel,
        drawerMargins = DEFAULT_DRAWER_MARGINS,
    ),
)

/** Glass back to its default kind, blur and tint; the drawer's own background stays. */
fun Layout.resetGlassLook(): Layout = copy(appearance = appearance.copy(glass = DefaultAppearance.glass))

/**
 * All of the look back to the factory defaults: icons, homescreen icons, dock, folders, drawer look
 * and glass. Nothing that would move an item is reset: the grid ([Layout.columns] x
 * [Layout.rows]) and the dock's number of places ([DockStyle.followGrid], [DockStyle.places]) are
 * kept, so apps, folders and widgets stay where they are; so is whether the dock is shown ([DockStyle.enabled]),
 * so a dock hidden on purpose stays hidden. Also kept: the opened drawer's keyboard
 * setting (the only non-visual option in [Appearance]), the user's own font file (the font itself is the
 * system's again) and all of the layout outside [Appearance]:
 * pinned, hidden and secret apps, sort order and edits. The wallpaper and the agenda are not part
 * of the layout.
 */
fun Layout.resetAppearance(): Layout = copy(
    appearance = DefaultAppearance.copy(
        drawerKeyboard = appearance.drawerKeyboard,
        ownFont = appearance.ownFont,
        // As the homescreen's own reset: the radius the panels show now, set explicitly.
        cornerRadius = DEFAULT_PANEL_RADIUS,
        dock = DefaultAppearance.dock.copy(
            enabled = appearance.dock.enabled,
            followGrid = appearance.dock.followGrid,
            places = appearance.dock.places,
        ),
    ),
)
