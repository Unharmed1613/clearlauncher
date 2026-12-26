package eu.clearlauncher.app.agenda

import eu.clearlauncher.app.R
import eu.clearlauncher.app.text.AppText
import eu.clearlauncher.app.text.date
import eu.clearlauncher.app.text.time
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Ein Termin-Vorkommen, so wie es CalendarContract.Instances liefert:
 * [begin]/[end] in Epoch-Millis, Ende exklusiv. Bei [allDay] sind beide UTC-Mitternacht.
 */
data class Event(
    val id: Long,
    val title: String,
    val begin: Long,
    val end: Long,
    val allDay: Boolean,
    val color: Int,
    val location: String? = null,
)

/** Offene Aufgabe. [due] in Epoch-Millis; bei [dueAllDay] zählt nur der lokale Tag. */
data class Task(
    val id: Long,
    val title: String,
    val due: Long,
    val dueAllDay: Boolean,
    /** Wo die Aufgabe liegt, zum Abhaken und Öffnen. */
    val ref: TaskRef? = null,
    val color: Int = TASK_COLOR,
)

sealed interface TaskRef

/** Aufgabe in Google Tasks. [webLink]: Link aus Google, den die Google-Tasks-App öffnet. */
data class GoogleTaskRef(val listId: String, val taskId: String, val webLink: String?) : TaskRef

/** Aufgabe in cleartasks. [seenDue]: Fälligkeit, wie cleartasks sie gemeldet hat. */
data class CleartasksRef(val authority: String, val id: Long, val seenDue: Long) : TaskRef

/** Aufgabenfarbe wie in Google Kalender (Dunkelmodus, gemessen). */
const val TASK_COLOR = 0xFFDC793A.toInt()

enum class ItemKind { EVENT, TASK }

data class Agenda(val days: List<AgendaDay>)

data class AgendaDay(val date: LocalDate, val isToday: Boolean, val items: List<AgendaItem>)

data class AgendaItem(
    /** Termin-ID (EVENT) oder abgeleitete Aufgaben-ID (TASK). */
    val id: Long,
    val title: String,
    val color: Int,
    val time: TimeLabel,
    /** Beginn des Vorkommens, zum Öffnen in Google Kalender. */
    val begin: Long,
    val end: Long,
    val location: String? = null,
    val kind: ItemKind = ItemKind.EVENT,
    /** Nur bei Aufgaben: Herkunft zum Abhaken und Öffnen. */
    val task: TaskRef? = null,
) {
    /** Zweite Zeile der Pille wie im Google-Widget, `null` bei ganztägig. */
    fun secondLine(text: AppText): String? {
        val place = location?.trim()?.takeIf { it.isNotEmpty() }
        return when {
            time is TimeLabel.AllDay -> null
            place == null || kind == ItemKind.TASK -> time.text(text)
            time is TimeLabel.Range -> text.get(R.string.time_and_place, text.time(time.from), place)
            else -> text.get(R.string.time_and_place, time.text(text).orEmpty(), place)
        }
    }
}

sealed interface TimeLabel {
    data object AllDay : TimeLabel
    data class Range(val from: LocalTime, val to: LocalTime) : TimeLabel {
        override fun toString() = "Range(${from.fmt()}, ${to.fmt()})"
    }
    data class From(val from: LocalTime) : TimeLabel {
        override fun toString() = "From(${from.fmt()})"
    }
    data class Until(val to: LocalTime) : TimeLabel {
        override fun toString() = "Until(${to.fmt()})"
    }
    /** Aufgabe mit Uhrzeit. */
    data class At(val time: LocalTime) : TimeLabel {
        override fun toString() = "At(${time.fmt()})"
    }
    /** Überfällige Aufgabe, fällig seit [since]. */
    data class Overdue(val since: LocalDate) : TimeLabel {
        override fun toString() = "Overdue($since)"
    }

    /** Zweite Zeile der Pille, `null` bei ganztägig. */
    fun text(text: AppText): String? = when (this) {
        AllDay -> null
        is Range -> text.get(R.string.time_range, text.time(from), text.time(to))
        is From -> text.get(R.string.time_from, text.time(from))
        is Until -> text.get(R.string.time_until, text.time(to))
        is At -> text.get(R.string.time_at, text.time(time))
        is Overdue -> text.get(R.string.time_overdue, text.date(since, "Md"))
    }
}

private val HHMM = DateTimeFormatter.ofPattern("HH:mm")
internal fun LocalTime.fmt(): String = format(HHMM)
