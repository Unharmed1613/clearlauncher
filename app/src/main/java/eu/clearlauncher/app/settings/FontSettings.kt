package eu.clearlauncher.app.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.R
import eu.clearlauncher.app.data.LookFiles
import eu.clearlauncher.app.data.usableFont
import eu.clearlauncher.app.model.AppFont
import eu.clearlauncher.app.model.Appearance
import eu.clearlauncher.app.model.covers
import eu.clearlauncher.app.ui.theme.bundledFamily
import eu.clearlauncher.app.ui.theme.ownFamily

/** What to call [this]: the font's own name, or the description of the two that have none. */
@Composable
internal fun Appearance.fontTitle(): String = when (font) {
    AppFont.System -> stringResource(R.string.font_system)
    AppFont.Own -> ownFont?.name?.ifBlank { null } ?: stringResource(R.string.font_own)
    else -> font.title.orEmpty()
}

/** One row per font, each written in itself; a tap chooses it for everything at once. */
@Composable
internal fun FontSettings(
    appearance: Appearance,
    files: LookFiles,
    /** Language of the texts, for the hint on missing characters. */
    language: String,
    onChoose: (AppFont) -> Unit,
    /** Opens the choice of a font file. */
    onPickFile: () -> Unit,
) {
    Column(Modifier.selectableGroup().padding(top = 8.dp)) {
        AppFont.entries.filter { it != AppFont.Own }.forEach { font ->
            FontRow(
                title = font.title ?: stringResource(R.string.font_system),
                family = remember(font) { font.bundledFamily() } ?: FontFamily.Default,
                selected = appearance.font == font,
                hint = if (font.covers(language)) null else stringResource(R.string.font_partial),
            ) { onChoose(font) }
        }
        val own = appearance.ownFont
        val family = remember(own) { ownFamily(own?.let { files.file(it.file) }, ::usableFont) }
        // Without a file (or one that no longer loads) the row asks for one.
        FontRow(
            title = stringResource(R.string.font_own),
            family = family ?: FontFamily.Default,
            selected = appearance.font == AppFont.Own && family != null,
            summary = if (family == null) stringResource(R.string.font_own_summary) else own?.name,
            modifier = Modifier.settingAnchor(SettingId.FontOwn),
        ) { if (family == null) onPickFile() else onChoose(AppFont.Own) }
        if (family != null) {
            val lock = LocalSettingsLock.current
            TextButton(
                onClick = { if (lock.locked) lock.requestUnlock() else onPickFile() },
                modifier = Modifier.padding(start = 64.dp).lockable(),
            ) { Text(stringResource(R.string.font_replace)) }
        }
    }
}

@Composable
private fun FontRow(
    title: String,
    family: FontFamily,
    selected: Boolean,
    modifier: Modifier = Modifier,
    /** Below the title instead of nothing, such as the name of the file. */
    summary: String? = null,
    hint: String? = null,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val lock = LocalSettingsLock.current
    Row(
        modifier
            .lockable()
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton) { if (lock.locked) lock.requestUnlock() else onClick() }
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(20.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontFamily = family), color = colors.onSurface)
            if (summary != null) {
                Text(summary, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = family), color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            } else {
                Text(stringResource(R.string.font_sample), style = MaterialTheme.typography.bodyLarge.copy(fontFamily = family), color = colors.onSurfaceVariant)
            }
            if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
        }
    }
}
