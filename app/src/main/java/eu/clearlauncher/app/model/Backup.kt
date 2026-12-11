package eu.clearlauncher.app.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Format version of backup files; files from a newer version are refused. */
const val BACKUP_VERSION = 1

/** The agenda settings kept in a backup (not the Google sign-in, not cached data). */
@Serializable
data class AgendaBackup(
    val pageEnabled: Boolean = true,
    val hiddenCalendarIds: List<Long> = emptyList(),
    val hiddenGoogleLists: List<String> = emptyList(),
)

/** Content of a backup file: the whole layout with its appearance, plus the agenda settings. */
@Serializable
data class Backup(
    val app: String = BACKUP_APP,
    val version: Int = BACKUP_VERSION,
    val createdAt: Long,
    /** Serial number of the main profile on the phone the backup was made on. */
    val mainUserSerial: Long,
    val layout: Layout,
    val agenda: AgendaBackup = AgendaBackup(),
)

private const val BACKUP_APP = "clearlauncher"

private val backupJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = true
}

fun encodeBackup(backup: Backup): String = backupJson.encodeToString(Backup.serializer(), backup)

/** The backup in [text], or null if it is no clearlauncher backup or comes from a newer version. */
fun decodeBackup(text: String): Backup? {
    val backup = try {
        backupJson.decodeFromString(Backup.serializer(), text)
    } catch (e: Exception) {
        return null
    }
    return backup.takeIf { it.app == BACKUP_APP && it.version <= BACKUP_VERSION }
}

/** Replaces the profile serial of every app and widget with [map] of it. */
fun Layout.mapUsers(map: (Long) -> Long): Layout {
    fun AppKey.mapped() = copy(userSerial = map(userSerial))
    fun FolderItem.mapped() = copy(apps = apps.map { it.mapped() })
    return copy(
        items = items.map {
            when (it) {
                is AppItem -> it.copy(app = it.app.mapped())
                is FolderItem -> it.mapped()
                is WidgetItem -> it.copy(userSerial = map(it.userSerial))
                is BuiltinWidgetItem -> it
            }
        },
        dock = dock.map { it?.mapped() },
        dockFolders = dockFolders.map { it.mapped() },
        drawerPinned = drawerPinned.map { it.mapped() },
        drawerHidden = drawerHidden.map { it.mapped() },
        secretApps = secretApps.map { it.mapped() },
    )
}

/** Removes apps for which [installed] is false; returns the layout and how many different apps went. */
fun Layout.keepInstalled(installed: (AppKey) -> Boolean): Pair<Layout, Int> {
    val placed = buildSet {
        items.forEach {
            when (it) {
                is AppItem -> add(it.app)
                is FolderItem -> addAll(it.apps)
                else -> Unit
            }
        }
        dock.filterNotNull().forEach(::add)
        dockFolders.forEach { addAll(it.apps) }
        addAll(drawerPinned)
    }
    val missing = placed.filterNot(installed).toSet()
    val kept = removeApps({ it in missing }).copy(
        drawerHidden = drawerHidden.filter(installed),
        secretApps = secretApps.filter(installed),
    )
    return kept to missing.size
}

/** Gives every system widget the id [bind] returns, or drops it when that is null; returns how many went. */
fun Layout.rebindWidgets(bind: (WidgetItem) -> Int?): Pair<Layout, Int> {
    var missing = 0
    val rebound = items.mapNotNull { item ->
        if (item !is WidgetItem) return@mapNotNull item
        val id = bind(item)
        if (id == null) missing++
        id?.let { item.copy(appWidgetId = it) }
    }
    return copy(items = rebound).trimPages() to missing
}

/** Message after a restore, naming what could not be brought back. */
fun restoreMessage(missingWidgets: Int, missingApps: Int): String {
    val parts = buildList {
        if (missingWidgets > 0) add("$missingWidgets ${if (missingWidgets == 1) "Widget" else "Widgets"}")
        if (missingApps > 0) add("$missingApps ${if (missingApps == 1) "App" else "Apps"}")
    }
    if (parts.isEmpty()) return "Wiederhergestellt"
    val verb = if (parts.size == 1 && (missingWidgets + missingApps) == 1) "fehlt" else "fehlen"
    return "Wiederhergestellt, ${parts.joinToString(" und ")} $verb"
}
