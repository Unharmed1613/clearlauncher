package eu.clearlauncher.app.music

import org.junit.Assert.assertEquals
import org.junit.Test

class MusicFaceTest {
    @Test
    fun shapeFollowsTheRoom() {
        assertEquals(MusicShape.Mini, musicShape(170f, 80f)) // 2 × 1: picture, play
        assertEquals(MusicShape.Row, musicShape(350f, 80f)) // 4 × 1: picture, title, play
        assertEquals(MusicShape.Full, musicShape(350f, 170f)) // 4 × 2: everything
        assertEquals(MusicShape.Mini, musicShape(170f, 170f)) // narrow and high: no squeezed title
    }
}
