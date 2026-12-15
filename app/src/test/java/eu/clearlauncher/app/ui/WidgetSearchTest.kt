package eu.clearlauncher.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetSearchTest {
    private val groups = listOf(
        "clearlauncher" to listOf("Wetter", "Uhr", "Agenda"),
        "Spotify" to listOf("Player", "Playlist"),
        "Praxis" to listOf("Ärzte", "Termine"),
    )

    private fun filter(q: String) = filterWidgetGroups(groups, q) { it }

    @Test fun emptyQueryReturnsEverything() {
        assertEquals(groups, filter(""))
        assertEquals(groups, filter("  "))
    }

    @Test fun appNameMatchKeepsAllItsWidgets() {
        assertEquals(listOf("Spotify" to listOf("Player", "Playlist")), filter("spot"))
    }

    @Test fun widgetNameMatchKeepsOnlyMatchingWidgets() {
        assertEquals(listOf("clearlauncher" to listOf("Wetter")), filter("wetter"))
    }

    @Test fun uhrFindsClockNotWeather() {
        assertEquals(listOf("clearlauncher" to listOf("Uhr")), filter("uhr"))
    }

    @Test fun ignoresCaseAndAccents() {
        assertEquals(listOf("Praxis" to listOf("Ärzte")), filter("ÄRZTE"))
        assertEquals(listOf("Praxis" to listOf("Ärzte")), filter("arzte"))
    }

    @Test fun noMatchGivesEmptyList() {
        assertEquals(emptyList<Pair<String, List<String>>>(), filter("zzz"))
    }
}
