package eu.clearlauncher.app.notify

import eu.clearlauncher.app.model.AppKey

/** An app that can show a dot: notifications name a package and a profile, not a launcher activity. */
data class DotKey(val packageName: String, val userSerial: Long)

fun AppKey.dotKey(): DotKey = DotKey(packageName, userSerial)

/** What clearlauncher looks at in a notification. Never its title or text. */
data class NoteInfo(
    val app: DotKey,
    val group: String?,
    val groupSummary: Boolean,
    val ongoing: Boolean,
    val category: String?,
    /** Dots are allowed for this app and channel in Android's settings. */
    val badge: Boolean,
    /** "Do not disturb" hides its dot. */
    val badgeSuppressed: Boolean,
    val suspended: Boolean,
)

/** Notification.CATEGORY_TRANSPORT: the controls of a player, also while it is paused. */
private const val PLAYER = "transport"

/** The apps that get a dot, counted like Android does; a group's heading counts only without its single ones. */
fun dotApps(notes: Collection<NoteInfo>, ownPackage: String): Set<DotKey> {
    val withSingles = notes.filter { !it.groupSummary && it.group != null }.map { it.app to it.group }.toSet()
    return notes.filter { note ->
        note.badge && !note.badgeSuppressed && !note.suspended && !note.ongoing &&
            note.category != PLAYER && note.app.packageName != ownPackage &&
            !(note.groupSummary && (note.app to note.group) in withSingles)
    }.map { it.app }.toSet()
}

/** The app a folder takes its dot from: its first one with a notification. */
fun folderDotApp(apps: List<AppKey>, dots: Set<DotKey>): AppKey? = apps.firstOrNull { it.dotKey() in dots }
