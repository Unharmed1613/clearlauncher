package eu.clearlauncher.app.data

import androidx.annotation.RawRes
import eu.clearlauncher.app.R

/**
 * A picture clearlauncher brings along: it shows at once and works offline.
 * [unsplashId] keeps the same photo out of the Unsplash lists, so it does not show twice.
 */
data class BundledWallpaper(
    val unsplashId: String,
    @param:RawRes val picture: Int,
    val photographer: String,
    /** The photographer's Unsplash page, linked in the credit. */
    val profile: String,
)

/** clearlauncher's own choice of wallpapers, shown first under "Curated". Newest additions go last. */
object CuratedWallpapers {
    /** Also the wallpaper the welcome page offers. */
    val Default = BundledWallpaper(
        unsplashId = "PSGucQPKe0c",
        picture = R.raw.default_wallpaper,
        photographer = "Pawel Czerwinski",
        profile = "https://unsplash.com/@pawel_czerwinski",
    )

    val all: List<BundledWallpaper> = listOf(Default)

    val unsplashIds: Set<String> = all.mapTo(HashSet()) { it.unsplashId }
}
