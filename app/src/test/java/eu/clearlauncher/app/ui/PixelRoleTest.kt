package eu.clearlauncher.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** The tones of the Pixel Launcher (AOSP Launcher3 res/values-v31/colors.xml). */
class PixelRoleTest {
    @Test
    fun menuIsAccent2LightAndNeutral2Dark() {
        assertEquals(android.R.color.system_accent2_50, PixelRole.Menu.light)
        assertEquals(android.R.color.system_neutral2_800, PixelRole.Menu.dark)
    }

    @Test
    fun menuRowsAndHighlight() {
        assertEquals(android.R.color.system_neutral2_100, PixelRole.MenuRow.light)
        assertEquals(android.R.color.system_neutral1_900, PixelRole.MenuRow.dark)
        assertEquals(android.R.color.system_neutral2_300, PixelRole.MenuHighlight.light)
        assertEquals(android.R.color.system_neutral2_700, PixelRole.MenuHighlight.dark)
    }

    @Test
    fun foldersAreTintedLikeTheMenu() {
        assertEquals(PixelRole.Menu.light, PixelRole.Folder.light)
        assertEquals(PixelRole.Menu.dark, PixelRole.Folder.dark)
    }
}
