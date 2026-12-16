package eu.clearlauncher.app.ui

import eu.clearlauncher.app.model.DragSource
import eu.clearlauncher.app.model.Layout
import eu.clearlauncher.app.model.UndoKind

/**
 * The one way for changes the user makes on the homescreen (dragging, menus, sheets) to reach the
 * layout. While the homescreen is locked they change nothing and return false. Changes that do
 * not come from the homescreen (uninstalled apps, first start, the drawer's own actions, the
 * settings, restoring a backup) go to the store directly.
 */
class HomeEdits(
    private val locked: () -> Boolean,
    private val update: ((Layout) -> Layout?) -> Boolean,
    private val updateUndoable: (UndoKind, String?, Int?, (Layout) -> Layout?) -> Boolean,
) {
    /** Like `LayoutStore.update`, refused while the homescreen is locked. */
    fun edit(transform: (Layout) -> Layout?): Boolean = !locked() && update(transform)

    /** Like `LayoutStore.updateUndoable`, refused while the homescreen is locked. */
    fun editUndoable(kind: UndoKind, name: String?, page: Int? = null, transform: (Layout) -> Layout?): Boolean =
        !locked() && updateUndoable(kind, name, page, transform)
}

/**
 * Whether a drag from [source] may begin. While the homescreen is locked only a pinned app may be
 * reordered inside the drawer ([pinnedReorder]); everything else would move something on the homescreen.
 */
fun canStartDrag(source: DragSource, homeLocked: Boolean, pinnedReorder: Boolean): Boolean =
    !homeLocked || (source is DragSource.Drawer && pinnedReorder)
