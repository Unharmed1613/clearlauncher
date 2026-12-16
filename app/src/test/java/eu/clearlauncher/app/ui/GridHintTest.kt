package eu.clearlauncher.app.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GridHintTest {
    @Test
    fun visibleWhileTouchedAndForHoldAfter() {
        val hint = GridHint()
        assertFalse(hint.visible(1000))
        hint.touched(1000)
        assertTrue(hint.visible(1000))
        assertTrue(hint.visible(2400))
        assertFalse(hint.visible(2600))
    }

    @Test
    fun touchingAgainExtendsTheHold() {
        val hint = GridHint()
        hint.touched(1000)
        hint.touched(2000)
        assertTrue(hint.visible(3400))
        assertFalse(hint.visible(3600))
    }

    @Test
    fun visibleWhilePressedEvenAfterTheHoldTime() {
        val hint = GridHint()
        hint.pressed(true, 1000)
        hint.touched(1200)
        assertTrue(hint.visible(1200))
        assertTrue(hint.visible(10_000))
    }

    @Test
    fun hidesHoldMillisAfterRelease() {
        val hint = GridHint()
        hint.pressed(true, 1000)
        hint.pressed(false, 5000)
        assertTrue(hint.visible(6400))
        assertFalse(hint.visible(6600))
    }
}
