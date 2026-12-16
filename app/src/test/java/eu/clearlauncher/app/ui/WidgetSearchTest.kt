package eu.clearlauncher.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetSearchTest {
    private fun g(key: String, name: String, vararg items: String) = WidgetGroup(key, name, items.toList())

    private val groups = listOf(
        g("builtin", "clearlauncher", "Wetter", "Uhr", "Agenda"),
        g("p-spotify-0", "Spotify", "Player", "Playlist"),
        g("p-praxis-0", "Praxis", "Ärzte", "Termine"),
    )

    private fun filter(q: String) = filterWidgetGroups(groups, q) { it }

    @Test fun emptyQueryReturnsEverything() {
        assertEquals(groups, filter(""))
        assertEquals(groups, filter("  "))
    }

    @Test fun appNameMatchKeepsAllItsWidgets() {
        assertEquals(listOf(g("p-spotify-0", "Spotify", "Player", "Playlist")), filter("spot"))
    }

    @Test fun widgetNameMatchKeepsOnlyMatchingWidgets() {
        assertEquals(listOf(g("builtin", "clearlauncher", "Wetter")), filter("wetter"))
    }

    @Test fun uhrFindsClockNotWeather() {
        assertEquals(listOf(g("builtin", "clearlauncher", "Uhr")), filter("uhr"))
    }

    @Test fun ignoresCaseAndAccents() {
        assertEquals(listOf(g("p-praxis-0", "Praxis", "Ärzte")), filter("ÄRZTE"))
        assertEquals(listOf(g("p-praxis-0", "Praxis", "Ärzte")), filter("arzte"))
    }

    @Test fun sameAppNameKeepsSeparateGroupKeys() {
        val two = listOf(g("p-a-0", "Mail", "Inbox"), g("p-a-10", "Mail", "Inbox"))
        assertEquals(listOf("p-a-0", "p-a-10"), filterWidgetGroups(two, "mail") { it }.map { it.key })
    }

    @Test fun noMatchGivesEmptyList() {
        assertEquals(emptyList<WidgetGroup<String>>(), filter("zzz"))
    }
}
