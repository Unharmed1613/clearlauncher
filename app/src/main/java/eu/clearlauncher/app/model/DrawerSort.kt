package eu.clearlauncher.app.model

import kotlinx.serialization.Serializable

/** Order of the drawer's app list (pinned apps keep their own order). */
@Serializable
enum class DrawerSort(val label: String) {
    Alphabetical("Alphabetisch"),
    NewestFirst("Zuletzt installiert"),
    OldestFirst("Zuerst installiert"),
    MostUsed("Meist verwendet"),
}

/**
 * Sorts [items] for the drawer. Ties (same install time, same usage, or no usage
 * data at all) fall back to alphabetical order, so the list never looks random.
 */
fun <T> sortForDrawer(
    items: List<T>,
    sort: DrawerSort,
    label: (T) -> String,
    installedAt: (T) -> Long,
    usage: (T) -> Long,
    collator: Comparator<in String>,
): List<T> {
    val alphabetical = compareBy(collator, label)
    val order = when (sort) {
        DrawerSort.Alphabetical -> alphabetical
        DrawerSort.NewestFirst -> compareByDescending(installedAt).then(alphabetical)
        DrawerSort.OldestFirst -> compareBy(installedAt).then(alphabetical)
        DrawerSort.MostUsed -> compareByDescending(usage).then(alphabetical)
    }
    return items.sortedWith(order)
}
