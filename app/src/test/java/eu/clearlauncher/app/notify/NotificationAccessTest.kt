package eu.clearlauncher.app.notify

import eu.clearlauncher.app.model.Layout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationAccessTest {
    @Test
    fun dotsNeedSettingAndAccess() {
        assertTrue(effectiveDots(true, true))
        assertFalse(effectiveDots(true, false))
        assertFalse(effectiveDots(false, true))
        assertFalse(effectiveDots(false, false))
    }

    @Test
    fun restoreNeverTurnsDotsOnWithoutAccess() {
        assertFalse(Layout(notificationDots = true).restoreNotificationDots(true, granted = false).notificationDots)
        assertTrue(Layout().restoreNotificationDots(true, granted = true).notificationDots)
    }

    @Test
    fun helpOnlyForSideloadedAppsFromAndroid13() {
        assertEquals(AccessResult.Granted, accessResult(true, true, 35))
        assertEquals(AccessResult.ExplainRestricted, accessResult(false, true, 33))
        assertEquals(AccessResult.NotGranted, accessResult(false, true, 32))
        assertEquals(AccessResult.NotGranted, accessResult(false, false, 35))
    }
}
