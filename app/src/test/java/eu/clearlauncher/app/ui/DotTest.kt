package eu.clearlauncher.app.ui

import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.model.AppKey
import eu.clearlauncher.app.notify.DotKey
import org.junit.Assert.assertEquals
import org.junit.Test

class DotTest {
    @Test
    fun dotIsAQuarterButNeverTiny() {
        assertEquals(15.dp, dotSize(60.dp))
        assertEquals(8.dp, dotSize(20.dp))
    }

    @Test
    fun borderStandsOut() {
        assertEquals(0xFFFFFFFF.toInt(), dotBorder(0xFF1E88E5.toInt()))
        assertEquals(0xFF1B1B1F.toInt(), dotBorder(0xFFFFF176.toInt()))
    }

    @Test
    fun previewShowsDotsOnEveryThirdApp() {
        val apps = List(5) { AppKey("p$it", "c", 0) }
        assertEquals(setOf(DotKey("p0", 0), DotKey("p3", 0)), previewDots(apps))
    }
}
