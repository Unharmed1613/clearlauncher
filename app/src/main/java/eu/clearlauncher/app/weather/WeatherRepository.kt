package eu.clearlauncher.app.weather

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import eu.clearlauncher.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * Forecasts per place from MET Norway, kept in weather.json so the widget shows the last
 * known weather without internet. MET's terms: identify the app in the User-Agent, keep the
 * interval in [WeatherPolicy.minAgeMs], respect Expires and ask with If-Modified-Since.
 */
class WeatherRepository(context: Context, private val scope: CoroutineScope) {
    private val file = AtomicFile(File(context.filesDir, "weather.json"))
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val http = OkHttpClient()
    private val writeLock = Mutex()
    private val running = mutableSetOf<String>()
    /** Per place: no new try before this time after a failure (kept in memory only). */
    private val retryAt = mutableMapOf<String, Long>()

    private val cache = MutableStateFlow(load())
    val entries: StateFlow<Map<String, WeatherEntry>> = cache.map { it.entries }.stateIn(scope, SharingStarted.Eagerly, cache.value.entries)
    /** The phone's last known location, for widgets set to "Aktueller Standort". */
    val device: StateFlow<Coord?> = cache.map { it.device }.stateIn(scope, SharingStarted.Eagerly, cache.value.device)

    private fun load(): WeatherCache = try {
        if (file.baseFile.exists()) json.decodeFromString(WeatherCache.serializer(), file.readFully().decodeToString()) else WeatherCache()
    } catch (e: Exception) {
        Log.w(TAG, "weather.json unreadable", e)
        WeatherCache()
    }

    fun setDevice(coord: Coord) {
        if (cache.value.device == coord) return
        cache.update { it.copy(device = coord) }
        save()
    }

    /**
     * Fetches [coord] if its forecast is due; [placeName] is stored for the widget's heading.
     * With [asDevice] the coordinate becomes the device location once a forecast for it exists,
     * so a move never replaces shown weather by an empty widget.
     */
    fun refresh(coord: Coord, placeName: String?, force: Boolean = false, asDevice: Boolean = false) {
        val key = coord.key()
        val old = cache.value.entries[key]
        if (old != null && placeName != null && old.placeName != placeName) {
            put(key, old.copy(placeName = placeName))
        }
        if (asDevice && (old != null || cache.value.device == null)) setDevice(coord)
        val retry = synchronized(retryAt) { retryAt[key] }
        if (!force && !WeatherPolicy.shouldFetch(coord, old, System.currentTimeMillis(), retry)) return
        synchronized(running) { if (!running.add(key)) return }
        scope.launch(Dispatchers.IO) {
            try {
                if (fetch(coord, key, placeName)) {
                    synchronized(retryAt) { retryAt.remove(key) }
                    if (asDevice) setDevice(coord)
                }
            } finally {
                synchronized(running) { running.remove(key) }
            }
        }
    }

    /** Returns whether a forecast for [key] is now stored; on failure sets the retry time. */
    private fun fetch(coord: Coord, key: String, placeName: String?): Boolean {
        var code: Int? = null
        val old = cache.value.entries[key]
        val request = Request.Builder()
            .url(MetNorway.url(coord.lat, coord.lon))
            .header("User-Agent", USER_AGENT)
            .apply { old?.lastModified?.let { header("If-Modified-Since", it) } }
            .build()
        try {
            http.newCall(request).execute().use { response ->
                code = response.code
                val now = System.currentTimeMillis()
                val expires = response.header("Expires")?.let(::parseHttpDate) ?: (now + WeatherPolicy.minAgeMs(coord))
                val name = placeName ?: old?.placeName
                when {
                    response.code == 304 && old != null -> {
                        put(key, old.copy(fetchedAt = now, expiresAt = expires, placeName = name))
                        return true
                    }
                    response.isSuccessful -> {
                        val body = response.body?.string()
                        if (body != null) {
                            val forecast = MetNorway.parse(body, ZoneId.systemDefault(), now)
                            put(key, WeatherEntry(forecast, now, expires, response.header("Last-Modified"), name))
                            return true
                        }
                    }
                    else -> Log.w(TAG, "MET answered ${response.code}")
                }
            }
        } catch (e: Exception) {
            // Offline or a broken answer: keep showing what we had.
            Log.w(TAG, "Weather fetch failed", e)
        }
        synchronized(retryAt) { retryAt[key] = WeatherPolicy.retryAt(code, System.currentTimeMillis()) }
        return false
    }

    private fun put(key: String, entry: WeatherEntry) {
        cache.update { it.copy(entries = it.entries + (key to entry)) }
        save()
    }

    private fun save() {
        scope.launch(Dispatchers.IO) {
            writeLock.withLock {
                val snapshot = cache.value
                val stream = file.startWrite()
                try {
                    stream.write(json.encodeToString(WeatherCache.serializer(), snapshot).encodeToByteArray())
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

/** Contents of weather.json. */
@Serializable
private data class WeatherCache(
    val entries: Map<String, WeatherEntry> = emptyMap(),
    val device: Coord? = null,
)
