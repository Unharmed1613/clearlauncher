package eu.clearlauncher.app.agenda

import eu.clearlauncher.app.R
import eu.clearlauncher.app.text.AppText
import eu.clearlauncher.app.text.time
import java.time.LocalDate
import java.time.ZoneId

/** Days the lock screen looks at: today and tomorrow. */
const val LOCK_AGENDA_DAYS = 2

/** What the lock screen shows: the rest of one day, the next thing first. */
data class LockAgendaContent(val date: LocalDate, val isToday: Boolean, val items: List<AgendaItem>)

/** The rest of today, else tomorrow, else null. [agenda] is built for the moment [now]. */
fun lockAgendaContent(agenda: Agenda, now: Long): LockAgendaContent? {
    val today = agenda.days.first { it.isToday }.date
    val day = agenda.days.firstOrNull { it.date <= today.plusDays(1) && it.items.isNotEmpty() } ?: return null
    val (next, rest) = day.items.partition { it.hasTime && !it.isPastTask(now) }
    return LockAgendaContent(day.date, day.isToday, next + rest)
}

/** When the lock screen changes by itself: an event ends, a task's time passes, or the day is over. */
fun nextLockRefresh(agenda: Agenda, now: Long, zone: ZoneId): Long {
    val today = agenda.days.first { it.isToday }
    val midnight = today.date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    return today.items.filter { it.hasTime }.map { it.end }.filter { it > now }.plus(midnight).min()
}

/** "11:00–12:00 Dentist", a task with a circle in front. Never the place: anyone can read the lock screen. */
fun AgendaItem.lockLine(text: AppText): String {
    val name = title.trim().replace(Regex("\\s+"), " ")
    val line = when (time) {
        TimeLabel.AllDay -> name
        is TimeLabel.Range -> "${text.time(time.from)}${if (time.to == time.from) "" else "–" + text.time(time.to)} $name"
        is TimeLabel.At -> "${text.time(time.time)} $name"
        is TimeLabel.From, is TimeLabel.Until, is TimeLabel.Overdue -> "$name · ${time.text(text)}"
    }
    return if (kind == ItemKind.TASK) text.get(R.string.lock_agenda_task, line) else line
}

private val AgendaItem.hasTime get() = time !is TimeLabel.AllDay && time !is TimeLabel.Overdue

private fun AgendaItem.isPastTask(now: Long) = kind == ItemKind.TASK && end <= now
