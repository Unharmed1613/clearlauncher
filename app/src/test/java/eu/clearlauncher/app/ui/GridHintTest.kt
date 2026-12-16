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
}
