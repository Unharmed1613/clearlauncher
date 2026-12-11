package eu.clearlauncher.app.ui

import androidx.annotation.ColorRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource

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
    /** Opened folder, folder tile and the dock background set to "Hintergrundbild". */
    Folder(android.R.color.system_accent2_50, android.R.color.system_neutral2_800),
}

@Composable
fun PixelRole.color(): Color = colorResource(if (isSystemInDarkTheme()) dark else light)
