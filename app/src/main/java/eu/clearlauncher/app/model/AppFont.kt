package eu.clearlauncher.app.model

import androidx.annotation.FontRes
import eu.clearlauncher.app.R
import kotlinx.serialization.Serializable

/**
 * The font of all of clearlauncher's texts. [title] is the font's own name (not translated; null
 * for the two that are described instead), [file] the font shipped with the app and [weights] the
 * weights it has. Characters a font lacks are shown in the system's font.
 */
@Serializable
enum class AppFont(val title: String?, @param:FontRes val file: Int?, val weights: IntRange) {
    /** The phone's font, as it always was. */
    System(null, null, 100..900),
    GoogleSans("Google Sans", R.font.google_sans, 400..700),
    Inter("Inter", R.font.inter, 100..900),
    Nunito("Nunito", R.font.nunito, 200..1000),
    Literata("Literata", R.font.literata, 200..900),
    Atkinson("Atkinson Hyperlegible", R.font.atkinson, 200..800),
    /** A file the user picked, see [Appearance.ownFont]. */
    Own(null, null, 400..400),
}

/** A font file of the user: [file] is its name in clearlauncher's own folder, [name] the one shown. */
@Serializable
data class OwnFont(val file: String, val name: String)

/**
 * Whether the font has the characters of [language] (ISO code), as far as clearlauncher is
 * translated. Always true for the system's font and for an own one, whose characters are unknown.
 */
fun AppFont.covers(language: String): Boolean {
    if (file == null) return true
    return when (language) {
        "ru", "uk" -> this != AppFont.Atkinson
        "ar", "hi" -> this == AppFont.GoogleSans
        "zh" -> false
        else -> true
    }
}
