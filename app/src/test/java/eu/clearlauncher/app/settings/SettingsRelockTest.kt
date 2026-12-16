package eu.clearlauncher.app.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsRelockTest {
    @Test
    fun leavingOnOwnRelocks() {
        val relock = SettingsRelock()
        relock.onResume()
        assertTrue(relock.onStop())
    }

    @Test
    fun externalScreenKeepsUnlocked() {
        val relock = SettingsRelock()
        relock.onResume()
        relock.externalStarted()
        assertFalse(relock.onStop())
    }

    @Test
    fun flagClearsOnReturn() {
        val relock = SettingsRelock()
        relock.externalStarted()
        relock.onStop()
        relock.onResume()
        assertTrue(relock.onStop())
    }

    @Test
    fun screenOffRelocksEvenUnderAnExternalScreen() {
        val relock = SettingsRelock()
        relock.onResume()
        relock.externalStarted()
        relock.screenOff()
        assertTrue(relock.onStop())
    }
}
