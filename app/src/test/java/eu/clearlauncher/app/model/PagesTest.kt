package eu.clearlauncher.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PagesTest {
    private val a = AppKey("com.a", "com.a.Main", 0)
    private val b = AppKey("com.b", "com.b.Main", 0)

    private val twoPages = Layout(
        columns = 4, rows = 4, pageCount = 2, dock = List(4) { null }, nextId = 3,
        items = listOf(AppItem(1, CellRect(0, 0, 0), a), AppItem(2, CellRect(1, 0, 0), b)),
    )

    @Test
    fun addedPageGoesRightOfCurrentAndStaysEmpty() {
        val (layout, page) = twoPages.addPage(after = 0)
        assertEquals(1, page)
        assertEquals(3, layout.pageCount)
        assertEquals(1, layout.emptyPage)
        // The app of the old second page moved one page to the right.
        assertEquals(2, layout.items.first { it.id == 2L }.rect.page)
        // Tidying up keeps the new empty page.
        assertEquals(3, layout.trimPages().pageCount)
    }

    @Test
    fun addingAgainWhileAnEmptyPageExistsGoesToIt() {
        val (once, _) = twoPages.addPage(after = 1)
        val (twice, page) = once.addPage(after = 0)
        assertEquals(2, page)
        assertEquals(once, twice)
    }

    @Test
    fun filledPageIsNoLongerKeptWhenEmptiedAgain() {
        val (layout, page) = twoPages.addPage(after = 1)
        val filled = layout.drop(DragSource.Home(2), DropTarget.HomeCell(page, 1, 1))!!
        assertNull(filled.emptyPage)
        // Page 1 lost its only app and is gone; the app now sits on page 1 (the former page 2).
        assertEquals(2, filled.pageCount)
        assertEquals(1, filled.items.first { it.id == 2L }.rect.page)
    }

    @Test
    fun removingAnEmptyPageShiftsLaterPages() {
        val (layout, _) = twoPages.addPage(after = 0)
        val removed = layout.removePage(1)!!
        assertEquals(twoPages, removed)
    }

    @Test
    fun removingAFullPageDropsItsItemsAndShiftsLaterPages() {
        val removed = twoPages.removePage(0)!!
        assertEquals(1, removed.pageCount)
        assertEquals(listOf(2L), removed.items.map { it.id })
        assertEquals(0, removed.items.single().rect.page)
    }

    @Test
    fun theOnlyPageCannotBeRemoved() {
        assertNull(twoPages.removePage(0)!!.removePage(0))
        assertNull(Layout(dock = List(4) { null }).removePage(0))
    }
}
