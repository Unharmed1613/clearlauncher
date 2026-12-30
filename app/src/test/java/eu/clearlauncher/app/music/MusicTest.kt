package eu.clearlauncher.app.music

import eu.clearlauncher.app.model.AppKey
import eu.clearlauncher.app.model.BuiltinKind
import eu.clearlauncher.app.model.Layout
import eu.clearlauncher.app.model.addBuiltinWidget
import eu.clearlauncher.app.model.removeItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicTest {
    // PlaybackState: PAUSE = 2, PLAY = 4, SKIP_TO_PREVIOUS = 16, SKIP_TO_NEXT = 32, PLAY_PAUSE = 512
    private fun s(pkg: String, title: String? = "T", playing: Boolean = false, actions: Long = 0) =
        SessionInfo(pkg, title, "K", playing, actions)

    @Test
    fun playingWinsThenAndroidsOrder() {
        assertEquals(1, pickSession(listOf(s("a"), s("b", playing = true)), emptySet()))
        assertEquals(0, pickSession(listOf(s("a"), s("b")), emptySet()))
    }

    @Test
    fun untitledAndSecretSessionsAreSkipped() {
        assertEquals(1, pickSession(listOf(s("a", title = " "), s("b")), emptySet()))
        assertNull(pickSession(listOf(s("a", playing = true)), setOf("a")))
    }

    @Test
    fun lastSongStaysWithoutSession() = assertEquals(
        Song("a", "Alt", null, playing = false, live = false, actions = 0),
        shownSong(null, LastSong("a", "Alt", null), emptySet()),
    )

    @Test
    fun rememberedSongOfSecretAppIsNotShown() = assertNull(shownSong(null, LastSong("a", "Alt", null), setOf("a")))

    @Test
    fun controlsFollowTheApp() {
        assertEquals(MusicControls(true, true, false), shownSong(s("a", actions = 16L or 512L), null, emptySet())!!.controls())
        // Without a running app: play opens it, the rest is faint.
        assertEquals(MusicControls(false, true, false), shownSong(null, LastSong("a", "Alt", null), emptySet())!!.controls())
    }

    @Test
    fun playPauseNeedsTheActionForTheState() {
        assertTrue(shownSong(s("a", playing = true, actions = 2), null, emptySet())!!.controls().playPause)
        assertFalse(shownSong(s("a", playing = true, actions = 4), null, emptySet())!!.controls().playPause)
        assertTrue(shownSong(s("a", actions = 4), null, emptySet())!!.controls().playPause)
    }

    @Test
    fun hasMusicFollowsTheWidget() {
        assertFalse(Layout().hasMusic())
        val (layout, id) = Layout().addBuiltinWidget(BuiltinKind.Music, 4, 2, 0)
        assertTrue(layout.hasMusic())
        assertFalse(layout.removeItem(id).hasMusic())
    }

    @Test
    fun onlyThePersonalCopyCountsAsHidden() {
        val layout = Layout(secretApps = listOf(AppKey("a", "c", 0), AppKey("b", "c", 10)))
        assertEquals(setOf("a"), layout.secretPackages(ownSerial = 0))
    }
}
