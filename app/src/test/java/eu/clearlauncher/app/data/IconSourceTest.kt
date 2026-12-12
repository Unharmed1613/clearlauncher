package eu.clearlauncher.app.data

import eu.clearlauncher.app.model.AppEdit
import eu.clearlauncher.app.model.AppKey
import eu.clearlauncher.app.model.CustomIcon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IconSourceTest {
    private val app = AppKey("com.a", "com.a.Main", 0)
    private val component = ComponentKey("com.a", "com.a.Main")

    private fun source(
        settings: IconSettings,
        installed: Set<String> = setOf("global", "own"),
        entries: Map<String, String> = mapOf("global" to "g_a", "own" to "o_a"),
        templates: Set<String> = setOf("global"),
    ) = iconSource(
        app, settings,
        isInstalled = { it in installed },
        packEntry = { pack, c -> if (c == component) entries[pack] else null },
        hasTemplate = { it in templates },
    )

    private fun edits(icon: CustomIcon) = mapOf(app to AppEdit(app, icon = icon))

    @Test
    fun customImageWins() {
        val s = IconSettings("global", true, edits(CustomIcon.Image("x.png")))
        assertEquals(IconSource.Image("x.png"), source(s))
    }

    @Test
    fun perAppPackBeatsGlobal() {
        val s = IconSettings("global", true, edits(CustomIcon.Pack("own", "picked")))
        assertEquals(IconSource.PackDrawable("own", "picked"), source(s))
    }

    @Test
    fun globalPackEntry() {
        assertEquals(IconSource.PackDrawable("global", "g_a"), source(IconSettings("global", true, emptyMap())))
    }

    @Test
    fun templateWhenFallbackOn() {
        val s = IconSettings("global", true, emptyMap())
        assertEquals(IconSource.Template("global"), source(s, entries = emptyMap()))
    }

    @Test
    fun originalWhenFallbackOff() {
        val s = IconSettings("global", false, emptyMap())
        assertEquals(IconSource.Original, source(s, entries = emptyMap()))
    }

    @Test
    fun originalWhenNoTemplate() {
        val s = IconSettings("global", true, emptyMap())
        assertEquals(IconSource.Original, source(s, entries = emptyMap(), templates = emptySet()))
    }

    @Test
    fun originalWithoutPack() {
        assertEquals(IconSource.Original, source(IconSettings(null, true, emptyMap())))
    }

    @Test
    fun packNotInstalledFallsBackToOriginal() {
        val s = IconSettings("global", true, edits(CustomIcon.Pack("own", "picked")))
        assertEquals(IconSource.Original, source(s, installed = emptySet()))
    }

    @Test
    fun searchMatchesOriginalLabel() {
        assertTrue(matchesQuery("Post", "Gmail", "gma"))
        assertTrue(matchesQuery("Post", "Gmail", "pos"))
        assertTrue(matchesQuery("Café", "Café", "cafe"))
        assertFalse(matchesQuery("Post", "Gmail", "x"))
    }
}
