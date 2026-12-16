package eu.clearlauncher.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class UndoSwipeTest {
    @Test
    fun smallSlowSwipeGoesBack() {
        assertEquals(0f, undoSwipeTarget(-40f, -100f, 400), 0f)
        assertEquals(0f, undoSwipeTarget(139f, 0f, 400), 0f)
        assertEquals(0f, undoSwipeTarget(0f, 0f, 400), 0f)
    }

    @Test
    fun farSwipeGoesOutToItsSide() {
        assertEquals(-400f, undoSwipeTarget(-141f, 0f, 400), 0f)
        assertEquals(400f, undoSwipeTarget(200f, 0f, 400), 0f)
    }

    @Test
    fun fastFlingGoesOutEvenFromNearTheMiddle() {
        assertEquals(-400f, undoSwipeTarget(-10f, -1500f, 400), 0f)
        assertEquals(400f, undoSwipeTarget(0f, 1500f, 400), 0f)
    }
}
