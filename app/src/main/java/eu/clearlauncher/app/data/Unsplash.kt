package eu.clearlauncher.app.data

import androidx.annotation.StringRes
import eu.clearlauncher.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.Locale

/*
 * Wallpaper suggestions from Unsplash: portrait photos of one topic at a time, newest first.
 * The lists come through clearlauncher.eu (wallpapers.php), which keeps the Unsplash key and
 * answers like Unsplash does; the pictures themselves come straight from Unsplash.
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

/**
 * The categories to choose from, in the order they are shown: first clearlauncher's own choice
 * ([CuratedWallpapers], no [topic]), then Unsplash topics.
 */
enum class WallpaperCategory(@param:StringRes val label: Int, val topic: String?) {
    Curated(R.string.category_curated, null),
    Wallpapers(R.string.category_wallpapers, "wallpapers"),
    Nature(R.string.category_nature, "nature"),
    Architecture(R.string.category_architecture, "architecture-interior"),
    Textures(R.string.category_textures, "textures-patterns"),
    Renders(R.string.category_3d, "3d-renders"),
    Travel(R.string.category_travel, "travel"),
    Film(R.string.category_film, "film"),
    Experimental(R.string.category_experimental, "experimental"),
}

/** Where a list of photos comes from: one of the categories, or what someone searched for. */
sealed interface WallpaperSource {
    data class Topic(val category: WallpaperCategory) : WallpaperSource
    /** [query] as [Unsplash.normalizeQuery] gives it; [lang] two letters or empty. */
    data class Search(val query: String, val lang: String) : WallpaperSource
}

sealed interface UnsplashResult {
    data class Page(val photos: List<UnsplashPhoto>) : UnsplashResult
    /** The website has used up its requests to Unsplash for now. */
    data object RateLimited : UnsplashResult
    data object Offline : UnsplashResult
    data class Failed(val code: Int) : UnsplashResult
}

object Unsplash {
    const val PAGE_SIZE = 30
    const val HOME = "https://unsplash.com"
    /** Longest search term; the website refuses longer ones. */
    const val MAX_QUERY = 60
    private const val SITE = "https://clearlauncher.eu/wallpapers.php"
    private val json = Json { ignoreUnknownKeys = true }

    fun pageUrl(category: WallpaperCategory, page: Int): String =
        "$SITE?topic=${requireNotNull(category.topic) { "$category is not on Unsplash" }}&page=$page"

    fun searchUrl(query: String, page: Int, lang: String): String =
        SITE.toHttpUrl().newBuilder()
            .addQueryParameter("search", query)
            .addQueryParameter("page", page.toString())
            .apply { if (lang.isNotEmpty()) addQueryParameter("lang", lang) }
            .build()
            .toString()

    fun pageUrl(source: WallpaperSource, page: Int): String = when (source) {
        is WallpaperSource.Topic -> pageUrl(source.category, page)
        is WallpaperSource.Search -> searchUrl(source.query, page, source.lang)
    }

    /**
     * The term as the website stores it, so " Berge " and "BERGE" are one search;
     * null if nothing is left or it is too long.
     */
    fun normalizeQuery(text: String): String? =
        text.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)
            .takeIf { it.isNotEmpty() && it.codePointCount(0, it.length) <= MAX_QUERY }

    /** What the search field keeps of [text]: at most [MAX_QUERY] characters, never half an emoji. */
    fun limitQuery(text: String): String {
        val count = text.codePointCount(0, text.length)
        return if (count <= MAX_QUERY) text else text.substring(0, text.offsetByCodePoints(0, MAX_QUERY))
    }

    /** The phone's language for Unsplash's search, which wants two letters; Java still says "in" for Indonesian. */
    fun searchLanguage(locale: Locale): String = when (val language = locale.language) {
        "in" -> "id"
        "iw" -> "he"
        else -> language.takeIf { it.length == 2 } ?: ""
    }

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

/** What an answer of the photo list means. */
fun resultFor(code: Int, body: String?): UnsplashResult = when {
    code == 429 -> UnsplashResult.RateLimited
    code in 200..299 && body != null -> runCatching { UnsplashResult.Page(Unsplash.parsePage(body)) }
        .getOrElse { UnsplashResult.Failed(code) }
    else -> UnsplashResult.Failed(code)
}

class UnsplashClient(val http: OkHttpClient) {
    suspend fun page(source: WallpaperSource, page: Int): UnsplashResult {
        return withContext(Dispatchers.IO) {
            try {
                http.newCall(request(Unsplash.pageUrl(source, page))).execute().use { response ->
                    resultFor(response.code, response.body?.string())
                }
            } catch (e: IOException) {
                UnsplashResult.Offline
            }
        }
    }

    /** Tells Unsplash the photo is being used; required before setting it as wallpaper. */
    suspend fun reportDownload(photo: UnsplashPhoto) {
        withContext(Dispatchers.IO) {
            http.newCall(request(photo.links.downloadLocation)).execute().close()
        }
    }

    private fun request(url: String) = Request.Builder()
        .url(url)
        .header("User-Agent", "clearlauncher")
        .build()
}
