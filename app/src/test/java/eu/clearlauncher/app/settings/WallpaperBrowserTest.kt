package eu.clearlauncher.app.settings

import androidx.compose.foundation.lazy.grid.LazyGridState
import eu.clearlauncher.app.data.CuratedWallpapers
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
        val url = chain.request().url
        val search = url.queryParameter("search")
        val topic = search ?: url.queryParameter("topic")!!
        asked += if (search != null) "search:$search" else topic
        val body = if (search == "nichts") "[]" else listOf("tall" to (2000 to 3000), "wide" to (3000 to 2000), "square" to (2000 to 2000))
            .joinToString(",", "[", "]") { (id, size) ->
                val photoId = if (search == "kuratiert" && id == "tall") CuratedWallpapers.photos.first().id else "$topic-$id"
                """{"id":"$photoId","width":${size.first},"height":${size.second},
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

    @Test
    fun searchShowsOnlyPortraitHits() = runBlocking {
        browser.openSearch()
        browser.query = " Berge "
        assertEquals(true, browser.submitSearch("de"))
        browser.feed.loadMore()
        assertEquals(listOf("berge-tall"), ids())
        assertEquals("search:berge", asked.last())
    }

    @Test
    fun sameSearchAgainDoesNotLoadAgain() = runBlocking {
        browser.openSearch()
        browser.query = "Berge"
        browser.submitSearch("de")
        browser.feed.loadMore()
        browser.query = "BERGE "
        browser.submitSearch("de")
        browser.feed.loadMore()
        assertEquals(listOf("berge-tall"), ids())
        assertEquals(1, asked.count { it.startsWith("search:") })
    }

    @Test
    fun emptySearchEnds() = runBlocking {
        browser.openSearch()
        browser.query = "nichts"
        browser.submitSearch("de")
        browser.feed.loadMore()
        assertEquals(emptyList<String>(), ids())
        assertEquals(true, browser.feed.end)
        assertEquals(null, browser.feed.problem)
    }

    @Test
    fun blankSearchIsIgnored() {
        browser.openSearch()
        browser.query = "  "
        assertEquals(false, browser.submitSearch("de"))
        assertEquals(null, browser.search)
    }

    @Test
    fun closingSearchKeepsTheCategory() = runBlocking {
        browser.category = WallpaperCategory.Nature
        browser.feed.loadMore()
        browser.openSearch()
        browser.query = "Berge"
        browser.submitSearch("de")
        browser.feed.loadMore()
        browser.closeSearch()
        assertEquals(false, browser.searching)
        assertEquals("", browser.query)
        assertEquals(WallpaperCategory.Nature, browser.category)
        assertEquals(listOf("nature-tall"), ids())
        assertEquals(listOf("nature", "search:berge"), asked)
    }

    @Test
    fun closingSearchGivesBackTheGridPosition() {
        val deep = WallpaperBrowser(UnsplashClient(http), LazyGridState(40, 12))
        deep.openSearch()
        deep.query = "Berge"
        deep.submitSearch("de")
        assertEquals(null, deep.takePosition())
        deep.closeSearch()
        assertEquals(40 to 12, deep.takePosition())
        assertEquals(null, deep.takePosition())
    }

    @Test
    fun fieldTakesFocusOnlyBeforeTheFirstSearch() {
        browser.openSearch()
        assertEquals(true, browser.focusField)
        browser.query = "Berge"
        browser.submitSearch("de")
        assertEquals(false, browser.focusField)
    }

    @Test
    fun openFieldShowsNoPhotosBeforeTheFirstSearch() {
        assertEquals(true, browser.showsPhotos)
        browser.openSearch()
        assertEquals(false, browser.showsPhotos)
        browser.query = "Berge"
        browser.submitSearch("de")
        assertEquals(true, browser.showsPhotos)
        browser.closeSearch()
        assertEquals(true, browser.showsPhotos)
    }

    @Test
    fun searchFindsCuratedPhotosToo() = runBlocking {
        browser.openSearch()
        browser.query = "kuratiert"
        browser.submitSearch("de")
        browser.feed.loadMore()
        assertEquals(listOf(CuratedWallpapers.photos.first().id), ids())
    }
}
