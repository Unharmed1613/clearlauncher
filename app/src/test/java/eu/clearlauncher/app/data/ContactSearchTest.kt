package eu.clearlauncher.app.data

import eu.clearlauncher.app.model.Layout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactSearchTest {
    @Test
    fun effectiveNeedsBoth() {
        assertTrue(effectiveSearchContacts(setting = true, granted = true))
        assertFalse(effectiveSearchContacts(setting = true, granted = false))
        assertFalse(effectiveSearchContacts(setting = false, granted = true))
        assertFalse(effectiveSearchContacts(setting = false, granted = false))
    }

    @Test
    fun restoreWithoutPermissionStaysOff() =
        assertEquals(Layout(), Layout(searchContacts = true).restoreSearchContacts(fromBackup = true, granted = false))

    @Test
    fun restoreWithPermissionTurnsOn() =
        assertEquals(Layout(searchContacts = true), Layout().restoreSearchContacts(fromBackup = true, granted = true))

    @Test
    fun restoreKeepsItOffIfTheBackupHasItOff() =
        assertEquals(Layout(), Layout(searchContacts = true).restoreSearchContacts(fromBackup = false, granted = true))

    @Test
    fun onlyTheNameCounts() {
        // Android's own filter also finds numbers, mail addresses and companies.
        assertTrue(nameMatches("Zoë Müller", "zoe"))
        assertTrue(nameMatches("Zoë Müller", "muller zo"))
        assertFalse(nameMatches("Zoë Müller", "0171"))
        assertFalse(nameMatches("Zoë Müller", "zoe gmbh"))
        assertFalse(nameMatches("Zoë Müller", " "))
    }
}
