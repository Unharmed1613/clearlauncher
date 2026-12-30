package eu.clearlauncher.app.notify

import eu.clearlauncher.app.model.AppKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DotsTest {
    private val a = DotKey("com.a", 0)

    private fun note(
        app: DotKey = a, group: String? = null, summary: Boolean = false, ongoing: Boolean = false,
        category: String? = null, badge: Boolean = true, suppressed: Boolean = false, suspended: Boolean = false,
    ) = NoteInfo(app, group, summary, ongoing, category, badge, suppressed, suspended)

    private fun dots(vararg n: NoteInfo) = dotApps(n.toList(), "eu.clearlauncher.app")

    @Test
    fun plainNotificationCounts() = assertEquals(setOf(a), dots(note()))

    @Test
    fun leftOut() {
        for (n in listOf(
            note(ongoing = true), note(category = "transport"), note(badge = false),
            note(suppressed = true), note(suspended = true), note(app = DotKey("eu.clearlauncher.app", 0)),
        )) assertEquals("$n", emptySet<DotKey>(), dots(n))
    }

    @Test
    fun groupHeadingCountsOnlyAlone() {
        assertEquals(setOf(a), dots(note(group = "g", summary = true)))
        // The single one may not show a dot, so its heading must not bring it back.
        assertEquals(emptySet<DotKey>(), dots(note(group = "g", summary = true), note(group = "g", badge = false)))
    }

    @Test
    fun sameGroupNameInAnotherAppDoesNotMatter() {
        val b = DotKey("com.b", 0)
        assertEquals(setOf(a), dots(note(group = "g", summary = true), note(app = b, group = "g", badge = false)))
    }

    @Test
    fun workProfileIsSeparate() =
        assertEquals(setOf(DotKey("com.a", 10)), dots(note(app = DotKey("com.a", 10))))

    @Test
    fun folderTakesFirstAppWithDot() {
        val x = AppKey("com.x", "X", 0)
        val y = AppKey("com.a", "A", 0)
        assertEquals(y, folderDotApp(listOf(x, y), setOf(a)))
        assertNull(folderDotApp(listOf(x), setOf(a)))
    }
}
