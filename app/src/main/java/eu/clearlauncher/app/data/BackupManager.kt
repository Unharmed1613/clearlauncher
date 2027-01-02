package eu.clearlauncher.app.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.os.Build
import android.net.Uri
import android.os.Process
import android.os.UserManager
import android.util.Log
import eu.clearlauncher.app.LauncherModel
import eu.clearlauncher.app.model.AgendaBackup
import eu.clearlauncher.app.model.Backup
import eu.clearlauncher.app.model.AppKey
import eu.clearlauncher.app.model.CalendarRef
import eu.clearlauncher.app.model.CustomIcon
import eu.clearlauncher.app.model.Layout
import eu.clearlauncher.app.model.WidgetItem
import eu.clearlauncher.app.model.keepAvailableIcons
import eu.clearlauncher.app.model.dedupe
import eu.clearlauncher.app.model.keepLookFiles
import eu.clearlauncher.app.model.lookFiles
import eu.clearlauncher.app.model.profileMapper
import eu.clearlauncher.app.model.resolveCalendars
import eu.clearlauncher.app.model.backupFileName
import eu.clearlauncher.app.model.decodeBackup
import eu.clearlauncher.app.model.encodeBackup
import eu.clearlauncher.app.model.keepInstalled
import eu.clearlauncher.app.model.keepPhotos
import eu.clearlauncher.app.model.mapUsers
import eu.clearlauncher.app.model.photoFiles
import eu.clearlauncher.app.model.rebindWidgets
import eu.clearlauncher.app.model.restoreMessage
import eu.clearlauncher.app.notify.restoreNotificationDots
import eu.clearlauncher.app.text.ResourceText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.util.Base64

/** Writes all clearlauncher settings to a file the user picked, and brings them back from one. */
class BackupManager(context: Context, private val model: LauncherModel) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("backup", Context.MODE_PRIVATE)
    private val userManager = app.getSystemService(UserManager::class.java)
    private val launcherApps = app.getSystemService(LauncherApps::class.java)

    private val _lastBackup = MutableStateFlow(prefs.getLong(KEY_LAST, 0))
    /** Time of the last backup in milliseconds, 0 if there was none. */
    val lastBackup: StateFlow<Long> = _lastBackup.asStateFlow()

    fun suggestedFileName(now: LocalDateTime = LocalDateTime.now()): String = backupFileName(now)

    /** Writes the current settings to [uri]; returns false if that failed. */
    suspend fun export(uri: Uri): Boolean {
        val now = System.currentTimeMillis()
        val agenda = model.agenda
        val backup = Backup(
            createdAt = now,
            mainUserSerial = mainSerial(),
            workUserSerials = workSerials(),
            layout = model.store.layout.value,
            agenda = AgendaBackup(
                pageEnabled = agenda.pageEnabled.value,
                hiddenCalendars = calendarRefs().filterKeys { it in agenda.calendarSelection.hiddenCalendarIds() }
                    .values.sortedWith(compareBy({ it.account }, { it.name })),
                hiddenGoogleLists = agenda.taskSettings.hiddenGoogleLists.sorted(),
                hiddenCleartasksLists = agenda.cleartasks.hiddenLists.sorted(),
                lockScreen = model.lockAgenda.isOn(),
            ),
            customImages = customImageFiles(model.store.layout.value).mapNotNull { file ->
                model.apps.customIcons.read(file)?.let { file to Base64.getEncoder().encodeToString(it) }
            }.toMap(),
            photos = withContext(Dispatchers.IO) {
                model.store.layout.value.photoFiles().mapNotNull { file ->
                    model.photos.read(file)?.let { file to Base64.getEncoder().encodeToString(it) }
                }.toMap()
            },
            lookFiles = withContext(Dispatchers.IO) {
                model.store.layout.value.lookFiles().mapNotNull { file ->
                    model.lookFiles.read(file)?.let { file to Base64.getEncoder().encodeToString(it) }
                }.toMap()
            },
        )
        val ok = withContext(Dispatchers.IO) {
            try {
                val stream = app.contentResolver.openOutputStream(uri, "wt") ?: return@withContext false
                stream.use { it.write(encodeBackup(backup).encodeToByteArray()) }
                true
            } catch (e: Exception) {
                Log.e(TAG, "Writing backup failed", e)
                false
            }
        }
        if (ok) {
            prefs.edit().putLong(KEY_LAST, now).apply()
            _lastBackup.value = now
        }
        return ok
    }

    /** The backup in [uri], or null if it cannot be read or is no clearlauncher backup. */
    suspend fun read(uri: Uri): Backup? = withContext(Dispatchers.IO) {
        try {
            app.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }?.let(::decodeBackup)
        } catch (e: Exception) {
            Log.w(TAG, "Reading backup failed", e)
            null
        }
    }

    /** Replaces all settings with [backup]; returns the message for the user. */
    suspend fun restore(backup: Backup): String {
        val mapper = profileMapper(backup.mainUserSerial, backup.workUserSerials.toSet(), mainSerial(), workSerials().firstOrNull())
        val mapped = backup.layout.mapUsers(mapper)
        val installed = model.apps.apps.first { it.isNotEmpty() }.map { it.key }
        val exact = installed.toSet()
        // An app whose launcher activity was renamed is found by its package.
        val byPackage = installed.groupBy { it.packageName to it.userSerial }
        val resolve = { key: AppKey -> key.takeIf { it in exact } ?: byPackage[key.packageName to key.userSerial]?.first() }
        val (withApps, missingApps) = mapped.keepInstalled(resolve)
        val icons = model.apps.customIcons
        withContext(Dispatchers.IO) {
            backup.customImages.forEach { (file, data) ->
                runCatching { Base64.getDecoder().decode(data) }.getOrNull()?.let { icons.writeChecked(file, it) }
            }
        }
        val (withIcons, missingIcons) = withApps.keepAvailableIcons(model.apps.iconPacks::isInstalled, icons::exists)
        val (rebound, missingWidgets) = withIcons.dedupe().rebindWidgets(::bind)
        val photos = model.photos
        val wanted = rebound.photoFiles()
        photos.claim(wanted)
        withContext(Dispatchers.IO) {
            backup.photos.filterKeys { it in wanted }.forEach { (file, data) ->
                runCatching { Base64.getDecoder().decode(data) }.getOrNull()?.let { photos.writeChecked(file, it) }
            }
        }
        val looks = model.lookFiles
        val wantedLooks = rebound.lookFiles()
        looks.claim(wantedLooks)
        backup.lookFiles.filterKeys { it in wantedLooks }.forEach { (file, data) ->
            withContext(Dispatchers.IO) { runCatching { Base64.getDecoder().decode(data) }.getOrNull() }?.let { looks.writeChecked(file, it) }
        }
        val layout = rebound.keepPhotos(photos::exists).keepLookFiles { looks.file(it) != null }
        model.store.update {
            layout
                .restoreSearchContacts(backup.layout.searchContacts, model.contacts.hasPermission())
                .restoreNotificationDots(backup.layout.notificationDots, model.notifications.isGranted())
        }
        photos.done(wanted)
        looks.done(wantedLooks)
        // Pictures no app uses any more (from the replaced settings).
        val used = customImageFiles(layout)
        withContext(Dispatchers.IO) { icons.all().filterNot { it in used }.forEach(icons::delete) }
        val agenda = model.agenda
        agenda.setPageEnabled(backup.agenda.pageEnabled)
        agenda.calendarSelection.setHiddenCalendarIds(resolveCalendars(backup.agenda.hiddenCalendars, calendarRefs()))
        agenda.taskSettings.setHiddenGoogleLists(backup.agenda.hiddenGoogleLists.toSet())
        agenda.cleartasks.hiddenLists = backup.agenda.hiddenCleartasksLists.toSet()
        // Rights do not come with the backup. Without the calendar, the hidden calendars could not be
        // matched either and would show up on the lock screen later.
        model.lockAgenda.setOn(backup.agenda.lockScreen && model.lockAgenda.canNotify() && agenda.hasCalendarPermission())
        agenda.reload()
        return restoreMessage(ResourceText(app), missingWidgets, missingApps, missingIcons)
    }

    private fun customImageFiles(layout: Layout): Set<String> =
        layout.appEdits.mapNotNull { (it.icon as? CustomIcon.Image)?.file }.toSet()

    /** A new widget id bound to [widget]'s provider, or null if Android does not allow it. */
    private fun bind(widget: WidgetItem): Int? {
        val provider = ComponentName.unflattenFromString(widget.provider) ?: return null
        val user = model.apps.userOf(widget.userSerial) ?: return null
        val id = model.widgetHost.allocateAppWidgetId()
        val bound = try {
            model.widgetManager.bindAppWidgetIdIfAllowed(id, user, provider, null)
        } catch (e: Exception) {
            Log.w(TAG, "Binding $provider failed", e)
            false
        }
        if (!bound) model.widgetHost.deleteAppWidgetId(id)
        return id.takeIf { bound }
    }

    private fun mainSerial(): Long = userManager.getSerialNumberForUser(Process.myUserHandle())

    /** Serials of the work profiles (not a private space), like the apps list sees them. */
    private fun workSerials(): List<Long> = launcherApps.profiles
        .filter { it != Process.myUserHandle() }
        .filter { user ->
            Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM ||
                launcherApps.getLauncherUserInfo(user)?.userType == UserManager.USER_TYPE_PROFILE_MANAGED
        }
        .map(userManager::getSerialNumberForUser)

    /** The phone's calendars by id; empty without calendar access. */
    private fun calendarRefs(): Map<Long, CalendarRef> = try {
        model.agenda.calendars().associate { it.id to CalendarRef(it.account, it.name) }
    } catch (e: SecurityException) {
        emptyMap()
    }

    private companion object {
        const val TAG = "BackupManager"
        const val KEY_LAST = "last_backup"
    }
}
