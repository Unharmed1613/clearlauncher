package eu.clearlauncher.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LookFileUseTest {
    private val own = Appearance(font = AppFont.Own, ownFont = OwnFont("a.ttf", "Meine"))

    @Test
    fun filesInUseAreKept() {
        val layout = Layout(appearance = own)
        val offer = UndoOffer(UndoKind.Removed, null, Layout(appearance = own.copy(ownFont = OwnFont("b.ttf", "B"))), layout)
        val all = setOf("a.ttf", "b.ttf", "c.ttf", "d.jpg")
        assertEquals(setOf("d.jpg"), unusedLookFiles(all, layout, offer, pending = setOf("c.ttf")))
    }

    @Test
    fun ownFontStaysWhileAnotherFontIsChosen() =
        assertEquals(setOf("a.ttf"), Layout(appearance = own.copy(font = AppFont.Inter)).lookFiles())

    @Test
    fun missingFontFileMeansSystemFont() {
        val a = Layout(appearance = own).keepLookFiles { false }.appearance
        assertEquals(AppFont.System, a.font)
        assertNull(a.ownFont)
    }

    @Test
    fun missingOwnFileKeepsAnotherChosenFont() {
        val a = Layout(appearance = own.copy(font = AppFont.Inter)).keepLookFiles { false }.appearance
        assertEquals(AppFont.Inter, a.font)
        assertNull(a.ownFont)
    }
}
