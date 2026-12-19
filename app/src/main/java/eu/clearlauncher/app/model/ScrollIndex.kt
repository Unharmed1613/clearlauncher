package eu.clearlauncher.app.model

import java.text.Normalizer
import java.util.Locale

/** One letter of the drawer's A–Z bar and the index of the first app in the list that starts with it. */
data class IndexLetter(val letter: String, val firstIndex: Int)

private val accents = Regex("\\p{Mn}+")

/**
 * The letter an app is filed under: its first letter without accents and in upper case
 * (Ä and É under A and E), the first character for scripts without such letters, and "#"
 * for digits, symbols and emoji.
 */
fun indexLetterOf(label: String, locale: Locale): String {
    val trimmed = label.trimStart()
    if (trimmed.isEmpty()) return "#"
    val codePoint = trimmed.codePointAt(0)
    if (!Character.isLetter(codePoint)) return "#"
    val first = String(Character.toChars(codePoint))
    val base = accents.replace(Normalizer.normalize(first, Normalizer.Form.NFD), "")
    return base.ifEmpty { first }.uppercase(locale)
}

/**
 * The letters of the A–Z bar for [labels], the drawer's list in its alphabetical order: only
 * letters that occur, each once, pointing at its first app.
 */
fun scrollIndex(labels: List<String>, locale: Locale): List<IndexLetter> {
    val seen = HashSet<String>()
    return labels.mapIndexedNotNull { i, label ->
        val letter = indexLetterOf(label, locale)
        if (seen.add(letter)) IndexLetter(letter, i) else null
    }
}

/** Every how many letters one is drawn, so that [count] letters fit into [height] without overlapping. */
fun letterStep(count: Int, height: Float, letterHeight: Float): Int =
    if (height <= 0f) 1 else kotlin.math.ceil(count * letterHeight / height).toInt().coerceAtLeast(1)
