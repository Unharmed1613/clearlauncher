package eu.clearlauncher.app.text

import eu.clearlauncher.app.R
import eu.clearlauncher.app.settings.SettingId
import eu.clearlauncher.app.settings.place
import eu.clearlauncher.app.text.FileText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime
import java.util.Locale

class StringFilesTest {
    private val de = FileText.German
    private val en = FileText.English
    private val placeholder = Regex("%(\\d\\$[sd]|%)")

    @Test
    fun bothLanguagesHaveTheSameTexts() {
        assertEquals(de.strings.keys, en.strings.keys - "app_name")
        assertEquals(de.plurals.keys, en.plurals.keys)
    }

    @Test
    fun bothLanguagesUseTheSamePlaceholders() {
        fun used(text: String) = placeholder.findAll(text).map { it.value }.sorted().toList()
        for ((name, text) in de.strings) assertEquals(name, used(text), used(en.strings.getValue(name)))
        for ((name, forms) in de.plurals) for ((quantity, text) in forms) {
            assertEquals(name, used(text), used(en.plurals.getValue(name).getValue(quantity)))
        }
    }

    @Test
    fun noGermanIsLeftInEnglish() {
        val german = Regex("[äöüßÄÖÜ„]|\\b(und|oder|nicht|der|das|mit|Ordner|Uhr)\\b")
        for ((name, text) in en.strings) assertTrue("$name: $text", !german.containsMatchIn(text))
        for ((name, forms) in en.plurals) for (text in forms.values) assertTrue("$name: $text", !german.containsMatchIn(text))
    }

    @Test
    fun timesFollowTheClockFormat() {
        assertEquals("15:05", de.time(LocalTime.of(15, 5)))
        assertEquals("3:05 PM", en.time(LocalTime.of(15, 5)))
        assertEquals("12:00 AM", en.time(LocalTime.MIDNIGHT))
        assertEquals("15:05", FileText(Locale.US, is24h = true).time(LocalTime.of(15, 5)))
        assertEquals(listOf("0", "15"), listOf(0, 15).map(de::hour))
        assertEquals(listOf("12 AM", "3 PM"), listOf(0, 15).map(en::hour))
    }

    @Test
    fun everySettingHasSearchWords() {
        for (id in SettingId.entries) {
            val name = "search_" + id.name.replace(Regex("(?<=[a-z0-9])([A-Z])"), "_$1").lowercase()
            assertEquals(name, R.string::class.java.getField(name).getInt(null), id.keywords)
            for (file in listOf(en, de)) {
                // Name and place (area or page) are shown in the results.
                assertTrue("${id.name} title in ${file.locale}", file.get(id.title).isNotBlank())
                assertTrue("${id.name} place in ${file.locale}", file.get(id.place).isNotBlank())
                val words = file.strings[name].orEmpty().split(",").map { it.trim() }
                assertTrue("$name in ${file.locale}", words.isNotEmpty() && words.none { it.isEmpty() })
            }
        }
    }
}
