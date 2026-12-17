package eu.clearlauncher.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class AddAppsTest {
    private val a = AppKey("com.a", "com.a.Main", 0)
    private val b = AppKey("com.b", "com.b.Main", 0)
    private val c = AppKey("com.c", "com.c.Main", 0)
    private val taken = AppKey("com.t", "com.t.Main", 0)

    private fun empty(pages: Int = 1) = Layout(columns = 2, rows = 2, pageCount = pages, dock = List(2) { null })

    @Test
    fun keepsListOrderOnFreeCells() {
        val start = empty().let { it.copy(items = listOf(AppItem(1, CellRect(0, 0, 0), taken)), nextId = 2) }
        val layout = start.addAppsToHome(listOf(a, b, c), 0)
        val placed = layout.items.drop(1).map { (it as AppItem).app to it.rect }
        assertEquals(listOf(a to CellRect(0, 1, 0), b to CellRect(0, 0, 1), c to CellRect(0, 1, 1)), placed)
    }

    @Test
    fun overflowCreatesPages() {
        val keys = (1..6).map { AppKey("com.x$it", "com.x$it.Main", 0) }
        val layout = empty().addAppsToHome(keys, 0)
        assertEquals(2, layout.pageCount)
        assertEquals(keys, layout.items.map { (it as AppItem).app })
    }

    @Test
    fun startsOnPreferredPage() {
        val layout = empty(pages = 2).addAppsToHome(listOf(a, b), 1)
        assertEquals(1, layout.items.first().rect.page)
    }

    @Test
    fun neverWrapsToPagesBeforeThePressedOne() {
        // Page 0 has room, the pressed page 1 is full: the app goes to a new page 2.
        val full = (0 until 4).map { AppItem(10L + it, CellRect(1, it % 2, it / 2), taken) }
        val start = empty(pages = 2).copy(items = full, nextId = 20)
        val layout = start.addAppsToHome(listOf(a), 1)
        assertEquals(3, layout.pageCount)
        assertEquals(CellRect(2, 0, 0), layout.items.last().rect)
        assertEquals(0, layout.itemsOnPage(0).size)
    }
}
