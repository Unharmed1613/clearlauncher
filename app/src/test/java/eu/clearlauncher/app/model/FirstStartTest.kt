package eu.clearlauncher.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirstStartTest {
    private val phone = AppKey("phone", "Main", 0)
    private val own = AppKey("eu.clearlauncher.app", "Main", 0)
    private val dock = listOf(phone, null, null, null)

    @Test
    fun firstStartPlacesClockAboveWeatherFillsTheDockAndPinsClearlauncher() {
        val layout = Layout().firstStart(dock, own)!!
        val widgets = layout.items.map { it as BuiltinWidgetItem }
        assertEquals(listOf(BuiltinKind.Clock, BuiltinKind.Weather), widgets.map { it.kind })
        assertEquals(listOf(CellRect(0, 0, 0, 4, 2), CellRect(0, 0, 2, 4, 2)), widgets.map { it.rect })
        assertTrue(widgets.first().onGlass)
        assertEquals(2, widgets.map { it.id }.toSet().size)
        assertEquals(1, layout.pageCount)
        assertEquals(dock, layout.dock)
        assertEquals(listOf(own), layout.drawerPinned)
        assertTrue(layout.dockInitialized)
    }

    @Test
    fun everydayAppsStandInOneRowAboveTheDock() {
        val apps = listOf("calendar", "maps", "photos", "calculator").map { AppKey(it, "Main", 0) }
        val layout = Layout().firstStart(dock, own, apps)!!
        val placed = layout.items.filterIsInstance<AppItem>()
        assertEquals(apps, placed.map { it.app })
        assertEquals((0..3).map { CellRect(0, it, layout.rows - 1) }, placed.map { it.rect })
        assertEquals(layout.items.size, layout.items.map { it.id }.toSet().size)
        assertTrue(layout.items.all { it.id < layout.nextId })
    }

    @Test
    fun missingOrDoubleAppsLeaveNoGapAboveTheDock() {
        val maps = AppKey("maps", "Main", 0)
        val photos = AppKey("photos", "Main", 0)
        val layout = Layout().firstStart(dock, own, listOf(null, maps, phone, maps, photos))!!
        val placed = layout.items.filterIsInstance<AppItem>()
        assertEquals(listOf(maps, photos), placed.map { it.app })
        assertEquals(listOf(0, 1), placed.map { it.rect.x })
    }

    @Test
    fun laterStartsChangeNothing() {
        // Widgets and pins the user removed must not come back.
        assertNull(Layout(dockInitialized = true).firstStart(dock, own))
    }

    @Test
    fun firstStartWithoutOwnAppPinsNothing() {
        assertEquals(emptyList<AppKey>(), Layout().firstStart(dock, null)!!.drawerPinned)
    }

    @Test
    fun allIconsStartAsSquircles() {
        val layout = Layout()
        assertEquals(IconShape.Squircle, layout.appearance.icons.shape)
        assertEquals(IconShape.Squircle, layout.appearance.iconShape)
        assertEquals(IconShape.Squircle, layout.drawerStyle().iconShape)
    }

    @Test
    fun dockStartsWithABackgroundInTheValuesOfTheGlass() {
        val a = Layout().appearance
        assertTrue(a.dock.background)
        assertEquals(a.glass.tint, a.dock.backgroundColor)
        assertEquals(a.glass.tintOpacity, a.dock.backgroundOpacity)
    }

    @Test
    fun drawerStartsWithLabelsButLooksLikeTheHomescreenOtherwise() {
        val layout = Layout()
        val drawer = layout.drawerStyle()
        assertTrue(drawer.icons.labels)
        assertFalse(layout.appearance.home.labels)
        assertEquals(layout.columns, drawer.columns)
        assertEquals(layout.appearance.home.sizePercent, drawer.icons.sizePercent)
        assertEquals(layout.appearance.iconShape, drawer.iconShape)
    }
}
