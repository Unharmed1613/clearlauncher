package eu.clearlauncher.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import eu.clearlauncher.app.R
import eu.clearlauncher.app.model.BuiltinWidgetItem
import eu.clearlauncher.app.music.MusicControls
import eu.clearlauncher.app.music.MusicShape
import eu.clearlauncher.app.music.Song
import eu.clearlauncher.app.music.controls
import eu.clearlauncher.app.music.musicShape
import eu.clearlauncher.app.ui.theme.LocalAppFont
import eu.clearlauncher.app.ui.theme.fixedLines

enum class MusicAction { Open, Previous, PlayPause, Next }

private val ButtonSize = 48.dp

/** The song that is playing, with its picture and the player's buttons. */
@Composable
fun MusicWidget(item: BuiltinWidgetItem, width: Dp, height: Dp, ui: LauncherUiState, drag: DragController, actions: LauncherActions) {
    val music = LocalLauncherModel.current.music
    val song by music.song.collectAsState()
    val cover by music.cover.collectAsState()
    val allowed by music.allowed.collectAsState()
    val onAction: (MusicAction) -> Unit = { action ->
        if (!allowed) actions.requestNotificationAccess() else when (action) {
            MusicAction.Open -> music.open()
            MusicAction.Previous -> music.previous()
            MusicAction.PlayPause -> music.playPause()
            MusicAction.Next -> music.next()
        }
    }
    BuiltinWidgetFrame(item, ui, drag, onTap = { onAction(MusicAction.Open) }) {
        val w = width - BuiltinPadding * 2
        val h = height - BuiltinPadding * 2
        MusicFace(item, song, cover, allowed, w, h, onAction)
    }
}

/** The widget as it looks now, for the preview in the settings. */
@Composable
fun MusicPreview(item: BuiltinWidgetItem, width: Dp, height: Dp) {
    val music = LocalLauncherModel.current.music
    val song by music.song.collectAsState()
    val cover by music.cover.collectAsState()
    val allowed by music.allowed.collectAsState()
    MusicFace(item, song, cover, allowed, width, height, onAction = null)
}

/** The widget's face; without [onAction] nothing in it takes taps. */
@Composable
fun MusicFace(
    item: BuiltinWidgetItem,
    song: Song?,
    cover: ImageBitmap?,
    allowed: Boolean,
    width: Dp,
    height: Dp,
    onAction: ((MusicAction) -> Unit)?,
) {
    val density = LocalDensity.current
    val shadow = if (item.onGlass) null else with(density) {
        Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 1.dp.toPx()), 6.dp.toPx())
    }
    // Sized to the widget, so the system font scale must not grow it past the edge.
    val font = LocalAppFont.current
    fun style(size: Dp, weight: FontWeight = FontWeight.Normal) = with(density) {
        TextStyle(fontFamily = font, lineHeightStyle = fixedLines(font), fontSize = size.toSp(), lineHeight = (size * 1.3f).toSp(), fontWeight = weight, shadow = shadow)
    }
    val content: @Composable () -> Unit = {
        if (!allowed || song == null) MusicHint(allowed, width, height, style(14.dp), onAction)
        else MusicSong(song, cover, width, height, style(16.dp, FontWeight.Medium), style(13.dp), onAction)
    }
    if (item.onGlass) BuiltinSurface(content)
    else CompositionLocalProvider(LocalContentColor provides Color.White) { content() }
}

/** No access yet, or no song so far. */
@Composable
private fun MusicHint(allowed: Boolean, width: Dp, height: Dp, style: TextStyle, onAction: ((MusicAction) -> Unit)?) {
    val text = stringResource(if (allowed) R.string.music_none else R.string.music_access)
    val color = LocalContentColor.current
    val open = if (onAction == null) Modifier else Modifier.widgetPartClick { onAction(MusicAction.Open) }
    val icon: @Composable () -> Unit = { Icon(MusicSymbol, contentDescription = null, tint = color, modifier = Modifier.size(28.dp)) }
    val label: @Composable () -> Unit = {
        Text(text, style = style, color = color, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    Box(Modifier.fillMaxSize().then(open).padding(8.dp), contentAlignment = Alignment.Center) {
        if (height >= 90.dp) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                icon()
                label()
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                icon()
                label()
            }
        }
    }
}

@Composable
private fun MusicSong(
    song: Song,
    cover: ImageBitmap?,
    width: Dp,
    height: Dp,
    titleStyle: TextStyle,
    artistStyle: TextStyle,
    onAction: ((MusicAction) -> Unit)?,
) {
    val shape = musicShape(width.value, height.value)
    val pad = if (height < 100.dp) 8.dp else 14.dp
    val gap = 12.dp
    val controls = remember(song) { song.controls() }
    val color = LocalContentColor.current
    val open = if (onAction == null) Modifier else Modifier.widgetPartClick { onAction(MusicAction.Open) }
    // The buttons next to the picture always keep their full size.
    val buttons = if (shape == MusicShape.Full) ButtonSize * 3 else ButtonSize
    val picture = min(height - pad * 2, width - pad * 2 - gap - buttons).coerceAtLeast(24.dp)
    val words: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier.then(open), verticalArrangement = Arrangement.Center) {
            Text(song.title, style = titleStyle, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
            song.artist?.let {
                Text(it, style = artistStyle, color = color.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    Row(
        Modifier.fillMaxSize().padding(pad),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (shape == MusicShape.Mini) Arrangement.Center else Arrangement.Start,
    ) {
        // Without words next to it the picture says what is playing.
        val spoken = listOfNotNull(song.title, song.artist).joinToString(", ")
        MusicPicture(
            song, cover, picture,
            if (shape == MusicShape.Mini) open.semantics { contentDescription = spoken } else Modifier,
        )
        Spacer(Modifier.width(gap))
        when (shape) {
            MusicShape.Mini -> PlayButton(song, controls, onAction)
            MusicShape.Row -> {
                words(Modifier.weight(1f).fillMaxHeight())
                PlayButton(song, controls, onAction)
            }
            MusicShape.Full -> Column(Modifier.weight(1f).fillMaxHeight()) {
                words(Modifier.weight(1f))
                // Like on every player: previous stays left, also in languages read from the right.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(Modifier.align(Alignment.CenterHorizontally)) {
                        MusicButton(PreviousSymbol, stringResource(R.string.music_previous), controls.previous, onAction, MusicAction.Previous)
                        PlayButton(song, controls, onAction)
                        MusicButton(NextSymbol, stringResource(R.string.music_next), controls.next, onAction, MusicAction.Next)
                    }
                }
            }
        }
    }
}

/** The song's picture, else the app's icon, else a note. */
@Composable
private fun MusicPicture(song: Song, cover: ImageBitmap?, size: Dp, modifier: Modifier) {
    val repo = LocalLauncherModel.current.apps
    val apps by repo.apps.collectAsState()
    val app = remember(apps, song.packageName) { apps.firstOrNull { it.key.packageName == song.packageName } }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        if (cover != null) {
            Image(
                cover, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)),
            )
        } else if (app != null) {
            AppIconImage(app.key, min(size, IconSize))
        } else {
            Icon(MusicSymbol, contentDescription = null, tint = LocalContentColor.current, modifier = Modifier.size(min(size, 32.dp)))
        }
    }
}

@Composable
private fun PlayButton(song: Song, controls: MusicControls, onAction: ((MusicAction) -> Unit)?) = MusicButton(
    if (song.playing) PauseSymbol else PlaySymbol,
    stringResource(if (song.playing) R.string.music_pause else R.string.music_play),
    controls.playPause, onAction, MusicAction.PlayPause, iconSize = 34.dp,
)

@Composable
private fun MusicButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onAction: ((MusicAction) -> Unit)?,
    action: MusicAction,
    iconSize: Dp = 28.dp,
) {
    val click = if (onAction == null) Modifier else Modifier.widgetPartClick(enabled = enabled) { onAction(action) }
    Box(Modifier.size(ButtonSize).then(click), contentAlignment = Alignment.Center) {
        Icon(
            icon, contentDescription = label, tint = LocalContentColor.current,
            modifier = Modifier.size(iconSize).alpha(if (enabled) 1f else 0.38f),
        )
    }
}
