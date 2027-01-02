package eu.clearlauncher.app.ui

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.provider.AlarmClock
import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import eu.clearlauncher.app.clock.alarmText
import eu.clearlauncher.app.clock.clockSizes
import eu.clearlauncher.app.clock.dateText
import eu.clearlauncher.app.clock.shownAlarm
import eu.clearlauncher.app.clock.timeText
import eu.clearlauncher.app.model.BuiltinWidgetItem
import eu.clearlauncher.app.text.rememberAppText
import eu.clearlauncher.app.ui.theme.LocalAppFont
import eu.clearlauncher.app.ui.theme.fixedLines
import java.time.Instant
import java.time.ZoneId

/** clearlauncher's own clock on the homescreen: big time, the date below and the next alarm. */
@Composable
fun ClockWidget(item: BuiltinWidgetItem, width: Dp, height: Dp, ui: LauncherUiState, drag: DragController) {
    val context = LocalContext.current
    BuiltinWidgetFrame(item, ui, drag, onTap = { context.openAlarms() }) {
        ClockFace(item, width - BuiltinPadding * 2, height - BuiltinPadding * 2)
    }
}

/** Opens the alarms of the clock app. */
fun Context.openAlarms() {
    runCatching { startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** The clock's face, also used for its preview in the settings. */
@Composable
fun ClockFace(item: BuiltinWidgetItem, width: Dp, height: Dp) {
    val context = LocalContext.current
    val now = rememberMinuteClock()
    val alarm = rememberNextAlarm().takeIf { item.showAlarm }
    val text = rememberAppText()
    val is24h = DateFormat.is24HourFormat(context)
    val zone = ZoneId.systemDefault()
    val sizes = clockSizes(width.value, height.value, hasAlarm = alarm != null)
    val density = LocalDensity.current
    // Sized to the widget, so the system font scale must not grow it past the edge.
    fun fixed(sp: Float): TextUnit = with(density) { sp.dp.toSp() }
    val shadow = if (item.onGlass) null else with(density) {
        Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 1.dp.toPx()), 6.dp.toPx())
    }

    val content: @Composable () -> Unit = {
        val color = LocalContentColor.current
        val small = TextStyle(fontFamily = LocalAppFont.current, lineHeightStyle = fixedLines(LocalAppFont.current), fontSize = fixed(sizes.dateSp), lineHeight = fixed(sizes.dateSp * 1.3f), shadow = shadow)
        Column(
            // Clipped, so nothing can spill over the icons around it.
            Modifier.fillMaxSize().clipToBounds().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                timeText(now, zone, is24h),
                style = TextStyle(
                    fontFamily = LocalAppFont.current,
                    lineHeightStyle = fixedLines(LocalAppFont.current),
                    fontSize = fixed(sizes.timeSp),
                    lineHeight = fixed(sizes.timeSp * 1.4f),
                    fontWeight = FontWeight.Light,
                    shadow = shadow,
                ),
                color = color,
                maxLines = 1,
                softWrap = false,
            )
            if (sizes.showDate) {
                Text(
                    dateText(Instant.ofEpochMilli(now).atZone(zone).toLocalDate(), text),
                    style = small.copy(fontWeight = FontWeight.Medium),
                    color = color,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (alarm != null && sizes.showAlarm) {
                // A small pill of its own, so it does not read as a second date line.
                Spacer(Modifier.height(8.dp))
                val pill = if (item.onGlass) color.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.28f)
                Row(
                    Modifier.clip(CircleShape).background(pill).padding(horizontal = 10.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AlarmSymbol(sizes.alarmSp.dp, color)
                    Spacer(Modifier.width(5.dp))
                    Text(
                        alarmText(alarm, zone, is24h, text.locale),
                        style = TextStyle(
                            fontFamily = LocalAppFont.current,
                            fontSize = fixed(sizes.alarmSp),
                            lineHeight = fixed(sizes.alarmSp * 1.3f),
                            fontWeight = FontWeight.Medium,
                            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
                        ),
                        color = color,
                        maxLines = 1,
                    )
                }
            }
        }
    }
    if (item.onGlass) BuiltinSurface(content)
    else CompositionLocalProvider(LocalContentColor provides Color.White) { content() }
}

/** When the next alarm rings, or null; follows changes in the clock app. */
@Composable
private fun rememberNextAlarm(): Long? {
    val context = LocalContext.current
    var next by remember { mutableStateOf(context.nextAlarm()) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                next = context.nextAlarm()
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        next = context.nextAlarm()
        onDispose { context.unregisterReceiver(receiver) }
    }
    return next
}

private fun Context.nextAlarm(): Long? {
    val next = getSystemService(AlarmManager::class.java)?.nextAlarmClock
    return shownAlarm(next?.triggerTime, hasAlarmPage = next?.showIntent != null)
}

/** A small alarm clock drawn in lines, in the style of the weather symbols. */
@Composable
private fun AlarmSymbol(size: Dp, color: Color) {
    Canvas(Modifier.size(size)) {
        val u = this.size.minDimension / 24f
        val stroke = Stroke(width = 2f * u, cap = StrokeCap.Round)
        drawCircle(color, radius = 8f * u, center = Offset(12f * u, 13f * u), style = stroke)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(color, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), strokeWidth = 2f * u, cap = StrokeCap.Round)
        line(12f, 13f, 12f, 9f)
        line(12f, 13f, 14.5f, 14.5f)
        line(3f, 5.5f, 6f, 2.5f)
        line(21f, 5.5f, 18f, 2.5f)
        line(7f, 20f, 5.5f, 22f)
        line(17f, 20f, 18.5f, 22f)
    }
}
