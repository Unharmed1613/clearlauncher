package eu.clearlauncher.app.ui

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import eu.clearlauncher.app.model.pinnedRows
import eu.clearlauncher.app.model.pinnedSlotAt
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import eu.clearlauncher.app.LauncherModel
import eu.clearlauncher.app.model.AppItem
import eu.clearlauncher.app.model.AppKey
import eu.clearlauncher.app.model.DragSource
import eu.clearlauncher.app.model.DropTarget
import eu.clearlauncher.app.model.FolderItem
import eu.clearlauncher.app.model.Layout
import eu.clearlauncher.app.model.UndoKind
import eu.clearlauncher.app.model.addAppToHome
import eu.clearlauncher.app.model.drop
import eu.clearlauncher.app.model.drawerStyle
import eu.clearlauncher.app.model.dragSize
import eu.clearlauncher.app.model.item
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.floor
import kotlin.math.roundToInt

/** Things the UI asks the activity to do. */
interface LauncherActions {
    fun addWidget(info: AppWidgetProviderInfo, spanX: Int, spanY: Int, page: Int)
    /** Places one of clearlauncher's own widgets. */
    fun addBuiltinWidget(kind: eu.clearlauncher.app.model.BuiltinKind, page: Int)
    /**
     * Asks for the approximate location; [onResult] gets whether it is granted. With
     * [openSettingsIfBlocked], a permission Android no longer asks for opens the app's settings.
     */
    fun requestLocation(openSettingsIfBlocked: Boolean = false, onResult: (Boolean) -> Unit)
    fun reconfigureWidget(appWidgetId: Int)
    /** Opens the system's photo picker for the photo widget [itemId]; nothing while the homescreen is locked. */
    fun pickPhotos(itemId: Long)
    /** Explains the access to notifications and opens Android's page for it; nothing if it is already there. */
    fun requestNotificationAccess()
    fun openWallpaperPicker()
    fun openSettings()
    /** Asks for the device lock (biometrics or PIN); runs [onSuccess] only when it passes. */
    fun authenticate(title: String, onSuccess: () -> Unit)
    /** Lifts a lock: the device lock, or without one a question with [confirmText]; runs [onSuccess] when it passes. */
    fun unlock(title: String, confirmText: String, onSuccess: () -> Unit)
}

sealed interface MenuKind {
    data class App(val key: AppKey, val source: DragSource) : MenuKind
    data class Home(val page: Int) : MenuKind
    data class Widget(val itemId: Long, val appWidgetId: Int) : MenuKind
    /** One of clearlauncher's own widgets. */
    data class Builtin(val itemId: Long) : MenuKind
    /** An app inside the drawer's protected folder. */
    data class SecretApp(val key: AppKey) : MenuKind
    /** A folder on the homescreen or in the dock; [source] is what dragging it would move. */
    data class Folder(val folderId: Long, val source: DragSource) : MenuKind
    /** A free spot in the app drawer. */
    data object Drawer : MenuKind
    /** A free spot on the agenda page. */
    data object Agenda : MenuKind
}

/** A context menu anchored at [anchor] (window coordinates). */
data class MenuRequest(val anchor: Rect, val kind: MenuKind)

sealed interface DragVisual {
    data class App(val key: AppKey) : DragVisual
    data class Folder(val folder: FolderItem) : DragVisual
    data class Widget(val bitmap: ImageBitmap?) : DragVisual
}

sealed interface UiTarget {
    data class Drop(val target: DropTarget) : UiTarget
    data object Uninstall : UiTarget
}

class DrawerState(private val scope: CoroutineScope) {
    /** 0 = closed, 1 = fully open. */
    var progress by mutableFloatStateOf(0f)
        private set
    private var job: Job? = null

    fun dragBy(fraction: Float) {
        job?.cancel()
        progress = (progress + fraction).coerceIn(0f, 1f)
    }

    /** [velocityY] in px/s, positive when the finger moves down. */
    fun settle(velocityY: Float) {
        val target = when {
            velocityY < -800f -> 1f
            velocityY > 800f -> 0f
            progress > 0.4f -> 1f
            else -> 0f
        }
        animateTo(target)
    }

    fun open() = animateTo(1f)
    fun close() = animateTo(0f)

    /** Closed without an animation. */
    fun closeAtOnce() {
        job?.cancel()
        progress = 0f
    }

    private fun animateTo(target: Float) {
        job?.cancel()
        job = scope.launch {
            animate(progress, target, animationSpec = spring(dampingRatio = 1f, stiffness = 500f)) { value, _ ->
                progress = value
            }
        }
    }
}

/**
 * Where the agenda page goes when the finger lifts. A flick decides by its direction; otherwise
 * a quarter of the width is enough to push the open page out, 40 % to pull the hidden one in.
 */
internal fun agendaTarget(progress: Float, velocityX: Float, wasOpen: Boolean): Float = when {
    velocityX > 800f -> 1f
    velocityX < -800f -> 0f
    progress > (if (wasOpen) 0.75f else 0.4f) -> 1f
    else -> 0f
}

/** The agenda page left of the homescreen: 0 = hidden, 1 = fully shown. */
class AgendaPanelState(private val scope: CoroutineScope) {
    var progress by mutableFloatStateOf(0f)
        private set
    private var job: Job? = null
    /** Where the page last came to rest or was heading: the side a drag starts from. */
    private var isOpen = false

    fun dragBy(fraction: Float) {
        job?.cancel()
        progress = (progress + fraction).coerceIn(0f, 1f)
    }

    /** [velocityX] in px/s, positive when the finger moves right (towards the agenda). */
    fun settle(velocityX: Float) = animateTo(agendaTarget(progress, velocityX, isOpen))

    fun open() = animateTo(1f)
    fun close() = animateTo(0f)

    /** Closed without an animation. */
    fun closeAtOnce() {
        job?.cancel()
        progress = 0f
        isOpen = false
    }

    private fun animateTo(target: Float) {
        job?.cancel()
        isOpen = target == 1f
        job = scope.launch {
            animate(progress, target, animationSpec = spring(dampingRatio = 1f, stiffness = 500f)) { value, _ ->
                progress = value
            }
        }
    }
}

/** UI state of the launcher activity (not persisted). */
class LauncherUiState(scope: CoroutineScope) {
    val drawer = DrawerState(scope)
    val agenda = AgendaPanelState(scope)
    var openFolderId by mutableStateOf<Long?>(null)
    /** Window bounds of the folder icon that was tapped; the folder bubble points at it. */
    var openFolderAnchor by mutableStateOf<Rect?>(null)
    /** Set by "Umbenennen" in a folder's menu: the opened folder puts the cursor into its name. */
    var renameOpenFolder by mutableStateOf(false)
    var menu by mutableStateOf<MenuRequest?>(null)
    var resizingWidgetId by mutableStateOf<Long?>(null)
    var widgetPickerOpen by mutableStateOf(false)
    /** "Widgets" in an app's menu: the picker lists only this app's; null lists all. */
    var widgetPickerApp by mutableStateOf<AppKey?>(null)
        private set

    fun openWidgetPicker(app: AppKey? = null) {
        widgetPickerApp = app
        widgetPickerOpen = true
    }

    /** The "Apps hinzufügen" sheet, and the page it was opened from (new apps start there). */
    var addAppsOpen by mutableStateOf(false)
    var addAppsPage by mutableIntStateOf(0)
    /** Raised to make all widget views again, so they receive updates (see LauncherWidgetHost). */
    var widgetViews by mutableIntStateOf(0)
    val photoTaps = PhotoTaps()
    /** Id of the weather widget whose settings sheet is open. */
    var weatherSettingsFor by mutableStateOf<Long?>(null)
    /** App whose "Bearbeiten" sheet is open. */
    var editAppFor by mutableStateOf<eu.clearlauncher.app.model.AppKey?>(null)
    /** A homescreen page to scroll to (after adding or removing a page). */
    var pageRequest by mutableStateOf<Int?>(null)
    /** A page with items on it that waits for the user to confirm its removal. */
    var confirmRemovePage by mutableStateOf<Int?>(null)
    /** The drawer's search field. It holds its text itself: typing faster than the drawer is drawn loses no letter. */
    val drawerSearch = TextFieldState()
    /** Its text alone: moving the cursor redraws nothing. */
    val drawerQuery: String by derivedStateOf { drawerSearch.text.toString() }
    /** Set by the search widget: the drawer opens with the keyboard this once, whatever the setting says. */
    var drawerKeyboardOnce = false
    /** Set by "Sortieren" in the drawer's menu: the drawer scrolls to its header and opens the sort menu. */
    var drawerSortRequest by mutableStateOf(false)
    /** The drawer's sort dropdown is open. */
    var drawerSortOpen by mutableStateOf(false)
    /** Whether the open drawer shows dark text, if its background is not the theme's; for the status bar. */
    var drawerDarkContent by mutableStateOf<Boolean?>(null)

    /** Protected folder: unlocked by the device lock, locked again when the drawer closes. */
    var secretUnlocked by mutableStateOf(false)
    var secretOpen by mutableStateOf(false)

    fun lockSecret() {
        secretOpen = false
        secretUnlocked = false
    }

    /** Bounds of the drawer's pinned section and whether a pinned app is being reordered in it. */
    var pinnedBounds by mutableStateOf(Rect.Zero)
    /** Whether the pinned apps run from right to left, as drawn. */
    var pinnedRtl by mutableStateOf(false)
    var reorderingPinned by mutableStateOf(false)

    var gridBounds by mutableStateOf(Rect.Zero)
    var dockBounds by mutableStateOf(Rect.Zero)
    var removeBounds by mutableStateOf(Rect.Zero)
    var uninstallBounds by mutableStateOf(Rect.Zero)

    // Current drag
    var dragSource by mutableStateOf<DragSource?>(null)
    var dragVisual by mutableStateOf<DragVisual?>(null)
    var dragPointer by mutableStateOf(Offset.Zero)
    /** Pointer position relative to the dragged visual's top-left corner. */
    var dragGrab by mutableStateOf(Offset.Zero)
    var dragSize by mutableStateOf(Size.Zero)

    val dragging: Boolean get() = dragSource != null

    fun closeAll() {
        closePopups()
        drawer.close()
        agenda.close()
    }

    /**
     * Coming home from another app: drawer and agenda are gone in the first frame. Sliding away
     * only then, their blurred wallpaper would cover the screen and jump to the sharp one.
     */
    fun closeAllAtOnce() {
        closePopups()
        drawer.closeAtOnce()
        agenda.closeAtOnce()
    }

    private fun closePopups() {
        menu = null
        resizingWidgetId = null
        widgetPickerOpen = false
        addAppsOpen = false
        confirmRemovePage = null
        openFolderId = null
    }
}

/** Starts, tracks and finishes drags; computes where a drop would land. */
class DragController(
    private val ui: LauncherUiState,
    val model: LauncherModel,
    private val pager: PagerState,
    /** For the names in the undo bar. */
    private val context: Context,
) {
    private val layout: Layout get() = model.store.layout.value
    private val homeLocked: Boolean get() = model.locks.homeLocked.value

    fun start(source: DragSource, visual: DragVisual, pointer: Offset, bounds: Rect) {
        // A pinned app is first reordered inside the drawer; other apps go to the homescreen.
        val pinnedVisible = source is DragSource.Drawer && ui.drawerQuery.isBlank() && source.app in layout.drawerPinned
        // Locked: nothing lifts, so nothing on the homescreen can move. The menu stays open.
        if (!canStartDrag(source, homeLocked, pinnedVisible)) return
        ui.menu = null
        ui.resizingWidgetId = null
        ui.dragSource = source
        ui.dragVisual = visual
        ui.dragPointer = pointer
        ui.dragGrab = pointer - bounds.topLeft
        ui.dragSize = bounds.size
        if (source is DragSource.Drawer) {
            ui.reorderingPinned = pinnedVisible
            if (!pinnedVisible) ui.drawer.close()
        }
    }

    fun move(pointer: Offset) {
        ui.dragPointer = pointer
        if (ui.reorderingPinned && !ui.pinnedBounds.contains(pointer)) {
            // Locked: the app may not go onto the homescreen, the drag ends here.
            if (homeLocked) return cancel()
            // Dragged out of the pinned section: continue as a drag onto the homescreen.
            ui.reorderingPinned = false
            ui.drawer.close()
        }
    }

    fun end(pointer: Offset) {
        val source = ui.dragSource ?: return
        ui.dragPointer = pointer
        when (val target = target()) {
            UiTarget.Uninstall -> appOf(source)?.let(model.apps::uninstall)
            is UiTarget.Drop -> when (target.target) {
                DropTarget.Remove ->
                    model.homeEdits.editUndoable(UndoKind.Removed, model.removedName(context, layout, source)) { it.drop(source, target.target) }
                // Reordering the drawer's pinned apps: a drawer action, open also while the homescreen is locked.
                is DropTarget.PinnedSlot -> model.store.update { it.drop(source, target.target) }
                else -> model.homeEdits.edit { it.drop(source, target.target) }
            }
            null -> Unit
        }
        clear()
    }

    fun cancel() = clear()

    /** "Add to home screen": the app goes to the first free cell from the current page on, and the user sees it land. */
    fun addToHome(app: AppKey) {
        var page: Int? = null
        if (!model.homeEdits.edit { old -> old.addAppToHome(app, pager.currentPage).also { page = it.items.last().rect.page } }) return
        ui.drawer.close()
        page?.takeIf { it != pager.currentPage }?.let { ui.pageRequest = it }
    }

    private fun clear() {
        if (ui.dragSource is DragSource.Folder) ui.openFolderId = null
        ui.reorderingPinned = false
        ui.dragSource = null
        ui.dragVisual = null
    }

    fun appOf(source: DragSource): AppKey? = when (source) {
        is DragSource.Drawer -> source.app
        is DragSource.Folder -> source.app
        is DragSource.Dock -> layout.dock.getOrNull(source.slot)
        is DragSource.Home -> (layout.item(source.itemId) as? AppItem)?.app
    }

    /** Where the current drag would land, or null if nowhere. */
    fun target(): UiTarget? {
        val source = ui.dragSource ?: return null
        val p = ui.dragPointer
        if (ui.reorderingPinned) return pinnedTarget(p)
        if (source !is DragSource.Drawer && ui.removeBounds.contains(p)) return UiTarget.Drop(DropTarget.Remove)
        if (ui.uninstallBounds.contains(p) && canUninstall(source)) return UiTarget.Uninstall

        val dock = ui.dockBounds
        if (dock.contains(p)) {
            val slot = floor((p.x - dock.left) / (dock.width / layout.dock.size)).toInt()
            return UiTarget.Drop(DropTarget.DockSlot(slot.coerceIn(0, layout.dock.size - 1)))
        }

        val grid = ui.gridBounds
        if (grid.width <= 0f || p.y < grid.top || p.y > grid.bottom) return null
        val cellW = grid.width / layout.columns
        val cellH = grid.height / layout.rows
        val (w, h) = layout.dragSize(source) ?: return null
        val (x, y) = if (w == 1 && h == 1) {
            floor((p.x - grid.left) / cellW).toInt() to floor((p.y - grid.top) / cellH).toInt()
        } else {
            val topLeft = p - ui.dragGrab
            ((topLeft.x - grid.left) / cellW).roundToInt() to ((topLeft.y - grid.top) / cellH).roundToInt()
        }
        return UiTarget.Drop(
            DropTarget.HomeCell(
                page = pager.currentPage,
                x = x.coerceIn(0, layout.columns - w),
                y = y.coerceIn(0, layout.rows - h),
            ),
        )
    }

    private fun pinnedTarget(p: Offset): UiTarget {
        val count = layout.drawerPinned.size
        val columns = layout.drawerStyle().columns
        val b = ui.pinnedBounds
        val rows = pinnedRows(columns, count)
        val col = floor((p.x - b.left) / (b.width / columns)).toInt().coerceIn(0, columns - 1)
        val row = floor((p.y - b.top) / (b.height / rows)).toInt().coerceIn(0, rows - 1)
        return UiTarget.Drop(
            DropTarget.PinnedSlot(pinnedSlotAt(col, row, columns, count, layout.appearance.drawerFromBottom, ui.pinnedRtl)),
        )
    }

    fun isValid(target: UiTarget?): Boolean {
        val source = ui.dragSource ?: return false
        return when (target) {
            null -> false
            UiTarget.Uninstall -> true
            is UiTarget.Drop -> layout.drop(source, target.target) != null
        }
    }

    fun canUninstall(source: DragSource): Boolean {
        val app = appOf(source) ?: return false
        return model.apps.find(app)?.isSystem == false
    }
}
