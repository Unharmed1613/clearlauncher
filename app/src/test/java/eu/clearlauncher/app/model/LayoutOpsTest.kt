package eu.clearlauncher.app.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutOpsTest {
    private val a = AppKey("com.a", "com.a.Main", 0)
    private val b = AppKey("com.b", "com.b.Main", 0)
    private val c = AppKey("com.c", "com.c.Main", 0)
    private val work = AppKey("com.a", "com.a.Main", 10)

    private fun Layout.dropOk(source: DragSource, target: DropTarget): Layout {
        val result = drop(source, target)
        assertNotNull("drop $source -> $target", result)
        return result!!
    }

    @Test
    fun dragFromDrawerPlacesAppOnFreeCell() {
        val layout = Layout(columns = 5, rows = 5, dock = List(5) { null }).dropOk(DragSource.Drawer(a), DropTarget.HomeCell(0, 2, 3))
        val item = layout.items.single() as AppItem
        assertEquals(a, item.app)
        assertEquals(CellRect(0, 2, 3), item.rect)
        assertEquals(2L, layout.nextId)
    }

    @Test
    fun dropOnAppCreatesFolderAndOnFolderAddsApp() {
        val withA = Layout(columns = 5, rows = 5, dock = List(5) { null }).dropOk(DragSource.Drawer(a), DropTarget.HomeCell(0, 0, 0))
        val folderLayout = withA.dropOk(DragSource.Drawer(b), DropTarget.HomeCell(0, 0, 0))
        val folder = folderLayout.items.single() as FolderItem
        assertEquals(listOf(a, b), folder.apps)
        assertEquals(CellRect(0, 0, 0), folder.rect)

        val three = folderLayout.dropOk(DragSource.Drawer(c), DropTarget.HomeCell(0, 0, 0))
        assertEquals(listOf(a, b, c), (three.items.single() as FolderItem).apps)
    }

    @Test
    fun draggingLastButOneAppOutOfFolderDissolvesIt() {
        val folder = Layout(columns = 5, rows = 5, dock = List(5) { null })
            .dropOk(DragSource.Drawer(a), DropTarget.HomeCell(0, 0, 0))
            .dropOk(DragSource.Drawer(b), DropTarget.HomeCell(0, 0, 0))
        val folderId = folder.items.single().id
        val result = folder.dropOk(DragSource.Folder(folderId, b), DropTarget.HomeCell(0, 4, 4))
        assertEquals(2, result.items.size)
        assertEquals(a, (result.items.first { it.id == folderId } as AppItem).app)
    }

    @Test
    fun widgetCannotBeDroppedOverOtherItems() {
        val layout = Layout(columns = 5, rows = 5, dock = List(5) { null })
            .dropOk(DragSource.Drawer(a), DropTarget.HomeCell(0, 1, 1))
            .addWidget(7, "w/.P", 0, 2, 2, preferredPage = 0)
        val widget = layout.items.filterIsInstance<WidgetItem>().single()
        assertEquals(CellRect(0, 2, 0, 2, 2), widget.rect)
        assertNull(layout.drop(DragSource.Home(widget.id), DropTarget.HomeCell(0, 0, 0)))
        assertNull(layout.drop(DragSource.Home(widget.id), DropTarget.HomeCell(0, 4, 0)))
        assertNotNull(layout.drop(DragSource.Home(widget.id), DropTarget.HomeCell(0, 3, 3)))
    }

    @Test
    fun dropOnNewPageAddsPageAndEmptyPagesAreTrimmed() {
        val twoPages = Layout(columns = 5, rows = 5, dock = List(5) { null }).dropOk(DragSource.Drawer(a), DropTarget.HomeCell(1, 0, 0))
        assertEquals(2, twoPages.pageCount)
        val id = twoPages.items.single().id
        val back = twoPages.dropOk(DragSource.Home(id), DropTarget.HomeCell(0, 0, 0))
        assertEquals(1, back.pageCount)
        assertNull(Layout(columns = 5, rows = 5, dock = List(5) { null }).drop(DragSource.Drawer(a), DropTarget.HomeCell(2, 0, 0)))
    }

    @Test
    fun middlePageIsRemovedWhenEmptied() {
        val layout = Layout(columns = 5, rows = 5, dock = List(5) { null })
            .dropOk(DragSource.Drawer(a), DropTarget.HomeCell(1, 0, 0))
            .dropOk(DragSource.Drawer(b), DropTarget.HomeCell(2, 0, 0))
        val idA = layout.items.first { (it as AppItem).app == a }.id
        val trimmed = layout.dropOk(DragSource.Home(idA), DropTarget.Remove)
        assertEquals(2, trimmed.pageCount)
        assertEquals(1, trimmed.items.single().rect.page)
    }

    @Test
    fun dockMovesAppsAndMakesFoldersOnOccupiedSlots() {
        val dock = Layout(columns = 5, rows = 5, dock = List(5) { null }).dropOk(DragSource.Drawer(a), DropTarget.DockSlot(0))
            .dropOk(DragSource.Drawer(b), DropTarget.DockSlot(1))
        assertEquals(listOf(a, c), dock.dropOk(DragSource.Drawer(c), DropTarget.DockSlot(0)).dockFolderAt(0)!!.apps)
        val moved = dock.dropOk(DragSource.Dock(0), DropTarget.DockSlot(3))
        assertEquals(listOf(null, b, null, a, null), moved.dock)
        val toHome = dock.dropOk(DragSource.Dock(1), DropTarget.HomeCell(0, 0, 0))
        assertEquals(listOf(a, null, null, null, null), toHome.dock)
        assertEquals(b, (toHome.items.single() as AppItem).app)
    }

    @Test
    fun removeFromDrawerIsRejected() {
        assertNull(Layout(columns = 5, rows = 5, dock = List(5) { null }).drop(DragSource.Drawer(a), DropTarget.Remove))
    }

    @Test
    fun resizeRespectsBoundsAndNeighbours() {
        val layout = Layout(columns = 5, rows = 5, dock = List(5) { null })
            .addWidget(1, "w/.P", 0, 2, 1, preferredPage = 0)
            .dropOk(DragSource.Drawer(a), DropTarget.HomeCell(0, 0, 2))
        val id = layout.items.first { it is WidgetItem }.id
        assertNotNull(layout.resize(id, CellRect(0, 0, 0, 5, 2)))
        assertNull(layout.resize(id, CellRect(0, 0, 0, 2, 3)))
        assertNull(layout.resize(id, CellRect(0, 0, 0, 6, 1)))
    }

    @Test
    fun widgetGoesToNextPageWhenFull() {
        var layout = Layout(columns = 5, rows = 5, dock = List(5) { null })
        repeat(25) { i -> layout = layout.dropOk(DragSource.Drawer(AppKey("p$i", "c", 0)), DropTarget.HomeCell(0, i % 5, i / 5)) }
        val withWidget = layout.addWidget(3, "w/.P", 0, 4, 2, preferredPage = 0)
        assertEquals(2, withWidget.pageCount)
        assertEquals(1, withWidget.items.filterIsInstance<WidgetItem>().single().rect.page)
    }

    @Test
    fun uninstallRemovesAppEverywhereButOnlyForThatUser() {
        val layout = Layout(columns = 5, rows = 5, dock = List(5) { null })
            .dropOk(DragSource.Drawer(a), DropTarget.DockSlot(0))
            .dropOk(DragSource.Drawer(work), DropTarget.HomeCell(0, 0, 0))
            .dropOk(DragSource.Drawer(b), DropTarget.HomeCell(0, 1, 0))
            .dropOk(DragSource.Drawer(a), DropTarget.HomeCell(0, 1, 0))
            .addWidget(9, "com.a/com.a.Widget", 0, 2, 2, preferredPage = 0)
        val result = layout.removePackage("com.a", 0)
        assertEquals(null, result.dock[0])
        assertEquals(setOf<Int>(), result.widgetIds())
        assertEquals(2, result.items.size)
        assertTrue(result.items.any { it is AppItem && it.app == work })
        assertTrue(result.items.any { it is AppItem && it.app == b })
    }

    @Test
    fun pinnedAppsKeepUserOrderAndCanBeReordered() {
        val pinned = Layout(columns = 5, rows = 5, dock = List(5) { null }).pin(a).pin(b).pin(c).pin(a)
        assertEquals(listOf(a, b, c), pinned.drawerPinned)
        assertEquals(listOf(b, c, a), pinned.movePinned(a, 5).drawerPinned)
        assertEquals(listOf(c, a, b), pinned.movePinned(c, 0).drawerPinned)
        assertEquals(listOf(a, c, b), pinned.dropOk(DragSource.Drawer(c), DropTarget.PinnedSlot(1)).drawerPinned)
        assertEquals(listOf(a, c), pinned.unpin(b).drawerPinned)
    }

    @Test
    fun onlyPinnedDrawerAppsCanBeReordered() {
        val pinned = Layout(columns = 5, rows = 5, dock = List(5) { null }).pin(a)
        assertNull(pinned.drop(DragSource.Drawer(b), DropTarget.PinnedSlot(0)))
        assertNull(pinned.drop(DragSource.Dock(0), DropTarget.PinnedSlot(0)))
    }

    @Test
    fun uninstallUnpinsApp() {
        val pinned = Layout(columns = 5, rows = 5, dock = List(5) { null }).pin(a).pin(work).pin(b)
        assertEquals(listOf(work, b), pinned.removePackage("com.a", 0).drawerPinned)
    }

    @Test
    fun homeAppsIncludeFoldersAndDock() {
        val layout = Layout(columns = 5, rows = 5, dock = List(5) { null })
            .dropOk(DragSource.Drawer(a), DropTarget.HomeCell(0, 0, 0))
            .dropOk(DragSource.Drawer(b), DropTarget.HomeCell(0, 0, 0)) // folder a+b
            .dropOk(DragSource.Drawer(c), DropTarget.DockSlot(2))
        assertEquals(setOf(a, b, c), layout.homeApps())
        assertEquals(emptySet<AppKey>(), Layout(columns = 5, rows = 5, dock = List(5) { null }).homeApps())
    }

    @Test
    fun hideAndShowInDrawer() {
        val hidden = Layout(columns = 5, rows = 5, dock = List(5) { null }).hideInDrawer(a).hideInDrawer(a).hideInDrawer(b)
        assertEquals(listOf(a, b), hidden.drawerHidden)
        assertEquals(listOf(b), hidden.showInDrawer(a).drawerHidden)
    }

    @Test
    fun makingAppSecretRemovesItEverywhereElse() {
        val layout = Layout(columns = 5, rows = 5, dock = List(5) { null })
            .dropOk(DragSource.Drawer(a), DropTarget.HomeCell(0, 0, 0))
            .dropOk(DragSource.Drawer(b), DropTarget.HomeCell(0, 0, 0)) // folder a+b
            .dropOk(DragSource.Drawer(a), DropTarget.DockSlot(1))
            .pin(a)
            .hideInDrawer(a)
        val secret = layout.makeSecret(a)
        assertEquals(listOf(a), secret.secretApps)
        assertEquals(setOf(b), secret.homeApps()) // folder dissolved into b, dock slot cleared
        assertEquals(emptyList<AppKey>(), secret.drawerPinned)
        assertEquals(emptyList<AppKey>(), secret.drawerHidden)
        assertNull(secret.drop(DragSource.Drawer(a), DropTarget.HomeCell(0, 3, 3)))
        assertEquals(emptyList<AppKey>(), secret.revealSecret(a).secretApps)
    }

    @Test
    fun uninstallForgetsHiddenAndSecretApps() {
        val layout = Layout(columns = 5, rows = 5, dock = List(5) { null }).hideInDrawer(a).makeSecret(b)
        val cleaned = layout.removePackage("com.a", 0).removePackage(b.packageName, b.userSerial)
        assertEquals(emptyList<AppKey>(), cleaned.drawerHidden)
        assertEquals(emptyList<AppKey>(), cleaned.secretApps)
    }

    @Test
    fun layoutWithoutPinnedFieldStillLoads() {
        val old = """{"pageCount":1,"items":[],"dock":[null,null,null,null,null],"nextId":1}"""
        val json = Json { ignoreUnknownKeys = true }
        val loaded = json.decodeFromString(Layout.serializer(), old)
        assertEquals(emptyList<AppKey>(), loaded.drawerPinned)
        assertEquals(true, loaded.hideHomeApps)
        assertEquals(emptyList<AppKey>(), loaded.secretApps)
    }

    @Test
    fun layoutSurvivesJsonRoundTrip() {
        val layout = Layout(columns = 5, rows = 5, dock = List(5) { null })
            .dropOk(DragSource.Drawer(a), DropTarget.HomeCell(0, 0, 0))
            .dropOk(DragSource.Drawer(b), DropTarget.HomeCell(0, 0, 0))
            .addWidget(5, "w/.P", 0, 2, 2, preferredPage = 0)
            .dropOk(DragSource.Drawer(c), DropTarget.DockSlot(4))
            .pin(b)
        val json = Json { ignoreUnknownKeys = true }
        val text = json.encodeToString(Layout.serializer(), layout)
        assertEquals(layout, json.decodeFromString(Layout.serializer(), text))
    }
}
