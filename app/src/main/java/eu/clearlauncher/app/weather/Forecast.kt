package eu.clearlauncher.app.weather

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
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

/** "Heute" for [today], otherwise the weekday written out ("Samstag"). */
fun dayLabel(date: LocalDate, today: LocalDate): String =
    if (date == today) "Heute" else date.dayOfWeek.getDisplayName(TextStyle.FULL_STANDALONE, Locale.GERMAN)

/**
 * The day's weather in words, plus the rain amount from 1 mm on
 * (MET has the chance of rain only for the Nordic countries; the amount everywhere).
 */
fun dayDetail(day: Day): String =
    conditionLabel(day.sky) + if (day.rainMm >= 1.0) " · ${day.rainMm.roundToInt()} mm" else ""

fun conditionLabel(sky: Sky): String = when (sky) {
    Sky.Clear -> "Klar"
    Sky.PartlyCloudy -> "Teils bewölkt"
    Sky.Cloudy -> "Bewölkt"
    Sky.Fog -> "Nebel"
    Sky.Rain -> "Regen"
    Sky.Sleet -> "Schneeregen"
    Sky.Snow -> "Schnee"
    Sky.Thunder -> "Gewitter"
}
