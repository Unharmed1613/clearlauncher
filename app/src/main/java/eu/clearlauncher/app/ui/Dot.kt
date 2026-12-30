package eu.clearlauncher.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.R
import eu.clearlauncher.app.model.AppKey
import eu.clearlauncher.app.notify.DotKey
import eu.clearlauncher.app.notify.dotKey
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private const val FADE_MS = 150

/** The apps whose icons carry a dot in the area being drawn; empty while the dots are off. */
val LocalNotificationDots = compositionLocalOf { emptySet<DotKey>() }

/** Draws [icon] of the given [size] with a dot in the icon's colour if [app] has a notification. */
@Composable
fun WithDot(app: AppKey?, size: Dp, icon: @Composable () -> Unit) {
    val dotted = app?.takeIf { it.dotKey() in LocalNotificationDots.current }
    // Icons that never had a dot, so all while the dots are off, do nothing more than before.
    var used by remember { mutableStateOf(false) }
    if (dotted != null && !used) used = true
    Box {
        icon()
        if (used) Dot(dotted, size, Modifier.align(Alignment.TopEnd))
    }
}

/** The dot of [dotted], fading out once that is null. */
@Composable
private fun Dot(dotted: AppKey?, size: Dp, modifier: Modifier) {
    val repo = LocalLauncherModel.current.apps
    val shape = LocalIconShape.current
    val version by repo.iconVersion.collectAsState()
    val accent = MaterialTheme.colorScheme.primary
    // Kept while the dot fades out; set only once known, so no dot changes its colour while appearing.
    var color by remember { mutableStateOf<Color?>(null) }
    LaunchedEffect(dotted, shape, version, accent) {
        if (dotted != null) color = repo.mainColor(dotted, shape)?.let { Color(it) } ?: accent
    }
    AnimatedVisibility(
        visible = dotted != null && color != null,
        modifier = modifier,
        enter = fadeIn(tween(FADE_MS)),
        exit = fadeOut(tween(FADE_MS)),
    ) {
        val fill = color ?: accent
        val description = stringResource(R.string.new_notification)
        Box(
            Modifier
                .size(dotSize(size))
                .background(fill, CircleShape)
                .border(1.5.dp, Color(dotBorder(fill.toArgb())), CircleShape)
                .semantics { contentDescription = description },
        )
    }
}

fun dotSize(icon: Dp): Dp = (icon / 4).coerceAtLeast(8.dp)

/** White around a dot, dark around a light one, so it stands out from an icon of the same colour. */
fun dotBorder(argb: Int): Int = if (Color(argb).luminance() >= 0.6f) 0xFF1B1B1F.toInt() else 0xFFFFFFFF.toInt()

/** Example dots for the previews in the settings: every third app, whatever really has a notification. */
fun previewDots(apps: List<AppKey>): Set<DotKey> =
    apps.filterIndexed { i, _ -> i % 3 == 0 }.map { it.dotKey() }.toSet()

/** Gives [content] the apps with a notification while the user has the dots on. */
@Composable
fun ProvideNotificationDots(content: @Composable () -> Unit) {
    val model = LocalLauncherModel.current
    val on by remember { model.store.layout.map { it.notificationDots }.distinctUntilChanged() }.collectAsState(false)
    val dots by model.notifications.dots.collectAsState()
    CompositionLocalProvider(LocalNotificationDots provides if (on) dots else emptySet(), content = content)
}
