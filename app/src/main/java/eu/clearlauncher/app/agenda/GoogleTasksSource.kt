package eu.clearlauncher.app.agenda

import android.content.Context
import android.util.Log
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit

/**
 * Aufgaben direkt aus Google Tasks (REST v1). Das Widget liest nur den Zwischenspeicher;
 * [sync] und [complete] gehen ins Netz und dürfen nicht im Hauptthread laufen.
 */
class GoogleTasksSource(private val context: Context) {
    private val settings = TaskSourceSettings(context)
    private val tasksFile get() = File(context.filesDir, "google_tasks.json")
    private val listsFile get() = File(context.filesDir, "google_lists.json")

    /** Gespeicherte offene Aufgaben ohne ausgeschaltete Listen, fällig vor [dueBeforeMillis]. */
    fun cachedTasks(dueBeforeMillis: Long): List<Task> {
        val hidden = settings.hiddenGoogleLists
        return readCache().filter { t ->
            (t.ref as? GoogleTaskRef)?.listId !in hidden && t.due < dueBeforeMillis
        }
    }

    fun cachedLists(): List<GoogleTaskList> =
        runCatching { GoogleTasksJson.lists(listsFile.readText()) }.getOrDefault(emptyList())

    /** Holt Listen und offene Aufgaben der nächsten [days] Tage (plus überfällige) und speichert sie. */
    fun sync(days: Int = 14): Boolean {
        val result = runCatching {
            val token = token() ?: throw NeedsSignIn()
            val listsJson = call(token, "$API/users/@me/lists?maxResults=100")
            val lists = GoogleTasksJson.lists(listsJson)
            val zone = ZoneId.systemDefault()
            val dueMax = LocalDate.now(zone).plusDays(days.toLong()).atStartOfDay(ZoneOffset.UTC).toInstant().toString()
            val tasks = lists.flatMap { list -> fetchTasks(token, list.id, dueMax, zone) }
            listsFile.writeText(listsJson)
            tasksFile.writeText(GoogleTasksJson.toCache(tasks))
        }
        settings.lastSync = System.currentTimeMillis()
        settings.lastError = result.exceptionOrNull()?.let { if (it is NeedsSignIn) SIGN_IN_NEEDED else it.message ?: it.javaClass.simpleName }
        return result.isSuccess
    }

    /** Hakt eine Aufgabe ab und nimmt sie sofort aus dem Zwischenspeicher. */
    fun complete(listId: String, taskId: String): Boolean {
        val ok = runCatching {
            val token = token() ?: throw NeedsSignIn()
            val path = "$API/lists/${enc(listId)}/tasks/${enc(taskId)}"
            call(token, path, method = "PATCH", body = """{"status":"completed"}""")
        }.isSuccess
        if (ok) {
            val (gone, rest) = readCache().partition { (it.ref as? GoogleTaskRef)?.taskId == taskId }
            lastCompleted = gone.firstOrNull()
            tasksFile.writeText(GoogleTasksJson.toCache(rest))
        }
        return ok
    }

    /** Zuletzt abgehakt, um sie beim Zurücknehmen ohne neuen Abgleich wieder zu zeigen. */
    @Volatile
    private var lastCompleted: Task? = null

    /** Nimmt [complete] zurück. */
    fun reopen(listId: String, taskId: String): Boolean {
        val ok = runCatching {
            val token = token() ?: throw NeedsSignIn()
            val path = "$API/lists/${enc(listId)}/tasks/${enc(taskId)}"
            call(token, path, method = "PATCH", body = """{"status":"needsAction","completed":null}""")
        }.onFailure { Log.w("GoogleTasks", "Cannot reopen a task", it) }.isSuccess
        val task = lastCompleted?.takeIf { (it.ref as? GoogleTaskRef)?.taskId == taskId }
        if (ok && task != null) {
            val others = readCache().filterNot { (it.ref as? GoogleTaskRef)?.taskId == taskId }
            tasksFile.writeText(GoogleTasksJson.toCache(others + task))
        }
        return ok
    }

    private fun fetchTasks(token: String, listId: String, dueMax: String, zone: ZoneId): List<Task> {
        val all = mutableListOf<Task>()
        var pageToken: String? = null
        do {
            val url = buildString {
                append("$API/lists/${enc(listId)}/tasks?showCompleted=false&showHidden=false&maxResults=100")
                append("&dueMax=").append(enc(dueMax))
                pageToken?.let { append("&pageToken=").append(enc(it)) }
            }
            val page = GoogleTasksJson.tasks(call(token, url), listId, zone)
            all += page.tasks
            pageToken = page.nextPageToken
        } while (pageToken != null)
        return all
    }

    private fun readCache(): List<Task> =
        runCatching { GoogleTasksJson.fromCache(tasksFile.readText()) }.getOrDefault(emptyList())

    /** Zugriffstoken ohne Rückfrage, oder `null` wenn sich der Nutzer erst in der App anmelden muss. */
    private fun token(): String? {
        val result = Tasks.await(Identity.getAuthorizationClient(context).authorize(request()), 30, TimeUnit.SECONDS)
        return if (result.hasResolution()) null else result.accessToken
    }

    /** HTTP-Aufruf; bei abgelaufenem Token wird es verworfen und einmal neu geholt. */
    private fun call(token: String, url: String, method: String = "GET", body: String? = null, retry: Boolean = true): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            // HttpURLConnection kennt kein PATCH; Google akzeptiert die Methode im Header.
            conn.requestMethod = if (method == "PATCH") "POST" else method
            if (method == "PATCH") conn.setRequestProperty("X-HTTP-Method-Override", "PATCH")
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.connectTimeout = 15_000
            conn.readTimeout = 15_000
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                conn.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = conn.responseCode
            if (code == 401 && retry) {
                runCatching {
                    Tasks.await(Identity.getAuthorizationClient(context).clearToken(ClearTokenRequest.builder().setToken(token).build()))
                }
                val fresh = token() ?: throw NeedsSignIn()
                return call(fresh, url, method, body, retry = false)
            }
            if (code !in 200..299) throw IOException("HTTP $code")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private class NeedsSignIn : Exception()

    companion object {
        private const val API = "https://tasks.googleapis.com/tasks/v1"
        const val SCOPE = "https://www.googleapis.com/auth/tasks"
        /** Stored as the last error, so it keeps its value; the settings show it in the app's language. */
        const val SIGN_IN_NEEDED = "Anmeldung nötig"

        fun request(): AuthorizationRequest =
            AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(SCOPE))).build()

        private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    }
}

/** Ausgeschaltete Google-Listen und Stand des Abgleichs. */
class TaskSourceSettings(context: Context) {
    private val prefs = context.getSharedPreferences("agenda_tasks", Context.MODE_PRIVATE)

    val hiddenGoogleLists: Set<String> get() = prefs.getStringSet("hidden_google_lists", emptySet())!!

    fun setGoogleListShown(id: String, shown: Boolean) {
        val ids = hiddenGoogleLists.toMutableSet()
        if (shown) ids -= id else ids += id
        prefs.edit().putStringSet("hidden_google_lists", ids).apply()
    }

    fun setHiddenGoogleLists(ids: Set<String>) {
        prefs.edit().putStringSet("hidden_google_lists", ids).apply()
    }

    var lastSync: Long
        get() = prefs.getLong("last_sync", 0)
        set(value) = prefs.edit().putLong("last_sync", value).apply()

    var lastError: String?
        get() = prefs.getString("last_error", null)
        set(value) = prefs.edit().putString("last_error", value).apply()
}
