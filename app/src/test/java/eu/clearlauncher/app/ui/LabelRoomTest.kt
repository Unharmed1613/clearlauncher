package eu.clearlauncher.app.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.model.IconStyle
import eu.clearlauncher.app.model.LabelColor
import eu.clearlauncher.app.model.LabelStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LabelRoomTest {
    @Test
    fun roomGrowsWithSizeAndLines() {
        assertEquals(26.dp, labelRoom(LabelStyle()))
        assertEquals(42.dp, labelRoom(LabelStyle(lines = 2)))
        assertEquals(34.dp, labelRoom(LabelStyle(sizeSp = 18)))
    }

    @Test
    fun roomFollowsSystemFontScale() {
        // At scale 1 exactly the room labels always had.
        assertEquals(26.dp, labelRoom(LabelStyle(), fontScale = 1f))
        // Lines are sp, so they grow with the font scale; the gap above them is dp and stays.
        assertEquals(10f + 16f * 1.3f, labelRoom(LabelStyle(), fontScale = 1.3f).value, 0.001f)
        assertEquals(10f + 32f * 1.3f, labelRoom(LabelStyle(lines = 2), fontScale = 1.3f).value, 0.001f)
        // A cell 80 dp high keeps less room for the icon with large system fonts.
        val scaled = fittedIconSize(IconStyle(110, true), 90.dp, 80.dp, label = LabelStyle(lines = 2), fontScale = 1.3f)
        assertEquals(80f - (10f + 32f * 1.3f), scaled.value, 0.001f)
        assertEquals(fittedIconSize(IconStyle(110, true), 90.dp, 80.dp), fittedIconSize(IconStyle(110, true), 90.dp, 80.dp, fontScale = 1f))
    }

    /** fittedIconSize as it was before label details: 26 dp with labels, 6 dp without. */
    private fun before(style: IconStyle, cellWidth: Dp, cellHeight: Dp): Dp {
        val wanted = IconSize * (style.sizePercent / 100f)
        val labelRoom = if (style.labels) 26.dp else 6.dp
        return minOf(wanted, cellWidth - 6.dp, cellHeight - labelRoom).coerceAtLeast(16.dp)
    }

    @Test
    fun defaultLabelKeepsEveryIconSize() {
        assertEquals(54.dp, fittedIconSize(IconStyle(110, true), 90.dp, 80.dp))
        assertEquals(before(IconStyle(110, true), 90.dp, 80.dp), fittedIconSize(IconStyle(110, true), 90.dp, 80.dp))
        for (percent in 50..150 step 5) for (labels in listOf(true, false)) {
            for (w in 30..140 step 7) for (h in 20..140 step 7) {
                val style = IconStyle(percent, labels)
                assertEquals(before(style, w.dp, h.dp), fittedIconSize(style, w.dp, h.dp))
                assertEquals(before(style, w.dp, h.dp), fittedIconSize(style, w.dp, h.dp, label = LabelStyle()))
            }
            // Without a height limit (drawer), as before.
            assertEquals(before(IconStyle(percent, labels), 80.dp, Dp.Infinity), fittedIconSize(IconStyle(percent, labels), 80.dp))
        }
    }

    @Test
    fun twoLinesShrinkTheIcon() {
        val one = fittedIconSize(IconStyle(110, true), 90.dp, 80.dp)
        val two = fittedIconSize(IconStyle(110, true), 90.dp, 80.dp, label = LabelStyle(lines = 2))
        assertTrue("$two < $one", two < one)
        assertEquals(38.dp, two)
    }

    @Test
    fun labelDetailsDoNotCountWithoutLabels() {
        assertEquals(
            fittedIconSize(IconStyle(110, false), 90.dp, 60.dp),
            fittedIconSize(IconStyle(110, false), 90.dp, 60.dp, label = LabelStyle(18, 2)),
        )
    }

    @Test
    fun defaultLightTextIsTodaysHomeLabel() {
        val style = LabelStyle().textStyle(dark = false)
        assertEquals(androidx.compose.ui.graphics.Color.White, style.color)
        assertEquals(androidx.compose.ui.unit.TextUnit(12f, androidx.compose.ui.unit.TextUnitType.Sp), style.fontSize)
        assertEquals(
            androidx.compose.ui.graphics.Shadow(
                androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f),
                androidx.compose.ui.geometry.Offset(0f, 1f),
                4f,
            ),
            style.shadow,
        )
        assertEquals(androidx.compose.ui.unit.TextUnit.Unspecified, style.lineHeight)
    }

    @Test
    fun darkTextHasLightShadowAndNoShadowWhenOff() {
        val dark = LabelStyle(color = LabelColor.Dark).textStyle(dark = true)
        assertEquals(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.5f), dark.shadow?.color)
        assertTrue(dark.color.red < 0.2f)
        assertEquals(null, LabelStyle(shadow = false).textStyle(dark = false).shadow)
    }
}
