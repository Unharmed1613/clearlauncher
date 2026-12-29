package eu.clearlauncher.app.ui

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import eu.clearlauncher.app.text.rememberAppText
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.geometry.Rect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.clearlauncher.app.R
import eu.clearlauncher.app.agenda.AgendaDay
import eu.clearlauncher.app.agenda.AgendaItem
import eu.clearlauncher.app.agenda.AgendaSnapshot
import eu.clearlauncher.app.agenda.ItemKind
import eu.clearlauncher.app.agenda.CleartasksRef
import eu.clearlauncher.app.agenda.GoogleTaskRef
import eu.clearlauncher.app.agenda.TaskRef
import eu.clearlauncher.app.agenda.openIntent
import eu.clearlauncher.app.agenda.calendarTimeUri
import eu.clearlauncher.app.settings.SettingsActivity
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.TextStyle as JTextStyle

/*
 * The agenda page left of the homescreen: calendar events and Google Tasks in the look of the
 * Google Calendar widget, on frosted glass over the wallpaper. Swiping right on the first
 * homescreen page pulls it in; swiping left or Back pushes it out again.
 */

/**
 * Catches what the pager cannot use: a swipe to the right on the first page opens the agenda,
 * and while the agenda is partly open every horizontal movement moves it.
 */
@Composable
fun rememberAgendaScroll(ui: LauncherUiState, pager: PagerState, widthPx: Float, enabled: Boolean): NestedScrollConnection {
    val panel = ui.agenda
    val on by rememberUpdatedState(enabled && !ui.dragging && ui.drawer.progress == 0f)
    val width by rememberUpdatedState(widthPx.coerceAtLeast(1f))
    LaunchedEffect(enabled) { if (!enabled) panel.close() }
    return remember(panel, pager) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || panel.progress == 0f) return Offset.Zero
                panel.dragBy(available.x / width)
                return Offset(available.x, 0f)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (!on || source != NestedScrollSource.UserInput) return Offset.Zero
                if (available.x <= 0f || pager.currentPage != 0) return Offset.Zero
                panel.dragBy(available.x / width)
                return Offset(available.x, 0f)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (panel.progress == 0f) return Velocity.Zero
                panel.settle(available.x)
                return available
            }
        }
    }
}

// Sizes measured on the Google Calendar widget (see the agenda widget project).
private val TITLE_SP = 14.sp
private val DATE_COLUMN = 40.dp
private val TODAY_BADGE = 39.dp
/** Text colour on the agenda: white on the page, the glass's own colour in the widget. */
internal val LocalAgendaInk = staticCompositionLocalOf { Color.White }

@Composable
fun AgendaPage(ui: LauncherUiState, widthPx: Float) {
    val panel = ui.agenda
    // Read through derivedStateOf: the page must not recompose on every frame of the swipe.
    val shown by remember(panel) { derivedStateOf { panel.progress > 0f } }
    if (!shown) return
    val model = LocalLauncherModel.current
    val context = LocalContext.current
    val snapshot by model.agenda.snapshot.collectAsState()
    val accent = remember(context) { AgendaAccent.of(context) }

    // Opened: read the calendar again, sync tasks if they are older than 5 minutes, and keep
    // the list current (events that ended drop out) while the page is showing.
    LaunchedEffect(Unit) {
        model.agenda.syncTasks(maxAgeMillis = 5 * 60_000L)
        while (true) {
            model.agenda.reload()
            delay(60_000)
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        model.agenda.startWatching()
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { translationX = (panel.progress - 1f) * widthPx }
            .pointerInput(panel) {
                // Events, buttons and hints consume their own touches, so a long press that gets here is on free space.
                detectTapGestures(onLongPress = { pos ->
                    if (panel.progress >= 1f) ui.menu = MenuRequest(Rect(pos, pos), MenuKind.Agenda)
                })
            }
            .pointerInput(panel) {
                // The page moves with the finger, so the finger hardly moves in the page's own
                // coordinates: measure the speed on the summed-up distance instead.
                val tracker = VelocityTracker()
                var dragged = 0f
                detectHorizontalDragGestures(
                    onDragStart = {
                        tracker.resetTracking()
                        dragged = 0f
                    },
                    onDragEnd = { panel.settle(tracker.calculateVelocity().x) },
                    onDragCancel = { panel.settle(0f) },
                ) { change, dx ->
                    dragged += dx
                    tracker.addPosition(change.uptimeMillis, Offset(dragged, 0f))
                    change.consume()
                    panel.dragBy(dx / size.width)
                }
            },
    ) {
        FrostedGlass()
        AgendaBody(
            snapshot,
            accent,
            compact = false,
            onRequestPermission = { permission.launch(Manifest.permission.READ_CALENDAR) },
            modifier = Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 12.dp),
        )
    }
}

/**
 * Month, plus button and the list of days, shared by the page and the widget. [compact] is the
 * widget: less space around the header and the hints, no room kept for the navigation bar.
 */
@Composable
internal fun AgendaBody(
    snapshot: AgendaSnapshot?,
    accent: AgendaAccent,
    compact: Boolean,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier,
    scrollEnabled: Boolean = true,
) {
    val model = LocalLauncherModel.current
    Column(modifier) {
        Header(snapshot?.today ?: LocalDate.now(), accent, compact)
        when {
            snapshot == null -> Unit
            !snapshot.permitted && !snapshot.tasksConnected -> CalendarHint(compact, onRequestPermission)
            else -> AgendaList(
                snapshot.agenda.days, accent, compact, scrollEnabled,
                hint = when {
                    !snapshot.permitted -> { { CalendarHint(compact, onRequestPermission) } }
                    !snapshot.tasksConnected -> { { ConnectTasks(if (compact) Modifier.padding(top = 8.dp) else Modifier.padding(bottom = 12.dp)) } }
                    else -> null
                },
            ) { ref -> model.agenda.complete(ref) }
        }
    }
}

/**
 * A tap target. In the widget it takes only short taps and leaves the press untouched, so a long
 * press on it opens the widget's menu and drags the widget like anywhere else on it.
 */
@Composable
private fun Modifier.agendaClick(label: String? = null, onClick: () -> Unit): Modifier {
    if (!LocalInBuiltinWidget.current) return clickable(onClickLabel = label, onClick = onClick)
    val current by rememberUpdatedState(onClick)
    return semantics {
        role = Role.Button
        onClick(label) { current(); true }
    }.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull null
                    if (change.changedToUp()) return@withTimeoutOrNull change
                    if (change.isConsumed || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                        return@withTimeoutOrNull null
                    }
                }
                @Suppress("UNREACHABLE_CODE")
                null
            }
            // Consumed: a tap target inside this one (the tick in a pill) already took it.
            if (up != null && !up.isConsumed) {
                up.consume()
                current()
            }
        }
    }
}

/** The wallpaper, blurred and darkened; without a copy of it only the darkening. */
@Composable
private fun FrostedGlass() {
    val wallpaper = rememberWallpaper()
    if (wallpaper != null) {
        Image(
            wallpaper,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().blur(48.dp),
        )
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.42f)))
    } else {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.62f)))
    }
}

@Composable
private fun Header(today: LocalDate, accent: AgendaAccent, compact: Boolean) {
    val context = LocalContext.current
    val ink = LocalAgendaInk.current
    val month = today.month.getDisplayName(JTextStyle.FULL_STANDALONE, rememberAppText().locale)
    Row(
        Modifier.fillMaxWidth().then(
            if (compact) Modifier.padding(start = 4.dp, top = 2.dp, bottom = 8.dp)
            else Modifier.padding(start = 8.dp, top = 16.dp, bottom = 16.dp),
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            month,
            color = ink,
            style = TextStyle(fontSize = if (compact) 18.sp else 22.sp),
            modifier = Modifier
                .weight(1f)
                .agendaClick { context.startSafely(Intent(Intent.ACTION_VIEW, calendarTimeUri(today))) },
        )
        Box(
            Modifier
                .width(52.dp)
                .height(32.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(accent.container))
                .agendaClick { context.startSafely(Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.event_new), tint = Color(accent.onContainer), modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun Hint(text: String, action: String, compact: Boolean, onClick: () -> Unit) {
    val ink = LocalAgendaInk.current
    Column(Modifier.fillMaxWidth().padding(horizontal = if (compact) 4.dp else 8.dp, vertical = if (compact) 4.dp else 24.dp)) {
        Text(text, color = ink, style = TextStyle(fontSize = if (compact) 14.sp else 16.sp))
        Spacer(Modifier.height(if (compact) 10.dp else 16.dp))
        Box(
            Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(ink.copy(alpha = 0.18f))
                .agendaClick(onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Text(action, color = ink, style = TextStyle(fontSize = 15.sp))
        }
    }
}

@Composable
private fun CalendarHint(compact: Boolean, onRequestPermission: () -> Unit) =
    Hint(stringResource(R.string.calendar_access_needed), stringResource(R.string.calendar_allow), compact, onRequestPermission)

/** One entry of a day; [item] is null for "Keine Termine". */
private data class Line(val day: AgendaDay, val item: AgendaItem?, val index: Int) {
    val first get() = index == 0
    val last get() = index >= day.items.size - 1
}

@Composable
private fun AgendaList(
    days: List<AgendaDay>,
    accent: AgendaAccent,
    compact: Boolean,
    scrollEnabled: Boolean,
    hint: (@Composable () -> Unit)?,
    onComplete: (TaskRef) -> Unit,
) {
    val lines = remember(days) {
        days.flatMap { day ->
            if (day.items.isEmpty()) listOf(Line(day, null, 0)) else day.items.mapIndexed { i, item -> Line(day, item, i) }
        }
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        userScrollEnabled = scrollEnabled,
        contentPadding = PaddingValues(bottom = if (compact) 8.dp else 24.dp),
    ) {
        // On the page above the days, where it is seen at once. The small widget keeps its room for events.
        if (hint != null && !compact) item(key = "hint") { hint() }
        items(lines, key = { "${it.day.date.toEpochDay()}-${it.index}-${it.item?.id}" }) { line ->
            AgendaLine(line, accent, onComplete)
        }
        if (hint != null && compact) item(key = "hint") { hint() }
        if (!compact) item(key = "end") { Spacer(Modifier.navigationBarsPadding()) }
    }
}

/** Leads to the task apps in the settings, as long as none is connected. */
@Composable
private fun ConnectTasks(modifier: Modifier) {
    val context = LocalContext.current
    val ink = LocalAgendaInk.current
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        Text(
            stringResource(R.string.tasks_show),
            color = ink,
            style = TextStyle(fontSize = 14.sp),
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(ink.copy(alpha = 0.18f))
                .agendaClick {
                    context.startSafely(
                        Intent(context, SettingsActivity::class.java)
                            .putExtra(SettingsActivity.EXTRA_SCREEN, SettingsActivity.SCREEN_AGENDA),
                    )
                }
                .padding(horizontal = 20.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun AgendaLine(line: Line, accent: AgendaAccent, onComplete: (TaskRef) -> Unit) {
    val day = line.day
    val dim = LocalAgendaInk.current.copy(alpha = 0.72f)
    val top = when {
        // Today: the first pill (35.5 dp) centred on the circle (39 dp), as at Google.
        line.first -> if (day.isToday) 2.dp else 0.dp
        day.isToday && line.index == 1 -> 3.dp
        else -> 4.dp
    }
    // Google: 14 dp between a day's last pill and the next day.
    val bottom = when {
        !line.last -> 0.dp
        day.isToday && day.items.size <= 1 -> 12.dp
        else -> 14.dp
    }
    Row(Modifier.fillMaxWidth().padding(bottom = bottom)) {
        if (line.first) DateColumn(day, accent) else Spacer(Modifier.width(DATE_COLUMN))
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f).padding(top = top)) {
            val item = line.item
            if (item == null) {
                Text(
                    stringResource(R.string.events_none),
                    color = dim,
                    style = TextStyle(fontSize = TITLE_SP),
                    modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp),
                )
            } else {
                Pill(item, firstOfDay = line.first, today = day.isToday, onComplete)
            }
        }
    }
}

@Composable
private fun DateColumn(day: AgendaDay, accent: AgendaAccent) {
    val letters = day.date.dayOfWeek.getDisplayName(JTextStyle.SHORT_STANDALONE, rememberAppText().locale).removeSuffix(".")
    val number = day.date.dayOfMonth.toString()
    val ink = LocalAgendaInk.current.toArgb()
    // Drawn straight on the canvas like in the widget: text views add space above and below
    // the letters, so weekday and number would sit too far apart.
    if (day.isToday) {
        Box(Modifier.width(DATE_COLUMN), contentAlignment = Alignment.TopCenter) {
            Canvas(Modifier.size(TODAY_BADGE)) {
                drawCircle(Color(accent.container))
                drawIntoCanvas { canvas ->
                    val small = datePaint(accent.onContainer, 11.sp.toPx())
                    val big = datePaint(accent.onContainer, 15.sp.toPx())
                    // Both lines as one block in the middle of the circle, 3 dp apart.
                    val smallCap = -small.fontMetrics.ascent * 0.72f
                    val bigCap = -big.fontMetrics.ascent * 0.72f
                    val block = smallCap + 3.dp.toPx() + bigCap
                    val top = (size.height - block) / 2f
                    canvas.nativeCanvas.drawText(letters, size.width / 2f, top + smallCap, small)
                    canvas.nativeCanvas.drawText(number, size.width / 2f, top + block, big)
                }
            }
        }
    } else {
        // Measured at Google: weekday 4 dp below the pill's top edge, the number 17 dp below the weekday.
        Canvas(Modifier.width(DATE_COLUMN).height(36.dp)) {
            drawIntoCanvas { canvas ->
                val small = datePaint(ink, 12.sp.toPx())
                val big = datePaint(ink, 16.sp.toPx())
                val weekdayTop = 4.dp.toPx()
                val dayTop = weekdayTop + 17.dp.toPx()
                canvas.nativeCanvas.drawText(letters, size.width / 2f, weekdayTop + capHeight(small, letters), small)
                canvas.nativeCanvas.drawText(number, size.width / 2f, dayTop + capHeight(big, number), big)
            }
        }
    }
}

private fun datePaint(color: Int, sizePx: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    this.color = color
    textAlign = Paint.Align.CENTER
    typeface = Typeface.DEFAULT
    textSize = sizePx
}

/** Height above the baseline, measured on the text itself. */
private fun capHeight(paint: Paint, text: String): Float {
    val r = android.graphics.Rect()
    paint.getTextBounds(text, 0, text.length, r)
    return -r.top.toFloat()
}

@Composable
private fun Pill(item: AgendaItem, firstOfDay: Boolean, today: Boolean, onComplete: (TaskRef) -> Unit) {
    val context = LocalContext.current
    val second = item.secondLine(rememberAppText())
    // Measured at Google: one line 32 dp, the first pill of a day as tall as the date column.
    val height: Dp? = when {
        second != null -> null
        !firstOfDay -> 32.dp
        today -> 35.5.dp
        else -> 37.dp
    }
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (height != null) Modifier.height(height) else Modifier.heightIn(min = 32.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(Color(item.color))
            .agendaClick { context.startSafely(openIntent(context, item)) }
            .padding(horizontal = 9.dp)
            .then(if (height == null) Modifier.padding(vertical = 5.5.dp) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val ref = item.task
        if (item.kind == ItemKind.TASK && ref != null) {
            Box(
                Modifier
                    .width(24.dp)
                    .fillMaxHeight()
                    .agendaClick(stringResource(R.string.task_done)) { onComplete(ref) },
                contentAlignment = Alignment.CenterStart,
            ) {
                Image(painterResource(R.drawable.ic_agenda_task_check), contentDescription = stringResource(R.string.task_done_named, item.title), modifier = Modifier.size(17.dp))
            }
        }
        Column {
            Text(item.title, color = Color.White, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip, style = TextStyle(fontSize = TITLE_SP))
            if (second != null) {
                Text(second, color = Color.White, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip, style = TextStyle(fontSize = TITLE_SP))
            }
        }
    }
}

/** Colours of the today circle and the plus button, chosen like Google: accent tone 80, white on a grey scheme. */
internal data class AgendaAccent(val container: Int, val onContainer: Int) {
    companion object {
        fun of(context: Context): AgendaAccent {
            val tone80 = context.getColor(android.R.color.system_accent1_200)
            val r = (tone80 shr 16) and 0xFF
            val g = (tone80 shr 8) and 0xFF
            val b = tone80 and 0xFF
            val container = if (r == g && g == b) context.getColor(android.R.color.system_accent1_0) else tone80
            return AgendaAccent(container, context.getColor(android.R.color.system_neutral1_900))
        }
    }
}

private fun openIntent(context: Context, item: AgendaItem): Intent =
    if (item.kind == ItemKind.TASK) {
        taskIntent(context, item.task)
    } else {
        Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, item.id))
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, item.begin)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, item.end)
    }

private const val GOOGLE_TASKS = "com.google.android.apps.tasks"

/** Opens the task in cleartasks or in Google Tasks (Google's link, the app opens it), else the app or the website. */
private fun taskIntent(context: Context, ref: TaskRef?): Intent {
    if (ref is CleartasksRef) return ref.openIntent()
    val tasksApp = context.packageManager.getLaunchIntentForPackage(GOOGLE_TASKS)
    val link = (ref as? GoogleTaskRef)?.webLink
    return when {
        link == null -> tasksApp ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://tasks.google.com"))
        tasksApp != null -> Intent(Intent.ACTION_VIEW, Uri.parse(link)).setPackage(GOOGLE_TASKS)
        else -> Intent(Intent.ACTION_VIEW, Uri.parse(link))
    }
}

internal fun Context.startSafely(intent: Intent) {
    runCatching { startActivity(intent) }.onFailure { Log.w("AgendaPage", "Cannot open $intent", it) }
}
