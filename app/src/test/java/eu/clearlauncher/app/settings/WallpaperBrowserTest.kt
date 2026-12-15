package eu.clearlauncher.app.settings

import eu.clearlauncher.app.data.UnsplashClient
import eu.clearlauncher.app.data.WallpaperCategory
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test

class WallpaperBrowserTest {
    private val asked = mutableListOf<String>()

    /** Answers every topic with one portrait, one landscape and one square photo, without network. */
    private val http = OkHttpClient.Builder().addInterceptor { chain ->
        val topic = chain.request().url.queryParameter("topic")!!
        asked += topic
        val body = listOf("tall" to (2000 to 3000), "wide" to (3000 to 2000), "square" to (2000 to 2000))
            .joinToString(",", "[", "]") { (id, size) ->
                """{"id":"$topic-$id","width":${size.first},"height":${size.second},
                    "urls":{"raw":"r","full":"f","regular":"r","small":"s"},
                    "links":{"html":"h","download_location":"d"},"user":{"name":"N"}}"""
            }
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
            .code(200).message("OK").body(body.toResponseBody()).build()
    }.build()

    private val browser = WallpaperBrowser(UnsplashClient(http)).apply { category = WallpaperCategory.Wallpapers }

    private fun ids() = browser.feed.photos.map { it.id }

    @Test
    fun startsWithTheCuratedPicturesWithoutAskingTheWebsite() = runBlocking {
        val fresh = WallpaperBrowser(UnsplashClient(http))
        assertEquals(WallpaperCategory.Curated, fresh.category)
        fresh.feed.loadMore()
        assertEquals(emptyList<String>(), fresh.feed.photos.map { it.id })
        assertEquals(true, fresh.feed.end)
        assertEquals(emptyList<String>(), asked)
    }

    @Test
    fun keepsOnlyPortraitPhotos() = runBlocking {
        browser.feed.loadMore()
        assertEquals(listOf("wallpapers-tall"), ids())
    }

    @Test
    fun goingBackToACategoryKeepsItsPhotosWithoutAskingAgain() = runBlocking {
        browser.feed.loadMore()
        browser.category = WallpaperCategory.Nature
        assertEquals(emptyList<String>(), ids())
        browser.feed.loadMore()
        assertEquals(listOf("nature-tall"), ids())

        browser.category = WallpaperCategory.Wallpapers
        assertEquals(listOf("wallpapers-tall"), ids())
        assertEquals(listOf("wallpapers", "nature"), asked)
    }
}
