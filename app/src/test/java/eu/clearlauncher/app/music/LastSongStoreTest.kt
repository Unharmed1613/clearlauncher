package eu.clearlauncher.app.music

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LastSongStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val song = LastSong("a", "Title", "Artist")
    private fun store() = LastSongStore(folder.root.resolve("music"))

    @Test
    fun songAndCoverSurvive() {
        store().save(song, byteArrayOf(1, 2, 3))
        assertEquals(song, store().load())
        assertArrayEquals(byteArrayOf(1, 2, 3), store().cover()!!.readBytes())
    }

    @Test
    fun newSongWithoutCoverDropsTheOldPicture() {
        store().save(song, byteArrayOf(1))
        store().save(song.copy(title = "Other"), null)
        assertNull(store().cover())
    }

    @Test
    fun clearRemovesEverything() {
        store().save(song, byteArrayOf(1))
        store().clear()
        assertNull(store().load())
        assertNull(store().cover())
    }

    @Test
    fun brokenFileIsNoSong() {
        store().save(song, null)
        folder.root.resolve("music/last.json").writeText("{")
        assertNull(store().load())
    }

    @Test
    fun failedWriteIsNoCrashAndLeavesNoSong() {
        // Like a full storage: the folder cannot be made.
        folder.root.resolve("music").writeText("in the way")
        store().save(song, byteArrayOf(1))
        assertNull(store().load())
        assertNull(store().cover())
    }
}
