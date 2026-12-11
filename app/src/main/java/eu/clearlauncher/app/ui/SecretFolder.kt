package eu.clearlauncher.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toAndroidRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.data.AppInfo

private const val SECRET_COLUMNS = 5  // as in the drawer

/** The protected folder's tile at the bottom of the drawer. */
@Composable
fun SecretFolderTile(onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    LabeledIcon(
        label = "Versteckt",
        labelStyle = MaterialTheme.typography.bodySmall.copy(color = colors.onSurface),
        modifier = Modifier
            .padding(vertical = 10.dp)
            .pointerInput(Unit) { detectTapGestures { onOpen() } },
    ) {
        Box(
            Modifier.size(IconSize).clip(CircleShape).background(colors.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Lock, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(26.dp))
        }
    }
}

/**
 * The unlocked protected folder, full screen over the drawer. Its apps can be started and
 * revealed, but not dragged anywhere: secret apps live only here. Starting one locks the folder again.
 */
@Composable
fun SecretFolderOverlay(apps: List<AppInfo>, ui: LauncherUiState) {
    val model = LocalLauncherModel.current
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.surfaceContainer)
            // Swallow taps on empty space so nothing behind the page reacts.
            .pointerInput(Unit) { detectTapGestures { } }
            .statusBarsPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(52.dp).clip(CircleShape).clickable(onClickLabel = "Schließen") { ui.lockSecret() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Schließen", tint = colors.onSurface)
            }
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Outlined.Lock, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Versteckt", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
        }
        if (apps.isEmpty()) {
            Text(
                "Keine versteckten Apps",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(SECRET_COLUMNS),
            contentPadding = PaddingValues(horizontal = 8.dp),
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            items(apps, key = { it.key.toString() }) { app ->
                LabeledIcon(
                    label = app.label,
                    labelStyle = MaterialTheme.typography.bodySmall.copy(color = colors.onSurface),
                    modifier = Modifier
                        .padding(vertical = 10.dp)
                        .itemGestures(app.key, object : ItemGestureCallbacks {
                            override fun onTap(bounds: Rect) {
                                model.apps.launch(app.key, bounds.toAndroidRect())
                                ui.lockSecret()
                            }
                            override fun onLongPress(bounds: Rect) {
                                ui.menu = MenuRequest(bounds, MenuKind.SecretApp(app.key))
                            }
                            override fun onDragStart(pointer: Offset, bounds: Rect) = Unit
                            override fun onDragMove(pointer: Offset) = Unit
                            override fun onDragEnd(pointer: Offset) = Unit
                            override fun onDragCancel() = Unit
                        }),
                ) { AppIconImage(app.key, IconSize) }
            }
            item(span = { GridItemSpan(maxLineSpan) }, key = "bottom") {
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            }
        }
    }
}
