package eu.clearlauncher.app.data

import eu.clearlauncher.app.model.Appearance
import eu.clearlauncher.app.model.IconBackground
import eu.clearlauncher.app.model.Layout
import eu.clearlauncher.app.model.resetGlobalIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IconBackgroundTest {
    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF000000.toInt()
    private val spotifyGreen = 0xFF1ED760.toInt()
    private val romeoBlue = 0xFF12BFFF.toInt()

    private fun logo(vararg parts: Pair<Int, Int>) = parts.flatMap { (color, count) -> List(count) { color } }.toIntArray()

    @Test
    fun colouredLogosStandOutOnWhiteAndBlack() {
        for (color in listOf(spotifyGreen, romeoBlue)) {
            assertTrue(logoStandsOut(logo(color to 100, 0 to 300), white))
            assertTrue(logoStandsOut(logo(color to 100, 0 to 300), black))
        }
    }

    @Test
    fun whiteLogoVanishesOnWhiteOnly() {
        assertFalse(logoStandsOut(logo(white to 100, 0 to 300), white))
        assertTrue(logoStandsOut(logo(white to 100, 0 to 300), black))
    }

    @Test
    fun smallAccentDoesNotSaveAWhiteLogo() {
        assertFalse(logoStandsOut(logo(white to 90, spotifyGreen to 10, 0 to 300), white))
    }

    @Test
    fun emptyLogoDoesNotStandOut() {
        assertFalse(logoStandsOut(logo(0 to 400), white))
        // A faint shadow is no logo either.
        assertFalse(logoStandsOut(logo(0x30000000 to 400), white))
    }

    @Test
    fun settingReachesTheIconsAndResets() {
        val layout = Layout(appearance = Appearance(iconBackground = IconBackground.White))
        assertEquals(IconBackground.White, layout.iconSettings().background)
        assertEquals(IconBackground.App, layout.resetGlobalIcons().appearance.iconBackground)
        assertEquals(IconBackground.App, Layout().iconSettings().background)
    }
}
