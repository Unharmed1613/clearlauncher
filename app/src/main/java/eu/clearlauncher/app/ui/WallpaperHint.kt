package eu.clearlauncher.app.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.R
import eu.clearlauncher.app.data.WallpaperCopy
import eu.clearlauncher.app.data.showWallpaperHint
import eu.clearlauncher.app.wallpaper.takeWallpaper

private const val KEY_DISMISSED = "wallpaper_hint_dismissed"

/**
 * With large system text the card puts its button below the text: side by side the text would get
 * a column so narrow that the card fills the homescreen.
 */
internal fun stacksWallpaperHint(fontScale: Float): Boolean = fontScale >= 1.3f

/**
 * Card on the homescreen after the wallpaper was changed outside clearlauncher: glass needs a
 * picture of the new one. Swiped away, it stays away until the next change.
 */
@Composable
fun WallpaperHint(usesGlass: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("launcher", Context.MODE_PRIVATE) }
    var dismissed by remember { mutableIntStateOf(prefs.getInt(KEY_DISMISSED, 0)) }
    val status by WallpaperCopy.status.collectAsState()
    val current = status
    if (current == null || !showWallpaperHint(current, usesGlass, dismissed)) return
    val dismiss = {
        dismissed = current.id
        prefs.edit().putInt(KEY_DISMISSED, current.id).apply()
    }
    key(current.id) {
        SwipeToDismissBox(
            state = rememberSwipeToDismissBoxState(),
            backgroundContent = {},
            onDismiss = { dismiss() },
            modifier = modifier,
        ) {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                val stacked = stacksWallpaperHint(LocalDensity.current.fontScale)
                val button: @Composable () -> Unit = {
                    FilledTonalButton(onClick = { context.takeWallpaper() }) { Text(stringResource(R.string.wallpaper_take_button)) }
                }
                Row(
                    Modifier.padding(start = 20.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = if (stacked) Alignment.Top else Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            stringResource(if (current.copyId == null) R.string.wallpaper_hint_first else R.string.wallpaper_changed),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            stringResource(R.string.wallpaper_hint_why),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (stacked) Box(Modifier.padding(top = 8.dp)) { button() }
                    }
                    if (!stacked) button()
                    IconButton(onClick = dismiss) { Icon(Icons.Filled.Close, stringResource(R.string.close)) }
                }
            }
        }
    }
}
