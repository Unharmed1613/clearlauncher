package eu.clearlauncher.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoStoreTest {
    @Test
    fun longestSideIs1280() {
        assertEquals(1280 to 960, photoSize(4000, 3000))
        assertEquals(960 to 1280, photoSize(3000, 4000))
        assertEquals(800 to 600, photoSize(800, 600))
        assertEquals(1280 to 1, photoSize(100_000, 10))
    }

    @Test
    fun namesFromABackupCannotLeaveTheFolder() {
        assertTrue(isPhotoName("0f-1a.jpg"))
        assertFalse(isPhotoName("../layout.json"))
        assertFalse(isPhotoName("a.png"))
        assertFalse(isPhotoName("a/b.jpg"))
    }
}
