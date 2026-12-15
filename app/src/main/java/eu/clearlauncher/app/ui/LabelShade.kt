package eu.clearlauncher.app.ui

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import eu.clearlauncher.app.data.GlassImages
import eu.clearlauncher.app.data.SmallPicture
import eu.clearlauncher.app.data.WallpaperCopy
import eu.clearlauncher.app.data.darkContentOn
import eu.clearlauncher.app.model.Appearance
import eu.clearlauncher.app.model.dockIcons

/*
 * Label colour "Auto" on the wallpaper: decided once per area (homescreen grid, dock), after the
 * average of the taken-over wallpaper ([WallpaperCopy]) behind that area. Without the copy,
 * Android's hint whether the wallpaper supports dark text decides.
 */

/** The wallpaper as labels see it: a small picture of it (null without a copy) and Android's hint. */
@Immutable
class WallpaperShade(val picture: SmallPicture?, val darkTextHint: Boolean)

val LocalWallpaperShade = staticCompositionLocalOf { WallpaperShade(null, false) }

private fun WallpaperColors?.supportsDarkText(): Boolean =
    this != null && (colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0

/** Provides [LocalWallpaperShade], kept up to date when the wallpaper or its copy changes. */
@Composable
fun ProvideWallpaperShade(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val screen = remember(context) { context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds }
    var hint by remember(context) {
        mutableStateOf(runCatching { WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM).supportsDarkText() }.getOrDefault(false))
    }
    DisposableEffect(context) {
        val manager = WallpaperManager.getInstance(context)
        val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
            if (which and WallpaperManager.FLAG_SYSTEM != 0) hint = colors.supportsDarkText()
        }
        manager.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
        onDispose { manager.removeOnColorsChangedListener(listener) }
    }
    val status by WallpaperCopy.status.collectAsState()
    val picture by produceState<SmallPicture?>(null, status, screen) {
        value = GlassImages.small(context, screen.width(), screen.height())
    }
    val shade = remember(picture, hint) { WallpaperShade(picture, hint) }
    CompositionLocalProvider(LocalWallpaperShade provides shade) { content() }
}

/** The band of the screen an area covers, as fractions of the screen height. */
@Immutable
data class ScreenRows(val top: Float, val bottom: Float)

/**
 * Reports the band of the screen this element covers: of the preview's screen-sized [frame]
 * if there is one, otherwise of the window (the launcher fills the screen). Only the height
 * counts, so sliding sideways (pages, agenda) changes nothing.
 */
fun Modifier.screenRows(frame: GlassFrame?, onRows: (ScreenRows) -> Unit): Modifier = onGloballyPositioned { coords ->
    val box = frame?.coordinates?.takeIf { it.isAttached && it.findRootCoordinates() == coords.findRootCoordinates() }
        ?: coords.findRootCoordinates()
    val height = box.size.height.toFloat()
    if (height <= 0f) return@onGloballyPositioned
    val rect = box.localBoundingBoxOf(coords, clipBounds = false)
    onRows(ScreenRows(rect.top / height, rect.bottom / height))
}

/**
 * Average colour of the wallpaper behind [rows], or null without the copy or while the rows are
 * not yet known: then Android's hint decides, so the colour does not flip after the first frame.
 */
private fun WallpaperShade.averageBehind(rows: ScreenRows?): Int? =
    rows?.let { r -> picture?.averageOfRows(r.top, r.bottom) }

/** Whether "Auto" labels lying straight on the wallpaper in [rows] are dark. */
@Composable
fun wallpaperDarkLabels(rows: ScreenRows?): Boolean {
    val shade = LocalWallpaperShade.current
    return remember(shade, rows) {
        shade.averageBehind(rows)?.let { darkContentOn(0, 0f, it) } ?: shade.darkTextHint
    }
}

/** How the labels of one area are drawn: shown or not, text style and lines. */
@Immutable
data class AreaLabels(val shown: Boolean, val text: TextStyle, val lines: Int)

/** Labels of the homescreen grid lying in [rows]. */
@Composable
fun homeLabels(appearance: Appearance, rows: ScreenRows?): AreaLabels {
    val label = appearance.homeLabel.clamped()
    val dark = label.color.dark(wallpaperDarkLabels(rows))
    return AreaLabels(appearance.home.labels, label.textStyle(dark), label.lines)
}

/**
 * Labels of the dock lying in [rows]. "Auto" follows what is behind them: the wallpaper, or with
 * a background the glass (as text on glass does) or the dock's colour over the wallpaper.
 */
@Composable
fun dockLabels(appearance: Appearance, rows: ScreenRows?): AreaLabels {
    val label = appearance.dockLabel.clamped()
    val dock = appearance.dock
    val glass = LocalGlass.current
    val autoDark = when {
        !dock.background -> wallpaperDarkLabels(rows)
        glassActive(appearance.glass.kind) && glass != null -> glass.darkContent
        else -> {
            val panel = dock.backgroundColor.color(dock.backgroundOpacity)
            val shade = LocalWallpaperShade.current
            remember(shade, rows, panel) {
                // Without the copy: a stand-in for the wallpaper after Android's hint.
                val behind = shade.averageBehind(rows) ?: if (shade.darkTextHint) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
                darkContentOn(panel.toArgb(), panel.alpha, behind)
            }
        }
    }
    return AreaLabels(appearance.dockIcons().labels, label.textStyle(label.color.dark(autoDark)), label.lines)
}

/** [LabeledIcon] with the text style, switch and lines of its area's [labels]. */
@Composable
fun LabeledIcon(label: String, labels: AreaLabels, modifier: Modifier = Modifier, icon: @Composable () -> Unit) =
    LabeledIcon(label, labels.text, modifier, showLabel = labels.shown, lines = labels.lines, icon = icon)
