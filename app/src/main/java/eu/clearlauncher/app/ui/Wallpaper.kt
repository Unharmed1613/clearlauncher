package eu.clearlauncher.app.ui

import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import eu.clearlauncher.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * The wallpaper as a picture, for the settings preview. Since Android 13 an app may read the
 * wallpaper only with "Zugriff auf alle Dateien" (MANAGE_EXTERNAL_STORAGE); without it the
 * preview stays transparent in front of the real wallpaper.
 */

/**
 * Whether this build can be allowed to read the wallpaper at all. Google Play does not accept
 * "Zugriff auf alle Dateien" for a launcher, so the Play build has neither glass nor the
 * wallpaper in the preview, and nothing in it may ask for them.
 */
val canReadWallpaper: Boolean get() = BuildConfig.WALLPAPER_ACCESS

/** Whether clearlauncher may read the wallpaper. */
fun hasWallpaperAccess(): Boolean = Environment.isExternalStorageManager()

/** Opens the system page where the user allows "Zugriff auf alle Dateien" for clearlauncher. */
fun Context.requestWallpaperAccess() {
    val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName"))
    runCatching { startActivity(intent) }
        .onFailure { startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
}

/** The wallpaper, made small enough for a preview; null without access. Loads again when [key] changes. */
@Composable
fun rememberWallpaper(key: Any?): ImageBitmap? {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, key) {
        value = withContext(Dispatchers.IO) {
            if (!hasWallpaperAccess()) return@withContext null
            runCatching {
                val drawable = WallpaperManager.getInstance(context).drawable ?: return@runCatching null
                val w = drawable.intrinsicWidth.takeIf { it > 0 } ?: return@runCatching null
                val h = drawable.intrinsicHeight.takeIf { it > 0 } ?: return@runCatching null
                val factor = minOf(1f, PREVIEW_WIDTH_PX / w)
                drawable.toBitmap((w * factor).toInt(), (h * factor).toInt()).asImageBitmap()
            }.getOrNull()
        }
    }
    return bitmap
}

private const val PREVIEW_WIDTH_PX = 720f

/** The wallpaper drawn inside the settings preview's frame, if clearlauncher may read it. */
val LocalPreviewWallpaper = staticCompositionLocalOf<ImageBitmap?> { null }
