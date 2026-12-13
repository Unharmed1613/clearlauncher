package eu.clearlauncher.app.weather

import eu.clearlauncher.app.text.FileText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class MetNorwayTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    private val start = Instant.parse("2026-12-11T13:00:00Z")

    private fun entry(
        time: Instant, temp: Double, one: String?, oneProb: Double?, six: String?, max: Double?, min: Double?, sixProb: Double?,
        mm1: Double = 0.0, mm6: Double = 0.0,
    ): String {
        val parts = mutableListOf("\"instant\":{\"details\":{\"air_temperature\":$temp}}")
        if (one != null) {
            val prob = oneProb?.let { ",\"probability_of_precipitation\":$it" } ?: ""
            parts += "\"next_1_hours\":{\"summary\":{\"symbol_code\":\"$one\"},\"details\":{\"precipitation_amount\":$mm1$prob}}"
        }
        if (six != null) {
            val details = listOfNotNull(
                "\"precipitation_amount\":$mm6",
                max?.let { "\"air_temperature_max\":$it" },
                min?.let { "\"air_temperature_min\":$it" },
                sixProb?.let { "\"probability_of_precipitation\":$it" },
            ).joinToString(",")
            parts += "\"next_6_hours\":{\"summary\":{\"symbol_code\":\"$six\"},\"details\":{$details}}"
        }
        return "{\"time\":\"$time\",\"data\":{${parts.joinToString(",")}}}"
    }

    private fun doc(entries: List<String>) =
        "{\"type\":\"Feature\",\"properties\":{\"meta\":{\"updated_at\":\"2026-12-11T12:00:00Z\"},\"timeseries\":[${entries.joinToString(",")}]}}"

    /** Like a "complete" answer: 48 hourly steps, then 6-hourly steps up to 2026-12-19. */
    private val sample: String = run {
        val list = mutableListOf<String>()
        for (i in 0 until 48) {
            val symbol = if (i == 0) "partlycloudy_day" else "cloudy"
            val prob = if (i == 2) null else 10.0 * (i % 4)
            list += entry(start.plusSeconds(3600L * i), 5.0 + i % 5, symbol, prob, "cloudy", 9.0, 3.0, 20.0)
        }
        var t = Instant.parse("2026-12-13T18:00:00Z")
        while (t <= Instant.parse("2026-12-19T18:00:00Z")) {
            val onFifteenth = t.atZone(berlin).toLocalDate().toString() == "2026-12-15"
            val max = if (onFifteenth) 12.5 else 8.0
            val min = if (onFifteenth) -2.0 else 1.0
            list += entry(t, 4.0, null, null, "rain", max, min, 80.0)
            t = t.plusSeconds(6 * 3600L)
        }
        doc(list)
    }

    private val now = start.plusSeconds(30 * 60L).toEpochMilli()

    @Test
    fun skyOfReadsSymbolCodes() {
        assertEquals(Sky.PartlyCloudy to true, MetNorway.skyOf("partlycloudy_night"))
        assertEquals(Sky.Thunder to false, MetNorway.skyOf("heavyrainshowersandthunder_day"))
        assertEquals(Sky.Sleet to false, MetNorway.skyOf("lightsleet"))
        assertEquals(Sky.PartlyCloudy to false, MetNorway.skyOf("fair_day"))
        assertEquals(Sky.Clear to false, MetNorway.skyOf("clearsky_polartwilight"))
        assertEquals(Sky.Fog to false, MetNorway.skyOf("fog"))
        assertEquals(Sky.Snow to false, MetNorway.skyOf("heavysnowshowers_day"))
    }

    @Test
    fun urlRoundsCoordinatesToFourDecimals() {
        assertTrue(MetNorway.url(52.520008, 13.404954).endsWith("lat=52.52&lon=13.405"))
        assertTrue(MetNorway.url(52.520008, 13.404954).startsWith("https://api.met.no/weatherapi/locationforecast/2.0/complete?"))
    }

    @Test
    fun hoursStartAtTheNextFullHour() {
        val forecast = MetNorway.parse(sample, berlin, now).at(now, berlin)
        assertEquals(Instant.parse("2026-12-11T14:00:00Z").toEpochMilli(), forecast.hours.first().time)
        assertTrue(forecast.hours.size >= MetNorway.MAX_HOURS)
        assertTrue(forecast.hours.all { it.time > now })
    }

    @Test
    fun nowIsTheLatestStepNotAfterNow() {
        val forecast = MetNorway.parse(sample, berlin, now)
        assertEquals(start.toEpochMilli(), forecast.now.time)
        assertEquals(Sky.PartlyCloudy, forecast.now.sky)
        assertEquals(5.0, forecast.now.tempC, 0.0)
    }

    @Test
    fun laterLookDropsPastHoursAndMovesNow() {
        val later = now + 3 * 3600_000L // 16:30 UTC
        val forecast = MetNorway.parse(sample, berlin, now).at(later, berlin)
        assertEquals(Instant.parse("2026-12-11T16:00:00Z").toEpochMilli(), forecast.now.time)
        assertEquals(Instant.parse("2026-12-11T17:00:00Z").toEpochMilli(), forecast.hours.first().time)
    }

    @Test
    fun afterMidnightYesterdayIsGone() {
        val nextDay = Instant.parse("2026-12-12T00:10:00Z").toEpochMilli() // 01:10 in Berlin
        val forecast = MetNorway.parse(sample, berlin, now).at(nextDay, berlin)
        assertEquals("2026-12-12", forecast.days.first().date)
        assertEquals(MetNorway.MAX_DAYS, forecast.days.size)
    }

    @Test
    fun sixHourWindowReachingIntoTomorrowDoesNotSetTodaysLow() {
        val body = doc(
            listOf(
                entry(start, 5.0, "cloudy", 0.0, "cloudy", 6.0, 4.0, 0.0),
                // 23:00 in Berlin: its 6 hours end at 05:00 tomorrow, with a cold night.
                entry(Instant.parse("2026-12-11T22:00:00Z"), 4.0, "cloudy", 0.0, "cloudy", 4.5, -6.0, 0.0),
            ),
        )
        val today = MetNorway.parse(body, berlin, now).days.first()
        assertEquals(4.0, today.minC, 0.0)
        assertEquals(6.0, today.maxC, 0.0)
    }

    @Test
    fun sevenDaysFromTodayInTheLocalZone() {
        val forecast = MetNorway.parse(sample, berlin, now).at(now, berlin)
        assertEquals(7, forecast.days.size)
        assertEquals("2026-12-11", forecast.days[0].date)
        assertEquals("2026-12-17", forecast.days[6].date)
    }

    @Test
    fun laterDaysTakeMaxAndMinFromSixHourSteps() {
        val day = MetNorway.parse(sample, berlin, now).at(now, berlin).days[4]
        assertEquals("2026-12-15", day.date)
        assertEquals(12.5, day.maxC, 0.0)
        assertEquals(-2.0, day.minC, 0.0)
        assertEquals(Sky.Rain, day.sky)
        assertEquals(80, day.rainChance)
    }

    @Test
    fun missingProbabilityIsNull() {
        val forecast = MetNorway.parse(sample, berlin, now).at(now, berlin)
        val third = forecast.hours.first { it.time == start.plusSeconds(2 * 3600L).toEpochMilli() }
        assertNull(third.rainChance)
        assertEquals(10, forecast.hours.first().rainChance)
    }

    @Test
    fun dayWithoutStepsIsLeftOut() {
        val body = doc(
            listOf(
                entry(start, 5.0, "cloudy", 0.0, "cloudy", 6.0, 2.0, 0.0),
                entry(Instant.parse("2026-12-13T12:00:00Z"), 5.0, null, null, "rain", 7.0, 1.0, 60.0),
            ),
        )
        val days = MetNorway.parse(body, berlin, now).days
        assertEquals(listOf("2026-12-11", "2026-12-13"), days.map { it.date })
    }

    @Test
    fun rainAmountSumsHoursOrSixHourStepsWithoutDoubleCounting() {
        val body = doc(
            (0 until 4).map { i ->
                entry(start.plusSeconds(3600L * i), 5.0, "rain", null, "rain", 6.0, 4.0, null, mm1 = 0.5, mm6 = 9.0)
            } + entry(Instant.parse("2026-12-13T12:00:00Z"), 5.0, null, null, "rain", 7.0, 1.0, null, mm6 = 3.2),
        )
        val days = MetNorway.parse(body, berlin, now).days
        assertEquals(2.0, days[0].rainMm, 1e-9)
        assertEquals(3.2, days[1].rainMm, 1e-9)
    }

    @Test
    fun conditionLabelsAreInTheAppsLanguage() {
        assertEquals("Teils bewölkt", FileText.German.get(conditionLabel(Sky.PartlyCloudy)))
        assertEquals("Schneeregen", FileText.German.get(conditionLabel(Sky.Sleet)))
        assertEquals("Partly cloudy", FileText.English.get(conditionLabel(Sky.PartlyCloudy)))
    }

    /** A real answer for Berlin (MET Norway, CC BY 4.0), fetched on 2026-12-11 at 21:00 local time. */
    @Test
    fun parsesARealAnswer() {
        val body = javaClass.getResource("/met-complete-berlin.json")!!.readText()
        val now = Instant.parse("2026-12-11T20:10:00Z").toEpochMilli()
        val forecast = MetNorway.parse(body, berlin, now).at(now, berlin)
        assertEquals(Instant.parse("2026-12-11T20:00:00Z").toEpochMilli(), forecast.now.time)
        assertEquals(Sky.Rain, forecast.now.sky)
        assertTrue(forecast.hours.size >= MetNorway.MAX_HOURS)
        assertEquals(MetNorway.MAX_DAYS, forecast.days.size)
        assertEquals("2026-12-11", forecast.days.first().date)
        assertTrue(forecast.days.all { it.maxC >= it.minC })
        assertEquals(Sky.Sleet to false, MetNorway.skyOf("lightsleet"))
    }
}
