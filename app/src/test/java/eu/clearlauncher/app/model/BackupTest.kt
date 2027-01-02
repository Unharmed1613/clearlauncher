package eu.clearlauncher.app.model

import eu.clearlauncher.app.text.FileText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class BackupTest {
    @Test
    fun fileNameHasBackupDateAndTime() {
        assertEquals(
            "clearlauncher-backup-2026-12-15-0905.json",
            backupFileName(LocalDateTime.of(2026, 12, 15, 9, 5, 42)),
        )
    }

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
        workUserSerials = listOf(10),
        agenda = AgendaBackup(pageEnabled = false, hiddenCalendars = listOf(CalendarRef("t@g.com", "Feiertage")), hiddenGoogleLists = listOf("x"), hiddenCleartasksLists = listOf("u-1"), lockScreen = true),
    )

    @Test
    fun roundTripKeepsLayoutAndAgenda() {
        val backup = sample()
        assertEquals(backup, decodeBackup(encodeBackup(backup)))
    }

    @Test
    fun backupFromBeforeTheLockScreenAgendaLeavesItOff() {
        val old = encodeBackup(sample()).replace(Regex(""",\s*"lockScreen": true"""), "")
        assertEquals(false, old.contains("lockScreen"))
        assertEquals(false, decodeBackup(old)!!.agenda.lockScreen)
    }

    @Test
    fun backupFromBeforeLabelDetailsKeepsTodaysLabels() {
        val old = encodeBackup(sample()).replace(Regex(""",\s*"(home|dock|drawer)Label":\s*\{[^}]*\}"""), "")
        assertEquals(false, old.contains("Label\""))
        val restored = decodeBackup(old)!!
        assertEquals(sample(), restored)
        assertEquals(LabelStyle(), restored.layout.appearance.homeLabel)
        assertEquals(LabelStyle(), restored.layout.appearance.dockLabel)
        assertEquals(LabelStyle(shadow = false), restored.layout.appearance.drawerLabel)
    }

    @Test
    fun oldBackupWithoutNewFieldsReadsDefaults() {
        val old = encodeBackup(sample()).replace(Regex(""",\s*"(drawerFromBottom|drawerScrollbar|searchContacts)": (true|false)"""), "")
        val restored = decodeBackup(old)!!
        assertEquals(false, restored.layout.appearance.drawerFromBottom)
        assertEquals(false, restored.layout.appearance.drawerScrollbar)
        assertEquals(false, restored.layout.searchContacts)
    }

    @Test
    fun newFieldsRoundTrip() {
        val s = sample()
        val backup = s.copy(layout = s.layout.copy(searchContacts = true, appearance = s.layout.appearance.copy(drawerFromBottom = true, drawerScrollbar = true)))
        val restored = decodeBackup(encodeBackup(backup))!!
        assertEquals(true, restored.layout.appearance.drawerFromBottom)
        assertEquals(true, restored.layout.appearance.drawerScrollbar)
        assertEquals(true, restored.layout.searchContacts)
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
        val (kept, missing) = layout.keepInstalled { it.takeIf { it != b } }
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
        assertEquals("Wiederhergestellt", restoreMessage(FileText.German, 0, 0))
        assertEquals("Wiederhergestellt, 1 Widget fehlt", restoreMessage(FileText.German, 1, 0))
        assertEquals("Wiederhergestellt, 1 App fehlt", restoreMessage(FileText.German, 0, 1))
        assertEquals("Wiederhergestellt, 2 Widgets und 3 Apps fehlen", restoreMessage(FileText.German, 2, 3))
    }

    @Test
    fun keepInstalledEmptiesDockFolderWhoseAppsAreAllMissing() {
        val layout = Layout(
            dock = listOf(a, null),
            dockFolders = listOf(FolderItem(4, CellRect(DOCK_PAGE, 1, 0), "D", listOf(b, w))),
        )
        val (kept, missing) = layout.keepInstalled { it.takeIf { it == a } }
        assertEquals(listOf(a, null), kept.dock)
        assertEquals(emptyList<FolderItem>(), kept.dockFolders)
        assertEquals(2, missing)
    }

    @Test
    fun keepInstalledFollowsRenamedLauncherActivity() {
        val renamed = a.copy(className = "com.a.NewMain")
        val layout = Layout(items = listOf(AppItem(1, CellRect(0, 0, 0), a)), drawerPinned = listOf(a), secretApps = listOf(a))
        val (kept, missing) = layout.keepInstalled { if (it.packageName == "com.a") renamed else null }
        assertEquals(AppItem(1, CellRect(0, 0, 0), renamed), kept.items.single())
        assertEquals(listOf(renamed), kept.drawerPinned)
        assertEquals(listOf(renamed), kept.secretApps)
        assertEquals(0, missing)
    }

    @Test
    fun dedupeRemovesDuplicatesAndKeepsSecretAppsHidden() {
        val layout = Layout(
            items = listOf(
                AppItem(1, CellRect(0, 0, 0), a),
                FolderItem(2, CellRect(0, 1, 0), "F", listOf(b, b)),
            ),
            dock = listOf(a, null),
            drawerPinned = listOf(b, b),
            drawerHidden = listOf(a, a),
            secretApps = listOf(a, a),
        )
        val clean = layout.dedupe()
        assertEquals(listOf<HomeItem>(AppItem(2, CellRect(0, 1, 0), b)), clean.items)
        assertEquals(listOf(null, null), clean.dock)
        assertEquals(listOf(b), clean.drawerPinned)
        assertEquals(emptyList<AppKey>(), clean.drawerHidden)
        assertEquals(listOf(a), clean.secretApps)
    }

    @Test
    fun profileMapperSendsWorkToWorkAndEverythingElseToMain() {
        val withWork = profileMapper(backupMain = 0, backupWork = setOf(10), deviceMain = 0, deviceWork = 11)
        assertEquals(0L, withWork(0))
        assertEquals(11L, withWork(10))
        assertEquals(0L, withWork(12)) // e.g. private space: never into another profile
        val noWork = profileMapper(backupMain = 5, backupWork = setOf(10), deviceMain = 0, deviceWork = null)
        assertEquals(0L, noWork(5))
        assertEquals(0L, noWork(10))
    }

    @Test
    fun resolveCalendarsMatchesAccountAndName() {
        val device = mapOf(7L to CalendarRef("t@g.com", "Feiertage"), 8L to CalendarRef("t@g.com", "Privat"))
        val refs = listOf(CalendarRef("t@g.com", "Feiertage"), CalendarRef("x@g.com", "Weg"))
        assertEquals(setOf(7L), resolveCalendars(refs, device))
    }

    @Test
    fun clockWidgetKeepsItsSettings() {
        val clock = BuiltinWidgetItem(9, CellRect(1, 0, 0, 4, 2), kind = BuiltinKind.Clock, onGlass = true, showAlarm = false)
        val backup = sample().copy(layout = Layout(pageCount = 2, items = listOf(clock)))
        val restored = decodeBackup(encodeBackup(backup))!!.layout
        val (rebound, missing) = restored.mapUsers { it }.keepInstalled { it }.first.dedupe().rebindWidgets { null }
        assertEquals(listOf<HomeItem>(clock), rebound.items)
        assertEquals(0, missing)
    }

    @Test
    fun keepAvailableIconsDropsMissingPackAndImages() {
        val layout = Layout(appearance = Appearance(iconPack = "gone"))
            .setAppLabel(a, "Post").setAppIcon(a, CustomIcon.Pack("gone", "x"))
            .setAppIcon(b, CustomIcon.Image("lost.png"))
            .setAppIcon(w, CustomIcon.Pack("here", "y"))
        val (kept, missing) = layout.keepAvailableIcons(isInstalled = { it == "here" }, hasImage = { false })
        assertNull(kept.appearance.iconPack)
        assertEquals(listOf(AppEdit(a, "Post"), AppEdit(w, icon = CustomIcon.Pack("here", "y"))), kept.appEdits)
        assertEquals(2, missing)
    }

    @Test
    fun restoreMessageCountsIcons() {
        assertEquals("Wiederhergestellt, 1 Icon fehlt", restoreMessage(FileText.German, 0, 0, 1))
        assertEquals("Wiederhergestellt, 1 App und 2 Icons fehlen", restoreMessage(FileText.German, 0, 1, 2))
    }

    @Test
    fun backupRoundTripKeepsCustomImages() {
        val backup = sample().copy(
            layout = sample().layout.setAppIcon(a, CustomIcon.Image("x.png")),
            customImages = mapOf("x.png" to "iVBORw0KGgo="),
        )
        assertEquals(backup, decodeBackup(encodeBackup(backup)))
    }

    @Test
    fun restoreMessageInEnglish() {
        val en = FileText.English
        assertEquals("Restored", restoreMessage(en, 0, 0))
        assertEquals("Restored, 1 widget missing", restoreMessage(en, 1, 0))
        assertEquals("Restored, 2 widgets and 1 app missing", restoreMessage(en, 2, 1))
    }

    @Test
    fun backupHasMarginsButNoLocks() {
        val margins = Margins(24, 12)
        val backup = sample().copy(layout = sample().layout.copy(appearance = Appearance(homeMargins = margins)))
        val json = encodeBackup(backup)
        assertEquals(true, json.contains("homeMargins"))
        assertEquals(margins, decodeBackup(json)!!.layout.appearance.homeMargins)
        // Locks live in SharedPreferences "locks" (data/Locks.kt), never in the backup.
        for (word in listOf("homeLocked", "settingsLocked", "locks", "Locked")) {
            assertEquals(word, false, json.contains(word))
        }
        val fields = (Backup::class.java.declaredFields + Layout::class.java.declaredFields + Appearance::class.java.declaredFields).map { it.name }
        assertEquals(emptyList<String>(), fields.filter { it.contains("lock", ignoreCase = true) && it != "lockScreen" })
    }

    @Test
    fun versionThreeWritten() {
        // Older versions do not know the battery, photo and music widgets and must refuse the file instead of failing on it.
        assertEquals(3, sample().version)
        assertEquals(true, encodeBackup(sample()).contains("\"version\": 3"))
    }

    @Test
    fun versionsOneAndTwoStillRead() {
        for (version in 1..2) {
            val old = encodeBackup(sample().copy(version = version))
            assertEquals(sample().layout, decodeBackup(old)!!.layout)
        }
    }

    @Test
    fun searchWidgetRoundTrip() {
        val s = sample()
        val (layout, id) = s.layout.addBuiltinWidget(BuiltinKind.Search, 4, 1, 1)
        val restored = decodeBackup(encodeBackup(s.copy(layout = layout.setBuiltinOnGlass(id, true))))!!
        val item = restored.layout.item(id) as BuiltinWidgetItem
        assertEquals(BuiltinKind.Search, item.kind)
        assertEquals(true, item.onGlass)
    }

    @Test
    fun batteryWidgetRoundTrip() {
        val s = sample()
        val (layout, id) = s.layout.addBuiltinWidget(BuiltinKind.Battery, 2, 2, 1)
        val item = decodeBackup(encodeBackup(s.copy(layout = layout)))!!.layout.item(id) as BuiltinWidgetItem
        assertEquals(BuiltinKind.Battery, item.kind)
        assertEquals(true, item.onGlass)
    }

    @Test
    fun photosRoundTrip() {
        val s = sample()
        val (added, id) = s.layout.addBuiltinWidget(BuiltinKind.Photo, 2, 2, 1)
        val backup = s.copy(layout = added.setPhotos(id, listOf("a.jpg")), photos = mapOf("a.jpg" to "AAEC"))
        assertEquals(backup, decodeBackup(encodeBackup(backup)))
    }

    @Test
    fun backupWithoutPhotosReads() {
        val old = encodeBackup(sample()).replace(Regex(""",\s*"photos": (\{\}|\[\])"""), "")
        assertEquals(false, old.contains("photos"))
        assertEquals(sample(), decodeBackup(old))
    }

    @Test
    fun oldBackupHasDotsOff() {
        val old = encodeBackup(sample()).replace(Regex(""",\s*"notificationDots": (true|false)"""), "")
        assertEquals(false, old.contains("notificationDots"))
        assertEquals(false, decodeBackup(old)!!.layout.notificationDots)
    }

    @Test
    fun fontRoundTrip() {
        val layout = Layout(appearance = Appearance(font = AppFont.Nunito))
        val read = decodeBackup(encodeBackup(Backup(createdAt = 1, mainUserSerial = 0, layout = layout)))!!
        assertEquals(AppFont.Nunito, read.layout.appearance.font)
    }

    @Test
    fun backupWithoutFontReads() {
        val read = decodeBackup("""{"app":"clearlauncher","version":3,"createdAt":1,"mainUserSerial":0,"layout":{"appearance":{"drawerDim":33}}}""")!!
        assertEquals(33, read.layout.appearance.drawerDim)
        assertEquals(AppFont.System, read.layout.appearance.font)
    }

    @Test
    fun ownFontRoundTrip() {
        val layout = Layout(appearance = Appearance(font = AppFont.Own, ownFont = OwnFont("a.ttf", "Meine")))
        val backup = Backup(createdAt = 1, mainUserSerial = 0, layout = layout, lookFiles = mapOf("a.ttf" to "AQI="))
        val read = decodeBackup(encodeBackup(backup))!!
        assertEquals(layout.appearance, read.layout.appearance)
        assertEquals(mapOf("a.ttf" to "AQI="), read.lookFiles)
    }

    @Test
    fun backupVersionStaysThree() = assertEquals(3, BACKUP_VERSION)
}
