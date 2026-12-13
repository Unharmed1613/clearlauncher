package eu.clearlauncher.app.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import eu.clearlauncher.app.ClearLauncherApp
import eu.clearlauncher.app.R
import eu.clearlauncher.app.data.WallpaperCopy
import eu.clearlauncher.app.ui.centerWallpaper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Explains and takes a picture of the wallpaper, for wallpapers set outside clearlauncher. */
fun Context.takeWallpaper() = startActivity(Intent(this, WallpaperCaptureActivity::class.java))

/**
 * An empty page that shows only the wallpaper. First it explains what happens, then Android asks
 * whether to share the screen; once nothing lies over the page any more, one picture is taken.
 */
class WallpaperCaptureActivity : ComponentActivity() {
    private var explaining by mutableStateOf(true)
    /** Android's number of the wallpaper the picture will show. */
    private var wallpaperId = 0
    private val onResult: (Bitmap?) -> Unit = ::keep

    private val askAndroid = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val consent = result.data
        if (result.resultCode == RESULT_OK && consent != null) captureWhenBare(consent) else finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A half-finished capture does not survive a restart.
        if (savedInstanceState != null) return finish()
        hideBars()
        WallpaperCapture.isBare = ::isBare
        WallpaperCapture.onResult = onResult
        setContent {
            val context = LocalContext.current
            MaterialTheme(if (isSystemInDarkTheme()) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)) {
                if (explaining) {
                    AlertDialog(
                        onDismissRequest = ::finish,
                        title = { Text(stringResource(R.string.wallpaper_take)) },
                        text = { Text(stringResource(R.string.wallpaper_take_explain)) },
                        confirmButton = { TextButton(onClick = ::ask) { Text(stringResource(R.string.continue_button)) } },
                        dismissButton = { TextButton(onClick = ::finish) { Text(stringResource(R.string.cancel)) } },
                    )
                }
            }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        centerWallpaper()
    }

    private fun ask() {
        explaining = false
        val manager = getSystemService(MediaProjectionManager::class.java)
        // The whole screen, not a single app: only that shows the wallpaper.
        val intent = if (Build.VERSION.SDK_INT >= 34) {
            manager.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
        } else {
            manager.createScreenCaptureIntent()
        }
        runCatching { askAndroid.launch(intent) }.onFailure {
            Log.w(TAG, "No screen capture on this device", it)
            fail()
        }
    }

    private fun hideBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    /** Nothing but the wallpaper on the screen: no dialog, no second app, no bars. */
    private fun isBare(): Boolean = hasWindowFocus() && !isInMultiWindowMode &&
        ViewCompat.getRootWindowInsets(window.decorView)?.isVisible(WindowInsetsCompat.Type.statusBars()) == false

    private fun captureWhenBare(consent: Intent) {
        hideBars()
        lifecycleScope.launch {
            // Bare without a break for a moment: Android's dialog and the bars have then faded out.
            var bareFor = 0L
            var waited = 0L
            while (bareFor < SETTLE_MS) {
                if (waited >= GIVE_UP_MS) return@launch fail()
                delay(STEP_MS)
                waited += STEP_MS
                bareFor = if (isBare()) bareFor + STEP_MS else 0
            }
            val context = this@WallpaperCaptureActivity
            wallpaperId = WallpaperManager.getInstance(context).getWallpaperId(WallpaperManager.FLAG_SYSTEM)
            runCatching {
                startForegroundService(
                    Intent(context, WallpaperCaptureService::class.java).putExtra(WallpaperCaptureService.CONSENT, consent),
                )
            }.onFailure {
                Log.w(TAG, "Cannot start the capture", it)
                fail()
            }
        }
    }

    private fun keep(picture: Bitmap?) {
        if (picture == null) return fail()
        (application as ClearLauncherApp).model.scope.launch {
            // Closed only then, so the page behind comes back with its glass.
            if (WallpaperCopy.store(applicationContext, picture, wallpaperId)) finish() else fail()
        }
    }

    private fun fail() {
        if (!isFinishing) Toast.makeText(applicationContext, R.string.wallpaper_take_failed, Toast.LENGTH_LONG).show()
        finish()
    }

    override fun onDestroy() {
        // Only if no newer page has taken over.
        if (WallpaperCapture.onResult === onResult) {
            WallpaperCapture.onResult = null
            WallpaperCapture.isBare = { false }
            stopService(Intent(this, WallpaperCaptureService::class.java))
        }
        super.onDestroy()
    }

    private companion object {
        const val TAG = "WallpaperCapture"
        const val STEP_MS = 50L
        const val SETTLE_MS = 600L
        const val GIVE_UP_MS = 6000L
    }
}
