package eu.clearlauncher.app.settings

import androidx.annotation.StringRes
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import eu.clearlauncher.app.R
import eu.clearlauncher.app.data.MAX_FONT_BYTES
import eu.clearlauncher.app.data.fontExtension
import eu.clearlauncher.app.data.fontName
import eu.clearlauncher.app.data.readLimited
import eu.clearlauncher.app.info.InfoScreen
import eu.clearlauncher.app.info.ThisApp
import eu.clearlauncher.app.model.AppFont
import eu.clearlauncher.app.model.OwnFont
import eu.clearlauncher.app.model.lookFiles
import eu.clearlauncher.app.model.photoFiles
import eu.clearlauncher.app.model.DEFAULT_PANEL_RADIUS
import eu.clearlauncher.app.model.DefaultAppearance
import eu.clearlauncher.app.model.GRID_COLUMNS
import eu.clearlauncher.app.model.GRID_ROWS
import eu.clearlauncher.app.model.DOCK_MARGIN_V_MAX
import eu.clearlauncher.app.model.MARGIN_MAX
import eu.clearlauncher.app.model.MARGIN_MIN
import eu.clearlauncher.app.model.MARGIN_STEP
import eu.clearlauncher.app.model.DEFAULT_DOCK_MARGINS
import eu.clearlauncher.app.model.DEFAULT_DRAWER_MARGINS
import eu.clearlauncher.app.model.DEFAULT_HOME_MARGINS
import eu.clearlauncher.app.model.Margins
import eu.clearlauncher.app.model.coerced
import eu.clearlauncher.app.model.coercedDock
import eu.clearlauncher.app.ui.FontSymbol
import eu.clearlauncher.app.ui.GridHint
import eu.clearlauncher.app.model.GlassKind
import eu.clearlauncher.app.model.GlassStyle
import eu.clearlauncher.app.model.DrawerBackground
import eu.clearlauncher.app.model.DrawerColor
import eu.clearlauncher.app.model.drawerGlass
import androidx.compose.runtime.SideEffect
import eu.clearlauncher.app.ui.glassActive
import eu.clearlauncher.app.model.usesGlass
import eu.clearlauncher.app.model.resetGlassLook
import eu.clearlauncher.app.text.date
import eu.clearlauncher.app.text.rememberAppText
import eu.clearlauncher.app.text.time
import eu.clearlauncher.app.ui.GlassFrame
import eu.clearlauncher.app.ui.ProvideGlass
import eu.clearlauncher.app.ui.GlassSymbol
import android.os.Build
import android.app.role.RoleManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.core.graphics.drawable.toBitmap
import eu.clearlauncher.app.ui.DockSymbol
import eu.clearlauncher.app.ui.DrawerSymbol
import eu.clearlauncher.app.ui.FolderSymbol
import eu.clearlauncher.app.ui.ShapesSymbol
import eu.clearlauncher.app.ui.WallpaperSymbol
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import eu.clearlauncher.app.ui.BackupSymbol
import eu.clearlauncher.app.ui.PhoneSymbol
import eu.clearlauncher.app.data.AppIcon
import eu.clearlauncher.app.ui.LocalWallpaperColor
import eu.clearlauncher.app.ui.rememberWallpaperColor
import eu.clearlauncher.app.ui.theme.rememberAppFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.clearlauncher.app.ClearLauncherApp
import eu.clearlauncher.app.data.UnsplashClient
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import eu.clearlauncher.app.DeviceAuth
import eu.clearlauncher.app.data.AppInfo
import eu.clearlauncher.app.model.Appearance
import eu.clearlauncher.app.model.DockStyle
import eu.clearlauncher.app.model.DrawerStyle
import eu.clearlauncher.app.model.DrawerSort
import eu.clearlauncher.app.model.FolderPreview
import eu.clearlauncher.app.model.FolderStyle
import eu.clearlauncher.app.model.GlobalIcons
import eu.clearlauncher.app.model.IconBackground
import eu.clearlauncher.app.model.MAX_PANEL_RADIUS
import eu.clearlauncher.app.model.MAX_FOLDER_COLUMNS
import eu.clearlauncher.app.model.MIN_PANEL_RADIUS
import eu.clearlauncher.app.model.panelRadius
import eu.clearlauncher.app.model.MIN_FOLDER_COLUMNS
import eu.clearlauncher.app.model.PanelColor
import eu.clearlauncher.app.model.IconShape
import eu.clearlauncher.app.model.Layout
import eu.clearlauncher.app.model.MAX_GRID
import eu.clearlauncher.app.model.MAX_ICON_PERCENT
import eu.clearlauncher.app.model.MIN_GRID
import eu.clearlauncher.app.model.MIN_ICON_PERCENT
import eu.clearlauncher.app.model.drawerStyle
import eu.clearlauncher.app.model.drawerLabelStyle
import eu.clearlauncher.app.model.hideInDrawer
import eu.clearlauncher.app.model.makeSecret
import eu.clearlauncher.app.model.resetDockLook
import eu.clearlauncher.app.model.resetDrawer
import eu.clearlauncher.app.model.resetDrawerLook
import eu.clearlauncher.app.model.resetFolderLook
import eu.clearlauncher.app.model.resetGlobalIcons
import eu.clearlauncher.app.model.resetHomeLook
import eu.clearlauncher.app.model.resetAppearance
import eu.clearlauncher.app.model.revealSecret
import eu.clearlauncher.app.model.showInDrawer
import eu.clearlauncher.app.model.withGlobalIcons
import eu.clearlauncher.app.model.withGridFrom
import eu.clearlauncher.app.ui.AppIconImage
import eu.clearlauncher.app.ui.DrawerPreview
import eu.clearlauncher.app.ui.FolderSettingsPreview
import eu.clearlauncher.app.ui.HomePreview
import eu.clearlauncher.app.ui.IconsPreview
import eu.clearlauncher.app.ui.LocalPreviewWallpaper
import eu.clearlauncher.app.ui.ProvideWallpaperShade
import eu.clearlauncher.app.ui.centerWallpaper
import eu.clearlauncher.app.ui.rememberWallpaper
import eu.clearlauncher.app.data.WallpaperCopy
import eu.clearlauncher.app.data.effectiveSearchContacts
import eu.clearlauncher.app.notify.effectiveDots
import eu.clearlauncher.app.ui.AccessFlow
import eu.clearlauncher.app.data.WallpaperState
import eu.clearlauncher.app.wallpaper.takeWallpaper
import eu.clearlauncher.app.ui.LocalLauncherModel
import eu.clearlauncher.app.ui.rememberIconShape
import eu.clearlauncher.app.ui.theme.ClearTheme
import eu.clearlauncher.app.ui.theme.clearChipColors
import eu.clearlauncher.app.ui.theme.quietSwitchColors

internal enum class Screen(@param:StringRes val title: Int) {
    Main(R.string.settings),
    Wallpaper(R.string.wallpaper),
    Font(R.string.font),
    Look(R.string.look),
    Agenda(R.string.agenda),
    HiddenApps(R.string.apps_hide),
    SecretApps(R.string.apps_private),
    Backup(R.string.backup),
    AppIcon(R.string.app_icon),
    Info(R.string.info_page_title),
}

/** [tab] is the short name in the area switch, where four long names do not fit. */
internal enum class Area(@param:StringRes val tab: Int, val accent: Accent) {
    Icons(R.string.icons, Accent.Orange),
    Home(R.string.tab_home, Accent.Blue),
    Dock(R.string.dock, Accent.Cyan),
    Folder(R.string.folders, Accent.Yellow),
    Drawer(R.string.tab_drawer, Accent.Purple),
    Glass(R.string.glass, Accent.Teal);

    /** The same symbol as the area's entry on the main page. */
    val symbol: ImageVector
        get() = when (this) {
            Icons -> ShapesSymbol
            Home -> androidx.compose.material.icons.Icons.Outlined.Home
            Dock -> DockSymbol
            Folder -> FolderSymbol
            Drawer -> DrawerSymbol
            Glass -> GlassSymbol
        }
}

/**
 * clearlauncher's settings. "Homescreen" and "App-Drawer" open one page with a live
 * preview on top (the real wallpaper shows through) and the settings of the chosen area below.
 */
class SettingsActivity : ComponentActivity() {
    companion object {
        /** Intent extra naming the page to open, e.g. [SCREEN_WALLPAPER]. */
        const val EXTRA_SCREEN = "screen"
        const val SCREEN_WALLPAPER = "wallpaper"
        const val SCREEN_AGENDA = "agenda"
        /** "Darstellung" on the folders' tab, from a folder's menu. */
        const val SCREEN_FOLDER_LOOK = "folder_look"
        /** "Alle Apps" on the Look page, from the drawer's menu. */
        const val SCREEN_DRAWER_LOOK = "drawer_look"
        /** The list "Apps ausblenden", from the drawer's menu. */
        const val SCREEN_HIDDEN_APPS = "hidden_apps"
        /** Intent extra naming a [SettingId] (by name): opens its page and tab, the row scrolls into view and lights up. */
        const val EXTRA_SETTING = "setting"
        private const val STATE_SCREEN = "state_screen"
        private const val STATE_DIRECT = "state_direct"
        private const val STATE_QUERY = "state_query"
        private const val STATE_QUERY_BEFORE = "state_query_before"
        private const val STATE_UNLOCKED = "state_unlocked"
        private const val STATE_EXTERNAL = "state_external"
        private const val STATE_TOKEN = "state_token"
        private const val STATE_SCREEN_OFFS = "state_screen_offs"
    }

    private val model get() = (application as ClearLauncherApp).model
    private var screen by mutableStateOf(Screen.Main)
    private var area by mutableStateOf(Area.Home)
    /** Changes on every return to the settings, so granted rights are checked again. */
    private var resumed by mutableStateOf(0)
    /** Opened straight on a page from the homescreen menu; back then leaves the settings. */
    private var openedDirectly = false
    /** Text in the main page's search field. */
    private var searchQuery by mutableStateOf("")
    /** The search to show again on going back, after a result led to a row of the main page itself. */
    private var queryBeforeJump by mutableStateOf<String?>(null)
    /** Where back leads from the private apps: the drawer's page, or the search results that led there. */
    private var secretBack = Screen.Look
    private val jump = SettingJump()
    /** A backup read from a file, waiting for the user to confirm the restore. */
    private var pendingRestore by mutableStateOf<eu.clearlauncher.app.model.Backup?>(null)
    /** The confirmation of "Reset appearance" on the main page is open. */
    private var confirmResetAppearance by mutableStateOf(false)
    /** Unlocked since the settings opened; locked settings start locked every time (see [relock]). */
    private var unlocked by mutableStateOf(false)
    private val relock = SettingsRelock()

    /** Whether the settings lock holds right now: every writer below does nothing then. */
    private fun locked() = model.locks.settingsLocked.value && !unlocked

    /** [DeviceAuth.authenticate]; its prompt does not lock the settings again (without a device lock it only shows a hint). */
    private fun authenticate(title: String, onSuccess: () -> Unit) {
        externalIfDeviceSecure()
        DeviceAuth.authenticate(this, title, onSuccess)
    }

    /** Android's own lock screen covers the settings only with a device lock; without one only a dialog of ours opens. */
    private fun externalIfDeviceSecure() {
        if (getSystemService(android.app.KeyguardManager::class.java).isDeviceSecure) relock.externalStarted()
    }

    /** When the last unlock was asked for: a tap seen by both a grey row and its control asks once. */
    private var unlockAskedAt = 0L

    private fun requestUnlock() {
        val now = android.os.SystemClock.uptimeMillis()
        if (now - unlockAskedAt < 700) return
        unlockAskedAt = now
        // Android's own screen for the device credential must not lock again.
        externalIfDeviceSecure()
        DeviceAuth.unlock(this, getString(R.string.unlock_settings), getString(R.string.unlock_settings_confirm)) {
            unlocked = true
        }
    }

    /** [action] while unlocked, otherwise the request to unlock (the tap itself changes nothing). */
    private inline fun unlessLocked(action: () -> Unit) {
        if (locked()) requestUnlock() else action()
    }

    /** Screen off locks the settings again, also while a screen they opened themselves lies over them. */
    private val screenOff = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context, intent: Intent) {
            relock.screenOff()
            unlocked = false
        }
    }

    private val createBackup = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null || locked()) return@registerForActivityResult
        val app = applicationContext
        model.scope.launch {
            val ok = model.backup.export(uri)
            Toast.makeText(app, if (ok) R.string.backup_saved else R.string.backup_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private val openBackup = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null || locked()) return@registerForActivityResult
        val app = applicationContext
        model.scope.launch {
            val backup = model.backup.read(uri)
            if (backup == null) {
                Toast.makeText(app, R.string.backup_invalid, Toast.LENGTH_LONG).show()
            } else {
                pendingRestore = backup
            }
        }
    }

    private val openFont = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null || locked()) return@registerForActivityResult
        val app = applicationContext
        model.scope.launch {
            val problem = chooseOwnFont(app, uri)
            if (problem != null) Toast.makeText(app, problem, Toast.LENGTH_LONG).show()
        }
    }

    /** Copies the font in [uri] and chooses it; returns the message if that is not possible. */
    private suspend fun chooseOwnFont(app: android.content.Context, uri: Uri): Int? {
        val read = withContext(Dispatchers.IO) {
            runCatching { app.contentResolver.openInputStream(uri)?.use { readLimited(it, MAX_FONT_BYTES) ?: return@withContext null } }
                .onFailure { Log.w("SettingsActivity", "Cannot read the font", it) }
                .getOrNull() ?: ByteArray(0)
        } ?: return R.string.font_too_large
        val file = fontExtension(read)?.let { model.lookFiles.save(read, it) } ?: return R.string.font_invalid
        val name = withContext(Dispatchers.IO) {
            runCatching {
                app.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { if (it.moveToFirst()) it.getString(0) else null }
            }.getOrNull().orEmpty()
        }
        updateAppearance { it.copy(font = AppFont.Own, ownFont = OwnFont(file, fontName(name))) }
        model.lookFiles.done(setOf(file))
        return null
    }

    private fun pickFont() = unlessLocked {
        try {
            // Many file apps know no type for fonts, so any other kind of file can be picked too and is then refused.
            openFont.launch(
                arrayOf("font/*", "application/x-font-ttf", "application/x-font-otf", "application/vnd.ms-opentype", "application/octet-stream"),
            )
            relock.externalStarted()
        } catch (e: android.content.ActivityNotFoundException) {
            Log.w("SettingsActivity", "No document app for the font", e)
            Toast.makeText(this, R.string.font_invalid, Toast.LENGTH_SHORT).show()
        }
    }

    /** The contacts were asked for; also counts if they are then allowed in Android's settings. */
    private var contactsWanted = false
    private val requestContacts = registerForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        // Here and not only in onResume: the wish is forgotten if the dialog outlived a rotation.
        if (allowed) {
            contactsWanted = false
            update { it.copy(searchContacts = true) }
        }
        // Denied without a dialog: Android stopped asking. Only the app's settings can grant it now.
        if (!allowed && !shouldShowRequestPermissionRationale(android.Manifest.permission.READ_CONTACTS)) {
            startExternal(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$packageName")))
        }
    }

    private fun setSearchContacts(on: Boolean) {
        contactsWanted = on && !model.contacts.hasPermission()
        if (contactsWanted) {
            requestContacts.launch(android.Manifest.permission.READ_CONTACTS)
            relock.externalStarted()
        } else {
            update { it.copy(searchContacts = on) }
        }
    }

    private val accessFlow = AccessFlow(this, { model.notifications }, { relock.externalStarted() }) {
        update { it.copy(notificationDots = true) }
    }

    private fun setNotificationDots(on: Boolean) =
        if (on) accessFlow.request() else update { it.copy(notificationDots = false) }

    private val wallpapers: WallpaperBrowser by viewModels {
        viewModelFactory { initializer { WallpaperBrowser(UnsplashClient(OkHttpClient())) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        androidx.core.content.ContextCompat.registerReceiver(
            this, screenOff, android.content.IntentFilter(Intent.ACTION_SCREEN_OFF), androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        val requestedSetting = SettingId.entries.find { it.name == intent.getStringExtra(EXTRA_SETTING) }
        if (savedInstanceState != null) {
            screen = savedInstanceState.getString(STATE_SCREEN)?.let { name -> Screen.entries.find { it.name == name } } ?: Screen.Main
            openedDirectly = savedInstanceState.getBoolean(STATE_DIRECT)
            searchQuery = savedInstanceState.getString(STATE_QUERY).orEmpty()
            queryBeforeJump = savedInstanceState.getString(STATE_QUERY_BEFORE)
            // Recreated (rotation, dark mode, theme after a wallpaper change) while in front or under a
            // screen they opened: they stay unlocked and take its result. Not after a screen off since
            // the state was saved (it is saved only once, at the stop), nor after Android ended the app.
            val saved = SavedUnlock(
                unlocked = savedInstanceState.getBoolean(STATE_UNLOCKED),
                external = savedInstanceState.getBoolean(STATE_EXTERNAL),
                token = savedInstanceState.getLong(STATE_TOKEN),
                screenOffs = savedInstanceState.getInt(STATE_SCREEN_OFFS, -1),
            ).takeIf { savedInstanceState.containsKey(STATE_TOKEN) }
            val offs = model.screenOffs
            unlocked = restoredUnlocked(saved, offs.token, offs.count)
            if (trustedUnlock(saved, offs.token, offs.count)?.external == true) relock.externalStarted()
        } else if (intent.getStringExtra(EXTRA_SCREEN) == SCREEN_WALLPAPER) {
            screen = Screen.Wallpaper
            openedDirectly = true
        } else if (intent.getStringExtra(EXTRA_SCREEN) == SCREEN_AGENDA) {
            screen = Screen.Agenda
            openedDirectly = true
        } else if (intent.getStringExtra(EXTRA_SCREEN) == SCREEN_FOLDER_LOOK) {
            screen = Screen.Look
            area = Area.Folder
            openedDirectly = true
        } else if (intent.getStringExtra(EXTRA_SCREEN) == SCREEN_DRAWER_LOOK) {
            screen = Screen.Look
            area = Area.Drawer
            openedDirectly = true
        } else if (intent.getStringExtra(EXTRA_SCREEN) == SCREEN_HIDDEN_APPS) {
            screen = Screen.HiddenApps
            openedDirectly = true
        } else if (requestedSetting != null) {
            val id = requestedSetting
            id.area?.let { area = it }
            if (!id.page) jump.target = id
            screen = id.screen
            openedDirectly = true
        }
        setContent {
            val scope = rememberCoroutineScope()
            val lockOn by model.locks.settingsLocked.collectAsState()
            val lock = remember(lockOn, unlocked) {
                SettingsLockState(lockOn && !unlocked, relock::externalStarted, ::requestUnlock)
            }
            ClearTheme(font = rememberAppFont(model)) {
                CompositionLocalProvider(
                    LocalLauncherModel provides model,
                    LocalWallpaperColor provides rememberWallpaperColor(),
                    LocalSettingJump provides jump,
                    LocalSettingsLock provides lock,
                ) {
                    BackHandler(screen != Screen.Main || queryBeforeJump != null || searchQuery.isNotEmpty()) { back() }
                    // A row that never appears (e.g. not shown any more) must not light up later.
                    LaunchedEffect(jump.target) {
                        if (jump.target != null) {
                            delay(2000)
                            jump.target = null
                        }
                    }
                    accessFlow.Dialogs()
                    when (screen) {
                        Screen.Main -> ListScreen(Screen.Main) { MainSettings(it) }
                        Screen.Wallpaper -> {
                            val photo = wallpapers.selected
                            if (photo != null) {
                                WallpaperPhotoView(photo, wallpapers, scope)
                            } else {
                                ListScreen(Screen.Wallpaper) { WallpaperSettings(it, wallpapers, scope, ::openOtherWallpapers) }
                            }
                        }
                        Screen.Font -> FontScreen()
                        Screen.Look -> LookScreen()
                        Screen.Agenda -> ListScreen(Screen.Agenda) { AgendaSettings(it, resumed) }
                        Screen.HiddenApps -> ListScreen(Screen.HiddenApps) { HiddenAppsSettings(it) }
                        Screen.SecretApps -> ListScreen(Screen.SecretApps) { SecretAppsSettings(it) }
                        Screen.Backup -> ListScreen(Screen.Backup) { BackupSettings(it) }
                        Screen.AppIcon -> ListScreen(Screen.AppIcon) { AppIconSettings(it) }
                        // Its links open like the settings' own: the settings stay unlocked meanwhile.
                        Screen.Info -> CompositionLocalProvider(LocalUriHandler provides uriHandler) { InfoScreen(ThisApp, onBack = ::back) }
                    }
                }
            }
        }
    }

    private fun back() {
        jump.target = null
        // Coming back from another page: a search kept from a jump on the main page is over.
        if (screen != Screen.Main) queryBeforeJump = null
        screen = when (screen) {
            Screen.Main -> {
                val before = queryBeforeJump
                when {
                    // A search result led to a row of this page: back shows the results again.
                    before != null -> searchQuery = before
                    // Back on the results clears the search before it leaves the settings.
                    searchQuery.isNotEmpty() -> searchQuery = ""
                    else -> return finish()
                }
                queryBeforeJump = null
                return
            }
            Screen.Wallpaper -> when {
                wallpapers.selected != null -> {
                    wallpapers.selected = null
                    return
                }
                // Back from the hits goes to the categories first, not out of the wallpaper settings.
                wallpapers.searching -> {
                    wallpapers.closeSearch()
                    return
                }
                openedDirectly -> return finish()
                else -> Screen.Main
            }
            Screen.Look -> if (openedDirectly) return finish() else Screen.Main
            Screen.Font -> Screen.Main
            Screen.Backup -> Screen.Main
            Screen.AppIcon -> Screen.Main
            Screen.Info -> Screen.Main
            Screen.Agenda -> if (openedDirectly) return finish() else Screen.Main
            Screen.HiddenApps -> if (openedDirectly) return finish() else Screen.Look
            Screen.SecretApps -> secretBack
        }
    }

    /** Leads from a search result to its page and area; the row there scrolls into view and lights up. */
    private fun openSetting(id: SettingId) {
        if (id == SettingId.AppsPrivate) {
            // The same way as from the drawer's page: the private apps need the device lock.
            authenticate(getString(R.string.private_apps)) {
                secretBack = Screen.Main
                screen = Screen.SecretApps
            }
            return
        }
        id.area?.let { area = it }
        if (!id.page) jump.target = id
        if (id.screen == Screen.Main) {
            queryBeforeJump = searchQuery
            searchQuery = ""
        }
        screen = id.screen
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        centerWallpaper()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // The secret apps need the device lock again, so they are not restored.
        outState.putString(STATE_SCREEN, (if (screen == Screen.SecretApps) secretBack else screen).name)
        outState.putBoolean(STATE_DIRECT, openedDirectly)
        outState.putString(STATE_QUERY, searchQuery)
        outState.putString(STATE_QUERY_BEFORE, queryBeforeJump)
        outState.putBoolean(STATE_UNLOCKED, unlocked)
        outState.putBoolean(STATE_EXTERNAL, relock.externalPending)
        outState.putLong(STATE_TOKEN, model.screenOffs.token)
        outState.putInt(STATE_SCREEN_OFFS, model.screenOffs.count)
    }

    /** The system's choice of wallpaper apps: own photos, live wallpapers, the phone's styles. */
    private fun openOtherWallpapers() = unlessLocked {
        try {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), getString(R.string.wallpaper)))
            // Only after a successful start: if nothing opened, the next stop must lock again.
            relock.externalStarted()
        } catch (e: android.content.ActivityNotFoundException) {
            Log.w("SettingsActivity", "No wallpaper picker", e)
        }
    }

    override fun onResume() {
        super.onResume()
        relock.onResume()
        model.dropDotsWithoutAccess()
        resumed++
        if (contactsWanted && model.contacts.hasPermission()) {
            contactsWanted = false
            update { it.copy(searchContacts = true) }
        }
        model.scope.launch { WallpaperCopy.refresh(applicationContext) }
        model.scope.launch { model.updates?.check() }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Back from the unlock prompt, which does not always pause the settings: the next stop locks again.
        if (hasFocus) relock.onResume()
    }

    override fun onDestroy() {
        unregisterReceiver(screenOff)
        super.onDestroy()
    }

    override fun onStop() {
        super.onStop()
        // The list of secret apps needs the device lock again after leaving.
        if (screen == Screen.SecretApps) screen = secretBack
        // Left on one's own (Home, another app, screen off): locked again on coming back.
        // Not for a rotation or a light/dark switch: the settings come straight back (state saved right after).
        if (!isChangingConfigurations && relock.onStop()) unlocked = false
    }

    /** Every change of the layout from the settings; nothing while they are locked. */
    private fun update(change: (Layout) -> Layout) {
        if (locked()) return
        model.store.update(change)
    }

    private fun updateAppearance(change: (Appearance) -> Appearance) =
        update { it.copy(appearance = change(it.appearance)) }

    /** Opens another app's or Android's screen; the settings stay unlocked meanwhile. */
    private fun startExternal(intent: Intent) {
        startActivity(intent)
        // After the start: one that fails (no app for it) must leave the next stop locking again.
        relock.externalStarted()
    }

    /** Takes a new copy of the wallpaper for glass: a change, so not while locked. */
    private fun takeWallpaperCopy() = unlessLocked {
        takeWallpaper()
        relock.externalStarted()
    }

    /**
     * Large title that shrinks into the bar on scrolling, like Smart Launcher's settings:
     * the main page shows the app's icon beside it, the other pages a back arrow above it.
     */
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun ListScreen(screen: Screen, content: @Composable (PaddingValues) -> Unit) {
        val colors = MaterialTheme.colorScheme
        val barColors = TopAppBarDefaults.topAppBarColors(
            containerColor = colors.surface,
            scrolledContainerColor = colors.surfaceContainer,
        )
        // The main page has no back arrow: one row with the big title right below the status bar.
        val main = screen == Screen.Main
        val scroll = if (main) TopAppBarDefaults.pinnedScrollBehavior() else TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
        Scaffold(
            modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
            topBar = {
              Column {
                if (main) {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AppLogo()
                                Spacer(Modifier.width(16.dp))
                                Text(stringResource(screen.title), maxLines = 1, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                            }
                        },
                        actions = {
                            IconButton(onClick = { this@SettingsActivity.screen = Screen.Info }) {
                                Icon(painterResource(R.drawable.info_page_info), stringResource(R.string.info_page_title))
                            }
                        },
                        colors = barColors,
                        expandedHeight = 88.dp,
                        scrollBehavior = scroll,
                    )
                } else {
                    LargeTopAppBar(
                        title = { Text(stringResource(screen.title), maxLines = 1, fontWeight = FontWeight.SemiBold) },
                        navigationIcon = {
                            IconButton(onClick = ::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                        },
                        colors = barColors,
                        expandedHeight = 128.dp,
                        scrollBehavior = scroll,
                    )
                }
                SettingsLockedBanner(Modifier.background(colors.surface))
              }
            },
            content = content,
        )
    }

    @Composable
    private fun AppLogo() {
        val logo = remember {
            packageManager.getApplicationIcon(packageName).toBitmap(144, 144).asImageBitmap()
        }
        Image(logo, contentDescription = null, modifier = Modifier.size(36.dp))
    }

    @Composable
    private fun MainSettings(padding: PaddingValues) {
        val layout by model.store.layout.collectAsState()
        val isDefault = remember(resumed) {
            getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)
        }
        Column(Modifier.fillMaxSize().padding(padding).settingViewport().verticalScroll(rememberScrollState())) {
            SettingSearchField(searchQuery) {
                searchQuery = it
                queryBeforeJump = null
            }
            if (searchQuery.isNotBlank()) {
                val status by WallpaperCopy.status.collectAsState()
                // Like the appearance page: glass only shows with a copy of the wallpaper.
                val glassShown = layout.appearance.glass.kind != GlassKind.Off && status?.state == WallpaperState.Current
                val resources = LocalResources.current
                val entries = remember(layout, glassShown, resources) {
                    settingEntries(layout, glassShown, updateCheck = model.updates != null) { resources.getString(it) }
                }
                SettingResults(remember(entries, searchQuery) { searchSettings(entries, searchQuery) }, ::openSetting)
                return@Column
            }
            if (!isDefault) {
                DefaultLauncherCard {
                    try {
                        startExternal(Intent(Settings.ACTION_HOME_SETTINGS))
                    } catch (e: android.content.ActivityNotFoundException) {
                        Log.w("SettingsActivity", "No home settings", e)
                    }
                }
            }
            model.updates?.let { updates ->
                val release by updates.available.collectAsState()
                release?.let { UpdateCard(it.version) { openUrl(getString(R.string.update_url)) } }
            }
            NavigationRow(stringResource(R.string.wallpaper), stringResource(R.string.settings_wallpaper_summary), WallpaperSymbol, Accent.Green) {
                screen = Screen.Wallpaper
            }
            NavigationRow(stringResource(R.string.agenda), stringResource(R.string.settings_agenda_summary), Icons.Outlined.DateRange, Accent.Red) {
                screen = Screen.Agenda
            }
            NavigationRow(stringResource(R.string.font), layout.appearance.fontTitle(), FontSymbol, Accent.Pink) {
                screen = Screen.Font
            }
            NavigationRow(stringResource(R.string.icons), iconsSummary(layout), ShapesSymbol, Accent.Orange) {
                area = Area.Icons
                screen = Screen.Look
            }
            NavigationRow(stringResource(R.string.homescreen), homeSummary(layout), Icons.Outlined.Home, Accent.Blue) {
                area = Area.Home
                screen = Screen.Look
            }
            NavigationRow(stringResource(R.string.dock), dockSummary(layout), DockSymbol, Accent.Cyan) {
                area = Area.Dock
                screen = Screen.Look
            }
            NavigationRow(stringResource(R.string.folders), folderSummary(layout), FolderSymbol, Accent.Yellow) {
                area = Area.Folder
                screen = Screen.Look
            }
            NavigationRow(stringResource(R.string.app_drawer), drawerSummary(layout), DrawerSymbol, Accent.Purple) {
                area = Area.Drawer
                screen = Screen.Look
            }
            NavigationRow(stringResource(R.string.glass), glassSummary(layout), GlassSymbol, Accent.Teal) {
                area = Area.Glass
                screen = Screen.Look
            }
            NavigationRow(
                stringResource(R.string.reset_look), stringResource(R.string.reset_all_look_summary), EraserSymbol, Accent.Orange,
                Modifier.settingAnchor(SettingId.ResetAppearance).lockable(),
            ) { unlessLocked { confirmResetAppearance = true } }
            SectionDivider()
            SectionHeader(stringResource(R.string.locks))
            val homeLocked by model.locks.homeLocked.collectAsState()
            SwitchRow(
                stringResource(R.string.lock_home), stringResource(R.string.lock_home_summary), homeLocked, Icons.Outlined.Lock,
                Modifier.settingAnchor(SettingId.LockHome),
            ) { on ->
                // A settings control like any other: locked with the settings.
                if (locked()) return@SwitchRow
                // Locking needs no question; unlocking asks for the device lock (or, without one, asks once).
                if (on) {
                    model.lockHome()
                } else {
                    externalIfDeviceSecure()
                    DeviceAuth.unlock(this@SettingsActivity, getString(R.string.unlock_home), getString(R.string.unlock_home_confirm)) {
                        model.locks.setHomeLocked(false)
                    }
                }
            }
            val settingsLockOn by model.locks.settingsLocked.collectAsState()
            SwitchRow(
                stringResource(R.string.lock_settings), stringResource(R.string.lock_settings_summary), settingsLockOn, Icons.Outlined.Lock,
                Modifier.settingAnchor(SettingId.LockSettings),
            ) { on ->
                // Locking works at once, also right after unlocking; switching off only while unlocked
                // (while locked the row is grey and a tap asks for unlocking first).
                if (on) {
                    unlocked = false
                    model.locks.setSettingsLocked(true)
                } else if (!locked()) {
                    model.locks.setSettingsLocked(false)
                }
            }
            Hint(stringResource(R.string.locks_hint))
            SectionDivider()
            NavigationRow(stringResource(R.string.backup), stringResource(R.string.backup_summary), BackupSymbol, Accent.Pink) {
                screen = Screen.Backup
            }
            val appIcon = remember(screen) { AppIcon.current(this@SettingsActivity) }
            NavigationRow(stringResource(R.string.app_icon), stringResource(appIcon.label), PhoneSymbol, Accent.Blue) {
                screen = Screen.AppIcon
            }
            model.updates?.let { updates ->
                val enabled by updates.enabled.collectAsState()
                SectionDivider()
                SwitchRow(
                    stringResource(R.string.update_check), stringResource(R.string.update_check_summary), enabled, Icons.Outlined.Refresh,
                    Modifier.settingAnchor(SettingId.UpdateCheck),
                ) { on ->
                    if (locked()) return@SwitchRow
                    updates.setEnabled(on)
                    if (on) model.scope.launch { updates.check() }
                }
            }
        }
        if (confirmResetAppearance) {
            ConfirmDialog(
                title = stringResource(R.string.reset_all_look_title),
                text = stringResource(R.string.reset_all_look_text),
                onDismiss = { confirmResetAppearance = false },
            ) { update { it.resetAppearance() } }
        }
    }

    private val uriHandler = object : UriHandler {
        override fun openUri(uri: String) = openUrl(uri)
    }

    private fun openUrl(url: String) {
        try {
            startExternal(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: android.content.ActivityNotFoundException) {
            Log.w("SettingsActivity", "No browser for $url", e)
        }
    }

    @Composable
    private fun BackupSettings(padding: PaddingValues) {
        val last by model.backup.lastBackup.collectAsState()
        Column(Modifier.fillMaxSize().padding(padding).settingViewport().verticalScroll(rememberScrollState())) {
            NavigationRow(
                stringResource(R.string.backup_save),
                if (last == 0L) stringResource(R.string.backup_none) else stringResource(R.string.backup_last, backupTime(last)),
                modifier = Modifier.settingAnchor(SettingId.BackupSave).lockable(),
            ) {
                unlessLocked {
                    try {
                        createBackup.launch(model.backup.suggestedFileName())
                        relock.externalStarted()
                    } catch (e: android.content.ActivityNotFoundException) {
                        Log.w("SettingsActivity", "No document app for the backup", e)
                        Toast.makeText(this@SettingsActivity, R.string.backup_failed, Toast.LENGTH_SHORT).show()
                    }
                }
            }
            val layout by model.store.layout.collectAsState()
            if (layout.photoFiles().isNotEmpty()) Hint(stringResource(R.string.backup_photos))
            if (layout.lookFiles().isNotEmpty()) Hint(stringResource(R.string.backup_look_files))
            NavigationRow(stringResource(R.string.restore), stringResource(R.string.restore_summary), modifier = Modifier.settingAnchor(SettingId.BackupRestore).lockable()) {
                unlessLocked {
                    try {
                        openBackup.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
                        relock.externalStarted()
                    } catch (e: android.content.ActivityNotFoundException) {
                        Log.w("SettingsActivity", "No document app for the restore", e)
                        Toast.makeText(this@SettingsActivity, R.string.backup_failed, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
        pendingRestore?.takeUnless { locked() }?.let { backup ->
            ConfirmDialog(
                title = stringResource(R.string.restore_title),
                text = stringResource(R.string.restore_text, backupTime(backup.createdAt)),
                confirmLabel = stringResource(R.string.restore),
                onDismiss = { pendingRestore = null },
            ) {
                if (locked()) return@ConfirmDialog
                val app = applicationContext
                model.scope.launch {
                    val message = model.backup.restore(backup)
                    Toast.makeText(app, message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    /** clearlauncher's own icon in app drawers (2026-12-17): four variants, one chosen. */
    @Composable
    private fun AppIconSettings(padding: PaddingValues) {
        var current by remember { mutableStateOf(AppIcon.current(this)) }
        Column(Modifier.fillMaxSize().padding(padding).settingViewport().verticalScroll(rememberScrollState())) {
            AppIconPicker(current, Modifier.settingAnchor(SettingId.AppIconChoice)) { chosen ->
                if (chosen != current) {
                    AppIcon.choose(applicationContext, chosen)
                    current = chosen
                }
            }
            Hint(stringResource(R.string.app_icon_hint))
        }
    }

    /** Shown while another launcher is the default; opens the system's choice of home app. */
    @Composable
    private fun DefaultLauncherCard(onClick: () -> Unit) {
        val colors = MaterialTheme.colorScheme
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surfaceContainerHigh)
                .clickable(onClick = onClick)
                .padding(start = 24.dp, end = 16.dp, top = 18.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.settings_set_default),
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(12.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = colors.onSurface)
        }
    }

    /** Shown when clearlauncher.eu has a newer version; opens the download page. */
    @Composable
    private fun UpdateCard(version: String, onClick: () -> Unit) {
        val colors = MaterialTheme.colorScheme
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(colors.primaryContainer)
                .clickable(onClick = onClick)
                .padding(start = 24.dp, end = 16.dp, top = 18.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.update_available), style = MaterialTheme.typography.titleMedium, color = colors.onPrimaryContainer)
                Text(
                    stringResource(R.string.update_available_summary, version),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onPrimaryContainer,
                )
            }
            Spacer(Modifier.width(12.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = colors.onPrimaryContainer)
        }
    }

    @Composable
    private fun iconsSummary(layout: Layout): String {
        val icons = layout.appearance.icons
        val labels = if (icons.labels) stringResource(R.string.summary_with_labels) else stringResource(R.string.summary_without_labels)
        return stringResource(R.string.summary_icons, icons.sizePercent, stringResource(icons.shape.label), labels)
    }

    @Composable
    private fun homeSummary(layout: Layout) =
        stringResource(
            R.string.summary_home,
            layout.columns,
            layout.rows,
            layout.appearance.home.sizePercent,
            stringResource(layout.appearance.iconShape.label),
        )

    @Composable
    private fun dockSummary(layout: Layout): String {
        val dock = layout.appearance.dock
        if (!dock.enabled) return stringResource(R.string.off)
        return stringResource(if (dock.background) R.string.summary_dock_background else R.string.summary_dock, layout.dock.size)
    }

    @Composable
    private fun folderSummary(layout: Layout): String {
        val folder = layout.appearance.folder
        return stringResource(R.string.summary_folder, stringResource(folder.preview.label), folder.columns)
    }

    @Composable
    private fun glassSummary(layout: Layout): String {
        val glass = layout.appearance.glass
        return if (glass.kind == GlassKind.Off) stringResource(R.string.off) else stringResource(R.string.summary_glass, stringResource(glass.kind.label), glass.blurPercent)
    }

    @Composable
    private fun drawerSummary(layout: Layout): String {
        val a = layout.appearance
        val grid = if (a.drawerSameAsHome) stringResource(R.string.like_homescreen) else stringResource(R.string.summary_drawer, a.drawer.columns, a.drawer.icons.sizePercent)
        return if (layout.drawerHidden.isEmpty()) grid else stringResource(R.string.summary_drawer_hidden, grid, layout.drawerHidden.size)
    }

    /** Preview on the wallpaper, area switch and the settings of that area. */
    @Composable
    private fun LookScreen() {
        val layout by model.store.layout.collectAsState()
        // Grid changes always start from the layout as it was when the page opened,
        // so trying a smaller grid and going back puts every item back in its place.
        val base = remember { model.store.layout.value }
        val colors = MaterialTheme.colorScheme
        // Grid lines in the preview while a setting that moves the grid is adjusted, and a moment after.
        val gridHint = remember { GridHint() }
        // The hint is the only state; the clock only makes the lines go out once the hold is over.
        var gridClock by remember { mutableLongStateOf(0L) }
        LaunchedEffect(gridHint.stamp) {
            gridClock = android.os.SystemClock.uptimeMillis()
            delay(gridHint.holdMillis)
            gridClock = android.os.SystemClock.uptimeMillis()
        }
        val gridLines = gridHint.visible(gridClock)
        var confirmLookReset by remember { mutableStateOf(false) }
        if (confirmLookReset) {
            val text = when (area) {
                Area.Icons -> R.string.reset_icons
                Area.Home -> R.string.reset_home
                Area.Dock -> R.string.reset_dock
                Area.Folder -> R.string.reset_folder
                Area.Drawer -> R.string.reset_drawer
                Area.Glass -> R.string.reset_glass
            }
            ConfirmDialog(
                title = stringResource(R.string.reset_look_title, stringResource(area.tab)),
                text = stringResource(text),
                onDismiss = { confirmLookReset = false },
            ) {
                update {
                    when (area) {
                        Area.Icons -> it.resetGlobalIcons()
                        Area.Home -> it.resetHomeLook(base)
                        Area.Dock -> it.resetDockLook(base)
                        Area.Folder -> it.resetFolderLook()
                        Area.Drawer -> it.resetDrawerLook()
                        Area.Glass -> it.resetGlassLook()
                    }
                }
            }
        }
        // Another setting than the corner radius brings the preview back to the icons.
        val a = layout.appearance
        var showPanels by remember(area, layout.columns, layout.rows, a.home, a.iconShape, a.pageIndicator) { mutableStateOf(false) }
        // Whether panels are really drawn as glass (not without a copy of the wallpaper).
        var glassShown by remember { mutableStateOf(false) }
        val wallpaperStatus by WallpaperCopy.status.collectAsState()
        val wallpaperState = wallpaperStatus?.state
        PreviewPage(
            title = stringResource(Screen.Look.title),
            layout = layout,
            action = {
                FilledTonalIconButton(
                    onClick = { unlessLocked { confirmLookReset = true } },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.padding(end = 8.dp).lockable().size(48.dp),
                ) { Icon(EraserSymbol, stringResource(R.string.reset_look)) }
            },
            onGlassShown = { glassShown = it },
            preview = { previewModifier ->
                when (area) {
                    // A grid of apps with the global values, so icons show even under widgets.
                    Area.Icons -> IconsPreview(layout, previewModifier)
                    Area.Home -> HomePreview(layout, previewModifier, panels = showPanels, gridLines = gridLines)
                    // The dock's settings show the bottom of the screen.
                    Area.Dock -> HomePreview(layout, previewModifier, bottom = true, gridLines = gridLines)
                    Area.Folder -> FolderSettingsPreview(layout, previewModifier)
                    Area.Drawer -> DrawerPreview(layout, previewModifier, gridLines = gridLines)
                    // Glass shows on a folder: its tile and the opened folder.
                    Area.Glass -> FolderSettingsPreview(layout, previewModifier)
                }
            },
        ) {
            AreaTabs()
            Column(Modifier.fillMaxWidth().weight(1f).settingViewport().verticalScroll(rememberScrollState())) {
                when (area) {
                    Area.Icons -> GlobalIconSettings(layout)
                    Area.Home -> HomeSettings(layout, base, grid = gridHint) { showPanels = true }
                    Area.Dock -> DockSettings(layout, base, glassShown, gridHint)
                    Area.Folder -> FolderSettings(layout)
                    Area.Drawer -> DrawerSettings(layout, gridHint)
                    Area.Glass -> GlassSettings(layout, wallpaperState)
                }
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            }
        }
    }

    /** The font for everything clearlauncher writes, with the homescreen as it looks in it. */
    @Composable
    private fun FontScreen() {
        val layout by model.store.layout.collectAsState()
        // With labels even if they are off: without them the preview would show hardly any text.
        val shown = remember(layout) { layout.copy(appearance = layout.appearance.copy(home = layout.appearance.home.copy(labels = true))) }
        PreviewPage(stringResource(Screen.Font.title), shown, preview = { HomePreview(shown, it) }) {
            Column(Modifier.fillMaxWidth().weight(1f).settingViewport().verticalScroll(rememberScrollState())) {
                FontSettings(
                    appearance = layout.appearance,
                    files = model.lookFiles,
                    language = rememberAppText().locale.language,
                    onChoose = { font -> updateAppearance { it.copy(font = font) } },
                    onPickFile = ::pickFont,
                )
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            }
        }
    }

    /** A page with a live [preview] of [layout] on the wallpaper in its upper third and the settings ([content]) below. */
    @Composable
    private fun PreviewPage(
        title: String,
        layout: Layout,
        /** At the end of the row with the back arrow. */
        action: @Composable () -> Unit = {},
        /** Whether panels are really drawn as glass (not without a copy of the wallpaper). */
        onGlassShown: (Boolean) -> Unit = {},
        preview: @Composable (Modifier) -> Unit,
        content: @Composable ColumnScope.() -> Unit,
    ) {
        val colors = MaterialTheme.colorScheme
        val wallpaper = rememberWallpaper()
        val wallpaperStatus by WallpaperCopy.status.collectAsState()
        val wallpaperState = wallpaperStatus?.state
        // Laid out like Smart Launcher's "Allgemeine Darstellung": back and reset on top, the big
        // title below, the preview as a rounded card, then the area tabs and the settings.
        // Padding by value, not statusBarsPadding(): that would use up the insets, and the
        // previews lay out a whole screen below the status bar themselves.
        val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        // Without a copy the real wallpaper shows through the preview: its card cuts a hole into
        // the page's background, which needs a layer of its own.
        val seeThrough = wallpaper == null
        Column(
            Modifier
                .fillMaxSize()
                .then(if (seeThrough) Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen } else Modifier)
                .background(colors.surface)
                .padding(top = statusBar),
        ) {
            Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = ::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = colors.onSurface) }
                Spacer(Modifier.weight(1f))
                action()
            }
            Text(
                title,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 16.dp),
            )
            SettingsLockedBanner(Modifier.padding(bottom = 8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    // The preview takes a third of the room below the title, the settings the rest.
                    .weight(1f)
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .then(
                        if (seeThrough) Modifier.drawBehind { drawRect(Color.Black, blendMode = BlendMode.Clear) }
                        else Modifier.background(colors.surfaceContainerHigh),
                    ),
            ) {
                val glassFrame = remember { GlassFrame() }
                CompositionLocalProvider(LocalPreviewWallpaper provides wallpaper) {
                  ProvideGlass(layout.appearance, glassFrame) {
                  ProvideWallpaperShade {
                    val shown = glassActive(layout.appearance.glass.kind)
                    SideEffect { onGlassShown(shown) }
                    preview(Modifier.fillMaxSize())
                  }
                  }
                }
                if (wallpaperState == WallpaperState.Changed) {
                    Text(
                        stringResource(R.string.wallpaper_changed_take),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black.copy(alpha = 0.45f))
                            .lockable()
                            .clickable { takeWallpaperCopy() }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
            Column(Modifier.fillMaxWidth().weight(2f), content = content)
        }
    }

    /** The five areas with the symbols and colours of the main page; the chosen one sits on a pill. */
    @Composable
    private fun AreaTabs() {
        val colors = MaterialTheme.colorScheme
        // Six tabs share the width: with a very large system font a name would be cut ("Ordn").
        // All names then shrink together to the size the widest one needs, never above normal.
        val baseStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
        val names = Area.entries.map { stringResource(it.tab) }
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        BoxWithConstraints(Modifier.fillMaxWidth()) {
        val tabWidthPx = with(density) { ((maxWidth - 24.dp - 4.dp * (names.size - 1)) / names.size).toPx() }
        val labelSize = remember(names, baseStyle, tabWidthPx, density) {
            val widest = names.maxOf { measurer.measure(it, baseStyle, maxLines = 1, softWrap = false).size.width }
            baseStyle.fontSize * (tabWidthPx / widest).coerceAtMost(1f)
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Area.entries.forEach { entry ->
                val selected = area == entry
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) colors.surfaceContainerHighest else Color.Transparent)
                        .selectable(selected = selected, role = Role.Tab) {
                            // A jump that has not reached its row yet ends with another area.
                            jump.target = null
                            area = entry
                        }
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        entry.symbol,
                        contentDescription = null,
                        tint = if (selected) entry.accent.color() else colors.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        names[entry.ordinal],
                        style = MaterialTheme.typography.labelMedium,
                        fontSize = labelSize,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) colors.onSurface else colors.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
        }
    }

    private fun updateIcons(change: (GlobalIcons) -> GlobalIcons) = updateAppearance { it.copy(icons = change(it.icons)) }

    /** Icon look for all areas at once; the button copies it into homescreen, dock and drawer. */
    @Composable
    private fun GlobalIconSettings(layout: Layout) {
        val percent = percentFormat()
        val a = layout.appearance
        val icons = a.icons
        IconPackSection(
            model = model,
            current = a.iconPack,
            fallback = a.iconPackFallback,
            onPack = { pack -> updateAppearance { it.copy(iconPack = pack) } },
            onFallback = { on -> updateAppearance { it.copy(iconPackFallback = on) } },
        )
        ChoiceRow(stringResource(R.string.background), IconBackground.entries, a.iconBackground, { it.label }, Modifier.settingAnchor(SettingId.IconBackground)) { b ->
            updateAppearance { it.copy(iconBackground = b) }
        }
        Text(
            stringResource(R.string.icon_background_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        SectionHeader(stringResource(R.string.icons_everywhere))
        ValueSlider(
            stringResource(R.string.icon_size), icons.sizePercent, GlobalIcons().sizePercent, MIN_ICON_PERCENT..MAX_ICON_PERCENT, 5, percent,
            Modifier.settingAnchor(SettingId.IconSize),
        ) { p -> updateIcons { it.copy(sizePercent = p) } }
        ShapePicker(icons.shape, stringResource(R.string.icons_shape_scope), Modifier.settingAnchor(SettingId.IconShape)) { s ->
            updateIcons { it.copy(shape = s) }
        }
        SwitchRow(stringResource(R.string.labels), stringResource(R.string.labels_summary), icons.labels, modifier = Modifier.settingAnchor(SettingId.IconLabels)) { on ->
            updateIcons { it.copy(labels = on) }
        }
        val dotsAllowed = remember(resumed) { model.notifications.isGranted() }
        SwitchRow(
            stringResource(R.string.notification_dots), stringResource(R.string.notification_dots_summary),
            effectiveDots(layout.notificationDots, dotsAllowed),
            modifier = Modifier.settingAnchor(SettingId.NotificationDots),
            onChange = ::setNotificationDots,
        )
        val applied = a.withGlobalIcons() == a
        var confirmApply by remember { mutableStateOf(false) }
        FilledTonalButton(
            onClick = { unlessLocked { confirmApply = true } },
            enabled = !applied,
            modifier = Modifier.settingAnchor(SettingId.IconsApply).lockable().fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
        ) { Text(if (applied) stringResource(R.string.icons_applied) else stringResource(R.string.icons_apply)) }
        Text(
            if (applied) stringResource(R.string.icons_applied_hint)
            else stringResource(R.string.icons_apply_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        if (confirmApply) {
            val text = when {
                a.drawerSameAsHome && icons.labels -> R.string.icons_apply_labels
                a.drawerSameAsHome -> R.string.icons_apply_no_labels
                icons.labels -> R.string.icons_apply_drawer_labels
                else -> R.string.icons_apply_drawer_no_labels
            }
            ConfirmDialog(
                title = stringResource(R.string.icons_apply_title),
                text = stringResource(text, icons.sizePercent, stringResource(icons.shape.label)),
                confirmLabel = stringResource(R.string.apply),
                onDismiss = { confirmApply = false },
            ) { updateAppearance { it.withGlobalIcons() } }
        }
    }

    @Composable
    private fun HomeSettings(layout: Layout, base: Layout, grid: GridHint, onRadius: () -> Unit) {
        val percent = percentFormat()
        val a = layout.appearance
        SectionHeader(stringResource(R.string.grid))
        StepperRow(stringResource(R.string.columns), layout.columns, default = GRID_COLUMNS, modifier = Modifier.settingAnchor(SettingId.HomeColumns), onPress = { grid.pressNow(it) }) { c ->
            grid.touchNow()
            update { it.withGridFrom(base, c, it.rows) }
        }
        StepperRow(stringResource(R.string.rows), layout.rows, default = GRID_ROWS, modifier = Modifier.settingAnchor(SettingId.HomeRows), onPress = { grid.pressNow(it) }) { r ->
            grid.touchNow()
            update { it.withGridFrom(base, it.columns, r) }
        }
        MarginSliders(a.homeMargins.coerced(), SettingId.HomeMarginH, SettingId.HomeMarginV, DEFAULT_HOME_MARGINS, grid, verticalLabel = R.string.margin_top) { m ->
            updateAppearance { it.copy(homeMargins = m) }
        }
        SectionHeader(stringResource(R.string.icons))
        ValueSlider(
            stringResource(R.string.icon_size), a.home.sizePercent, DefaultAppearance.home.sizePercent, MIN_ICON_PERCENT..MAX_ICON_PERCENT, 5, percent,
            Modifier.settingAnchor(SettingId.HomeIconSize),
        ) { p -> updateAppearance { it.copy(home = it.home.copy(sizePercent = p)) } }
        ShapePicker(
            a.iconShape,
            if (a.drawerSameAsHome) stringResource(R.string.shape_scope_all) else stringResource(R.string.shape_scope_home),
            Modifier.settingAnchor(SettingId.HomeIconShape),
        ) { s -> updateAppearance { it.copy(iconShape = s) } }
        LabelSwitchRow(
            SettingId.HomeLabels, "home", stringResource(R.string.labels_home_summary), a.home.labels, a.homeLabel,
            onCheck = { on -> updateAppearance { it.copy(home = it.home.copy(labels = on)) } },
            onStyle = { l -> updateAppearance { it.copy(homeLabel = l) } },
        )
        SectionHeader(stringResource(R.string.panels))
        ValueSlider(
            stringResource(R.string.corner_radius), a.panelRadius(), DEFAULT_PANEL_RADIUS, MIN_PANEL_RADIUS..MAX_PANEL_RADIUS, 2, dpFormat(),
            Modifier.settingAnchor(SettingId.CornerRadius),
        ) { v ->
            // The preview moves to a widget or the dock, so the change can be seen.
            onRadius()
            updateAppearance { it.copy(cornerRadius = v) }
        }
        Hint(stringResource(R.string.corner_radius_hint))
        SectionHeader(stringResource(R.string.pages))
        SwitchRow(
            stringResource(R.string.page_indicator), stringResource(R.string.page_indicator_summary), a.pageIndicator,
            modifier = Modifier.settingAnchor(SettingId.PageIndicator),
        ) { on ->
            updateAppearance { it.copy(pageIndicator = on) }
        }
    }

    private fun GridHint.touchNow() = touched(android.os.SystemClock.uptimeMillis())

    private fun GridHint.pressNow(down: Boolean) = pressed(down, android.os.SystemClock.uptimeMillis())

    /** "8 dp" in the language's way (digits included). */
    private fun dpFormat(): (Int) -> String = { getString(R.string.dp_value, it) }

    /**
     * The two margin sliders of an area (0 to 48 dp; the vertical one up to [verticalMax]); a change also shows the preview's grid lines.
     * [verticalLabel] names what the second one moves; [showVertical] false leaves it out (it would do nothing).
     */
    @Composable
    private fun MarginSliders(
        margins: Margins,
        horizontalId: SettingId,
        verticalId: SettingId,
        default: Margins,
        grid: GridHint,
        verticalLabel: Int = R.string.margin_vertical,
        showVertical: Boolean = true,
        verticalMax: Int = MARGIN_MAX,
        onChange: (Margins) -> Unit,
    ) {
        val format = dpFormat()
        ValueSlider(
            stringResource(R.string.margin_horizontal), margins.horizontal, default.horizontal, MARGIN_MIN..MARGIN_MAX, MARGIN_STEP, format,
            Modifier.settingAnchor(horizontalId), onPress = { grid.pressNow(it) },
        ) { v -> grid.touchNow(); onChange(margins.copy(horizontal = v)) }
        if (!showVertical) return
        ValueSlider(
            stringResource(verticalLabel), margins.vertical, default.vertical, MARGIN_MIN..verticalMax, MARGIN_STEP, format,
            Modifier.settingAnchor(verticalId), onPress = { grid.pressNow(it) },
        ) { v -> grid.touchNow(); onChange(margins.copy(vertical = v)) }
    }

    /** Changes that alter the dock's places reflow from [base], like grid changes. */
    private fun updateDockPlaces(base: Layout, change: (DockStyle) -> DockStyle) = update {
        it.copy(appearance = it.appearance.copy(dock = change(it.appearance.dock))).withGridFrom(base, it.columns, it.rows)
    }

    private fun updateDock(change: (DockStyle) -> DockStyle) = updateAppearance { it.copy(dock = change(it.dock)) }

    @Composable
    private fun DockSettings(layout: Layout, base: Layout, glassShown: Boolean, grid: GridHint) {
        val percent = percentFormat()
        val a = layout.appearance
        val dock = a.dock
        SwitchRow(stringResource(R.string.dock_show), stringResource(R.string.dock_show_summary), dock.enabled, modifier = Modifier.settingAnchor(SettingId.DockShow)) { on ->
            updateDock { it.copy(enabled = on) }
        }
        if (!dock.enabled) return
        SectionHeader(stringResource(R.string.slots))
        SwitchRow(
            stringResource(R.string.dock_follow_grid), stringResource(R.string.dock_follow_grid_summary), dock.followGrid,
            modifier = Modifier.settingAnchor(SettingId.DockFollowGrid),
        ) { on ->
            // Switching off starts the own number from the current one, so nothing jumps.
            grid.touchNow()
            updateDockPlaces(base) { it.copy(followGrid = on, places = if (on) it.places else layout.dock.size) }
        }
        if (!dock.followGrid) {
            StepperRow(stringResource(R.string.slots), dock.places, default = DefaultAppearance.dock.places, modifier = Modifier.settingAnchor(SettingId.DockSlots), onPress = { grid.pressNow(it) }) { n ->
                grid.touchNow()
                updateDockPlaces(base) { it.copy(places = n) }
            }
        }
        MarginSliders(a.dockMargins.coercedDock(), SettingId.DockMarginH, SettingId.DockMarginV, DEFAULT_DOCK_MARGINS, grid, showVertical = dock.background, verticalMax = DOCK_MARGIN_V_MAX) { m ->
            updateAppearance { it.copy(dockMargins = m) }
        }
        SectionHeader(stringResource(R.string.icons))
        SwitchRow(
            stringResource(R.string.dock_icon_size), stringResource(R.string.dock_icon_size_summary), dock.iconPercent == null,
            modifier = Modifier.settingAnchor(SettingId.DockIconSizeLikeHome),
        ) { on ->
            updateDock { it.copy(iconPercent = if (on) null else a.home.sizePercent) }
        }
        dock.iconPercent?.let { size ->
            ValueSlider(
                stringResource(R.string.icon_size), size, a.home.sizePercent, MIN_ICON_PERCENT..MAX_ICON_PERCENT, 5, percent,
                Modifier.settingAnchor(SettingId.DockIconSize),
                // The dock follows the homescreen's size again.
                onReset = { updateDock { it.copy(iconPercent = null) } },
            ) { p -> updateDock { it.copy(iconPercent = p) } }
        }
        SectionHeader(stringResource(R.string.background))
        SwitchRow(
            stringResource(R.string.background), stringResource(R.string.dock_background_summary), dock.background,
            modifier = Modifier.settingAnchor(SettingId.DockBackground),
        ) { on ->
            updateDock { it.copy(background = on) }
        }
        if (dock.background) {
            // On glass the dock has the glass's tint; its own colour would do nothing.
            if (!glassShown) {
                ChoiceRow(stringResource(R.string.color), PanelColor.entries, dock.backgroundColor, { it.label }, Modifier.settingAnchor(SettingId.DockColor)) { c ->
                    updateDock { it.copy(backgroundColor = c) }
                }
                ValueSlider(
                    stringResource(R.string.opacity), dock.backgroundOpacity, DefaultAppearance.dock.backgroundOpacity, 0..100, 5, percent,
                    Modifier.settingAnchor(SettingId.DockOpacity),
                ) { v -> updateDock { it.copy(backgroundOpacity = v) } }
            }
            Hint(stringResource(if (glassShown) R.string.dock_glass_look_hint else R.string.dock_radius_hint))
        }
        Text(
            stringResource(R.string.dock_folder_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
        )
    }

    private fun updateFolder(change: (FolderStyle) -> FolderStyle) = updateAppearance { it.copy(folder = change(it.folder)) }

    @Composable
    private fun FolderSettings(layout: Layout) {
        val percent = percentFormat()
        val folder = layout.appearance.folder
        SectionHeader(stringResource(R.string.folder_icon))
        FolderPreviewPicker(folder.preview, Modifier.settingAnchor(SettingId.FolderPreview)) { p -> updateFolder { it.copy(preview = p) } }
        ChoiceRow(stringResource(R.string.background), PanelColor.entries, folder.color, { it.label }, Modifier.settingAnchor(SettingId.FolderBackground)) { c ->
            updateFolder { it.copy(color = c) }
        }
        ValueSlider(
            stringResource(R.string.opacity), folder.opacity, DefaultAppearance.folder.opacity, 0..100, 5, percent,
            Modifier.settingAnchor(SettingId.FolderOpacity),
        ) { v -> updateFolder { it.copy(opacity = v) } }
        SectionHeader(stringResource(R.string.folder_open))
        StepperRow(stringResource(R.string.columns), folder.columns, MIN_FOLDER_COLUMNS, MAX_FOLDER_COLUMNS, DefaultAppearance.folder.columns, Modifier.settingAnchor(SettingId.FolderColumns)) { c ->
            updateFolder { it.copy(columns = c) }
        }
    }

    private fun updateGlass(change: (GlassStyle) -> GlassStyle) = updateAppearance { it.copy(glass = change(it.glass)) }

    /** Glass for dock, folders, drawer, menus and sheets. */
    @Composable
    private fun GlassSettings(layout: Layout, wallpaper: WallpaperState?) {
        val percent = percentFormat()
        val glass = layout.appearance.glass
        SectionHeader(stringResource(R.string.glass))
        ChoiceRow(stringResource(R.string.glass_kind), GlassKind.entries, glass.kind, { it.label }, Modifier.settingAnchor(SettingId.GlassKind)) { k ->
            updateGlass { it.copy(kind = k) }
        }
        if (glass.kind == GlassKind.Off) {
            Hint(stringResource(R.string.glass_hint))
            // The drawer may be glass on its own; blur and tint then still count.
            if (!layout.appearance.usesGlass()) return
        }
        if (glass.kind == GlassKind.Liquid && Build.VERSION.SDK_INT < 33) {
            Hint(stringResource(R.string.glass_needs_13))
        }
        if (wallpaper == WallpaperState.Changed) {
            Hint(stringResource(R.string.glass_needs_picture))
            FilledTonalButton(
                onClick = { takeWallpaperCopy() },
                modifier = Modifier.lockable().fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
            ) { Text(stringResource(R.string.wallpaper_take)) }
        } else if (wallpaper == WallpaperState.Live) {
            Hint(stringResource(R.string.glass_live_wallpaper))
        }
        ValueSlider(
            stringResource(R.string.blur), glass.blurPercent, DefaultAppearance.glass.blurPercent, 0..100, 5, percent,
            Modifier.settingAnchor(SettingId.GlassBlur),
        ) { v -> updateGlass { it.copy(blurPercent = v) } }
        // The tint's header belongs to its colour row, so a jump there shows both.
        Column(Modifier.settingAnchor(SettingId.GlassTint)) {
            SectionHeader(stringResource(R.string.tint))
            ChoiceRow(stringResource(R.string.color), PanelColor.entries, glass.tint, { it.label }) { c -> updateGlass { it.copy(tint = c) } }
        }
        ValueSlider(
            stringResource(R.string.opacity), glass.tintOpacity, DefaultAppearance.glass.tintOpacity, 0..100, 5, percent,
            Modifier.settingAnchor(SettingId.GlassOpacity),
        ) { v -> updateGlass { it.copy(tintOpacity = v) } }
        Hint(stringResource(R.string.glass_dock_hint))
    }

    @Composable
    private fun Hint(text: String) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
    }

    @Composable
    private fun DrawerSettings(layout: Layout, grid: GridHint) {
        val percent = percentFormat()
        val a = layout.appearance
        SectionHeader(stringResource(R.string.background))
        ChoiceRow(stringResource(R.string.background), DrawerBackground.entries, a.drawerBackground, { it.label }, Modifier.settingAnchor(SettingId.DrawerBackground)) { b ->
            updateAppearance { it.copy(drawerBackground = b) }
        }
        if (a.drawerGlass() != GlassKind.Off) {
            ValueSlider(
                stringResource(R.string.drawer_dim), a.drawerDim, DefaultAppearance.drawerDim, 0..100, 5, percent,
                Modifier.settingAnchor(SettingId.DrawerDim),
            ) { v -> updateAppearance { it.copy(drawerDim = v) } }
            Hint(stringResource(R.string.drawer_glass_hint))
        }
        // The colour also counts when "wie Glas-Einstellung" finds glass switched off.
        if (a.drawerGlass() == GlassKind.Off) {
            ChoiceRow(stringResource(R.string.color), DrawerColor.entries, a.drawerColor, { it.label }, Modifier.settingAnchor(SettingId.DrawerColor)) { c ->
                updateAppearance { it.copy(drawerColor = c) }
            }
            ValueSlider(
                stringResource(R.string.opacity), a.drawerOpacity, DefaultAppearance.drawerOpacity, 10..100, 5, percent,
                Modifier.settingAnchor(SettingId.DrawerOpacity),
            ) { v -> updateAppearance { it.copy(drawerOpacity = v) } }
        }
        SectionHeader(stringResource(R.string.drawer_grid))
        SwitchRow(
            stringResource(R.string.like_homescreen), stringResource(R.string.drawer_like_home_summary), a.drawerSameAsHome,
            modifier = Modifier.settingAnchor(SettingId.DrawerLikeHome),
        ) { on ->
            // Switching off starts the drawer's own values from what it shows now, so nothing jumps.
            updateAppearance {
                it.copy(
                    drawerSameAsHome = on,
                    drawer = if (on) it.drawer else layout.drawerStyle(),
                    drawerLabel = if (on) it.drawerLabel else it.drawerLabelStyle(),
                )
            }
        }
        if (!a.drawerSameAsHome) {
            fun setOwn(change: (DrawerStyle) -> DrawerStyle) = updateAppearance { it.copy(drawer = change(it.drawer)) }
            val own = a.drawer
            StepperRow(stringResource(R.string.columns), own.columns, default = DefaultAppearance.drawer.columns, modifier = Modifier.settingAnchor(SettingId.DrawerColumns), onPress = { grid.pressNow(it) }) { c ->
                grid.touchNow()
                setOwn { it.copy(columns = c) }
            }
            ValueSlider(
                stringResource(R.string.icon_size), own.icons.sizePercent, DefaultAppearance.drawer.icons.sizePercent, MIN_ICON_PERCENT..MAX_ICON_PERCENT, 5, percent,
                Modifier.settingAnchor(SettingId.DrawerIconSize),
            ) { p -> setOwn { it.copy(icons = it.icons.copy(sizePercent = p)) } }
            ShapePicker(own.iconShape, stringResource(R.string.shape_scope_drawer), Modifier.settingAnchor(SettingId.DrawerIconShape)) { s ->
                setOwn { it.copy(iconShape = s) }
            }
            LabelSwitchRow(
                SettingId.DrawerLabels, "drawer", stringResource(R.string.labels_drawer_summary), own.icons.labels, a.drawerLabel,
                onCheck = { on -> setOwn { it.copy(icons = it.icons.copy(labels = on)) } },
                onStyle = { l -> updateAppearance { it.copy(drawerLabel = l) } },
            )
        } else if (a.home.labels) {
            // Following the homescreen: its labels with the drawer's own shadow and colour.
            LabelDetailsRow(SettingId.DrawerLabelDetails, "drawer-like-home", a.drawerLabel) { l ->
                updateAppearance { it.copy(drawerLabel = it.drawerLabel.copy(shadow = l.shadow, color = l.color)) }
            }
        }
        MarginSliders(a.drawerMargins.coerced(), SettingId.DrawerMarginH, SettingId.DrawerMarginV, DEFAULT_DRAWER_MARGINS, grid) { m ->
            updateAppearance { it.copy(drawerMargins = m) }
        }
        SwitchRow(
            stringResource(R.string.drawer_scrollbar),
            if (layout.drawerSort == DrawerSort.Alphabetical) stringResource(R.string.drawer_scrollbar_summary) else stringResource(R.string.drawer_scrollbar_only_alpha),
            a.drawerScrollbar,
            modifier = Modifier.settingAnchor(SettingId.DrawerScrollbar),
        ) { on ->
            updateAppearance { it.copy(drawerScrollbar = on) }
        }
        SectionHeader(stringResource(R.string.drawer_search))
        SwitchRow(
            stringResource(R.string.drawer_from_bottom), stringResource(R.string.drawer_from_bottom_summary), a.drawerFromBottom,
            modifier = Modifier.settingAnchor(SettingId.DrawerFromBottom),
        ) { on ->
            updateAppearance { it.copy(drawerFromBottom = on) }
        }
        SwitchRow(
            stringResource(R.string.drawer_keyboard), stringResource(R.string.drawer_keyboard_summary), a.drawerKeyboard,
            modifier = Modifier.settingAnchor(SettingId.DrawerKeyboard),
        ) { on ->
            updateAppearance { it.copy(drawerKeyboard = on) }
        }
        val contactsAllowed = remember(resumed) { model.contacts.hasPermission() }
        SwitchRow(
            stringResource(R.string.search_contacts), stringResource(R.string.search_contacts_summary),
            effectiveSearchContacts(layout.searchContacts, contactsAllowed),
            modifier = Modifier.settingAnchor(SettingId.SearchContacts),
            onChange = ::setSearchContacts,
        )
        SectionHeader(stringResource(R.string.apps))
        NavigationRow(
            stringResource(R.string.apps_hide),
            if (layout.drawerHidden.isEmpty()) stringResource(R.string.apps_hidden_none) else stringResource(R.string.apps_hidden, layout.drawerHidden.size),
            modifier = Modifier.settingAnchor(SettingId.AppsHide),
        ) { screen = Screen.HiddenApps }
        SwitchRow(
            stringResource(R.string.apps_hide_home),
            stringResource(R.string.apps_hide_home_summary),
            layout.hideHomeApps,
            modifier = Modifier.settingAnchor(SettingId.AppsHideHome),
        ) { on -> update { it.copy(hideHomeApps = on) } }
        NavigationRow(stringResource(R.string.apps_private), stringResource(R.string.apps_private_summary), modifier = Modifier.settingAnchor(SettingId.AppsPrivate)) {
            authenticate(getString(R.string.private_apps)) {
                secretBack = Screen.Look
                screen = Screen.SecretApps
            }
        }
        var confirmReset by remember { mutableStateOf(false) }
        NavigationRow(stringResource(R.string.apps_reset), stringResource(R.string.apps_reset_summary), modifier = Modifier.settingAnchor(SettingId.AppsReset).lockable()) {
            unlessLocked { confirmReset = true }
        }
        if (confirmReset) {
            ConfirmDialog(
                title = stringResource(R.string.apps_reset_title),
                text = stringResource(R.string.apps_reset_text),
                onDismiss = { confirmReset = false },
            ) {
                val reset = { update { it.resetDrawer() } }
                // Resetting shows the secret apps again, so that needs the device lock.
                if (layout.secretApps.isEmpty()) {
                    reset()
                } else {
                    authenticate(getString(R.string.apps_reset)) { reset() }
                }
            }
        }
    }

    @Composable
    private fun HiddenAppsSettings(padding: PaddingValues) {
        val apps by model.apps.apps.collectAsState()
        val layout by model.store.layout.collectAsState()
        // Secret apps are managed only behind the device lock.
        val shown = remember(apps, layout.secretApps) { apps.filter { it.key !in layout.secretApps } }
        AppSwitchList(padding, shown, { it.key in layout.drawerHidden }) { app, on ->
            update { if (on) it.hideInDrawer(app.key) else it.showInDrawer(app.key) }
        }
    }

    @Composable
    private fun SecretAppsSettings(padding: PaddingValues) {
        val apps by model.apps.apps.collectAsState()
        val layout by model.store.layout.collectAsState()
        AppSwitchList(padding, apps, { it.key in layout.secretApps }) { app, on ->
            update { if (on) it.makeSecret(app.key) else it.revealSecret(app.key) }
        }
    }
}

/** Title on the wallpaper: white with a shadow, readable on light and dark wallpapers. */
private val OnWallpaperTitle = TextStyle(
    color = Color.White,
    fontSize = 22.sp,
    shadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 1f), 6f),
)

@Composable
private fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String = stringResource(R.string.reset),
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                onConfirm()
            }) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Colour of a row's symbol, one per entry like in Smart Launcher; lighter on dark, deeper on light. */
internal enum class Accent(private val dark: Long, private val light: Long) {
    Green(0xFF81C995, 0xFF188038),
    Orange(0xFFFCAD70, 0xFFB45309),
    Blue(0xFF8AB4F8, 0xFF1A73E8),
    Cyan(0xFF78D9EC, 0xFF00838F),
    Yellow(0xFFFDD663, 0xFF9A6700),
    Purple(0xFFC58AF9, 0xFF8430CE),
    Teal(0xFF7FD6C2, 0xFF00796B),
    Red(0xFFF28B82, 0xFFD93025),
    Pink(0xFFFF8BCB, 0xFFC2185B);

    @Composable
    fun color() = Color(if (isSystemInDarkTheme()) dark else light)
}

/** Small capitals with wide spacing, like the section names in Smart Launcher. */
@Composable
internal fun SectionHeader(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.5.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 8.dp),
    )
}

@Composable
internal fun SectionDivider() {
    HorizontalDivider(
        Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

/** A row leading to another page; with a [symbol] in its [accent] colour on the main page. */
@Composable
private fun NavigationRow(
    title: String,
    summary: String,
    symbol: ImageVector? = null,
    accent: Accent? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (symbol != null) {
            Icon(
                symbol,
                contentDescription = null,
                tint = accent?.color() ?: MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp),
            )
            Spacer(Modifier.width(24.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun SwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    symbol: ImageVector? = null,
    modifier: Modifier = Modifier,
    onChange: (Boolean) -> Unit,
) {
    val lock = LocalSettingsLock.current
    val locked = lock.locked
    Row(
        modifier
            .lockable()
            .fillMaxWidth()
            .clickable { if (locked) lock.requestUnlock() else onChange(!checked) }
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (symbol != null) {
            Icon(symbol, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(24.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(16.dp))
        // Without a callback while locked: it only shows the state, in its normal colours.
        Switch(checked = checked, onCheckedChange = if (locked) null else onChange)
    }
}

/** Whole number from [min] to [max] with − and + buttons and, while it differs from [default], an eraser that sets it back. */
@Composable
private fun StepperRow(
    title: String,
    value: Int,
    min: Int = MIN_GRID,
    max: Int = MAX_GRID,
    default: Int? = null,
    modifier: Modifier = Modifier,
    /** A finger goes down on (true) or lifts from (false) the row. */
    onPress: ((Boolean) -> Unit)? = null,
    onChange: (Int) -> Unit,
) {
    val lock = LocalSettingsLock.current
    val locked = lock.locked
    // Locked, the buttons keep their look (the row is greyed once) but do nothing.
    fun change(v: Int) {
        if (locked) lock.requestUnlock() else onChange(v)
    }
    Row(
        modifier.lockable().fillMaxWidth().then(if (onPress != null) Modifier.pressWatch(onPress) else Modifier).padding(horizontal = 24.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        if (default != null && value != default) {
            IconButton(onClick = { change(default) }) {
                Icon(EraserSymbol, stringResource(R.string.reset_value), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        FilledTonalIconButton(onClick = { change(value - 1) }, enabled = value > min, modifier = Modifier.lockedState()) {
            Text("−", style = MaterialTheme.typography.titleLarge)
        }
        Text(
            "$value",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(40.dp),
        )
        FilledTonalIconButton(onClick = { change(value + 1) }, enabled = value < max, modifier = Modifier.lockedState()) {
            Text("+", style = MaterialTheme.typography.titleLarge)
        }
    }
}

/** A choice between a few named options, as chips in one row. */
@Composable
internal fun <T> ChoiceRow(
    title: String,
    options: List<T>,
    current: T,
    label: (T) -> Int,
    modifier: Modifier = Modifier,
    onChoose: (T) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val lock = LocalSettingsLock.current
    val locked = lock.locked
    Column(modifier.lockable().fillMaxWidth().padding(vertical = 6.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface, modifier = Modifier.padding(horizontal = 24.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { option ->
                FilterChip(
                    selected = option == current,
                    onClick = { if (locked) lock.requestUnlock() else onChoose(option) },
                    label = { Text(stringResource(label(option))) },
                    colors = clearChipColors(),
                    modifier = Modifier.lockedState(),
                )
            }
        }
    }
}

/** Three drawn tiles (grid, stack, line) for the folder preview; the chosen one is highlighted. */
@Composable
private fun FolderPreviewPicker(current: FolderPreview, modifier: Modifier = Modifier, onChoose: (FolderPreview) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val lock = LocalSettingsLock.current
    val locked = lock.locked
    Column(modifier.lockable().fillMaxWidth().padding(vertical = 6.dp)) {
        Text(
            stringResource(R.string.preview),
            style = MaterialTheme.typography.titleMedium,
            color = colors.onSurface,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup().padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FolderPreview.entries.forEach { preview ->
                val selected = preview == current
                val tile = RoundedCornerShape(16.dp)
                val dot = if (selected) colors.primary else colors.onSurfaceVariant
                Column(
                    Modifier
                        .width(96.dp)
                        .clip(tile)
                        .background(if (selected) colors.primaryContainer else colors.surfaceContainerHigh)
                        .then(if (selected) Modifier.border(2.dp, colors.primary, tile) else Modifier)
                        .selectable(selected = selected, role = Role.RadioButton, onClick = { if (locked) lock.requestUnlock() else onChoose(preview) })
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Canvas(Modifier.size(44.dp)) {
                        val w = size.width
                        when (preview) {
                            FolderPreview.Grid -> {
                                val r = w * 0.2f
                                for (x in 0..1) for (y in 0..1) {
                                    drawCircle(dot, r, Offset(w * (0.27f + 0.46f * x), w * (0.27f + 0.46f * y)))
                                }
                            }
                            FolderPreview.Stack -> {
                                // Back to front: later circles are drawn on top and more opaque, all the same size.
                                for (i in 0..2) {
                                    drawCircle(dot.copy(alpha = 0.45f + 0.275f * i), w * 0.2f, Offset(w * (0.28f + 0.22f * i), w * (0.28f + 0.22f * i)))
                                }
                            }
                            FolderPreview.Line -> {
                                val r = w * 0.13f
                                for (i in 0..2) drawCircle(dot, r, Offset(w * (0.16f + 0.34f * i), w * 0.5f))
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(preview.label),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurface,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** Tiles in each icon shape; the chosen one is highlighted. [scope] says where the shape applies. */
@Composable
private fun ShapePicker(current: IconShape, scope: String, modifier: Modifier = Modifier, onChoose: (IconShape) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val lock = LocalSettingsLock.current
    val locked = lock.locked
    Column(modifier.lockable().fillMaxWidth().padding(vertical = 6.dp)) {
        Text(
            stringResource(R.string.icon_shape),
            style = MaterialTheme.typography.titleMedium,
            color = colors.onSurface,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        Text(
            scope,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconShape.entries.forEach { shape ->
                val selected = shape == current
                val tile = RoundedCornerShape(16.dp)
                Column(
                    Modifier
                        .width(96.dp)
                        .clip(tile)
                        .background(if (selected) colors.primaryContainer else colors.surfaceContainerHigh)
                        .then(if (selected) Modifier.border(2.dp, colors.primary, tile) else Modifier)
                        .clickable(onClickLabel = stringResource(shape.label)) { if (locked) lock.requestUnlock() else onChoose(shape) }
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(rememberIconShape(shape))
                            .background(if (selected) colors.primary else colors.onSurfaceVariant),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(shape.label), style = MaterialTheme.typography.labelMedium, color = colors.onSurface)
                }
            }
        }
    }
}

@Composable
private fun AppSwitchList(
    padding: PaddingValues,
    apps: List<AppInfo>,
    isOn: (AppInfo) -> Boolean,
    onChange: (AppInfo, Boolean) -> Unit,
) {
    val lock = LocalSettingsLock.current
    val locked = lock.locked
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        items(apps, key = { it.key.toString() }) { app ->
            val checked = isOn(app)
            Row(
                Modifier
                    .lockable()
                    .fillMaxWidth()
                    .clickable { if (locked) lock.requestUnlock() else onChange(app, !checked) }
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIconImage(app.key, 40.dp)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(app.label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    if (app.isWork) {
                        Text(stringResource(R.string.work), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Switch(checked = checked, onCheckedChange = if (locked) null else { on -> onChange(app, on) }, colors = quietSwitchColors())
            }
        }
    }
}

@Composable
private fun backupTime(millis: Long): String {
    val text = rememberAppText()
    val time = java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault())
    return text.date(time.toLocalDate(), "yMd") + ", " + text.time(time.toLocalTime())
}

/** The four app icons as the device draws them (its icon shape); the chosen one is highlighted. */
@Composable
private fun AppIconPicker(current: AppIcon, modifier: Modifier = Modifier, onChoose: (AppIcon) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val resources = LocalResources.current
    // Locked with the settings like every other choice: grey, and a tap asks for unlocking.
    val lock = LocalSettingsLock.current
    val locked = lock.locked
    Row(
        modifier.lockable().fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup().padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppIcon.entries.forEach { variant ->
            val selected = variant == current
            val tile = RoundedCornerShape(16.dp)
            val image = remember(variant, resources) {
                runCatching { resources.getDrawable(variant.icon, null).toBitmap(192, 192).asImageBitmap() }.getOrNull()
            }
            Column(
                Modifier
                    .width(84.dp)
                    .clip(tile)
                    .background(if (selected) colors.primaryContainer else colors.surfaceContainerHigh)
                    .then(if (selected) Modifier.border(2.dp, colors.primary, tile) else Modifier)
                    .selectable(selected = selected, role = Role.RadioButton, onClick = { if (locked) lock.requestUnlock() else onChoose(variant) })
                    .padding(vertical = 12.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (image != null) Image(image, contentDescription = null, modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(variant.label),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
