package eu.clearlauncher.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class DrawerRowsTest {
    @Test
    fun allSectionsInOrder() {
        assertEquals(
            listOf(
                DrawerSection.Pinned, DrawerSection.UsageHint, DrawerSection.Personal,
                DrawerSection.WorkHeader, DrawerSection.Work, DrawerSection.SecretDivider, DrawerSection.Secret,
            ),
            drawerSections(hasPinned = true, usageHint = true, hasWork = true, hasSecret = true),
        )
    }

    @Test
    fun emptyOnesLeftOut() {
        assertEquals(
            listOf(DrawerSection.Personal),
            drawerSections(hasPinned = false, usageHint = false, hasWork = false, hasSecret = false),
        )
    }

    @Test
    fun pinnedRowsStartAtTheTop() {
        assertEquals(
            listOf(PinnedCell(0, 0), PinnedCell(1, 0), PinnedCell(2, 0), PinnedCell(3, 0), PinnedCell(0, 1)),
            (0 until 5).map { pinnedCell(it, columns = 4, count = 5, fromBottom = false) },
        )
    }

    @Test
    fun fromTheBottomTheFirstPinnedRowIsTheLowest() {
        assertEquals(
            listOf(PinnedCell(0, 1), PinnedCell(1, 1), PinnedCell(2, 1), PinnedCell(3, 1), PinnedCell(0, 0)),
            (0 until 5).map { pinnedCell(it, columns = 4, count = 5, fromBottom = true) },
        )
    }

    @Test
    fun fingerFindsTheSlotDrawnThere() {
        for (fromBottom in listOf(false, true)) for (rtl in listOf(false, true)) for (slot in 0 until 5) {
            val cell = pinnedCell(slot, columns = 4, count = 5, fromBottom = fromBottom)
            val x = if (rtl) 3 - cell.column else cell.column
            assertEquals(
                "slot $slot, fromBottom $fromBottom, rtl $rtl", slot,
                pinnedSlotAt(x, cell.row, columns = 4, count = 5, fromBottom = fromBottom, rtl = rtl),
            )
        }
    }

    @Test
    fun emptyPlacesOfTheLastPinnedRowMeanTheLastSlot() {
        assertEquals(4, pinnedSlotAt(3, 1, columns = 4, count = 5, fromBottom = false, rtl = false))
        assertEquals(4, pinnedSlotAt(3, 0, columns = 4, count = 5, fromBottom = true, rtl = false))
        assertEquals(4, pinnedSlotAt(0, 0, columns = 4, count = 5, fromBottom = true, rtl = true))
    }

    @Test
    fun scrollbarOnlyWithAnAlphabeticalList() {
        val on = Layout(appearance = Appearance(drawerScrollbar = true))
        assertEquals(true, on.copy(drawerSort = DrawerSort.Alphabetical).hasDrawerScrollbar())
        assertEquals(false, on.copy(drawerSort = DrawerSort.MostUsed).hasDrawerScrollbar())
        assertEquals(false, Layout(drawerSort = DrawerSort.Alphabetical).hasDrawerScrollbar())
    }

    @Test
    fun workHeadingStandsAboveItsAppsInBothDirections() {
        fun work(fromBottom: Boolean) =
            drawerSections(hasPinned = false, usageHint = false, hasWork = true, hasSecret = false, fromBottom = fromBottom).drop(1)
        assertEquals(listOf(DrawerSection.WorkHeader, DrawerSection.Work), work(fromBottom = false))
        // Laid out in reverse: what comes later stands higher.
        assertEquals(listOf(DrawerSection.Work, DrawerSection.WorkHeader), work(fromBottom = true))
    }
}
