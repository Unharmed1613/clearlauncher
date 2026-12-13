package eu.clearlauncher.app.update

import android.content.Context
import androidx.core.content.edit
import eu.clearlauncher.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.UnknownHostException

/*
 * Tells people who installed the APK from clearlauncher.eu about a new version. The settings ask
 * when they are opened, at most once a day; nothing runs in the background and nothing is
 * downloaded. The privacy policy describes exactly this, so keep both in step.
 * The build for Google Play has no update check (BuildConfig.UPDATE_CHECK): Play updates it.
 */

private const val RELEASE_URL = "https://clearlauncher.eu/version.json"
private const val DAY = 24 * 3600_000L
private const val MAX_BYTES = 10_000L

@Serializable
data class Release(val version: String, val versionCode: Int)

private val json = Json { ignoreUnknownKeys = true }
private val versionName = Regex("\\d{1,4}(\\.\\d{1,4}){0,3}")

private fun parseRelease(body: String): Release? =
    runCatching { json.decodeFromString<Release>(body) }.getOrNull()
        ?.takeIf { it.versionCode > 0 && versionName.matches(it.version) }

interface UpdateMemory {
    var enabled: Boolean
    var lastCheck: Long
    var found: Release?
}

/** The version file of the website, or null if the server has none. */
suspend fun fetchRelease(http: OkHttpClient, url: String = RELEASE_URL): String? = withContext(Dispatchers.IO) {
    http.newCall(Request.Builder().url(url).header("User-Agent", "clearlauncher").build()).execute().use { response ->
        if (response.isSuccessful) response.peekBody(MAX_BYTES).string() else null
    }
}

/** [installed] is the version code of this app. */
class UpdateChecker(
    private val installed: Int,
    private val memory: UpdateMemory,
    private val now: () -> Long = System::currentTimeMillis,
    private val fetch: suspend () -> String?,
) {
    private val _enabled = MutableStateFlow(memory.enabled)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _available = MutableStateFlow(newer())
    /** A version newer than the installed one; null if there is none or the check is off. */
    val available: StateFlow<Release?> = _available.asStateFlow()

    private fun newer(): Release? = memory.found?.takeIf { memory.enabled && it.versionCode > installed }

    fun setEnabled(on: Boolean) {
        memory.enabled = on
        _enabled.value = on
        _available.value = newer()
    }

    /** Asks the website if the last time is a day ago. Call it on the main thread. */
    suspend fun check() {
        val previous = memory.lastCheck
        val time = now()
        // A last check in the future means the clock was set back.
        if (!memory.enabled || time - previous in 0 until DAY) return
        memory.lastCheck = time
        val body = try {
            fetch()
        } catch (e: UnknownHostException) {
            // Offline: the website was not reached, so this does not count.
            memory.lastCheck = previous
            return
        } catch (e: IOException) {
            return
        }
        memory.found = body?.let(::parseRelease) ?: return
        _available.value = newer()
    }
}

private class StoredUpdateMemory(context: Context) : UpdateMemory {
    private val prefs = context.getSharedPreferences("updates", Context.MODE_PRIVATE)

    override var enabled: Boolean
        get() = prefs.getBoolean("enabled", true)
        set(value) = prefs.edit { putBoolean("enabled", value) }

    override var lastCheck: Long
        get() = prefs.getLong("last_check", 0)
        set(value) = prefs.edit { putLong("last_check", value) }

    override var found: Release?
        get() = prefs.getString("version", null)?.let { Release(it, prefs.getInt("version_code", 0)) }
        set(value) = prefs.edit {
            putString("version", value?.version)
            putInt("version_code", value?.versionCode ?: 0)
        }
}

/** Null in the build for Google Play. */
fun updateChecker(context: Context): UpdateChecker? {
    if (!BuildConfig.UPDATE_CHECK) return null
    val http = OkHttpClient()
    return UpdateChecker(BuildConfig.VERSION_CODE, StoredUpdateMemory(context)) { fetchRelease(http) }
}
