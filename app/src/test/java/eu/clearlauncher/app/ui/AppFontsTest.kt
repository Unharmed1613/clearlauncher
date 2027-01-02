package eu.clearlauncher.app.ui

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import eu.clearlauncher.app.model.AppFont
import eu.clearlauncher.app.ui.theme.bundledFamily
import eu.clearlauncher.app.ui.theme.fontWeights
import eu.clearlauncher.app.ui.theme.withFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AppFontsTest {
    @Test
    fun weightsStayInsideTheFont() {
        assertEquals(listOf(400, 500, 600, 700), fontWeights(400..700))
        assertEquals(listOf(300, 400, 500, 600, 700), fontWeights(100..900))
    }

    @Test
    fun systemFontChangesNothing() {
        val t = Typography()
        assertSame(t, t.withFamily(null))
        assertNull(AppFont.System.bundledFamily())
    }

    @Test
    fun everyStyleGetsTheFamily() {
        val t = Typography().withFamily(FontFamily.Serif)
        val all = listOf(
            t.displayLarge, t.displayMedium, t.displaySmall, t.headlineLarge, t.headlineMedium, t.headlineSmall,
            t.titleLarge, t.titleMedium, t.titleSmall, t.bodyLarge, t.bodyMedium, t.bodySmall,
            t.labelLarge, t.labelMedium, t.labelSmall,
        )
        assertTrue(all.all { it.fontFamily == FontFamily.Serif })
    }
}
