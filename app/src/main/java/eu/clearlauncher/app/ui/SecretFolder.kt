package eu.clearlauncher.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAndroidRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.data.AppInfo

private const val SECRET_COLUMNS = 4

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
 * The unlocked protected folder. Its apps can be started and revealed, but not dragged
 * anywhere: secret apps live only here. Starting one locks the folder again.
 */
@Composable
fun SecretFolderOverlay(apps: List<AppInfo>, ui: LauncherUiState) {
    val model = LocalLauncherModel.current
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.3f))
                .pointerInput(Unit) { detectTapGestures { ui.lockSecret() } },
        )
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = colors.surfaceContainer,
            modifier = Modifier.align(Alignment.Center).fillMaxWidth(0.88f).wrapContentHeight(),
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 20.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Lock, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Versteckt", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
                }
                Spacer(Modifier.height(16.dp))
                if (apps.isEmpty()) {
                    Text(
                        "Keine versteckten Apps",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                    )
                }
                apps.chunked(SECRET_COLUMNS).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { app ->
                            LabeledIcon(
                                label = app.label,
                                labelStyle = MaterialTheme.typography.bodySmall.copy(color = colors.onSurface),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(vertical = 8.dp)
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
                        repeat(SECRET_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}
