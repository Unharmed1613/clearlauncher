package eu.clearlauncher.app.agenda

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Days shown on the agenda page, today included. */
const val AGENDA_DAYS = 14

/** What the agenda page shows. */
data class AgendaSnapshot(
    val today: LocalDate,
    val agenda: Agenda,
    /** Calendar access granted. */
    val permitted: Boolean,
    /** Google Tasks synced at least once or cleartasks switched on, so tasks can show up. */
    val tasksConnected: Boolean,
)

/**
 * Events and tasks for the agenda page left of the homescreen. Events come straight from the
 * phone's calendar storage, tasks from cleartasks and the cache of the last Google Tasks sync.
 */
class AgendaRepository(context: Context, private val scope: CoroutineScope) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("agenda", Context.MODE_PRIVATE)
    private val events = CalendarEventSource(app)
    val tasks = GoogleTasksSource(app)
    val taskSettings = TaskSourceSettings(app)
    val cleartasks = CleartasksSource(app)
    val calendarSelection = CalendarSelection(app)

    private val _pageEnabled = MutableStateFlow(prefs.getBoolean(KEY_PAGE, true))
    /** Whether the agenda page exists left of the first homescreen page. */
    val pageEnabled: StateFlow<Boolean> = _pageEnabled.asStateFlow()

    fun setPageEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PAGE, enabled).apply()
        _pageEnabled.value = enabled
    }

    private val _snapshot = MutableStateFlow<AgendaSnapshot?>(null)
    val snapshot: StateFlow<AgendaSnapshot?> = _snapshot.asStateFlow()

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    private var reloadJob: Job? = null

    /** Called each time events and tasks were read again, even if they are the same. */
    var onLoaded: () -> Unit = {}

    /** Reads events and cached tasks again. */
    fun reload() {
        reloadJob?.cancel()
        reloadJob = scope.launch {
            _snapshot.value = withContext(Dispatchers.IO) { load() }
            onLoaded()
        }
    }

    private fun load(): AgendaSnapshot {
        val agenda = read(AGENDA_DAYS, System.currentTimeMillis(), ZoneId.systemDefault())
        return AgendaSnapshot(agenda.days.first { it.isToday }.date, agenda, events.hasPermission(), taskSettings.lastSync != 0L || cleartasks.isOn())
    }

    /** Events and cached tasks of the next [days] days as of [now]; not on the main thread. */
    fun read(days: Int, now: Long, zone: ZoneId): Agenda {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val from = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val to = today.plusDays(days.toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
        val due = tasks.cachedTasks(dueBeforeMillis = to) + cleartasks.tasks(dueBefore = to, zone)
        return AgendaBuilder.build(events.events(from, to), today, zone, days, due, now)
    }

    /** Signed in to Google Tasks, even if the last sync failed for another reason. */
    fun isSignedIn(): Boolean = taskSettings.lastSync != 0L && taskSettings.lastError != GoogleTasksSource.SIGN_IN_NEEDED

    /** Fetches tasks from Google if the last sync is older than [maxAgeMillis], then reloads. */
    fun syncTasks(maxAgeMillis: Long = 0L) {
        if (_syncing.value) return
        if (taskSettings.lastSync == 0L && maxAgeMillis > 0L) return // never signed in: only on request
        if (System.currentTimeMillis() - taskSettings.lastSync < maxAgeMillis) return
        _syncing.value = true
        scope.launch {
            withContext(Dispatchers.IO) { tasks.sync(AGENDA_DAYS) }
            _syncing.value = false
            reload()
        }
    }

    private val checkOffs = TaskCheckOffs(
        scope,
        canReopen = { it is GoogleTaskRef || it is CleartasksRef && cleartasks.canReopen(it) },
        complete = { ref ->
            withContext(Dispatchers.IO) {
                when (ref) {
                    is GoogleTaskRef -> tasks.complete(ref.listId, ref.taskId)
                    is CleartasksRef -> cleartasks.complete(ref)
                }
            }
        },
        reopen = { ref ->
            withContext(Dispatchers.IO) {
                when (ref) {
                    is GoogleTaskRef -> tasks.reopen(ref.listId, ref.taskId)
                    is CleartasksRef -> cleartasks.reopen(ref)
                }
            }
        },
        onDone = ::reload,
    )

    /** The task ticked off last, for the undo bar. */
    val checkedOff: StateFlow<CheckedOffTask?> = checkOffs.offer

    fun undoCheckOff() = checkOffs.undo()

    fun dismissCheckedOff() = checkOffs.dismiss()

    /** Ticks a task off: gone from the page at once, back if Google or cleartasks refuses. */
    fun complete(ref: TaskRef, title: String) {
        _snapshot.value = _snapshot.value?.let { s ->
            s.copy(agenda = Agenda(s.agenda.days.map { day -> day.copy(items = day.items.filterNot { it.task == ref }) }))
        }
        checkOffs.checkOff(ref, title)
    }

    /** For the calendar and for cleartasks. */
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            // Calendar sync writes in bursts: wait for it to settle.
            reloadJob?.cancel()
            reloadJob = scope.launch {
                delay(500)
                _snapshot.value = withContext(Dispatchers.IO) { load() }
                onLoaded()
            }
        }
    }
    private var observing = false
    private var observingCleartasks = false

    /** While the launcher is visible: follow changes of the calendar and in cleartasks. */
    fun startWatching() {
        if (!observing && events.hasPermission()) {
            app.contentResolver.registerContentObserver(CalendarContract.CONTENT_URI, true, observer)
            observing = true
        }
        if (!observingCleartasks) observingCleartasks = cleartasks.watch(observer)
        reload()
    }

    fun stopWatching() {
        if (observing || observingCleartasks) app.contentResolver.unregisterContentObserver(observer)
        observing = false
        observingCleartasks = false
    }

    fun calendars(): List<CalendarInfo> = events.calendars()

    fun hasCalendarPermission(): Boolean = events.hasPermission()

    private companion object {
        const val KEY_PAGE = "page_enabled"
    }
}
