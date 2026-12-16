package eu.clearlauncher.app.data

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class UnsplashTest {
    private val sample = """
        [
          {"id":"a1","width":3000,"height":5000,"color":"#405060","description":"x",
           "urls":{"raw":"https://images.unsplash.com/photo-a1?ixid=1","full":"f","regular":"r","small":"s","thumb":"t"},
           "links":{"html":"https://unsplash.com/photos/a1","download_location":"https://clearlauncher.eu/wallpapers.php?download=a1&ixid=1"},
           "user":{"name":"Anna Berg","links":{"html":"https://unsplash.com/@anna"}}},
          {"id":"b2","width":2000,"height":4000,
           "urls":{"raw":"https://images.unsplash.com/photo-b2","full":"f","regular":"r","small":"s"},
           "links":{"html":"https://unsplash.com/photos/b2","download_location":"https://clearlauncher.eu/wallpapers.php?download=b2"},
           "user":{"name":"Ben"}}
        ]
    """.trimIndent()

    @Test
    fun pageUrlAsksTheWebsite() {
        assertEquals(
            "https://clearlauncher.eu/wallpapers.php?topic=wallpapers&page=2",
            Unsplash.pageUrl(WallpaperCategory.Wallpapers, 2),
        )
    }

    @Test
    fun everyCategoryAsksForItsOwnTopic() {
        assertEquals(
            listOf(
                "wallpapers", "nature", "architecture-interior", "textures-patterns",
                "3d-renders", "travel", "film", "experimental",
            ).map { "https://clearlauncher.eu/wallpapers.php?topic=$it&page=1" },
            WallpaperCategory.entries.filter { it.topic != null }.map { Unsplash.pageUrl(it, 1) },
        )
    }

    @Test
    fun parsesPageWithMissingOptionalFields() {
        val photos = Unsplash.parsePage(sample)
        assertEquals(2, photos.size)
        assertEquals("Anna Berg", photos[0].user.name)
        assertEquals("#405060", photos[0].color)
        assertEquals(null, photos[1].color)
        assertEquals("https://unsplash.com", photos[1].user.links.html)
    }

    @Test
    fun referralIsAppended() {
        assertEquals(
            "https://unsplash.com/@a?utm_source=clearlauncher&utm_medium=referral",
            Unsplash.withReferral("https://unsplash.com/@a"),
        )
        assertEquals(
            "https://unsplash.com/?x=1&utm_source=clearlauncher&utm_medium=referral",
            Unsplash.withReferral("https://unsplash.com/?x=1"),
        )
    }

    @Test
    fun searchUrlEncodesTheTerm() = assertEquals(
        "https://clearlauncher.eu/wallpapers.php?search=stra%C3%9Fe%20%26%20meer%20%F0%9F%8C%8A&page=1&lang=de",
        Unsplash.searchUrl("straße & meer 🌊", 1, "de"),
    )

    @Test
    fun searchUrlWithoutLanguage() = assertEquals(
        "https://clearlauncher.eu/wallpapers.php?search=berge&page=3",
        Unsplash.searchUrl("berge", 3, ""),
    )

    @Test
    fun queryIsNormalized() {
        assertEquals("berge am meer", Unsplash.normalizeQuery("  Berge\n am   MEER "))
        assertEquals(null, Unsplash.normalizeQuery("   "))
        assertEquals(null, Unsplash.normalizeQuery("a".repeat(61)))
        assertEquals("a".repeat(60), Unsplash.normalizeQuery("a".repeat(60)))
    }

    @Test
    fun fieldIsCutAtWholeCharacters() {
        assertEquals("a".repeat(60), Unsplash.limitQuery("a".repeat(70)))
        // An emoji is two chars; at the limit it is dropped whole, never halved.
        val text = "a".repeat(59) + "🌊b"
        assertEquals("a".repeat(59) + "🌊", Unsplash.limitQuery(text))
        assertEquals("berge 🌊", Unsplash.limitQuery("berge 🌊"))
        assertEquals(Unsplash.MAX_QUERY, Unsplash.limitQuery("🌊".repeat(70)).codePointCount(0, Unsplash.limitQuery("🌊".repeat(70)).length))
    }

    @Test
    fun languageForUnsplash() {
        assertEquals("de", Unsplash.searchLanguage(Locale.GERMANY))
        assertEquals("id", Unsplash.searchLanguage(Locale("in", "ID")))
        assertEquals("zh", Unsplash.searchLanguage(Locale.forLanguageTag("zh-Hant")))
        assertEquals("", Unsplash.searchLanguage(Locale.ROOT))
    }

    @Test
    fun sourceUrls() {
        assertEquals(Unsplash.pageUrl(WallpaperCategory.Nature, 2), Unsplash.pageUrl(WallpaperSource.Topic(WallpaperCategory.Nature), 2))
        assertEquals(Unsplash.searchUrl("berge", 2, "de"), Unsplash.pageUrl(WallpaperSource.Search("berge", "de"), 2))
    }

    @Test
    fun wallpaperUrlAsksForScreenWidth() {
        val photo = Unsplash.parsePage(sample)
        assertEquals("https://images.unsplash.com/photo-a1?ixid=1&w=1080&fm=jpg&q=90", Unsplash.wallpaperUrl(photo[0], 1080))
        assertEquals("https://images.unsplash.com/photo-b2?w=1080&fm=jpg&q=90", Unsplash.wallpaperUrl(photo[1], 1080))
    }

    @Test
    fun resultsByStatus() {
        assertEquals(2, (resultFor(200, sample) as UnsplashResult.Page).photos.size)
        assertEquals(UnsplashResult.RateLimited, resultFor(429, null))
        assertEquals(UnsplashResult.Failed(500), resultFor(500, null))
        assertEquals(UnsplashResult.Failed(503), resultFor(503, null))
        assertEquals(UnsplashResult.Failed(200), resultFor(200, "<html>"))
    }

    @Test
    fun requestsCarryNoKeyAndNothingPersonal() = runBlocking {
        val requests = mutableListOf<Request>()
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            requests += chain.request()
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(200).message("OK").body(sample.toResponseBody()).build()
        }.build()
        val client = UnsplashClient(http)
        val photos = (client.page(WallpaperSource.Topic(WallpaperCategory.Nature), 1) as UnsplashResult.Page).photos
        client.reportDownload(photos[0])
        assertEquals(listOf(Unsplash.pageUrl(WallpaperCategory.Nature, 1), photos[0].links.downloadLocation), requests.map { it.url.toString() })
        for (request in requests) assertEquals(listOf("User-Agent" to "clearlauncher"), request.headers.toList())
    }
}
