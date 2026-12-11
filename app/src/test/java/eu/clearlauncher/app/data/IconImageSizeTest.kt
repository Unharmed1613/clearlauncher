package eu.clearlauncher.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IconImageSizeTest {
    @Test
    fun sampleSizeKeepsSmallPictures() {
        assertEquals(1, sampleSizeFor(256, 256, 256))
    }

    @Test
    fun sampleSizeShrinksHugePictures() {
        // 30000 px would need gigabytes; sampled down it stays near the target.
        val s = sampleSizeFor(30000, 30000, 256)
        assertTrue(30000 / s in 256 until 512)
    }

    @Test
    fun restoredPicturesMustBeReasonable() {
        assertTrue(acceptableIconSize(256, 256))
        assertFalse(acceptableIconSize(30000, 30000))
        assertFalse(acceptableIconSize(0, 0))
        assertFalse(acceptableIconSize(-1, 256))
    }
}
