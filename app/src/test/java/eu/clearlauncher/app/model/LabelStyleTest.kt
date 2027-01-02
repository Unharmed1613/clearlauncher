package eu.clearlauncher.app.model

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import eu.clearlauncher.app.ui.textStyle
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LabelStyleTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun oldLayoutWithoutLabelFieldsGetsTodaysLabels() {
        val a = json.decodeFromString<Appearance>("{}")
        assertEquals(LabelStyle(), a.homeLabel)
        assertEquals(LabelStyle(), a.dockLabel)
        assertFalse(a.drawerLabel.shadow)
        assertEquals(LabelStyle(shadow = false), a.drawerLabel)
    }

    @Test
    fun defaultsAreTodaysLabels() {
        assertEquals(LabelStyle(12, 1, true, LabelColor.Auto), LabelStyle())
        assertTrue(MIN_LABEL_SP <= 12 && 12 <= MAX_LABEL_SP)
        assertEquals(10, MIN_LABEL_SP)
        assertEquals(18, MAX_LABEL_SP)
    }

    @Test
    fun labelStyleRoundTrips() {
        val a = Appearance(homeLabel = LabelStyle(16, 2, false, LabelColor.Dark), dockLabel = LabelStyle(color = LabelColor.Light))
        assertEquals(a, json.decodeFromString<Appearance>(json.encodeToString(Appearance.serializer(), a)))
    }

    @Test
    fun drawerLikeHomeTakesSizeAndLinesButKeepsShadowAndColour() {
        val a = Appearance(
            drawerSameAsHome = true,
            homeLabel = LabelStyle(16, 2),
            drawerLabel = LabelStyle(color = LabelColor.Dark, shadow = false),
        )
        assertEquals(LabelStyle(16, 2, false, LabelColor.Dark), a.drawerLabelStyle())
    }

    @Test
    fun ownDrawerKeepsItsOwnLabel() {
        val own = LabelStyle(14, 2, true, LabelColor.Light)
        val a = Appearance(drawerSameAsHome = false, homeLabel = LabelStyle(16, 1), drawerLabel = own)
        assertEquals(own, a.drawerLabelStyle())
    }

    @Test
    fun foldersTakeSizeAndLinesFromHomeWithoutShadow() {
        val a = Appearance(homeLabel = LabelStyle(15, 2, true, LabelColor.Light))
        assertEquals(LabelStyle(15, 2, false, LabelColor.Auto), a.folderLabelStyle())
    }

    @Test
    fun colourDecidesDarkOnlyWhenNotAuto() {
        assertTrue(LabelColor.Auto.dark(true))
        assertFalse(LabelColor.Auto.dark(false))
        assertFalse(LabelColor.Light.dark(true))
        assertTrue(LabelColor.Dark.dark(false))
    }

    private val changed = Appearance(
        homeLabel = LabelStyle(16, 2, false, LabelColor.Dark),
        dockLabel = LabelStyle(10, 2, false, LabelColor.Light),
        drawerLabel = LabelStyle(18, 2, true, LabelColor.Dark),
    )
    private val layout = Layout(appearance = changed)

    @Test
    fun homeResetRestoresHomeLabelOnly() {
        val a = layout.resetHomeLook(layout).appearance
        assertEquals(LabelStyle(), a.homeLabel)
        assertEquals(changed.dockLabel, a.dockLabel)
        assertEquals(changed.drawerLabel, a.drawerLabel)
    }

    @Test
    fun drawerResetRestoresDrawerLabelOnly() {
        val a = layout.resetDrawerLook().appearance
        assertEquals(LabelStyle(shadow = false), a.drawerLabel)
        assertEquals(changed.homeLabel, a.homeLabel)
        assertEquals(changed.dockLabel, a.dockLabel)
    }

    @Test
    fun applyingGlobalIconsKeepsLabelDetails() {
        val a = changed.copy(icons = GlobalIcons(labels = true)).withGlobalIcons()
        assertEquals(changed.homeLabel, a.homeLabel)
        assertEquals(changed.dockLabel, a.dockLabel)
        assertEquals(changed.drawerLabel, a.drawerLabel)
    }

    @Test
    fun labelsKeepTheirStyleWithoutAFont() {
        val style = LabelStyle().textStyle(dark = false)
        assertNull(style.fontFamily)
        assertEquals(TextUnit.Unspecified, style.lineHeight)
        assertNull(style.lineHeightStyle)
    }

    @Test
    fun labelsWithAFontHaveAFixedLineHeight() {
        val style = LabelStyle(sizeSp = 12).textStyle(dark = false, family = FontFamily.Serif)
        assertEquals(FontFamily.Serif, style.fontFamily)
        assertEquals(16.sp, style.lineHeight)
        // Otherwise a single line is never lower than the font itself, and a tall font grows the cell.
        assertEquals(LineHeightStyle.Mode.Tight, style.lineHeightStyle?.mode)
        assertEquals(LineHeightStyle.Trim.None, style.lineHeightStyle?.trim)
    }
}
