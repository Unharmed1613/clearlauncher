package eu.clearlauncher.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class AddToHomeTest {
    private val a = AppKey("com.a", "com.a.Main", 0)
    private val b = AppKey("com.b", "com.b.Main", 0)

    private fun empty(pages: Int = 1) = Layout(columns = 2, rows = 2, pageCount = pages, dock = List(2) { null })

    @Test
    fun placesAppOnFirstFreeCellOfCurrentPage() {
        val layout = empty(pages = 2).addAppToHome(a, preferredPage = 1)
        val item = layout.items.single() as AppItem
        assertEquals(a, item.app)
        assertEquals(CellRect(1, 0, 0), item.rect)
        assertEquals(2L, layout.nextId)
    }

    @Test
    fun skipsOccupiedCells() {
        val layout = empty().addAppToHome(a, 0).addAppToHome(b, 0)
        assertEquals(CellRect(0, 1, 0), layout.items.last().rect)
    }

    @Test
    fun fullPageMovesOnAndFullHomeGetsNewPage() {
        val full = (1..4).fold(empty()) { l, _ -> l.addAppToHome(a, 0) }
        assertEquals(1, full.pageCount)
        val more = full.addAppToHome(b, 0)
        assertEquals(2, more.pageCount)
        assertEquals(CellRect(1, 0, 0), more.items.last().rect)
    }
}
