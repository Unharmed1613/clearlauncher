package eu.clearlauncher.app.data

import eu.clearlauncher.app.model.AppKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortcutSearchTest {
    private fun app(name: String) = AppKey("app.$name", "Main", 0)
    private fun entry(short: String, long: String? = null, app: String = "chat", id: String = short) =
        ShortcutEntry(app(app), app, short, long, id)

    private fun names(entries: List<ShortcutEntry>, query: String, excluded: Set<AppKey> = emptySet()) =
        matchShortcuts(entries, query, excluded).map { it.shortLabel }

    @Test
    fun oneCharFindsNothing() {
        assertTrue(names(listOf(entry("Neu")), "n").isEmpty())
        assertTrue(names(listOf(entry("Neu")), " n ").isEmpty())
    }

    @Test
    fun matchesShortAndLongLabelAccentInsensitive() {
        val entries = listOf(entry("Neue Nachricht"), entry("Café"), entry("Heim", "Navigation nach Hause"))
        assertEquals(listOf("Neue Nachricht"), names(entries, "nachricht"))
        assertEquals(listOf("Café"), names(entries, "cafe"))
        assertEquals(listOf("Heim"), names(entries, "hause"))
    }

    @Test
    fun wordStartFirst() =
        assertEquals(listOf("Neue Nachricht", "Weihnachtsmarkt"), names(listOf(entry("Weihnachtsmarkt"), entry("Neue Nachricht")), "nach"))

    @Test
    fun hiddenAppsExcluded() =
        assertEquals(listOf("Scan B"), names(listOf(entry("Scan A", app = "secret"), entry("Scan B")), "scan", setOf(app("secret"))))

    @Test
    fun atMostFive() = assertEquals(5, names((1..9).map { entry("Chat $it") }, "chat").size)

    @Test
    fun showsTheNameThatMatches() {
        val both = entry("Heim", "Navigation nach Hause")
        assertEquals("Navigation nach Hause", both.shownLabel("hause"))
        assertEquals("Heim", both.shownLabel("hei"))
        assertEquals("Heim", entry("Heim").shownLabel("xy"))
    }
}
