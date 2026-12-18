package eu.clearlauncher.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class DrawerRowsTest {
    @Test
    fun allSectionsInOrder() {
        assertEquals(
            listOf(
                DrawerSection.Pinned, DrawerSection.UsageHint, DrawerSection.Personal,
                DrawerSection.WorkHeader, DrawerSection.Work, DrawerSection.SecretDivider, DrawerSection.Secret,
            ),
            drawerSections(hasPinned = true, usageHint = true, hasWork = true, hasSecret = true),
        )
    }

    @Test
    fun emptyOnesLeftOut() {
        assertEquals(
            listOf(DrawerSection.Personal),
            drawerSections(hasPinned = false, usageHint = false, hasWork = false, hasSecret = false),
        )
    }
}
