package eu.clearlauncher.app.data

import eu.clearlauncher.app.model.AppEdit
import eu.clearlauncher.app.model.AppKey
import eu.clearlauncher.app.model.Appearance
import eu.clearlauncher.app.model.CustomIcon
import eu.clearlauncher.app.model.IconBackground
import eu.clearlauncher.app.model.Layout
import eu.clearlauncher.app.model.appEdit
import eu.clearlauncher.app.model.keepAvailableIcons
import eu.clearlauncher.app.model.resetAppEdit
import eu.clearlauncher.app.model.resetGlobalIcons
import eu.clearlauncher.app.model.setAppBackground
import eu.clearlauncher.app.model.setAppIcon
import eu.clearlauncher.app.model.setAppLabel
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

    private val app = AppKey("com.a", "com.a.Main", 0)
    private val other = AppKey("com.b", "com.b.Main", 0)

    @Test
    fun singleAppOverridesTheSettingForAll() {
        val layout = Layout(appearance = Appearance(iconBackground = IconBackground.White))
            .setAppBackground(app, IconBackground.Black)
        assertEquals(IconBackground.Black, layout.iconSettings().backgroundFor(app))
        assertEquals(IconBackground.White, layout.iconSettings().backgroundFor(other))
        val back = layout.setAppBackground(app, null)
        assertEquals(IconBackground.White, back.iconSettings().backgroundFor(app))
        assertTrue(back.appEdits.isEmpty())
    }

    @Test
    fun ownBackgroundSurvivesOtherEdits() {
        val layout = Layout().setAppBackground(app, IconBackground.White).setAppLabel(app, "A").setAppLabel(app, "")
        assertEquals(AppEdit(app, background = IconBackground.White), layout.appEdit(app))
        assertEquals(null, layout.resetAppEdit(app).appEdit(app))
    }

    @Test
    fun restoreKeepsTheBackgroundWhenThePackIsMissing() {
        val layout = Layout().setAppBackground(app, IconBackground.White).setAppIcon(app, CustomIcon.Pack("gone", "x"))
        val (kept, missing) = layout.keepAvailableIcons(isInstalled = { false }, hasImage = { false })
        assertEquals(listOf(AppEdit(app, background = IconBackground.White)), kept.appEdits)
        assertEquals(1, missing)
    }

    @Test
    fun wallpaperToneMattersForAllOrSingleApps() {
        assertFalse(Layout().iconSettings().usesWallpaperTone())
        assertTrue(Layout(appearance = Appearance(iconBackground = IconBackground.Wallpaper)).iconSettings().usesWallpaperTone())
        assertTrue(Layout().setAppBackground(app, IconBackground.Wallpaper).iconSettings().usesWallpaperTone())
    }
}
