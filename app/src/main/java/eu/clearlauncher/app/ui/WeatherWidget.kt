package eu.clearlauncher.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.clearlauncher.app.R
import eu.clearlauncher.app.model.BuiltinWidgetItem
import eu.clearlauncher.app.model.DragSource
import eu.clearlauncher.app.model.WeatherPlace
import eu.clearlauncher.app.text.hour
import eu.clearlauncher.app.text.rememberAppText
import eu.clearlauncher.app.text.time
import eu.clearlauncher.app.weather.Coord
import eu.clearlauncher.app.weather.Day
import eu.clearlauncher.app.weather.Forecast
import eu.clearlauncher.app.weather.Hour
import eu.clearlauncher.app.weather.WeatherEntry
import eu.clearlauncher.app.weather.WeatherPolicy
import eu.clearlauncher.app.weather.WeatherSizes
import eu.clearlauncher.app.weather.WeatherTier
import eu.clearlauncher.app.weather.conditionLabel
import eu.clearlauncher.app.weather.dayDetail
import eu.clearlauncher.app.weather.dayLabel
import eu.clearlauncher.app.weather.dayRows
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import eu.clearlauncher.app.weather.weatherTier
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/** The forecast a weather widget shows, or why it shows none. */
sealed interface WeatherShown {
    data class Data(val entry: WeatherEntry, val name: String?) : WeatherShown
    /** Set to the location without permission to it: ask for a place. */
    data object NeedsPlace : WeatherShown
    /** Set to the location, permission given, but no fix yet. */
    data object Locating : WeatherShown
    data object NoData : WeatherShown
}

/** The coordinate a weather widget fetches for; null while the device location is unknown. */
fun WeatherPlace.coord(device: Coord?): Coord? = when (this) {
    is WeatherPlace.Fixed -> Coord(lat, lon)
    WeatherPlace.Device -> device
}

@Composable
fun rememberWeather(item: BuiltinWidgetItem): WeatherShown {
    val model = LocalLauncherModel.current
    val entries by model.weather.entries.collectAsState()
    val device by model.weather.device.collectAsState()
    val coord = item.place.coord(device)
        ?: return if (model.location.hasPermission()) WeatherShown.Locating else WeatherShown.NeedsPlace
    val entry = entries[coord.key()] ?: return WeatherShown.NoData
    val name = (item.place as? WeatherPlace.Fixed)?.name ?: entry.placeName
    return WeatherShown.Data(entry, name)
}

/** Yr's 10-day forecast for [coord]: the website of MET Norway, whose data the widget shows. */
fun yrUrl(coord: Coord): String =
    "https://www.yr.no/en/forecast/daily-table/" + String.format(Locale.ROOT, "%.3f,%.3f", coord.lat, coord.lon)

/** Opens Yr's forecast for [coord] in the browser. */
fun Context.openWeather(coord: Coord) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(yrUrl(coord))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.no_app_for_link, Toast.LENGTH_SHORT).show()
    }
}

/** What a tap on the weather widget does. */
sealed interface WeatherTap {
    /** The widget's settings, to choose a place or allow the location. */
    data object Settings : WeatherTap
    data class Forecast(val coord: Coord) : WeatherTap
}

/** [coord] of the widget's place; null while it is unknown. A tap always does something. */
fun weatherTap(coord: Coord?): WeatherTap = if (coord == null) WeatherTap.Settings else WeatherTap.Forecast(coord)

/** clearlauncher's own weather widget on the homescreen: drawn here, grows with its size. */
@Composable
fun WeatherWidget(item: BuiltinWidgetItem, width: Dp, height: Dp, ui: LauncherUiState, drag: DragController) {
    val context = LocalContext.current
    val shown = rememberWeather(item)
    val device by LocalLauncherModel.current.weather.device.collectAsState()
    BuiltinWidgetFrame(item, ui, drag, onTap = {
        when (val tap = weatherTap(item.place.coord(device))) {
            WeatherTap.Settings -> ui.weatherSettingsFor = item.id
            is WeatherTap.Forecast -> context.openWeather(tap.coord)
        }
    }) {
        WeatherCard(item, shown, width - BuiltinPadding * 2, height - BuiltinPadding * 2)
    }
}

/** The widget's face, also used for its preview in the settings. */
@Composable
fun WeatherCard(item: BuiltinWidgetItem, shown: WeatherShown, width: Dp, height: Dp) {
    BuiltinSurface {
        val tier = weatherTier(item.rect.w, item.rect.h, width.value, height.value)
        when (shown) {
            is WeatherShown.Data -> Forecast(shown, tier, height.value)
            WeatherShown.NeedsPlace -> Message(stringResource(R.string.weather_choose_place))
            WeatherShown.NoData -> Message(stringResource(R.string.weather_no_data))
            WeatherShown.Locating -> Message(stringResource(R.string.weather_locating))
        }
    }
}

@Composable
private fun Message(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = LocalContentColor.current, modifier = Modifier.padding(12.dp))
}

private fun Long.local() = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault())

private fun Double.degrees() = "${roundToInt()}°"

@Composable
private fun Forecast(shown: WeatherShown.Data, tier: WeatherTier, heightDp: Float) {
    val now = rememberMinuteClock()
    val forecast = remember(shown.entry, now) { shown.entry.forecast.at(now, ZoneId.systemDefault()) }
    val color = LocalContentColor.current
    when (tier) {
        WeatherTier.Compact -> Row(verticalAlignment = Alignment.CenterVertically) {
            WeatherIcon(forecast.now.sky, forecast.now.night, 30.dp, color)
            Spacer(Modifier.width(6.dp))
            Text(forecast.now.tempC.degrees(), fontSize = 24.sp, color = color)
        }
        else -> Column(
            Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = if (tier == WeatherTier.Wide) Arrangement.Center else Arrangement.Top,
        ) {
            when (tier) {
                is WeatherTier.Days -> LargeHeader(shown, forecast, now)
                else -> Header(shown, forecast, now)
            }
            when (tier) {
                is WeatherTier.Hours -> HourStrip(forecast.hours.take(tier.count))
                is WeatherTier.Days -> {
                    // The gap holds a thin line between the header and the days.
                    Box(Modifier.fillMaxWidth().height(WeatherSizes.DAY_LIST_GAP_DP.dp), contentAlignment = Alignment.Center) {
                        HorizontalDivider(thickness = 1.dp, color = color.copy(alpha = 0.25f))
                    }
                    // The days share what the header leaves; with a large system font the header
                    // and the rows grow, so fewer days fit, and the rest are left out, not cut.
                    val lineDp = with(LocalDensity.current) { MaterialTheme.typography.bodyMedium.lineHeight.toDp() }
                    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                        val rows = dayRows(maxHeight.value, maxOf(WeatherSizes.DAY_ROW_DP, lineDp.value + 10f), tier.count)
                        DayList(forecast.days.take(rows.count), rows.rowDp.dp, maxWidth)
                    }
                }
                else -> Unit
            }
        }
    }
}

/** Above the day list: big symbol and temperature, the condition in bold, high and low on the right. */
@Composable
private fun LargeHeader(shown: WeatherShown.Data, forecast: Forecast, now: Long) {
    val color = LocalContentColor.current
    val text = rememberAppText()
    val today = forecast.days.firstOrNull { it.date == LocalDate.now().toString() }
    val place = listOfNotNull(
        shown.name,
        WeatherPolicy.staleSince(shown.entry, now)?.let { stringResource(R.string.weather_as_of, text.time(it.local().toLocalTime())) },
    ).joinToString(" · ")
    Row(Modifier.fillMaxWidth().heightIn(min = WeatherSizes.DAYS_HEADER_DP.dp - 24.dp), verticalAlignment = Alignment.CenterVertically) {
        WeatherIcon(forecast.now.sky, forecast.now.night, 52.dp, color)
        Spacer(Modifier.width(12.dp))
        Text(forecast.now.tempC.degrees(), fontSize = 46.sp, color = color, maxLines = 1)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(conditionLabel(forecast.now.sky)),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (place.isNotEmpty()) {
                Text(place, style = MaterialTheme.typography.bodySmall, color = color.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (today != null) {
            Column(horizontalAlignment = Alignment.End) {
                Text("↑ " + today.maxC.degrees(), style = MaterialTheme.typography.bodyMedium, color = color)
                Text("↓ " + today.minC.degrees(), style = MaterialTheme.typography.bodyMedium, color = color.copy(alpha = 0.8f))
            }
        }
    }
}

@Composable
private fun Header(shown: WeatherShown.Data, forecast: Forecast, now: Long) {
    val color = LocalContentColor.current
    val text = rememberAppText()
    val today = forecast.days.firstOrNull { it.date == LocalDate.now().toString() }
    val details = listOfNotNull(
        stringResource(conditionLabel(forecast.now.sky)),
        today?.let { "↑${it.maxC.degrees()} ↓${it.minC.degrees()}" },
        WeatherPolicy.staleSince(shown.entry, now)?.let { stringResource(R.string.weather_as_of, text.time(it.local().toLocalTime())) },
    ).joinToString(" · ")
    Row(Modifier.fillMaxWidth().heightIn(min = WeatherSizes.HEADER_DP.dp - 24.dp), verticalAlignment = Alignment.CenterVertically) {
        WeatherIcon(forecast.now.sky, forecast.now.night, 40.dp, color)
        Spacer(Modifier.width(10.dp))
        Text(forecast.now.tempC.degrees(), fontSize = 34.sp, color = color)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            shown.name?.let {
                Text(it, style = MaterialTheme.typography.titleSmall, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(details, style = MaterialTheme.typography.bodySmall, color = color.copy(alpha = 0.8f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun HourStrip(hours: List<Hour>) {
    val text = rememberAppText()
    val color = LocalContentColor.current
    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        for (hour in hours) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text.hour(hour.time.local().hour), maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium, color = color.copy(alpha = 0.8f))
                WeatherIcon(hour.sky, hour.night, 24.dp, color, Modifier.padding(vertical = 4.dp))
                Text(hour.tempC.degrees(), style = MaterialTheme.typography.labelLarge, color = color)
            }
        }
    }
}

@Composable
private fun DayList(days: List<Day>, rowHeight: Dp, width: Dp) {
    val color = LocalContentColor.current
    val today = LocalDate.now()
    val text = rememberAppText()
    val labels = days.map { dayLabel(LocalDate.parse(it.date), today, text) }
    // As wide as the longest day name (it grows with the system font), but at most 40 % of the row.
    val labelStyle = MaterialTheme.typography.bodyMedium
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelWidth = remember(labels, labelStyle, density, width) {
        val widest = labels.maxOfOrNull { measurer.measure(it, labelStyle, maxLines = 1).size.width } ?: 0
        with(density) { widest.toDp() + 8.dp }.coerceIn(56.dp, width * 0.4f)
    }
    Column(Modifier.fillMaxWidth()) {
        days.forEachIndexed { i, day ->
            Row(Modifier.fillMaxWidth().height(rowHeight), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    labels[i],
                    style = labelStyle,
                    color = color,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(labelWidth),
                )
                WeatherIcon(day.sky, false, 24.dp, color)
                Spacer(Modifier.width(10.dp))
                Text(
                    dayDetail(day, text),
                    style = MaterialTheme.typography.bodySmall,
                    color = color.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text("${day.maxC.degrees()} / ${day.minC.degrees()}", style = MaterialTheme.typography.bodyMedium, color = color)
            }
        }
    }
}
