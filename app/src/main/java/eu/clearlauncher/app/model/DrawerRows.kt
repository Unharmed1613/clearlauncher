package eu.clearlauncher.app.model

/** The parts of the drawer's list, in their order away from the search field. */
enum class DrawerSection { Pinned, UsageHint, Personal, WorkHeader, Work, SecretDivider, Secret }

/**
 * The drawer's sections in their order away from the search field; empty ones are left out.
 * With the drawer from the bottom the list is laid out in reverse, which mirrors this order.
 */
fun drawerSections(hasPinned: Boolean, usageHint: Boolean, hasWork: Boolean, hasSecret: Boolean): List<DrawerSection> =
    buildList {
        if (hasPinned) add(DrawerSection.Pinned)
        if (usageHint) add(DrawerSection.UsageHint)
        add(DrawerSection.Personal)
        if (hasWork) {
            add(DrawerSection.WorkHeader)
            add(DrawerSection.Work)
        }
        if (hasSecret) {
            add(DrawerSection.SecretDivider)
            add(DrawerSection.Secret)
        }
    }
