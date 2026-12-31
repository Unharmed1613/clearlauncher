package eu.clearlauncher.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable

/** The colours every clear app shares, light or dark with the system; never the phone's own palette. */
@Composable
fun ClearTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (dark) ClearDark else ClearLight, content = content)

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
