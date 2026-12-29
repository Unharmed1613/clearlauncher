package eu.clearlauncher.app.text

import eu.clearlauncher.app.text.FileText
import eu.clearlauncher.app.R
import org.w3c.dom.Element
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/** [AppText] straight from the string files, so tests check the wording the app really shows. */
class FileText(override val locale: Locale, override val is24h: Boolean = true) : AppText {
    val strings: Map<String, String>
    val plurals: Map<String, Map<String, String>>

    init {
        val folder = if (locale.language == "de") "values-de" else "values"
        // strings.xml and the texts of the shared info page (strings_info_page.xml).
        val roots = File("src/main/res/$folder").listFiles { file -> file.name.startsWith("strings") }!!.sorted()
            .map { DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(it).documentElement }
        strings = roots.flatMap { it.elements("string") }.associate { it.getAttribute("name") to it.text() }
        plurals = roots.flatMap { it.elements("plurals") }.associate { p ->
            p.getAttribute("name") to p.elements("item").associate { it.getAttribute("quantity") to it.text() }
        }
    }

    private fun Element.elements(tag: String) = getElementsByTagName(tag).let { l -> List(l.length) { l.item(it) as Element } }
    private fun Element.text() = textContent.replace("\\'", "'").replace("\\\"", "\"")

    override fun get(id: Int, vararg args: Any): String = format(strings.getValue(name(R.string::class.java, id)), args)

    override fun plural(id: Int, count: Int, vararg args: Any): String =
        format(plurals.getValue(name(R.plurals::class.java, id)).getValue(if (count == 1) "one" else "other"), args)

    private fun format(text: String, args: Array<out Any>) = if (args.isEmpty()) text else String.format(locale, text, *args)

    private fun name(type: Class<*>, id: Int) = type.fields.single { it.getInt(null) == id }.name

    /** What Android answers for these languages. */
    override fun datePattern(skeleton: String): String = when (locale.toLanguageTag() to skeleton) {
        "de-DE" to "EEEEdMMMM" -> "EEEE, d. MMMM"
        "de-DE" to "Md" -> "d.M."
        "en-US" to "EEEEdMMMM" -> "EEEE, MMMM d"
        "en-US" to "Md" -> "M/d"
        else -> error("No pattern for $locale $skeleton")
    }

    companion object {
        val German = FileText(Locale.GERMANY)
        val English = FileText(Locale.US, is24h = false)
        /** Writes weekdays in lower case; the wording itself stays English. */
        val Slovenian: AppText = object : AppText by English {
            override val locale = Locale.forLanguageTag("sl-SI")
            override fun datePattern(skeleton: String) = "EEEE, d. MMMM"
        }
    }
}
