package eu.clearlauncher.app.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Page number of folders in the dock; [CellRect.x] is their dock place. */
const val DOCK_PAGE = -1

/** Default grid 4 × 8; the dock has one place per column. */
const val GRID_COLUMNS = 4
const val GRID_ROWS = 8

/** Identifies a launchable activity of one user profile. [userSerial] comes from UserManager. */
@Serializable
data class AppKey(
    val packageName: String,
    val className: String,
    val userSerial: Long,
)

/** A rectangle of cells on one homescreen page. */
@Serializable
data class CellRect(
    val page: Int,
    val x: Int,
    val y: Int,
    val w: Int = 1,
    val h: Int = 1,
) {
    fun overlaps(other: CellRect): Boolean =
        page == other.page &&
            x < other.x + other.w && other.x < x + w &&
            y < other.y + other.h && other.y < y + h

    fun contains(cellX: Int, cellY: Int): Boolean =
        cellX in x until x + w && cellY in y until y + h
}

@Serializable
sealed interface HomeItem {
    val id: Long
    val rect: CellRect
}

@Serializable
@SerialName("app")
data class AppItem(
    override val id: Long,
    override val rect: CellRect,
    val app: AppKey,
) : HomeItem

/** Widgets clearlauncher draws itself. */
enum class BuiltinKind { Weather, Clock, Agenda, Search, Battery, Photo, Music }

/** Where a weather widget takes its forecast from. */
@Serializable
sealed interface WeatherPlace {
    /** The phone's approximate location. */
    @Serializable
    @SerialName("device")
    data object Device : WeatherPlace

    /** A place picked in the widget's settings. */
    @Serializable
    @SerialName("fixed")
    data class Fixed(val name: String, val lat: Double, val lon: Double) : WeatherPlace
}

@Serializable
@SerialName("builtin")
data class BuiltinWidgetItem(
    override val id: Long,
    override val rect: CellRect,
    val kind: BuiltinKind = BuiltinKind.Weather,
    val place: WeatherPlace = WeatherPlace.Device,
    /** Clock, search and battery: drawn on a glass card instead of straight on the wallpaper. */
    val onGlass: Boolean = false,
    /** Clock only: the next alarm below the date. */
    val showAlarm: Boolean = true,
    /** Photo only: file names in [eu.clearlauncher.app.data.PhotoStore], in the order shown. */
    val photos: List<String> = emptyList(),
) : HomeItem

@Serializable
@SerialName("folder")
data class FolderItem(
    override val id: Long,
    override val rect: CellRect,
    val name: String,
    val apps: List<AppKey>,
) : HomeItem

@Serializable
@SerialName("widget")
data class WidgetItem(
    override val id: Long,
    override val rect: CellRect,
    val appWidgetId: Int,
    /** Flattened ComponentName of the AppWidgetProvider. */
    val provider: String,
    val userSerial: Long,
) : HomeItem

@Serializable
data class Layout(
    val columns: Int = GRID_COLUMNS,
    val rows: Int = GRID_ROWS,
    val pageCount: Int = 1,
    /** A page added with "Seite hinzufügen" that is still empty: kept until it is used or removed. */
    val emptyPage: Int? = null,
    val items: List<HomeItem> = emptyList(),
    /** One place per column; a saved layout keeps the dock size it was saved with. */
    val dock: List<AppKey?> = List(GRID_COLUMNS) { null },
    /** Folders in the dock, at the places where [dock] is null (page [DOCK_PAGE], x = place). */
    val dockFolders: List<FolderItem> = emptyList(),
    val nextId: Long = 1,
    /** False until the first start has set up dock, widgets and pinned app once ([firstStart]). */
    val dockInitialized: Boolean = false,
    /** Apps pinned to the top of the drawer, in the user's order. */
    val drawerPinned: List<AppKey> = emptyList(),
    /** Order of the drawer's app list. */
    val drawerSort: DrawerSort = DrawerSort.Alphabetical,
    /** Apps left out of the drawer list (search still finds them). */
    val drawerHidden: List<AppKey> = emptyList(),
    /** Leave apps that are on the homescreen, in its folders or in the dock out of the drawer list. */
    val hideHomeApps: Boolean = true,
    /** Apps shown only in the drawer's protected folder, nowhere else. */
    val secretApps: List<AppKey> = emptyList(),
    /** Look of homescreen, dock and drawer (settings "Homescreen" and "App-Drawer"). */
    val appearance: Appearance = Appearance(),
    /** Own names and icons of single apps ("Bearbeiten"); they apply everywhere. */
    val appEdits: List<AppEdit> = emptyList(),
    /** The drawer's search also finds contacts; needs the contacts permission (Update 3). Not part of the look. */
    val searchContacts: Boolean = false,
    /** Dots on the icons of apps with a notification; needs the access to notifications (Update 4). Not part of the look. */
    val notificationDots: Boolean = false,
)

/** An icon chosen for one app. */
@Serializable
sealed interface CustomIcon {
    /** A picture of an icon pack. */
    @Serializable
    @SerialName("pack")
    data class Pack(val pack: String, val drawable: String) : CustomIcon

    /** A picture from the gallery, saved as [file] in the app's icons folder. */
    @Serializable
    @SerialName("image")
    data class Image(val file: String) : CustomIcon
}

/** Own name, icon and icon background of one app; null keeps the app's own name and icon and the background set for all. */
@Serializable
data class AppEdit(
    val app: AppKey,
    val label: String? = null,
    val icon: CustomIcon? = null,
    /** Behind the app's normal icon; null follows [Appearance.iconBackground]. */
    val background: IconBackground? = null,
)

/** Where a drag started. */
sealed interface DragSource {
    data class Drawer(val app: AppKey) : DragSource
    data class Home(val itemId: Long) : DragSource
    data class Dock(val slot: Int) : DragSource
    data class Folder(val folderId: Long, val app: AppKey) : DragSource
}

/** Where a drag ended. */
sealed interface DropTarget {
    /** Top-left cell of the dropped item. [page] may equal pageCount to create a new page. */
    data class HomeCell(val page: Int, val x: Int, val y: Int) : DropTarget
    data class DockSlot(val slot: Int) : DropTarget
    /** Position in the drawer's pinned section (reordering a pinned app). */
    data class PinnedSlot(val index: Int) : DropTarget
    data object Remove : DropTarget
}
