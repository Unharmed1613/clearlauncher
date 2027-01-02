package eu.clearlauncher.app

import android.app.Application
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import eu.clearlauncher.app.data.AppRepository
import eu.clearlauncher.app.data.LayoutStore
import eu.clearlauncher.app.data.Locks
import eu.clearlauncher.app.data.iconSettings
import eu.clearlauncher.app.model.CustomIcon
import eu.clearlauncher.app.model.firstStart
import eu.clearlauncher.app.model.lookFiles
import eu.clearlauncher.app.model.photoFiles
import eu.clearlauncher.app.model.removePackage
import eu.clearlauncher.app.model.unusedLookFiles
import eu.clearlauncher.app.model.unusedPhotos
import eu.clearlauncher.app.model.widgetIds
import eu.clearlauncher.app.ui.HomeEdits
import eu.clearlauncher.app.widget.LauncherWidgetHost
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class ClearLauncherApp : Application() {
    lateinit var model: LauncherModel
        private set

    override fun onCreate() {
        super.onCreate()
        model = LauncherModel(this)
    }
}

/**
 * Counts the screen-offs of this process, also while no settings exist. With [token], new for every
 * process, a saved state tells whether it comes from this process and from before the last screen off.
 */
class ScreenOffs(app: Application) {
    val token: Long = kotlin.random.Random.nextLong()

    @Volatile
    var count = 0
        private set

    init {
        androidx.core.content.ContextCompat.registerReceiver(
            app,
            object : android.content.BroadcastReceiver() {
                override fun onReceive(context: android.content.Context, intent: android.content.Intent) {
                    count++
                }
            },
            android.content.IntentFilter(android.content.Intent.ACTION_SCREEN_OFF),
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }
}

/** Process-wide launcher state: apps, layout and widget host. */
class LauncherModel(app: Application) {
    val scope = MainScope()
    val apps = AppRepository(app, scope)
    val widgetHost = LauncherWidgetHost(app)
    val widgetManager: AppWidgetManager = AppWidgetManager.getInstance(app)
    val agenda = eu.clearlauncher.app.agenda.AgendaRepository(app, scope)
    val lockAgenda = eu.clearlauncher.app.agenda.LockAgenda(app, agenda, scope)
    val weather = eu.clearlauncher.app.weather.WeatherRepository(app, scope)
    val location = eu.clearlauncher.app.weather.LocationSource(app)
    val contacts = eu.clearlauncher.app.data.ContactSearch(app)
    /** The access to notifications, for the dots and the music widget. */
    val notifications = eu.clearlauncher.app.notify.NotificationAccess(app)
    val store = LayoutStore(app.filesDir, scope) { ids -> ids.forEach(widgetHost::deleteAppWidgetId) }
    /** The song for the music widget. */
    val music = eu.clearlauncher.app.music.MusicRepository(app, scope, apps, notifications, store)
    /** The photo widgets' own copies of the user's photos. */
    val photos = eu.clearlauncher.app.data.PhotoStore(app)
    /** The user's own font files. */
    val lookFiles = eu.clearlauncher.app.data.LookFiles(app.filesDir)
    /** The photo widget the system's photo picker is open for. */
    var photoTarget: Long? = null
    val backup = eu.clearlauncher.app.data.BackupManager(app, this)
    /** Homescreen and settings locks; not part of the layout or the backup. */
    val locks = Locks(app)
    /** Screen-offs in this process, so recreated settings can tell whether they may stay unlocked. */
    val screenOffs = ScreenOffs(app)
    /** Every change the user makes on the homescreen goes through here: refused while it is locked. */
    val homeEdits = HomeEdits(
        locked = { locks.homeLocked.value },
        update = store::update,
        updateUndoable = store::updateUndoable,
    )
    /** Null in the build for Google Play. */
    val updates = eu.clearlauncher.app.update.updateChecker(app)

    init {
        agenda.onLoaded = lockAgenda::refresh
        lockAgenda.refresh()
        scope.launch {
            apps.removed.collect { (pkg, serial) ->
                // Gallery pictures of the removed app go with it.
                store.layout.value.appEdits
                    .filter { it.app.packageName == pkg && it.app.userSerial == serial }
                    .mapNotNull { (it.icon as? CustomIcon.Image)?.file }
                    .forEach(apps.customIcons::delete)
                store.removePackage(pkg, serial)
                // Its tasks leave the lock screen too.
                if (agenda.cleartasks.isCleartasks(pkg)) agenda.reload()
            }
        }
        scope.launch {
            store.layout.map { it.iconSettings() }.distinctUntilChanged().collect(apps::setIconSettings)
        }
        scope.launch {
            store.layout.map { it.notificationDots }.distinctUntilChanged().collect(notifications::setWanted)
        }
        // Photos go once neither a widget nor "Rückgängig" needs them; also once at every start.
        scope.launch {
            combine(
                store.layout.map { it.photoFiles() }.distinctUntilChanged(),
                store.undo.map { it?.before?.photoFiles().orEmpty() }.distinctUntilChanged(),
                photos.pending,
            ) { _, _, _ -> }.collect {
                // The state is read here, on the main thread that changes it, and is never half changed.
                photos.deleteUnused { all -> unusedPhotos(all, store.layout.value, store.undo.value, photos.pending.value) }
            }
        }
        // The same for own fonts.
        scope.launch {
            combine(
                store.layout.map { it.lookFiles() }.distinctUntilChanged(),
                store.undo.map { it?.before?.lookFiles().orEmpty() }.distinctUntilChanged(),
                lookFiles.pending,
            ) { _, _, _ -> }.collect {
                lookFiles.deleteUnused { all -> unusedLookFiles(all, store.layout.value, store.undo.value, lookFiles.pending.value) }
            }
        }
        scope.launch {
            apps.apps.first { it.isNotEmpty() }
            store.update { layout ->
                if (layout.dockInitialized) null
                else layout.firstStart(apps.defaultDock(layout.dock.size), apps.ownApp(), apps.defaultHomeApps(), apps.spareHomeApps())
            }
        }
        // Widget ids that were allocated but never placed (e.g. aborted configuration), or held for
        // undo when Android ended the app: the saved layout no longer has them.
        val known = store.layout.value.widgetIds()
        widgetHost.appWidgetIds.filter { it !in known }.forEach(widgetHost::deleteAppWidgetId)
    }

    /** Switches the contacts in the search off once Android no longer allows them, so they do not come back unasked. */
    fun dropContactsWithoutPermission() {
        if (store.layout.value.searchContacts && !contacts.hasPermission()) store.update { it.copy(searchContacts = false) }
    }

    /** Switches the dots off once Android no longer allows them, so they do not come back unasked. */
    fun dropDotsWithoutAccess() {
        if (store.layout.value.notificationDots && !notifications.isGranted()) store.update { it.copy(notificationDots = false) }
    }

    /**
     * Locks the homescreen. An offer to undo a step made on it ends, so "Rückgängig" cannot
     * change the locked homescreen; steps taken in the drawer later can still be undone.
     */
    fun lockHome() {
        if (store.undo.value != null) store.dismissUndo()
        locks.setHomeLocked(true)
    }

    fun widgetInfo(appWidgetId: Int): AppWidgetProviderInfo? = widgetManager.getAppWidgetInfo(appWidgetId)
}
