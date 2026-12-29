package eu.clearlauncher.app.ui

import android.app.Activity
import android.app.WallpaperManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import eu.clearlauncher.app.data.WallpaperCopy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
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

/** How long the copy stays after a return, longer than any system animation, and how long it fades. */
private const val COVER_MS = 2_500L
private const val COVER_FADE_MS = 300

/**
 * The copy of the wallpaper under the homescreen for a moment after every return. Some systems
 * (seen on Nothing OS with the home button) animate the app away over plain black and show the real
 * wallpaper only afterwards. The copy then gives way to the real one, which Android may dim
 * (bedtime mode). Draws nothing without a copy that matches the wallpaper and the window.
 */
@Composable
fun WallpaperCover() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val status by WallpaperCopy.status.collectAsState()
    val picture by produceState<ImageBitmap?>(null, status) {
        value = withContext(Dispatchers.IO) {
            val (_, file) = WallpaperCopy.current(context) ?: return@withContext null
            // Only ever drawn, so it can live in graphics memory alone.
            val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.HARDWARE }
            BitmapFactory.decodeFile(file.path, options)?.asImageBitmap()
        }
    }
    var alpha by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            try {
                delay(COVER_MS)
                animate(1f, 0f, animationSpec = tween(COVER_FADE_MS)) { value, _ -> alpha = value }
                awaitCancellation()
            } finally {
                // Set on leaving already: the first frame of the next return needs it.
                alpha = 1f
            }
        }
    }
    // Read only while drawing: fading must not recompose anything.
    Spacer(
        Modifier.fillMaxSize().drawBehind {
            val image = picture ?: return@drawBehind
            if (alpha <= 0f || image.width != size.width.toInt() || image.height != size.height.toInt()) return@drawBehind
            drawImage(image, alpha = alpha)
        },
    )
}

/** The wallpaper drawn inside the settings preview's frame, if there is a copy of it. */
val LocalPreviewWallpaper = staticCompositionLocalOf<ImageBitmap?> { null }
