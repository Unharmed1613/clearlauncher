package eu.clearlauncher.app.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

const val DOCK_SIZE = 5
const val GRID_COLUMNS = 5
const val GRID_ROWS = 5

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
    val items: List<HomeItem> = emptyList(),
    val dock: List<AppKey?> = List(DOCK_SIZE) { null },
    val nextId: Long = 1,
    /** False until the dock has been filled with the device's default apps once. */
    val dockInitialized: Boolean = false,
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
    data object Remove : DropTarget
}
