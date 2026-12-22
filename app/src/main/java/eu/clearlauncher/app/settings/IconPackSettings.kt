package eu.clearlauncher.app.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import eu.clearlauncher.app.LauncherModel
import eu.clearlauncher.app.R
import eu.clearlauncher.app.data.IconPackInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Section "Icon-Pack" of the icon settings: the pack for all areas and what happens to apps the
 * pack has no icon for. Changes apply at once.
 */
@Composable
internal fun IconPackSection(
    model: LauncherModel,
    current: String?,
    fallback: Boolean,
    onPack: (String?) -> Unit,
    onFallback: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val lock = LocalSettingsLock.current
    // Re-read the packs whenever the list of apps changes (a pack installed or removed).
    // Packs without a launcher icon do not change that list, but they do raise the icon version.
    val apps by model.apps.apps.collectAsState()
    val version by model.apps.iconVersion.collectAsState()
    // Null while loading, so no hint flashes up before the packs are known.
    val loaded by produceState<List<IconPackInfo>?>(null, apps, version) {
        value = withContext(Dispatchers.IO) { model.apps.iconPacks.installed() }
    }
    val packs = loaded.orEmpty()
    val chosen = packs.firstOrNull { it.packageName == current }
    var picking by rememberSaveable { mutableStateOf(false) }

    SectionHeader(stringResource(R.string.icon_pack))
    Row(
        // Opening the list is for choosing, so it is locked with the settings.
        Modifier.settingAnchor(SettingId.IconPack).lockable().fillMaxWidth().clickable { if (lock.locked) lock.requestUnlock() else picking = true }
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.icon_pack), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                chosen?.label ?: stringResource(R.string.system),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (loaded != null && current != null && chosen == null) {
        Hint(
            if (model.apps.iconPacks.isInstalled(current)) {
                stringResource(R.string.icon_pack_unfinished, current)
            } else {
                stringResource(R.string.icon_pack_missing, current)
            },
        )
    }
    if (chosen != null) {
        SwitchRow(
            stringResource(R.string.icon_pack_fallback),
            stringResource(R.string.icon_pack_fallback_summary),
            fallback,
            modifier = Modifier.settingAnchor(SettingId.IconPackFallback),
            onChange = onFallback,
        )
    }
    if (loaded != null && packs.isEmpty()) {
        Hint(stringResource(R.string.icon_pack_none))
        if (model.apps.hasPlayStore()) {
            FilledTonalButton(
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=icon%20pack&c=apps"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                        // Only after a successful start: if nothing opened, the next stop must lock again.
                        lock.externalStarted()
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
            ) { Text(stringResource(R.string.search_play_store)) }
        }
    }

    if (picking && !lock.locked) {
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text(stringResource(R.string.icon_pack)) },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    item {
                        PackRow(null, stringResource(R.string.system), current == null || chosen == null) {
                            if (!lock.locked) onPack(null)
                            picking = false
                        }
                    }
                    items(packs, key = { it.packageName }) { pack ->
                        PackRow(pack.packageName, pack.label, pack.packageName == current) {
                            if (!lock.locked) onPack(pack.packageName)
                            picking = false
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.close)) } },
        )
    }
}

@Composable
private fun PackRow(packageName: String?, label: String, selected: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, packageName) {
        value = packageName?.let {
            withContext(Dispatchers.IO) {
                runCatching { context.packageManager.getApplicationIcon(it).toBitmap(96, 96).asImageBitmap() }.getOrNull()
            }
        }
    }
    Row(
        Modifier.lockable().fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(Modifier.width(8.dp))
        val image = icon
        if (image != null) Image(image, null, Modifier.size(32.dp)) else Spacer(Modifier.size(32.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
    )
}
