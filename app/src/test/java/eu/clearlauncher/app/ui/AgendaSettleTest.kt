package eu.clearlauncher.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Where the agenda page goes when the finger lifts: 0 = hidden, 1 = shown. */
class AgendaSettleTest {
    @Test
    fun `slow drag of a quarter of the width closes the open page`() {
        assertEquals(0f, agendaTarget(progress = 0.74f, velocityX = 0f, wasOpen = true))
    }

    @Test
    fun `small movement leaves the open page open`() {
        assertEquals(1f, agendaTarget(progress = 0.9f, velocityX = 0f, wasOpen = true))
    }

    @Test
    fun `short flick to the left closes the open page`() {
        assertEquals(0f, agendaTarget(progress = 0.95f, velocityX = -1000f, wasOpen = true))
    }

    @Test
    fun `flick back to the right keeps the page open`() {
        assertEquals(1f, agendaTarget(progress = 0.5f, velocityX = 1000f, wasOpen = true))
    }

    @Test
    fun `opening still takes 40 percent or a flick`() {
        assertEquals(0f, agendaTarget(progress = 0.39f, velocityX = 0f, wasOpen = false))
        assertEquals(1f, agendaTarget(progress = 0.41f, velocityX = 0f, wasOpen = false))
        assertEquals(1f, agendaTarget(progress = 0.1f, velocityX = 1000f, wasOpen = false))
    }
}
