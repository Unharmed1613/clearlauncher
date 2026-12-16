package eu.clearlauncher.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LabelBreakTest {
    /** Every character is 10 wide. */
    private val tenPerChar: (String) -> Float = { it.length * 10f }

    @Test
    fun breakAtASpaceIsFine() {
        // "Foo Bar" broken into "Foo " and "Bar".
        assertFalse(breaksInsideWord("Foo Bar", listOf(4)))
        assertFalse(breaksInsideWord("Foo Bar", listOf(3)))
    }

    @Test
    fun breakInsideAWordIsFound() {
        // "Kalender" as "Kalende" and "r".
        assertTrue(breaksInsideWord("Kalender", listOf(7)))
        assertTrue(breaksInsideWord("Foo Barbaz", listOf(4, 7)))
    }

    @Test
    fun breakAfterAHyphenIsFine() {
        assertFalse(breaksInsideWord("Foo-Bar", listOf(4)))
    }

    @Test
    fun oneLineOrNoBreakIsFine() {
        assertFalse(breaksInsideWord("Kalender", emptyList()))
        assertFalse(breaksInsideWord("", listOf(0)))
        assertFalse(breaksInsideWord("Kalender", listOf(8)))
    }

    @Test
    fun wordsThatFitStayAsTheyAre() {
        assertEquals("Foo Bar", ellipsizeLongWords("Foo Bar", 70f, tenPerChar))
    }

    @Test
    fun aWordThatDoesNotFitIsCutWithAnEllipsis() {
        // 5 characters fit: "Kale" and the ellipsis.
        assertEquals("Kale…", ellipsizeLongWords("Kalender", 50f, tenPerChar))
    }

    @Test
    fun onlyTheLongWordIsCutAndSpacingStays() {
        assertEquals("Foo  Bar…", ellipsizeLongWords("Foo  Barbazlong", 40f, tenPerChar))
    }

    @Test
    fun noRoomForEvenOneCharacterLeavesTheEllipsis() {
        assertEquals("…", ellipsizeLongWords("Kalender", 5f, tenPerChar))
    }
}
