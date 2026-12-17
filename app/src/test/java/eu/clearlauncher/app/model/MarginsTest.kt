package eu.clearlauncher.app.model

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Test

class MarginsTest {
    private val custom = Margins(40, 0)

    @Test
    fun defaultsKeepTodaysLook() {
        val a = Appearance()
        assertEquals(Margins(8, 8), a.homeMargins)
        assertEquals(Margins(8, 4), a.dockMargins)
        assertEquals(Margins(8, 0), a.drawerMargins)
    }

    @Test
    fun oldBackupWithoutMarginsReadsDefaults() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val full = json.parseToJsonElement(json.encodeToString(Layout())).jsonObject
        val appearance = full.getValue("appearance").jsonObject
        val stripped = JsonObject(
            full + ("appearance" to JsonObject(appearance - setOf("homeMargins", "dockMargins", "drawerMargins"))),
        )
        val read = json.decodeFromString<Layout>(stripped.toString())
        assertEquals(DEFAULT_HOME_MARGINS, read.appearance.homeMargins)
        assertEquals(DEFAULT_DOCK_MARGINS, read.appearance.dockMargins)
        assertEquals(DEFAULT_DRAWER_MARGINS, read.appearance.drawerMargins)
    }

    @Test
    fun coercedStaysInRange() {
        assertEquals(Margins(0, 48), Margins(-4, 60).coerced())
    }

    @Test
    fun coercedDockLimitsVerticalTo16() {
        assertEquals(Margins(48, 16), Margins(48, 48).coercedDock())
        assertEquals(Margins(8, 16), Margins(8, 16).coercedDock())
        assertEquals(Margins(0, 0), Margins(-4, -4).coercedDock())
    }

    @Test
    fun resetsRestoreMargins() {
        val layout = Layout(
            appearance = Appearance(homeMargins = custom, dockMargins = custom, drawerMargins = custom),
        )
        assertEquals(DEFAULT_HOME_MARGINS, layout.resetAppearance().appearance.homeMargins)
        assertEquals(DEFAULT_DOCK_MARGINS, layout.resetAppearance().appearance.dockMargins)
        assertEquals(DEFAULT_DRAWER_MARGINS, layout.resetAppearance().appearance.drawerMargins)

        val home = layout.resetHomeLook(layout).appearance
        assertEquals(DEFAULT_HOME_MARGINS, home.homeMargins)
        assertEquals(custom, home.dockMargins)
        val dock = layout.resetDockLook(layout).appearance
        assertEquals(DEFAULT_DOCK_MARGINS, dock.dockMargins)
        assertEquals(custom, dock.homeMargins)
        val drawer = layout.resetDrawerLook().appearance
        assertEquals(DEFAULT_DRAWER_MARGINS, drawer.drawerMargins)
        assertEquals(custom, drawer.homeMargins)
    }
}
