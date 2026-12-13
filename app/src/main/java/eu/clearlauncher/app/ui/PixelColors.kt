package eu.clearlauncher.app.ui

import android.app.WallpaperManager
import android.os.Handler
import android.os.Looper
import androidx.annotation.ColorRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import eu.clearlauncher.app.data.mainColor
import eu.clearlauncher.app.data.readWallpaperColor
import eu.clearlauncher.app.data.wallpaperTone

/**
 * Material You tones the Pixel Launcher tints its surfaces with, from the system palette
 * (AOSP Launcher3, res/values-v31/colors.xml), light and dark with the system. Folders have
 * no tinted colour there (a fixed grey); here they take the menu's tone, as they look on Pixels.
 * The drawer uses the theme's surfaceDim, Launcher3's allAppsScrimColor.
 */
enum class PixelRole(@ColorRes val light: Int, @ColorRes val dark: Int) {
    /** Long-press menu (popupColorPrimary). */
    Menu(android.R.color.system_accent2_50, android.R.color.system_neutral2_800),
    /** Rows and round buttons inside the menu (popupColorSecondary). */
    MenuRow(android.R.color.system_neutral2_100, android.R.color.system_neutral1_900),
    /** Pressed or highlighted parts of the menu (popupColorTertiary). */
    MenuHighlight(android.R.color.system_neutral2_300, android.R.color.system_neutral2_700),
    /** Opened folder; also panels set to "Hintergrundbild" while the wallpaper's colour is unknown. */
    Folder(android.R.color.system_accent2_50, android.R.color.system_neutral2_800),
}

@Composable
fun PixelRole.color(): Color = colorResource(if (isSystemInDarkTheme()) dark else light)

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
    LocalWallpaperColor.current?.let { Color(wallpaperTone(it, isSystemInDarkTheme())) } ?: PixelRole.Folder.color()
