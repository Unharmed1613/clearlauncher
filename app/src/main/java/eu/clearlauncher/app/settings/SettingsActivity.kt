package eu.clearlauncher.app.settings

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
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
import androidx.compose.material3.TopAppBar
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
    HiddenApps("Apps ausblenden"),
    SecretApps("Apps verstecken"),
}

/** [tab] is the short name in the area switch, where four long names do not fit. */
private enum class Area(val tab: String) { Icons("Icons"), Home("Home"), Dock("Dock"), Folder("Ordner"), Drawer("Drawer") }

/**
 * clearlauncher's settings. "Homescreen" and "App-Drawer" open one page with a live
 * preview on top (the real wallpaper shows through) and the settings of the chosen area below.
 */
class SettingsActivity : ComponentActivity() {
    companion object {
        /** Intent extra naming the page to open, e.g. [SCREEN_WALLPAPER]. */
        const val EXTRA_SCREEN = "screen"
        const val SCREEN_WALLPAPER = "wallpaper"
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
                        Screen.HiddenApps -> ListScreen(Screen.HiddenApps) { HiddenAppsSettings(it) }
                        Screen.SecretApps -> ListScreen(Screen.SecretApps) { SecretAppsSettings(it) }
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
            Screen.Look -> Screen.Main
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

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun ListScreen(screen: Screen, content: @Composable (PaddingValues) -> Unit) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(screen.title) },
                    navigationIcon = {
                        IconButton(onClick = ::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") }
                    },
                )
            },
            content = content,
        )
    }

    @Composable
    private fun MainSettings(padding: PaddingValues) {
        val layout by model.store.layout.collectAsState()
        Column(Modifier.fillMaxSize().padding(padding)) {
            NavigationRow("Hintergrund", "Vorschläge von Unsplash, eigene Fotos") { screen = Screen.Wallpaper }
            SectionHeader("Aussehen")
            NavigationRow("Icons", iconsSummary(layout)) {
                area = Area.Icons
                screen = Screen.Look
            }
            NavigationRow("Homescreen", homeSummary(layout)) {
                area = Area.Home
                screen = Screen.Look
            }
            NavigationRow("Dock", dockSummary(layout)) {
                area = Area.Dock
                screen = Screen.Look
            }
            NavigationRow("Ordner", folderSummary(layout)) {
                area = Area.Folder
                screen = Screen.Look
            }
            NavigationRow("App-Drawer", drawerSummary(layout)) {
                area = Area.Drawer
                screen = Screen.Look
            }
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
                Area.Icons -> "Icongröße, Icon-Form und Beschriftung dieser Seite" to
                    "Homescreen, Dock und Drawer behalten ihre Einstellungen."
                Area.Home -> "Raster 4 × 8, Icongröße, Icon-Form, Beschriftung und Seitenanzeige" to
                    "Apps und Widgets, die nicht mehr passen, rücken auf freie Plätze."
                Area.Dock -> "Anzeige, Plätze, Icongröße, Beschriftung und Hintergrund des Docks" to "Die Apps im Dock bleiben."
                Area.Folder -> "Vorschau, Hintergrund, Deckkraft und Spalten der Ordner" to "Die Ordner und ihre Apps bleiben."
                Area.Drawer -> "Raster, Icons und Tastatur-Einstellung des Drawers" to
                    "Angepinnte, ausgeblendete und versteckte Apps bleiben."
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
                    }
                }
            }
        }
        val wallpaper = rememberWallpaper(resumed)
        val wallpaperAccess = remember(resumed) { hasWallpaperAccess() }
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    // The preview takes a third of the screen, the settings the other two.
                    .weight(1f)
                    // With the wallpaper inside the frame, the real one around it is dimmed.
                    .background(if (wallpaper != null) Color.Black.copy(alpha = 0.6f) else Color.Transparent)
                    .statusBarsPadding(),
            ) {
                Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = ::back) {
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.3f)),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück", tint = Color.White) }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(Screen.Look.title, style = OnWallpaperTitle, modifier = Modifier.weight(1f))
                    IconButton(onClick = { confirmLookReset = true }) {
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.3f)),
                            contentAlignment = Alignment.Center,
                        ) { Icon(ResetSymbol, "Aussehen zurücksetzen", tint = Color.White) }
                    }
                }
                val previewModifier = Modifier.fillMaxWidth().weight(1f).padding(bottom = 16.dp)
                CompositionLocalProvider(LocalPreviewWallpaper provides wallpaper) {
                    when (area) {
                        // Shows the homescreen as it looks once the global values are applied.
                        Area.Icons -> HomePreview(layout.copy(appearance = layout.appearance.withGlobalIcons()), previewModifier)
                        Area.Home -> HomePreview(layout, previewModifier)
                        // The dock's settings zoom in on the lower half of the screen.
                        Area.Dock -> HomePreview(layout, previewModifier, focus = 0.5f..1f)
                        Area.Folder -> FolderSettingsPreview(layout, previewModifier)
                        Area.Drawer -> DrawerPreview(layout, previewModifier)
                    }
                }
                if (!wallpaperAccess) {
                    Text(
                        "Hintergrundbild in der Vorschau zeigen",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(bottom = 12.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black.copy(alpha = 0.35f))
                            .clickable { requestWallpaperAccess() }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(2f)
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(colors.surface),
            ) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp)) {
                    Area.entries.forEachIndexed { i, entry ->
                        SegmentedButton(
                            selected = area == entry,
                            onClick = { area = entry },
                            shape = SegmentedButtonDefaults.itemShape(i, Area.entries.size),
                            // No check mark: four areas need the room for their names.
                            icon = {},
                        ) { Text(entry.tab, maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium) }
                    }
                }
                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                    when (area) {
                        Area.Icons -> GlobalIconSettings(layout)
                        Area.Home -> HomeSettings(layout, base)
                        Area.Dock -> DockSettings(layout, base)
                        Area.Folder -> FolderSettings(layout)
                        Area.Drawer -> DrawerSettings(layout)
                    }
                    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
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

    @Composable
    private fun DrawerSettings(layout: Layout) {
        val a = layout.appearance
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

@Composable
private fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun NavigationRow(title: String, summary: String, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SwitchRow(title: String, summary: String, checked: Boolean, onChange: (Boolean) -> Unit) {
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
        Slider(
            value = percent.toFloat(),
            onValueChange = { onChange(Math.round(it / 5f) * 5) },
            valueRange = MIN_ICON_PERCENT.toFloat()..MAX_ICON_PERCENT.toFloat(),
            steps = (MAX_ICON_PERCENT - MIN_ICON_PERCENT) / 5 - 1,
        )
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
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange((Math.round(it / step) * step).coerceIn(range)) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = (range.last - range.first) / step - 1,
        )
    }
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
