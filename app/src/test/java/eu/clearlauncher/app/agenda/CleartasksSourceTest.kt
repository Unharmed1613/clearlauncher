package eu.clearlauncher.app.agenda

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class CleartasksSourceTest {
    private val midnightUtc = Instant.parse("2026-12-26T00:00:00Z").toEpochMilli()

    @Test
    fun aDayWithoutATimeStaysThatDayInEveryZone() {
        for (name in listOf("America/Los_Angeles", "Europe/Berlin", "Pacific/Auckland")) {
            val zone = ZoneId.of(name)
            val due = cleartasksDue(midnightUtc, allDay = true, zone)
            assertEquals(name, LocalDate.parse("2026-12-26"), Instant.ofEpochMilli(due).atZone(zone).toLocalDate())
        }
    }

    @Test
    fun aTimeIsTheMomentItself() {
        assertEquals(midnightUtc + 5, cleartasksDue(midnightUtc + 5, allDay = false, ZoneId.of("America/Los_Angeles")))
    }

    @Test
    fun theAgendaKeepsColourAndOrigin() {
        val zone = ZoneId.of("Europe/Berlin")
        val ref = CleartasksRef("eu.cleartasks.app.tasks", 7, midnightUtc)
        val task = Task(7, "Bin", cleartasksDue(midnightUtc, true, zone), dueAllDay = true, ref = ref, color = 0xFF1F6FC4.toInt())
        val item = AgendaBuilder.build(emptyList(), LocalDate.parse("2026-12-26"), zone, 14, listOf(task)).days.single().items.single()
        assertEquals(0xFF1F6FC4.toInt(), item.color)
        assertEquals(ref, item.task)
        assertEquals(TimeLabel.AllDay, item.time)
    }
}
