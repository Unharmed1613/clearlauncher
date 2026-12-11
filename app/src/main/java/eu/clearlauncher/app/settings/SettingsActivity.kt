package eu.clearlauncher.app.settings

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.ClearLauncherApp
import eu.clearlauncher.app.DeviceAuth
import eu.clearlauncher.app.data.AppInfo
import eu.clearlauncher.app.model.hideInDrawer
import eu.clearlauncher.app.model.makeSecret
import eu.clearlauncher.app.model.revealSecret
import eu.clearlauncher.app.model.showInDrawer
import eu.clearlauncher.app.ui.AppIconImage
import eu.clearlauncher.app.ui.LocalLauncherModel

private enum class Screen(val title: String) {
    Main("Einstellungen"),
    HiddenApps("Apps ausblenden"),
    SecretApps("Apps verstecken"),
}

/**
 * clearlauncher's settings: a plain list for now. The live preview of the feature list
 * comes with the first appearance settings (grid, icon size).
 */
class SettingsActivity : ComponentActivity() {
    private val model get() = (application as ClearLauncherApp).model
    private var screen by mutableStateOf(Screen.Main)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val context = LocalContext.current
            val scheme = if (isSystemInDarkTheme()) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            MaterialTheme(colorScheme = scheme) {
                CompositionLocalProvider(LocalLauncherModel provides model) {
                    BackHandler(screen != Screen.Main) { screen = Screen.Main }
                    SettingsScaffold(screen, onBack = { if (screen == Screen.Main) finish() else screen = Screen.Main }) { padding ->
                        when (screen) {
                            Screen.Main -> MainSettings(padding)
                            Screen.HiddenApps -> HiddenAppsSettings(padding)
                            Screen.SecretApps -> SecretAppsSettings(padding)
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // The list of secret apps needs the device lock again after leaving.
        if (screen == Screen.SecretApps) screen = Screen.Main
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun SettingsScaffold(screen: Screen, onBack: () -> Unit, content: @Composable (PaddingValues) -> Unit) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(screen.title) },
                    navigationIcon = {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") }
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
            SectionHeader("App-Drawer")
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
            .padding(horizontal = 24.dp, vertical = 16.dp),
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
