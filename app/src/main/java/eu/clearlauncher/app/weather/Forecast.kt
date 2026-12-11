package eu.clearlauncher.app.weather

import kotlinx.serialization.Serializable

/** Kinds of weather the widget draws a symbol for. */
enum class Sky { Clear, PartlyCloudy, Cloudy, Fog, Rain, Sleet, Snow, Thunder }

/** One hour: [time] in epoch milliseconds, [rainChance] in percent when the forecast has it. */
@Serializable
data class Hour(val time: Long, val tempC: Double, val sky: Sky, val night: Boolean, val rainChance: Int?)

/** One local day: [date] as yyyy-MM-dd. */
@Serializable
data class Day(val date: String, val maxC: Double, val minC: Double, val sky: Sky, val rainChance: Int?)

@Serializable
data class Forecast(val now: Hour, val hours: List<Hour>, val days: List<Day>)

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
