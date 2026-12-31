package eu.clearlauncher.app.ui

import android.app.WallpaperManager
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import eu.clearlauncher.app.data.mainColor
import eu.clearlauncher.app.data.readWallpaperColor
import eu.clearlauncher.app.data.wallpaperTone

/** What the launcher's own panels are painted with when they are not glass. */
enum class PanelRole(private val pick: (ColorScheme) -> Color) {
    /** Long-press menu. */
    Menu(ColorScheme::surfaceContainerHigh),
    /** Round buttons inside the menu: a step away from [Menu], or they would vanish on it. */
    MenuRow(ColorScheme::surfaceContainerHighest),
    /** Opened folder; also panels set to "Hintergrundbild" while the wallpaper's colour is unknown. */
    Folder(ColorScheme::surfaceContainerHigh);

    fun of(scheme: ColorScheme): Color = pick(scheme)
}

@Composable
fun PanelRole.color(): Color = of(MaterialTheme.colorScheme)

/** Main colour of the wallpaper ([rememberWallpaperColor]); null while unknown. */
val LocalWallpaperColor = staticCompositionLocalOf<Int?> { null }

/** The wallpaper's main colour, kept up to date when the wallpaper changes. */
@Composable
fun rememberWallpaperColor(): Int? {
    val context = LocalContext.current
    var color by remember(context) { mutableStateOf(readWallpaperColor(context)) }
    DisposableEffect(context) {
        val manager = WallpaperManager.getInstance(context)
        val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
            if (which and WallpaperManager.FLAG_SYSTEM != 0) color = colors?.mainColor()
        }
        manager.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
        onDispose { manager.removeOnColorsChangedListener(listener) }
    }
    return color
}

/** What "Hintergrundbild" looks like as a panel, light or dark with the system. */
@Composable
fun wallpaperPanelColor(): Color =
    LocalWallpaperColor.current?.let { Color(wallpaperTone(it, isSystemInDarkTheme())) } ?: PanelRole.Folder.color()
