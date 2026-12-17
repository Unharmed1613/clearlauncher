package eu.clearlauncher.app.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.R
import eu.clearlauncher.app.model.LabelColor
import eu.clearlauncher.app.model.LabelStyle
import eu.clearlauncher.app.model.MAX_LABEL_SP
import eu.clearlauncher.app.model.MIN_LABEL_SP

/** "12 sp" in the language's way. */
@Composable
private fun spFormat(): (Int) -> String {
    val resources = LocalContext.current.resources
    return remember(resources) { { v: Int -> resources.getString(R.string.sp_value, v) } }
}

/** Arrow that opens and closes the label details; points up while they are open. */
@Composable
private fun DetailsArrow(expanded: Boolean, onToggle: () -> Unit) {
    // Expand and collapse actions let TalkBack say whether the details are open.
    IconButton(
        onClick = onToggle,
        modifier = Modifier.semantics {
            if (expanded) collapse { onToggle(); true } else expand { onToggle(); true }
        },
    ) {
        Icon(
            Icons.Filled.KeyboardArrowDown,
            contentDescription = stringResource(R.string.label_details),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.rotate(if (expanded) 180f else 0f),
        )
    }
}

/**
 * The label switch of one area with an arrow beside it that opens [LabelDetails] below.
 * [key] keeps each area's arrow open or closed on its own; a search result for [id] opens it.
 */
@Composable
internal fun LabelSwitchRow(
    id: SettingId,
    key: String,
    summary: String,
    checked: Boolean,
    style: LabelStyle,
    onCheck: (Boolean) -> Unit,
    onStyle: (LabelStyle) -> Unit,
) {
    val jump = LocalSettingJump.current
    var expanded by rememberSaveable(key) { mutableStateOf(jump.target == id) }
    // Locked settings: the switch and its title are grey; the arrow still opens the details to look at.
    val lock = LocalSettingsLock.current
    val locked = lock.locked
    Row(
        Modifier
            .settingAnchor(id)
            .fillMaxWidth()
            // Locked, a tap anywhere on the row (padding and gaps too) asks for unlocking.
            .clickable { if (locked) lock.requestUnlock() else onCheck(!checked) }
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).lockable()) {
            Text(stringResource(R.string.labels), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DetailsArrow(expanded) { expanded = !expanded }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = if (locked) null else onCheck, modifier = Modifier.lockable())
    }
    AnimatedVisibility(expanded) { LabelDetails(style, onStyle) }
}

/**
 * Label details without a switch of their own: for the drawer while it follows the homescreen,
 * where only shadow and colour can be set (size and lines come from the homescreen).
 * A search result for [id] opens them.
 */
@Composable
internal fun LabelDetailsRow(id: SettingId, key: String, style: LabelStyle, onStyle: (LabelStyle) -> Unit) {
    val jump = LocalSettingJump.current
    var expanded by rememberSaveable(key) { mutableStateOf(jump.target == id) }
    Row(
        Modifier
            .settingAnchor(id)
            .fillMaxWidth()
            .clickable { expanded = !expanded }
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.label_details), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(stringResource(R.string.label_details_like_home), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DetailsArrow(expanded) { expanded = !expanded }
    }
    AnimatedVisibility(expanded) { LabelDetails(style, onStyle, sizeAndLines = false) }
}

/** Font size, lines, shadow and text colour of one area's labels; [sizeAndLines] false leaves out the first two. */
@Composable
internal fun LabelDetails(style: LabelStyle, onChange: (LabelStyle) -> Unit, sizeAndLines: Boolean = true) {
    val s = style.clamped()
    Column(Modifier.fillMaxWidth().padding(start = 16.dp)) {
        if (sizeAndLines) {
            ValueSlider(stringResource(R.string.font_size), s.sizeSp, LabelStyle().sizeSp, MIN_LABEL_SP..MAX_LABEL_SP, 1, spFormat()) { v ->
                onChange(s.copy(sizeSp = v))
            }
            ChoiceRow(stringResource(R.string.label_lines), listOf(1, 2), s.lines, { if (it == 1) R.string.lines_one else R.string.lines_two }) { n ->
                onChange(s.copy(lines = n))
            }
        }
        SwitchRow(stringResource(R.string.label_shadow), stringResource(R.string.label_shadow_summary), s.shadow) { on ->
            onChange(s.copy(shadow = on))
        }
        ChoiceRow(stringResource(R.string.text_color), LabelColor.entries, s.color, { it.label }) { c -> onChange(s.copy(color = c)) }
    }
}
