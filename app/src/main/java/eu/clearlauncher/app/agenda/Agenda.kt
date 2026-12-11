package eu.clearlauncher.app.agenda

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
    /** Wo die Aufgabe in Google Tasks liegt, zum Abhaken und Öffnen. */
    val ref: TaskRef? = null,
)

/** Aufgabe in Google Tasks. [webLink]: Link aus Google, den die Google-Tasks-App öffnet. */
data class TaskRef(val listId: String, val taskId: String, val webLink: String?)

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
    fun secondLine(): String? {
        val place = location?.trim()?.takeIf { it.isNotEmpty() }
        return when {
            time is TimeLabel.AllDay -> null
            place == null || kind == ItemKind.TASK -> time.text()
            time is TimeLabel.Range -> "${time.from.fmt()} Ort: $place"
            else -> "${time.text()} Ort: $place"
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
    fun text(): String? = when (this) {
        AllDay -> null
        is Range -> "${from.fmt()}–${to.fmt()} Uhr"
        is From -> "ab ${from.fmt()} Uhr"
        is Until -> "bis ${to.fmt()} Uhr"
        is At -> "${time.fmt()} Uhr"
        is Overdue -> "überfällig seit ${since.dayOfMonth}.${since.monthValue}."
    }
}

private val HHMM = DateTimeFormatter.ofPattern("HH:mm")
internal fun LocalTime.fmt(): String = format(HHMM)
