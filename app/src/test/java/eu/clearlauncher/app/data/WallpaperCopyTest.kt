package eu.clearlauncher.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperCopyTest {
    @Test
    fun onlyACopyOfThisVeryWallpaperCounts() {
        assertEquals(WallpaperState.Current, wallpaperState(live = false, id = 31, copyId = 31))
        assertEquals(WallpaperState.Changed, wallpaperState(live = false, id = 32, copyId = 31))
        assertEquals(WallpaperState.Changed, wallpaperState(live = false, id = 32, copyId = null))
    }

    @Test
    fun anUnknownNumberNeverMatches() {
        assertEquals(WallpaperState.Changed, wallpaperState(live = false, id = 0, copyId = 0))
        assertEquals(WallpaperState.Changed, wallpaperState(live = false, id = -1, copyId = -1))
    }

    @Test
    fun aLiveWallpaperHasNoCopy() {
        assertEquals(WallpaperState.Live, wallpaperState(live = true, id = 31, copyId = 31))
    }

    @Test
    fun theHintComesOncePerChangeAndOnlyForGlass() {
        val changed = WallpaperStatus(WallpaperState.Changed, id = 32, copyId = 31)
        assertTrue(showWallpaperHint(changed, usesGlass = true, dismissedId = 31))
        assertFalse("swiped away", showWallpaperHint(changed, usesGlass = true, dismissedId = 32))
        assertFalse("no glass", showWallpaperHint(changed, usesGlass = false, dismissedId = 31))
        assertFalse(showWallpaperHint(changed.copy(state = WallpaperState.Live), usesGlass = true, dismissedId = 31))
        assertFalse(showWallpaperHint(changed.copy(state = WallpaperState.Current), usesGlass = true, dismissedId = 31))
        assertFalse("not read yet", showWallpaperHint(null, usesGlass = true, dismissedId = 31))
    }
}
