package eu.clearlauncher.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GlobalIconsTest {
    private val global = GlobalIcons(sizePercent = 120, shape = IconShape.Squircle, labels = true)
    private val own = Appearance(
        icons = global,
        iconShape = IconShape.Circle,
        home = IconStyle(sizePercent = 80, labels = false),
        dockLabels = false,
        drawerSameAsHome = false,
        drawer = DrawerStyle(columns = 6, icons = IconStyle(70, false), iconShape = IconShape.Square),
        dock = DockStyle(iconPercent = 90, background = true),
    )

    @Test
    fun applyingSetsHomeDockAndOwnDrawer() {
        val a = own.withGlobalIcons()
        assertEquals(IconStyle(120, true), a.home)
        assertEquals(IconShape.Squircle, a.iconShape)
        assertNull(a.dock.iconPercent) // follows the homescreen again
        assertEquals(true, a.dockLabels)
        assertEquals(IconStyle(120, true), a.drawer.icons)
        assertEquals(IconShape.Squircle, a.drawer.iconShape)
        // Everything else stays.
        assertEquals(6, a.drawer.columns)
        assertEquals(false, a.drawerSameAsHome)
        assertEquals(true, a.dock.background)
        assertEquals(global, a.icons)
    }

    @Test
    fun drawerFollowingHomeStaysSo() {
        val a = own.copy(drawerSameAsHome = true).withGlobalIcons()
        assertEquals(true, a.drawerSameAsHome)
        assertEquals(own.drawer, a.drawer)
    }

    @Test
    fun resetRestoresOnlyGlobalIcons() {
        val layout = Layout(columns = 4, rows = 8, dock = List(4) { null }, appearance = own)
        val reset = layout.resetGlobalIcons()
        assertEquals(GlobalIcons(), reset.appearance.icons)
        assertEquals(own.copy(icons = GlobalIcons()), reset.appearance)
    }
}
