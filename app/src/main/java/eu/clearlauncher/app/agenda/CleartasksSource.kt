package eu.clearlauncher.app.agenda

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import android.util.Log
import eu.clearlauncher.app.BuildConfig
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

data class CleartasksList(val uid: String, val name: String, val color: Int)

/** The blue of cleartasks, for lists without a colour. */
const val CLEARTASKS_COLOR = 0xFF2D628C.toInt()

/** The moment a task is due here; a day without a time comes as midnight in UTC. */
internal fun cleartasksDue(due: Long, allDay: Boolean, zone: ZoneId): Long =
    if (!allDay) due
    else Instant.ofEpochMilli(due).atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()

/**
 * Tasks from the app cleartasks, read on the phone through its content provider, which follows the
 * TaskContract of OpenTasks. Nothing here may run on the main thread but the checks of the state.
 */
class CleartasksSource(private val context: Context) {
    private val prefs = context.getSharedPreferences("agenda_cleartasks", Context.MODE_PRIVATE)
    private val resolver = context.contentResolver

    /** The installed cleartasks that offers its tasks; null if there is none, or only an older version. */
    fun app(): String? = PACKAGES.firstOrNull { context.packageManager.resolveContentProvider("$it.tasks", 0) != null }

    fun isCleartasks(packageName: String): Boolean = packageName in PACKAGES

    /** What Android has to ask the user for. */
    fun permissions(app: String): Array<String> = arrayOf("$app.permission.READ_TASKS", "$app.permission.WRITE_TASKS")

    fun allowed(app: String): Boolean =
        permissions(app).all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    fun setOn(on: Boolean) = prefs.edit().putBoolean(KEY_ON, on).apply()

    /** Switched on, there and allowed. */
    fun isOn(): Boolean = source() != null

    /** The address to read from while [isOn]. */
    fun source(): Uri? = if (!prefs.getBoolean(KEY_ON, false)) null else app()?.takeIf(::allowed)?.let(::uri)

    var hiddenLists: Set<String>
        get() = prefs.getStringSet(KEY_HIDDEN, emptySet())!!
        set(value) = prefs.edit().putStringSet(KEY_HIDDEN, value).apply()

    fun setListShown(uid: String, shown: Boolean) {
        hiddenLists = if (shown) hiddenLists - uid else hiddenLists + uid
    }

    fun lists(): List<CleartasksList> = read("tasklists", "_uid", "list_name", "list_color") { c ->
        CleartasksList(c.getString(0), c.getString(1).orEmpty(), c.colorAt(2))
    }.orEmpty()

    /** Open tasks of the lists that are shown, due before [dueBefore]. */
    fun tasks(dueBefore: Long, zone: ZoneId): List<Task> {
        val source = source() ?: return emptyList()
        val hidden = hiddenLists
        val hiddenIds = if (hidden.isEmpty()) emptySet() else
            // Unknown which ones are hidden: better no tasks than those of a hidden list.
            (read("tasklists", "_id", "_uid") { c -> c.getLong(0) to c.getString(1) } ?: return emptyList())
                .filter { it.second in hidden }.map { it.first }.toSet()
        return read("tasks", "_id", "title", "due", "is_allday", "status", "list_id", "list_color") { c ->
            if (c.isNull(2) || c.getInt(4) >= STATUS_COMPLETED || c.getLong(5) in hiddenIds) return@read null
            val id = c.getLong(0)
            val allDay = c.getInt(3) != 0
            val due = cleartasksDue(c.getLong(2), allDay, zone)
            Task(id, c.getString(1).orEmpty(), due, allDay, CleartasksRef(source.authority!!, id, seenDue = c.getLong(2)), c.colorAt(6))
                .takeIf { due < dueBefore }
        }.orEmpty()
    }

    /** Checks a task off, unless it is due at another time by now than the user saw. */
    fun complete(ref: CleartasksRef): Boolean = setStatus(ref, STATUS_COMPLETED)

    /** Takes [complete] back, a repeating task to the date it had. */
    fun reopen(ref: CleartasksRef): Boolean = setStatus(ref, STATUS_NEEDS_ACTION)

    /** Whether the installed cleartasks can take a check-off back; the first versions with an agenda could not. */
    fun canReopen(ref: CleartasksRef): Boolean =
        context.packageManager.resolveContentProvider(ref.authority, PackageManager.GET_META_DATA)
            ?.metaData?.getBoolean("eu.cleartasks.CAN_UNDO") == true

    private fun setStatus(ref: CleartasksRef, status: Int): Boolean = runCatching {
        val task = ref.uri.buildUpon().appendQueryParameter("seen_due", "${ref.seenDue}").build()
        val values = ContentValues().apply { put("status", status) }
        resolver.acquireUnstableContentProviderClient(task)?.use { it.update(task, values, null, null) > 0 } ?: false
    }.onFailure { Log.w(TAG, "Cannot set a task to status $status", it) }.getOrDefault(false)

    /** False if there is nothing to follow. */
    fun watch(observer: ContentObserver): Boolean {
        val source = source() ?: return false
        return runCatching { resolver.registerContentObserver(source, true, observer) }
            .onFailure { Log.w(TAG, "Cannot follow cleartasks", it) }.isSuccess
    }

    /** Null if it cannot be read: the other app may be updated, uninstalled or lose the permission this very moment. */
    private fun <T : Any> read(table: String, vararg columns: String, row: (Cursor) -> T?): List<T>? {
        val uri = Uri.withAppendedPath(source() ?: return null, table)
        return runCatching {
            // Unstable: with resolver.query() Android would end the launcher too if cleartasks dies meanwhile.
            resolver.acquireUnstableContentProviderClient(uri)?.use { client ->
                client.query(uri, columns, null, null, null)?.use { c ->
                    buildList { while (c.moveToNext()) row(c)?.let(::add) }
                }
            }
        }.onFailure { Log.w(TAG, "Cannot read $table from cleartasks", it) }.getOrNull()
    }

    private fun Cursor.colorAt(index: Int): Int = if (isNull(index)) CLEARTASKS_COLOR else getInt(index)

    private companion object {
        const val TAG = "Cleartasks"
        const val KEY_ON = "on"
        const val KEY_HIDDEN = "hidden_lists"
        const val STATUS_NEEDS_ACTION = 0
        const val STATUS_COMPLETED = 2

        /** The first one installed counts. */
        val PACKAGES: List<String> = BuildConfig.CLEARTASKS_PACKAGES.split(",")

        fun uri(app: String): Uri = Uri.parse("content://$app.tasks")
    }
}

private val CleartasksRef.uri: Uri
    get() = ContentUris.withAppendedId(Uri.parse("content://$authority/tasks"), id)

/** Opens the task in cleartasks. */
fun CleartasksRef.openIntent(): Intent = Intent(Intent.ACTION_VIEW)
    .setDataAndType(uri, "vnd.android.cursor.item/vnd.cleartasks.tasks")
    .setPackage(authority.removeSuffix(".tasks"))
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
