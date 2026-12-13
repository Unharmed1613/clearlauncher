package eu.clearlauncher.app.ui

import androidx.compose.runtime.BroadcastFrameClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Coming home from another app: no drawer or agenda may be left to slide away. */
class CloseAtOnceTest {
    private val clock = BroadcastFrameClock()
    private val scope = CoroutineScope(Dispatchers.Unconfined + clock)
    private val ui = LauncherUiState(scope)

    @After
    fun tearDown() = scope.cancel()

    private fun frames(count: Int) = repeat(count) { clock.sendFrame((it + 1) * 16_000_000L) }

    @Test
    fun `an open drawer and agenda are closed without any frame in between`() {
        ui.drawer.dragBy(1f)
        ui.agenda.dragBy(1f)
        ui.closeAllAtOnce()
        assertEquals(0f, ui.drawer.progress, 0f)
        assertEquals(0f, ui.agenda.progress, 0f)
    }

    @Test
    fun `a running opening animation does not continue`() {
        ui.drawer.open()
        ui.agenda.open()
        frames(5)
        assertTrue(ui.drawer.progress > 0f && ui.agenda.progress > 0f)
        ui.closeAllAtOnce()
        repeat(20) { clock.sendFrame((it + 10) * 16_000_000L) }
        assertEquals(0f, ui.drawer.progress, 0f)
        assertEquals(0f, ui.agenda.progress, 0f)
    }

    @Test
    fun `menus and folders close too`() {
        ui.openFolderId = 7L
        ui.widgetPickerOpen = true
        ui.closeAllAtOnce()
        assertEquals(null, ui.openFolderId)
        assertEquals(false, ui.widgetPickerOpen)
    }

    @Test
    fun `the agenda counts as hidden for the next drag`() {
        ui.agenda.open()
        frames(60)
        ui.closeAllAtOnce()
        // Half pulled in is enough to open the hidden page, but would not keep an open one.
        ui.agenda.dragBy(0.5f)
        ui.agenda.settle(0f)
        repeat(60) { clock.sendFrame((it + 100) * 16_000_000L) }
        assertEquals(1f, ui.agenda.progress, 0.01f)
    }
}
