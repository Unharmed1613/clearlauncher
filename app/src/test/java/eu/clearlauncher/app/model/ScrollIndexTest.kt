package eu.clearlauncher.app.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class ScrollIndexTest {
    private fun letters(labels: List<String>, locale: Locale = Locale.GERMAN) = scrollIndex(labels, locale).map { it.letter }

    @Test
    fun accentsGroupWithBaseLetter() {
        val index = scrollIndex(listOf("Ärzte", "Amazon", "Bahn"), Locale.GERMAN)
        assertEquals(listOf("A", "B"), index.map { it.letter })
        assertEquals(0, index[0].firstIndex)
        assertEquals(2, index[1].firstIndex)
    }

    @Test
    fun digitsAndSymbolsUnderHash() {
        val index = scrollIndex(listOf("1Password", "7-Zip", "@Home", "Bahn"), Locale.GERMAN)
        assertEquals(listOf("#", "B"), index.map { it.letter })
        assertEquals(0, index[0].firstIndex)
        assertEquals(3, index[1].firstIndex)
    }

    @Test
    fun emojiDoesNotCrash() {
        assertEquals(listOf("#", "B"), letters(listOf("😀 Smile", "Bahn")))
    }

    @Test
    fun nonLatinUsesFirstChar() {
        assertEquals(listOf("微", "支"), letters(listOf("微信", "支付宝"), Locale.CHINESE))
    }

    @Test
    fun onlyPresentLetters() {
        assertEquals(listOf("B", "Z"), letters(listOf("Bahn", "Zoom")))
    }

    @Test
    fun eacuteUnderE() {
        assertEquals(listOf("E"), letters(listOf("École", "Email"), Locale.FRENCH))
    }

    @Test
    fun hashOnlyOnceEvenWhenSplit() {
        // Collators may sort symbols between letters; "#" still appears once, at its first place.
        assertEquals(listOf("#", "A"), letters(listOf("1a", "Amazon", "2b")))
    }

    @Test
    fun emptyListHasNoLetters() {
        assertEquals(emptyList<String>(), letters(emptyList()))
    }

    @Test
    fun lettersAreThinnedOutWhenTheyDoNotFit() {
        assertEquals(1, letterStep(count = 26, height = 600f, letterHeight = 14f))
        assertEquals(2, letterStep(count = 45, height = 600f, letterHeight = 14f))
        assertEquals(5, letterStep(count = 200, height = 600f, letterHeight = 14f))
        assertEquals(1, letterStep(count = 0, height = 0f, letterHeight = 14f))
    }
}
