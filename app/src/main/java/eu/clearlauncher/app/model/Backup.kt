package eu.clearlauncher.app.model

import eu.clearlauncher.app.R
import eu.clearlauncher.app.text.AppText
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Suggested name for a backup file, e.g. clearlauncher-backup-2026-12-15-0905.json. */
fun backupFileName(now: LocalDateTime): String =
    "clearlauncher-backup-${now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm"))}.json"

/**
 * Format version of backup files; files from a newer version are refused.
 * 2: the search widget, a kind that older versions do not know. 3: battery, photo and music widgets.
 */
const val BACKUP_VERSION = 3

/** A calendar by account and name: its id in the calendar storage differs from phone to phone. */
@Serializable
data class CalendarRef(val account: String, val name: String)

/** The agenda settings kept in a backup (not the Google sign-in, not cached data). */
@Serializable
data class AgendaBackup(
    val pageEnabled: Boolean = true,
    val hiddenCalendars: List<CalendarRef> = emptyList(),
    val hiddenGoogleLists: List<String> = emptyList(),
    /** By their uid, which cleartasks keeps in its own backups. */
    val hiddenCleartasksLists: List<String> = emptyList(),
    /** Events and tasks on the lock screen. */
    val lockScreen: Boolean = false,
)

/** Content of a backup file: the whole layout with its appearance, plus the agenda settings. */
@Serializable
data class Backup(
    val app: String = BACKUP_APP,
    val version: Int = BACKUP_VERSION,
    val createdAt: Long,
    /** Serial number of the main profile on the phone the backup was made on. */
    val mainUserSerial: Long,
    /** Serial numbers of work profiles on that phone. */
    val workUserSerials: List<Long> = emptyList(),
    val layout: Layout,
    val agenda: AgendaBackup = AgendaBackup(),
    /** Gallery pictures used as app icons: file name to PNG in Base64. */
    val customImages: Map<String, String> = emptyMap(),
    /** Photos of the photo widgets: file name to JPEG in Base64. */
    val photos: Map<String, String> = emptyMap(),
    /** The user's own font: file name to the file in Base64. Older versions ignore it. */
    val lookFiles: Map<String, String> = emptyMap(),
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

/**
 * Where a profile of the backed-up phone goes on this one: its main profile to the main
 * profile, a work profile to the work profile if there is one, anything else (such as a
 * private space) to the main profile as well.
 */
fun profileMapper(backupMain: Long, backupWork: Set<Long>, deviceMain: Long, deviceWork: Long?): (Long) -> Long =
    { serial -> if (serial != backupMain && serial in backupWork) deviceWork ?: deviceMain else deviceMain }

/** Ids of the calendars on this phone that match [refs]; unknown ones are left out. */
fun resolveCalendars(refs: List<CalendarRef>, device: Map<Long, CalendarRef>): Set<Long> =
    device.filterValues { it in refs }.keys

/** Replaces the profile serial of every app and widget with [map] of it. */
fun Layout.mapUsers(map: (Long) -> Long): Layout {
    val mapped = mapApps { it.copy(userSerial = map(it.userSerial)) }
    return mapped.copy(items = mapped.items.map { if (it is WidgetItem) it.copy(userSerial = map(it.userSerial)) else it })
}

/** Replaces every app with [map] of it. */
private fun Layout.mapApps(map: (AppKey) -> AppKey): Layout {
    fun FolderItem.mapped() = copy(apps = apps.map(map))
    return copy(
        items = items.map {
            when (it) {
                is AppItem -> it.copy(app = map(it.app))
                is FolderItem -> it.mapped()
                is WidgetItem, is BuiltinWidgetItem -> it
            }
        },
        dock = dock.map { it?.let(map) },
        dockFolders = dockFolders.map { it.mapped() },
        drawerPinned = drawerPinned.map(map),
        drawerHidden = drawerHidden.map(map),
        secretApps = secretApps.map(map),
        appEdits = appEdits.map { it.copy(app = map(it.app)) }.distinctBy { it.app },
    )
}

/**
 * Replaces every app with the installed app [resolve] gives for it (the same one, or the same
 * package under a renamed launcher activity) and removes apps it gives null for. Returns the
 * layout and how many different apps went.
 */
fun Layout.keepInstalled(resolve: (AppKey) -> AppKey?): Pair<Layout, Int> {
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
    val missing = placed.filter { resolve(it) == null }.toSet()
    val kept = removeApps({ it in missing }).copy(
        drawerHidden = drawerHidden.filter { resolve(it) != null },
        secretApps = secretApps.filter { resolve(it) != null },
        appEdits = appEdits.filter { resolve(it.app) != null },
    )
    return kept.mapApps { resolve(it) ?: it } to missing.size
}

/**
 * Cleans up after profiles were merged: each app at most once per folder and list, a folder
 * left with one app turns into that app, and secret apps appear nowhere but in their folder.
 */
fun Layout.dedupe(): Layout {
    var result = copy(
        drawerPinned = drawerPinned.distinct(),
        drawerHidden = drawerHidden.distinct(),
        secretApps = secretApps.distinct(),
    )
    for (folder in items.filterIsInstance<FolderItem>() + dockFolders) {
        // Removing an app from a folder takes out one copy of it; a folder left with one app becomes that app.
        for ((app, count) in folder.apps.groupingBy { it }.eachCount()) {
            repeat(count - 1) { result = result.removeFromFolder(folder.id, app) ?: result }
        }
    }
    val secret = result.secretApps.toSet()
    return result.removeApps({ it in secret }).copy(
        drawerHidden = result.drawerHidden.filterNot { it in secret },
        secretApps = result.secretApps,
    )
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

/**
 * Drops the icon pack and the icons of single apps that cannot be shown on this phone: packs
 * that are not installed, pictures that were not restored. Names stay. Returns the layout and
 * how many icons of single apps went.
 */
fun Layout.keepAvailableIcons(isInstalled: (String) -> Boolean, hasImage: (String) -> Boolean): Pair<Layout, Int> {
    var missing = 0
    val edits = appEdits.mapNotNull { edit ->
        val available = when (val icon = edit.icon) {
            is CustomIcon.Pack -> isInstalled(icon.pack)
            is CustomIcon.Image -> hasImage(icon.file)
            null -> true
        }
        when {
            available -> edit
            edit.label != null || edit.background != null -> edit.copy(icon = null).also { missing++ }
            else -> null.also { missing++ }
        }
    }
    val pack = appearance.iconPack?.takeIf(isInstalled)
    return copy(appearance = appearance.copy(iconPack = pack), appEdits = edits) to missing
}

/** Message after a restore, naming what could not be brought back. */
fun restoreMessage(text: AppText, missingWidgets: Int, missingApps: Int, missingIcons: Int = 0): String {
    val counts = listOf(
        missingWidgets to R.plurals.missing_widgets,
        missingApps to R.plurals.missing_apps,
        missingIcons to R.plurals.missing_icons,
    ).filter { (n, _) -> n > 0 }
    if (counts.isEmpty()) return text.get(R.string.restore_done)
    val missing = counts.map { (n, id) -> text.plural(id, n, n) }.reduce { a, b -> text.get(R.string.and, a, b) }
    return text.plural(R.plurals.restore_missing, counts.sumOf { it.first }, missing)
}
