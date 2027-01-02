package eu.clearlauncher.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppFontTest {
    private fun bundledCovering(language: String) =
        AppFont.entries.filter { it.file != null && it.covers(language) }.toSet()

    @Test
    fun oldLayoutsKeepTheSystemFont() = assertEquals(AppFont.System, Appearance().font)

    @Test
    fun fontsKnowTheirScripts() {
        assertTrue(AppFont.entries.all { it.covers("de") && it.covers("tr") && it.covers("pl") })
        assertEquals(setOf(AppFont.GoogleSans, AppFont.Inter, AppFont.Nunito, AppFont.Literata), bundledCovering("ru"))
        assertEquals(bundledCovering("ru"), bundledCovering("uk"))
        assertEquals(setOf(AppFont.GoogleSans), bundledCovering("ar"))
        assertEquals(setOf(AppFont.GoogleSans), bundledCovering("hi"))
        assertEquals(emptySet<AppFont>(), bundledCovering("zh"))
    }

    @Test
    fun systemAndOwnFontNeverWarn() {
        assertTrue(AppFont.System.covers("zh"))
        assertTrue(AppFont.Own.covers("zh"))
    }
}
