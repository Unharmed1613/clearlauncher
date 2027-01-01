package eu.clearlauncher.app.agenda

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CalendarContract
import eu.clearlauncher.app.R
import java.time.LocalDate
import java.time.ZoneId

/** Termin-Vorkommen der Kalender, die in Google Kalender ein Häkchen haben (VISIBLE = 1). */
class CalendarEventSource(private val context: Context) {

    fun hasPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** Vorkommen, die [fromMillis] bis [toMillis] berühren. Ganztägige liegen in UTC, daher großzügig abfragen. */
    fun events(fromMillis: Long, toMillis: Long): List<Event> {
        if (!hasPermission()) return emptyList()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, fromMillis - DAY)
            ContentUris.appendId(it, toMillis + DAY)
        }.build()
        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.DISPLAY_COLOR,
            CalendarContract.Instances.CALENDAR_COLOR_KEY,
            CalendarContract.Instances.EVENT_COLOR_KEY,
            CalendarContract.Instances.EVENT_LOCATION,
            CalendarContract.Instances.CALENDAR_ID,
        )
        val hidden = CalendarSelection(context).hiddenCalendarIds()
        val selection = "${CalendarContract.Instances.VISIBLE} = 1 AND " +
            // Without a status (local calendars) "!=" alone would drop the event: NULL is never unequal in SQL.
            "(${CalendarContract.Instances.STATUS} IS NULL OR " +
            "${CalendarContract.Instances.STATUS} != ${CalendarContract.Instances.STATUS_CANCELED})"
        val result = mutableListOf<Event>()
        context.contentResolver.query(uri, projection, selection, null, null)?.use { c ->
            while (c.moveToNext()) {
                if (c.getLong(9) in hidden) continue
                result += Event(
                    id = c.getLong(0),
                    title = c.getString(1)?.takeIf { it.isNotBlank() } ?: context.getString(R.string.event_untitled),
                    begin = c.getLong(2),
                    end = c.getLong(3),
                    allDay = c.getInt(4) == 1,
                    color = GoogleColors.display(c.getString(6), c.getString(7)?.takeIf { it.isNotEmpty() }, c.getInt(5)),
                    location = c.getString(8),
                )
            }
        }
        return result
    }

    /** Alle Kalender; [CalendarInfo.visible] = erscheint im Widget. */
    fun calendars(): List<CalendarInfo> {
        if (!hasPermission()) return emptyList()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.CALENDAR_COLOR,
            CalendarContract.Calendars.VISIBLE,
            CalendarContract.Calendars.CALENDAR_COLOR_KEY,
        )
        val hidden = CalendarSelection(context).hiddenCalendarIds()
        val result = mutableListOf<CalendarInfo>()
        context.contentResolver.query(CalendarContract.Calendars.CONTENT_URI, projection, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                result += CalendarInfo(c.getLong(0), c.getString(1) ?: "?", c.getString(2) ?: "?", GoogleColors.display(c.getString(5), null, c.getInt(3)), c.getInt(4) == 1 && c.getLong(0) !in hidden)
            }
        }
        return result.sortedWith(compareBy({ it.account }, { it.name }))
    }

    private companion object {
        const val DAY = 24 * 60 * 60 * 1000L
    }
}

/** Opens the calendar app at [date]. */
internal fun calendarTimeUri(date: LocalDate): Uri =
    CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
        .appendPath(date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli().toString()).build()

data class CalendarInfo(val id: Long, val name: String, val account: String, val color: Int, val visible: Boolean)
