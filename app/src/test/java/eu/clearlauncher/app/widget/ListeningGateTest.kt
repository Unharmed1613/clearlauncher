package eu.clearlauncher.app.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class ListeningGateTest {
    private var starts = 0
    private var stops = 0
    private val gate = ListeningGate(start = { starts++ }, stop = { stops++ })

    private val listening get() = starts > stops

    @Test
    fun oneScreenStartsAndStops() {
        gate.started("home")
        assertEquals(true, listening)
        gate.stopped("home")
        assertEquals(false, listening)
    }

    @Test
    fun switchingScreensKeepsListening() {
        // Android starts the new screen before it stops the old one.
        gate.started("app")
        gate.started("home")
        gate.stopped("app")
        assertEquals(true, listening)
        assertEquals(1, starts)
        assertEquals(0, stops)
    }

    @Test
    fun stopsOnlyAfterTheLastScreen() {
        gate.started("app")
        gate.started("home")
        gate.stopped("app")
        gate.stopped("home")
        assertEquals(false, listening)
        assertEquals(1, stops)
    }

    @Test
    fun aScreenRemakesItsViewsAfterAnotherOneStarted() {
        assertEquals(false, gate.started("home"))
        gate.stopped("home")
        assertEquals(false, gate.started("home"))
        assertEquals(true, gate.started("app"))
        gate.stopped("app")
        assertEquals(true, gate.started("home"))
        gate.stopped("home")
        assertEquals(false, gate.started("home"))
    }

    @Test
    fun aDestroyedScreenNoLongerCounts() {
        gate.started("app")
        gate.stopped("app")
        gate.destroyed("app")
        assertEquals(false, gate.started("home"))
    }

    @Test
    fun repeatedCallsOfOneScreenCountOnce() {
        gate.started("home")
        gate.started("home")
        gate.stopped("home")
        assertEquals(false, listening)
        gate.stopped("home")
        assertEquals(1, stops)
    }
}
