package eu.clearlauncher.app.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class SearchResultsTest {
    private val app = AppKey("com.a", "com.a.Main", 0)

    @Test
    fun orderIsCalcAppsShortcutsContacts() = assertEquals(
        listOf(ResultGroup.Calculation, ResultGroup.Apps, ResultGroup.Shortcuts, ResultGroup.Contacts),
        resultGroups(hasCalc = true, hasApps = true, hasShortcuts = true, hasContacts = true),
    )

    @Test
    fun emptyGroupsLeftOut() = assertEquals(
        listOf(ResultGroup.Apps, ResultGroup.Contacts),
        resultGroups(hasCalc = false, hasApps = true, hasShortcuts = false, hasContacts = true),
    )

    @Test
    fun allEmptyMeansNoHit() = assertEquals(
        emptyList<ResultGroup>(),
        resultGroups(hasCalc = false, hasApps = false, hasShortcuts = false, hasContacts = false),
    )

    @Test
    fun enterCopiesCalculation() =
        assertEquals(EnterAction.Copy(BigDecimal(4)), enterAction("2+2", app))

    @Test
    fun enterLaunchesFirstAppOtherwise() =
        assertEquals(EnterAction.Launch(app), enterAction("2048", app))

    @Test
    fun enterWithNothing() =
        assertEquals(EnterAction.Nothing, enterAction("xyz", null))

    @Test
    fun playStoreGetsTrimmedText() = assertEquals("clear notes", playStoreQuery(" clear notes ", hasPlayStore = true))

    @Test
    fun noPlayStoreSearchWithoutText() = assertEquals(null, playStoreQuery("  ", hasPlayStore = true))

    @Test
    fun noPlayStoreSearchForCalculation() = assertEquals(null, playStoreQuery("2+2", hasPlayStore = true))

    @Test
    fun noPlayStoreSearchWithoutPlayStore() = assertEquals(null, playStoreQuery("notes", hasPlayStore = false))
}
