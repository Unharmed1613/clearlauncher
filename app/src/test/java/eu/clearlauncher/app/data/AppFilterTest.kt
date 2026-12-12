package eu.clearlauncher.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.kxml2.io.KXmlParser
import java.io.StringReader

class AppFilterTest {
    private fun parser(xml: String) = KXmlParser().apply { setInput(StringReader(xml)) }

    @Test
    fun readsComponentsAndTemplate() {
        val filter = parseAppFilter(
            parser(
                """
                <resources>
                  <iconback img1="b1" img2="b2"/>
                  <iconmask img1="m"/>
                  <iconupon img1="u"/>
                  <scale factor="0.75"/>
                  <item component="ComponentInfo{com.a/com.a.Main}" drawable="a"/>
                  <item component="ComponentInfo{com.b/com.b.Start}" drawable="b"/>
                </resources>
                """.trimIndent(),
            ),
        )
        assertEquals(
            mapOf(ComponentKey("com.a", "com.a.Main") to "a", ComponentKey("com.b", "com.b.Start") to "b"),
            filter.components,
        )
        assertEquals(listOf("b1", "b2"), filter.backs)
        assertEquals("m", filter.mask)
        assertEquals("u", filter.upon)
        assertEquals(0.75f, filter.scale)
        assertTrue(filter.hasTemplate())
    }

    @Test
    fun expandsRelativeClassName() {
        val filter = parseAppFilter(parser("""<resources><item component="ComponentInfo{com.a/.Main}" drawable="a"/></resources>"""))
        assertEquals(mapOf(ComponentKey("com.a", "com.a.Main") to "a"), filter.components)
    }

    @Test
    fun skipsBrokenItems() {
        val filter = parseAppFilter(
            parser(
                """<resources>
                <item component="ComponentInfo{com.a/com.a.Main}"/>
                <item component=":LAUNCHER_ACTION_APP_DRAWER" drawable="x"/>
                <item component="ComponentInfo{com.b/com.b.Main}" drawable="b"/>
                </resources>""",
            ),
        )
        assertEquals(mapOf(ComponentKey("com.b", "com.b.Main") to "b"), filter.components)
        assertEquals(1f, filter.scale)
        assertEquals(false, filter.hasTemplate())
    }

    @Test
    fun malformedXmlGivesEmptyFilter() {
        val filter = parseAppFilter(parser("<resources><item"))
        assertTrue(filter.components.isEmpty())
    }

    @Test
    fun backForIsStablePerPackage() {
        val filter = AppFilter(emptyMap(), listOf("b1", "b2", "b3"), null, null, 1f)
        assertEquals(filter.backFor("com.example"), filter.backFor("com.example"))
        assertTrue(filter.backFor("com.example") in filter.backs)
        assertNull(AppFilter(emptyMap(), emptyList(), null, null, 1f).backFor("com.example"))
    }

    @Test
    fun drawableListDeduplicates() {
        val names = parseDrawableList(
            parser(
                """<resources><version>1</version>
                <category title="A"/>
                <item drawable="a"/><item drawable="b"/><item drawable="a"/>
                </resources>""",
            ),
        )
        assertEquals(listOf("a", "b"), names)
    }

    @Test
    fun componentWithMissingPartsIsIgnored() {
        assertEquals(ComponentKey("com.a", "com.a.Main"), parseComponent("ComponentInfo{com.a/com.a.Main}"))
        for (broken in listOf("", "ComponentInfo{}", "ComponentInfo{com.a}", "ComponentInfo{com.a/}", "ComponentInfo{/x}", "ComponentInfo{com.a/x", "com.a/x")) {
            assertNull(broken, parseComponent(broken))
        }
    }
}
