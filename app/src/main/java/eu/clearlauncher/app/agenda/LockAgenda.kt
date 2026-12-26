package eu.clearlauncher.app.agenda

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.CalendarContract
import android.util.Log
import eu.clearlauncher.app.ClearLauncherApp
import eu.clearlauncher.app.R
import eu.clearlauncher.app.text.AppText
import eu.clearlauncher.app.text.ResourceText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.ZoneId

/**
 * The agenda on the lock screen: a notification without sound, with what is left of today, else with
 * tomorrow. Android lets apps show nothing else there without the user setting it up.
 *
 * No service runs for it. It is renewed when the launcher reads the agenda, when the phone's
 * calendar or a task in cleartasks changes ([LockAgendaJob]) and when an entry is over ([LockAgendaReceiver]).
 */
class LockAgenda(context: Context, private val agenda: AgendaRepository, private val scope: CoroutineScope) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("lock_agenda", Context.MODE_PRIVATE)
    private val notifications = app.getSystemService(NotificationManager::class.java)
    private val alarms = app.getSystemService(AlarmManager::class.java)
    private val jobs = app.getSystemService(JobScheduler::class.java)
    private val mutex = Mutex()

    /** What the notification shows now, to leave it alone while nothing changes. */
    private var shown: List<String>? = null

    /** Switched on and allowed by Android. */
    fun isOn(): Boolean = prefs.getBoolean(KEY_ON, false) && canNotify()

    fun canNotify(): Boolean = notifications.areNotificationsEnabled() &&
        notifications.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE

    fun setOn(on: Boolean) {
        prefs.edit().putBoolean(KEY_ON, on).remove(KEY_DISMISSED).apply()
        refresh()
    }

    /** The notification posted on [day] was swiped away: stays away until the next day. */
    fun dismissed(day: String?) {
        prefs.edit().putString(KEY_DISMISSED, day).apply()
    }

    fun refresh() {
        scope.launch { refreshNow() }
    }

    suspend fun refreshNow() = mutex.withLock {
        try {
            if (isOn()) update() else stop()
        } catch (e: Exception) {
            // E.g. calendar access withdrawn this very moment. The launcher must not go down with it.
            Log.w(TAG, "Cannot renew the agenda on the lock screen", e)
            alarms.setWindow(AlarmManager.RTC, System.currentTimeMillis() + RETRY_MS, WINDOW_MS, broadcast(ACTION_REFRESH))
        }
    }

    private suspend fun update() {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val agenda = withContext(Dispatchers.IO) { agenda.read(LOCK_AGENDA_DAYS, now, zone) }
        // Switched off while reading.
        if (!isOn()) return stop()
        // Not exact and without waking the phone: it only has to be right when someone looks.
        alarms.setWindow(AlarmManager.RTC, nextLockRefresh(agenda, now, zone), WINDOW_MS, broadcast(ACTION_REFRESH))
        watchCalendar()

        val content = lockAgendaContent(agenda, now)
        val today = agenda.days.first { it.isToday }.date.toString()
        if (content == null || prefs.getString(KEY_DISMISSED, null) == today) return clear()
        val text = ResourceText(app)
        val lines = content.items.map { it.lockLine(text) }
        val state = listOf(today, content.date.toString(), text.locale.toString()) + lines
        if (state == shown && notifications.activeNotifications.any { it.id == ID }) return
        // Again each time: the name follows the language. Not IMPORTANCE_LOW: Android hides those
        // "silent" notifications on the lock screen unless the user changes a setting.
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, text.get(R.string.lock_agenda), NotificationManager.IMPORTANCE_DEFAULT).apply {
                setSound(null, null)
                enableVibration(false)
                enableLights(false)
                setShowBadge(false)
            },
        )
        notifications.notify(ID, notification(content, lines, text, today))
        shown = state
    }

    private fun notification(content: LockAgendaContent, lines: List<String>, text: AppText, today: String): Notification {
        val openCalendar = PendingIntent.getActivity(
            app, 0, Intent(Intent.ACTION_VIEW, calendarTimeUri(content.date)),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        fun builder() = Notification.Builder(app, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification_agenda)
            .setSubText(text.get(if (content.isToday) R.string.today else R.string.lock_agenda_tomorrow))
            .setCategory(Notification.CATEGORY_EVENT)
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            // Not on a paired watch: the agenda stays on the phone.
            .setLocalOnly(true)
            .setContentIntent(openCalendar)

        val hidden = builder()
            .setContentTitle(
                text.plural(if (content.isToday) R.plurals.lock_agenda_count_today else R.plurals.lock_agenda_count_tomorrow, lines.size, lines.size),
            )
            .build()

        fun more(after: Int) = (lines.size - after).takeIf { it > 0 }?.let { text.plural(R.plurals.lock_agenda_more, it, it) }
        val expanded = Notification.InboxStyle().setBigContentTitle(lines.first())
        lines.drop(1).take(MAX_LINES - 1).forEach(expanded::addLine)
        more(MAX_LINES)?.let(expanded::addLine)

        return builder()
            .setContentTitle(lines.first())
            .setContentText(lines.getOrNull(1)?.let { second -> listOfNotNull(second, more(2)).joinToString(" · ") })
            .setStyle(expanded)
            // Whoever hides sensitive content on the lock screen sees only the count there.
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(hidden)
            // "Clear all" leaves it alone; swiping it away still works from Android 14.
            .setOngoing(Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
            .setDeleteIntent(broadcast(ACTION_DISMISSED, today))
            .build()
    }

    private fun watchCalendar() {
        if (jobs.getPendingJob(JOB) == null) watchAgain()
    }

    /** One run per change: Android forgets the job afterwards, and after a restart. */
    fun watchAgain() {
        if (!isOn() || !agenda.hasCalendarPermission()) return
        jobs.schedule(
            JobInfo.Builder(JOB, ComponentName(app, LockAgendaJob::class.java))
                .addTriggerContentUri(
                    JobInfo.TriggerContentUri(CalendarContract.CONTENT_URI, JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS),
                )
                .apply {
                    agenda.cleartasks.source()?.let {
                        addTriggerContentUri(JobInfo.TriggerContentUri(it, JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS))
                    }
                }
                // Calendar sync writes in bursts.
                .setTriggerContentUpdateDelay(1_000)
                .setTriggerContentMaxDelay(10_000)
                .build(),
        )
    }

    private fun stop() {
        alarms.cancel(broadcast(ACTION_REFRESH))
        jobs.cancel(JOB)
        clear()
    }

    private fun clear() {
        notifications.cancel(ID)
        shown = null
    }

    private fun broadcast(action: String, day: String? = null): PendingIntent = PendingIntent.getBroadcast(
        app, 0, Intent(app, LockAgendaReceiver::class.java).setAction(action).putExtra(EXTRA_DAY, day),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        const val ACTION_REFRESH = "eu.clearlauncher.app.LOCK_AGENDA_REFRESH"
        const val ACTION_DISMISSED = "eu.clearlauncher.app.LOCK_AGENDA_DISMISSED"
        const val EXTRA_DAY = "day"
        private const val TAG = "LockAgenda"
        private const val CHANNEL = "lock_agenda_quiet"
        private const val ID = 2
        private const val JOB = 1
        private const val MAX_LINES = 6
        private const val WINDOW_MS = 10 * 60 * 1000L
        private const val RETRY_MS = 30 * 60 * 1000L
        private const val KEY_ON = "on"
        private const val KEY_DISMISSED = "dismissed"
    }
}

/** An entry is over, the notification was swiped away, or the phone's clock, language or start calls for a new one. */
class LockAgendaReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val model = (context.applicationContext as ClearLauncherApp).model
        if (intent.action == LockAgenda.ACTION_DISMISSED) model.lockAgenda.dismissed(intent.getStringExtra(LockAgenda.EXTRA_DAY))
        val result = goAsync()
        model.scope.launch {
            try {
                model.lockAgenda.refreshNow()
            } finally {
                result.finish()
            }
        }
    }
}

/** Runs when the phone's calendar or a task in cleartasks has changed. */
class LockAgendaJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        val model = (application as ClearLauncherApp).model
        model.scope.launch {
            model.lockAgenda.refreshNow()
            // Before the job ends: Android then also reports what changed while it ran.
            model.lockAgenda.watchAgain()
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = false
}
