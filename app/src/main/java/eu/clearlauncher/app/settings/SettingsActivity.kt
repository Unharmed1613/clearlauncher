package eu.clearlauncher.app.settings

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import eu.clearlauncher.app.ClearLauncherApp
import eu.clearlauncher.app.DeviceAuth
import eu.clearlauncher.app.data.AppInfo
import eu.clearlauncher.app.model.Appearance
import eu.clearlauncher.app.model.DrawerStyle
import eu.clearlauncher.app.model.IconShape
import eu.clearlauncher.app.model.Layout
import eu.clearlauncher.app.model.MAX_GRID
import eu.clearlauncher.app.model.MAX_ICON_PERCENT
import eu.clearlauncher.app.model.MIN_GRID
import eu.clearlauncher.app.model.MIN_ICON_PERCENT
import eu.clearlauncher.app.model.drawerStyle
import eu.clearlauncher.app.model.hideInDrawer
import eu.clearlauncher.app.model.makeSecret
import eu.clearlauncher.app.model.revealSecret
import eu.clearlauncher.app.model.showInDrawer
import eu.clearlauncher.app.model.withGridFrom
import eu.clearlauncher.app.ui.AppIconImage
import eu.clearlauncher.app.ui.DrawerPreview
import eu.clearlauncher.app.ui.HomePreview
import eu.clearlauncher.app.ui.LocalLauncherModel
import eu.clearlauncher.app.ui.rememberIconShape

private enum class Screen(val title: String) {
    Main("Einstellungen"),
    Look("Darstellung"),
    HiddenApps("Apps ausblenden"),
    SecretApps("Apps verstecken"),
}

private enum class Area(val label: String) { Home("Homescreen"), Drawer("App-Drawer") }

/**
 * clearlauncher's settings. "Homescreen" and "App-Drawer" open one page with a live
 * preview on top (the real wallpaper shows through) and the settings of the chosen area below.
 */
class SettingsActivity : ComponentActivity() {
    private val model get() = (application as ClearLauncherApp).model
    private var screen by mutableStateOf(Screen.Main)
    private var area by mutableStateOf(Area.Home)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val context = LocalContext.current
            val scheme = if (isSystemInDarkTheme()) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            MaterialTheme(colorScheme = scheme) {
                CompositionLocalProvider(LocalLauncherModel provides model) {
                    BackHandler(screen != Screen.Main) { back() }
                    when (screen) {
                        Screen.Main -> ListScreen(Screen.Main) { MainSettings(it) }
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
            Screen.Look -> Screen.Main
            Screen.HiddenApps, Screen.SecretApps -> Screen.Look
        }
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
            SectionHeader("Aussehen")
            NavigationRow("Homescreen", homeSummary(layout)) {
                area = Area.Home
                screen = Screen.Look
            }
            NavigationRow("App-Drawer", drawerSummary(layout)) {
                area = Area.Drawer
                screen = Screen.Look
            }
        }
    }

    private fun homeSummary(layout: Layout) =
        "Raster ${layout.columns} × ${layout.rows}, Icons ${layout.appearance.home.sizePercent} %, ${layout.appearance.iconShape.label}"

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
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxWidth().weight(0.47f).statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = ::back) {
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.3f)),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück", tint = Color.White) }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(Screen.Look.title, style = OnWallpaperTitle)
                }
                val previewModifier = Modifier.fillMaxWidth().weight(1f).padding(bottom = 16.dp)
                when (area) {
                    Area.Home -> HomePreview(layout, previewModifier)
                    Area.Drawer -> DrawerPreview(layout, previewModifier)
                }
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(0.53f)
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(colors.surface),
            ) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp)) {
                    Area.entries.forEachIndexed { i, entry ->
                        SegmentedButton(
                            selected = area == entry,
                            onClick = { area = entry },
                            shape = SegmentedButtonDefaults.itemShape(i, Area.entries.size),
                        ) { Text(entry.label) }
                    }
                }
                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                    when (area) {
                        Area.Home -> HomeSettings(layout, base)
                        Area.Drawer -> DrawerSettings(layout)
                    }
                    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                }
            }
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
        SwitchRow("Beschriftung im Dock", "App-Namen unter den Icons im Dock", a.dockLabels) { on ->
            updateAppearance { it.copy(dockLabels = on) }
        }
        SectionHeader("Seiten")
        SwitchRow("Seitenanzeige", "Punkte über dem Dock, wenn es mehrere Seiten gibt", a.pageIndicator) { on ->
            updateAppearance { it.copy(pageIndicator = on) }
        }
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

/** Whole number from [MIN_GRID] to [MAX_GRID] with − and + buttons. */
@Composable
private fun StepperRow(title: String, value: Int, onChange: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        FilledTonalIconButton(onClick = { onChange(value - 1) }, enabled = value > MIN_GRID) {
            Text("−", style = MaterialTheme.typography.titleLarge)
        }
        Text(
            "$value",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(40.dp),
        )
        FilledTonalIconButton(onClick = { onChange(value + 1) }, enabled = value < MAX_GRID) {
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
