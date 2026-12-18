package eu.clearlauncher.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class DrawerResetTest {
    private val a = AppKey("com.a", "com.a.Main", 0)
    private val b = AppKey("com.b", "com.b.Main", 0)
    private val c = AppKey("com.c", "com.c.Main", 0)

    @Test
    fun resetDrawerClearsPinnedHiddenSecretAndSortsAlphabetically() {
        val home = AppItem(1, CellRect(0, 0, 0), a)
        val layout = Layout(
            items = listOf(home),
            drawerPinned = listOf(a),
            drawerHidden = listOf(b),
            secretApps = listOf(c),
            drawerSort = DrawerSort.MostUsed,
        )
        val reset = layout.resetDrawer()
        assertEquals(emptyList<AppKey>(), reset.drawerPinned)
        assertEquals(emptyList<AppKey>(), reset.drawerHidden)
        assertEquals(emptyList<AppKey>(), reset.secretApps)
        assertEquals(DrawerSort.Alphabetical, reset.drawerSort)
        // The homescreen stays as it is.
        assertEquals(listOf(home), reset.items)
    }

    @Test
    fun resetDrawerLookClearsBottomAndScrollbar() {
        val layout = Layout(appearance = Appearance(drawerFromBottom = true, drawerScrollbar = true))
        val reset = layout.resetDrawerLook()
        assertEquals(false, reset.appearance.drawerFromBottom)
        assertEquals(false, reset.appearance.drawerScrollbar)
    }

    @Test
    fun resetDrawerLookKeepsSearchContacts() {
        val layout = Layout(searchContacts = true)
        assertEquals(true, layout.resetDrawerLook().searchContacts)
        assertEquals(true, layout.resetDrawer().searchContacts)
    }
}
