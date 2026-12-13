package eu.clearlauncher.app.data

import androidx.annotation.StringRes
import eu.clearlauncher.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/*
 * Wallpaper suggestions from Unsplash: portrait photos of one topic at a time, newest first.
 * Unsplash's guidelines ask for two things this code keeps: credit the photographer and
 * Unsplash with links, and report a download before a photo is used as wallpaper.
 */

@Serializable
data class UnsplashPhoto(
    val id: String,
    val width: Int,
    val height: Int,
    val color: String? = null,
    val urls: Urls,
    val links: Links,
    val user: User,
) {
    @Serializable
    data class Urls(val raw: String, val full: String, val regular: String, val small: String)

    @Serializable
    data class Links(val html: String, @SerialName("download_location") val downloadLocation: String)

    @Serializable
    data class User(val name: String, val links: UserLinks = UserLinks())

    @Serializable
    data class UserLinks(val html: String = "https://unsplash.com")
}

/** The Unsplash topics to choose from, in the order they are shown. */
enum class WallpaperCategory(@param:StringRes val label: Int, val topic: String) {
    Wallpapers(R.string.category_wallpapers, "wallpapers"),
    Nature(R.string.category_nature, "nature"),
    Architecture(R.string.category_architecture, "architecture-interior"),
    Textures(R.string.category_textures, "textures-patterns"),
    Renders(R.string.category_3d, "3d-renders"),
    Travel(R.string.category_travel, "travel"),
    Film(R.string.category_film, "film"),
    Experimental(R.string.category_experimental, "experimental"),
}

sealed interface UnsplashResult {
    data class Page(val photos: List<UnsplashPhoto>) : UnsplashResult
    /** No access key in local.properties when the app was built. */
    data object NoKey : UnsplashResult
    /** 50 requests an hour in demo mode. */
    data object RateLimited : UnsplashResult
    data object Offline : UnsplashResult
    data class Failed(val code: Int) : UnsplashResult
}

object Unsplash {
    const val PAGE_SIZE = 30
    const val HOME = "https://unsplash.com"
    private val json = Json { ignoreUnknownKeys = true }

    fun pageUrl(category: WallpaperCategory, page: Int): String =
        "https://api.unsplash.com/topics/${category.topic}/photos?orientation=portrait&order_by=latest&per_page=$PAGE_SIZE&page=$page"

    fun parsePage(body: String): List<UnsplashPhoto> = json.decodeFromString(body)

    /** Unsplash asks for these parameters on every link back to it. */
    fun withReferral(url: String): String =
        url + (if ('?' in url) "&" else "?") + "utm_source=clearlauncher&utm_medium=referral"

    /** The photo scaled by Unsplash to [widthPx], as JPEG. */
    fun wallpaperUrl(photo: UnsplashPhoto, widthPx: Int): String {
        val raw = photo.urls.raw
        return raw + (if ('?' in raw) "&" else "?") + "w=$widthPx&fm=jpg&q=90"
    }
}

/** What an answer of the photo list means; [remaining] is the header X-Ratelimit-Remaining. */
fun resultFor(code: Int, remaining: String?, body: String?): UnsplashResult = when {
    code == 429 || (code == 403 && remaining?.trim() == "0") -> UnsplashResult.RateLimited
    code in 200..299 && body != null -> runCatching { UnsplashResult.Page(Unsplash.parsePage(body)) }
        .getOrElse { UnsplashResult.Failed(code) }
    else -> UnsplashResult.Failed(code)
}

class UnsplashClient(private val key: String, val http: OkHttpClient) {
    val hasKey: Boolean get() = key.isNotBlank()

    suspend fun page(category: WallpaperCategory, page: Int): UnsplashResult {
        if (!hasKey) return UnsplashResult.NoKey
        return withContext(Dispatchers.IO) {
            try {
                http.newCall(request(Unsplash.pageUrl(category, page))).execute().use { response ->
                    resultFor(response.code, response.header("X-Ratelimit-Remaining"), response.body?.string())
                }
            } catch (e: IOException) {
                UnsplashResult.Offline
            }
        }
    }

    /** Tells Unsplash the photo is being used; required before setting it as wallpaper. */
    suspend fun reportDownload(photo: UnsplashPhoto) {
        if (!hasKey) return
        withContext(Dispatchers.IO) {
            http.newCall(request(photo.links.downloadLocation)).execute().close()
        }
    }

    private fun request(url: String) = Request.Builder()
        .url(url)
        .header("Authorization", "Client-ID $key")
        .header("Accept-Version", "v1")
        .build()
}
