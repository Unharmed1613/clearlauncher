package eu.clearlauncher.app.weather

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import eu.clearlauncher.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * Forecasts per place from MET Norway, kept in weather.json so the widget shows the last
 * known weather without internet. MET's terms: identify the app in the User-Agent, respect
 * Expires and ask with If-Modified-Since.
 */
class WeatherRepository(context: Context, private val scope: CoroutineScope) {
    private val file = AtomicFile(File(context.filesDir, "weather.json"))
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val serializer = MapSerializer(String.serializer(), WeatherEntry.serializer())
    private val http = OkHttpClient()
    private val writeLock = Mutex()
    private val running = mutableSetOf<String>()

    private val _entries = MutableStateFlow(load())
    val entries: StateFlow<Map<String, WeatherEntry>> = _entries

    private fun load(): Map<String, WeatherEntry> = try {
        if (file.baseFile.exists()) json.decodeFromString(serializer, file.readFully().decodeToString()) else emptyMap()
    } catch (e: Exception) {
        Log.w(TAG, "weather.json unreadable", e)
        emptyMap()
    }

    /** Fetches [coord] if its forecast is due; [placeName] is stored for the widget's heading. */
    fun refresh(coord: Coord, placeName: String?, force: Boolean = false) {
        val key = coord.key()
        val old = _entries.value[key]
        if (old != null && placeName != null && old.placeName != placeName) {
            put(key, old.copy(placeName = placeName))
        }
        if (!force && !WeatherPolicy.shouldFetch(old, System.currentTimeMillis())) return
        synchronized(running) { if (!running.add(key)) return }
        scope.launch(Dispatchers.IO) {
            try {
                fetch(coord, key, placeName)
            } finally {
                synchronized(running) { running.remove(key) }
            }
        }
    }

    private fun fetch(coord: Coord, key: String, placeName: String?) {
        val old = _entries.value[key]
        val request = Request.Builder()
            .url(MetNorway.url(coord.lat, coord.lon))
            .header("User-Agent", USER_AGENT)
            .apply { old?.lastModified?.let { header("If-Modified-Since", it) } }
            .build()
        try {
            http.newCall(request).execute().use { response ->
                val now = System.currentTimeMillis()
                val expires = response.header("Expires")?.let(::parseHttpDate) ?: (now + WeatherPolicy.MIN_AGE_MS)
                val name = placeName ?: old?.placeName
                when {
                    response.code == 304 && old != null ->
                        put(key, old.copy(fetchedAt = now, expiresAt = expires, placeName = name))
                    response.isSuccessful -> {
                        val body = response.body?.string() ?: return
                        val forecast = MetNorway.parse(body, ZoneId.systemDefault(), now)
                        put(key, WeatherEntry(forecast, now, expires, response.header("Last-Modified"), name))
                    }
                    else -> Log.w(TAG, "MET answered ${response.code}")
                }
            }
        } catch (e: Exception) {
            // Offline or a broken answer: keep showing what we had.
            Log.w(TAG, "Weather fetch failed", e)
        }
    }

    private fun put(key: String, entry: WeatherEntry) {
        _entries.update { it + (key to entry) }
        save()
    }

    private fun save() {
        scope.launch(Dispatchers.IO) {
            writeLock.withLock {
                val snapshot = _entries.value
                val stream = file.startWrite()
                try {
                    stream.write(json.encodeToString(serializer, snapshot).encodeToByteArray())
                    file.finishWrite(stream)
                } catch (e: Exception) {
                    file.failWrite(stream)
                    Log.e(TAG, "Saving weather failed", e)
                }
            }
        }
    }

    companion object {
        private const val TAG = "WeatherRepository"
        val USER_AGENT = "clearlauncher/${BuildConfig.VERSION_NAME} github.com/Unharmed1613/clearlauncher"

        private fun parseHttpDate(value: String): Long? =
            runCatching { ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }.getOrNull()
    }
}
