package eu.clearlauncher.app.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ValueStepTest {
    @Test fun `steps up by one step`() = assertEquals(115, stepValue(110, 1, 5, 50..150))
    @Test fun `steps up to the range end when off the grid`() = assertEquals(100, stepValue(97, 1, 5, 0..100))
    @Test fun `steps down onto the grid when off the grid`() = assertEquals(95, stepValue(97, -1, 5, 0..100))
    @Test fun `stays at the upper end`() = assertEquals(150, stepValue(150, 1, 5, 50..150))
    @Test fun `stays at the lower end`() = assertEquals(50, stepValue(50, -1, 5, 50..150))
    @Test fun `steps by one`() = assertEquals(13, stepValue(12, 1, 1, 10..18))

    @Test fun `lift before the tap timeout is a tap`() =
        assertEquals(TouchStart.Tap, touchStart(ended = true, lifted = true, still = true))
    @Test fun `scroll before the tap timeout changes nothing`() =
        assertEquals(TouchStart.Cancelled, touchStart(ended = true, lifted = false, still = true))
    @Test fun `still down and unmoved at the tap timeout is a hold`() =
        assertEquals(TouchStart.Held, touchStart(ended = false, lifted = false, still = true))
    @Test fun `still down but moved at the tap timeout is no press`() =
        assertEquals(TouchStart.Cancelled, touchStart(ended = false, lifted = false, still = false))

    @Test fun `a finger counts as still below a quarter of the touch slop`() {
        assertTrue(holdsStill(0f, 24f))
        assertTrue(holdsStill(5.9f, 24f))
        assertFalse(holdsStill(6f, 24f))
        assertFalse(holdsStill(20f, 24f))
    }

    @Test fun `scroll takeover before the first repeat takes the first step back`() =
        assertTrue(undoesFirstStep(takenOver = true, stepsDone = 1))
    @Test fun `scroll takeover after the repeat started keeps the steps`() =
        assertFalse(undoesFirstStep(takenOver = true, stepsDone = 2))
    @Test fun `lift or restart never takes a step back`() {
        assertFalse(undoesFirstStep(takenOver = false, stepsDone = 1))
        assertFalse(undoesFirstStep(takenOver = false, stepsDone = 5))
    }

    @Test fun `accessibility moves one step toward the target`() {
        assertEquals(1, accessibilityStepDirection(14, 14.4f))
        assertEquals(-1, accessibilityStepDirection(14, 13.6f))
        assertEquals(0, accessibilityStepDirection(18, 18f))
        // Font size 10..18: TalkBack's twentieth of the range (0.4) still moves a whole step.
        assertEquals(15, stepValue(14, accessibilityStepDirection(14, 14.4f), 1, 10..18))
        assertEquals(13, stepValue(14, accessibilityStepDirection(14, 13.6f), 1, 10..18))
        // A far target still moves just one step.
        assertEquals(115, stepValue(110, accessibilityStepDirection(110, 150f), 5, 50..150))
    }

    @Test fun `hold repeats 400 ms after down, then every 80 ms`() =
        assertEquals(listOf(400L, 480L, 560L, 640L), (1..4).map { nextHoldStepAt(it) })
}
