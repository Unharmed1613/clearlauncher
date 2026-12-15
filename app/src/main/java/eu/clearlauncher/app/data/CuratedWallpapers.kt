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

/** clearlauncher's own choice of wallpapers, shown first under "Curated": bundled ones, then [photos]. */
object CuratedWallpapers {
    /** Also the wallpaper the welcome page offers. */
    val Default = BundledWallpaper(
        unsplashId = "PSGucQPKe0c",
        picture = R.raw.default_wallpaper,
        photographer = "Pawel Czerwinski",
        profile = "https://unsplash.com/@pawel_czerwinski",
    )

    /** Pictures that come with the app; shown first. */
    val bundled: List<BundledWallpaper> = listOf(Default)

    /**
     * Photos loaded from Unsplash like the other suggestions, chosen by hand. All free under the
     * Unsplash License (checked 15.12.2026), none of them Unsplash+.
     */
    val photos: List<UnsplashPhoto> = listOf(
        curated("WQwP0vbgh_8", "photo-1797001200039-85ca3e9ac01a", "Sebastian Schuster", "sschusterphotoart"),
        curated("KHXLINc2Qcw", "photo-1796980449684-c3e1934f122c", "Cai Fang", "caipod"),
        curated("Epjx67LMVqY", "photo-1779528589482-23c0e53e40df", "Egor Litvinov", "litvinov"),
        curated("2wHLQHP_j7c", "photo-1764367256080-e25ebc65ea9c", "Erkan Aktaş", "erkan1212"),
        curated("Yb4NyIvPsD8", "photo-1773751392391-91e2b0324ced", "Andrei Castanha", "andreicastanha"),
        curated("wRuhOOaG-Z4", "photo-1688494930098-e88c53c26e3a", "Martin Martz", "martz90"),
        curated("Fda_9GE17uQ", "photo-1644219037686-b2ce2b0720a7", "Kevin Chin", "kevinchin"),
        curated("YlQaZfXOMIg", "photo-1673095257305-b880aca811ee", "Planet Volumes", "planetvolumes"),
        curated("v2zMKyZ4FuE", "photo-1599343450464-50562b6d7fbe", "Solen Feyissa", "solenfeyissa"),
        curated("u5XgpCJZTuo", "photo-1734832360100-88c70e1424f2", "Karsten Winegeart", "_karsten"),
        curated("u2l74pmmVPI", "photo-1698609451757-1bc2c0c1dfe8", "Geronimo Giqueaux", "ggiqueaux"),
        curated("lXK9IGUtoig", "photo-1631570100979-c9f5bc767f4c", "Solen Feyissa", "solenfeyissa"),
        curated("YxPsUU0L7Oo", "photo-1560580145-9da971064741", "Farhan Abid", "farhan_abid_001"),
    )

    val unsplashIds: Set<String> =
        bundled.mapTo(HashSet()) { it.unsplashId } + photos.map { it.id }
}

/**
 * One Unsplash photo known by its [id] and [image] (images.unsplash.com/photo-…).
 * The sizes follow Unsplash's own: small 400 px, regular 1080 px wide. Width and height are not
 * known here; only the Unsplash lists use them, to leave out landscape photos.
 * Using it as wallpaper is reported through clearlauncher.eu like every Unsplash photo.
 */
internal fun curated(id: String, image: String, photographer: String, username: String): UnsplashPhoto {
    val base = "https://images.unsplash.com/$image"
    return UnsplashPhoto(
        id = id,
        width = 0,
        height = 0,
        urls = UnsplashPhoto.Urls(
            raw = "$base?ixlib=rb-4.1.0",
            full = "$base?ixlib=rb-4.1.0&q=85&fm=jpg",
            regular = "$base?ixlib=rb-4.1.0&w=1080&q=80&fm=jpg",
            small = "$base?ixlib=rb-4.1.0&w=400&q=80&fm=jpg",
        ),
        links = UnsplashPhoto.Links(
            html = "https://unsplash.com/photos/$id",
            downloadLocation = "https://clearlauncher.eu/wallpapers.php?download=$id",
        ),
        user = UnsplashPhoto.User(photographer, UnsplashPhoto.UserLinks("https://unsplash.com/@$username")),
    )
}
