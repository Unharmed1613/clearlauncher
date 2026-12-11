package eu.clearlauncher.app.agenda

import android.content.Context

/** Kalender, die der Nutzer in der App ausgeschaltet hat (zusätzlich zu VISIBLE aus dem Kalenderspeicher). */
class CalendarSelection(context: Context) {
    private val prefs = context.getSharedPreferences("agenda_calendars", Context.MODE_PRIVATE)

    fun hiddenCalendarIds(): Set<Long> =
        prefs.getStringSet(KEY, emptySet())!!.mapNotNull { it.toLongOrNull() }.toSet()

    fun setShown(calendarId: Long, shown: Boolean) {
        val ids = hiddenCalendarIds().toMutableSet()
        if (shown) ids -= calendarId else ids += calendarId
        prefs.edit().putStringSet(KEY, ids.map { it.toString() }.toSet()).apply()
    }

    fun setHiddenCalendarIds(ids: Set<Long>) {
        prefs.edit().putStringSet(KEY, ids.map { it.toString() }.toSet()).apply()
    }

    private companion object {
        const val KEY = "hidden_calendar_ids"
    }
}
