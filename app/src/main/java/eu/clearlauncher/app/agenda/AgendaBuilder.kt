package eu.clearlauncher.app.agenda

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Baut aus rohen Termin-Vorkommen die Tagesliste des Widgets.
 *
 * - Ganztägige Termine werden in UTC gelesen (so speichert sie CalendarContract).
 * - Mehrtägige Termine erscheinen an jedem Tag: „ab“, ganztägig, „bis“.
 * - Pro Tag: erst ganztägige, dann nach Beginn sortiert.
 * - Leere Tage fallen weg, Heute ist immer enthalten.
 * - Termine mit Uhrzeit, die vor [now] geendet haben, fallen weg (ganztägige bleiben bis Mitternacht).
 * - Zeitraum: [today] bis [today] + [days] - 1.
 */
object AgendaBuilder {

    fun build(events: List<Event>, today: LocalDate, zone: ZoneId, days: Int, tasks: List<Task> = emptyList(), now: Long? = null): Agenda {
        val last = today.plusDays(days.toLong() - 1)
        val byDate = sortedMapOf<LocalDate, MutableList<Placed>>()
        byDate[today] = mutableListOf()

        for (event in events) {
            if (now != null && !event.allDay && event.end <= now) continue
            for ((date, label) in occurrences(event, zone)) {
                if (date < today || date > last) continue
                byDate.getOrPut(date) { mutableListOf() } += Placed.of(event, label)
            }
        }

        for (task in tasks) {
            val (date, label) = placement(task, today, zone)
            if (date > last) continue
            byDate.getOrPut(date) { mutableListOf() } += Placed.of(task, label)
        }

        return Agenda(
            byDate.map { (date, placed) ->
                AgendaDay(
                    date = date,
                    isToday = date == today,
                    items = placed.sortedWith(ORDER).map { it.item },
                )
            },
        )
    }

    private data class Placed(val item: AgendaItem) {
        val label get() = item.time

        /** Gruppe am Tag: überfällige Aufgaben, Aufgaben ohne Zeit, ganztägige Termine, dann alles mit Zeit. */
        val group: Int get() = when {
            label is TimeLabel.Overdue -> 0
            item.kind == ItemKind.TASK && label is TimeLabel.AllDay -> 1
            label is TimeLabel.AllDay -> 2
            else -> 3
        }

        companion object {
            fun of(event: Event, label: TimeLabel) = Placed(
                AgendaItem(event.id, event.title, event.color, label, event.begin, event.end, event.location),
            )

            fun of(task: Task, label: TimeLabel) = Placed(
                AgendaItem(task.id, task.title, task.color, label, task.due, task.due, kind = ItemKind.TASK, task = task.ref),
            )
        }
    }

    private val ORDER = compareBy<Placed>(
        { it.group },
        { (it.label as? TimeLabel.Overdue)?.since },
        { startOfLabel(it.label) },
        { it.item.title },
    )

    /** Tag und Beschriftung einer Aufgabe; überfällige landen bei Heute. */
    private fun placement(task: Task, today: LocalDate, zone: ZoneId): Pair<LocalDate, TimeLabel> {
        val due = Instant.ofEpochMilli(task.due).atZone(zone)
        val date = due.toLocalDate()
        return when {
            date < today -> today to TimeLabel.Overdue(date)
            task.dueAllDay -> date to TimeLabel.AllDay
            else -> date to TimeLabel.At(due.toLocalTime())
        }
    }

    private fun startOfLabel(label: TimeLabel): LocalTime = when (label) {
        TimeLabel.AllDay, is TimeLabel.Until, is TimeLabel.Overdue -> LocalTime.MIN
        is TimeLabel.At -> label.time
        is TimeLabel.Range -> label.from
        is TimeLabel.From -> label.from
    }

    /** Alle Tage, an denen der Termin erscheint, jeweils mit Beschriftung. */
    private fun occurrences(event: Event, zone: ZoneId): List<Pair<LocalDate, TimeLabel>> {
        if (event.allDay) {
            val first = Instant.ofEpochMilli(event.begin).atZone(ZoneOffset.UTC).toLocalDate()
            val endExclusive = Instant.ofEpochMilli(event.end).atZone(ZoneOffset.UTC).toLocalDate()
            val lastDay = if (endExclusive > first) endExclusive.minusDays(1) else first
            return datesBetween(first, lastDay).map { it to TimeLabel.AllDay }
        }

        val start = Instant.ofEpochMilli(event.begin).atZone(zone)
        val end = Instant.ofEpochMilli(event.end).atZone(zone)
        val firstDay = start.toLocalDate()
        val lastDay = if (event.end > event.begin) {
            Instant.ofEpochMilli(event.end - 1).atZone(zone).toLocalDate()
        } else {
            firstDay
        }

        if (firstDay == lastDay) {
            return listOf(firstDay to TimeLabel.Range(start.toLocalTime(), end.toLocalTime()))
        }

        val endsAtMidnight = end.toLocalTime() == LocalTime.MIDNIGHT
        return datesBetween(firstDay, lastDay).map { date ->
            date to when {
                date == firstDay -> TimeLabel.From(start.toLocalTime())
                date == lastDay && !endsAtMidnight -> TimeLabel.Until(end.toLocalTime())
                else -> TimeLabel.AllDay
            }
        }
    }

    private fun datesBetween(first: LocalDate, last: LocalDate): List<LocalDate> =
        generateSequence(first) { it.plusDays(1) }.takeWhile { it <= last }.toList()
}
