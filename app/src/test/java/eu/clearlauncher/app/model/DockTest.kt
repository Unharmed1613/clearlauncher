package eu.clearlauncher.app.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DockTest {
    private val a = AppKey("com.a", "com.a.Main", 0)
    private val b = AppKey("com.b", "com.b.Main", 0)
    private val c = AppKey("com.c", "com.c.Main", 0)
    private val d = AppKey("com.d", "com.d.Main", 0)

    private fun Layout.dropOk(source: DragSource, target: DropTarget): Layout {
        val result = drop(source, target)
        assertNotNull("drop $source -> $target", result)
        return result!!
    }

    private val empty = Layout(columns = 4, rows = 4, dock = List(4) { null })

    @Test
    fun appOnDockAppCreatesDockFolderAndMoreAppsJoinIt() {
        val layout = empty
            .dropOk(DragSource.Drawer(a), DropTarget.DockSlot(1))
            .dropOk(DragSource.Drawer(b), DropTarget.DockSlot(1))
        assertNull(layout.dock[1])
        val folder = layout.dockFolderAt(1)!!
        assertEquals(listOf(a, b), folder.apps)
        assertEquals(DOCK_PAGE, folder.rect.page)

        val three = layout.dropOk(DragSource.Drawer(c), DropTarget.DockSlot(1))
        assertEquals(listOf(a, b, c), three.dockFolderAt(1)!!.apps)
        assertEquals(setOf(a, b, c), three.homeApps())
    }

    @Test
    fun dockAppOnOtherDockAppMakesFolder() {
        val layout = empty.copy(dock = listOf(a, b, null, null))
            .dropOk(DragSource.Dock(0), DropTarget.DockSlot(1))
        assertNull(layout.dock[0])
        assertEquals(listOf(b, a), layout.dockFolderAt(1)!!.apps)
    }

    @Test
    fun homeFolderMovesIntoEmptyDockSlotAndBack() {
        val home = empty
            .dropOk(DragSource.Drawer(a), DropTarget.HomeCell(0, 0, 0))
            .dropOk(DragSource.Drawer(b), DropTarget.HomeCell(0, 0, 0))
        val id = home.items.single().id
        val docked = home.dropOk(DragSource.Home(id), DropTarget.DockSlot(2))
        assertTrue(docked.items.isEmpty())
        assertEquals(id, docked.dockFolderAt(2)!!.id)

        val back = docked.dropOk(DragSource.Dock(2), DropTarget.HomeCell(0, 3, 3))
        assertTrue(back.dockFolders.isEmpty())
        assertEquals(CellRect(0, 3, 3), back.folder(id)!!.rect)
    }

    @Test
    fun folderCannotLandOnOccupiedDockSlotFromHome() {
        val layout = empty.copy(dock = listOf(c, null, null, null))
            .dropOk(DragSource.Drawer(a), DropTarget.HomeCell(0, 0, 0))
            .dropOk(DragSource.Drawer(b), DropTarget.HomeCell(0, 0, 0))
        assertNull(layout.drop(DragSource.Home(layout.items.single().id), DropTarget.DockSlot(0)))
    }

    @Test
    fun draggingAppOutOfTwoAppDockFolderLeavesTheOtherApp() {
        val layout = empty
            .dropOk(DragSource.Drawer(a), DropTarget.DockSlot(0))
            .dropOk(DragSource.Drawer(b), DropTarget.DockSlot(0))
        val id = layout.dockFolderAt(0)!!.id
        val result = layout.dropOk(DragSource.Folder(id, b), DropTarget.HomeCell(0, 1, 1))
        assertEquals(a, result.dock[0])
        assertTrue(result.dockFolders.isEmpty())
    }

    @Test
    fun renameAndUninstallReachDockFolders() {
        val layout = empty
            .dropOk(DragSource.Drawer(a), DropTarget.DockSlot(0))
            .dropOk(DragSource.Drawer(b), DropTarget.DockSlot(0))
            .dropOk(DragSource.Drawer(c), DropTarget.DockSlot(0))
        val id = layout.dockFolderAt(0)!!.id
        assertEquals("Mail", layout.renameFolder(id, "Mail").dockFolderAt(0)!!.name)
        assertEquals(listOf(a, c), layout.removePackage("com.b", 0).dockFolderAt(0)!!.apps)
    }

    @Test
    fun ownDockSizeIsIndependentOfColumns() {
        val own = empty.copy(appearance = Appearance(dock = DockStyle(followGrid = false, places = 6)))
        val result = own.withGridFrom(own, 4, 4)
        assertEquals(6, result.dock.size)
        assertEquals(6, result.withGridFrom(result, 5, 4).dock.size)

        val follow = empty.copy(appearance = Appearance(dock = DockStyle(followGrid = true, places = 6)))
        assertEquals(5, follow.withGridFrom(follow, 5, 4).dock.size)
    }

    @Test
    fun shrinkingDockMovesFoldersThatDoNotFitToHomescreen() {
        val layout = empty.copy(dock = listOf(a, b, null, null))
            .dropOk(DragSource.Drawer(c), DropTarget.DockSlot(3))
            .dropOk(DragSource.Drawer(d), DropTarget.DockSlot(3))
        val id = layout.dockFolderAt(3)!!.id
        val small = layout.copy(appearance = Appearance(dock = DockStyle(followGrid = false, places = 3)))
        val result = small.withGridFrom(layout, 4, 4)
        assertEquals(3, result.dock.size)
        // The empty slot goes first; the folder moves up one place.
        assertEquals(listOf(a, b, null), result.dock)
        assertEquals(2, result.dockFolderAt(2)!!.rect.x)
        assertEquals(id, result.dockFolderAt(2)!!.id)

        val e = AppKey("com.e", "com.e.Main", 0)
        val full = layout.copy(dock = listOf(a, b, e, null))
        val tiny = full.copy(appearance = Appearance(dock = DockStyle(followGrid = false, places = 3)))
        val moved = tiny.withGridFrom(full, 4, 4)
        assertEquals(listOf(a, b, e), moved.dock)
        assertTrue(moved.dockFolders.isEmpty())
        assertEquals(0, moved.folder(id)!!.rect.page)
    }

    @Test
    fun hiddenDockDoesNotCountForDrawer() {
        val layout = empty.copy(dock = listOf(a, null, null, null))
        assertTrue(a in layout.homeApps())
        val off = layout.copy(appearance = Appearance(dock = DockStyle(enabled = false)))
        assertFalse(a in off.homeApps())
    }

    @Test
    fun oldLayoutWithoutDockAndFolderSettingsLoads() {
        val json = Json { ignoreUnknownKeys = true }
        val old = """{"columns":5,"rows":5,"dock":[null,null,null,null,null],"appearance":{"dockLabels":true}}"""
        val layout = json.decodeFromString(Layout.serializer(), old)
        assertTrue(layout.dockFolders.isEmpty())
        assertTrue(layout.appearance.dock.enabled)
        assertTrue(layout.appearance.dock.followGrid)
        assertEquals(FolderPreview.Grid, layout.appearance.folder.preview)
        assertEquals(4, layout.appearance.folder.columns)
    }
}
