package eu.clearlauncher.app.ui

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LargeTextAndUndoPlaceTest {
    @Test
    fun undoBarStaysAboveTheSearchFieldOfTheDrawerFromTheBottom() {
        assertTrue(undoDrawerRoom(fromBottom = true) > DrawerHeaderHeight)
    }

    @Test
    fun undoBarKeepsItsPlaceInTheNormalDrawer() {
        assertEquals(16.dp, undoDrawerRoom(fromBottom = false))
    }

    @Test
    fun wallpaperHintStacksOnlyWithLargeText() {
        assertFalse(stacksWallpaperHint(1f))
        assertFalse(stacksWallpaperHint(1.15f))
        assertTrue(stacksWallpaperHint(1.3f))
        assertTrue(stacksWallpaperHint(2f))
    }
}
