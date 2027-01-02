package eu.clearlauncher.app.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import eu.clearlauncher.app.R
import eu.clearlauncher.app.battery.BatteryState
import eu.clearlauncher.app.battery.BatteryTone
import eu.clearlauncher.app.battery.batteryState
import eu.clearlauncher.app.battery.chargeText
import eu.clearlauncher.app.battery.tone
import eu.clearlauncher.app.model.BuiltinWidgetItem
import eu.clearlauncher.app.text.rememberAppText
import eu.clearlauncher.app.ui.theme.LocalAppFont
import eu.clearlauncher.app.ui.theme.fixedLines

private val LowColor = Color(0xFFE5484D)
private val ChargingColor = Color(0xFF30A46C)
/** From this width or height on, there is room for words next to the ring. */
private val TextFrom = 100.dp

/** The battery on the homescreen: a ring with the percentage, and while charging the time until full. */
@Composable
fun BatteryWidget(item: BuiltinWidgetItem, width: Dp, height: Dp, ui: LauncherUiState, drag: DragController) {
    val context = LocalContext.current
    BuiltinWidgetFrame(
        item, ui, drag,
        onTap = { context.startSafely(Intent(Intent.ACTION_POWER_USAGE_SUMMARY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) },
    ) {
        BatteryFace(item, width - BuiltinPadding * 2, height - BuiltinPadding * 2)
    }
}

/** The widget's face, also used for its preview in the settings. */
@Composable
fun BatteryFace(item: BuiltinWidgetItem, width: Dp, height: Dp) {
    val battery = rememberBattery()
    val text = rememberAppText()
    val density = LocalDensity.current
    // Sized to the widget, so the system font scale must not grow it past the edge.
    fun fixed(size: Dp): TextUnit = with(density) { size.toSp() }
    val shadow = if (item.onGlass) null else with(density) {
        Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 1.dp.toPx()), 6.dp.toPx())
    }
    val percent = battery?.let { stringResource(R.string.percent, it.percent) } ?: "–"
    val untilFull = battery?.let { chargeText(it.remainingMs, text) }
    val description = listOfNotNull(stringResource(R.string.battery_percent, percent), untilFull).joinToString(", ")

    val content: @Composable () -> Unit = {
        val wide = width >= height * 1.6f
        val roomForText = maxOf(width, height) >= TextFrom
        val pad = if (min(width, height) < TextFrom) 8.dp else 14.dp
        val color = LocalContentColor.current
        Box(
            Modifier.fillMaxSize().clipToBounds().padding(pad).clearAndSetSemantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            if (wide && roomForText) {
                val ring = min(height - pad * 2, (width - pad * 2) * 0.5f)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BatteryRing(battery, percent, ring, shadow, ::fixed)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f, fill = false)) {
                        val title = (ring * 0.26f).coerceIn(12.dp, 20.dp)
                        Text(
                            stringResource(R.string.battery),
                            style = TextStyle(fontFamily = LocalAppFont.current, lineHeightStyle = fixedLines(LocalAppFont.current), fontSize = fixed(title), lineHeight = fixed(title * 1.25f), fontWeight = FontWeight.Medium, shadow = shadow),
                            color = color, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        if (untilFull != null) {
                            val small = (title * 0.8f).coerceAtLeast(11.dp)
                            Text(
                                untilFull,
                                style = TextStyle(fontFamily = LocalAppFont.current, lineHeightStyle = fixedLines(LocalAppFont.current), fontSize = fixed(small), lineHeight = fixed(small * 1.25f), shadow = shadow),
                                color = color.copy(alpha = 0.85f), maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            } else {
                val withText = roomForText && untilFull != null
                val below = if (withText) 36.dp else 0.dp
                val ring = min(width - pad * 2, height - pad * 2 - below).coerceAtLeast(24.dp)
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    BatteryRing(battery, percent, ring, shadow, ::fixed)
                    if (withText) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            untilFull.orEmpty(),
                            style = TextStyle(fontFamily = LocalAppFont.current, lineHeightStyle = fixedLines(LocalAppFont.current), fontSize = fixed(12.dp), lineHeight = fixed(15.dp), textAlign = TextAlign.Center, shadow = shadow),
                            color = color, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
    if (item.onGlass) BuiltinSurface(content)
    else CompositionLocalProvider(LocalContentColor provides Color.White) { content() }
}

@Composable
private fun BatteryRing(battery: BatteryState?, percent: String, size: Dp, shadow: Shadow?, fixed: (Dp) -> TextUnit) {
    val color = LocalContentColor.current
    val tone = battery?.tone() ?: BatteryTone.Normal
    val ringColor = when (tone) {
        BatteryTone.Low -> LowColor
        BatteryTone.Charging -> ChargingColor
        BatteryTone.Normal -> color
    }
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = this.size.minDimension * 0.09f
            val arc = Size(this.size.width - stroke, this.size.height - stroke)
            val corner = Offset(stroke / 2, stroke / 2)
            val style = Stroke(width = stroke, cap = StrokeCap.Round)
            drawArc(color.copy(alpha = 0.22f), 0f, 360f, false, corner, arc, style = style)
            if (battery != null && battery.percent > 0) {
                drawArc(ringColor, -90f, 360f * battery.percent / 100f, false, corner, arc, style = style)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (battery?.charging == true) {
                Icon(BoltSymbol, contentDescription = null, tint = color, modifier = Modifier.size(size * 0.22f))
            }
            Text(
                percent,
                style = TextStyle(
                    fontFamily = LocalAppFont.current,
                    lineHeightStyle = fixedLines(LocalAppFont.current),
                    fontSize = fixed(size * 0.23f), lineHeight = fixed(size * 0.28f), fontWeight = FontWeight.Medium, shadow = shadow,
                ),
                color = color, maxLines = 1, softWrap = false,
            )
        }
    }
}

/** The battery as Android reports it, only while the screen is visible; null until known. */
@Composable
fun rememberBattery(): BatteryState? {
    val context = LocalContext.current
    var state by remember { mutableStateOf<BatteryState?>(null) }
    LifecycleStartEffect(context) {
        val manager = context.getSystemService(BatteryManager::class.java)
        fun read(intent: Intent) {
            state = batteryState(
                level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
                scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1),
                status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1),
                remainingMs = runCatching { manager.computeChargeTimeRemaining() }.getOrDefault(-1L),
            )
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) = read(intent)
        }
        // Sticky: the current state comes back at once.
        ContextCompat.registerReceiver(
            context, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED,
        )?.let(::read)
        onStopOrDispose { context.unregisterReceiver(receiver) }
    }
    return state
}
