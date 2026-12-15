package eu.clearlauncher.app.model

import androidx.annotation.StringRes
import eu.clearlauncher.app.R
import kotlinx.serialization.Serializable

/** Order of the drawer's app list (pinned apps keep their own order). */
@Serializable
enum class DrawerSort(@param:StringRes val label: Int) {
    Alphabetical(R.string.sort_alphabetical),
    NewestFirst(R.string.sort_newest),
    OldestFirst(R.string.sort_oldest),
    MostUsed(R.string.sort_most_used),
    /** By icon colour, see [iconColorKey]. */
    Colour(R.string.sort_colour),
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
    colour: (T) -> Float = { 0f },
): List<T> {
    val alphabetical = compareBy(collator, label)
    val order = when (sort) {
        DrawerSort.Alphabetical -> alphabetical
        DrawerSort.NewestFirst -> compareByDescending(installedAt).then(alphabetical)
        DrawerSort.OldestFirst -> compareBy(installedAt).then(alphabetical)
        DrawerSort.MostUsed -> compareByDescending(usage).then(alphabetical)
        DrawerSort.Colour -> compareBy(colour).then(alphabetical)
    }
    return items.sortedWith(order)
}
