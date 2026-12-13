package eu.clearlauncher.app.ui

import android.app.Activity
import android.app.WallpaperManager
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import eu.clearlauncher.app.data.WallpaperCopy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The copy of the wallpaper ([WallpaperCopy]), small enough for a preview; null without one. */
@Composable
fun rememberWallpaper(): ImageBitmap? {
    val context = LocalContext.current
    val status by WallpaperCopy.status.collectAsState()
    val bitmap by produceState<ImageBitmap?>(null, status) {
        value = withContext(Dispatchers.IO) {
            val (_, file) = WallpaperCopy.current(context) ?: return@withContext null
            val options = BitmapFactory.Options().apply { inSampleSize = 2 }
            BitmapFactory.decodeFile(file.path, options)?.asImageBitmap()
        }
    }
    return bitmap
}

/**
 * Shows the middle of a wallpaper that is wider than the screen, the part the copy shows too.
 * Without this Android keeps the place the last launcher scrolled it to. Needs the window attached.
 */
fun Activity.centerWallpaper() {
    val token = window.decorView.windowToken ?: return
    WallpaperManager.getInstance(this).setWallpaperOffsets(token, 0.5f, 0.5f)
}

/** The wallpaper drawn inside the settings preview's frame, if there is a copy of it. */
val LocalPreviewWallpaper = staticCompositionLocalOf<ImageBitmap?> { null }
