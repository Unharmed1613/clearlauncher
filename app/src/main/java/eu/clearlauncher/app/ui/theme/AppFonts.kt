package eu.clearlauncher.app.ui.theme

import android.graphics.Typeface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import eu.clearlauncher.app.LauncherModel
import eu.clearlauncher.app.model.AppFont
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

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

/** The font chosen in the settings; changes at once with the setting. */
@Composable
fun rememberAppFont(model: LauncherModel): FontFamily? {
    val font by remember(model) { model.store.layout.map { it.appearance.font }.distinctUntilChanged() }
        .collectAsState(model.store.layout.value.appearance.font)
    return remember(font) { font.bundledFamily() }
}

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
