package eu.clearlauncher.app.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.R

/** A right clearlauncher asks for on its first start. Each one opens its own system page or dialog. */
enum class LauncherPermission(
    @param:StringRes val title: Int,
    @param:StringRes val purpose: Int,
    @param:StringRes val action: Int = R.string.allow,
) {
    Home(
        R.string.permission_home,
        R.string.permission_home_why,
    ),
    Widgets(
        R.string.permission_widgets,
        R.string.permission_widgets_why,
    ),
    Location(
        R.string.permission_location,
        R.string.permission_location_why,
    ),
    Calendar(
        R.string.permission_calendar,
        R.string.permission_calendar_why,
    ),
    GoogleTasks(
        R.string.permission_tasks,
        R.string.permission_tasks_why,
        R.string.permission_tasks_action,
    ),
    Usage(
        R.string.permission_usage,
        R.string.permission_usage_why,
    ),
}

/**
 * The welcome page after installation: every right clearlauncher needs in one list, each with
 * its purpose and an "Erlauben" button; granted ones show a tick. [granted] has no entry for a
 * right that cannot be asked for on this device (no widget or no Google services installed).
 * Above them clearlauncher's own wallpaper, switched off so nobody loses their own picture by
 * tapping straight through; [onDone] tells whether to set it.
 */
@Composable
fun OnboardingScreen(
    granted: Map<LauncherPermission, Boolean>,
    onRequest: (LauncherPermission) -> Unit,
    onDone: (useWallpaper: Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var useWallpaper by rememberSaveable { mutableStateOf(false) }
    // A launcher has nowhere to go back to; leaving is "Fertig".
    BackHandler {}
    Surface(Modifier.fillMaxSize(), color = colors.surface) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
            ) {
                Spacer(Modifier.height(48.dp))
                Text(stringResource(R.string.welcome_title), style = MaterialTheme.typography.headlineMedium, color = colors.onSurface)
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(R.string.welcome_text),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(32.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    WallpaperRow(useWallpaper) { useWallpaper = it }
                    LauncherPermission.entries.forEach { permission ->
                        val isGranted = granted[permission] ?: return@forEach
                        PermissionRow(permission, isGranted) { onRequest(permission) }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
            Button(
                onClick = { onDone(useWallpaper) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp).height(52.dp),
            ) {
                Text(if (granted.values.all { it }) stringResource(R.string.done) else stringResource(R.string.welcome_skip))
            }
        }
    }
}

/** clearlauncher's own wallpaper as a small picture, with the switch to use or skip it. */
@Composable
private fun WallpaperRow(use: Boolean, onChange: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val resources = LocalResources.current
    val picture = remember(resources) {
        // A quarter of the size is plenty for the thumbnail.
        val options = BitmapFactory.Options().apply { inSampleSize = 4 }
        resources.openRawResource(R.raw.default_wallpaper).use { BitmapFactory.decodeStream(it, null, options) }?.asImageBitmap()
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surfaceContainerHigh)
            .toggleable(use, role = Role.Switch, onValueChange = onChange)
            .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (picture != null) {
            Image(
                picture,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(56.dp, 104.dp).clip(RoundedCornerShape(12.dp)),
            )
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.welcome_wallpaper), style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.welcome_wallpaper_why), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.welcome_wallpaper_credit), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = use, onCheckedChange = null, modifier = Modifier.padding(end = 8.dp))
    }
}

@Composable
private fun PermissionRow(permission: LauncherPermission, granted: Boolean, onAllow: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surfaceContainerHigh)
            .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(permission.title), style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(permission.purpose), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        if (granted) {
            Icon(
                Icons.Filled.CheckCircle,
                contentDescription = stringResource(R.string.granted),
                tint = colors.primary,
                modifier = Modifier.padding(horizontal = 12.dp).size(28.dp),
            )
        } else {
            FilledTonalButton(onClick = onAllow) { Text(stringResource(permission.action)) }
        }
    }
}
