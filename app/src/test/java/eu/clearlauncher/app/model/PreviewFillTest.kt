package eu.clearlauncher.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class PreviewFillTest {
    private fun app(name: String) = AppKey(name, "Main", 0)

    @Test
    fun fillsFreeCellsOfTheLowestRowsAndKeepsPlacedItems() {
        val layout = Layout(columns = 2, rows = 3, items = listOf(AppItem(1, CellRect(0, 0, 2), app("placed"))))
        val filled = layout.previewFill(listOf("a", "b", "c", "d").map(::app), rows = 2)
        assertEquals(
            listOf(CellRect(0, 0, 1) to app("a"), CellRect(0, 1, 1) to app("b"), CellRect(0, 1, 2) to app("c")),
            filled,
        )
    }

    @Test
    fun leavesOutHiddenPrivatePlacedAndDockApps() {
        val layout = Layout(
            columns = 4,
            rows = 1,
            dock = listOf(app("dock"), null, null, null),
            drawerHidden = listOf(app("hidden")),
            secretApps = listOf(app("secret")),
        )
        val filled = layout.previewFill(listOf("dock", "hidden", "secret", "free").map(::app), rows = 1)
        assertEquals(listOf(app("free")), filled.map { it.second })
    }
}
