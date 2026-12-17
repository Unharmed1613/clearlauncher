package eu.clearlauncher.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UndoTest {
    private val a = AppKey("com.a", "com.a.Main", 0)
    private val b = AppKey("com.b", "com.b.Main", 0)
    private val c = AppKey("com.c", "com.c.Main", 0)
    private val d = AppKey("com.d", "com.d.Main", 0)

    private val homeApp = AppItem(1, CellRect(0, 1, 2), a)
    private val homeFolder = FolderItem(2, CellRect(0, 0, 0), "Tools", listOf(b, c))
    private val widget = WidgetItem(3, CellRect(1, 0, 0, 4, 2), appWidgetId = 42, provider = "com.w/com.w.Provider", userSerial = 0)
    private val weather = BuiltinWidgetItem(4, CellRect(0, 0, 3, 4, 2), BuiltinKind.Weather, WeatherPlace.Fixed("Berlin", 52.5, 13.4))
    private val pageTwoApp = AppItem(5, CellRect(2, 0, 0), d)
    private val dockFolder = FolderItem(6, CellRect(DOCK_PAGE, 2, 0), "Mein Ordner", listOf(c, d))

    private val before = Layout(
        columns = 4,
        rows = 6,
        pageCount = 3,
        items = listOf(homeApp, homeFolder, widget, weather, pageTwoApp),
        dock = listOf(a, b, null, null),
        dockFolders = listOf(dockFolder),
        nextId = 7,
        dockInitialized = true,
        drawerPinned = listOf(b),
    )

    /** Each step must change the layout and be undone to exactly [before]. */
    private fun undoes(kind: UndoKind, step: (Layout) -> Layout?): Pair<UndoOffer, Layout> {
        val after = step(before)!!
        assertNotEquals(before, after)
        val offer = UndoOffer(kind, "name", before, after)
        assertEquals(before, offer.restore(after))
        return offer to after
    }

    @Test
    fun appFromHomescreen() {
        val (offer, after) = undoes(UndoKind.Removed) { it.drop(DragSource.Home(homeApp.id), DropTarget.Remove) }
        assertNull(after.item(homeApp.id))
        assertTrue(offer.heldWidgets().isEmpty())
    }

    @Test
    fun folderFromHomescreen() {
        val (_, after) = undoes(UndoKind.Removed) { it.drop(DragSource.Home(homeFolder.id), DropTarget.Remove) }
        assertNull(after.folder(homeFolder.id))
    }

    @Test
    fun appFromFolderTurnsTwoAppFolderIntoApp() {
        val (_, after) = undoes(UndoKind.Removed) { it.drop(DragSource.Folder(homeFolder.id, b), DropTarget.Remove) }
        assertEquals(AppItem(homeFolder.id, homeFolder.rect, c), after.item(homeFolder.id))
    }

    @Test
    fun appFromDock() {
        val (_, after) = undoes(UndoKind.Removed) { it.drop(DragSource.Dock(0), DropTarget.Remove) }
        assertNull(after.dock[0])
    }

    @Test
    fun namedFolderFromDockComesBackWithNameAppsAndPlace() {
        val (offer, after) = undoes(UndoKind.Removed) { it.drop(DragSource.Dock(2), DropTarget.Remove) }
        assertTrue(after.dockFolders.isEmpty())
        val back = offer.restore(after)!!.dockFolderAt(2)!!
        assertEquals("Mein Ordner", back.name)
        assertEquals(listOf(c, d), back.apps)
        assertEquals(CellRect(DOCK_PAGE, 2, 0), back.rect)
    }

    @Test
    fun foreignWidgetIsHeldUntilTheOfferEnds() {
        val (offer, after) = undoes(UndoKind.Removed) { it.removeItem(widget.id) }
        assertEquals(setOf(42), offer.heldWidgets())
        // The widget was alone on page 1: the page went with it and comes back.
        assertEquals(2, after.pageCount)
    }

    @Test
    fun ownWeatherWidgetWithItsPlace() {
        val (offer, after) = undoes(UndoKind.Removed) { it.removeItem(weather.id) }
        assertEquals(weather, offer.restore(after)!!.item(weather.id))
        assertTrue(offer.heldWidgets().isEmpty())
    }

    @Test
    fun pageWithContent() {
        val (offer, after) = undoes(UndoKind.PageRemoved) { it.removePage(1) }
        assertEquals(setOf(42), offer.heldWidgets())
        assertEquals(1, after.item(pageTwoApp.id)!!.rect.page)
    }

    @Test
    fun addedTakesAllBack() {
        val (offer, after) = undoes(UndoKind.Added) { it.addAppsToHome(listOf(AppKey("com.x", "com.x.Main", 0), AppKey("com.y", "com.y.Main", 0)), 0) }
        assertEquals(before.items.size + 2, after.items.size)
        assertEquals(before, offer.restore(after))
    }

    @Test
    fun hideInDrawer() {
        undoes(UndoKind.Hidden) { it.hideInDrawer(c) }
    }

    @Test
    fun makeSecretRemovesTheAppEverywhereAndBringsItBack() {
        val (_, after) = undoes(UndoKind.Secret) { it.makeSecret(b) }
        assertEquals(listOf(b), after.secretApps)
    }

    @Test
    fun noRestoreOnceSomethingElseChanged() {
        val (offer, after) = undoes(UndoKind.Removed) { it.drop(DragSource.Home(homeApp.id), DropTarget.Remove) }
        assertNull(offer.restore(after.copy(drawerSort = DrawerSort.NewestFirst)))
    }

    // The store's rules: one offer, widgets released only when it ends.

    private val released = mutableListOf<Set<Int>>()
    private fun store() = UndoableLayout(before) { released += it }

    @Test
    fun removedWidgetIsReleasedOnlyWhenTheOfferIsDismissed() {
        val store = store()
        assertTrue(store.updateUndoable(UndoKind.Removed, "Widget") { it.removeItem(widget.id) })
        assertTrue(released.isEmpty())
        store.dismissUndo()
        assertEquals(listOf(setOf(42)), released)
        assertNull(store.undo.value)
    }

    @Test
    fun undoBringsTheWidgetBackAndReleasesNothing() {
        val store = store()
        store.updateUndoable(UndoKind.PageRemoved, null, page = 1) { it.removePage(1) }
        val offer = store.undo()
        assertEquals(1, offer!!.page)
        assertEquals(before, store.layout.value)
        assertNull(store.undo.value)
        store.dismissUndo()
        assertTrue(released.isEmpty())
    }

    @Test
    fun aNewOfferEndsTheOldOneAndReleasesItsWidget() {
        val store = store()
        store.updateUndoable(UndoKind.Removed, "Widget") { it.removeItem(widget.id) }
        store.updateUndoable(UndoKind.Hidden, "C") { it.hideInDrawer(c) }
        assertEquals(listOf(setOf(42)), released)
        assertEquals(UndoKind.Hidden, store.undo.value!!.kind)
    }

    @Test
    fun uninstallWhileTheBarShowsEndsItAndUndoOverwritesNothing() {
        val store = store()
        store.updateUndoable(UndoKind.Removed, "Widget") { it.removeItem(widget.id) }
        assertTrue(store.removePackage("com.d", 0))
        assertNull(store.undo.value)
        assertEquals(listOf(setOf(42)), released)
        val afterUninstall = store.layout.value
        assertNull(store.undo())
        assertEquals(afterUninstall, store.layout.value)
    }

    @Test
    fun uninstallOfTheRemovedAppEndsTheOfferThoughTheLayoutStaysTheSame() {
        // com.a only on the homescreen: once removed, uninstalling it changes nothing in the layout.
        val start = before.copy(dock = listOf(null, b, null, null))
        val store = UndoableLayout(start) { released += it }
        store.updateUndoable(UndoKind.Removed, "A") { it.drop(DragSource.Home(homeApp.id), DropTarget.Remove) }
        val after = store.layout.value
        assertTrue(!store.removePackage("com.a", 0))
        assertNull(store.undo.value)
        assertNull(store.undo())
        assertEquals(after, store.layout.value)
        assertNull(store.layout.value.item(homeApp.id))
    }

    @Test
    fun uninstallOfARemovedWidgetsProviderEndsTheOfferAndReleasesIt() {
        val store = store()
        store.updateUndoable(UndoKind.Removed, "Widget") { it.removeItem(widget.id) }
        val after = store.layout.value
        assertTrue(!store.removePackage("com.w", 0))
        assertEquals(after, store.layout.value)
        assertNull(store.undo.value)
        assertNull(store.undo())
        assertEquals(after, store.layout.value)
        assertEquals(listOf(setOf(42)), released)
    }

    @Test
    fun restoredBackupEndsTheOffer() {
        val store = store()
        store.updateUndoable(UndoKind.Removed, "A") { it.drop(DragSource.Home(homeApp.id), DropTarget.Remove) }
        val backup = Layout(items = listOf(AppItem(1, CellRect(0, 0, 0), d)), dockInitialized = true)
        store.update { backup }
        assertNull(store.undo.value)
        assertNull(store.undo())
        assertEquals(backup, store.layout.value)
        // The backup's layout has no widget 42: it was released with the replaced layout's.
        assertEquals(setOf(42), released.flatten().toSet())
    }

    @Test
    fun anUpdateThatChangesNothingKeepsTheOffer() {
        val store = store()
        store.updateUndoable(UndoKind.Removed, "Widget") { it.removeItem(widget.id) }
        assertTrue(!store.update { it })
        assertTrue(!store.update { null })
        assertEquals(UndoKind.Removed, store.undo.value!!.kind)
        assertTrue(released.isEmpty())
    }

    @Test
    fun aStepThatChangesNothingKeepsTheOldOffer() {
        val store = store()
        store.updateUndoable(UndoKind.Hidden, "C") { it.hideInDrawer(c) }
        assertTrue(!store.updateUndoable(UndoKind.Hidden, "C") { it.hideInDrawer(c) })
        assertEquals(UndoKind.Hidden, store.undo.value!!.kind)
        assertTrue(!store.updateUndoable(UndoKind.Removed, "X") { null })
        assertEquals(UndoKind.Hidden, store.undo.value!!.kind)
    }
}
