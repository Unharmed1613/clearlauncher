package eu.clearlauncher.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.clearlauncher.app.model.BuiltinWidgetItem
import eu.clearlauncher.app.model.DragSource
import eu.clearlauncher.app.model.WeatherPlace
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
import eu.clearlauncher.app.weather.dayRowHeightDp
import eu.clearlauncher.app.weather.weatherTier
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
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

/** Opens Google's weather page in the Google app, or a weather search in the browser. */
fun Context.openWeather() {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=wetter"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        startActivity(Intent(intent).setPackage("com.google.android.googlequicksearchbox"))
    } catch (e: ActivityNotFoundException) {
        runCatching { startActivity(intent) }
    }
}

/** clearlauncher's own weather widget on the homescreen: drawn here, grows with its size. */
@Composable
fun WeatherWidget(item: BuiltinWidgetItem, width: Dp, height: Dp, ui: LauncherUiState, drag: DragController) {
    val context = LocalContext.current
    val shown = rememberWeather(item)
    val currentItem by rememberUpdatedState(item)
    val currentShown by rememberUpdatedState(shown)
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<ImageBitmap?>(null) }

    val callbacks = remember(drag, ui) {
        object : ItemGestureCallbacks {
            override fun onTap(bounds: Rect) {
                if (currentShown == WeatherShown.NeedsPlace) ui.weatherSettingsFor = currentItem.id else context.openWeather()
            }
            override fun onLongPress(bounds: Rect) {
                scope.launch { snapshot = runCatching { layer.toImageBitmap() }.getOrNull() }
                ui.resizingWidgetId = currentItem.id
                ui.menu = MenuRequest(bounds, MenuKind.Builtin(currentItem.id))
            }
            override fun onDragStart(pointer: Offset, bounds: Rect) =
                drag.start(DragSource.Home(currentItem.id), DragVisual.Widget(snapshot), pointer, bounds)
            override fun onDragMove(pointer: Offset) = drag.move(pointer)
            override fun onDragEnd(pointer: Offset) = drag.end(pointer)
            override fun onDragCancel() = drag.cancel()
        }
    }

    val padding = 6.dp
    Box(
        Modifier
            .fillMaxSize()
            .itemGestures(item.id, callbacks)
            .padding(padding)
            .drawWithContent {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
            },
    ) {
        WeatherCard(item, shown, width - padding * 2, height - padding * 2)
    }
}

/** The current time, updated every minute while shown: past hours drop out without a new fetch. */
@Composable
private fun rememberMinuteClock(): Long {
    val time by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(60_000L - System.currentTimeMillis() % 60_000L)
            value = System.currentTimeMillis()
        }
    }
    return time
}

/** The widget's face, also used for its preview in the settings. */
@Composable
fun WeatherCard(item: BuiltinWidgetItem, shown: WeatherShown, width: Dp, height: Dp) {
    val model = LocalLauncherModel.current
    val layout by model.store.layout.collectAsState()
    val kind = layout.appearance.glass.kind
    val glass = glassActive(kind)
    val shape = RoundedCornerShape(24.dp)
    Box(
        Modifier
            .fillMaxSize()
            .then(
                if (glass) Modifier.glass(LocalGlass.current, shape, kind)
                else Modifier.clip(shape).background(Color.Black.copy(alpha = 0.35f)),
            ),
        contentAlignment = Alignment.Center,
    ) {
        val content: @Composable () -> Unit = {
            val tier = weatherTier(item.rect.w, item.rect.h, width.value, height.value)
            when (shown) {
                is WeatherShown.Data -> Forecast(shown, tier, height.value)
                WeatherShown.NeedsPlace -> Message("Ort wählen")
                WeatherShown.NoData -> Message("Keine Wetterdaten")
                WeatherShown.Locating -> Message("Standort wird ermittelt")
            }
        }
        if (glass) GlassContent(kind, content)
        else CompositionLocalProvider(LocalContentColor provides Color.White) { content() }
    }
}

@Composable
private fun Message(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = LocalContentColor.current, modifier = Modifier.padding(12.dp))
}

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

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
                    DayList(forecast.days.take(tier.count), dayRowHeightDp(heightDp, tier.count).dp)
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
    val today = forecast.days.firstOrNull { it.date == LocalDate.now().toString() }
    val place = listOfNotNull(
        shown.name,
        WeatherPolicy.staleSince(shown.entry, now)?.let { "Stand " + it.local().format(timeFormat) },
    ).joinToString(" · ")
    Row(Modifier.fillMaxWidth().height(WeatherSizes.DAYS_HEADER_DP.dp - 24.dp), verticalAlignment = Alignment.CenterVertically) {
        WeatherIcon(forecast.now.sky, forecast.now.night, 52.dp, color)
        Spacer(Modifier.width(12.dp))
        Text(forecast.now.tempC.degrees(), fontSize = 46.sp, color = color, maxLines = 1)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                conditionLabel(forecast.now.sky),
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
    val today = forecast.days.firstOrNull { it.date == LocalDate.now().toString() }
    val details = listOfNotNull(
        conditionLabel(forecast.now.sky),
        today?.let { "↑${it.maxC.degrees()} ↓${it.minC.degrees()}" },
        WeatherPolicy.staleSince(shown.entry, now)?.let { "Stand " + it.local().format(timeFormat) },
    ).joinToString(" · ")
    Row(Modifier.fillMaxWidth().height(WeatherSizes.HEADER_DP.dp - 24.dp), verticalAlignment = Alignment.CenterVertically) {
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
    val color = LocalContentColor.current
    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        for (hour in hours) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(hour.time.local().hour.toString(), style = MaterialTheme.typography.labelMedium, color = color.copy(alpha = 0.8f))
                WeatherIcon(hour.sky, hour.night, 24.dp, color, Modifier.padding(vertical = 4.dp))
                Text(hour.tempC.degrees(), style = MaterialTheme.typography.labelLarge, color = color)
            }
        }
    }
}

@Composable
private fun DayList(days: List<Day>, rowHeight: Dp) {
    val color = LocalContentColor.current
    val today = LocalDate.now()
    Column(Modifier.fillMaxWidth()) {
        for (day in days) {
            Row(Modifier.fillMaxWidth().height(rowHeight), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    dayLabel(LocalDate.parse(day.date), today),
                    style = MaterialTheme.typography.bodyMedium,
                    color = color,
                    maxLines = 1,
                    modifier = Modifier.width(100.dp),
                )
                WeatherIcon(day.sky, false, 24.dp, color)
                Spacer(Modifier.width(10.dp))
                Text(
                    dayDetail(day),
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
