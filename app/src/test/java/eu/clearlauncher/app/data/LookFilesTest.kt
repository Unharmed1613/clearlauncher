package eu.clearlauncher.app.data

import eu.clearlauncher.app.ui.theme.ownFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File

class LookFilesTest {
    private fun file(start: String) = start.toByteArray(Charsets.ISO_8859_1) + ByteArray(8)

    @Test
    fun fontsAreKnownByTheirFirstBytes() {
        assertEquals("ttf", fontExtension(file("\u0000\u0001\u0000\u0000")))
        assertEquals("ttf", fontExtension(file("true")))
        assertEquals("otf", fontExtension(file("OTTO")))
        listOf("ttcf", "wOF2", "PK\u0003\u0004", "%PDF").forEach { assertNull(it, fontExtension(file(it))) }
        assertNull(fontExtension(ByteArray(2)))
    }

    @Test
    fun sameContentHasTheSameName() {
        assertEquals(lookFileName(byteArrayOf(1, 2), "ttf"), lookFileName(byteArrayOf(1, 2), "ttf"))
        assertNotEquals(lookFileName(byteArrayOf(1, 2), "ttf"), lookFileName(byteArrayOf(1, 3), "ttf"))
    }

    @Test
    fun onlyPlainNames() {
        assertTrue(isLookFileName(lookFileName(byteArrayOf(1), "otf")))
        assertTrue(isLookFileName("a".repeat(32) + ".jpg"))
        listOf("../a.ttf", "a/b.ttf", "a.exe", "", "a".repeat(32) + ".ttf/..").forEach { assertFalse(it, isLookFileName(it)) }
    }

    @Test
    fun readingStopsAtTheLimit() {
        assertEquals(4, readLimited(ByteArrayInputStream(ByteArray(4)), 4)!!.size)
        assertNull(readLimited(ByteArrayInputStream(ByteArray(5)), 4))
    }

    @Test
    fun nameOfAFontIsTheFileNameWithoutItsEnding() {
        assertEquals("Meine Schrift", fontName("Meine Schrift.ttf"))
        assertEquals("a.b", fontName("a.b.OTF"))
        assertEquals("x".repeat(40), fontName("x".repeat(60) + ".ttf"))
        assertEquals("", fontName(".ttf"))
    }

    /** The good case loads the file at once and needs Android. */
    @Test
    fun unusableOwnFontFallsBack() {
        assertNull(ownFamily(null) { true })
        assertNull(ownFamily(File("a.ttf")) { false })
    }
}
