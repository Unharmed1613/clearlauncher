package eu.clearlauncher.app.settings

import eu.clearlauncher.app.model.Layout
import eu.clearlauncher.app.text.FileText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingSearchTest {
    private val de = FileText.German

    private fun find(query: String, layout: Layout = Layout(), glassShown: Boolean = false): List<SettingId> =
        searchSettings(settingEntries(layout, glassShown, updateCheck = true) { de.get(it) }, query).map { it.id }

    @Test
    fun resetAppearanceIsFoundByItsWords() {
        for (word in listOf("zurücksetzen", "radiergummi", "standard", "reset")) {
            assertTrue(word, SettingId.ResetAppearance in find(word))
        }
    }

    @Test
    fun mainPageEntriesAreInThePagesOrder() {
        val order = SettingId.entries.filter { it.page }.map { it.name }
        assertEquals(listOf("Wallpaper", "Agenda", "Font", "Icons"), order.take(4))
        val all = SettingId.entries
        // The section "Sperren" sits between "Aussehen zurücksetzen" and "Sichern & Wiederherstellen".
        assertEquals(SettingId.LockHome, all[all.indexOf(SettingId.ResetAppearance) + 1])
        assertEquals(SettingId.LockSettings, all[all.indexOf(SettingId.LockHome) + 1])
        assertEquals(SettingId.Backup, all[all.indexOf(SettingId.LockSettings) + 1])
        assertEquals(SettingId.Glass, all[all.indexOf(SettingId.ResetAppearance) - 1])
    }

    @Test
    fun drawerIsStillFoundByItsEnglishNameInGerman() {
        assertTrue(SettingId.Drawer in find("drawer"))
        assertTrue(SettingId.Drawer in find("alle apps"))
        assertEquals("Alle Apps", de.get(SettingId.Drawer.title))
    }

    @Test
    fun infoPageIsFoundByWhatItShows() {
        for (word in listOf("info", "über", "version", "datenschutz", "impressum", "entwickler", "met norway", "lizenz")) {
            assertTrue(word, SettingId.Info in find(word))
        }
    }

    @Test
    fun noHitNamesItselfAsItsPlace() {
        val entries = settingEntries(Layout(), glassShown = true, updateCheck = true) { de.get(it) }
        assertEquals(emptyList<String>(), entries.filter { it.title == it.area }.map { it.title })
    }

    @Test
    fun emptySearchFindsNothing() {
        assertEquals(emptyList<SettingId>(), find(""))
        assertEquals(emptyList<SettingId>(), find("   "))
    }

    @Test
    fun transparencyFindsTheOpacityRows() {
        val found = find("transparenz")
        assertTrue(found.toString(), found.containsAll(listOf(SettingId.DockOpacity, SettingId.FolderOpacity, SettingId.GlassOpacity)))
    }

    @Test
    fun textFindsTheLabels() {
        val found = find("text")
        assertTrue(found.toString(), found.containsAll(listOf(SettingId.IconLabels, SettingId.HomeLabels)))
    }

    @Test
    fun wallpaperFindsTheWallpaperPage() {
        assertTrue(SettingId.Wallpaper in find("wallpaper"))
        assertEquals("Hintergrund", de.get(SettingId.Wallpaper.title))
    }

    @Test
    fun spellingDoesNotMatter() {
        val size = find("größe")
        assertTrue(SettingId.IconSize in size)
        assertEquals(size, find("Größe"))
        assertEquals(size, find("GRÖSSE"))
        assertEquals(size, find("grosse"))
        val background = find("Hintergrund")
        assertTrue(SettingId.Wallpaper in background)
        assertEquals(background, find("hintergründ"))
    }

    @Test
    fun everyWordMustMatch() {
        val found = find("icon größe")
        assertTrue(SettingId.IconSize in found)
        assertTrue(SettingId.HomeIconSize in found)
        assertFalse(SettingId.FolderColumns in found)
    }

    @Test
    fun titleStartBeforeTitleBeforeKeywords() {
        fun entry(id: SettingId, title: String, keywords: String) = SettingEntry(id, title, "Bereich", keywords.split(", "))
        val entries = listOf(
            entry(SettingId.HomeColumns, "Spalten", "Breite, Größe"),
            entry(SettingId.IconSize, "Icongröße", "Skalierung"),
            entry(SettingId.FolderColumns, "Größe der Ordner", "Kacheln"),
        )
        assertEquals(
            listOf(SettingId.FolderColumns, SettingId.IconSize, SettingId.HomeColumns),
            searchSettings(entries, "grösse").map { it.id },
        )
        // With the real German word list: the title match comes before rows found only through keywords.
        val found = find("größe")
        val keywordOnly = found.first { !de.get(it.title).contains("größe", ignoreCase = true) }
        assertTrue(found.indexOf(SettingId.IconSize) < found.indexOf(keywordOnly))
    }

    @Test
    fun hiddenSettingsAreNotFound() {
        assertTrue(SettingId.DockOpacity in find("deckkraft"))
        assertFalse(SettingId.DockOpacity in find("deckkraft", glassShown = true))
        assertFalse(SettingId.DockColor in find("farbe", glassShown = true))
        val noDock = Layout().let { it.copy(appearance = it.appearance.copy(dock = it.appearance.dock.copy(enabled = false))) }
        assertTrue(SettingId.DockShow in find("dock", noDock))
        assertFalse(SettingId.DockBackground in find("dock", noDock))
    }

    @Test
    fun drawerRowsFollowTheHomescreenSwitch() {
        val own = Layout().let { it.copy(appearance = it.appearance.copy(drawerSameAsHome = false)) }
        val same = Layout().let { it.copy(appearance = it.appearance.copy(drawerSameAsHome = true, home = it.appearance.home.copy(labels = true))) }
        assertTrue(SettingId.DrawerColumns.visible(own, false))
        assertFalse(SettingId.DrawerColumns.visible(same, false))
        assertFalse(SettingId.DrawerLabelDetails.visible(own, false))
        assertTrue(SettingId.DrawerLabelDetails.visible(same, false))
    }

    @Test
    fun dockVerticalMarginOnlyWithTheBackground() {
        fun dock(background: Boolean) = Layout().let {
            it.copy(appearance = it.appearance.copy(dock = it.appearance.dock.copy(enabled = true, background = background)))
        }
        assertTrue(SettingId.DockMarginV.visible(dock(true), false))
        assertFalse(SettingId.DockMarginV.visible(dock(false), false))
        assertTrue(SettingId.DockMarginH.visible(dock(false), false))
    }

    @Test
    fun findsMarginInEnglishAndGerman() {
        assertTrue(SettingId.HomeMarginH in find("padding"))
        assertTrue(SettingId.HomeMarginH in find("Rand"))
        assertTrue(SettingId.DockMarginV in find("Rand"))
        assertTrue(SettingId.DrawerMarginH in find("Rand"))
    }

    @Test
    fun fontIsFoundByItsNames() {
        for (word in listOf("schrift", "font", "google sans", "inter")) assertTrue(word, SettingId.Font in find(word))
        for (word in listOf("ttf", "otf", "eigene schrift")) assertTrue(word, SettingId.FontOwn in find(word))
    }
}
