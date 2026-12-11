package eu.clearlauncher.app.weather

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * Forecasts from MET Norway (api.met.no, Locationforecast 2.0 "complete"), free also for
 * commercial use under CC BY 4.0. "complete" rather than "compact": only it has the chance of
 * rain and the 6-hour highs and lows the daily list is built from. Hourly steps cover about
 * the first 2–3 days, 6-hour steps the rest.
 */
object MetNorway {
    private const val BASE = "https://api.met.no/weatherapi/locationforecast/2.0/complete"
    const val MAX_HOURS = 8
    const val MAX_DAYS = 7
    /** Kept beyond what is shown, so the widget can move on while the next fetch is not due. */
    private const val STORED_HOURS = 30
    private const val STORED_DAYS = MAX_DAYS + 2
    private const val SIX_HOURS = 6 * 3600_000L

    private val json = Json { ignoreUnknownKeys = true }

    /** MET asks for at most 4 decimals, so nearby requests share its cache. */
    fun coordinate(value: Double): String =
        BigDecimal.valueOf(value).setScale(4, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

    fun url(lat: Double, lon: Double): String = "$BASE?lat=${coordinate(lat)}&lon=${coordinate(lon)}"

    /** Symbol codes look like "lightrainshowers_day"; the suffix says day, night or polar twilight. */
    fun skyOf(symbolCode: String): Pair<Sky, Boolean> {
        val night = symbolCode.endsWith("_night")
        val base = symbolCode.substringBefore('_')
        val sky = when {
            "thunder" in base -> Sky.Thunder
            "sleet" in base -> Sky.Sleet
            "snow" in base -> Sky.Snow
            "rain" in base -> Sky.Rain
            "fog" in base -> Sky.Fog
            base.startsWith("partlycloudy") || base.startsWith("fair") -> Sky.PartlyCloudy
            "cloudy" in base -> Sky.Cloudy
            else -> Sky.Clear
        }
        return sky to night
    }

    fun parse(body: String, zone: ZoneId, nowMillis: Long): Forecast {
        val steps = json.decodeFromString<Doc>(body).properties.timeseries
            .map { Step(Instant.parse(it.time).toEpochMilli(), it.data) }
            .sortedBy { it.time }
        require(steps.isNotEmpty()) { "Empty forecast" }

        val current = steps.lastOrNull { it.time <= nowMillis } ?: steps.first()
        val hours = steps
            .filter { it.time >= current.time && it.data.next1 != null }
            .take(STORED_HOURS)
            .map { it.toHour() }

        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val days = steps
            .groupBy { Instant.ofEpochMilli(it.time).atZone(zone).toLocalDate() }
            .filterKeys { !it.isBefore(today) }
            .toSortedMap()
            .entries
            .take(STORED_DAYS)
            .map { (date, daySteps) ->
                val nextDay = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                val temps = daySteps.flatMap { s ->
                    // A 6-hour window that runs past midnight belongs partly to tomorrow.
                    val sixInDay = s.time + SIX_HOURS <= nextDay
                    listOfNotNull(
                        s.data.instant.details.temperature,
                        s.data.next6?.details?.max?.takeIf { sixInDay },
                        s.data.next6?.details?.min?.takeIf { sixInDay },
                    )
                }
                val noon = date.atTime(LocalTime.NOON).atZone(zone).toInstant().toEpochMilli()
                val middle = daySteps.minBy { abs(it.time - noon) }
                val symbol = middle.data.next6?.summary?.symbol ?: middle.data.next1?.summary?.symbol
                // Hourly steps carry 1-hour amounts; later steps only 6-hour ones. Never both for one step.
                val rain = daySteps.sumOf { s -> s.data.next1?.details?.amount ?: s.data.next6?.details?.amount ?: 0.0 }
                val chances = daySteps.flatMap { s ->
                    listOfNotNull(s.data.next1?.details?.chance, s.data.next6?.details?.chance)
                }
                Day(
                    date = date.toString(),
                    maxC = temps.max(),
                    minC = temps.min(),
                    sky = symbol?.let { skyOf(it).first } ?: Sky.Cloudy,
                    rainChance = chances.maxOrNull()?.roundToInt(),
                    rainMm = rain,
                )
            }

        return Forecast(current.toHour(), hours, days)
    }

    private class Step(val time: Long, val data: Data) {
        fun toHour(): Hour {
            val period = data.next1 ?: data.next6
            val (sky, night) = period?.summary?.symbol?.let(::skyOf) ?: (Sky.Cloudy to false)
            return Hour(
                time = time,
                tempC = data.instant.details.temperature ?: 0.0,
                sky = sky,
                night = night,
                rainChance = period?.details?.chance?.roundToInt(),
            )
        }
    }

    @Serializable
    private data class Doc(val properties: Properties)

    @Serializable
    private data class Properties(val timeseries: List<Entry>)

    @Serializable
    private data class Entry(val time: String, val data: Data)

    @Serializable
    private data class Data(
        val instant: Instant_,
        @SerialName("next_1_hours") val next1: Period? = null,
        @SerialName("next_6_hours") val next6: Period? = null,
    )

    @Serializable
    private data class Instant_(val details: InstantDetails)

    @Serializable
    private data class InstantDetails(@SerialName("air_temperature") val temperature: Double? = null)

    @Serializable
    private data class Period(val summary: Summary? = null, val details: PeriodDetails? = null)

    @Serializable
    private data class Summary(@SerialName("symbol_code") val symbol: String? = null)

    @Serializable
    private data class PeriodDetails(
        @SerialName("air_temperature_max") val max: Double? = null,
        @SerialName("air_temperature_min") val min: Double? = null,
        @SerialName("probability_of_precipitation") val chance: Double? = null,
        @SerialName("precipitation_amount") val amount: Double? = null,
    )
}
