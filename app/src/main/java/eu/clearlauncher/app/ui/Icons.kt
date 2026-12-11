package eu.clearlauncher.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.clearlauncher.app.LauncherModel
import eu.clearlauncher.app.model.AppKey
import eu.clearlauncher.app.model.FolderItem

val LocalLauncherModel = staticCompositionLocalOf<LauncherModel> { error("LauncherModel missing") }

val IconSize = 54.dp

/** Label style on the wallpaper: white with a soft shadow, like the Pixel launcher. */
val HomeLabelStyle = TextStyle(
    color = Color.White,
    fontSize = 12.sp,
    shadow = Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 1f), 4f),
)

@Composable
fun AppIconImage(key: AppKey, size: Dp, modifier: Modifier = Modifier) {
    val repo = LocalLauncherModel.current.apps
    val px = with(LocalDensity.current) { size.roundToPx() }
    val version by repo.iconVersion.collectAsState()
    val bitmap by produceState(repo.cachedIcon(key), key, px, version) { value = repo.icon(key, px) }
    val image = bitmap
    if (image != null) {
        Image(image, contentDescription = null, modifier = modifier.size(size))
    } else {
        Box(modifier.size(size))
    }
}

/** Icon with label underneath, as on the homescreen, in folders and in the drawer. */
@Composable
fun LabeledIcon(
    label: String,
    labelStyle: TextStyle,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit,
) {
    Column(
        modifier = modifier.padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        icon()
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = labelStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Folder preview: up to four app icons on a tinted circle. */
@Composable
fun FolderIcon(folder: FolderItem, size: Dp, modifier: Modifier = Modifier) {
    val mini = size * 0.36f
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(size * 0.04f)) {
            folder.apps.take(4).chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(size * 0.04f)) {
                    row.forEach { AppIconImage(it, mini) }
                    if (row.size == 1) Spacer(Modifier.size(mini))
                }
            }
        }
    }
}

fun FolderItem.displayName(): String = name.ifBlank { "Ordner" }
