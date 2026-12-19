package eu.clearlauncher.app.model

/** The parts of the drawer's list, in their order away from the search field. */
enum class DrawerSection { Pinned, UsageHint, Personal, WorkHeader, Work, SecretDivider, Secret }

/**
 * The drawer's sections in their order away from the search field; empty ones are left out.
 * With the drawer from the bottom the list is laid out in reverse, which mirrors this order; only
 * the work heading still stands above its apps, otherwise it would look like that of the apps below.
 */
fun drawerSections(
    hasPinned: Boolean,
    usageHint: Boolean,
    hasWork: Boolean,
    hasSecret: Boolean,
    fromBottom: Boolean = false,
): List<DrawerSection> =
    buildList {
        if (hasPinned) add(DrawerSection.Pinned)
        if (usageHint) add(DrawerSection.UsageHint)
        add(DrawerSection.Personal)
        if (hasWork) {
            if (!fromBottom) add(DrawerSection.WorkHeader)
            add(DrawerSection.Work)
            if (fromBottom) add(DrawerSection.WorkHeader)
        }
        if (hasSecret) {
            add(DrawerSection.SecretDivider)
            add(DrawerSection.Secret)
        }
    }

/** Where a pinned app stands: its row from the top and its column in reading direction. */
data class PinnedCell(val column: Int, val row: Int)

/** Rows that [count] pinned apps need. */
fun pinnedRows(columns: Int, count: Int): Int = ((count + columns - 1) / columns).coerceAtLeast(1)

/**
 * The cell of the pinned app number [slot] of [count], in rows of [columns]. With the drawer
 * from the bottom the first row is the lowest one, next to the search field.
 */
fun pinnedCell(slot: Int, columns: Int, count: Int, fromBottom: Boolean): PinnedCell =
    PinnedCell(slot % columns, mirroredRow(slot / columns, columns, count, fromBottom))

private fun mirroredRow(row: Int, columns: Int, count: Int, fromBottom: Boolean): Int =
    if (fromBottom) pinnedRows(columns, count) - 1 - row else row

/** The reverse of [pinnedCell], for a finger in column [x] from the left and row [y] from the top; never outside the apps. */
fun pinnedSlotAt(x: Int, y: Int, columns: Int, count: Int, fromBottom: Boolean, rtl: Boolean): Int =
    (mirroredRow(y, columns, count, fromBottom) * columns + if (rtl) columns - 1 - x else x).coerceIn(0, (count - 1).coerceAtLeast(0))

/** Whether the drawer has its A–Z bar: only an alphabetical list has letters to jump to. */
fun Layout.hasDrawerScrollbar(): Boolean = appearance.drawerScrollbar && drawerSort == DrawerSort.Alphabetical
