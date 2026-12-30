# Update 4 „Widgets und Benachrichtigungen“ Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Akku-, Foto- und Musik-Widget sowie Benachrichtigungspunkte in der Farbe des Icons.

**Architecture:** Drei neue `BuiltinKind` nach dem Muster von Uhr und Suche. Ein `NotificationListenerService` liefert nur, welche App eine zählende Mitteilung hat; das Musik-Widget nutzt dieselbe Erlaubnis, aber Androids Medien-Sitzungen statt der Mitteilungen. Alle Regeln (was zählt, Farbe, Foto des Tages, Auswahl der Sitzung) sind reine Funktionen in eigenen Dateien mit JVM-Tests, die Compose-Dateien setzen sie nur zusammen.

**Tech Stack:** Kotlin, Jetpack Compose, kotlinx.serialization, JUnit 4; Android `NotificationListenerService`, `MediaSessionManager`, `BatteryManager`, `PickMultipleVisualMedia`, `ImageDecoder`. Keine neue Bibliothek.

**Spec:** `docs/superpowers/specs/2026-12-24-update-4-widgets-benachrichtigungen-design.md`

## Global Constraints

- Worktree `C:\Users\localuser\code\clearlauncher-update-4`, Branch `update-4` (abgezweigt von `update-3`). In `C:\Users\localuser\code\clearlauncher` nie Branch wechseln. Update 3 ist seit 26.12.2026 in `main`; vor jeder Etappe `git merge origin/main`.
- Gradle nur über PowerShell: `.\gradlew.bat :app:testDebugUnitTest --tests "<Klasse>"`; ganzer Lauf ohne `--tests`; Bau: `.\gradlew.bat :app:assemblePlayTest`.
- Pfade ohne Präfix liegen unter `app/src/main/java/eu/clearlauncher/app/`, Tests unter `app/src/test/java/eu/clearlauncher/app/`.
- minSdk 31, targetSdk 37. Kein neues Recht außer dem Dienst mit `BIND_NOTIFICATION_LISTENER_SERVICE`. Kein Galerie-Recht, kein Bluetooth-Recht.
- Titel, Text und `extras` einer Mitteilung nie lesen, auch nicht für Log-Ausgaben.
- Nach dem Update sieht bei bestehenden Nutzern nichts anders aus: `notificationDots = false`, keine neuen Widgets in `firstStart`.
- Jeder Task mit neuen Texten legt sie in allen 17 Sprachen an: `values`, `-de`, `-ar`, `-b+zh+Hans`, `-b+zh+Hant`, `-es`, `-fr`, `-hi`, `-in`, `-it`, `-nl`, `-pl`, `-pt`, `-ru`, `-sl`, `-tr`, `-uk`. Unten stehen (en) und (de), der Rest wird übersetzt.
- Änderungen am Homescreen nur über `model.homeEdits` (Sperre). Rechts nach links beachten.
- Test-App ist `eu.clearlauncher.app.playtest` („dev clearlauncher“) auf `emulator-5582`, immer `adb -s emulator-5582`. Die Play-Version dort nie überschreiben. Echte Kontakte dort nicht anfassen. Home-Rolle nach jeder Installation prüfen, nicht ungefragt umstellen.
- Sobald ein `update-4`-Stand installiert ist, keinen `update-3`- oder `main`-Stand mehr als Test-App darüber installieren: Er kennt die neuen `BuiltinKind` nicht und startet mit leerem Homescreen.
- Commits mit der Zeile `Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>`, danach pushen.

## Review Focus

1. Foto-Widget entfernen, dann „Rückgängig“: Die Fotos sind noch da. Erst wenn das Angebot endet, werden die Dateien gelöscht. Test in Task 2 (`photosHeldByUndoStay`).
2. Musik aus einer App, die später nach „Versteckt“ kommt: Auch das gemerkte Lied verschwindet. Test in Task 8 (`rememberedSongOfSecretAppIsNotShown`).
3. Zugriff in Android entzogen, während Punkte an sind: kein Absturz, Schalter aus, alle Punkte weg. Test in Task 6 (`dotsNeedSettingAndAccess`), Prüfung im Emulator.
4. Gruppierte Mitteilungen: Einzelne sind gelesen, nur die Überschrift bleibt, dann zählt sie; neben Einzelnen zählt sie nicht. Test in Task 5.
5. Icon ohne Farbe (schwarz-weiß) oder ohne Pixel: Punkt in der Akzentfarbe, kein unsichtbarer Punkt. Test in Task 5 (`greyOrEmptyIconHasNoMainColour`).

---

## Etappe 1: Akku und Foto

### Task 1: Akku-Widget

**Files:**
- Create: `battery/Battery.kt`, `ui/BatteryWidget.kt`
- Modify: `model/Layout.kt` (`BuiltinKind`), `model/LayoutOps.kt` (`addBuiltinWidget`, `defaultSize`, `minSize`), `model/Backup.kt`, `ui/LauncherScreen.kt` (~416), `ui/Preview.kt` (~249), `ui/Widgets.kt` (~295, ~414), `ui/UndoBar.kt` (~249), `ui/ItemMenu.kt` (~434–490), `ui/Symbols.kt`, `res/values*/strings.xml`
- Test: `battery/BatteryTest.kt`, `model/BuiltinWidgetTest.kt`, `model/BackupTest.kt`

**Interfaces:**
- Produces:
  - `BuiltinKind.Battery`; `defaultSize() = 2 to 2`, `minSize() = 1 to 1`
  - `fun BuiltinKind.startsOnGlass(): Boolean` in `LayoutOps.kt` (`true` für `Battery`, sonst `false`; Task 9 ergänzt `Music`); `Layout.addBuiltinWidget` setzt `onGlass` danach
  - `const val BACKUP_VERSION = 3`
  - `data class BatteryState(val percent: Int, val charging: Boolean, val remainingMs: Long?)`, `enum class BatteryTone { Low, Normal, Charging }`
  - `fun batteryState(level: Int, scale: Int, status: Int, remainingMs: Long): BatteryState?`
  - `fun BatteryState.tone(): BatteryTone`, `fun chargeText(remainingMs: Long?, text: AppText): String?`

- [ ] **Step 1: Failing tests**

```kotlin
// BatteryTest; status: 2 = CHARGING, 3 = DISCHARGING, 5 = FULL
@Test fun percentFromLevelAndScale() =
    assertEquals(BatteryState(43, false, null), batteryState(86, 200, 3, -1))
@Test fun brokenValuesGiveNothing() {
    assertNull(batteryState(-1, 100, 3, -1)); assertNull(batteryState(50, 0, 3, -1))
}
@Test fun remainingTimeOnlyWhileCharging() {
    assertEquals(60_000L, batteryState(50, 100, 2, 60_000)!!.remainingMs)
    assertNull(batteryState(50, 100, 3, 60_000)!!.remainingMs)
    assertNull(batteryState(100, 100, 5, 60_000)!!.remainingMs)
}
@Test fun toneFollowsChargeAndLevel() {
    assertEquals(BatteryTone.Low, BatteryState(15, false, null).tone())
    assertEquals(BatteryTone.Normal, BatteryState(16, false, null).tone())
    assertEquals(BatteryTone.Charging, BatteryState(5, true, null).tone())
}
@Test fun chargeTimeInWords() {
    assertEquals("Voll in 45 min", chargeText(45 * 60_000L, FileText.German))
    assertEquals("Voll in 1 h 5 min", chargeText(65 * 60_000L, FileText.German))
    assertNull(chargeText(59_000L, FileText.German)); assertNull(chargeText(null, FileText.German))
}
// BuiltinWidgetTest
@Test fun batterySizesAndGlass() {
    assertEquals(2 to 2, BuiltinKind.Battery.defaultSize()); assertEquals(1 to 1, BuiltinKind.Battery.minSize())
    val (layout, id) = Layout().addBuiltinWidget(BuiltinKind.Battery, 2, 2, 0)
    assertTrue((layout.item(id) as BuiltinWidgetItem).onGlass)
}
@Test fun clockStillStartsWithoutGlass() {
    val (layout, id) = Layout().addBuiltinWidget(BuiltinKind.Clock, 4, 2, 0)
    assertFalse((layout.item(id) as BuiltinWidgetItem).onGlass)
}
```

  `BackupTest`: vorhandenen Test auf geschriebene Version 2 auf 3 ändern; `versionsOneAndTwoStillRead` (JSON mit `"version":1` und `"version":2` → nicht null); `batteryWidgetRoundTrip`.
- [ ] **Step 2:** `.\gradlew.bat :app:testDebugUnitTest --tests "*BatteryTest" --tests "*BuiltinWidgetTest" --tests "*BackupTest"` → FAIL (unbekannte Namen).
- [ ] **Step 3:** Modell und `Battery.kt` umsetzen. `charging` ist Status 2 oder 5. KDoc an `BACKUP_VERSION`: „3: battery, photo and music widgets“.
- [ ] **Step 4:** Tests → PASS (die `when`-Zweige der UI in Step 5 gehören zum Übersetzen dazu).
- [ ] **Step 5:** `BatteryWidget.kt`:
  - `@Composable fun rememberBattery(): BatteryState?` – `ACTION_BATTERY_CHANGED` per `registerReceiver` innerhalb von `LifecycleStartEffect`, der zurückgegebene Sticky-Intent gilt sofort; Restzeit aus `BatteryManager.computeChargeTimeRemaining()`.
  - `@Composable fun BatteryFace(item: BuiltinWidgetItem, width: Dp, height: Dp)` – Ring aus zwei `drawArc`, Zahl in der Mitte mit fester Größe wie in `ClockFace` (`fixed`). `width >= height * 1.6f`: Ring links, Text rechts. Text nur, wenn mindestens 2 Zellen breit oder hoch (ab 100 dp). Farben: Low `0xFFE5484D`, Charging `0xFF30A46C`, Normal `LocalContentColor`. Auf Glas `BuiltinSurface`, sonst weiß mit Schatten wie die Uhr. `contentDescription` „Akku 43 %“.
  - `@Composable fun BatteryWidget(item, width, height, ui, drag)` über `BuiltinWidgetFrame`; Tipp → `Intent(Intent.ACTION_POWER_USAGE_SUMMARY)` mit `context.startSafely`.
- [ ] **Step 6:** Alle `when (kind)` ergänzen (siehe Files). In `ItemMenu.kt` die drei Wahrheitswerte `clock`/`agenda`/`search` durch `when (builtin?.kind)` ersetzen: Titel, Zeilen und Wetter-Quelle je Art; Akku bekommt „Auf Glas“ und Entfernen. Texte: `battery` „Battery“/„Akku“, `battery_percent` „Battery %1$d%%“/„Akku %1$d %%“, `battery_full_in` „Full in %1$s“/„Voll in %1$s“, `duration_min` „%1$d min“, `duration_h_min` „%1$d h %2$d min“.
- [ ] **Step 7:** Ganzer Testlauf → PASS; `assemblePlayTest` baut.
- [ ] **Step 8:** Commit `Update 4: Akku-Widget`.

### Task 2: Fotos speichern

**Files:**
- Create: `data/PhotoStore.kt`, `model/Photos.kt`
- Modify: `model/Layout.kt` (`BuiltinWidgetItem`), `model/Backup.kt`, `data/BackupManager.kt`, `ClearLauncherApp.kt` (`LauncherModel`)
- Test: `model/PhotosTest.kt`, `data/PhotoStoreTest.kt`, `model/BackupTest.kt`

**Interfaces:**
- Produces:
  - `BuiltinWidgetItem.photos: List<String> = emptyList()`; `const val MAX_PHOTOS = 10`
  - in `model/Photos.kt`: `fun photoIndex(count: Int, epochDay: Long, taps: Int): Int`, `fun Layout.photoFiles(): Set<String>`, `fun Layout.setPhotos(itemId: Long, files: List<String>): Layout`, `fun Layout.keepPhotos(exists: (String) -> Boolean): Layout`, `fun unusedPhotos(all: Set<String>, layout: Layout, undo: UndoOffer?, pending: Set<String>): Set<String>`
  - `Backup.photos: Map<String, String> = emptyMap()` (Dateiname → JPEG als Base64)
  - `class PhotoStore(context: Context)`: `suspend fun save(uris: List<Uri>): List<String>`, `fun done(files: List<String>)`, `val pending: Set<String>`, `suspend fun load(file: String, maxPx: Int): Bitmap?`, `fun exists/read/writeChecked/delete/all` wie `CustomIconStore`; `LauncherModel.photos`
  - `fun photoSize(width: Int, height: Int, max: Int = 1280): Pair<Int, Int>`, `fun isPhotoName(name: String): Boolean` in `PhotoStore.kt`

- [ ] **Step 1: Failing tests**

```kotlin
// PhotosTest
@Test fun anotherPhotoEachDayAndTap() {
    assertEquals(0, photoIndex(3, 9, 0)); assertEquals(1, photoIndex(3, 10, 0))
    assertEquals(2, photoIndex(3, 10, 1)); assertEquals(0, photoIndex(1, 12345, 7))
}
@Test fun photosHeldByUndoStay() {
    val (empty, id) = Layout().addBuiltinWidget(BuiltinKind.Photo, 2, 2, 0)
    val with = empty.setPhotos(id, listOf("a.jpg"))
    val without = with.removeItem(id)
    val offer = UndoOffer(UndoKind.Removed, null, with, without)
    val all = setOf("a.jpg", "new.jpg", "old.jpg")
    assertEquals(setOf("old.jpg"), unusedPhotos(all, without, offer, pending = setOf("new.jpg")))
    assertEquals(setOf("a.jpg", "old.jpg"), unusedPhotos(all, without, null, pending = setOf("new.jpg")))
}
@Test fun atMostTenPhotos() // setPhotos mit 12 Namen → die ersten 10
@Test fun missingPhotosAreDropped() // keepPhotos { it == "a.jpg" } auf [a, b] → [a], Widget bleibt
// PhotoStoreTest
@Test fun longestSideIs1280() {
    assertEquals(1280 to 960, photoSize(4000, 3000)); assertEquals(960 to 1280, photoSize(3000, 4000))
    assertEquals(800 to 600, photoSize(800, 600)); assertEquals(1280 to 1, photoSize(100_000, 10))
}
@Test fun namesFromABackupCannotLeaveTheFolder() {
    assertTrue(isPhotoName("0f-1a.jpg")); assertFalse(isPhotoName("../layout.json")); assertFalse(isPhotoName("a.png"))
}
```

  `BackupTest`: `photosRoundTrip`; `backupWithoutPhotosReads` (`photos` leer).
- [ ] **Step 2:** Tests → FAIL.
- [ ] **Step 3:** `BuiltinKind.Photo` samt Größen (`2 to 2`, `1 to 1`) und die reinen Funktionen anlegen. `when`-Zweige der UI vorerst mit einer leeren Fläche `PhotoFace` in `ui/PhotoWidget.kt`, noch nicht in der Widget-Auswahl.
- [ ] **Step 4:** `PhotoStore`: Ordner `filesDir/photos`, Name `UUID.jpg`. `save` auf `Dispatchers.IO`: `ImageDecoder` mit `setTargetSize(photoSize(...))` und `ALLOCATOR_SOFTWARE`, JPEG Qualität 80 (Neukodieren entfernt Aufnahmeort, `ImageDecoder` dreht richtig). Unlesbare Bilder auslassen. Namen kommen vor dem Schreiben in `pending`, der Aufrufer ruft `done`, nachdem das Layout sie kennt. `writeChecked` nimmt nur Bilder bis 2560 px je Seite.
- [ ] **Step 5:** `LauncherModel`: `combine(store.layout, store.undo)` → `unusedPhotos(...)` auf `Dispatchers.IO` löschen; läuft auch beim Start einmal.
- [ ] **Step 6:** `BackupManager`: `export` schreibt `photos` aus `layout.photoFiles()`. `restore` schreibt sie vor `store.update` (als `pending`), wendet `keepPhotos(photos::exists)` an und ruft danach `done`.
- [ ] **Step 7:** Ganzer Testlauf → PASS. Commit `Update 4: Fotos speichern und sichern`.

### Task 3: Foto-Widget

**Files:**
- Modify: `ui/PhotoWidget.kt`, `ui/Widgets.kt`, `ui/ItemMenu.kt`, `ui/UndoBar.kt`, `ui/Preview.kt`, `ui/LauncherScreen.kt`, `ui/LauncherState.kt` (`LauncherActions`, `LauncherUiState`), `MainActivity.kt`, `settings/SettingsActivity.kt` (`BackupSettings` ~840), `res/values*/strings.xml`
- Test: `ui/PhotoTapsTest.kt`

**Interfaces:**
- Consumes: Task 2.
- Produces: `LauncherActions.pickPhotos(itemId: Long)`; `class PhotoTaps { fun taps(itemId: Long, epochDay: Long): Int; fun tap(itemId: Long, epochDay: Long) }` als `LauncherUiState.photoTaps`; `PhotoWidget(item, width, height, ui, drag, actions)`, `PhotoFace(item, width, height, index)`.

- [ ] **Step 1: Failing test** `PhotoTapsTest`:

```kotlin
@Test fun tapsCountPerWidgetAndEndWithTheDay() {
    val t = PhotoTaps()
    t.tap(1, 100); t.tap(1, 100); t.tap(2, 100)
    assertEquals(2, t.taps(1, 100)); assertEquals(1, t.taps(2, 100))
    assertEquals(0, t.taps(1, 101))
    t.tap(1, 101); assertEquals(1, t.taps(1, 101))
}
```

- [ ] **Step 2:** Test → FAIL; `PhotoTaps` mit `mutableStateMapOf` umsetzen; Test → PASS.
- [ ] **Step 3:** `MainActivity`: `registerForActivityResult(PickMultipleVisualMedia(MAX_PHOTOS))`, nur Bilder. Leeres Ergebnis ändert nichts. Sonst `photos.save` → `homeEdits.edit { setPhotos }` → `photos.done`; Ergebnis leer trotz Auswahl → Toast `photo_failed`. `addBuiltinWidget(Photo, …)` ruft danach `pickPhotos` mit der neuen Id auf. Bei gesperrtem Homescreen öffnet `pickPhotos` nichts.
- [ ] **Step 4:** `PhotoFace`: Bild mit `ContentScale.Crop`, Ecken `appearance.panelRadius()`; geladen mit `produceState` in der Größe des Widgets. Ohne Foto `BuiltinSurface` mit Bild-Symbol und `photo_choose`. Tag aus `rememberMinuteClock()` in der Zeitzone des Geräts. Tipp: ohne Foto auswählen, ab 2 Fotos blättern, bei einem nichts.
- [ ] **Step 5:** Menü: „Fotos auswählen“ und Entfernen. Eintrag in Auswahl, Rückgängig, Vorschau. In `BackupSettings` bei `layout.photoFiles().isNotEmpty()` die Zeile `backup_photos`. Texte: `photo` „Photo“/„Foto“, `photo_choose` „Choose photos“/„Fotos auswählen“, `photo_failed` „Could not read the photos“/„Fotos ließen sich nicht lesen“, `backup_photos` „The backup includes the photos of your photo widgets.“/„Die Sicherung enthält die Fotos deiner Foto-Widgets.“
- [ ] **Step 6:** Ganzer Testlauf → PASS; `assemblePlayTest` baut. Commit `Update 4: Foto-Widget`.

### Task 3a: Wetter-Tipp

> Überholt seit 30.12.2026 (Timo): Der Tipp bewirkt nichts mehr, `openWeather`, `yrUrl` und `no_app_for_link` sind entfernt. Es bleibt `WeatherShown.tapOpensSettings()` für „Ort wählen“.

**Files:** Modify `ui/WeatherWidget.kt`, `res/values*/strings.xml`. Test `weather/WeatherTapTest.kt`.

- [ ] **Step 1: Failing test** für `fun weatherTap(coord: Coord?): WeatherTap` (`Settings` ohne Ort, sonst `Forecast(coord)`).
- [ ] **Step 2:** Umsetzen; `openWeather` zeigt bei `ActivityNotFoundException` den Toast `no_app_for_link` „No app can open this link“/„Keine App kann diesen Link öffnen“.
- [ ] **Step 3:** Testlauf, Commit `Wetter-Widget: Tipp tut immer etwas`.

### Task 3b: „Im Store öffnen“ und „Widgets“ im App-Menü

**Files:** Modify `data/AppRepository.kt`, `ui/ItemMenu.kt`, `ui/Widgets.kt`, `ui/LauncherState.kt`, `ui/LauncherScreen.kt`, `res/values*/strings.xml`. Test `ui/WidgetSearchTest.kt` oder neue Datei.

- [ ] **Step 1: Failing test** für `fun <T> widgetGroupsOf(groups: List<WidgetGroup<T>>, key: String?): List<WidgetGroup<T>>` (`null` → alle, sonst nur diese Gruppe).
- [ ] **Step 2:** `AppRepository.isFromPlayStore(key)` über `getInstallSourceInfo(...).installingPackageName`, nur eigenes Profil; `openInPlayStore(key)` mit `market://details?id=`.
- [ ] **Step 3:** `LauncherUiState.widgetPickerApp: AppKey?`; beim Schließen der Auswahl zurücksetzen. Hinzugefügt wird auf der gerade sichtbaren Seite, der Drawer schließt sich.
- [ ] **Step 4:** Texte `open_in_store` „Open in store“/„Im Store öffnen“; „Widgets“ gibt es schon. Testlauf, Commit.

### Task 3c: Kachel in den Schnelleinstellungen

**Files:** Create `settings/SettingsTile.kt`, `res/drawable/ic_tile.xml`. Modify `AndroidManifest.xml`.

- [ ] **Step 1:** `TileService` mit `BIND_QUICK_SETTINGS_TILE`; `onClick` → `unlockAndRun`, ab Android 14 `startActivityAndCollapse(PendingIntent)`, davor mit `Intent`. Kachel ohne An/Aus (`STATE_INACTIVE`).
- [ ] **Step 2:** Bau, im Emulator mit `cmd statusbar add-tile` und `click-tile` prüfen, danach `remove-tile`. Commit.

### Task 4: Abschluss Etappe 1

**Files:**
- Modify (Projektordner `C:\Users\localuser\Koofr\05 Projects\clearlauncher`): `clearlauncher-changelog.md`, `clearlauncher-funktionen.md`

- [ ] **Step 1:** Testlauf und `.\gradlew.bat :app:lintPlayRelease` ohne neue Fehler (Heißt die Aufgabe anders, `:app:tasks --group verification`).
- [ ] **Step 2:** Prüfen, ob gerade eine andere Sitzung den Emulator nutzt (`dumpsys window | grep mCurrentFocus`, `lastUpdateTime` der Test-App). Dann `$env:ANDROID_SERIAL='emulator-5582'; .\gradlew.bat :app:installPlayTest`, Home-Rolle prüfen.
- [ ] **Step 3:** Im Emulator, je mit Screenshot: Akku in 1 × 1, 2 × 1, 2 × 2, mit und ohne Glas; `adb emu power capacity 10`, `power status charging`, danach `power capacity 100`, `power status full` zurückstellen. Foto: abbrechen, eins, drei Bilder, blättern, entfernen und „Rückgängig“, danach sichern, Widget entfernen, wiederherstellen: Die Fotos kommen wieder. Gesperrter Homescreen, Arabisch, 200 % Schrift, hell und dunkel; Einstellungen danach zurückstellen.
- [ ] **Step 4:** Changelog („Update 4, Etappe 1“, samt „Noch auf dem Handy zu prüfen“: Akku beim Laden) und Funktionsliste nachführen. Push. Timo Bescheid geben.

---

## Etappe 2: Punkte und Musik

### Task 5: Regeln für Punkte

**Files:**
- Create: `notify/Dots.kt`
- Modify: `model/IconColor.kt`
- Test: `notify/DotsTest.kt`, `model/IconColorTest.kt`

**Interfaces:**
- Produces:
  - `data class DotKey(val packageName: String, val userSerial: Long)`, `fun AppKey.dotKey(): DotKey`
  - `data class NoteInfo(val app: DotKey, val group: String?, val groupSummary: Boolean, val ongoing: Boolean, val category: String?, val badge: Boolean, val badgeSuppressed: Boolean, val suspended: Boolean)`
  - `fun dotApps(notes: Collection<NoteInfo>, ownPackage: String): Set<DotKey>`
  - `fun folderDotApp(apps: List<AppKey>, dots: Set<DotKey>): AppKey?`
  - `fun iconMainColor(pixels: IntArray): Int?`

- [ ] **Step 1: Failing tests**

```kotlin
// DotsTest
private val a = DotKey("com.a", 0)
private fun note(app: DotKey = a, group: String? = null, summary: Boolean = false, ongoing: Boolean = false,
    category: String? = null, badge: Boolean = true, suppressed: Boolean = false, suspended: Boolean = false) =
    NoteInfo(app, group, summary, ongoing, category, badge, suppressed, suspended)
private fun dots(vararg n: NoteInfo) = dotApps(n.toList(), "eu.clearlauncher.app")

@Test fun plainNotificationCounts() = assertEquals(setOf(a), dots(note()))
@Test fun leftOut() {
    for (n in listOf(note(ongoing = true), note(category = "transport"), note(badge = false),
        note(suppressed = true), note(suspended = true), note(app = DotKey("eu.clearlauncher.app", 0))))
        assertEquals("$n", emptySet<DotKey>(), dots(n))
}
@Test fun groupHeadingCountsOnlyAlone() {
    assertEquals(setOf(a), dots(note(group = "g", summary = true)))
    // Die Einzelne zählt nicht (kein Punkt erlaubt), die Überschrift daneben auch nicht.
    assertEquals(emptySet<DotKey>(), dots(note(group = "g", summary = true), note(group = "g", badge = false)))
}
@Test fun workProfileIsSeparate() =
    assertEquals(setOf(DotKey("com.a", 10)), dots(note(app = DotKey("com.a", 10))))
@Test fun folderTakesFirstAppWithDot() {
    val x = AppKey("com.x", "X", 0); val y = AppKey("com.a", "A", 0)
    assertEquals(y, folderDotApp(listOf(x, y), setOf(a))); assertNull(folderDotApp(listOf(x), setOf(a)))
}
// IconColorTest
@Test fun mainColourOfWhiteTileWithBlueLogoIsBlue() =
    assertEquals(blue, iconMainColor(solid(white, 80) + solid(blue, 20)))
@Test fun greyOrEmptyIconHasNoMainColour() {
    assertNull(iconMainColor(solid(white))); assertNull(iconMainColor(solid(black))); assertNull(iconMainColor(solid(clear)))
}
```

- [ ] **Step 2:** Tests → FAIL.
- [ ] **Step 3:** `Dots.kt` umsetzen. `iconMainColor`: dieselben Schwellen und Farbkörbe wie `iconColorKey` (gemeinsame private Funktion herausziehen, `iconColorKey` liefert unverändert dieselben Werte), Ergebnis ist der Mittelwert der Pixel im stärksten Korb und seinen beiden Nachbarn, Alpha 255.
- [ ] **Step 4:** Tests → PASS, auch alle vorhandenen `IconColorTest`. Commit `Update 4: Regeln für Benachrichtigungspunkte`.

### Task 6: Zugriff auf Benachrichtigungen

**Files:**
- Create: `notify/NotificationAccess.kt`, `notify/DotService.kt`, `ui/AccessDialogs.kt`
- Modify: `app/src/main/AndroidManifest.xml`, `app/build.gradle.kts`, `model/Layout.kt`, `data/BackupManager.kt`, `ClearLauncherApp.kt`, `ui/Onboarding.kt`, `MainActivity.kt`, `settings/SettingsActivity.kt` (`GlobalIconSettings` ~1209, `onResume` ~573), `settings/SettingSearch.kt`, `res/values*/strings.xml`
- Test: `notify/NotificationAccessTest.kt`, `model/BackupTest.kt`

**Interfaces:**
- Consumes: Task 5.
- Produces:
  - `Layout.notificationDots: Boolean = false`
  - `class NotificationAccess(context: Context)`: `val component: ComponentName`, `fun isGranted(): Boolean` (`NotificationManager.isNotificationListenerAccessGranted`), `fun settingsIntent(): Intent` (`Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS` mit `EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME`), `val dots: StateFlow<Set<DotKey>>`; `LauncherModel.notifications`
  - `fun effectiveDots(setting: Boolean, granted: Boolean): Boolean`, `fun Layout.restoreNotificationDots(fromBackup: Boolean, granted: Boolean): Layout`
  - `enum class AccessResult { Granted, ExplainRestricted, NotGranted }`, `fun accessResult(granted: Boolean, sideloadHelp: Boolean, sdk: Int): AccessResult`
  - `@Composable fun AccessDialog(onContinue: () -> Unit, onDismiss: () -> Unit)`, `@Composable fun RestrictedDialog(onAppInfo: () -> Unit, onRetry: () -> Unit, onDismiss: () -> Unit)`
  - `BuildConfig.SIDELOAD_HELP`
  - `LauncherActions.requestNotificationAccess(onGranted: () -> Unit)`

- [ ] **Step 1: Failing tests** `NotificationAccessTest`:

```kotlin
@Test fun dotsNeedSettingAndAccess() {
    assertTrue(effectiveDots(true, true)); assertFalse(effectiveDots(true, false))
    assertFalse(effectiveDots(false, true)); assertFalse(effectiveDots(false, false))
}
@Test fun restoreNeverTurnsDotsOnWithoutAccess() {
    assertFalse(Layout(notificationDots = true).restoreNotificationDots(true, granted = false).notificationDots)
    assertTrue(Layout().restoreNotificationDots(true, granted = true).notificationDots)
}
@Test fun helpOnlyForSideloadedAppsFromAndroid13() {
    assertEquals(AccessResult.Granted, accessResult(true, true, 35))
    assertEquals(AccessResult.ExplainRestricted, accessResult(false, true, 33))
    assertEquals(AccessResult.NotGranted, accessResult(false, true, 32))
    assertEquals(AccessResult.NotGranted, accessResult(false, false, 35))
}
```

  `BackupTest.oldBackupHasDotsOff`; `AppearanceResetTest.resetAppearanceKeepsNotificationDots`.
- [ ] **Step 2:** Tests → FAIL. Reine Funktionen und Feld anlegen, → PASS.
- [ ] **Step 3:** Manifest:

```xml
<!-- Notification dots and the music widget, only once allowed; reads which app has one, never its text. -->
<service
    android:name=".notify.DotService"
    android:exported="false"
    android:label="@string/app_name"
    android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE">
    <intent-filter>
        <action android:name="android.service.notification.NotificationListenerService" />
    </intent-filter>
    <meta-data
        android:name="android.service.notification.default_filter_types"
        android:value="conversations|alerting|silent" />
</service>
```

  `SIDELOAD_HELP`: in `all` `true`, in `play` `false`, in `playTest` `true` nur mit `-PsideloadHelp`, sonst `false`.
- [ ] **Step 4:** `DotService`: hält `Map<String, NoteInfo>` (Schlüssel `sbn.key`), füllt sie in `onListenerConnected` aus `activeNotifications`, ändert sie in `onNotificationPosted`/`Removed` und liest bei `onNotificationRankingUpdate` nur `canShowBadge`, `isSuspended` und `suppressedVisualEffects and SUPPRESSED_EFFECT_BADGE` neu. Ergebnis `dotApps(...)` an `NotificationAccess.dots`. Beim Trennen leere Menge. Ist `notificationDots` beim Verbinden aus: nichts lesen, `requestUnbind()`. Aufrufe von `activeNotifications` gegen `SecurityException` sichern.
- [ ] **Step 5:** `LauncherModel`: Änderung von `notificationDots` auf an → `NotificationListenerService.requestRebind(component)`, auf aus → laufender Dienst `requestUnbind()`. `fun dropDotsWithoutAccess()` wie `dropContactsWithoutPermission`, in `MainActivity.onStart` und `SettingsActivity.onResume`. `BackupManager.restore` ruft `restoreNotificationDots` auf.
- [ ] **Step 6:** Ablauf in beiden Activities: `AccessDialog` → `settingsIntent()` über `StartActivityForResult` → `accessResult(isGranted(), BuildConfig.SIDELOAD_HELP, SDK_INT)` → bei `ExplainRestricted` `RestrictedDialog`. In `SettingsActivity` dabei `relock.externalStarted()` aufrufen. Ist der Zugriff schon da, ohne Dialog weiter.
- [ ] **Step 7:** `LauncherPermission.Notifications` nach `Contacts`; Wechsel von nicht erlaubt auf erlaubt in `refreshGranted` schaltet `notificationDots` ein. `SwitchRow` „Benachrichtigungspunkte“ nach der Beschriftung in `GlobalIconSettings` mit `effectiveDots(...)`, `SettingId.NotificationDots(Screen.Look, Area.Icons, …)`.
- [ ] **Step 8:** Texte:

| Name | en | de |
| --- | --- | --- |
| `notification_dots` | Notification dots | Benachrichtigungspunkte |
| `notification_dots_summary` | A dot on the icon when an app has a new notification | Ein Punkt am Icon, wenn eine App eine neue Mitteilung hat |
| `search_notification_dots` | dots, badge, notifications, unread | Punkte, Badge, Mitteilungen, Benachrichtigungen, ungelesen |
| `permission_notifications` | Notification dots and music | Benachrichtigungspunkte und Musik |
| `permission_notifications_why` | Shows which apps have something new, and what is playing. The text of your notifications is not read. | Zeigt, welche Apps etwas Neues haben und welche Musik läuft. Die Texte deiner Mitteilungen werden nicht gelesen. |
| `access_title` | Allow access to notifications? | Zugriff auf Benachrichtigungen erlauben? |
| `access_text` | clearlauncher needs this for the dots and the music widget. It only looks at which app has a notification and at the song that is playing. It does not read or store the text of your notifications, and nothing leaves your phone. Android shows a general warning on the next page. | clearlauncher braucht das für die Punkte und das Musik-Widget. Es schaut nur, welche App eine Mitteilung hat und welches Lied läuft. Die Texte deiner Mitteilungen werden nicht gelesen oder gespeichert, und nichts verlässt dein Handy. Auf der nächsten Seite zeigt Android einen allgemeinen Warnhinweis. |
| `access_continue` / `access_later` | Continue / Not now | Weiter / Nicht jetzt |
| `restricted_title` | Was the switch blocked? | War der Schalter gesperrt? |
| `restricted_text` | Android blocks this for apps installed from a file. Open the app info, tap ⋮ at the top and choose “Allow restricted settings”. Then try again. | Android sperrt das bei Apps, die als Datei installiert wurden. Öffne die App-Info, tippe oben auf ⋮ und wähle „Eingeschränkte Einstellungen zulassen“. Versuche es dann erneut. |
| `try_again` | Try again | Erneut versuchen |

  Für „App-Info“ den vorhandenen Text `app_info` nehmen.
- [ ] **Step 9:** Ganzer Testlauf → PASS; `assemblePlayTest` baut. Commit `Update 4: Zugriff auf Benachrichtigungen`.

### Task 7: Punkte zeichnen

**Files:**
- Create: `ui/Dot.kt`
- Modify: `data/AppRepository.kt`, `MainActivity.kt`, `ui/LauncherScreen.kt` (~455, ~486, ~526), `ui/FolderOverlay.kt` (~156), `ui/AppDrawer.kt` (~416, ~427, ~735, ~760), `ui/SecretFolder.kt` (~124), `ui/Preview.kt`, `res/values*/strings.xml`
- Test: `ui/DotTest.kt`

**Interfaces:**
- Consumes: `NotificationAccess.dots`, `folderDotApp`, `iconMainColor`, `effectiveDots`.
- Produces: `val LocalNotificationDots: ProvidableCompositionLocal<Set<DotKey>>` (`compositionLocalOf`, leer); `suspend fun AppRepository.mainColor(key: AppKey, shape: IconShape): Int?`; `@Composable fun WithDot(app: AppKey?, size: Dp, icon: @Composable () -> Unit)`; `fun dotSize(icon: Dp): Dp`; `fun dotBorder(argb: Int): Int`; `fun previewDots(apps: List<AppKey>): Set<DotKey>`.

- [ ] **Step 1: Failing tests** `DotTest`:

```kotlin
@Test fun dotIsAQuarterButNeverTiny() { assertEquals(15.dp, dotSize(60.dp)); assertEquals(8.dp, dotSize(20.dp)) }
@Test fun borderStandsOut() {
    assertEquals(0xFFFFFFFF.toInt(), dotBorder(0xFF1E88E5.toInt()))
    assertEquals(0xFF1B1B1F.toInt(), dotBorder(0xFFFFF176.toInt()))
}
@Test fun previewShowsDotsOnEveryThirdApp() {
    val apps = List(5) { AppKey("p$it", "c", 0) }
    assertEquals(setOf(DotKey("p0", 0), DotKey("p3", 0)), previewDots(apps))
}
```

- [ ] **Step 2:** Tests → FAIL. Umsetzen: Rand dunkel ab Leuchtdichte 0,6. → PASS.
- [ ] **Step 3:** `AppRepository.mainColor`: aus `icon(key, COLOUR_ICON_PX, shape)`, zwischengespeichert je `(key, shape)`, verworfen bei neuer `iconVersion` wie `colourCache`.
- [ ] **Step 4:** `WithDot`: `Box` um das Icon, Punkt mit `Alignment.TopEnd`, Rand 1,5 dp, Farbe `mainColor ?: MaterialTheme.colorScheme.primary`, Ein- und Ausblenden 150 ms, `contentDescription` `new_notification` („New notification“/„Neue Mitteilung“). Ohne Punkt nur `icon()`, gleiche Größe wie bisher.
- [ ] **Step 5:** `MainActivity` liefert `LocalNotificationDots` (leer, wenn `effectiveDots` falsch). Einbauen in `HomeApp`, `HomeFolder` (`folderDotApp`), Dock, `FolderOverlay`, `SecretFolder` und `DrawerApp`; `DrawerApp` bekommt `showDot: Boolean`, bei Suchtext `false`. Nicht in `AppIconImage`, `FolderIcon`, `DragVisual`, `SearchRows`.
- [ ] **Step 6:** Vorschauen (`HomePreview`, `IconsPreview`, `FolderSettingsPreview`, `DrawerPreview`): bei `layout.notificationDots` und Zugriff `previewDots` der gezeigten Apps, sonst leer.
- [ ] **Step 7:** Ganzer Testlauf → PASS; `assemblePlayTest` baut. Commit `Update 4: Benachrichtigungspunkte an den Icons`.

### Task 8: Musik beobachten

**Files:**
- Create: `music/Music.kt`, `music/LastSongStore.kt`, `music/MusicRepository.kt`
- Modify: `ClearLauncherApp.kt`, `MainActivity.kt` (`onStart`, `onStop`)
- Test: `music/MusicTest.kt`, `music/LastSongStoreTest.kt`

**Interfaces:**
- Consumes: `NotificationAccess.component`, `isGranted()`.
- Produces:
  - `data class SessionInfo(val packageName: String, val title: String?, val artist: String?, val playing: Boolean, val actions: Long)`
  - `@Serializable data class LastSong(val packageName: String, val title: String, val artist: String?)`
  - `data class Song(val packageName: String, val title: String, val artist: String?, val playing: Boolean, val live: Boolean, val actions: Long)`
  - `data class MusicControls(val previous: Boolean, val playPause: Boolean, val next: Boolean)`
  - `fun pickSession(sessions: List<SessionInfo>, secret: Set<String>): Int?` (Index), `fun shownSong(session: SessionInfo?, last: LastSong?, secret: Set<String>): Song?`, `fun Song.controls(): MusicControls`
  - `class LastSongStore(dir: File) { fun load(): LastSong?; fun save(song: LastSong, cover: ByteArray?); fun cover(): File?; fun clear() }`
  - `class MusicRepository`: `val song: StateFlow<Song?>`, `val cover: StateFlow<ImageBitmap?>`, `fun start()`, `fun stop()`, `fun previous()`, `fun playPause()`, `fun next()`, `fun open()`; `LauncherModel.music`

- [ ] **Step 1: Failing tests**

```kotlin
// MusicTest; PlaybackState: PAUSE = 2, PLAY = 4, SKIP_TO_PREVIOUS = 16, SKIP_TO_NEXT = 32, PLAY_PAUSE = 512
private fun s(pkg: String, title: String? = "T", playing: Boolean = false, actions: Long = 0) = SessionInfo(pkg, title, "K", playing, actions)
@Test fun playingWinsThenAndroidsOrder() {
    assertEquals(1, pickSession(listOf(s("a"), s("b", playing = true)), emptySet()))
    assertEquals(0, pickSession(listOf(s("a"), s("b")), emptySet()))
}
@Test fun untitledAndSecretSessionsAreSkipped() {
    assertEquals(1, pickSession(listOf(s("a", title = " "), s("b")), emptySet()))
    assertNull(pickSession(listOf(s("a", playing = true)), setOf("a")))
}
@Test fun lastSongStaysWithoutSession() =
    assertEquals(Song("a", "Alt", null, playing = false, live = false, actions = 0), shownSong(null, LastSong("a", "Alt", null), emptySet()))
@Test fun rememberedSongOfSecretAppIsNotShown() =
    assertNull(shownSong(null, LastSong("a", "Alt", null), setOf("a")))
@Test fun controlsFollowTheApp() {
    assertEquals(MusicControls(true, true, false), shownSong(s("a", actions = 16L or 512L), null, emptySet())!!.controls())
    // Ohne laufende App: Abspielen öffnet sie, der Rest ist blass.
    assertEquals(MusicControls(false, true, false), shownSong(null, LastSong("a", "Alt", null), emptySet())!!.controls())
}
// LastSongStoreTest (TemporaryFolder)
@Test fun songAndCoverSurvive() // save, neue Instanz: load gleich, cover().readBytes() gleich
@Test fun newSongWithoutCoverDropsTheOldPicture() // zweites save mit cover = null → cover() == null
@Test fun clearRemovesEverything() // danach load() == null, cover() == null
@Test fun brokenFileIsNoSong() // "{" in last.json → load() == null
```

- [ ] **Step 2:** Tests → FAIL. Reine Funktionen und `LastSongStore` (`filesDir/music/last.json`, `cover.jpg`) umsetzen. → PASS.
- [ ] **Step 3:** `MusicRepository`: `start()` nur, wenn ein Musik-Widget im Layout ist und Zugriff besteht; `getActiveSessions(component)` sofort lesen, dann `addOnActiveSessionsChangedListener` und je Sitzung `MediaController.Callback`. `stop()` meldet alles ab. `SecurityException` → wie ohne Zugriff. Titel aus `METADATA_KEY_TITLE`, sonst `DISPLAY_TITLE`; Künstler aus `ARTIST`, sonst `DISPLAY_SUBTITLE`; Bild aus `ALBUM_ART`, `ART`, `DISPLAY_ICON` (nur Bitmaps, höchstens 512 px, JPEG 85). Adressen von Bildern nie laden.
- [ ] **Step 4:** Merken bei neuem Titel oder Bild. `playPause()` ohne Sitzung → `open()`. `open()`: `sessionActivity` der laufenden Sitzung (ab Android 14 mit `ActivityOptions` `MODE_BACKGROUND_ACTIVITY_START_ALLOWED`), sonst die App über `apps.launch`; ohne Lied `Intent.makeMainSelectorActivity(ACTION_MAIN, CATEGORY_APP_MUSIC)`.
- [ ] **Step 5:** `clear()`, sobald kein Musik-Widget mehr da ist und kein „Rückgängig“ es hält, der Zugriff fehlt, die App deinstalliert (`apps.removed`) oder versteckt wird. Wechsel im Layout (Widget dazu oder weg) startet bzw. stoppt, solange `MainActivity` sichtbar ist. „Ist ein Musik-Widget da“ als `fun Layout.hasMusic(): Boolean` in `Music.kt`; `BuiltinKind.Music` samt Größen (`4 to 2`, `2 to 1`) und `startsOnGlass()` hier anlegen, UI-Zweige vorerst leere Fläche.
- [ ] **Step 6:** Ganzer Testlauf → PASS. Commit `Update 4: laufende Musik erkennen`.

### Task 9: Musik-Widget

**Files:**
- Create: `ui/MusicWidget.kt`
- Modify: `ui/Widgets.kt`, `ui/ItemMenu.kt`, `ui/UndoBar.kt`, `ui/Preview.kt`, `ui/LauncherScreen.kt`, `ui/Symbols.kt`, `MainActivity.kt`, `res/values*/strings.xml`
- Test: `music/MusicFaceTest.kt`, `model/BuiltinWidgetTest.kt`

**Interfaces:**
- Consumes: Task 8, `LauncherActions.requestNotificationAccess`.
- Produces: `enum class MusicShape { Mini, Row, Full }`, `fun musicShape(widthDp: Float, heightDp: Float): MusicShape` in `Music.kt`; `MusicWidget(item, width, height, ui, drag, actions)`, `MusicFace(item, song, cover, access, shape, onAction)`.

- [ ] **Step 1: Failing tests**

```kotlin
@Test fun shapeFollowsTheRoom() {
    assertEquals(MusicShape.Mini, musicShape(170f, 80f))   // 2 × 1: Bild, Abspielen
    assertEquals(MusicShape.Row, musicShape(350f, 80f))    // 4 × 1: Bild, Titel, Abspielen
    assertEquals(MusicShape.Full, musicShape(350f, 170f))  // 4 × 2: alles
    assertEquals(MusicShape.Mini, musicShape(170f, 170f))  // schmal und hoch: kein Titel quetschen
}
// BuiltinWidgetTest.musicSizesAndGlass: 4 to 2, 2 to 1, neu auf Glas
```

- [ ] **Step 2:** Tests → FAIL. `Full` ab 220 × 120 dp, `Row` ab 220 dp Breite, sonst `Mini`. → PASS.
- [ ] **Step 3:** `MusicFace`: Bild mit runden Ecken, sonst App-Icon, sonst Notensymbol; Titel und Künstler je eine Zeile mit „…“; Knöpfe mindestens 48 dp mit `contentDescription`, ohne Funktion 38 % Deckkraft und nicht antippbar. Knöpfe tippen über dasselbe Muster wie `agendaClick` in `AgendaPage.kt`, damit langer Druck und Ziehen beim Rahmen bleiben (die Funktion dafür als `widgetPartClick` nach `BuiltinWidget.kt` ziehen). Bei Arabisch bleiben Zurück/Abspielen/Weiter in der Reihenfolge links nach rechts.
- [ ] **Step 4:** Zustände: kein Zugriff → `music_access`, Tipp `requestNotificationAccess { music.start() }`; kein Lied → `music_none`, Tipp öffnet die Musik-App; sonst Tipp auf Bild oder Titel `music.open()`. `addBuiltinWidget(Music, …)` fragt ohne Zugriff einmal nach. Die Punkte bleiben dabei aus.
- [ ] **Step 5:** Auswahl, Menü („Auf Glas“, Entfernen), Rückgängig, Vorschau ergänzen. Texte: `music` „Music“/„Musik“, `music_none` „No music“/„Keine Musik“, `music_access` „Allow access“/„Zugriff erlauben“, `music_play` „Play“/„Abspielen“, `music_pause` „Pause“/„Pause“, `music_previous` „Previous“/„Zurück“, `music_next` „Next“/„Weiter“.
- [ ] **Step 6:** Ganzer Testlauf → PASS; `assemblePlayTest` baut. Commit `Update 4: Musik-Widget`.

### Task 10: Abschluss Etappe 2

**Files:**
- Modify (Projektordner): `clearlauncher-changelog.md`, `clearlauncher-funktionen.md`, `clearlauncher-entscheidungen.md`, `02 Play Store/datenschutz/app-privacy.html`, `02 Play Store/CHECKLISTE.md`

- [ ] **Step 1:** Ganzer Testlauf und Lint wie in Task 4. `git diff update-3 -- app/src/main | grep -n "extras\|tickerText\|EXTRA_TEXT\|EXTRA_TITLE"` → im Paket `notify` kein Treffer.
- [ ] **Step 2:** `installPlayTest` auf `emulator-5582` wie in Task 4. Testmitteilung: `adb -s emulator-5582 shell cmd notification post -t Test dot1 Text` (kommt von der Shell; für einen Punkt an einer sichtbaren App eine App nutzen, die selbst eine Mitteilung zeigt, z. B. Wecker „verpasst“ oder Download).
- [ ] **Step 3:** Im Emulator, je mit Screenshot: Schalter, Dialog, ablehnen, erlauben, entziehen; Willkommensseite nur in einer frischen Zweitinstallation (Daten der Test-App nicht löschen, ohne Timo zu fragen); Punkte auf Homescreen, Dock, Ordner, offenem Ordner, Drawer, „Versteckt“, keine in der Suche; Musik mit einer Medien-App abspielen, pausieren, App beenden; Arabisch, 200 % Schrift, hell, dunkel, gesperrter Homescreen, gesperrte Einstellungen.
- [ ] **Step 4:** Website-Hinweis: `.\gradlew.bat :app:assemblePlayTest -PsideloadHelp`, APK auf den Emulator kopieren und dort in der Dateien-App installieren (per adb installierte Apps sperrt Android nicht). Prüfen, dass Androids Sperre und danach `RestrictedDialog` erscheinen und der beschriebene Weg stimmt. Stimmt er nicht, Texte in allen 17 Sprachen anpassen. Danach wieder die normale Test-App installieren.
- [ ] **Step 5:** Datenschutztext (Englisch, gültig für alte und neue Version, „in versions after 0.7.1“; vor dem Schreiben die dann veröffentlichte Version prüfen): Zugriff auf Benachrichtigungen (welche App, laufendes Lied; Texte nicht gelesen oder gespeichert), letztes Lied und Kopien gewählter Fotos bleiben auf dem Gerät, Sicherungsdatei enthält die Fotos, Rechtsgrundlage und Rechte-Liste ergänzen, Datum ändern.
- [ ] **Step 6:** Checkliste „Update 4 hochladen“: prüfen, ob die Play Console für den Zugriff auf Benachrichtigungen eine Erklärung verlangt; Datensicherheit (nur auf dem Gerät verarbeitet) bestätigen; Datenschutzseite vor dem Upload veröffentlichen; Store-Beschreibung um Punkte, Akku, Foto und Musik ergänzen; Screenshots.
- [ ] **Step 7:** Changelog („Update 4, Etappe 2“), Funktionsliste, Stand in den Entscheidungen. „Noch auf dem Handy zu prüfen“: echte Musik-App, Arbeitsprofil, Akku beim Laden, Akkuverbrauch über einen Tag mit Punkten an, TalkBack. Commit, Push.
- [ ] **Step 8:** Nach Timos OK und erst, wenn Update 3 in `main` ist: `update-4` nach `main`, pushen, Worktree aufräumen. Kein Release ohne Ansage.
