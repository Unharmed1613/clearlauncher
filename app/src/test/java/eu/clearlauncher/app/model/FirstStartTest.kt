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
