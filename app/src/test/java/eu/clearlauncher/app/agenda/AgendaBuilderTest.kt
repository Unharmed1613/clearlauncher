package eu.clearlauncher.app.agenda

import eu.clearlauncher.app.text.AppText
import eu.clearlauncher.app.text.FileText
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

class AgendaBuilderTest {

    private val zone = ZoneId.of("Europe/Berlin")
    private val today = LocalDate.of(2026, 12, 10)

    private fun millis(date: String, time: String) =
        LocalDateTime.of(LocalDate.parse(date), LocalTime.parse(time)).atZone(zone).toInstant().toEpochMilli()

    /** Ganztägige Termine liefert CalendarContract als UTC-Mitternacht, Ende exklusiv. */
    private fun utcMidnight(date: String) =
        LocalDate.parse(date).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private var nextId = 1L
    private fun timed(title: String, date: String, from: String, endDate: String = date, to: String) =
        Event(nextId++, title, millis(date, from), millis(endDate, to), allDay = false, color = 1)

    private fun allDay(title: String, first: String, lastInclusive: String = first) =
        Event(
            nextId++, title, utcMidnight(first),
            utcMidnight(LocalDate.parse(lastInclusive).plusDays(1).toString()), allDay = true, color = 2,
        )

    private fun build(vararg events: Event, days: Int = 14) =
        AgendaBuilder.build(events.toList(), today, zone, days)

    private fun Agenda.summary(): List<String> = days.map { day ->
        day.date.toString() + (if (day.isToday) "*" else "") + ": " +
            day.items.joinToString(" | ") { "${it.title} ${it.time}" }
    }

    @Test
    fun `empty agenda still shows today`() {
        assertEquals(listOf("2026-12-10*: "), build().summary())
    }

    @Test
    fun `timed event on a later day appears with its range, empty days are skipped`() {
        val agenda = build(timed("Kühlschrank", "2026-12-11", "13:00", to = "18:00"))
        assertEquals(
            listOf("2026-12-10*: ", "2026-12-11: Kühlschrank Range(13:00, 18:00)"),
            agenda.summary(),
        )
    }

    @Test
    fun `all-day event stays on its local day regardless of UTC storage`() {
        val agenda = build(allDay("Game Awards", "2026-12-10"))
        assertEquals(listOf("2026-12-10*: Game Awards AllDay"), agenda.summary())
    }

    @Test
    fun `all-day events come first, then timed events by start time`() {
        val agenda = build(
            timed("Abend", "2026-12-13", "18:00", to = "20:00"),
            timed("Mittag", "2026-12-13", "12:00", to = "13:00"),
            allDay("Dritter Advent", "2026-12-13"),
        )
        assertEquals(
            "2026-12-13: Dritter Advent AllDay | Mittag Range(12:00, 13:00) | Abend Range(18:00, 20:00)",
            agenda.summary().last(),
        )
    }

    @Test
    fun `multi-day timed event shows from, whole day and until`() {
        val agenda = build(timed("Reise", "2026-12-11", "18:00", endDate = "2026-12-13", to = "10:00"))
        assertEquals(
            listOf(
                "2026-12-10*: ",
                "2026-12-11: Reise From(18:00)",
                "2026-12-12: Reise AllDay",
                "2026-12-13: Reise Until(10:00)",
            ),
            agenda.summary(),
        )
    }

    @Test
    fun `event ending exactly at midnight does not spill into the next day`() {
        val agenda = build(timed("Party", "2026-12-11", "20:00", endDate = "2026-12-12", to = "00:00"))
        assertEquals(listOf("2026-12-10*: ", "2026-12-11: Party Range(20:00, 00:00)"), agenda.summary())
    }

    @Test
    fun `multi-day all-day event appears on every day`() {
        val agenda = build(allDay("Ferien", "2026-12-11", "2026-12-12"))
        assertEquals(
            listOf("2026-12-10*: ", "2026-12-11: Ferien AllDay", "2026-12-12: Ferien AllDay"),
            agenda.summary(),
        )
    }

    @Test
    fun `event that started before today shows its remaining part today`() {
        val agenda = build(allDay("Urlaub", "2026-12-08", "2026-12-11"))
        assertEquals(
            listOf("2026-12-10*: Urlaub AllDay", "2026-12-11: Urlaub AllDay"),
            agenda.summary(),
        )
    }

    @Test
    fun `days outside the range are cut off`() {
        val agenda = build(
            timed("Drin", "2026-12-16", "10:00", to = "11:00"),
            timed("Draußen", "2026-12-17", "10:00", to = "11:00"),
            days = 7,
        )
        assertEquals(listOf("2026-12-10*: ", "2026-12-16: Drin Range(10:00, 11:00)"), agenda.summary())
    }

    @Test
    fun `past events of today are kept`() {
        val agenda = build(timed("Früh", "2026-12-10", "07:00", to = "08:00"))
        assertEquals(listOf("2026-12-10*: Früh Range(07:00, 08:00)"), agenda.summary())
    }

    @Test
    fun `items carry id, color and start for opening`() {
        val event = timed("X", "2026-12-11", "09:00", to = "10:00")
        val item = build(event).days.last().items.single()
        assertEquals(event.id, item.id)
        assertEquals(event.color, item.color)
        assertEquals(event.begin, item.begin)
    }

    @Test
    fun `second line shows start time and location like the Google widget`() {
        val event = timed("Impfung", "2026-12-14", "12:10", to = "13:10").copy(location = "Praxis Kraft")
        val item = build(event).days.last().items.single()
        assertEquals("12:10 Ort: Praxis Kraft", item.secondLine(FileText.German))
    }

    @Test
    fun `second line without location shows the time range`() {
        val item = build(timed("X", "2026-12-14", "12:10", to = "13:10").copy(location = " ")).days.last().items.single()
        assertEquals("12:10–13:10 Uhr", item.secondLine(FileText.German))
    }

    @Test
    fun `all-day items have no second line even with location`() {
        val item = build(allDay("Ferien", "2026-12-14").copy(location = "Berlin")).days.last().items.single()
        assertEquals(null, item.secondLine(FileText.German))
    }

    @Test
    fun `time labels format like the Google widget`() {
        assertEquals("13:00–18:00 Uhr", TimeLabel.Range(LocalTime.of(13, 0), LocalTime.of(18, 0)).text(FileText.German))
        assertEquals("ab 18:00 Uhr", TimeLabel.From(LocalTime.of(18, 0)).text(FileText.German))
        assertEquals("bis 10:00 Uhr", TimeLabel.Until(LocalTime.of(10, 0)).text(FileText.German))
        assertEquals(null, TimeLabel.AllDay.text(FileText.German))
    }

    @Test
    fun `ended timed events disappear, running and all-day ones stay`() {
        val now = millis("2026-12-10", "16:50")
        val events = listOf(
            timed("Vorbei", "2026-12-10", "13:00", to = "14:00"),
            timed("Endet jetzt", "2026-12-10", "16:00", to = "16:50"),
            timed("Läuft", "2026-12-10", "16:00", to = "17:00"),
            allDay("Ganztägig", "2026-12-10"),
            timed("Seit gestern", "2026-12-09", "20:00", endDate = "2026-12-10", to = "18:00"),
        )
        val agenda = AgendaBuilder.build(events, today, zone, 14, now = now)
        assertEquals(
            listOf("2026-12-10*: Ganztägig AllDay | Seit gestern Until(18:00) | Läuft Range(16:00, 17:00)"),
            agenda.summary(),
        )
    }

    @Test
    fun englishLabels() {
        val en = FileText.English
        assertEquals("1:00 PM–6:00 PM", TimeLabel.Range(LocalTime.of(13, 0), LocalTime.of(18, 0)).text(en))
        // In Arabic each time is a left-to-right island, otherwise "PM" jumps to the wrong side.
        val ar = object : AppText by en { override val locale = java.util.Locale.forLanguageTag("ar") }
        assertEquals("\u20661:00 PM\u2069–\u20666:00 PM\u2069", TimeLabel.Range(LocalTime.of(13, 0), LocalTime.of(18, 0)).text(ar))
        assertEquals("from 6:00 PM", TimeLabel.From(LocalTime.of(18, 0)).text(en))
        assertEquals("until 10:00 AM", TimeLabel.Until(LocalTime.of(10, 0)).text(en))
        assertEquals("2:00 PM", TimeLabel.At(LocalTime.of(14, 0)).text(en))
        assertEquals("overdue since 12/8", TimeLabel.Overdue(LocalDate.of(2026, 12, 8)).text(en))
        val item = AgendaItem(1, "Dentist", 0, TimeLabel.Range(LocalTime.of(12, 10), LocalTime.of(13, 10)), 0, 0, "High Street 1")
        assertEquals("12:10 PM at High Street 1", item.secondLine(en))
    }
}
