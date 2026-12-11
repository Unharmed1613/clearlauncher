package eu.clearlauncher.app.agenda

import org.junit.Assert.assertEquals
import org.junit.Test

/** Farben gemessen in Google Kalender (Dunkelmodus), 10.12.2026. */
class GoogleColorsTest {

    private val raw = 0xFF123456.toInt()

    @Test
    fun `calendar color index maps to the color Google shows`() {
        assertEquals(0xFFD8BE63.toInt(), GoogleColors.display(calendarColorKey = "11", eventColorKey = null, raw = raw)) // Food
        assertEquals(0xFF5AAF80.toInt(), GoogleColors.display("13", null, raw)) // Mein Kalender
        assertEquals(0xFF539ACF.toInt(), GoogleColors.display("14", null, raw)) // Geburtstage (manuell)
        assertEquals(0xFFA4998D.toInt(), GoogleColors.display("20", null, raw)) // Mama
        assertEquals(0xFFD85D79.toInt(), GoogleColors.display("22", null, raw)) // Feiertage, Ferien
        assertEquals(0xFFAB61BC.toInt(), GoogleColors.display("23", null, raw)) // Info
        assertEquals(0xFF479B8E.toInt(), GoogleColors.display("8", null, raw)) // Feiertage in Deutschland
    }

    @Test
    fun `event color overrides calendar color`() {
        assertEquals(0xFF7986CB.toInt(), GoogleColors.display("11", "1", raw)) // Lavendel
    }

    @Test
    fun `unknown keys fall back to the raw color`() {
        assertEquals(raw, GoogleColors.display(null, null, raw))
        assertEquals(raw, GoogleColors.display("99", null, raw))
    }

    @Test
    fun `tasks use Google's task orange`() {
        assertEquals(0xFFDC793A.toInt(), GoogleColors.TASKS)
    }
}
