package eu.clearlauncher.app.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppEditsTest {
    private val k = AppKey("a", "a.Main", 0)
    private val k2 = AppKey("b", "b.Main", 0)
    private val k2b = AppKey("b", "b.Start", 0)
    private val pack = CustomIcon.Pack("p", "d")

    @Test
    fun setLabelAddsEdit() {
        assertEquals(AppEdit(k, "Mail"), Layout().setAppLabel(k, "Mail").appEdit(k))
    }

    @Test
    fun blankLabelClearsIt() {
        val layout = Layout().setAppLabel(k, "Mail").setAppLabel(k, "  ")
        assertTrue(layout.appEdits.isEmpty())
    }

    @Test
    fun setIconKeepsLabel() {
        val edit = Layout().setAppLabel(k, "Mail").setAppIcon(k, pack).appEdit(k)
        assertEquals(AppEdit(k, "Mail", pack), edit)
    }

    @Test
    fun resetRemovesEdit() {
        assertNull(Layout().setAppLabel(k, "Mail").setAppIcon(k, pack).resetAppEdit(k).appEdit(k))
    }

    @Test
    fun removePackageDropsEdits() {
        val layout = Layout().setAppLabel(k, "A").setAppLabel(k2, "B").removePackage("a", 0)
        assertEquals(listOf(AppEdit(k2, "B")), layout.appEdits)
    }

    @Test
    fun mapUsersMapsEdits() {
        val layout = Layout().setAppLabel(k, "A").mapUsers { 10 }
        assertEquals(10L, layout.appEdits[0].app.userSerial)
    }

    @Test
    fun keepInstalledDropsMissingAndRenames() {
        val start = Layout().setAppLabel(k, "A").setAppIcon(k2, pack)
        val (layout, missing) = start.keepInstalled { if (it == k) null else if (it == k2) k2b else it }
        assertEquals(listOf(AppEdit(k2b, icon = pack)), layout.appEdits)
        assertEquals(0, missing)
    }

    @Test
    fun resetGlobalIconsResetsPack() {
        val start = Layout(appearance = Appearance(iconPack = "p", iconPackFallback = false)).setAppLabel(k, "A")
        val layout = start.resetGlobalIcons()
        assertNull(layout.appearance.iconPack)
        assertEquals(true, layout.appearance.iconPackFallback)
        assertEquals(start.appEdits, layout.appEdits)
    }

    @Test
    fun oldLayoutJsonStillLoads() {
        val layout = Json { ignoreUnknownKeys = true }.decodeFromString(Layout.serializer(), """{"columns":5}""")
        assertTrue(layout.appEdits.isEmpty())
        assertNull(layout.appearance.iconPack)
        assertEquals(true, layout.appearance.iconPackFallback)
    }

    @Test
    fun editsSurviveJsonRoundTrip() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val layout = Layout().setAppIcon(k, pack).setAppIcon(k2, CustomIcon.Image("x.png"))
        assertEquals(layout, json.decodeFromString(Layout.serializer(), json.encodeToString(Layout.serializer(), layout)))
    }
}
