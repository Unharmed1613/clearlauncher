package eu.clearlauncher.app.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.R

/** A right clearlauncher asks for on its first start. Each one opens its own system page or dialog. */
enum class LauncherPermission(@param:StringRes val title: Int, @param:StringRes val purpose: Int) {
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
    Usage(
        R.string.permission_usage,
        R.string.permission_usage_why,
    ),
    Files(
        R.string.permission_files,
        R.string.permission_files_why,
    ),
}

/**
 * The welcome page after installation: every right clearlauncher needs in one list, each with
 * its purpose and an "Erlauben" button; granted ones show a tick. [granted] has no entry for a
 * right that cannot be asked for on this device (no widget installed, for instance).
 */
@Composable
fun OnboardingScreen(
    granted: Map<LauncherPermission, Boolean>,
    onRequest: (LauncherPermission) -> Unit,
    onDone: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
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
                    LauncherPermission.entries.forEach { permission ->
                        val isGranted = granted[permission] ?: return@forEach
                        PermissionRow(permission, isGranted) { onRequest(permission) }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
            Button(
                onClick = onDone,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp).height(52.dp),
            ) {
                Text(if (granted.values.all { it }) stringResource(R.string.done) else stringResource(R.string.welcome_skip))
            }
        }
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
            FilledTonalButton(onClick = onAllow) { Text(stringResource(R.string.allow)) }
        }
    }
}
