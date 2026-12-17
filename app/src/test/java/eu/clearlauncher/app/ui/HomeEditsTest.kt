package eu.clearlauncher.app.ui

import eu.clearlauncher.app.model.AppKey
import eu.clearlauncher.app.model.DragSource
import eu.clearlauncher.app.model.Layout
import eu.clearlauncher.app.model.UndoKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The homescreen lock: every change made on the homescreen goes through [HomeEdits]. */
class HomeEditsTest {
    private var locked = false
    private var updates = 0
    private var undoables = 0
    private var lastKind: UndoKind? = null
    private val edits = HomeEdits(
        locked = { locked },
        update = { transform -> updates++; transform(Layout()) != null },
        updateUndoable = { kind, _, _, transform -> undoables++; lastKind = kind; transform(Layout()) != null },
    )
    private val app = AppKey("a.b", "a.b.Main", 0)

    @Test
    fun lockedEditChangesNothing() {
        locked = true
        var transformed = false
        assertFalse(edits.edit { transformed = true; it })
        assertFalse(edits.editUndoable(UndoKind.Removed, "x") { transformed = true; it })
        assertFalse(edits.editUndoable(UndoKind.PageRemoved, null, page = 1) { transformed = true; it })
        assertEquals(0, updates)
        assertEquals(0, undoables)
        assertFalse(transformed)
    }

    @Test
    fun unlockedEditPassesThrough() {
        assertTrue(edits.edit { it })
        assertEquals(1, updates)
        assertTrue(edits.editUndoable(UndoKind.Added, "2") { it })
        assertEquals(1, undoables)
        assertEquals(UndoKind.Added, lastKind)
        // A transform that changes nothing is still reported as such.
        assertFalse(edits.edit { null })
    }

    @Test
    fun lockIsReadAtEveryEdit() {
        assertTrue(edits.edit { it })
        locked = true
        assertFalse(edits.edit { it })
        locked = false
        assertTrue(edits.edit { it })
        assertEquals(2, updates)
    }

    @Test
    fun dragRules() {
        assertFalse(canStartDrag(DragSource.Home(1), homeLocked = true, pinnedReorder = false))
        assertFalse(canStartDrag(DragSource.Dock(0), homeLocked = true, pinnedReorder = false))
        assertFalse(canStartDrag(DragSource.Folder(1, app), homeLocked = true, pinnedReorder = false))
        assertTrue(canStartDrag(DragSource.Drawer(app), homeLocked = true, pinnedReorder = true))
        assertFalse(canStartDrag(DragSource.Drawer(app), homeLocked = true, pinnedReorder = false))
        for (source in listOf(DragSource.Home(1), DragSource.Dock(0), DragSource.Folder(1, app), DragSource.Drawer(app))) {
            for (pinned in listOf(true, false)) assertTrue(canStartDrag(source, homeLocked = false, pinnedReorder = pinned))
        }
    }
}
