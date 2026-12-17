package eu.clearlauncher.app.settings

import org.junit.Assert.assertEquals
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

    @Test
    fun externalFlagIsReadableForTheSavedState() {
        val relock = SettingsRelock()
        assertFalse(relock.externalPending)
        relock.externalStarted()
        assertTrue(relock.externalPending)
        relock.onResume()
        assertFalse(relock.externalPending)
    }

    private val saved = SavedUnlock(unlocked = true, external = true, token = 42L, screenOffs = 3)

    @Test
    fun sameProcessWithoutScreenOffRestoresUnlocked() {
        assertTrue(restoredUnlocked(saved, token = 42L, screenOffs = 3))
        assertTrue(trustedUnlock(saved, 42L, 3)!!.external)
    }

    @Test
    fun screenOffSinceSavingStartsLocked() {
        assertFalse(restoredUnlocked(saved, token = 42L, screenOffs = 4))
        assertEquals(null, trustedUnlock(saved, 42L, 4))
    }

    @Test
    fun otherProcessStartsLocked() {
        assertFalse(restoredUnlocked(saved, token = 7L, screenOffs = 3))
        assertEquals(null, trustedUnlock(saved, 7L, 3))
    }

    @Test
    fun missingStateStartsLocked() {
        assertFalse(restoredUnlocked(null, token = 42L, screenOffs = 3))
    }

    @Test
    fun savedLockedStaysLocked() {
        assertFalse(restoredUnlocked(saved.copy(unlocked = false), token = 42L, screenOffs = 3))
    }
}
