package eu.clearlauncher.app.model

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** What the undo bar says was done. */
enum class UndoKind { Removed, PageRemoved, Hidden, Secret, Added }

/**
 * The last step that can be taken back: the layout [before] and [after] it. [name] is the
 * removed or hidden thing for the bar's text; [page] the removed page, to scroll back to.
 */
data class UndoOffer(
    val kind: UndoKind,
    val name: String?,
    val before: Layout,
    val after: Layout,
    val page: Int? = null,
)

/** The layout before the step, as long as nothing else has changed since; otherwise null. */
fun UndoOffer.restore(current: Layout): Layout? = before.takeIf { current == after }

/** Widgets the step took off the homescreen: kept alive while the step can be undone. */
fun UndoOffer.heldWidgets(): Set<Int> = before.widgetIds() - after.widgetIds()

/**
 * The layout in memory with at most one [UndoOffer]; [eu.clearlauncher.app.data.LayoutStore]
 * adds the file. Widgets that leave the layout go to [onWidgetsRemoved] at once, except those an
 * offer holds: they go when the offer ends without being taken.
 */
class UndoableLayout(initial: Layout, private val onWidgetsRemoved: (Set<Int>) -> Unit) {
    private val _layout = MutableStateFlow(initial)
    val layout: StateFlow<Layout> = _layout

    private val _undo = MutableStateFlow<UndoOffer?>(null)
    val undo: StateFlow<UndoOffer?> = _undo

    /** Applies [transform]; a null result leaves the layout unchanged. Any change ends the offer. */
    fun update(transform: (Layout) -> Layout?): Boolean {
        val old = _layout.value
        val new = transform(old) ?: return false
        if (new == old) return false
        _layout.value = new
        release(old.widgetIds() - new.widgetIds())
        dismissUndo()
        return true
    }

    /**
     * Drops an uninstalled package. Always ends the offer, even when the layout no longer holds the
     * package: taking the step back must not bring the app or its widget back.
     */
    fun removePackage(packageName: String, userSerial: Long): Boolean =
        update { it.removePackage(packageName, userSerial) }.also { dismissUndo() }

    /** Like [update], but the step can be taken back; it replaces an earlier offer. */
    fun updateUndoable(kind: UndoKind, name: String?, page: Int? = null, transform: (Layout) -> Layout?): Boolean {
        val old = _layout.value
        val new = transform(old) ?: return false
        if (new == old) return false
        _layout.value = new
        dismissUndo()
        _undo.value = UndoOffer(kind, name, old, new, page)
        return true
    }

    /**
     * Takes the offer back if the layout is still the one it left; otherwise only ends it.
     * Returns the offer, or null if there was none.
     */
    fun undo(): UndoOffer? {
        val offer = _undo.value ?: return null
        val current = _layout.value
        val restored = offer.restore(current)
        _undo.value = null
        if (restored != null) {
            _layout.value = restored
            release(current.widgetIds() - restored.widgetIds())
        } else {
            release(offer.heldWidgets() - current.widgetIds())
        }
        return offer
    }

    /** Ends the offer; the widgets it held go unless the layout uses them again. */
    fun dismissUndo() {
        val offer = _undo.value ?: return
        _undo.value = null
        release(offer.heldWidgets() - _layout.value.widgetIds())
    }

    private fun release(ids: Set<Int>) {
        if (ids.isNotEmpty()) onWidgetsRemoved(ids)
    }
}
