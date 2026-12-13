package eu.clearlauncher.app.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassModelTest {
    @Test
    fun liquidGlassIsOnByDefaultAndTheDrawerFollowsIt() {
        val a = Appearance()
        assertEquals(GlassKind.Liquid, a.glass.kind)
        assertEquals(DrawerBackground.Glass, a.drawerBackground)
        assertEquals(DrawerColor.Auto, a.drawerColor)
        assertEquals(97, a.drawerOpacity)
        assertEquals(GlassKind.Liquid, a.drawerGlass())
        assertTrue(a.usesGlass())
        assertEquals(10, a.glass.blurPercent)
        assertEquals(PanelColor.Wallpaper, a.glass.tint)
        assertEquals(20, a.glass.tintOpacity)
    }

    @Test
    fun theDrawersGlassIsALittleDarkerThanTheRest() {
        assertEquals(15, Appearance().drawerDim)
        val reset = Layout(appearance = Appearance(drawerDim = 40)).resetDrawerLook()
        assertEquals(15, reset.appearance.drawerDim)
        // The glass setting is shared: resetting it leaves the drawer's own value alone.
        assertEquals(40, Layout(appearance = Appearance(drawerDim = 40)).resetGlassLook().appearance.drawerDim)
    }

    @Test
    fun oldSavedAppearanceGetsTheDefaults() {
        val json = Json { ignoreUnknownKeys = true }
        val a = json.decodeFromString(Appearance.serializer(), """{"pageIndicator":true}""")
        assertEquals(GlassStyle(), a.glass)
        assertEquals(DrawerBackground.Glass, a.drawerBackground)
    }

    @Test
    fun drawerFollowsGlobalGlassOrItsOwnChoice() {
        val liquid = Appearance(glass = GlassStyle(kind = GlassKind.Liquid))
        assertEquals(GlassKind.Liquid, liquid.drawerGlass())
        assertEquals(GlassKind.Off, liquid.copy(drawerBackground = DrawerBackground.Color).drawerGlass())
        assertEquals(GlassKind.Frosted, liquid.copy(drawerBackground = DrawerBackground.Frosted).drawerGlass())
        // Glass only in the drawer, global off.
        val drawerOnly = Appearance(drawerBackground = DrawerBackground.Liquid)
        assertEquals(GlassKind.Liquid, drawerOnly.drawerGlass())
        assertTrue(drawerOnly.usesGlass())
        assertTrue(liquid.usesGlass())
    }

    @Test
    fun liquidGlassFallsBackToFrostedBeforeAndroid13() {
        assertEquals(GlassKind.Frosted, GlassKind.Liquid.forSdk(31))
        assertEquals(GlassKind.Frosted, GlassKind.Liquid.forSdk(32))
        assertEquals(GlassKind.Liquid, GlassKind.Liquid.forSdk(33))
        assertEquals(GlassKind.Frosted, GlassKind.Frosted.forSdk(31))
        assertEquals(GlassKind.Off, GlassKind.Off.forSdk(36))
    }

    @Test
    fun resetsPutGlassAndDrawerBackgroundBack() {
        val changed = Layout(
            appearance = Appearance(
                glass = GlassStyle(GlassKind.Liquid, 20, PanelColor.Dark, 70),
                drawerBackground = DrawerBackground.Color,
                drawerColor = DrawerColor.Dark,
                drawerOpacity = 50,
            ),
        )
        val glassReset = changed.resetGlassLook().appearance
        assertEquals(GlassStyle(), glassReset.glass)
        assertEquals(DrawerBackground.Color, glassReset.drawerBackground)
        val drawerReset = changed.resetDrawerLook().appearance
        assertEquals(DrawerBackground.Glass, drawerReset.drawerBackground)
        assertEquals(DrawerColor.Auto, drawerReset.drawerColor)
        assertEquals(97, drawerReset.drawerOpacity)
        assertEquals(GlassKind.Liquid, drawerReset.glass.kind)
    }

    @Test
    fun drawerWithoutAvailableGlassFallsBackToTheUsualColourNotAHiddenOne() {
        val a = Appearance(drawerBackground = DrawerBackground.Frosted, drawerColor = DrawerColor.Light, drawerOpacity = 60)
        // Glass shown: no colour.
        assertEquals(null, a.drawerPaint(glassShown = true))
        // Glass wanted but not there (no access, live wallpaper): the drawer as it always was.
        assertEquals(DrawerPaint(DrawerColor.Auto, 97), a.drawerPaint(glassShown = false))
        // Colour chosen: that colour.
        val colour = a.copy(drawerBackground = DrawerBackground.Color)
        assertEquals(DrawerPaint(DrawerColor.Light, 60), colour.drawerPaint(glassShown = false))
    }
}
