package eu.clearlauncher.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class WallpaperTargetTest {
    @Test
    fun flagsMatchWallpaperManager() {
        // WallpaperManager.FLAG_SYSTEM = 1, FLAG_LOCK = 2
        assertEquals(1, WallpaperTarget.Home.flags)
        assertEquals(2, WallpaperTarget.Lock.flags)
        assertEquals(3, WallpaperTarget.Both.flags)
    }
}
