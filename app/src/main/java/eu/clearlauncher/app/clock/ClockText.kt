package eu.clearlauncher.app.clock

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.floor

/** "22:41" in 24 hours; "10:41" in 12 hours, without a leading zero or AM/PM. */
fun timeText(epochMs: Long, zone: ZoneId, is24h: Boolean): String {
    val time = Instant.ofEpochMilli(epochMs).atZone(zone)
    return if (is24h) "%02d:%02d".format(time.hour, time.minute)
    else "%d:%02d".format((time.hour % 12).let { if (it == 0) 12 else it }, time.minute)
}

private val dateFormat = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)

/** "Freitag, 11. Dezember". */
fun dateText(date: LocalDate): String = date.format(dateFormat)

/** The next alarm: "Sa 07:00". */
fun alarmText(triggerMs: Long, zone: ZoneId, is24h: Boolean): String {
    val day = Instant.ofEpochMilli(triggerMs).atZone(zone).dayOfWeek
        .getDisplayName(TextStyle.SHORT_STANDALONE, Locale.GERMAN).removeSuffix(".")
    return day + " " + timeText(triggerMs, zone, is24h)
}

/** Text sizes of the clock, in sp measured without the system font scale. */
data class ClockSizes(val timeSp: Float, val dateSp: Float)

private const val TIME_WIDTH_PER_SP = 3.1f // "22:41" is about 3.1 × its font size wide
private const val TIME_LINE = 1.4f // measured on the phone: the big time takes 1.4 × its size
private const val SMALL_LINE = 1.3f
private const val DATE_RATIO = 0.28f

/** The largest time that fits a card [widthDp] × [heightDp], with the date (and the alarm) below. */
fun clockSizes(widthDp: Float, heightDp: Float, hasAlarm: Boolean): ClockSizes {
    val smallLines = if (hasAlarm) 2 else 1
    val byWidth = (widthDp - 24f) / TIME_WIDTH_PER_SP
    val byHeight = (heightDp - 16f) / (TIME_LINE + smallLines * SMALL_LINE * DATE_RATIO)
    val time = floor(minOf(byWidth, byHeight)).coerceIn(18f, 140f)
    val date = floor(time * DATE_RATIO).coerceIn(11f, 24f)
    return ClockSizes(time, date)
}
