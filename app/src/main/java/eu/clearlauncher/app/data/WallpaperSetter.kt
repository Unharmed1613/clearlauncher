package eu.clearlauncher.app.data

import android.app.WallpaperManager
import android.content.Context
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

/** Where a new wallpaper goes. */
enum class WallpaperTarget(val label: String, val flags: Int) {
    Home("Startbildschirm", WallpaperManager.FLAG_SYSTEM),
    Lock("Sperrbildschirm", WallpaperManager.FLAG_LOCK),
    Both("Beides", WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK),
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
        client.http.newCall(request).execute().use { response ->
            val body = response.body
            if (!response.isSuccessful || body == null) return@withContext false
            body.byteStream().use { stream ->
                WallpaperManager.getInstance(context).setStream(stream, null, true, target.flags)
            }
        }
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("WallpaperSetter", "Cannot set ${photo.id}", e)
        false
    }
}
