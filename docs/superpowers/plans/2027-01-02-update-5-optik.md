# Update 5 „Optik“ Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Eine wählbare Schriftart für ganz clearlauncher und fertige sowie eigene Looks mit Vorschau und Weg zurück.

**Architecture:** Die Schrift ist ein Feld in `Appearance`; `ClearTheme` und ein `CompositionLocal` bringen sie in alle Texte. Ein Look ist ein vollständiges `Appearance` mit Namen und liegt im `Layout`; eine reine Funktion `withLook` entscheidet, was er ändern darf. Eigene Schriftdateien und Bilder der Looks liegen in einem gemeinsamen Ordner und werden wie die Fotos der Foto-Widgets aufgeräumt und gesichert.

**Tech Stack:** Kotlin, Jetpack Compose, kotlinx.serialization, JUnit 4. Fünf Schriftdateien (SIL OFL 1.1), keine neue Bibliothek.

**Spec:** `docs/superpowers/specs/2027-01-02-update-5-optik-design.md`

## Global Constraints

- Worktree `C:\Users\localuser\code\clearlauncher-update-5`, Branch `update-5` (von `main`, 0.9.0). In `C:\Users\localuser\code\clearlauncher` nie Branch wechseln. Vor jeder Etappe `git fetch`, dann `git merge origin/main`.
- Gradle nur über PowerShell: `.\gradlew.bat :app:testDebugUnitTest --tests "<Klasse>"`; ganzer Lauf ohne `--tests`; Bau: `.\gradlew.bat :app:assemblePlayTest`.
- Pfade ohne Präfix liegen unter `app/src/main/java/eu/clearlauncher/app/`, Tests unter `app/src/test/java/eu/clearlauncher/app/`, `res/` unter `app/src/main/res/`.
- minSdk 31, targetSdk 37. Kein neues Recht, kein Internetzugriff.
- Nach dem Update sieht bei bestehenden Nutzern nichts anders aus: `font = AppFont.System`, `looks` leer, `lookBefore = null`. Mit `System` bleibt jeder `TextStyle` genau wie bisher (`fontFamily = null`).
- Eigene Schrift höchstens 10 MB, höchstens 3 verschiedene. Höchstens 20 eigene Looks, Namen höchstens 30 Zeichen.
- Schriftdateien unverändert mitliefern. Keine Condensed-Schriften. „Google“ nur als Name der Schrift „Google Sans“.
- Jeder Task mit neuen Texten legt sie in allen 17 Sprachen an: `values`, `-de`, `-ar`, `-b+zh+Hans`, `-b+zh+Hant`, `-es`, `-fr`, `-hi`, `-in`, `-it`, `-nl`, `-pl`, `-pt`, `-ru`, `-sl`, `-tr`, `-uk`. Unten stehen (en) und (de), der Rest wird übersetzt.
- Jede Änderung aus den Einstellungen über `update { }` bzw. `unlessLocked { }` in `SettingsActivity`, damit die Sperre greift. Rechts nach links beachten.
- Test-App ist `eu.clearlauncher.app.playtest` („dev clearlauncher“) auf `emulator-5582`, immer `adb -s emulator-5582`. Die Play-Version nie überschreiben, echte Kontakte nicht anfassen, keine Symbole auf den Startbildschirm legen. Geänderte Systemeinstellungen danach zurückstellen.
- Commits mit der Zeile `Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>`. Das Repo ist öffentlich: keine privaten Daten in Code, Tests oder Bildern.

## Review Focus

1. Eigene Schriftdatei fehlt oder ist beschädigt, wenn der Homescreen startet: Systemschrift, kein Absturz. Test in Task 3 (`unusableOwnFontFallsBack`), Prüfung im Emulator.
2. Selbst gebautes Aussehen, dann mehrere Looks nacheinander übernommen: „Vorher“ zeigt noch das selbst gebaute. Test in Task 5 (`tryingManyLooksKeepsTheOwnOne`).
3. Look mit anderem Raster oder verstecktem Dock gespeichert, auf einem anderen Aufbau übernommen: Nichts verschiebt sich. Test in Task 4 (`lookNeverMovesAnything`).
4. Dieselbe eigene Schrift steckt in zwei Looks, einer wird gelöscht: Die Datei bleibt. Test in Task 5 (`sharedFontFileStays`).
5. Sicherung mit drei großen Schriften und vielen Bildern: Schreiben und Lesen gehen ohne Speicherfehler. Streams in Task 6, Messung im Emulator.

---

## Etappe 1: Schriftart

### Task 1: Mitgelieferte Schriften und Modell

**Files:**
- Create: `model/AppFont.kt`, `res/font/google_sans.ttf`, `res/font/inter.ttf`, `res/font/nunito.ttf`, `res/font/literata.ttf`, `res/font/atkinson.ttf`, `res/raw/info_page_ofl_1_1.txt`
- Modify: `model/Appearance.kt` (`Appearance`, `resetAppearance`), `info/InfoApp.kt`
- Test: `model/AppFontTest.kt`, `model/AppearanceResetTest.kt`, `model/BackupTest.kt`

**Interfaces:**
- Produces:
  - `enum class AppFont(val title: String?, @param:FontRes val file: Int?, val weights: IntRange)` mit `System(null, null)`, `GoogleSans`, `Inter`, `Nunito`, `Literata`, `Atkinson`, `Own(null, null)`
  - `@Serializable data class OwnFont(val file: String, val name: String)`
  - `Appearance.font: AppFont = AppFont.System`, `Appearance.ownFont: OwnFont? = null`
  - `fun AppFont.covers(language: String): Boolean` (ISO-Code der App-Sprache; `System` und `Own` immer `true`)

- [ ] **Step 1: Schriftdateien holen.** Quelle `https://github.com/google/fonts/tree/main/ofl/<ordner>`, nur die aufrechte Datei, unverändert, umbenannt wie oben: `googlesans/GoogleSans[GRAD,opsz,wght].ttf` (4 974 940 Byte), `inter/Inter[opsz,wght].ttf` (876 576), `nunito/Nunito[wght].ttf` (276 932), `literata/Literata[opsz,wght].ttf` (955 132), `atkinsonhyperlegiblenext/AtkinsonHyperlegibleNext[wght].ttf` (114 552). Weicht eine Größe ab, gibt es eine neue Fassung: Lizenz und Zeichen in `METADATA.pb` erneut prüfen. Commit-Kennung der Quelle in die Commit-Nachricht.
- [ ] **Step 2: Failing tests**

```kotlin
// AppFontTest
@Test fun oldLayoutsKeepTheSystemFont() = assertEquals(AppFont.System, Appearance().font)
@Test fun fontsKnowTheirScripts() {
    assertTrue(AppFont.entries.filter { it != AppFont.System && it != AppFont.Own }.all { it.covers("de") && it.covers("tr") && it.covers("pl") })
    assertEquals(setOf(AppFont.GoogleSans, AppFont.Inter, AppFont.Nunito, AppFont.Literata), bundledCovering("ru"))
    assertEquals(bundledCovering("ru"), bundledCovering("uk"))
    assertEquals(setOf(AppFont.GoogleSans), bundledCovering("ar"))
    assertEquals(setOf(AppFont.GoogleSans), bundledCovering("hi"))
    assertEquals(emptySet<AppFont>(), bundledCovering("zh"))
}
private fun bundledCovering(language: String) = AppFont.entries.filter { it.file != null && it.covers(language) }.toSet()
// AppearanceResetTest
@Test fun resetBringsBackTheSystemFontAndKeepsTheOwnFile() {
    val own = OwnFont("a.ttf", "Meine")
    val reset = Layout(appearance = Appearance(font = AppFont.Own, ownFont = own)).resetAppearance().appearance
    assertEquals(AppFont.System, reset.font); assertEquals(own, reset.ownFont)
}
```

  `BackupTest`: `fontRoundTrip` (Layout mit `font = Nunito` schreiben und lesen), `backupWithoutFontReads` (vorhandenes altes JSON → `System`).
- [ ] **Step 3:** `.\gradlew.bat :app:testDebugUnitTest --tests "*AppFontTest" --tests "*AppearanceResetTest" --tests "*BackupTest"` → FAIL (unbekannte Namen).
- [ ] **Step 4:** Umsetzen. `title` ist „Google Sans“, „Inter“, „Nunito“, „Literata“, „Atkinson Hyperlegible“ (Eigennamen, nicht übersetzt). `weights`: Google Sans `400..700`, Inter `100..900`, Nunito `200..1000`, Literata `200..900`, Atkinson `200..800`.
- [ ] **Step 5:** Infoseite: `val Ofl = InfoLicense("SIL Open Font License 1.1", R.raw.info_page_ofl_1_1)` in `InfoApp.kt` (nicht in `InfoScreen.kt`, die Datei teilen sich alle clear-Apps), fünf `InfoLibrary`-Einträge mit Copyright-Zeile aus der jeweiligen `OFL.txt`. Die Textdatei enthält die fünf Copyright-Zeilen und einmal den Lizenztext.
- [ ] **Step 6:** Tests → PASS. `assemblePlayTest` bauen und die Größe der APK vorher (Stand `main`) und nachher notieren; Zuwachs in den Bericht an Timo.
- [ ] **Step 7:** Commit `Update 5: Schriften mitliefern`.

### Task 2: Schrift in allen Texten

**Files:**
- Create: `ui/theme/AppFonts.kt`
- Modify: `ui/theme/ClearTheme.kt`, `MainActivity.kt` (~211), `settings/SettingsActivity.kt` (~460, `OnWallpaperTitle` ~1684), `wallpaper/WallpaperCaptureActivity.kt` (~62), `ui/Icons.kt` (`textStyle` ~138), `ui/LabelShade.kt` (~114), `ui/AgendaPage.kt` (276–501), `ui/BatteryWidget.kt` (111–173), `ui/ClockWidget.kt` (93–137), `ui/MusicWidget.kt` (~108), `ui/ScrollBar.kt` (~135)
- Test: `ui/AppFontsTest.kt`, `model/LabelStyleTest.kt`

**Interfaces:**
- Consumes: `AppFont`, `OwnFont` (Task 1)
- Produces:
  - `val LocalAppFont: ProvidableCompositionLocal<FontFamily?>` (null = System)
  - `fun AppFont.bundledFamily(): FontFamily?`, `fun fontWeights(range: IntRange): List<Int>`
  - `fun Typography.withFamily(family: FontFamily?): Typography` (null gibt dasselbe Objekt zurück)
  - `@Composable fun ClearTheme(dark: Boolean = isSystemInDarkTheme(), font: FontFamily? = null, content: @Composable () -> Unit)`
  - `@Composable fun ProvideAppFont(font: FontFamily?, content: @Composable () -> Unit)` – setzt Typografie und `LocalAppFont`, Farben und Formen bleiben (für Vorschauen)
  - `fun LabelStyle.textStyle(dark: Boolean, family: FontFamily? = null): TextStyle`

- [ ] **Step 1: Failing tests**

```kotlin
// AppFontsTest
@Test fun weightsStayInsideTheFont() {
    assertEquals(listOf(400, 500, 600, 700), fontWeights(400..700))
    assertEquals(listOf(300, 400, 500, 600, 700), fontWeights(100..900))
}
@Test fun systemFontChangesNothing() {
    val t = Typography(); assertSame(t, t.withFamily(null)); assertNull(AppFont.System.bundledFamily())
}
@Test fun everyStyleGetsTheFamily() {
    val t = Typography().withFamily(FontFamily.Serif)
    val all = listOf(t.displayLarge, t.displayMedium, t.displaySmall, t.headlineLarge, t.headlineMedium, t.headlineSmall,
        t.titleLarge, t.titleMedium, t.titleSmall, t.bodyLarge, t.bodyMedium, t.bodySmall, t.labelLarge, t.labelMedium, t.labelSmall)
    assertTrue(all.all { it.fontFamily == FontFamily.Serif })
}
// LabelStyleTest
@Test fun labelsKeepTheirStyleWithoutAFont() {
    val s = LabelStyle().textStyle(false); assertNull(s.fontFamily); assertEquals(TextUnit.Unspecified, s.lineHeight)
}
@Test fun labelsWithAFontHaveAFixedLineHeight() {
    val s = LabelStyle(sizeSp = 12).textStyle(false, FontFamily.Serif)
    assertEquals(FontFamily.Serif, s.fontFamily); assertEquals(16.sp, s.lineHeight)
}
```

- [ ] **Step 2:** Tests laufen lassen → FAIL.
- [ ] **Step 3:** `AppFonts.kt` umsetzen. `bundledFamily` baut je Strichstärke aus 300, 400, 500, 600, 700 innerhalb von `weights` ein `Font(file, FontWeight(n), variationSettings = FontVariation.Settings(FontVariation.weight(n)))`. Feste Zeilenhöhe `sizeSp * 4 / 3`, weil die Schriften verschieden hoch bauen und die Zellen sonst wachsen.
- [ ] **Step 4:** `ClearTheme` nimmt `font` und setzt `LocalAppFont`. In den drei Activities das `Appearance` oberhalb von `ClearTheme` lesen; bis Task 3 mit `appearance.font.bundledFamily()`.
- [ ] **Step 5:** Jeden in „Files“ genannten `TextStyle(...)` um `fontFamily = LocalAppFont.current` ergänzen. `OnWallpaperTitle` wird dafür eine `@Composable`-Funktion. `ScrollBar.kt` und die `BasicTextField`s in `AppDrawer.kt` (~814) und `FolderOverlay.kt` (~105) prüfen: Nur ergänzen, wenn ihr Stil nicht aus `MaterialTheme.typography` kommt.
- [ ] **Step 6:** `AgendaPage.datePaint` bekommt `typeface: Typeface`; an den Aufrufstellen `LocalFontFamilyResolver.current.resolve(LocalAppFont.current).value as Typeface`, bei `null` weiter `Typeface.DEFAULT`.
- [ ] **Step 7:** `git grep -n "TextStyle(" -- '*.kt'`: Jeder Treffer außerhalb von Tests hat `fontFamily` oder geht von `MaterialTheme.typography` aus.
- [ ] **Step 8:** Ganzer Testlauf → PASS. Im Emulator `font` fest auf `Literata` stellen (nicht einchecken, mit Serifen fällt jede vergessene Stelle auf) und Homescreen, Drawer, Ordner, Agenda, alle eigenen Widgets, Menüs, Einstellungen und Willkommensseite ansehen.
- [ ] **Step 9:** Commit `Update 5: Schriftart gilt in allen Texten`.

### Task 3: Eigene Schriftdatei und Seite „Schriftart“

**Files:**
- Create: `data/LookFiles.kt`, `model/LookFileUse.kt`, `settings/FontSettings.kt`
- Modify: `ClearLauncherApp.kt` (`LauncherModel`), `ui/theme/AppFonts.kt`, `MainActivity.kt`, `wallpaper/WallpaperCaptureActivity.kt`, `settings/SettingsActivity.kt` (`Screen`, `back`, `MainSettings`, `LookScreen` ~1052–1145), `settings/SettingSearch.kt`, `ui/Symbols.kt`, `model/Backup.kt`, `data/BackupManager.kt`, `res/values*/strings.xml`
- Test: `data/LookFilesTest.kt`, `model/LookFileUseTest.kt`, `model/BackupTest.kt`, `settings/SettingSearchTest.kt`

**Interfaces:**
- Consumes: Task 1, Task 2
- Produces:
  - in `LookFiles.kt`: `const val MAX_FONT_BYTES = 10 * 1024 * 1024`, `fun fontExtension(bytes: ByteArray): String?` („ttf“/„otf“/null), `fun lookFileName(bytes: ByteArray, extension: String): String` (erste 32 Hex-Zeichen von SHA-256), `fun isLookFileName(name: String): Boolean`
  - `class LookFiles(filesDir: File)` mit Ordner `looks`: `val pending: StateFlow<Set<String>>`, `suspend fun save(bytes: ByteArray, extension: String): String?`, `suspend fun claim(files: Collection<String>)`, `fun done(files: Collection<String>)`, `fun file(name: String): File?` (nur vorhandene), `fun read(name: String): ByteArray?`, `suspend fun writeChecked(name: String, bytes: ByteArray): Boolean`, `suspend fun deleteUnused(unused: (Set<String>) -> Set<String>)`; `LauncherModel.lookFiles`
  - in `LookFileUse.kt`: `const val MAX_OWN_FONTS = 3`, `fun Layout.lookFiles(): Set<String>`, `fun Layout.keepLookFiles(exists: (String) -> Boolean): Layout`, `fun unusedLookFiles(all: Set<String>, layout: Layout, undo: UndoOffer?, pending: Set<String>): Set<String>`
  - in `AppFonts.kt`: `fun ownFamily(file: File?, usable: (File) -> Boolean): FontFamily?`, `@Composable fun rememberAppFont(appearance: Appearance, files: LookFiles): FontFamily?`
  - `Backup.lookFiles: Map<String, String> = emptyMap()` (Name → Base64)
  - `@Composable fun PreviewCard(layout: Layout, modifier: Modifier, onGlassShown: (Boolean) -> Unit = {}, content: @Composable (Modifier) -> Unit)` aus `LookScreen` herausgezogen (Hintergrundbild, `ProvideGlass`, `ProvideWallpaperShade`, Knopf „Hintergrund übernehmen“, dazu neu `ProvideAppFont`)
  - `Screen.Font`, `SettingId.Font` (page), `SettingId.FontOwn`

- [ ] **Step 1: Failing tests**

```kotlin
// LookFilesTest
@Test fun fontsAreKnownByTheirFirstBytes() {
    assertEquals("ttf", fontExtension(byteArrayOf(0, 1, 0, 0) + ByteArray(8)))
    assertEquals("ttf", fontExtension("true".toByteArray() + ByteArray(8)))
    assertEquals("otf", fontExtension("OTTO".toByteArray() + ByteArray(8)))
    listOf("ttcf", "wOF2", "PK\u0003\u0004", "%PDF").forEach { assertNull(it, fontExtension(it.toByteArray() + ByteArray(8))) }
    assertNull(fontExtension(ByteArray(2)))
}
@Test fun sameContentHasTheSameName() {
    assertEquals(lookFileName(byteArrayOf(1, 2), "ttf"), lookFileName(byteArrayOf(1, 2), "ttf"))
    assertNotEquals(lookFileName(byteArrayOf(1, 2), "ttf"), lookFileName(byteArrayOf(1, 3), "ttf"))
}
@Test fun onlyPlainNames() {
    assertTrue(isLookFileName(lookFileName(byteArrayOf(1), "otf"))); assertTrue(isLookFileName("a".repeat(32) + ".jpg"))
    listOf("../a.ttf", "a/b.ttf", "a.exe", "").forEach { assertFalse(it, isLookFileName(it)) }
}
@Test fun unusableOwnFontFallsBack() {
    // Der gute Fall lädt die Datei sofort und braucht Android: im Emulator prüfen.
    assertNull(ownFamily(null) { true }); assertNull(ownFamily(File("a.ttf")) { false })
}
// LookFileUseTest
private val own = Appearance(font = AppFont.Own, ownFont = OwnFont("a.ttf", "Meine"))
@Test fun filesInUseAreKept() {
    val layout = Layout(appearance = own)
    val offer = UndoOffer(UndoKind.Removed, null, Layout(appearance = own.copy(ownFont = OwnFont("b.ttf", "B"))), layout)
    val all = setOf("a.ttf", "b.ttf", "c.ttf", "d.jpg")
    assertEquals(setOf("d.jpg"), unusedLookFiles(all, layout, offer, pending = setOf("c.ttf")))
}
@Test fun ownFontStaysWhileAnotherFontIsChosen() =
    assertEquals(setOf("a.ttf"), Layout(appearance = own.copy(font = AppFont.Inter)).lookFiles())
@Test fun missingFontFileMeansSystemFont() {
    val a = Layout(appearance = own).keepLookFiles { false }.appearance
    assertEquals(AppFont.System, a.font); assertNull(a.ownFont)
}
```

  `BackupTest`: `ownFontRoundTrip` (Name und Bytes), `backupVersionStaysThree`.
- [ ] **Step 2:** Tests → FAIL.
- [ ] **Step 3:** `LookFiles` nach dem Muster von `PhotoStore` umsetzen (Sperre, `pending`). `save` schreibt erst `pending` und prüft eine Schrift danach mit `Typeface.Builder(file).build() != null`, sonst löschen und `null`. `writeChecked` prüft dasselbe, dazu Größe und dass der Name zum Inhalt passt; bei `.jpg` Seitenlänge 1 bis 8192 px.
- [ ] **Step 4:** `ownFamily` gibt `FontFamily(Font(file, FontWeight.Normal))`; fett rechnet Compose dazu. `rememberAppFont` prüft die Datei mit `Typeface.Builder`, bevor Compose sie lädt, sonst würde eine kaputte Datei beim Zeichnen abstürzen. Die drei Activities nutzen jetzt `rememberAppFont`.
- [ ] **Step 5:** Aufräumen in `LauncherModel.init` wie bei den Fotos, mit `unusedLookFiles`. Sicherung: Dateien schreiben; beim Wiederherstellen `claim`, `writeChecked`, `keepLookFiles`, `done`.
- [ ] **Step 6:** Tests → PASS.
- [ ] **Step 7:** `PreviewCard` herausziehen; `LookScreen` sieht danach unverändert aus (vorher und nachher Screenshot je Reiter vergleichen).
- [ ] **Step 8:** Seite „Schriftart“: oben `PreviewCard` mit `HomePreview` und eingeschalteten Beschriftungen, damit man die Schrift sieht. Darunter eine Zeile je Schrift, Auswahl mit `Role.RadioButton`, Name und Beispielsatz in der Schrift selbst; Antippen gilt sofort. Letzte Zeile „Eigene Schrift“: ohne Datei öffnet sie `OpenDocument` mit `font/*`, `application/x-font-ttf`, `application/x-font-otf`, `application/vnd.ms-opentype`, `application/octet-stream`; mit Datei wählt sie diese aus, ein Knopf daneben tauscht sie. Name ist der Dateiname ohne Endung, höchstens 40 Zeichen. Vor und nach der Dateiauswahl `relock.externalStarted()` und `locked()` wie bei `openBackup`. Lesen bricht nach `MAX_FONT_BYTES + 1` ab.
- [ ] **Step 9:** Hauptseite: `NavigationRow` „Schriftart“ direkt vor „Icons“, Zusammenfassung ist der Name der Schrift. `back()`, `SettingId.symbol`, `accent` (Pink) und `place` ergänzen. Neues Symbol `FontSymbol` (großes und kleines A).
- [ ] **Step 10:** Texte: `font` „Font“/„Schriftart“, `font_system` „System font“/„Systemschrift“, `font_own` „Own font“/„Eigene Schrift“, `font_own_summary` „Choose a TTF or OTF file“/„TTF- oder OTF-Datei auswählen“, `font_replace` „Choose another file“/„Andere Datei auswählen“, `font_sample` „The quick brown fox jumps over 12 lazy dogs“/„Zwölf Boxkämpfer jagen Viktor quer über den Sylter Deich“ (je Sprache ein eigener kurzer Satz, nicht übersetzt), `font_partial` „This font has no characters for your language. Android uses the system font for them.“/„Diese Schrift hat keine Zeichen für deine Sprache. Android nimmt dafür die Systemschrift.“, `font_invalid` „This file is not a font clearlauncher can use.“/„Diese Datei ist keine Schrift, die clearlauncher verwenden kann.“, `font_too_large` „The font is larger than 10 MB.“/„Die Schrift ist größer als 10 MB.“, `search_font`, `search_font_own` mit Suchwörtern.
- [ ] **Step 11:** Ganzer Testlauf → PASS. Commit `Update 5: Seite „Schriftart“ mit eigener Datei`.

### Etappe 1 prüfen

- [ ] `assemblePlayTest` auf `emulator-5582` installieren. Jede Schrift auf Homescreen, Drawer, Agenda und in den Einstellungen; Deutsch, Arabisch, Russisch, Hindi, Chinesisch; 200 % Schrift; hell und dunkel. Nichts abgeschnitten, Zellen nicht höher als mit Systemschrift.
- [ ] Eigene Schrift: gültige TTF und OTF, PDF mit Endung `.ttf`, Datei über 10 MB, abgeschnittene TTF. Danach in der Test-App (`run-as`, falls der Build es zulässt, sonst mit einem Debug-Build) die Datei unter `files/looks` durch Müll ersetzen und neu starten: Systemschrift, kein Absturz.
- [ ] Kaltstart mit Systemschrift und mit Google Sans je fünfmal messen (`am start -W`). Mehr als 50 ms Unterschied: Ursache suchen, bevor es weitergeht.
- [ ] Unterlagen im Projektordner nachführen: `clearlauncher-changelog.md`, `clearlauncher-funktionen.md`. Test-App Timo geben, Zuwachs der App-Größe nennen.

---

## Etappe 2: Looks

### Task 4: Was ein Look ändert

**Files:**
- Create: `model/Look.kt`
- Test: `model/LookTest.kt`

**Interfaces:**
- Consumes: `AppFont`, `OwnFont`
- Produces:
  - `@Serializable data class Look(val id: Long, val name: String, val appearance: Appearance, val picture: String? = null)`; `val Look.builtin: Boolean` (`id < 0`); `const val BEFORE_LOOK_ID = 0L`
  - `enum class BuiltinLook(@param:StringRes val label: Int, val appearance: Appearance)` mit `Standard`, `Frosted`, `Calm`, `Dark`, `Round`; `val BuiltinLook.look: Look` (`id = -(ordinal + 1)`, `name = ""`)
  - `fun Appearance.withLook(look: Look, isInstalled: (String) -> Boolean): Appearance`
  - `fun Appearance.shows(look: Look, isInstalled: (String) -> Boolean): Boolean`

- [ ] **Step 1: Failing tests**

```kotlin
private val all: (String) -> Boolean = { true }
private val none: (String) -> Boolean = { false }
private fun own(a: Appearance) = Look(1, "Mein", a)

@Test fun lookNeverMovesAnything() {
    val mine = Appearance(
        drawerSameAsHome = true, drawerKeyboard = true, drawerFromBottom = true, drawerScrollbar = true,
        drawer = DrawerStyle(columns = 6), folder = FolderStyle(columns = 6),
        dock = DockStyle(enabled = false, followGrid = false, places = 7),
    )
    for (look in BuiltinLook.entries.map { it.look } + own(Appearance(dock = DockStyle(places = 3)))) {
        val a = mine.withLook(look, all)
        assertEquals(listOf(false, false, 7), listOf(a.dock.enabled, a.dock.followGrid, a.dock.places))
        assertEquals(listOf(6, 6), listOf(a.drawer.columns, a.folder.columns))
        assertTrue(a.drawerSameAsHome && a.drawerKeyboard && a.drawerFromBottom && a.drawerScrollbar)
    }
}
@Test fun builtinLooksKeepTheIconPack() =
    assertEquals("com.pack", Appearance(iconPack = "com.pack").withLook(BuiltinLook.Dark.look, all).iconPack)
@Test fun ownLooksBringTheirIconPack() {
    val mine = Appearance(iconPack = "com.pack")
    assertNull(mine.withLook(own(Appearance()), all).iconPack)
    assertEquals("com.other", mine.withLook(own(Appearance(iconPack = "com.other")), all).iconPack)
    assertEquals("com.pack", mine.withLook(own(Appearance(iconPack = "com.other")), none).iconPack)
}
@Test fun ownFontFileSurvivesALookWithAnotherFont() {
    val font = OwnFont("a.ttf", "Meine")
    val a = Appearance(font = AppFont.Own, ownFont = font).withLook(BuiltinLook.Round.look, all)
    assertEquals(AppFont.Nunito, a.font); assertEquals(font, a.ownFont)
}
@Test fun exactlyTheAppliedLookIsMarked() {
    for (look in BuiltinLook.entries) {
        val a = Appearance().withLook(look.look, all)
        assertEquals(listOf(look), BuiltinLook.entries.filter { a.shows(it.look, all) })
    }
}
@Test fun aFreshInstallShowsStandard() = assertTrue(Appearance().shows(BuiltinLook.Standard.look, all))
@Test fun aMovedSliderEndsTheMark() =
    assertFalse(Appearance(drawerDim = 30).shows(BuiltinLook.Standard.look, all))
```

- [ ] **Step 2:** `.\gradlew.bat :app:testDebugUnitTest --tests "*LookTest"` → FAIL.
- [ ] **Step 3:** `withLook` ist `look.appearance.copy(...)` mit diesen Feldern von `this`: `drawerSameAsHome`, `drawerKeyboard`, `drawerFromBottom`, `drawerScrollbar`, `drawer.columns`, `folder.columns`, `dock.enabled`, `dock.followGrid`, `dock.places`, `dock.cornerRadius`, `dockLabels`, `dockLabel`; `ownFont` nur aus dem Look, wenn dessen `font == Own`; `cornerRadius = look.appearance.panelRadius()`; `iconPack` und `iconPackFallback` bei fertigen Looks von `this`, sonst aus dem Look, außer das Pack fehlt. `shows` vergleicht `withLook(...)` mit `copy(cornerRadius = panelRadius())`.
- [ ] **Step 4:** Werte der fertigen Looks (Ausgangspunkt, Abstimmung in Task 7):

```kotlin
Standard: Appearance()
Frosted:  Appearance(glass = GlassStyle(GlassKind.Frosted, 60, PanelColor.Light, 35), drawerDim = 15,
              dock = DockStyle(backgroundColor = PanelColor.Light, backgroundOpacity = 35), folder = FolderStyle(color = PanelColor.Light))
Calm:     Appearance(glass = GlassStyle(kind = GlassKind.Off), dock = DockStyle(background = false),
              folder = FolderStyle(opacity = 60), drawerBackground = DrawerBackground.Color)
Dark:     Appearance(glass = GlassStyle(GlassKind.Frosted, 40, PanelColor.Dark, 60), iconBackground = IconBackground.Black,
              dock = DockStyle(backgroundColor = PanelColor.Dark, backgroundOpacity = 60), folder = FolderStyle(color = PanelColor.Dark),
              drawerBackground = DrawerBackground.Color, drawerColor = DrawerColor.Dark)
Round:    Appearance(icons = GlobalIcons(shape = IconShape.Circle), iconShape = IconShape.Circle, font = AppFont.Nunito, cornerRadius = 32,
              drawer = Appearance().drawer.copy(iconShape = IconShape.Circle))
```

- [ ] **Step 5:** Namen: `look_standard` „Standard“/„Standard“, `look_frosted` „Frosted glass“/„Milchglas“, `look_calm` „Calm“/„Ruhig“, `look_dark` „Dark“/„Dunkel“, `look_round` „Round“/„Rund“, 17 Sprachen.
- [ ] **Step 6:** Tests → PASS. Commit `Update 5: Regeln für Looks`.

### Task 5: Looks speichern, übernehmen, „Vorher“

**Files:**
- Modify: `model/Look.kt`, `model/Layout.kt` (`Layout`), `model/LookFileUse.kt`
- Test: `model/LookStoreTest.kt`, `model/LookFileUseTest.kt`

**Interfaces:**
- Consumes: Task 3, Task 4
- Produces:
  - `Layout.looks: List<Look> = emptyList()`, `Layout.lookBefore: Look? = null`; `const val MAX_LOOKS = 20`, `const val MAX_LOOK_NAME = 30`
  - `fun Layout.saveLook(name: String, picture: String?): Layout?` (null bei leerem Namen oder 20 Looks), `fun Layout.overwriteLook(id: Long, picture: String?): Layout`, `fun Layout.renameLook(id: Long, name: String): Layout?`, `fun Layout.deleteLook(id: Long): Layout`
  - `fun Layout.applyLook(look: Look, replacedPicture: String?, isInstalled: (String) -> Boolean): Layout`
  - `fun Layout.fontHolders(newFile: String): List<Look>` – leer, wenn Platz ist, sonst die Looks, die die drei Plätze belegen

- [ ] **Step 1: Failing tests**

```kotlin
private val all: (String) -> Boolean = { true }
private val mine = Appearance(drawerDim = 33)
private fun Layout.apply(l: BuiltinLook, picture: String? = null) = applyLook(l.look, picture, all)

@Test fun tryingManyLooksKeepsTheOwnOne() {
    val l = Layout(appearance = mine).apply(BuiltinLook.Dark).apply(BuiltinLook.Round).apply(BuiltinLook.Calm)
    assertEquals(mine, l.lookBefore!!.appearance)
    assertTrue(l.applyLook(l.lookBefore!!, null, all).appearance.shows(l.lookBefore!!, all))
}
@Test fun nothingToRememberFromAKnownLook() =
    assertNull(Layout().apply(BuiltinLook.Dark).lookBefore)
@Test fun changedAgainIsRememberedAnew() {
    val l = Layout(appearance = mine).apply(BuiltinLook.Dark)
    val changed = l.appearance.copy(drawerDim = 77)
    assertEquals(changed, l.copy(appearance = changed).apply(BuiltinLook.Round).lookBefore!!.appearance)
}
@Test fun goingBackDoesNotLoseANewOwnLook() {
    val l = Layout(appearance = mine).apply(BuiltinLook.Dark)
    val changed = l.appearance.copy(drawerDim = 77)
    val back = l.copy(appearance = changed).let { it.applyLook(it.lookBefore!!, null, all) }
    assertEquals(33, back.appearance.drawerDim); assertEquals(changed, back.lookBefore!!.appearance)
}
@Test fun replacedPictureIsRememberedAndStays() {
    val l = Layout().apply(BuiltinLook.Dark, "a.jpg")
    assertEquals("a.jpg", l.lookBefore!!.picture)
    assertEquals("a.jpg", l.apply(BuiltinLook.Round).lookBefore!!.picture)
}
@Test fun savedLooksHaveLimits() {
    assertNull(Layout().saveLook("  ", null))
    assertEquals("x".repeat(30), Layout().saveLook("x".repeat(50), null)!!.looks.single().name)
    val full = (1..20).fold(Layout()) { l, i -> l.saveLook("$i", null)!! }
    assertEquals(20, full.looks.map { it.id }.distinct().size); assertNull(full.saveLook("21", null))
}
@Test fun savedLookDropsAnUnusedOwnFont() =
    assertNull(Layout(appearance = Appearance(ownFont = OwnFont("a.ttf", "A"))).saveLook("L", null)!!.looks.single().appearance.ownFont)
// LookFileUseTest
@Test fun sharedFontFileStays() {
    val two = Layout(appearance = own).saveLook("1", "p.jpg")!!.saveLook("2", null)!!.copy(appearance = Appearance())
    assertEquals(setOf("a.ttf", "p.jpg"), two.lookFiles())
    assertEquals(setOf("a.ttf"), two.deleteLook(two.looks.first().id).lookFiles())
}
@Test fun lookWithMissingFilesStaysUsable() {
    val look = Layout(appearance = own).saveLook("1", "p.jpg")!!.keepLookFiles { false }.looks.single()
    assertNull(look.picture); assertEquals(AppFont.System, look.appearance.font)
}
@Test fun threeOwnFontsAtMost() {
    fun Layout.with(f: String) = copy(appearance = own.copy(ownFont = OwnFont("$f.ttf", f))).saveLook(f, null)!!
    val two = Layout().with("a").with("b"); assertEquals(emptyList<Look>(), two.fontHolders("x.ttf"))
    val three = two.with("c"); assertEquals(listOf("a", "b", "c"), three.fontHolders("x.ttf").map { it.name })
    assertEquals(emptyList<Look>(), three.fontHolders("a.ttf"))
}
```

- [ ] **Step 2:** Tests → FAIL.
- [ ] **Step 3:** Umsetzen. Regel für „Vorher“ in `applyLook`: Das jetzige Aussehen gilt als bekannt, wenn es einen fertigen Look, einen eigenen oder `lookBefore` zeigt. Unbekannt: `Look(0, "", appearance, replacedPicture ?: lookBefore?.picture)`. Bekannt: `lookBefore` bleibt; mit `replacedPicture` bekommt es dieses Bild, und gibt es noch keins, entsteht `Look(0, "", appearance, replacedPicture)`. `fontHolders` zählt `looks` und `lookBefore`, nicht das jetzige Aussehen; `lookBefore` erscheint in der Liste mit leerem Namen.
- [ ] **Step 4:** In Task 3s Dateiauswahl `fontHolders` prüfen; bei Treffern Dialog `font_slots_full` „Three own fonts are already used by these looks: %1$s. Delete one of them first.“/„Drei eigene Schriften stecken schon in diesen Looks: %1$s. Lösche zuerst einen davon.“ („Vorher“ für den leeren Namen).
- [ ] **Step 5:** Tests → PASS. Commit `Update 5: Looks speichern und zurückholen`.

### Task 6: Hintergrundbild und Sicherung

**Files:**
- Create: `data/LookPictures.kt`
- Modify: `ClearLauncherApp.kt`, `model/Backup.kt`, `data/BackupManager.kt`, `settings/SettingsActivity.kt` (`BackupSettings`), `res/values*/strings.xml`
- Test: `model/BackupTest.kt`, `data/LookPicturesTest.kt`

**Interfaces:**
- Consumes: `LookFiles`, `WallpaperCopy.current/set/status`, `applyLook`
- Produces:
  - `class LookPictures(context: Context, private val files: LookFiles)`: `suspend fun saveCurrent(): String?` (Kopie des jetzigen Bildes, JPEG Qualität 85; null ohne Kopie), `suspend fun set(name: String): Boolean` (nur `FLAG_SYSTEM`), `fun canBringBack(): Boolean`
  - `fun needsSaving(currentId: Int, lookWallpaperId: Int): Boolean`
  - `suspend fun LauncherModel.applyLook(look: Look, withPicture: Boolean): Boolean` (false: das Bild ließ sich nicht setzen, der Look gilt trotzdem)
  - `fun encodeBackupTo(backup: Backup, out: OutputStream)`, `fun decodeBackupFrom(input: InputStream): Backup?`

- [ ] **Step 1: Failing tests**

```kotlin
// LookPicturesTest: ein Bild, das selbst aus einem Look kam, wird nicht als „Vorher“ gemerkt
@Test fun onlyForeignPicturesAreSaved() { assertTrue(needsSaving(7, 0)); assertTrue(needsSaving(7, 6)); assertFalse(needsSaving(7, 7)) }
// BackupTest
@Test fun looksRoundTripThroughStreams() {
    val layout = Layout(appearance = Appearance(drawerDim = 33)).saveLook("Mein", "a".repeat(32) + ".jpg")!!
    val out = ByteArrayOutputStream()
    encodeBackupTo(Backup(createdAt = 1, mainUserSerial = 0, layout = layout, lookFiles = mapOf("a".repeat(32) + ".jpg" to "AQI=")), out)
    val read = decodeBackupFrom(out.toByteArray().inputStream())!!
    assertEquals(layout.looks, read.layout.looks); assertEquals(1, read.lookFiles.size); assertEquals(3, read.version)
}
@Test fun brokenStreamGivesNull() = assertNull(decodeBackupFrom("{".byteInputStream()))
```

- [ ] **Step 2:** Tests → FAIL.
- [ ] **Step 3:** `encodeToStream`/`decodeFromStream` aus kotlinx.serialization verwenden (`@OptIn(ExperimentalSerializationApi::class)`), `BackupManager` darauf umstellen, damit der ganze Text nicht zusätzlich im Speicher liegt. Die Textfunktionen bleiben für die Tests.
- [ ] **Step 4:** Ablauf `LauncherModel.applyLook` mit Bild: `saveCurrent()`, falls `needsSaving`; dann `set`; die neue Nummer aus `WallpaperCopy.status` als `look_wallpaper_id` in `SharedPreferences("looks")`; dann `store.update { it.applyLook(...) }`; zuletzt `files.done(...)`. Schlägt `set` fehl, `replacedPicture = null` und `false` zurück. Ohne Bild nur `store.update`.
- [ ] **Step 5:** Wiederherstellen: `lookFiles` aller Looks und von „Vorher“ zurückschreiben, danach `keepLookFiles`. Das Hintergrundbild bleibt unverändert.
- [ ] **Step 6:** Hinweis unter „Sichern“: `backup_look_files` „The backup includes your own fonts and the wallpapers of your looks.“/„Die Sicherung enthält deine eigenen Schriften und die Hintergrundbilder deiner Looks.“, nur wenn `layout.lookFiles()` nicht leer ist.
- [ ] **Step 7:** Tests → PASS. Commit `Update 5: Looks mit Hintergrundbild und in der Sicherung`.

### Task 7: Seite „Looks“

**Files:**
- Create: `settings/LookSettings.kt`
- Modify: `settings/SettingsActivity.kt` (`Screen`, `back`, `MainSettings`), `settings/SettingSearch.kt`, `ui/Symbols.kt`, `model/Look.kt` (Feinabstimmung), `res/values*/strings.xml`
- Test: `settings/SettingSearchTest.kt`

**Interfaces:**
- Consumes: `PreviewCard` (Task 3), Tasks 4–6
- Produces: `Screen.Looks`, `SettingId.Looks` (page), `SettingId.LookSave`

- [ ] **Step 1: Failing test** in `SettingSearchTest`: Suche nach „look“ und „design“ findet `SettingId.Looks`, nach „speichern“ auch `LookSave`; `everySettingHasSearchWords` deckt die neuen Einträge ab.
- [ ] **Step 2:** Test → FAIL.
- [ ] **Step 3:** Seite bauen: `PreviewCard` mit `HomePreview(layout.copy(appearance = layout.appearance.withLook(chosen, isInstalled)))`. Darunter waagerechte Reihen: „Vorher“ (nur wenn vorhanden) und fertige Looks, dann „Eigene Looks“. Kachel nach dem Muster von `ShapePicker`: Farbe der Fläche, ein Icon in der Form des Looks, „Aa“ in seiner Schrift, Name, kleines Bild falls gespeichert. Der geltende Look hat ein Häkchen, der ausgewählte einen Rahmen. TalkBack liest Name und „Aktiv“.
- [ ] **Step 4:** Knopf „Übernehmen“ unter der Vorschau, grau, solange der ausgewählte Look schon gilt (bei Looks mit Bild immer möglich). Mit Bild: Dialog mit Schalter, aus. Ohne `canBringBack()` erscheint bei eingeschaltetem Schalter der Satz `look_picture_lost`. Gibt `applyLook` `false` zurück: Toast `look_picture_failed`.
- [ ] **Step 5:** „Aktuelles Aussehen speichern“: Dialog mit Namensfeld und Schalter für das Bild (nur mit Kopie). Menü je eigenem Look per langem Druck und über einen sichtbaren Punkte-Knopf: Umbenennen, Überschreiben, Löschen; die letzten beiden mit Rückfrage. Überschreiben behält ein gespeichertes Bild nur, wenn es erneut gewählt wird.
- [ ] **Step 6:** `NavigationRow` „Looks“ über „Schriftart“, Zusammenfassung ist der Name des geltenden Looks, sonst `look_custom`. `back()`, Symbol, Farbe (Purple) und `place` ergänzen.
- [ ] **Step 7:** Texte: `looks` „Looks“/„Looks“, `looks_own` „Your looks“/„Eigene Looks“, `look_before` „Before“/„Vorher“, `look_custom` „Customised“/„Selbst eingestellt“, `look_active` „Active“/„Aktiv“, `look_save` „Save current appearance“/„Aktuelles Aussehen speichern“, `look_name` „Name“/„Name“, `look_save_picture` „Save the wallpaper too“/„Hintergrundbild mitspeichern“, `look_apply_picture` „Change the wallpaper too“/„Auch das Hintergrundbild ändern“, `look_apply_title` „Apply “%1$s”?“/„„%1$s“ übernehmen?“, `look_picture_lost` „clearlauncher has no copy of your current wallpaper and cannot bring it back.“/„Von deinem jetzigen Hintergrundbild hat clearlauncher keine Kopie und kann es nicht zurückholen.“, `look_picture_failed` „The wallpaper could not be changed.“/„Das Hintergrundbild ließ sich nicht ändern.“, `look_overwrite` „Overwrite with current appearance“/„Mit jetzigem Aussehen überschreiben“, `look_delete` „Delete look“/„Look löschen“, `look_delete_text` „“%1$s” is deleted for good. Your current appearance stays.“/„„%1$s“ wird endgültig gelöscht. Dein jetziges Aussehen bleibt.“, `look_full` „You can save up to 20 looks.“/„Du kannst bis zu 20 Looks speichern.“, `search_looks`, `search_look_save`. Den Text von „Aussehen zurücksetzen“ um die Schrift ergänzen.
- [ ] **Step 8:** Ganzer Testlauf → PASS.
- [ ] **Step 9:** Im Emulator alle fünf fertigen Looks auf einem hellen, einem dunklen und einem bunten Hintergrundbild ansehen, je Homescreen, Ordner, Drawer. Werte aus Task 4 anpassen, bis Texte überall lesbar und die Looks klar verschieden sind; Screenshots für Timo.
- [ ] **Step 10:** Commit `Update 5: Seite „Looks“`.

### Etappe 2 prüfen und abschließen

- [ ] Im Emulator: Selbst gebautes Aussehen, drei Looks durchprobieren, „Vorher“. Look mit Bild übernehmen und zurückholen. Raster 4 × 8 und 6 × 5: kein Symbol und kein Widget bewegt sich. Drehen, Dunkelmodus und Sperre mitten im Dialog. Gesperrte Einstellungen: nichts änderbar.
- [ ] Große Sicherung: drei Schriften mit je knapp 10 MB, 20 Looks mit Bild. Sichern, Aussehen ändern, wiederherstellen; `adb -s emulator-5582 logcat` ohne `OutOfMemoryError`. Schlägt das fehl, Grenzen senken und Timo fragen, nicht still weglassen.
- [ ] Update von 0.9.0: Test-App vom Stand `main`, Homescreen einrichten, Update-5-Stand darüber installieren. Vorher und nachher Screenshot: kein Unterschied.
- [ ] Arabisch, 200 % Schrift, TalkBack auf beiden neuen Seiten.
- [ ] Ganzer Testlauf, `:app:lintPlay` ohne neue Fehler gegenüber den fünf bekannten, Code-Prüfung mit `superpowers:requesting-code-review`.
- [ ] Datenschutztext um Schriften und Hintergrundbilder in der Sicherungsdatei ergänzen, gültig für alte und neue Version. Online geht er mit dem nächsten Website-Upload.
- [ ] Projektordner nachführen: `clearlauncher-changelog.md`, `clearlauncher-funktionen.md`, `clearlauncher-entscheidungen.md`. Test-App Timo geben; nach `main` erst nach Timos OK.
