package eu.clearlauncher.app.data

import eu.clearlauncher.app.model.AppKey

/** From how many characters on the search also looks for shortcuts and contacts. */
const val MIN_SEARCH_CHARS = 2

/** An app's shortcut ("New message") as the search sees it; [app] is the app it belongs to. */
data class ShortcutEntry(
    val app: AppKey,
    val appLabel: String,
    val shortLabel: String,
    val longLabel: String?,
    val id: String,
) {
    /** The name to show for [query]: the long one if only that contains it, so the hit explains itself. */
    fun shownLabel(query: String): String {
        val q = query.trim().searchable()
        return longLabel?.takeIf { q !in shortLabel.searchable() && q in it.searchable() } ?: shortLabel
    }
}

/**
 * The shortcuts whose short or long name contains [query], those with a word starting with it
 * first. Shortcuts of [excluded] (private) apps are never found.
 */
fun matchShortcuts(
    entries: List<ShortcutEntry>,
    query: String,
    excluded: Set<AppKey>,
    limit: Int = 5,
): List<ShortcutEntry> {
    val q = query.trim().searchable()
    if (q.length < MIN_SEARCH_CHARS) return emptyList()
    return entries.asSequence()
        .filter { it.app !in excluded }
        .mapNotNull { entry ->
            val names = listOfNotNull(entry.shortLabel, entry.longLabel).map { it.searchable() }
            when {
                names.any { it.hasWordStart(q) } -> entry to 0
                names.any { q in it } -> entry to 1
                else -> null
            }
        }
        .sortedBy { it.second }
        .map { it.first }
        .take(limit)
        .toList()
}

/** Whether [part] occurs at the start of this text or right after a character that belongs to no word. */
private fun String.hasWordStart(part: String): Boolean {
    var at = indexOf(part)
    while (at >= 0) {
        if (at == 0 || !this[at - 1].isLetterOrDigit()) return true
        at = indexOf(part, at + 1)
    }
    return false
}
