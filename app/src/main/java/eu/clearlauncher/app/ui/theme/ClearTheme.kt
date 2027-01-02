package eu.clearlauncher.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily

/**
 * The colours every clear app shares, light or dark with the system; never the phone's own palette.
 * [font] is the one chosen for all texts, null the system's.
 */
@Composable
fun ClearTheme(dark: Boolean = isSystemInDarkTheme(), font: FontFamily? = null, content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (dark) ClearDark else ClearLight) { ProvideAppFont(font, content) }

/** The chosen chip of a row. Without this it looks like a secondary button. */
@Composable
fun clearChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
    selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
)

/** For lists with a switch in every row, where navy or white tracks would be too loud. */
@Composable
fun quietSwitchColors() = SwitchDefaults.colors(
    checkedTrackColor = MaterialTheme.colorScheme.tertiaryContainer,
    checkedThumbColor = MaterialTheme.colorScheme.onTertiaryContainer,
)
