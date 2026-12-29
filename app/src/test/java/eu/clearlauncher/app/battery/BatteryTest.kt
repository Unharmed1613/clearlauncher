package eu.clearlauncher.app.battery

import eu.clearlauncher.app.text.FileText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Status: 2 = CHARGING, 3 = DISCHARGING, 5 = FULL. */
class BatteryTest {
    @Test
    fun percentFromLevelAndScale() = assertEquals(BatteryState(43, false, null), batteryState(86, 200, 3, -1))

    @Test
    fun brokenValuesGiveNothing() {
        assertNull(batteryState(-1, 100, 3, -1))
        assertNull(batteryState(50, 0, 3, -1))
    }

    @Test
    fun remainingTimeOnlyWhileCharging() {
        assertEquals(60_000L, batteryState(50, 100, 2, 60_000)!!.remainingMs)
        assertNull(batteryState(50, 100, 3, 60_000)!!.remainingMs)
        assertNull(batteryState(100, 100, 5, 60_000)!!.remainingMs)
        assertNull(batteryState(50, 100, 2, -1)!!.remainingMs)
    }

    @Test
    fun toneFollowsChargeAndLevel() {
        assertEquals(BatteryTone.Low, BatteryState(15, false, null).tone())
        assertEquals(BatteryTone.Normal, BatteryState(16, false, null).tone())
        assertEquals(BatteryTone.Charging, BatteryState(5, true, null).tone())
    }

    @Test
    fun chargeTimeInWords() {
        assertEquals("Voll in 45 min", chargeText(45 * 60_000L, FileText.German))
        assertEquals("Voll in 1 h 5 min", chargeText(65 * 60_000L, FileText.German))
        assertNull(chargeText(59_000L, FileText.German))
        assertNull(chargeText(null, FileText.German))
    }
}
