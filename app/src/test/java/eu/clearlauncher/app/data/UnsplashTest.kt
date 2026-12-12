package eu.clearlauncher.app.data

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Test

class UnsplashTest {
    private val sample = """
        [
          {"id":"a1","width":3000,"height":5000,"color":"#405060","description":"x",
           "urls":{"raw":"https://images.unsplash.com/photo-a1?ixid=1","full":"f","regular":"r","small":"s","thumb":"t"},
           "links":{"html":"https://unsplash.com/photos/a1","download_location":"https://api.unsplash.com/photos/a1/download?ixid=1"},
           "user":{"name":"Anna Berg","links":{"html":"https://unsplash.com/@anna"}}},
          {"id":"b2","width":2000,"height":4000,
           "urls":{"raw":"https://images.unsplash.com/photo-b2","full":"f","regular":"r","small":"s"},
           "links":{"html":"https://unsplash.com/photos/b2","download_location":"https://api.unsplash.com/photos/b2/download"},
           "user":{"name":"Ben"}}
        ]
    """.trimIndent()

    @Test
    fun pageUrlAsksForPortraitWallpapers() {
        assertEquals(
            "https://api.unsplash.com/topics/wallpapers/photos?orientation=portrait&order_by=latest&per_page=30&page=2",
            Unsplash.pageUrl(WallpaperCategory.Wallpapers, 2),
        )
    }

    @Test
    fun everyCategoryAsksForItsOwnTopicInPortrait() {
        assertEquals(
            listOf(
                "wallpapers", "nature", "architecture-interior", "textures-patterns",
                "3d-renders", "travel", "film", "experimental",
            ).map { "https://api.unsplash.com/topics/$it/photos?orientation=portrait&order_by=latest&per_page=30&page=1" },
            WallpaperCategory.entries.map { Unsplash.pageUrl(it, 1) },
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
    fun wallpaperUrlAsksForScreenWidth() {
        val photo = Unsplash.parsePage(sample)
        assertEquals("https://images.unsplash.com/photo-a1?ixid=1&w=1080&fm=jpg&q=90", Unsplash.wallpaperUrl(photo[0], 1080))
        assertEquals("https://images.unsplash.com/photo-b2?w=1080&fm=jpg&q=90", Unsplash.wallpaperUrl(photo[1], 1080))
    }

    @Test
    fun resultsByStatus() {
        assertEquals(2, (resultFor(200, "49", sample) as UnsplashResult.Page).photos.size)
        assertEquals(UnsplashResult.RateLimited, resultFor(403, "0", "Rate Limit Exceeded"))
        assertEquals(UnsplashResult.RateLimited, resultFor(429, null, null))
        assertEquals(UnsplashResult.Failed(500), resultFor(500, "10", null))
        assertEquals(UnsplashResult.Failed(403), resultFor(403, "10", null))
    }

    @Test
    fun missingKeyIsReported() = runBlocking {
        assertEquals(UnsplashResult.NoKey, UnsplashClient("", OkHttpClient()).page(WallpaperCategory.Wallpapers, 1))
    }
}
