package eu.clearlauncher.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackupTest {
    private val a = AppKey("com.a", "com.a.Main", 0)
    private val b = AppKey("com.b", "com.b.Main", 0)
    private val w = AppKey("com.w", "com.w.Main", 10)

    private fun sample() = Backup(
        createdAt = 1_765_000_000_000,
        mainUserSerial = 0,
        layout = Layout(
            items = listOf(
                AppItem(1, CellRect(0, 0, 0), a),
                FolderItem(2, CellRect(0, 1, 0), "Neu", listOf(a, b)),
                WidgetItem(3, CellRect(0, 0, 1, 4, 2), 5, "com.g/.Search", 0),
                BuiltinWidgetItem(4, CellRect(0, 0, 3, 4, 2), place = WeatherPlace.Fixed("Berlin", 52.5, 13.4)),
            ),
            dock = listOf(a, null, b, null),
            drawerPinned = listOf(b),
            appearance = Appearance().copy(),
            nextId = 5,
        ),
        agenda = AgendaBackup(pageEnabled = false, hiddenCalendarIds = listOf(3), hiddenGoogleLists = listOf("x")),
    )

    @Test
    fun roundTripKeepsLayoutAndAgenda() {
        val backup = sample()
        assertEquals(backup, decodeBackup(encodeBackup(backup)))
    }

    @Test
    fun rejectsGarbageForeignAndNewer() {
        assertNull(decodeBackup("x"))
        assertNull(decodeBackup("{}"))
        assertNull(decodeBackup(encodeBackup(sample().copy(app = "other"))))
        assertNull(decodeBackup(encodeBackup(sample().copy(version = BACKUP_VERSION + 1))))
    }

    @Test
    fun mapUsersRewritesEverySerial() {
        val layout = Layout(
            items = listOf(
                AppItem(1, CellRect(0, 0, 0), w),
                FolderItem(2, CellRect(0, 1, 0), "F", listOf(w, a)),
                WidgetItem(3, CellRect(0, 0, 1), 5, "com.w/.W", 10),
            ),
            dock = listOf(w, null),
            dockFolders = listOf(FolderItem(4, CellRect(DOCK_PAGE, 1, 0), "D", listOf(w, a))),
            drawerPinned = listOf(w),
            drawerHidden = listOf(w),
            secretApps = listOf(w),
        )
        val mapped = layout.mapUsers { if (it == 10L) 0L else it }
        val w0 = w.copy(userSerial = 0)
        assertEquals(AppItem(1, CellRect(0, 0, 0), w0), mapped.items[0])
        assertEquals(listOf(w0, a), (mapped.items[1] as FolderItem).apps)
        assertEquals(0L, (mapped.items[2] as WidgetItem).userSerial)
        assertEquals(listOf(w0, null), mapped.dock)
        assertEquals(listOf(w0, a), mapped.dockFolders.single().apps)
        assertEquals(listOf(w0), mapped.drawerPinned)
        assertEquals(listOf(w0), mapped.drawerHidden)
        assertEquals(listOf(w0), mapped.secretApps)
    }

    @Test
    fun keepInstalledDropsMissingAndCollapsesFolder() {
        val layout = Layout(
            items = listOf(FolderItem(2, CellRect(0, 1, 0), "F", listOf(a, b))),
            dock = listOf(b, a),
            drawerHidden = listOf(b),
        )
        val (kept, missing) = layout.keepInstalled { it != b }
        assertEquals(listOf<HomeItem>(AppItem(2, CellRect(0, 1, 0), a)), kept.items)
        assertEquals(listOf(null, a), kept.dock)
        assertEquals(emptyList<AppKey>(), kept.drawerHidden)
        assertEquals(1, missing)
    }

    @Test
    fun rebindWidgetsReplacesIdsAndDropsFailures() {
        val weather = BuiltinWidgetItem(4, CellRect(0, 0, 3, 4, 2))
        val layout = Layout(
            items = listOf(
                WidgetItem(1, CellRect(0, 0, 0, 2, 2), 5, "com.g/.A", 0),
                WidgetItem(2, CellRect(0, 2, 0, 2, 2), 6, "com.h/.B", 0),
                weather,
            ),
        )
        val (rebound, missing) = layout.rebindWidgets { if (it.appWidgetId == 5) 50 else null }
        assertEquals(listOf(50), rebound.items.filterIsInstance<WidgetItem>().map { it.appWidgetId })
        assertEquals(weather, rebound.items.filterIsInstance<BuiltinWidgetItem>().single())
        assertEquals(1, missing)
    }

    @Test
    fun restoreMessageWording() {
        assertEquals("Wiederhergestellt", restoreMessage(0, 0))
        assertEquals("Wiederhergestellt, 1 Widget fehlt", restoreMessage(1, 0))
        assertEquals("Wiederhergestellt, 1 App fehlt", restoreMessage(0, 1))
        assertEquals("Wiederhergestellt, 2 Widgets und 3 Apps fehlen", restoreMessage(2, 3))
    }
}
