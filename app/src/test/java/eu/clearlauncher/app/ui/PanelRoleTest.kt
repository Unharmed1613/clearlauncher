package eu.clearlauncher.app.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import eu.clearlauncher.app.ui.theme.ClearDark
import eu.clearlauncher.app.ui.theme.ClearLight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The launcher's panels in the shared colours of the clear apps. */
class PanelRoleTest {
    private val schemes = listOf(ClearLight, ClearDark)

    @Test
    fun foldersLookLikeTheMenu() = schemes.forEach { assertEquals(PanelRole.Menu.of(it), PanelRole.Folder.of(it)) }

    @Test
    fun buttonsStandOutFromTheMenu() = schemes.forEach { assertNotEquals(PanelRole.Menu.of(it), PanelRole.MenuRow.of(it)) }

    @Test
    fun textIsReadableOnEveryPanel() = schemes.forEach { scheme: ColorScheme ->
        (PanelRole.entries.map { it.of(scheme) } + scheme.background).forEach { panel ->
            listOf(scheme.onSurface, scheme.onSurfaceVariant, scheme.primary, scheme.error).forEach { text ->
                assertTrue("$text on $panel", contrast(text, panel) >= 4.5f)
            }
        }
    }

    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }
}
