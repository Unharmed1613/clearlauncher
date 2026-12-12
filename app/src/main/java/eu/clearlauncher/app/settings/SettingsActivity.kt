package eu.clearlauncher.app.settings

import eu.clearlauncher.app.model.GlassKind
import eu.clearlauncher.app.model.GlassStyle
import eu.clearlauncher.app.model.DrawerBackground
import eu.clearlauncher.app.model.DrawerColor
import eu.clearlauncher.app.model.drawerGlass
import eu.clearlauncher.app.model.resetGlassLook
import eu.clearlauncher.app.ui.GlassFrame
import eu.clearlauncher.app.ui.ProvideGlass
import eu.clearlauncher.app.ui.GlassSymbol
import android.app.WallpaperManager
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Person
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
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.clearlauncher.app.BuildConfig
import eu.clearlauncher.app.ClearLauncherApp
import eu.clearlauncher.app.data.UnsplashClient
import okhttp3.OkHttpClient
import eu.clearlauncher.app.DeviceAuth
import eu.clearlauncher.app.data.AppInfo
import eu.clearlauncher.app.model.Appearance
import eu.clearlauncher.app.model.DockStyle
import eu.clearlauncher.app.model.DrawerStyle
import eu.clearlauncher.app.model.FolderPreview
import eu.clearlauncher.app.model.FolderStyle
import eu.clearlauncher.app.model.GlobalIcons
import eu.clearlauncher.app.model.IconBackground
import eu.clearlauncher.app.model.MAX_DOCK_RADIUS
import eu.clearlauncher.app.model.MAX_FOLDER_COLUMNS
import eu.clearlauncher.app.model.MIN_DOCK_RADIUS
import eu.clearlauncher.app.model.MIN_FOLDER_COLUMNS
import eu.clearlauncher.app.model.PanelColor
import eu.clearlauncher.app.model.IconShape
import eu.clearlauncher.app.model.Layout
import eu.clearlauncher.app.model.MAX_GRID
import eu.clearlauncher.app.model.MAX_ICON_PERCENT
import eu.clearlauncher.app.model.MIN_GRID
import eu.clearlauncher.app.model.MIN_ICON_PERCENT
import eu.clearlauncher.app.model.drawerStyle
import eu.clearlauncher.app.model.hideInDrawer
import eu.clearlauncher.app.model.makeSecret
import eu.clearlauncher.app.model.resetDockLook
import eu.clearlauncher.app.model.resetDrawer
import eu.clearlauncher.app.model.resetDrawerLook
import eu.clearlauncher.app.model.resetFolderLook
import eu.clearlauncher.app.model.resetGlobalIcons
import eu.clearlauncher.app.model.resetHomeLook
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
import eu.clearlauncher.app.ui.hasWallpaperAccess
import eu.clearlauncher.app.ui.rememberWallpaper
import eu.clearlauncher.app.ui.requestWallpaperAccess
import eu.clearlauncher.app.ui.LocalLauncherModel
import eu.clearlauncher.app.ui.ResetSymbol
import eu.clearlauncher.app.ui.rememberIconShape

private enum class Screen(val title: String) {
    Main("Einstellungen"),
    Wallpaper("Hintergrund"),
    Look("Darstellung"),
    Agenda("Agenda"),
    HiddenApps("Apps ausblenden"),
    SecretApps("Apps verstecken"),
    Backup("Sichern & Wiederherstellen"),
}

/** [tab] is the short name in the area switch, where four long names do not fit. */
private enum class Area(val tab: String, val accent: Accent) {
    Icons("Icons", Accent.Orange),
    Home("Home", Accent.Blue),
    Dock("Dock", Accent.Cyan),
    Folder("Ordner", Accent.Yellow),
    Drawer("Drawer", Accent.Purple),
    Glass("Glas", Accent.Teal);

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
        private const val STATE_SCREEN = "state_screen"
        private const val STATE_DIRECT = "state_direct"
    }

    private val model get() = (application as ClearLauncherApp).model
    private var screen by mutableStateOf(Screen.Main)
    private var area by mutableStateOf(Area.Home)
    /** Changes on every return to the settings, so the wallpaper and its access are checked again. */
    private var resumed by mutableStateOf(0)
    /** Opened straight on a page from the homescreen menu; back then leaves the settings. */
    private var openedDirectly = false
    /** A backup read from a file, waiting for the user to confirm the restore. */
    private var pendingRestore by mutableStateOf<eu.clearlauncher.app.model.Backup?>(null)

    private val createBackup = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@registerForActivityResult
        val app = applicationContext
        model.scope.launch {
            val ok = model.backup.export(uri)
            Toast.makeText(app, if (ok) "Gesichert" else "Sichern fehlgeschlagen", Toast.LENGTH_SHORT).show()
        }
    }

    private val openBackup = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        val app = applicationContext
        model.scope.launch {
            val backup = model.backup.read(uri)
            if (backup == null) {
                Toast.makeText(app, "Keine clearlauncher-Sicherung", Toast.LENGTH_LONG).show()
            } else {
                pendingRestore = backup
            }
        }
    }

    private val wallpapers: WallpaperBrowser by viewModels {
        viewModelFactory { initializer { WallpaperBrowser(UnsplashClient(BuildConfig.UNSPLASH_ACCESS_KEY, OkHttpClient())) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            screen = savedInstanceState.getString(STATE_SCREEN)?.let { name -> Screen.entries.find { it.name == name } } ?: Screen.Main
            openedDirectly = savedInstanceState.getBoolean(STATE_DIRECT)
        } else if (intent.getStringExtra(EXTRA_SCREEN) == SCREEN_WALLPAPER) {
            screen = Screen.Wallpaper
            openedDirectly = true
        } else if (intent.getStringExtra(EXTRA_SCREEN) == SCREEN_AGENDA) {
            screen = Screen.Agenda
            openedDirectly = true
        }
        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val scheme = if (isSystemInDarkTheme()) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            MaterialTheme(colorScheme = scheme) {
                CompositionLocalProvider(LocalLauncherModel provides model) {
                    BackHandler(screen != Screen.Main) { back() }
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
                        Screen.Look -> LookScreen()
                        Screen.Agenda -> ListScreen(Screen.Agenda) { AgendaSettings(it, resumed) }
                        Screen.HiddenApps -> ListScreen(Screen.HiddenApps) { HiddenAppsSettings(it) }
                        Screen.SecretApps -> ListScreen(Screen.SecretApps) { SecretAppsSettings(it) }
                        Screen.Backup -> ListScreen(Screen.Backup) { BackupSettings(it) }
                    }
                }
            }
        }
    }

    private fun back() {
        screen = when (screen) {
            Screen.Main -> return finish()
            Screen.Wallpaper -> when {
                wallpapers.selected != null -> {
                    wallpapers.selected = null
                    return
                }
                openedDirectly -> return finish()
                else -> Screen.Main
            }
            Screen.Look, Screen.Backup -> Screen.Main
            Screen.Agenda -> if (openedDirectly) return finish() else Screen.Main
            Screen.HiddenApps, Screen.SecretApps -> Screen.Look
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // The secret apps need the device lock again, so they are not restored.
        outState.putString(STATE_SCREEN, (if (screen == Screen.SecretApps) Screen.Look else screen).name)
        outState.putBoolean(STATE_DIRECT, openedDirectly)
    }

    /** The system's choice of wallpaper apps: own photos, live wallpapers, the phone's styles. */
    private fun openOtherWallpapers() {
        try {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Hintergrund"))
        } catch (e: android.content.ActivityNotFoundException) {
            Log.w("SettingsActivity", "No wallpaper picker", e)
        }
    }

    override fun onResume() {
        super.onResume()
        resumed++
    }

    override fun onStop() {
        super.onStop()
        // The list of secret apps needs the device lock again after leaving.
        if (screen == Screen.SecretApps) screen = Screen.Look
    }

    private fun updateAppearance(change: (Appearance) -> Appearance) =
        model.store.update { it.copy(appearance = change(it.appearance)) }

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
                if (main) {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AppLogo()
                                Spacer(Modifier.width(16.dp))
                                Text(screen.title, maxLines = 1, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                            }
                        },
                        colors = barColors,
                        expandedHeight = 88.dp,
                        scrollBehavior = scroll,
                    )
                } else {
                    LargeTopAppBar(
                        title = { Text(screen.title, maxLines = 1, fontWeight = FontWeight.SemiBold) },
                        navigationIcon = {
                            IconButton(onClick = ::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") }
                        },
                        colors = barColors,
                        expandedHeight = 128.dp,
                        scrollBehavior = scroll,
                    )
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
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            if (!isDefault) {
                DefaultLauncherCard {
                    try {
                        startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                    } catch (e: android.content.ActivityNotFoundException) {
                        Log.w("SettingsActivity", "No home settings", e)
                    }
                }
            }
            NavigationRow("Hintergrund", "Vorschläge von Unsplash, eigene Fotos", WallpaperSymbol, Accent.Green) {
                screen = Screen.Wallpaper
            }
            NavigationRow("Icons", iconsSummary(layout), ShapesSymbol, Accent.Orange) {
                area = Area.Icons
                screen = Screen.Look
            }
            NavigationRow("Homescreen", homeSummary(layout), Icons.Outlined.Home, Accent.Blue) {
                area = Area.Home
                screen = Screen.Look
            }
            NavigationRow("Dock", dockSummary(layout), DockSymbol, Accent.Cyan) {
                area = Area.Dock
                screen = Screen.Look
            }
            NavigationRow("Ordner", folderSummary(layout), FolderSymbol, Accent.Yellow) {
                area = Area.Folder
                screen = Screen.Look
            }
            NavigationRow("App-Drawer", drawerSummary(layout), DrawerSymbol, Accent.Purple) {
                area = Area.Drawer
                screen = Screen.Look
            }
            NavigationRow("Glas", glassSummary(layout), GlassSymbol, Accent.Teal) {
                area = Area.Glass
                screen = Screen.Look
            }
            NavigationRow("Agenda", "Termine und Aufgaben links vom Homescreen", Icons.Outlined.DateRange, Accent.Red) {
                screen = Screen.Agenda
            }
            NavigationRow("Sichern & Wiederherstellen", "Einstellungen in einer Datei sichern", BackupSymbol, Accent.Pink) {
                screen = Screen.Backup
            }
            SectionDivider()
            SectionHeader("Über")
            InfoRow("Version", BuildConfig.VERSION_NAME, Icons.Outlined.Info)
            InfoRow("Wetterdaten", "MET Norway (CC BY 4.0)", Icons.Outlined.Info)
            InfoRow("Entwickler", "Timo Genzen · timogenzen.de", Icons.Outlined.Person) {
                openUrl("https://timogenzen.de")
            }
            InfoRow("Website", "clearlauncher.eu", Icons.Outlined.Home) { openUrl("https://clearlauncher.eu") }
        }
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: android.content.ActivityNotFoundException) {
            Log.w("SettingsActivity", "No browser for $url", e)
        }
    }

    @Composable
    private fun BackupSettings(padding: PaddingValues) {
        val last by model.backup.lastBackup.collectAsState()
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            NavigationRow(
                "Sichern",
                if (last == 0L) "Noch keine Sicherung" else "Zuletzt am ${formatBackupTime(last)}",
            ) { createBackup.launch(model.backup.suggestedFileName()) }
            NavigationRow("Wiederherstellen", "Ersetzt Homescreen, Aussehen und Agenda-Auswahl") {
                openBackup.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
            }
        }
        pendingRestore?.let { backup ->
            ConfirmDialog(
                title = "Alles ersetzen?",
                text = "Die Sicherung vom ${formatBackupTime(backup.createdAt)} ersetzt Homescreen, Dock, Ordner, " +
                    "Widgets, Aussehen und Agenda-Auswahl.",
                confirmLabel = "Wiederherstellen",
                onDismiss = { pendingRestore = null },
            ) {
                val app = applicationContext
                model.scope.launch {
                    val message = model.backup.restore(backup)
                    Toast.makeText(app, message, Toast.LENGTH_LONG).show()
                }
            }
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
                "clearlauncher als Standard-Launcher festlegen",
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(12.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = colors.onSurface)
        }
    }

    private fun iconsSummary(layout: Layout): String {
        val icons = layout.appearance.icons
        val labels = if (icons.labels) "mit Beschriftung" else "ohne Beschriftung"
        return "Für alle Bereiche: ${icons.sizePercent} %, ${icons.shape.label}, $labels"
    }

    private fun homeSummary(layout: Layout) =
        "Raster ${layout.columns} × ${layout.rows}, Icons ${layout.appearance.home.sizePercent} %, ${layout.appearance.iconShape.label}"

    private fun dockSummary(layout: Layout): String {
        val dock = layout.appearance.dock
        if (!dock.enabled) return "Aus"
        val background = if (dock.background) ", mit Hintergrund" else ""
        return "${layout.dock.size} Plätze$background"
    }

    private fun folderSummary(layout: Layout): String {
        val folder = layout.appearance.folder
        return "Vorschau ${folder.preview.label}, ${folder.columns} Spalten geöffnet"
    }

    private fun glassSummary(layout: Layout): String {
        val glass = layout.appearance.glass
        return if (glass.kind == GlassKind.Off) "Aus" else "${glass.kind.label}, Unschärfe ${glass.blurPercent} %"
    }

    private fun drawerSummary(layout: Layout): String {
        val a = layout.appearance
        val grid = if (a.drawerSameAsHome) "Wie Homescreen" else "${a.drawer.columns} Spalten, Icons ${a.drawer.icons.sizePercent} %"
        val hidden = if (layout.drawerHidden.isEmpty()) "" else ", ${layout.drawerHidden.size} ausgeblendet"
        return grid + hidden
    }

    /** Preview on the wallpaper, area switch and the settings of that area. */
    @Composable
    private fun LookScreen() {
        val layout by model.store.layout.collectAsState()
        // Grid changes always start from the layout as it was when the page opened,
        // so trying a smaller grid and going back puts every item back in its place.
        val base = remember { model.store.layout.value }
        val colors = MaterialTheme.colorScheme
        var confirmLookReset by remember { mutableStateOf(false) }
        if (confirmLookReset) {
            val (what, keeps) = when (area) {
                Area.Icons -> "Icon-Pack, Hintergrund, Icongröße, Icon-Form und Beschriftung dieser Seite" to
                    "Homescreen, Dock und Drawer behalten ihre Einstellungen."
                Area.Home -> "Raster 4 × 8, Icongröße, Icon-Form, Beschriftung und Seitenanzeige" to
                    "Apps und Widgets, die nicht mehr passen, rücken auf freie Plätze."
                Area.Dock -> "Anzeige, Plätze, Icongröße, Beschriftung und Hintergrund des Docks" to "Die Apps im Dock bleiben."
                Area.Folder -> "Vorschau, Hintergrund, Deckkraft und Spalten der Ordner" to "Die Ordner und ihre Apps bleiben."
                Area.Drawer -> "Raster, Icons, Hintergrund und Tastatur-Einstellung des Drawers" to
                    "Angepinnte, ausgeblendete und versteckte Apps bleiben."
                Area.Glass -> "Art, Unschärfe und Tönung des Glases" to "Der eigene Hintergrund des Drawers bleibt."
            }
            ConfirmDialog(
                title = "${area.tab}: Aussehen zurücksetzen?",
                text = "$what gehen auf den Standard zurück. $keeps",
                onDismiss = { confirmLookReset = false },
            ) {
                model.store.update {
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
        val wallpaper = rememberWallpaper(resumed)
        val wallpaperAccess = remember(resumed) { hasWallpaperAccess() }
        // Laid out like Smart Launcher's "Allgemeine Darstellung": back and reset on top, the big
        // title below, the preview as a rounded card, then the area tabs and the settings.
        // Padding by value, not statusBarsPadding(): that would use up the insets, and the
        // previews lay out a whole screen below the status bar themselves.
        val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        Column(Modifier.fillMaxSize().background(colors.surface).padding(top = statusBar)) {
            Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = ::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück", tint = colors.onSurface) }
                Spacer(Modifier.weight(1f))
                FilledTonalIconButton(
                    onClick = { confirmLookReset = true },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.padding(end = 8.dp).size(48.dp),
                ) { Icon(ResetSymbol, "Aussehen zurücksetzen") }
            }
            Text(
                Screen.Look.title,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 16.dp),
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    // The preview takes a third of the room below the title, the settings the rest.
                    .weight(1f)
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(colors.surfaceContainerHigh),
            ) {
                val previewModifier = Modifier.fillMaxSize()
                val glassFrame = remember { GlassFrame() }
                CompositionLocalProvider(LocalPreviewWallpaper provides wallpaper) {
                  ProvideGlass(layout.appearance, resumed, glassFrame) {
                    when (area) {
                        // A grid of apps with the global values, so icons show even under widgets.
                        Area.Icons -> IconsPreview(layout, previewModifier)
                        Area.Home -> HomePreview(layout, previewModifier)
                        // The dock's settings show the bottom of the screen.
                        Area.Dock -> HomePreview(layout, previewModifier, bottom = true)
                        Area.Folder -> FolderSettingsPreview(layout, previewModifier)
                        Area.Drawer -> DrawerPreview(layout, previewModifier)
                        // Glass shows on a folder: its tile and the opened folder.
                        Area.Glass -> FolderSettingsPreview(layout, previewModifier)
                    }
                  }
                }
                if (!wallpaperAccess) {
                    Text(
                        "Hintergrundbild in der Vorschau zeigen",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black.copy(alpha = 0.45f))
                            .clickable { requestWallpaperAccess() }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
            Column(Modifier.fillMaxWidth().weight(2f)) {
                AreaTabs()
                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                    when (area) {
                        Area.Icons -> GlobalIconSettings(layout)
                        Area.Home -> HomeSettings(layout, base)
                        Area.Dock -> DockSettings(layout, base)
                        Area.Folder -> FolderSettings(layout)
                        Area.Drawer -> DrawerSettings(layout)
                        Area.Glass -> GlassSettings(layout, wallpaperAccess)
                    }
                    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                }
            }
        }
    }

    /** The five areas with the symbols and colours of the main page; the chosen one sits on a pill. */
    @Composable
    private fun AreaTabs() {
        val colors = MaterialTheme.colorScheme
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
                        .selectable(selected = selected, role = Role.Tab) { area = entry }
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
                        entry.tab,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) colors.onSurface else colors.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }

    private fun updateIcons(change: (GlobalIcons) -> GlobalIcons) = updateAppearance { it.copy(icons = change(it.icons)) }

    /** Icon look for all areas at once; the button copies it into homescreen, dock and drawer. */
    @Composable
    private fun GlobalIconSettings(layout: Layout) {
        val a = layout.appearance
        val icons = a.icons
        IconPackSection(
            model = model,
            current = a.iconPack,
            fallback = a.iconPackFallback,
            onPack = { pack -> updateAppearance { it.copy(iconPack = pack) } },
            onFallback = { on -> updateAppearance { it.copy(iconPackFallback = on) } },
        )
        ChoiceRow("Hintergrund", IconBackground.entries, a.iconBackground, { it.label }) { b ->
            updateAppearance { it.copy(iconBackground = b) }
        }
        Text(
            "Gilt für Apps mit ihrem normalen Icon. Wäre das Logo darauf kaum zu sehen, behält die App ihren eigenen Hintergrund.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        SectionHeader("Icons für alle Bereiche")
        IconSizeRow(icons.sizePercent) { p -> updateIcons { it.copy(sizePercent = p) } }
        ShapePicker(icons.shape, "Wird mit dem Knopf unten für Homescreen, Dock, Ordner und Drawer übernommen") { s ->
            updateIcons { it.copy(shape = s) }
        }
        SwitchRow("Beschriftung", "App-Namen unter den Icons", icons.labels) { on -> updateIcons { it.copy(labels = on) } }
        val applied = a.withGlobalIcons() == a
        var confirmApply by remember { mutableStateOf(false) }
        FilledTonalButton(
            onClick = { confirmApply = true },
            enabled = !applied,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
        ) { Text(if (applied) "Überall übernommen" else "In alle Bereiche übernehmen") }
        Text(
            if (applied) "Homescreen, Dock und Drawer zeigen die Icons so wie hier eingestellt."
            else "Homescreen, Dock oder Drawer weichen davon ab. Danach lässt sich jeder Bereich wieder einzeln anpassen.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        if (confirmApply) {
            val drawer = if (a.drawerSameAsHome) "" else " und Drawer"
            ConfirmDialog(
                title = "In alle Bereiche übernehmen?",
                text = "Homescreen, Dock$drawer bekommen Icongröße ${icons.sizePercent} %, Form „${icons.shape.label}“ " +
                    "und ${if (icons.labels) "Beschriftung" else "keine Beschriftung"}. Raster, Plätze und Hintergründe bleiben.",
                confirmLabel = "Übernehmen",
                onDismiss = { confirmApply = false },
            ) { updateAppearance { it.withGlobalIcons() } }
        }
    }

    @Composable
    private fun HomeSettings(layout: Layout, base: Layout) {
        val a = layout.appearance
        SectionHeader("Raster")
        StepperRow("Spalten", layout.columns) { c -> model.store.update { it.withGridFrom(base, c, it.rows) } }
        StepperRow("Zeilen", layout.rows) { r -> model.store.update { it.withGridFrom(base, it.columns, r) } }
        SectionHeader("Icons")
        IconSizeRow(a.home.sizePercent) { p -> updateAppearance { it.copy(home = it.home.copy(sizePercent = p)) } }
        ShapePicker(
            a.iconShape,
            if (a.drawerSameAsHome) "Gilt für Homescreen, Dock, Ordner und Drawer" else "Gilt für Homescreen, Dock und Ordner",
        ) { s -> updateAppearance { it.copy(iconShape = s) } }
        SwitchRow("Beschriftung", "App-Namen unter den Icons auf dem Homescreen", a.home.labels) { on ->
            updateAppearance { it.copy(home = it.home.copy(labels = on)) }
        }
        SectionHeader("Seiten")
        SwitchRow("Seitenanzeige", "Punkte über dem Dock, wenn es mehrere Seiten gibt", a.pageIndicator) { on ->
            updateAppearance { it.copy(pageIndicator = on) }
        }
    }

    /** Changes that alter the dock's places reflow from [base], like grid changes. */
    private fun updateDockPlaces(base: Layout, change: (DockStyle) -> DockStyle) = model.store.update {
        it.copy(appearance = it.appearance.copy(dock = change(it.appearance.dock))).withGridFrom(base, it.columns, it.rows)
    }

    private fun updateDock(change: (DockStyle) -> DockStyle) = updateAppearance { it.copy(dock = change(it.dock)) }

    @Composable
    private fun DockSettings(layout: Layout, base: Layout) {
        val a = layout.appearance
        val dock = a.dock
        SwitchRow("Dock anzeigen", "Ausgeschaltet bekommt der Homescreen den Platz; die Apps im Dock bleiben gespeichert", dock.enabled) { on ->
            updateDock { it.copy(enabled = on) }
        }
        if (!dock.enabled) return
        SectionHeader("Plätze")
        SwitchRow("Wie Raster", "So viele Plätze, wie der Homescreen Spalten hat", dock.followGrid) { on ->
            // Switching off starts the own number from the current one, so nothing jumps.
            updateDockPlaces(base) { it.copy(followGrid = on, places = if (on) it.places else layout.dock.size) }
        }
        if (!dock.followGrid) {
            StepperRow("Plätze", dock.places) { n -> updateDockPlaces(base) { it.copy(places = n) } }
        }
        SectionHeader("Icons")
        SwitchRow("Icongröße wie Homescreen", "Sonst eigene Größe für die Icons im Dock", dock.iconPercent == null) { on ->
            updateDock { it.copy(iconPercent = if (on) null else a.home.sizePercent) }
        }
        dock.iconPercent?.let { percent ->
            IconSizeRow(percent) { p -> updateDock { it.copy(iconPercent = p) } }
        }
        SwitchRow("Beschriftung", "App-Namen unter den Icons im Dock", a.dockLabels) { on ->
            updateAppearance { it.copy(dockLabels = on) }
        }
        SectionHeader("Hintergrund")
        SwitchRow("Hintergrund", "Fläche hinter den Icons des Docks", dock.background) { on ->
            updateDock { it.copy(background = on) }
        }
        if (dock.background) {
            ChoiceRow("Farbe", PanelColor.entries, dock.backgroundColor, { it.label }) { c -> updateDock { it.copy(backgroundColor = c) } }
            SliderRow("Deckkraft", dock.backgroundOpacity, 10..100, 5, "%") { v -> updateDock { it.copy(backgroundOpacity = v) } }
            SliderRow("Eckenradius", dock.cornerRadius, MIN_DOCK_RADIUS..MAX_DOCK_RADIUS, 2, "dp") { v ->
                updateDock { it.copy(cornerRadius = v) }
            }
        }
        Text(
            "Ordner im Dock: eine App auf eine App im Dock ziehen.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
        )
    }

    private fun updateFolder(change: (FolderStyle) -> FolderStyle) = updateAppearance { it.copy(folder = change(it.folder)) }

    @Composable
    private fun FolderSettings(layout: Layout) {
        val folder = layout.appearance.folder
        SectionHeader("Ordner-Symbol")
        ChoiceRow("Vorschau", FolderPreview.entries, folder.preview, { it.label }) { p -> updateFolder { it.copy(preview = p) } }
        ChoiceRow("Hintergrund", PanelColor.entries, folder.color, { it.label }) { c -> updateFolder { it.copy(color = c) } }
        SliderRow("Deckkraft", folder.opacity, 0..100, 5, "%") { v -> updateFolder { it.copy(opacity = v) } }
        SectionHeader("Geöffneter Ordner")
        StepperRow("Spalten", folder.columns, MIN_FOLDER_COLUMNS, MAX_FOLDER_COLUMNS) { c -> updateFolder { it.copy(columns = c) } }
    }

    private fun updateGlass(change: (GlassStyle) -> GlassStyle) = updateAppearance { it.copy(glass = change(it.glass)) }

    /** Glass for dock, folders, drawer, menus and sheets. */
    @Composable
    private fun GlassSettings(layout: Layout, wallpaperAccess: Boolean) {
        val glass = layout.appearance.glass
        SectionHeader("Glas")
        ChoiceRow("Art", GlassKind.entries, glass.kind, { it.label }) { k -> updateGlass { it.copy(kind = k) } }
        if (glass.kind == GlassKind.Off) {
            Hint("Dock-Hintergrund, Ordner, Drawer, Menüs und Sheets liegen wie Glas über dem Hintergrundbild. " +
                "Milchglas zeichnet es weich, Liquid Glass bricht es zusätzlich am Rand wie eine Linse.")
            return
        }
        if (glass.kind == GlassKind.Liquid && Build.VERSION.SDK_INT < 33) {
            Hint("Liquid Glass braucht Android 13; hier erscheint es als Milchglas.")
        }
        if (!wallpaperAccess) {
            Hint("Für Glas muss clearlauncher das Hintergrundbild lesen dürfen. Bis dahin bleiben die Flächen farbig.")
            FilledTonalButton(
                onClick = { requestWallpaperAccess() },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
            ) { Text("Hintergrundbild lesen erlauben") }
        } else if (remember(resumed) { WallpaperManager.getInstance(this).wallpaperInfo != null }) {
            Hint("Bei einem Live-Hintergrund gibt es kein Glas; die Flächen bleiben farbig.")
        }
        SliderRow("Unschärfe", glass.blurPercent, 0..100, 5, "%") { v -> updateGlass { it.copy(blurPercent = v) } }
        SectionHeader("Tönung")
        ChoiceRow("Farbe", PanelColor.entries, glass.tint, { it.label }) { c -> updateGlass { it.copy(tint = c) } }
        SliderRow("Deckkraft", glass.tintOpacity, 0..100, 5, "%") { v -> updateGlass { it.copy(tintOpacity = v) } }
        Hint("Der Dock-Hintergrund wird zu Glas, wenn er unter „Dock“ eingeschaltet ist. Der Drawer hat unter „Drawer“ einen eigenen Hintergrund.")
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
    private fun DrawerSettings(layout: Layout) {
        val a = layout.appearance
        SectionHeader("Hintergrund")
        ChoiceRow("Hintergrund", DrawerBackground.entries, a.drawerBackground, { it.label }) { b ->
            updateAppearance { it.copy(drawerBackground = b) }
        }
        // The colour also counts when "wie Glas-Einstellung" finds glass switched off.
        if (a.drawerGlass() == GlassKind.Off) {
            ChoiceRow("Farbe", DrawerColor.entries, a.drawerColor, { it.label }) { c -> updateAppearance { it.copy(drawerColor = c) } }
            SliderRow("Deckkraft", a.drawerOpacity, 10..100, 5, "%") { v -> updateAppearance { it.copy(drawerOpacity = v) } }
        }
        SectionHeader("Raster und Icons")
        SwitchRow("Wie Homescreen", "Spalten, Icongröße, Icon-Form und Beschriftung vom Homescreen übernehmen", a.drawerSameAsHome) { on ->
            // Switching off starts the drawer's own values from what it shows now, so nothing jumps.
            updateAppearance { it.copy(drawerSameAsHome = on, drawer = if (on) it.drawer else layout.drawerStyle()) }
        }
        if (!a.drawerSameAsHome) {
            fun setOwn(change: (DrawerStyle) -> DrawerStyle) = updateAppearance { it.copy(drawer = change(it.drawer)) }
            val own = a.drawer
            StepperRow("Spalten", own.columns) { c -> setOwn { it.copy(columns = c) } }
            IconSizeRow(own.icons.sizePercent) { p -> setOwn { it.copy(icons = it.icons.copy(sizePercent = p)) } }
            ShapePicker(own.iconShape, "Gilt für den Drawer und den Ordner „Versteckt“") { s -> setOwn { it.copy(iconShape = s) } }
            SwitchRow("Beschriftung", "App-Namen unter den Icons im Drawer", own.icons.labels) { on ->
                setOwn { it.copy(icons = it.icons.copy(labels = on)) }
            }
        }
        SectionHeader("Suche")
        SwitchRow("Tastatur sofort öffnen", "Beim Öffnen des Drawers gleich ins Suchfeld schreiben", a.drawerKeyboard) { on ->
            updateAppearance { it.copy(drawerKeyboard = on) }
        }
        SectionHeader("Apps")
        NavigationRow(
            "Apps ausblenden",
            if (layout.drawerHidden.isEmpty()) "Keine ausgeblendet" else "${layout.drawerHidden.size} ausgeblendet",
        ) { screen = Screen.HiddenApps }
        SwitchRow(
            "Apps vom Homescreen ausblenden",
            "Apps auf dem Homescreen, in Ordnern dort und im Dock erscheinen nicht im Drawer",
            layout.hideHomeApps,
        ) { on -> model.store.update { it.copy(hideHomeApps = on) } }
        NavigationRow("Apps verstecken", "Nur im geschützten Ordner ganz unten im Drawer sichtbar") {
            DeviceAuth.authenticate(this@SettingsActivity, "Versteckte Apps") { screen = Screen.SecretApps }
        }
        var confirmReset by remember { mutableStateOf(false) }
        NavigationRow("Apps zurücksetzen", "Anpinnen, Ausblenden und Verstecken aufheben, Sortierung A–Z") {
            confirmReset = true
        }
        if (confirmReset) {
            ConfirmDialog(
                title = "Apps im Drawer zurücksetzen?",
                text = "Angepinnte, ausgeblendete und versteckte Apps werden wieder normal in der Liste angezeigt, " +
                    "sortiert von A bis Z. Das Aussehen bleibt, wie es ist.",
                onDismiss = { confirmReset = false },
            ) {
                val reset = { model.store.update { it.resetDrawer() } }
                // Resetting shows the secret apps again, so that needs the device lock.
                if (layout.secretApps.isEmpty()) reset()
                else DeviceAuth.authenticate(this@SettingsActivity, "Apps zurücksetzen") { reset() }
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
            model.store.update { if (on) it.hideInDrawer(app.key) else it.showInDrawer(app.key) }
        }
    }

    @Composable
    private fun SecretAppsSettings(padding: PaddingValues) {
        val apps by model.apps.apps.collectAsState()
        val layout by model.store.layout.collectAsState()
        AppSwitchList(padding, apps, { it.key in layout.secretApps }) { app, on ->
            model.store.update { if (on) it.makeSecret(app.key) else it.revealSecret(app.key) }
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
    confirmLabel: String = "Zurücksetzen",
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
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

/** Colour of a row's symbol, one per entry like in Smart Launcher; lighter on dark, deeper on light. */
private enum class Accent(private val dark: Long, private val light: Long) {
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
    onClick: () -> Unit,
) {
    Row(
        Modifier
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

/** A fact that cannot be changed, laid out like [NavigationRow]; with [onClick] it opens a link. */
@Composable
private fun InfoRow(title: String, value: String, symbol: ImageVector, onClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(symbol, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(24.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun SwitchRow(title: String, summary: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(16.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** Whole number from [min] to [max] with − and + buttons. */
@Composable
private fun StepperRow(title: String, value: Int, min: Int = MIN_GRID, max: Int = MAX_GRID, onChange: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        FilledTonalIconButton(onClick = { onChange(value - 1) }, enabled = value > min) {
            Text("−", style = MaterialTheme.typography.titleLarge)
        }
        Text(
            "$value",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(40.dp),
        )
        FilledTonalIconButton(onClick = { onChange(value + 1) }, enabled = value < max) {
            Text("+", style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun IconSizeRow(percent: Int, onChange: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Icongröße", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            Text("$percent %", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        StepSlider(percent, MIN_ICON_PERCENT..MAX_ICON_PERCENT, 5, onChange)
    }
}

/** A choice between a few named options, as chips in one row. */
@Composable
private fun <T> ChoiceRow(title: String, options: List<T>, current: T, label: (T) -> String, onChoose: (T) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface, modifier = Modifier.padding(horizontal = 24.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { option ->
                FilterChip(selected = option == current, onClick = { onChoose(option) }, label = { Text(label(option)) })
            }
        }
    }
}

/** A value on a slider in steps of [step], shown with its [unit]. */
@Composable
private fun SliderRow(title: String, value: Int, range: IntRange, step: Int, unit: String, onChange: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            Text("$value $unit", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        StepSlider(value, range, step, onChange)
    }
}

/**
 * Slider that snaps to multiples of [step] with a plain track. It gets no `steps`: those make
 * the track draw a dot for every step. Snapping happens here, and the shown value always comes
 * from the settings, so the thumb still jumps from step to step.
 */
@Composable
private fun StepSlider(value: Int, range: IntRange, step: Int, onChange: (Int) -> Unit) {
    Slider(
        value = value.toFloat(),
        onValueChange = { v -> onChange((Math.round(v / step) * step).coerceIn(range)) },
        valueRange = range.first.toFloat()..range.last.toFloat(),
    )
}

/** Tiles in each icon shape; the chosen one is highlighted. [scope] says where the shape applies. */
@Composable
private fun ShapePicker(current: IconShape, scope: String, onChoose: (IconShape) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(
            "Icon-Form",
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
                        .background(if (selected) colors.secondaryContainer else colors.surfaceContainerHigh)
                        .then(if (selected) Modifier.border(2.dp, colors.primary, tile) else Modifier)
                        .clickable(onClickLabel = shape.label) { onChoose(shape) }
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
                    Text(shape.label, style = MaterialTheme.typography.labelMedium, color = colors.onSurface)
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
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        items(apps, key = { it.key.toString() }) { app ->
            val checked = isOn(app)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onChange(app, !checked) }
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIconImage(app.key, 40.dp)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(app.label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    if (app.isWork) {
                        Text("Arbeit", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Switch(checked = checked, onCheckedChange = { onChange(app, it) })
            }
        }
    }
}

private fun formatBackupTime(millis: Long): String =
    java.time.format.DateTimeFormatter.ofPattern("d.M.yyyy, HH:mm")
        .format(java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()))
