package eu.clearlauncher.app.agenda

import eu.clearlauncher.app.text.FileText
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/** Aufgaben in der Agenda: Einordnung und Reihenfolge wie im Google-Widget. */
class AgendaTasksTest {

    private val zone = ZoneId.of("Europe/Berlin")
    private val today = LocalDate.of(2026, 12, 10)

    private fun millis(date: String, time: String) =
        LocalDateTime.of(LocalDate.parse(date), LocalTime.parse(time)).atZone(zone).toInstant().toEpochMilli()

    private var nextId = 100L

    /** Ganztägige Fälligkeit liegt auf lokaler Mitternacht, nicht UTC. */
    private fun task(title: String, date: String) =
        Task(nextId++, title, due = millis(date, "00:00"), dueAllDay = true)

    private fun taskAt(title: String, date: String, time: String) =
        Task(nextId++, title, due = millis(date, time), dueAllDay = false)

    private fun event(title: String, date: String, from: String, to: String) =
        Event(nextId++, title, millis(date, from), millis(date, to), allDay = false, color = 1)

    private fun allDayEvent(title: String, date: String): Event {
        val d = LocalDate.parse(date)
        return Event(
            nextId++, title,
            d.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            d.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            allDay = true, color = 2,
        )
    }

    private fun build(events: List<Event> = emptyList(), tasks: List<Task>, days: Int = 14) =
        AgendaBuilder.build(events, today, zone, days, tasks)

    private fun Agenda.summary(): List<String> = days.map { day ->
        day.date.toString() + (if (day.isToday) "*" else "") + ": " +
            day.items.joinToString(" | ") { "${it.kind.name.first()} ${it.title} ${it.time}" }
    }

    @Test
    fun `all-day task appears on its local day`() {
        assertEquals(
            listOf("2026-12-10*: ", "2026-12-12: T Berliner Brot AllDay"),
            build(tasks = listOf(task("Berliner Brot", "2026-12-12"))).summary(),
        )
    }

    @Test
    fun `tasks without time come before all-day and timed events`() {
        val agenda = build(
            events = listOf(
                event("Montagsspieler", "2026-12-13", "18:00", "20:00"),
                allDayEvent("Dritter Advent", "2026-12-13"),
            ),
            tasks = listOf(task("Glückwunschbuch", "2026-12-13")),
        )
        assertEquals(
            "2026-12-13: T Glückwunschbuch AllDay | E Dritter Advent AllDay | E Montagsspieler Range(18:00, 20:00)",
            agenda.summary().last(),
        )
    }

    @Test
    fun `tasks with time are sorted between timed events`() {
        val agenda = build(
            events = listOf(
                event("Früh", "2026-12-11", "09:00", "10:00"),
                event("Spät", "2026-12-11", "18:00", "19:00"),
            ),
            tasks = listOf(taskAt("Anrufen", "2026-12-11", "14:00")),
        )
        assertEquals(
            "2026-12-11: E Früh Range(09:00, 10:00) | T Anrufen At(14:00) | E Spät Range(18:00, 19:00)",
            agenda.summary().last(),
        )
    }

    @Test
    fun `overdue tasks go to the top of today`() {
        val agenda = build(
            events = listOf(allDayEvent("Game Awards", "2026-12-10")),
            tasks = listOf(
                task("Heute", "2026-12-10"),
                task("Vorgestern", "2026-12-08"),
                taskAt("Gestern mit Zeit", "2026-12-09", "15:00"),
            ),
        )
        assertEquals(
            listOf(
                "2026-12-10*: T Vorgestern Overdue(2026-12-08) | T Gestern mit Zeit Overdue(2026-12-09) | " +
                    "T Heute AllDay | E Game Awards AllDay",
            ),
            agenda.summary(),
        )
    }

    @Test
    fun `task due later today keeps its time and is not overdue`() {
        val agenda = build(tasks = listOf(taskAt("Später", "2026-12-10", "07:00")))
        assertEquals(listOf("2026-12-10*: T Später At(07:00)"), agenda.summary())
    }

    @Test
    fun `tasks outside the range are cut off`() {
        val agenda = build(tasks = listOf(task("Zu spät", "2026-12-17")), days = 7)
        assertEquals(listOf("2026-12-10*: "), agenda.summary())
    }

    @Test
    fun `task items carry task id and Google's task orange`() {
        val t = task("X", "2026-12-11")
        val item = build(tasks = listOf(t)).days.last().items.single()
        assertEquals(ItemKind.TASK, item.kind)
        assertEquals(t.id, item.id)
        assertEquals(TASK_COLOR, item.color)
    }

    @Test
    fun `task second lines`() {
        val items = build(
            tasks = listOf(task("Ohne", "2026-12-11"), taskAt("Mit", "2026-12-11", "14:00"), task("Alt", "2026-12-08")),
        ).days.flatMap { it.items }.associateBy { it.title }
        assertEquals(null, items.getValue("Ohne").secondLine(FileText.German))
        assertEquals("14:00 Uhr", items.getValue("Mit").secondLine(FileText.German))
        assertEquals("überfällig seit 8.12.", items.getValue("Alt").secondLine(FileText.German))
    }
}
