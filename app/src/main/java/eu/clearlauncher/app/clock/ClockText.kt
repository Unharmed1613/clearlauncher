package eu.clearlauncher.app.clock

import eu.clearlauncher.app.text.AppText
import eu.clearlauncher.app.text.asLineStart
import eu.clearlauncher.app.text.date
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.floor

/** "22:41" in 24 hours; "10:41" in 12 hours, without a leading zero or AM/PM. */
fun timeText(epochMs: Long, zone: ZoneId, is24h: Boolean): String {
    val time = Instant.ofEpochMilli(epochMs).atZone(zone)
    return if (is24h) "%02d:%02d".format(Locale.ROOT, time.hour, time.minute)
    else "%d:%02d".format(Locale.ROOT, (time.hour % 12).let { if (it == 0) 12 else it }, time.minute)
}

/** "Freitag, 11. Dezember", "Friday, December 11". */
fun dateText(date: LocalDate, text: AppText): String = text.date(date, "EEEEdMMMM").asLineStart(text.locale)

/** The next alarm: "Sa 07:00"; in 12 hours with AM/PM, so an evening alarm is not read as morning. */
fun alarmText(triggerMs: Long, zone: ZoneId, is24h: Boolean, locale: Locale): String {
    val time = Instant.ofEpochMilli(triggerMs).atZone(zone)
    val day = time.dayOfWeek.getDisplayName(TextStyle.SHORT_STANDALONE, locale).removeSuffix(".").asLineStart(locale)
    val suffix = if (is24h) "" else if (time.hour < 12) " AM" else " PM"
    return day + " " + timeText(triggerMs, zone, is24h) + suffix
}

/**
 * The alarm to show, or null. Automation apps such as MacroDroid register their background checks as
 * alarm clocks; unlike a clock app they give no page to open ([hasAlarmPage]), so those stay hidden.
 */
fun shownAlarm(triggerMs: Long?, hasAlarmPage: Boolean): Long? = triggerMs.takeIf { hasAlarmPage }

/**
 * Text sizes of the clock, in sp measured without the system font scale, and which of the parts
 * below the time fit: the date, and the alarm in its pill.
 */
data class ClockSizes(
    val timeSp: Float,
    val dateSp: Float,
    val alarmSp: Float,
    val showDate: Boolean,
    val showAlarm: Boolean,
)

private const val TIME_WIDTH_PER_SP = 3.1f // "22:41" is about 3.1 × its font size wide
private const val DATE_WIDTH_PER_SP = 12.5f // "Donnerstag, 30. September", the longest date
private const val TIME_LINE = 1.4f // measured on the phone: the big time takes 1.4 × its size
private const val SMALL_LINE = 1.3f
private const val DATE_RATIO = 0.19f
private const val ALARM_RATIO = 0.85f // the alarm is a bit smaller than the date
/** The alarm pill's padding (2 × 3 dp) and its gap below the date (8 dp). */
const val ALARM_PILL_EXTRA_DP = 14f
/** The time uses this share of the room it could take, so it does not crowd the card. */
private const val TIME_SCALE = 0.82f
private const val MIN_TIME = 18f
private const val MAX_TIME = 140f
private const val MIN_DATE = 11f
private const val MAX_DATE = 20f
private const val MIN_ALARM = 10f

private fun alarmSize(date: Float) = floor(date * ALARM_RATIO).coerceAtLeast(MIN_ALARM)

/**
 * The largest time that fits a card [widthDp] × [heightDp], with the date and the alarm below.
 * When they do not fit, the alarm goes first, then the date; the time alone always fits.
 */
fun clockSizes(widthDp: Float, heightDp: Float, hasAlarm: Boolean): ClockSizes {
    val room = heightDp - 16f
    val byWidth = (widthDp - 24f) / TIME_WIDTH_PER_SP
    val dateByWidth = floor((widthDp - 24f) / DATE_WIDTH_PER_SP)
    for (alarm in if (hasAlarm) listOf(true, false) else listOf(false)) {
        val pill = if (alarm) ALARM_PILL_EXTRA_DP else 0f
        val smallShare = SMALL_LINE * DATE_RATIO * (1f + if (alarm) ALARM_RATIO else 0f)
        val first = floor(minOf(byWidth, (room - pill) / (TIME_LINE + smallShare)))
        val date = floor(first * DATE_RATIO).coerceIn(MIN_DATE, MAX_DATE).coerceAtMost(dateByWidth)
        if (date < MIN_DATE) break // the date does not fit the width at a readable size
        val alarmSp = alarmSize(date)
        val below = SMALL_LINE * date + if (alarm) SMALL_LINE * alarmSp + pill else 0f
        // With the small sizes settled, the time takes what is left.
        val time = floor(minOf(byWidth, (room - below) / TIME_LINE) * TIME_SCALE).coerceAtMost(MAX_TIME)
        if (time >= MIN_TIME) return ClockSizes(time, date, alarmSp, showDate = true, showAlarm = alarm)
    }
    val time = floor(minOf(byWidth, room / TIME_LINE) * TIME_SCALE).coerceIn(8f, MAX_TIME)
    return ClockSizes(time, MIN_DATE, MIN_ALARM, showDate = false, showAlarm = false)
}
