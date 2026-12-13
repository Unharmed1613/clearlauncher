package eu.clearlauncher.app.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class CornerRadiusTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun dockAndWidgetsStartWithTheSameRadius() = assertEquals(24, Appearance().panelRadius())

    @Test
    fun theDocksOldRadiusBecomesTheSharedOne() {
        val old = json.decodeFromString(Appearance.serializer(), """{"dock":{"cornerRadius":10}}""")
        assertEquals(10, old.panelRadius())
        assertEquals(30, old.copy(cornerRadius = 30).panelRadius())
    }

    @Test
    fun resettingTheHomescreenResetsTheRadiusButResettingTheDockDoesNot() {
        val old = Layout(appearance = Appearance(dock = DockStyle(cornerRadius = 10)))
        assertEquals(24, old.resetHomeLook(old).appearance.panelRadius())
        assertEquals(10, old.resetDockLook(old).appearance.panelRadius())
    }

    @Test
    fun theRadiusStaysInItsRange() {
        assertEquals(MAX_PANEL_RADIUS, Appearance(cornerRadius = 99).panelRadius())
        assertEquals(MIN_PANEL_RADIUS, Appearance(cornerRadius = -5).panelRadius())
    }
}
