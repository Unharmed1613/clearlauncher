package eu.clearlauncher.app.weather

import androidx.annotation.StringRes
import eu.clearlauncher.app.R
import eu.clearlauncher.app.text.AppText
import eu.clearlauncher.app.text.asLineStart
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.ZoneId
import kotlin.math.roundToInt

/** Kinds of weather the widget draws a symbol for. */
enum class Sky { Clear, PartlyCloudy, Cloudy, Fog, Rain, Sleet, Snow, Thunder }

/** One hour: [time] in epoch milliseconds, [rainChance] in percent when the forecast has it. */
@Serializable
data class Hour(val time: Long, val tempC: Double, val sky: Sky, val night: Boolean, val rainChance: Int?)

/** One local day: [date] as yyyy-MM-dd; [rainMm] the expected precipitation of the day. */
@Serializable
data class Day(val date: String, val maxC: Double, val minC: Double, val sky: Sky, val rainChance: Int?, val rainMm: Double = 0.0)

/** As fetched: [hours] start at the step of the fetch, [days] at the day of the fetch. */
@Serializable
data class Forecast(val now: Hour, val hours: List<Hour>, val days: List<Day>) {
    /** The forecast as seen at [nowMillis]: past hours and days dropped, the current hour as "now". */
    fun at(nowMillis: Long, zone: ZoneId): Forecast {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate().toString()
        val current = (listOf(now) + hours).filter { it.time <= nowMillis }.maxByOrNull { it.time } ?: now
        return Forecast(
            now = current,
            hours = hours.filter { it.time > nowMillis },
            days = days.filter { it.date >= today }.take(MetNorway.MAX_DAYS),
        )
    }
}

/** "Heute"/"Today" for [today], otherwise the weekday written out ("Samstag", "Saturday"). */
fun dayLabel(date: LocalDate, today: LocalDate, text: AppText): String =
    if (date == today) text.get(R.string.today)
    else date.dayOfWeek.getDisplayName(TextStyle.FULL_STANDALONE, text.locale).asLineStart(text.locale)

/**
 * The day's weather in words, plus the rain amount from 1 mm on
 * (MET has the chance of rain only for the Nordic countries; the amount everywhere).
 */
fun dayDetail(day: Day, text: AppText): String =
    text.get(conditionLabel(day.sky)) + if (day.rainMm >= 1.0) " · ${day.rainMm.roundToInt()} mm" else ""

@StringRes
fun conditionLabel(sky: Sky): Int = when (sky) {
    Sky.Clear -> R.string.sky_clear
    Sky.PartlyCloudy -> R.string.sky_partly_cloudy
    Sky.Cloudy -> R.string.sky_cloudy
    Sky.Fog -> R.string.sky_fog
    Sky.Rain -> R.string.sky_rain
    Sky.Sleet -> R.string.sky_sleet
    Sky.Snow -> R.string.sky_snow
    Sky.Thunder -> R.string.sky_thunder
}
