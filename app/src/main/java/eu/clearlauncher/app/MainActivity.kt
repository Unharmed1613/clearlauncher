package eu.clearlauncher.app

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import eu.clearlauncher.app.model.addWidget
import eu.clearlauncher.app.ui.LauncherActions
import eu.clearlauncher.app.ui.LauncherScreen
import eu.clearlauncher.app.ui.LauncherUiState
import eu.clearlauncher.app.ui.LocalLauncherModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged

class MainActivity : ComponentActivity(), LauncherActions {
    private val model: LauncherModel get() = (application as ClearLauncherApp).model
    private val homeEvents = MutableSharedFlow<Boolean>(extraBufferCapacity = 4)
    private var wallpaperDarkText by mutableStateOf(false)
    private var launcherUi: LauncherUiState? = null

    private data class PendingWidget(val id: Int, val info: AppWidgetProviderInfo, val spanX: Int, val spanY: Int, val page: Int)

    private var pending: PendingWidget? = null

    private val bindWidget = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val p = pending ?: return@registerForActivityResult
        if (result.resultCode == RESULT_OK) configureOrPlace(p) else discardPending()
    }

    private val colorsListener = WallpaperManager.OnColorsChangedListener { colors, which ->
        if (which and WallpaperManager.FLAG_SYSTEM != 0) wallpaperDarkText = colors.supportsDarkText()
    }

    private fun WallpaperColors?.supportsDarkText(): Boolean =
        this != null && (colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val wallpaperManager = WallpaperManager.getInstance(this)
        wallpaperDarkText = wallpaperManager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM).supportsDarkText()
        wallpaperManager.addOnColorsChangedListener(colorsListener, Handler(Looper.getMainLooper()))

        setContent {
            val dark = isSystemInDarkTheme()
            val context = LocalContext.current
            // Remembered: a new scheme object would recompose everything that reads a colour.
            val scheme = remember(dark, context) {
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            val scope = rememberCoroutineScope()
            val ui = remember { LauncherUiState(scope).also { launcherUi = it } }

            // System bar icons follow the drawer. Collected in an effect, not read in composition:
            // crossing the threshold mid-animation must not recompose the whole launcher.
            LaunchedEffect(ui, dark) {
                snapshotFlow { if (ui.drawer.progress > 0.5f) !dark else wallpaperDarkText }
                    .distinctUntilChanged()
                    .collect { lightBars ->
                        WindowCompat.getInsetsController(window, window.decorView).apply {
                            isAppearanceLightStatusBars = lightBars
                            isAppearanceLightNavigationBars = lightBars
                        }
                    }
            }

            MaterialTheme(colorScheme = scheme) {
                CompositionLocalProvider(LocalLauncherModel provides model) {
                    LauncherScreen(ui, this, homeEvents)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        runCatching { model.widgetHost.startListening() }
        model.apps.refreshUsage()
    }

    override fun onStop() {
        super.onStop()
        // Leaving the launcher locks the protected folder.
        launcherUi?.lockSecret()
        runCatching { model.widgetHost.stopListening() }
    }

    override fun onDestroy() {
        WallpaperManager.getInstance(this).removeOnColorsChangedListener(colorsListener)
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN) {
            // Home button, or clearlauncher tapped in its own drawer: back to the homescreen.
            val alreadyOnHome = intent.hasCategory(Intent.CATEGORY_HOME) && hasWindowFocus() &&
                (intent.flags and Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT) == 0
            homeEvents.tryEmit(alreadyOnHome)
        }
    }

    // --- Widgets ---------------------------------------------------------------------------

    override fun addWidget(info: AppWidgetProviderInfo, spanX: Int, spanY: Int, page: Int) {
        val id = model.widgetHost.allocateAppWidgetId()
        val p = PendingWidget(id, info, spanX, spanY, page)
        pending = p
        if (model.widgetManager.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null)) {
            configureOrPlace(p)
        } else {
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
            try {
                bindWidget.launch(intent)
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "No bind dialog", e)
                discardPending()
            }
        }
    }

    private fun configureOrPlace(p: PendingWidget) {
        val needsConfig = p.info.configure != null &&
            (p.info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) == 0
        if (!needsConfig) {
            place(p)
            return
        }
        try {
            model.widgetHost.startAppWidgetConfigureActivityForResult(this, p.id, 0, REQUEST_CONFIGURE, null)
        } catch (e: Exception) {
            Log.w(TAG, "Cannot configure widget", e)
            discardPending()
        }
    }

    private fun place(p: PendingWidget) {
        pending = null
        val serial = model.apps.serialOf(p.info.profile)
        model.store.update {
            it.addWidget(p.id, p.info.provider.flattenToString(), serial, p.spanX, p.spanY, p.page)
        }
    }

    private fun discardPending() {
        pending?.let { model.widgetHost.deleteAppWidgetId(it.id) }
        pending = null
    }

    override fun reconfigureWidget(appWidgetId: Int) {
        runCatching {
            model.widgetHost.startAppWidgetConfigureActivityForResult(this, appWidgetId, 0, REQUEST_RECONFIGURE, null)
        }.onFailure { Log.w(TAG, "Cannot reconfigure widget", it) }
    }

    @Deprecated("Needed for AppWidgetHost.startAppWidgetConfigureActivityForResult")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CONFIGURE) {
            val p = pending ?: return
            if (resultCode == RESULT_OK) place(p) else discardPending()
        }
    }

    override fun openSettings() = model.apps.openSettings()

    override fun authenticate(title: String, onSuccess: () -> Unit) = DeviceAuth.authenticate(this, title, onSuccess)

    override fun openWallpaperPicker() {
        try {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Hintergrund"))
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No wallpaper picker", e)
        }
    }

    companion object {
        private const val TAG = "MainActivity"
        private const val REQUEST_CONFIGURE = 11
        private const val REQUEST_RECONFIGURE = 12
    }
}
