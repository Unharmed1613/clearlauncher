package eu.clearlauncher.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.R
import eu.clearlauncher.app.model.BuiltinWidgetItem
import eu.clearlauncher.app.model.panelRadius
import eu.clearlauncher.app.model.photoIndex
import java.time.Instant
import java.time.ZoneId

/** How far the user has tapped each photo widget on today; forgotten the next day or when Android ends the app. */
class PhotoTaps {
    private val counts = mutableStateMapOf<Long, Pair<Long, Int>>()

    fun taps(itemId: Long, epochDay: Long): Int = counts[itemId]?.takeIf { it.first == epochDay }?.second ?: 0

    fun tap(itemId: Long, epochDay: Long) {
        counts[itemId] = epochDay to taps(itemId, epochDay) + 1
    }
}

@Composable
private fun rememberEpochDay(): Long =
    Instant.ofEpochMilli(rememberMinuteClock()).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()

/** The user's own photos on the homescreen: another one every day, a tap shows the next. */
@Composable
fun PhotoWidget(item: BuiltinWidgetItem, width: Dp, height: Dp, ui: LauncherUiState, drag: DragController, actions: LauncherActions) {
    val day = rememberEpochDay()
    BuiltinWidgetFrame(item, ui, drag, onTap = {
        when (item.photos.size) {
            0 -> actions.pickPhotos(item.id)
            1 -> Unit
            else -> ui.photoTaps.tap(item.id, day)
        }
    }) {
        PhotoFace(
            item, width - BuiltinPadding * 2, height - BuiltinPadding * 2,
            index = photoIndex(item.photos.size, day, ui.photoTaps.taps(item.id, day)),
        )
    }
}

/** Today's photo, for the preview in the settings. */
@Composable
fun PhotoOfTheDay(item: BuiltinWidgetItem, width: Dp, height: Dp) =
    PhotoFace(item, width, height, photoIndex(item.photos.size, rememberEpochDay(), 0))

@Composable
fun PhotoFace(item: BuiltinWidgetItem, width: Dp, height: Dp, index: Int) {
    val model = LocalLauncherModel.current
    val file = item.photos.getOrNull(index)
    val sizePx = with(LocalDensity.current) { maxOf(width, height).roundToPx() }
    // The photo before stays until the next one is loaded, so nothing flashes in between.
    val photo by produceState<ImageBitmap?>(null, file, sizePx) {
        value = file?.let { model.photos.load(it, sizePx)?.asImageBitmap() }
    }
    val shown = photo.takeIf { file != null }
    if (shown != null) {
        val layout by model.store.layout.collectAsState()
        Image(
            shown,
            contentDescription = stringResource(R.string.photo),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(layout.appearance.panelRadius().dp)),
        )
    } else {
        BuiltinSurface {
            if (file == null) {
                val roomy = minOf(width, height) >= 90.dp
                Column(
                    Modifier.fillMaxSize().padding(8.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        WallpaperSymbol,
                        contentDescription = if (roomy) null else stringResource(R.string.photo_choose),
                        tint = LocalContentColor.current,
                        modifier = Modifier.size(28.dp),
                    )
                    if (roomy) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(R.string.photo_choose),
                            style = MaterialTheme.typography.bodyMedium,
                            color = LocalContentColor.current,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
