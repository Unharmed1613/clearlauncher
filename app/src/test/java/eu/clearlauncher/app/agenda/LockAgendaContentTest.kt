package eu.clearlauncher.app.agenda

import eu.clearlauncher.app.text.FileText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

class LockAgendaContentTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val today = LocalDate.of(2026, 12, 14)
    private val tomorrow = "2026-12-15"
    private val now = millis("2026-12-14", "10:00")

    private fun millis(date: String, time: String) =
        LocalDateTime.of(LocalDate.parse(date), LocalTime.parse(time)).atZone(zone).toInstant().toEpochMilli()

    private fun utc(date: String) = LocalDate.parse(date).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private fun timed(title: String, from: String, to: String, date: String = "2026-12-14", endDate: String = date) =
        Event(1, title, millis(date, from), millis(endDate, to), allDay = false, color = 1, location = "Berlin")

    private fun allDay(title: String, date: String = "2026-12-14") =
        Event(1, title, utc(date), utc(LocalDate.parse(date).plusDays(1).toString()), allDay = true, color = 1)

    private fun task(title: String, date: String = "2026-12-14", time: String? = null) =
        Task(1, title, millis(date, time ?: "00:00"), dueAllDay = time == null)

    private fun agenda(events: List<Event> = emptyList(), tasks: List<Task> = emptyList(), at: Long = now) =
        AgendaBuilder.build(events, today, zone, 14, tasks, at)

    private fun lines(agenda: Agenda) = lockAgendaContent(agenda, now)?.items?.map { it.lockLine(FileText.German) }

    @Test
    fun `nothing today or tomorrow shows nothing`() {
        assertNull(lockAgendaContent(agenda(), now))
        assertNull(lockAgendaContent(agenda(listOf(timed("Später", "09:00", "10:00", "2026-12-16"))), now))
    }

    @Test
    fun `today is shown as long as something is left`() {
        val content = lockAgendaContent(agenda(listOf(timed("Zahnarzt", "11:00", "12:00"), timed("Team", "09:00", "10:00", tomorrow))), now)!!
        assertTrue(content.isToday)
        assertEquals(listOf("Zahnarzt"), content.items.map { it.title })
    }

    @Test
    fun `a finished day gives way to tomorrow`() {
        val content = lockAgendaContent(agenda(listOf(timed("Früh", "08:00", "09:00"), timed("Team", "09:00", "10:00", tomorrow))), now)!!
        assertFalse(content.isToday)
        assertEquals(LocalDate.parse(tomorrow), content.date)
        assertEquals(listOf("Team"), content.items.map { it.title })
    }

    @Test
    fun `what has a time comes first, a task whose time has passed does not`() {
        val agenda = agenda(
            listOf(allDay("Feiertag"), timed("Zahnarzt", "11:00", "12:00"), timed("Läuft", "09:30", "10:30")),
            listOf(task("Paket"), task("Alt", "2026-12-12"), task("Vorbei", time = "08:00"), task("Anruf", time = "15:00")),
        )
        assertEquals(
            listOf("Läuft", "Zahnarzt", "Anruf", "Alt", "Paket", "Feiertag", "Vorbei"),
            lockAgendaContent(agenda, now)!!.items.map { it.title },
        )
    }

    @Test
    fun `lines carry time and title but no place`() {
        assertEquals(
            listOf("11:00–12:00 Zahnarzt", "○ 15:00 Anruf", "Reise · ab 22:00 Uhr", "○ Alt · überfällig seit 12.12.", "○ Paket", "Feiertag"),
            lines(
                agenda(
                    listOf(allDay("Feiertag"), timed("Zahnarzt", "11:00", "12:00"), timed("Reise", "22:00", "06:00", endDate = tomorrow)),
                    listOf(task("Paket"), task("Alt", "2026-12-12"), task("Anruf", time = "15:00")),
                ),
            ),
        )
    }

    @Test
    fun `a title with line breaks stays on one line, a moment has one time`() {
        assertEquals(listOf("11:00 Erste Zweite"), lines(agenda(listOf(timed("Erste\n  Zweite ", "11:00", "11:00")))))
    }

    @Test
    fun `refreshes at the next end, task time or midnight`() {
        val events = listOf(timed("Läuft", "09:30", "10:30"), timed("Zahnarzt", "11:00", "12:00"), allDay("Feiertag"))
        assertEquals(millis("2026-12-14", "10:30"), nextLockRefresh(agenda(events), now, zone))
        assertEquals(millis("2026-12-14", "10:15"), nextLockRefresh(agenda(events, listOf(task("Anruf", time = "10:15"))), now, zone))
        val midnight = millis("2026-12-15", "00:00")
        assertEquals(midnight, nextLockRefresh(agenda(listOf(allDay("Feiertag")), listOf(task("Vorbei", time = "08:00"))), now, zone))
        assertEquals(midnight, nextLockRefresh(agenda(listOf(timed("Reise", "22:00", "06:00", endDate = tomorrow))), now, zone))
    }
}
