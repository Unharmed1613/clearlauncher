package eu.clearlauncher.app.data

import org.xmlpull.v1.XmlPullParser
import kotlin.math.abs

/** An activity, as icon packs name it in appfilter.xml. */
data class ComponentKey(val packageName: String, val className: String)

/**
 * What an icon pack's appfilter.xml (ADW/Nova format) says: a picture per activity and the
 * template for apps without one (background [backs], [mask], overlay [upon], [scale] of the icon).
 */
data class AppFilter(
    val components: Map<ComponentKey, String>,
    val backs: List<String>,
    val mask: String?,
    val upon: String?,
    val scale: Float,
)

/** The template background for [packageName]: always the same one of [AppFilter.backs]. */
fun AppFilter.backFor(packageName: String): String? =
    if (backs.isEmpty()) null else backs[abs(packageName.hashCode() % backs.size)]

fun AppFilter.hasTemplate(): Boolean = backs.isNotEmpty() || mask != null || upon != null

/**
 * The activity in "ComponentInfo{package/class}", or null for anything else. Read without a
 * regular expression: Android's engine refuses patterns the JVM of the unit tests accepts.
 */
internal fun parseComponent(text: String): ComponentKey? {
    val start = text.indexOf(COMPONENT_START).takeIf { it >= 0 } ?: return null
    val end = text.indexOf('}', start).takeIf { it >= 0 } ?: return null
    val parts = text.substring(start + COMPONENT_START.length, end).split('/', limit = 2)
    if (parts.size < 2) return null
    val pkg = parts[0].trim()
    val cls = parts[1].trim()
    if (pkg.isEmpty() || cls.isEmpty()) return null
    return ComponentKey(pkg, if (cls.startsWith(".")) pkg + cls else cls)
}

private const val COMPONENT_START = "ComponentInfo{"

/** Reads appfilter.xml; broken entries are skipped and a broken file gives what was read until then. */
fun parseAppFilter(parser: XmlPullParser): AppFilter {
    val components = LinkedHashMap<ComponentKey, String>()
    val backs = mutableListOf<String>()
    var mask: String? = null
    var upon: String? = null
    var scale = 1f
    fun images(): List<String> = (0 until parser.attributeCount)
        .filter { parser.getAttributeName(it).startsWith("img") }
        .map { parser.getAttributeValue(it) }
        .filter { it.isNotBlank() }
    forEachStartTag(parser) {
        when (parser.name) {
            "item" -> {
                val drawable = parser.getAttributeValue(null, "drawable")?.takeIf { it.isNotBlank() }
                val component = parser.getAttributeValue(null, "component")?.let(::parseComponent)
                if (drawable != null && component != null) components.putIfAbsent(component, drawable)
            }
            "iconback" -> backs += images()
            "iconmask" -> mask = images().firstOrNull() ?: mask
            "iconupon" -> upon = images().firstOrNull() ?: upon
            "scale" -> parser.getAttributeValue(null, "factor")?.toFloatOrNull()
                ?.takeIf { it > 0f && it <= 2f }?.let { scale = it }
        }
    }
    return AppFilter(components, backs, mask, upon, scale)
}

/** The pictures listed in an icon pack's drawable.xml, each once, in their order. */
fun parseDrawableList(parser: XmlPullParser): List<String> {
    val names = LinkedHashSet<String>()
    forEachStartTag(parser) {
        if (parser.name == "item") parser.getAttributeValue(null, "drawable")?.takeIf { it.isNotBlank() }?.let(names::add)
    }
    return names.toList()
}

/** Calls [onTag] at every start tag; stops quietly where the file is broken. */
private inline fun forEachStartTag(parser: XmlPullParser, onTag: () -> Unit) {
    try {
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) onTag()
            event = parser.next()
        }
    } catch (e: Exception) {
        // Keep what was read.
    }
}
