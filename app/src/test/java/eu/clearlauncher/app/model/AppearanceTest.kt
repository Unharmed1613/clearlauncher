package eu.clearlauncher.app.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceTest {
    @Test
    fun dockIconsNeverHaveLabelsEvenFromOldSavedLayouts() {
        assertFalse(Appearance().dockIcons().labels)
        assertFalse(Appearance(dockLabels = true).dockIcons().labels)
        val json = Json { ignoreUnknownKeys = true }
        val old = json.decodeFromString(Layout.serializer(), """{"columns":5,"rows":5,"dock":[null,null,null,null,null],"appearance":{"dockLabels":true,"dockLabel":{"sizeSp":14}}}""")
        assertTrue(old.appearance.dockLabels)
        assertFalse(old.appearance.dockIcons().labels)
        assertFalse(old.appearance.copy(icons = GlobalIcons(labels = true)).withGlobalIcons().dockIcons().labels)
    }

    private val a = AppKey("com.a", "com.a.Main", 0)
    private val b = AppKey("com.b", "com.b.Main", 0)
    private val c = AppKey("com.c", "com.c.Main", 0)

    private fun app(id: Long, rect: CellRect, key: AppKey = a) = AppItem(id, rect, key)

    @Test
    fun defaultLayoutIsFourByEightWithFourDockSlotsAndNoLabels() {
        val layout = Layout()
        assertEquals(4, layout.columns)
        assertEquals(8, layout.rows)
        assertEquals(4, layout.dock.size)
        assertFalse(layout.appearance.home.labels)
        assertFalse(layout.appearance.dockLabels)
        assertFalse(layout.appearance.pageIndicator)
        // The homescreen and the drawer start a little larger than everything else.
        assertEquals(110, layout.appearance.home.sizePercent)
        assertEquals(100, layout.appearance.icons.sizePercent)
        assertEquals(110, layout.appearance.drawer.icons.sizePercent)
    }

    @Test
    fun savedLayoutWithFiveDockSlotsKeepsThem() {
        val json = Json { ignoreUnknownKeys = true }
        val layout = json.decodeFromString(Layout.serializer(), """{"columns":5,"rows":5,"dock":[null,null,null,null,null]}""")
        assertEquals(5, layout.dock.size)
    }

    @Test
    fun dockGrowsWithTheColumns() {
        val layout = Layout(columns = 4, dock = listOf(a, b, null, c))
        assertEquals(listOf(a, b, null, c, null), layout.withGrid(5, 8).dock)
    }

    @Test
    fun dockShrinksByDroppingEmptySlotsFirst() {
        val layout = Layout(columns = 5, dock = listOf(a, null, b, c, null))
        assertEquals(listOf(a, null, b, c), layout.withGrid(4, 8).dock)
        assertEquals(listOf(a, b, c), layout.withGrid(3, 8).dock)
        assertTrue(layout.withGrid(3, 8).items.isEmpty())
    }

    @Test
    fun appsThatNoLongerFitInTheDockMoveToTheHomescreen() {
        val d = AppKey("com.d", "com.d.Main", 0)
        val layout = Layout(columns = 4, rows = 8, dock = listOf(a, b, c, d), items = listOf(app(1, CellRect(0, 0, 0))), nextId = 2)
        val shrunk = layout.withGrid(3, 8)
        assertEquals(listOf(a, b, c), shrunk.dock)
        val moved = shrunk.items.filterIsInstance<AppItem>().single { it.app == d }
        assertEquals(CellRect(0, 1, 0), moved.rect)
        assertEquals(3L, shrunk.nextId)
    }

    @Test
    fun tryingAFewerColumnsAndGoingBackRestoresTheDock() {
        val d = AppKey("com.d", "com.d.Main", 0)
        val base = Layout(columns = 4, rows = 8, dock = listOf(a, b, c, d))
        val back = base.withGridFrom(base, 3, 8).withGridFrom(base, 4, 8)
        assertEquals(base.dock, back.dock)
        assertTrue(back.items.isEmpty())
    }

    @Test
    fun oldLayoutJsonWithoutAppearanceKeepsItsGridAndGetsDefaults() {
        val json = Json { ignoreUnknownKeys = true }
        val layout = json.decodeFromString(Layout.serializer(), """{"columns":5,"rows":5}""")
        assertEquals(5, layout.columns)
        assertEquals(Appearance(), layout.appearance)
    }

    @Test
    fun drawerFollowsHomeUnlessItHasItsOwnSettings() {
        val layout = Layout(columns = 6).let { it.copy(appearance = it.appearance.copy(drawerSameAsHome = true, home = IconStyle(120, false))) }
        assertEquals(DrawerStyle(6, IconStyle(120, false)), layout.drawerStyle())

        val own = layout.copy(appearance = layout.appearance.copy(drawerSameAsHome = false, drawer = DrawerStyle(5, IconStyle(90, true))))
        assertEquals(DrawerStyle(5, IconStyle(90, true)), own.drawerStyle())
    }

    @Test
    fun valuesAreClampedToTheirRanges() {
        val layout = Layout().withGrid(20, 1)
        assertEquals(MAX_GRID, layout.columns)
        assertEquals(MIN_GRID, layout.rows)
        assertEquals(MIN_ICON_PERCENT, IconStyle(10, true).clamped().sizePercent)
        assertEquals(MAX_ICON_PERCENT, IconStyle(400, true).clamped().sizePercent)
    }

    @Test
    fun growingTheGridKeepsEveryItemInPlace() {
        val layout = Layout(columns = 4, rows = 5, items = listOf(app(1, CellRect(0, 3, 4))))
        val grown = layout.withGrid(6, 7)
        assertEquals(CellRect(0, 3, 4), grown.items.single().rect)
    }

    @Test
    fun shrinkingMovesItemsOutsideTheGridToFreeCellsOnTheSamePage() {
        val layout = Layout(
            columns = 5,
            rows = 5,
            items = listOf(
                app(1, CellRect(0, 0, 0), a),
                app(2, CellRect(0, 4, 0), b), // column 4 disappears
                app(3, CellRect(0, 2, 4), c), // row 4 disappears
            ),
        )
        val shrunk = layout.withGrid(4, 4)
        assertEquals(CellRect(0, 0, 0), shrunk.item(1)!!.rect)
        assertEquals(CellRect(0, 1, 0), shrunk.item(2)!!.rect)
        assertEquals(CellRect(0, 2, 0), shrunk.item(3)!!.rect)
        assertEquals(1, shrunk.pageCount)
    }

    @Test
    fun itemsThatNoLongerFitOnTheirPageGoToANewPage() {
        val full = (0 until 12).map { i -> app(i + 1L, CellRect(0, i % 3, i / 3)) }
        val layout = Layout(columns = 3, rows = 4, items = full)
        val shrunk = layout.withGrid(3, 3)
        assertEquals(9, shrunk.items.count { it.rect.page == 0 })
        assertEquals(3, shrunk.items.count { it.rect.page == 1 })
        assertEquals(2, shrunk.pageCount)
        assertTrue(shrunk.items.all { it.rect.y < 3 })
    }

    @Test
    fun widgetsWiderThanTheGridShrinkToFit() {
        val widget = WidgetItem(1, CellRect(0, 0, 0, 5, 2), 7, "p/c", 0)
        val shrunk = Layout(columns = 5, rows = 5, items = listOf(widget)).withGrid(4, 5)
        assertEquals(CellRect(0, 0, 0, 4, 2), shrunk.items.single().rect)
    }

    @Test
    fun noTwoItemsOverlapAfterReflow() {
        val items = listOf(
            WidgetItem(1, CellRect(0, 1, 1, 4, 3), 7, "p/c", 0),
            app(2, CellRect(0, 0, 0)),
            app(3, CellRect(0, 4, 4)),
            app(4, CellRect(1, 4, 0)),
        )
        val shrunk = Layout(columns = 5, rows = 5, pageCount = 2, items = items).withGrid(3, 3)
        val rects = shrunk.items.map { it.rect }
        for (i in rects.indices) for (j in i + 1 until rects.size) {
            assertFalse("${rects[i]} overlaps ${rects[j]}", rects[i].overlaps(rects[j]))
        }
        assertTrue(rects.all { it.x + it.w <= 3 && it.y + it.h <= 3 })
    }

    @Test
    fun tryingASmallerGridAndGoingBackRestoresPositions() {
        val base = Layout(
            columns = 5,
            rows = 5,
            items = listOf(app(1, CellRect(0, 4, 4), a), app(2, CellRect(0, 0, 0), b)),
        )
        val small = base.withGridFrom(base, 3, 3)
        assertEquals(CellRect(0, 1, 0), small.item(1)!!.rect)
        val back = small.withGridFrom(base, 5, 5)
        assertEquals(base.items.toSet(), back.items.toSet())
    }
}
