package eu.clearlauncher.app.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class ValueStepTest {
    @Test fun `steps up by one step`() = assertEquals(115, stepValue(110, 1, 5, 50..150))
    @Test fun `steps up to the range end when off the grid`() = assertEquals(100, stepValue(97, 1, 5, 0..100))
    @Test fun `steps down onto the grid when off the grid`() = assertEquals(95, stepValue(97, -1, 5, 0..100))
    @Test fun `stays at the upper end`() = assertEquals(150, stepValue(150, 1, 5, 50..150))
    @Test fun `stays at the lower end`() = assertEquals(50, stepValue(50, -1, 5, 50..150))
    @Test fun `steps by one`() = assertEquals(13, stepValue(12, 1, 1, 10..18))

    @Test fun `lift before the tap timeout is a tap`() = assertEquals(TouchStart.Tap, touchStart(ended = true, lifted = true))
    @Test fun `scroll before the tap timeout changes nothing`() =
        assertEquals(TouchStart.Cancelled, touchStart(ended = true, lifted = false))
    @Test fun `still down at the tap timeout is a hold`() = assertEquals(TouchStart.Held, touchStart(ended = false, lifted = false))

    @Test fun `hold repeats 400 ms after down, then every 80 ms`() =
        assertEquals(listOf(400L, 480L, 560L, 640L), (1..4).map { nextHoldStepAt(it) })
}
