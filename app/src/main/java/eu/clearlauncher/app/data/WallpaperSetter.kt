package eu.clearlauncher.app.data

import android.app.WallpaperManager
import android.content.Context
import android.graphics.BitmapFactory
import android.util.Log
import androidx.annotation.StringRes
import eu.clearlauncher.app.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

/** Where a new wallpaper goes. */
enum class WallpaperTarget(@param:StringRes val label: Int, val flags: Int) {
    Home(R.string.target_home, WallpaperManager.FLAG_SYSTEM),
    Lock(R.string.target_lock, WallpaperManager.FLAG_LOCK),
    Both(R.string.target_both, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK),
}

/** Puts clearlauncher's own picture behind the homescreen; the lock screen keeps its picture. */
suspend fun setDefaultWallpaper(context: Context): Boolean =
    setBundledWallpaper(context, CuratedWallpapers.Default, WallpaperTarget.Home)

/** Sets a picture that comes with the app on [target]. Returns false if that fails. */
suspend fun setBundledWallpaper(
    context: Context,
    wallpaper: BundledWallpaper,
    target: WallpaperTarget,
): Boolean = withContext(Dispatchers.IO) {
    try {
        val bytes = context.resources.openRawResource(wallpaper.picture).use { it.readBytes() }
        WallpaperCopy.set(context, bytes, target.flags)
        true
    } catch (e: Exception) {
        Log.w("WallpaperSetter", "Cannot set ${wallpaper.unsplashId}", e)
        false
    }
}

/**
 * Reports the download to Unsplash, loads [photo] at screen width and sets it on [target].
 * Returns false if anything fails; the old wallpaper then stays.
 */
suspend fun setUnsplashWallpaper(
    context: Context,
    client: UnsplashClient,
    photo: UnsplashPhoto,
    target: WallpaperTarget,
): Boolean = withContext(Dispatchers.IO) {
    try {
        client.reportDownload(photo)
        val metrics = context.resources.displayMetrics
        val width = maxOf(metrics.widthPixels, metrics.heightPixels * 9 / 16)
        val request = Request.Builder().url(Unsplash.wallpaperUrl(photo, width)).build()
        // Load the whole picture first: a download cut short must not reach the system wallpaper.
        val bytes = client.http.newCall(request).execute().use { response ->
            val body = response.body
            if (!response.isSuccessful || body == null) return@withContext false
            body.bytes()
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext false
        WallpaperCopy.set(context, bytes, target.flags)
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("WallpaperSetter", "Cannot set ${photo.id}", e)
        false
    }
}
