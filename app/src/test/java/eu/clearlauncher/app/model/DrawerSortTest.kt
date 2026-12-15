package eu.clearlauncher.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class DrawerSortTest {
    private data class App(val label: String, val installedAt: Long, val usage: Long)

    private val apps = listOf(
        App("Zebra", installedAt = 300, usage = 0),
        App("Apfel", installedAt = 100, usage = 50),
        App("Mond", installedAt = 300, usage = 900),
        App("Birne", installedAt = 200, usage = 50),
    )

    private fun sorted(sort: DrawerSort) =
        sortForDrawer(apps, sort, { it.label }, { it.installedAt }, { it.usage }, naturalOrder(), { it.usage.toFloat() }).map { it.label }

    @Test
    fun colourSortsByColourKeyThenAlphabetically() =
        assertEquals(listOf("Zebra", "Apfel", "Birne", "Mond"), sorted(DrawerSort.Colour))

    @Test
    fun alphabetical() = assertEquals(listOf("Apfel", "Birne", "Mond", "Zebra"), sorted(DrawerSort.Alphabetical))

    @Test
    fun newestFirstBreaksTiesAlphabetically() =
        assertEquals(listOf("Mond", "Zebra", "Birne", "Apfel"), sorted(DrawerSort.NewestFirst))

    @Test
    fun oldestFirst() = assertEquals(listOf("Apfel", "Birne", "Mond", "Zebra"), sorted(DrawerSort.OldestFirst))

    @Test
    fun mostUsedBreaksTiesAlphabetically() =
        assertEquals(listOf("Mond", "Apfel", "Birne", "Zebra"), sorted(DrawerSort.MostUsed))

    @Test
    fun mostUsedWithoutUsageDataIsAlphabetical() {
        val noData = sortForDrawer(apps, DrawerSort.MostUsed, { it.label }, { it.installedAt }, { 0L }, naturalOrder())
        assertEquals(listOf("Apfel", "Birne", "Mond", "Zebra"), noData.map { it.label })
    }
}
