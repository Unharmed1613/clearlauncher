package eu.clearlauncher.app.data

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Process
import android.os.UserManager
import android.util.Log
import eu.clearlauncher.app.LauncherModel
import eu.clearlauncher.app.model.AgendaBackup
import eu.clearlauncher.app.model.Backup
import eu.clearlauncher.app.model.WidgetItem
import eu.clearlauncher.app.model.decodeBackup
import eu.clearlauncher.app.model.encodeBackup
import eu.clearlauncher.app.model.keepInstalled
import eu.clearlauncher.app.model.mapUsers
import eu.clearlauncher.app.model.rebindWidgets
import eu.clearlauncher.app.model.restoreMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Writes all clearlauncher settings to a file the user picked, and brings them back from one. */
class BackupManager(context: Context, private val model: LauncherModel) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("backup", Context.MODE_PRIVATE)
    private val userManager = app.getSystemService(UserManager::class.java)

    private val _lastBackup = MutableStateFlow(prefs.getLong(KEY_LAST, 0))
    /** Time of the last backup in milliseconds, 0 if there was none. */
    val lastBackup: StateFlow<Long> = _lastBackup.asStateFlow()

    fun suggestedFileName(now: LocalDate = LocalDate.now()): String = "clearlauncher-$now.json"

    /** Writes the current settings to [uri]; returns false if that failed. */
    suspend fun export(uri: Uri): Boolean {
        val now = System.currentTimeMillis()
        val agenda = model.agenda
        val backup = Backup(
            createdAt = now,
            mainUserSerial = mainSerial(),
            layout = model.store.layout.value,
            agenda = AgendaBackup(
                pageEnabled = agenda.pageEnabled.value,
                hiddenCalendarIds = agenda.calendarSelection.hiddenCalendarIds().sorted(),
                hiddenGoogleLists = agenda.taskSettings.hiddenGoogleLists.sorted(),
            ),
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
        val main = mainSerial()
        val profiles = userManager.userProfiles.map(userManager::getSerialNumberForUser)
        val otherProfile = profiles.firstOrNull { it != main }
        val mapped = backup.layout.mapUsers { serial ->
            when {
                serial == backup.mainUserSerial -> main
                serial in profiles -> serial
                else -> otherProfile ?: main
            }
        }
        val installed = model.apps.apps.first { it.isNotEmpty() }.map { it.key }.toSet()
        val (withApps, missingApps) = mapped.keepInstalled { it in installed }
        val (layout, missingWidgets) = withApps.rebindWidgets(::bind)
        model.store.update { layout }
        val agenda = model.agenda
        agenda.setPageEnabled(backup.agenda.pageEnabled)
        agenda.calendarSelection.setHiddenCalendarIds(backup.agenda.hiddenCalendarIds.toSet())
        agenda.taskSettings.setHiddenGoogleLists(backup.agenda.hiddenGoogleLists.toSet())
        agenda.reload()
        return restoreMessage(missingWidgets, missingApps)
    }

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

    private companion object {
        const val TAG = "BackupManager"
        const val KEY_LAST = "last_backup"
    }
}
