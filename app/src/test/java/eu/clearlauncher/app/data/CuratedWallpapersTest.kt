package eu.clearlauncher.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CuratedWallpapersTest {
    @Test
    fun everyPictureIsThereOnce() {
        val ids = CuratedWallpapers.photos.map { it.id }
        assertEquals(14, ids.size)
        assertEquals(CuratedWallpapers.Default, CuratedWallpapers.photos.first())
        assertEquals(ids.toSet(), CuratedWallpapers.unsplashIds)
    }

    @Test
    fun photosComeFromUnsplashAndAreReportedThroughTheWebsite() {
        CuratedWallpapers.photos.forEach { photo ->
            assertTrue(photo.urls.small.startsWith("https://images.unsplash.com/photo-"))
            assertEquals("https://clearlauncher.eu/wallpapers.php?download=${photo.id}", photo.links.downloadLocation)
            assertTrue(photo.user.links.html.startsWith("https://unsplash.com/@"))
        }
        val first = CuratedWallpapers.photos[1]
        assertEquals(
            "https://images.unsplash.com/photo-1797001200039-85ca3e9ac01a?ixlib=rb-4.1.0&w=1440&fm=jpg&q=90",
            Unsplash.wallpaperUrl(first, 1440),
        )
    }
}
