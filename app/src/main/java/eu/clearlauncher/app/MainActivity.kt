package eu.clearlauncher.app

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.app.role.RoleManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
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
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import eu.clearlauncher.app.agenda.GoogleTasksSignIn
import eu.clearlauncher.app.model.addWidget
import eu.clearlauncher.app.ui.AccessFlow
import eu.clearlauncher.app.ui.LauncherActions
import eu.clearlauncher.app.ui.LauncherPermission
import eu.clearlauncher.app.ui.LauncherScreen
import eu.clearlauncher.app.ui.LauncherUiState
import eu.clearlauncher.app.ui.LocalLauncherModel
import android.widget.Toast
import eu.clearlauncher.app.data.WallpaperCopy
import eu.clearlauncher.app.data.setDefaultWallpaper
import eu.clearlauncher.app.ui.LocalWallpaperColor
import eu.clearlauncher.app.ui.OnboardingScreen
import eu.clearlauncher.app.ui.centerWallpaper
import eu.clearlauncher.app.ui.rememberWallpaperColor
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import eu.clearlauncher.app.model.BuiltinKind
import eu.clearlauncher.app.model.BuiltinWidgetItem
import eu.clearlauncher.app.model.WeatherPlace
import eu.clearlauncher.app.model.addBuiltinWidget
import eu.clearlauncher.app.model.MAX_PHOTOS
import eu.clearlauncher.app.model.defaultSize
import eu.clearlauncher.app.model.setPhotos
import androidx.activity.result.PickVisualMediaRequest
import eu.clearlauncher.app.model.weatherPlaces
import eu.clearlauncher.app.weather.refreshWeather
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.compose.runtime.collectAsState
import eu.clearlauncher.app.ui.ProvideGlass
import eu.clearlauncher.app.ui.ProvideNotificationDots
import eu.clearlauncher.app.ui.ProvideWallpaperShade
import eu.clearlauncher.app.ui.WallpaperCover

class MainActivity : ComponentActivity(), LauncherActions {
    private val model: LauncherModel get() = (application as ClearLauncherApp).model
    private val homeEvents = MutableSharedFlow<Boolean>(extraBufferCapacity = 4)
    private var wallpaperDarkText by mutableStateOf(false)
    private var launcherUi: LauncherUiState? = null

    private data class PendingWidget(val id: Int, val info: AppWidgetProviderInfo, val spanX: Int, val spanY: Int, val page: Int)

    private var pending: PendingWidget? = null

    private var onLocationResult: ((Boolean) -> Unit)? = null
    private var openSettingsIfLocationBlocked = false
    private val locationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted && openSettingsIfLocationBlocked) openSettingsIfBlocked(android.Manifest.permission.ACCESS_COARSE_LOCATION)
        onLocationResult?.invoke(granted)
        onLocationResult = null
    }

    /** Denied without a dialog: Android stopped asking. Only the app's settings can grant it now. */
    private fun openSettingsIfBlocked(permission: String) {
        if (shouldShowRequestPermissionRationale(permission)) return
        startOrLog(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$packageName")))
    }

    private val bindWidget = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val p = pending ?: return@registerForActivityResult
        if (result.resultCode == RESULT_OK) configureOrPlace(p) else discardPending()
    }

    // --- First start: all rights in one list -----------------------------------------------

    private val prefs by lazy { getSharedPreferences(PREFS, MODE_PRIVATE) }
    private var onboarding by mutableStateOf(false)
    /** While clearlauncher's own picture is being set after the welcome page: no hint about the old one. */
    private var settingWallpaper by mutableStateOf(false)
    private var granted by mutableStateOf<Map<LauncherPermission, Boolean>>(emptyMap())
    /** Widget id allocated only to show the bind dialog with its "Immer erlauben" box. */
    private var probeWidgetId = -1

    private val requestHome = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        refreshGranted()
        // Asked too often, Android answers the role request without a dialog: then the system page.
        if (granted[LauncherPermission.Home] == false) startOrLog(Intent(Settings.ACTION_HOME_SETTINGS))
    }

    private val requestWidgetBind = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        dropProbeWidget()
        refreshGranted()
    }

    private val requestCalendar = registerForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed) model.agenda.startWatching() else openSettingsIfBlocked(android.Manifest.permission.READ_CALENDAR)
        refreshGranted()
    }

    private val requestContacts = registerForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (!allowed) openSettingsIfBlocked(android.Manifest.permission.READ_CONTACTS)
        refreshGranted()
    }

    private val accessFlow = AccessFlow(this, { model.notifications }) {
        // Allowed on the welcome page, the dots go on; for the music widget they stay as they are. Set here,
        // not by comparing what was allowed before: the activity may have been built anew meanwhile.
        if (onboarding) {
            model.store.update { it.copy(notificationDots = true) }
            refreshGranted()
        }
        model.music.start()
    }

    /** Signed in on the welcome page just now; the first sync, which remembers it, may still be running. */
    private var tasksSignedIn = false
    private val requestTasks = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        GoogleTasksSignIn.check(this, result.data)
            .onSuccess { onTasksSignedIn() }
            // Closing Google's dialog is a choice, not an error.
            .onFailure { if ((it as? ApiException)?.statusCode != CommonStatusCodes.CANCELED) showTasksError(it.message ?: it.javaClass.simpleName) }
    }

    private fun onTasksSignedIn() {
        tasksSignedIn = true
        model.agenda.syncTasks()
        refreshGranted()
    }

    private fun showTasksError(message: String) =
        Toast.makeText(this, getString(R.string.tasks_sign_in_failed, message), Toast.LENGTH_LONG).show()

    private val colorsListener = WallpaperManager.OnColorsChangedListener { colors, which ->
        if (which and WallpaperManager.FLAG_SYSTEM != 0) {
            wallpaperDarkText = colors.supportsDarkText()
            model.scope.launch { WallpaperCopy.refresh(applicationContext) }
        }
    }

    private fun WallpaperColors?.supportsDarkText(): Boolean =
        this != null && (colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val wallpaperManager = WallpaperManager.getInstance(this)
        wallpaperDarkText = wallpaperManager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM).supportsDarkText()
        wallpaperManager.addOnColorsChangedListener(colorsListener, Handler(Looper.getMainLooper()))
        onboarding = !prefs.getBoolean(KEY_ONBOARDED, false)
        // Weather: on every return to the launcher and whenever a weather widget's place changes.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.store.layout
                    .map { layout -> layout.weatherPlaces() }
                    .distinctUntilChanged()
                    .collect { model.refreshWeather(it) }
            }
        }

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
                snapshotFlow {
                    when {
                        onboarding -> !dark
                        ui.drawer.progress > 0.5f -> ui.drawerDarkContent ?: !dark
                        // The agenda page is dark glass: light icons.
                        ui.agenda.progress > 0.5f -> false
                        else -> wallpaperDarkText
                    }
                }
                    .distinctUntilChanged()
                    .collect { lightBars ->
                        WindowCompat.getInsetsController(window, window.decorView).apply {
                            isAppearanceLightStatusBars = lightBars
                            isAppearanceLightNavigationBars = lightBars
                        }
                    }
            }

            MaterialTheme(colorScheme = scheme) {
                CompositionLocalProvider(LocalLauncherModel provides model, LocalWallpaperColor provides rememberWallpaperColor()) {
                    val appearance by remember { model.store.layout.map { it.appearance }.distinctUntilChanged() }
                        .collectAsState(model.store.layout.value.appearance)
                    WallpaperCover()
                    ProvideGlass(appearance) {
                        ProvideWallpaperShade {
                            ProvideNotificationDots {
                                LauncherScreen(ui, this, homeEvents, wallpaperHint = !onboarding && !settingWallpaper)
                            }
                        }
                    }
                    if (onboarding) OnboardingScreen(granted, ::requestPermission, ::finishOnboarding)
                    accessFlow.Dialogs()
                }
            }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        centerWallpaper()
    }

    override fun onStart() {
        super.onStart()
        if (model.widgetHost.screenStarted(this)) launcherUi?.let { it.widgetViews++ }
        model.dropContactsWithoutPermission()
        model.dropDotsWithoutAccess()
        model.apps.refreshUsage()
        model.apps.refreshWallpaperTone()
        model.agenda.startWatching()
        model.music.start()
    }

    override fun onResume() {
        super.onResume()
        // The wallpaper may have changed while away.
        model.scope.launch { WallpaperCopy.refresh(applicationContext) }
        // Back from a system page: tick what was granted there.
        if (onboarding) refreshGranted()
    }

    override fun onStop() {
        super.onStop()
        // Leaving the launcher locks the protected folder.
        launcherUi?.lockSecret()
        model.widgetHost.screenStopped(this)
        model.agenda.stopWatching()
        model.music.stop()
    }

    override fun onDestroy() {
        WallpaperManager.getInstance(this).removeOnColorsChangedListener(colorsListener)
        model.widgetHost.screenDestroyed(this)
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN) {
            // Home button, or clearlauncher tapped in its own drawer: back to the homescreen.
            val alreadyOnHome = intent.hasCategory(Intent.CATEGORY_HOME) && hasWindowFocus() &&
                (intent.flags and Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT) == 0
            // From another app: closed before the first frame, not animated in view of the user.
            if (!alreadyOnHome) launcherUi?.closeAllAtOnce()
            homeEvents.tryEmit(alreadyOnHome)
        }
    }

    // --- Widgets ---------------------------------------------------------------------------

    override fun addBuiltinWidget(kind: BuiltinKind, page: Int) {
        val (w, h) = kind.defaultSize()
        var id = 0L
        if (!model.homeEdits.edit { layout -> layout.addBuiltinWidget(kind, w, h, page).let { (added, new) -> id = new; added } }) return
        if (kind == BuiltinKind.Photo) pickPhotos(id)
        // Only for the song: the dots stay as they are.
        if (kind == BuiltinKind.Music && !model.notifications.isGranted()) accessFlow.request()
        // A new weather widget follows the location: ask once; without it the widget asks for a place.
        if (kind == BuiltinKind.Weather && !model.location.hasPermission()) {
            requestLocation { granted -> if (granted) model.refreshWeather(setOf(WeatherPlace.Device)) }
        }
    }

    private val photoPicker = registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_PHOTOS)) { uris ->
        val itemId = model.photoTarget ?: return@registerForActivityResult
        model.photoTarget = null
        // Closed without a choice: the widget keeps what it has.
        if (uris.isEmpty()) return@registerForActivityResult
        // Not the activity's scope: turning the phone must not lose the choice.
        model.scope.launch {
            val files = model.photos.save(uris)
            if (files.isEmpty()) Toast.makeText(applicationContext, R.string.photo_failed, Toast.LENGTH_LONG).show()
            else model.homeEdits.edit { it.setPhotos(itemId, files) }
            model.photos.done(files)
        }
    }

    override fun pickPhotos(itemId: Long) {
        if (model.locks.homeLocked.value) return
        model.photoTarget = itemId
        try {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No photo picker", e)
            model.photoTarget = null
        }
    }

    override fun requestLocation(openSettingsIfBlocked: Boolean, onResult: (Boolean) -> Unit) {
        if (model.location.hasPermission()) return onResult(true)
        onLocationResult = onResult
        openSettingsIfLocationBlocked = openSettingsIfBlocked
        locationPermission.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION)
    }

    override fun requestNotificationAccess() = accessFlow.request()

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
        val placed = model.homeEdits.edit {
            it.addWidget(p.id, p.info.provider.flattenToString(), serial, p.spanX, p.spanY, p.page)
        }
        // Locked while the widget was being set up: it is not placed, its id not kept.
        if (!placed) model.widgetHost.deleteAppWidgetId(p.id)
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

    private fun refreshGranted() {
        val map = mutableMapOf(
            LauncherPermission.Home to getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME),
            LauncherPermission.Location to model.location.hasPermission(),
            LauncherPermission.Calendar to model.agenda.hasCalendarPermission(),
            LauncherPermission.Contacts to model.contacts.hasPermission(),
            LauncherPermission.Notifications to model.notifications.isGranted(),
            LauncherPermission.Usage to model.apps.hasUsageAccess(),
        )
        if (GoogleTasksSignIn.isAvailable(this)) map[LauncherPermission.GoogleTasks] = tasksSignedIn || model.agenda.isSignedIn()
        // Once allowed, binding stays allowed: no need to probe again on every return.
        if (granted[LauncherPermission.Widgets] == true) {
            map[LauncherPermission.Widgets] = true
        } else {
            canBindWidgets()?.let { map[LauncherPermission.Widgets] = it }
        }
        // Allowed on the welcome page, in Android's dialog or its settings: the search uses them right away.
        if (granted[LauncherPermission.Contacts] == false && map[LauncherPermission.Contacts] == true) {
            model.store.update { it.copy(searchContacts = true) }
        }
        granted = map
    }

    /** Whether widgets may be bound without asking; null if no app offers a widget to ask with. */
    private fun canBindWidgets(): Boolean? {
        val provider = model.widgetManager.installedProviders.firstOrNull() ?: return null
        val id = model.widgetHost.allocateAppWidgetId()
        return try {
            model.widgetManager.bindAppWidgetIdIfAllowed(id, provider.provider)
        } finally {
            model.widgetHost.deleteAppWidgetId(id)
        }
    }

    private fun requestPermission(permission: LauncherPermission) {
        when (permission) {
            LauncherPermission.Home -> {
                val roles = getSystemService(RoleManager::class.java)
                if (roles.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    requestHome.launch(roles.createRequestRoleIntent(RoleManager.ROLE_HOME))
                } else {
                    startOrLog(Intent(Settings.ACTION_HOME_SETTINGS))
                }
            }
            LauncherPermission.Widgets -> {
                val provider = model.widgetManager.installedProviders.firstOrNull() ?: return
                dropProbeWidget()
                probeWidgetId = model.widgetHost.allocateAppWidgetId()
                val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, probeWidgetId)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider)
                try {
                    requestWidgetBind.launch(intent)
                } catch (e: ActivityNotFoundException) {
                    Log.w(TAG, "No bind dialog", e)
                    dropProbeWidget()
                }
            }
            LauncherPermission.Location -> requestLocation(openSettingsIfBlocked = true) { granted ->
                refreshGranted()
                // The weather widget is already on the homescreen and waits for the location.
                if (granted) model.refreshWeather(setOf(WeatherPlace.Device))
            }
            LauncherPermission.Calendar -> requestCalendar.launch(android.Manifest.permission.READ_CALENDAR)
            LauncherPermission.Contacts -> requestContacts.launch(android.Manifest.permission.READ_CONTACTS)
            LauncherPermission.Notifications -> accessFlow.request()
            LauncherPermission.GoogleTasks -> GoogleTasksSignIn.start(
                this,
                onAsk = { requestTasks.launch(IntentSenderRequest.Builder(it).build()) },
                onSignedIn = ::onTasksSignedIn,
                onError = ::showTasksError,
            )
            LauncherPermission.Usage -> model.apps.openUsageAccessSettings()
        }
    }

    private fun dropProbeWidget() {
        if (probeWidgetId != -1) model.widgetHost.deleteAppWidgetId(probeWidgetId)
        probeWidgetId = -1
    }

    private fun finishOnboarding(useWallpaper: Boolean) {
        prefs.edit().putBoolean(KEY_ONBOARDED, true).apply()
        settingWallpaper = useWallpaper
        onboarding = false
        if (useWallpaper) model.scope.launch {
            val set = setDefaultWallpaper(applicationContext)
            settingWallpaper = false
            if (!set) {
                Toast.makeText(applicationContext, R.string.wallpaper_set_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun startOrLog(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "Cannot open $intent", e)
        }
    }

    override fun openSettings() = model.apps.openSettings()

    override fun authenticate(title: String, onSuccess: () -> Unit) = DeviceAuth.authenticate(this, title, onSuccess)

    override fun unlock(title: String, confirmText: String, onSuccess: () -> Unit) =
        DeviceAuth.unlock(this, title, confirmText, onSuccess)

    override fun openWallpaperPicker() =
        model.apps.openSettings(eu.clearlauncher.app.settings.SettingsActivity.SCREEN_WALLPAPER)

    companion object {
        private const val TAG = "MainActivity"
        private const val PREFS = "launcher"
        private const val KEY_ONBOARDED = "onboarded"
        private const val REQUEST_CONFIGURE = 11
        private const val REQUEST_RECONFIGURE = 12
    }
}
