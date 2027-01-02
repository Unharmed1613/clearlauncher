package eu.clearlauncher.app.ui.theme

import android.graphics.Typeface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import eu.clearlauncher.app.LauncherModel
import eu.clearlauncher.app.data.usableFont
import eu.clearlauncher.app.model.AppFont
import eu.clearlauncher.app.model.Appearance
import java.io.File

/**
 * The chosen font for text whose style does not come from the theme's typography; null is the
 * system's font, and such a style is then exactly as it was without this setting.
 */
val LocalAppFont = staticCompositionLocalOf<FontFamily?> { null }

/** The weights clearlauncher's texts use, as far as a font with [range] has them. */
fun fontWeights(range: IntRange): List<Int> = listOf(300, 400, 500, 600, 700).filter { it in range }

/** The font shipped with the app; null for the system's and for an own one. */
fun AppFont.bundledFamily(): FontFamily? {
    val id = file ?: return null
    return FontFamily(
        fontWeights(weights).map { Font(id, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it))) },
    )
}

/**
 * Keeps lines as close to a style's line height as Compose allows, also a single one, with the text in
 * the middle. A tall font may still need a little more: where that matters the height is set as well.
 * Null for the system's font, whose texts stay as they always were.
 */
fun fixedLines(family: FontFamily?): LineHeightStyle? =
    if (family == null) null else LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None, LineHeightStyle.Mode.Tight)

/** Every style in [family]; unchanged for the system's font. */
fun Typography.withFamily(family: FontFamily?): Typography {
    if (family == null) return this
    fun TextStyle.inFamily() = copy(fontFamily = family)
    return copy(
        displayLarge = displayLarge.inFamily(),
        displayMedium = displayMedium.inFamily(),
        displaySmall = displaySmall.inFamily(),
        headlineLarge = headlineLarge.inFamily(),
        headlineMedium = headlineMedium.inFamily(),
        headlineSmall = headlineSmall.inFamily(),
        titleLarge = titleLarge.inFamily(),
        titleMedium = titleMedium.inFamily(),
        titleSmall = titleSmall.inFamily(),
        bodyLarge = bodyLarge.inFamily(),
        bodyMedium = bodyMedium.inFamily(),
        bodySmall = bodySmall.inFamily(),
        labelLarge = labelLarge.inFamily(),
        labelMedium = labelMedium.inFamily(),
        labelSmall = labelSmall.inFamily(),
    )
}

/**
 * The user's font in [file], or null if it is missing or not [usable]: asked before Compose loads it,
 * which would fail while drawing. It has one weight; bold is made from it.
 */
fun ownFamily(file: File?, usable: (File) -> Boolean): FontFamily? =
    file?.takeIf(usable)?.let { FontFamily(Font(it, FontWeight.Normal)) }

/** The font chosen in the settings, changing at once with them; null for the system's and for an own one that cannot be loaded. */
@Composable
fun rememberAppFont(model: LauncherModel): FontFamily? {
    val layout = model.store.layout.collectAsState()
    // Derived, so that only another font and not every change to the layout redraws everything.
    val chosen by remember(layout) { derivedStateOf { layout.value.appearance.chosenFont() } }
    return remember(chosen) {
        val (font, own) = chosen
        if (font == AppFont.Own) ownFamily(own?.let(model.lookFiles::file), ::usableFont) else font.bundledFamily()
    }
}

/** The font, and the file's name if it is the user's own. */
private fun Appearance.chosenFont(): Pair<AppFont, String?> = font to ownFont?.file?.takeIf { font == AppFont.Own }

/** [font] for [content], with the colours and shapes around it: for previews of another font. */
@Composable
fun ProvideAppFont(font: FontFamily?, content: @Composable () -> Unit) {
    val typography = remember(font) { Typography().withFamily(font) }
    MaterialTheme(colorScheme = MaterialTheme.colorScheme, typography = typography, shapes = MaterialTheme.shapes) {
        CompositionLocalProvider(LocalAppFont provides font, content = content)
    }
}

/** The chosen font for text drawn straight on a canvas. */
@Composable
fun appTypeface(): Typeface {
    val font = LocalAppFont.current ?: return Typeface.DEFAULT
    return LocalFontFamilyResolver.current.resolve(font).value as? Typeface ?: Typeface.DEFAULT
}
