package eu.clearlauncher.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class LookResetTest {
    private val a = AppKey("com.a", "com.a.Main", 0)

    private val changed = Appearance(
        iconShape = IconShape.Circle,
        home = IconStyle(sizePercent = 130, labels = true),
        dockLabels = true,
        pageIndicator = true,
        drawerSameAsHome = false,
        drawer = DrawerStyle(columns = 6, icons = IconStyle(80, false), iconShape = IconShape.Square),
        drawerKeyboard = true,
        dock = DockStyle(enabled = false, followGrid = false, places = 6, iconPercent = 70, background = true),
        folder = FolderStyle(preview = FolderPreview.Stack, color = PanelColor.Dark, opacity = 40, columns = 6),
    )
    private val home = AppItem(1, CellRect(0, 4, 6), a)
    private val layout = Layout(columns = 6, rows = 7, dock = List(6) { null }, items = listOf(home), nextId = 2, appearance = changed)
    private val defaults = Appearance()

    @Test
    fun homeResetRestoresGridIconsAndPageIndicatorOnly() {
        val reset = layout.resetHomeLook(layout)
        assertEquals(GRID_COLUMNS, reset.columns)
        assertEquals(GRID_ROWS, reset.rows)
        assertEquals(defaults.home, reset.appearance.home)
        assertEquals(defaults.iconShape, reset.appearance.iconShape)
        assertEquals(defaults.pageIndicator, reset.appearance.pageIndicator)
        assertEquals(changed.dock, reset.appearance.dock)
        assertEquals(changed.folder, reset.appearance.folder)
        assertEquals(changed.drawer, reset.appearance.drawer)
        // The app outside the smaller grid is still on the homescreen.
        assertEquals(listOf(a), reset.items.map { (it as AppItem).app })
    }

    @Test
    fun dockResetRestoresDockStyleAndPlaces() {
        val reset = layout.resetDockLook(layout)
        assertEquals(defaults.dock, reset.appearance.dock)
        assertEquals(defaults.dockLabels, reset.appearance.dockLabels)
        assertEquals(6, reset.dock.size) // follows the 6-column grid again
        assertEquals(changed.home, reset.appearance.home)
    }

    @Test
    fun folderResetRestoresFolderStyleOnly() {
        val reset = layout.resetFolderLook()
        assertEquals(defaults.folder, reset.appearance.folder)
        assertEquals(changed.copy(folder = defaults.folder), reset.appearance)
    }

    @Test
    fun drawerLookResetKeepsPinnedAndHiddenApps() {
        val withApps = layout.copy(drawerPinned = listOf(a), drawerHidden = listOf(a))
        val reset = withApps.resetDrawerLook()
        assertEquals(defaults.drawerSameAsHome, reset.appearance.drawerSameAsHome)
        assertEquals(defaults.drawer, reset.appearance.drawer)
        assertEquals(defaults.drawerKeyboard, reset.appearance.drawerKeyboard)
        assertEquals(listOf(a), reset.drawerPinned)
        assertEquals(listOf(a), reset.drawerHidden)
    }
}
