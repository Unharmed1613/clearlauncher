# Update 2 „Homescreen“ Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Randabstand mit Rasterlinien, Menüs per langem Druck in Drawer und Agenda, „Apps hinzufügen“, Homescreen-Sperre und Einstellungen-Sperre.

**Architecture:** Neue Werte des Aussehens (Ränder) liegen in `Appearance` und reisen damit durch Sicherung und Zurücksetzen. Die Sperren liegen getrennt vom `Layout` in `SharedPreferences("locks")` hinter einer Klasse `Locks` im `LauncherModel`. Die Homescreen-Sperre wirkt über eine zentrale Pforte `HomeEdits`, über die jede vom Homescreen ausgelöste Änderung geht, plus abgefangene Einstiege. Die Einstellungen-Sperre wirkt über ein `CompositionLocal` und einen Modifier, den jedes ändernde Bedienelement trägt.

**Tech Stack:** Kotlin, Jetpack Compose, kotlinx.serialization, JUnit 4 (JVM-Tests unter `app/src/test`).

**Spec:** `docs/superpowers/specs/2026-12-16-update-2-homescreen-design.md`

## Global Constraints

- Worktree `C:\Users\localuser\code\clearlauncher-update-2`, Branch `update-2`. Im Code-Ordner `C:\Users\localuser\code\clearlauncher` nie Branch wechseln.
- Fertig heißt: Tests grün, mit `installPlayTest` aufs Handy (vorher `adb shell dumpsys package eu.clearlauncher.app.playtest | grep lastUpdateTime` prüfen, ob gerade ein fremder Testbuild drauf ist). Nach `main` erst nach Timos Freigabe; kein Release.
- Gradle nur über PowerShell: `.\gradlew.bat :app:testDebugUnitTest --tests "<Klasse>"`.
- Nach dem Update sieht der Homescreen unverändert aus: jeder neue Wert hat ab Werk den heutigen Wert.
- Randabstand: 0 bis 48 dp, Schritt 4 dp, je Bereich waagerecht und senkrecht.
- Ab Werk: Homescreen waagerecht 8, senkrecht 8 (heute `padding(top = 8.dp)` über dem Raster); Dock waagerecht 8, senkrecht 4; Drawer waagerecht 8, senkrecht 0.
- Neue Texte in allen 15 Sprachen (`values`, `values-de`, `values-ar`, `values-b+zh+Hans`, `values-b+zh+Hant`, `values-es`, `values-fr`, `values-hi`, `values-in`, `values-it`, `values-nl`, `values-pl`, `values-pt`, `values-ru`, `values-uk`). Englisch ist Standard.
- Regex auf Android: `}` maskieren (Android strenger als JVM).
- Sperren nie in der Sicherung; „Aussehen zurücksetzen“ und „Apps zurücksetzen“ ändern sie nicht.
- „Versteckt“ und „Apps verstecken“ verhalten sich ohne Displaysperre wie heute (kein Zugang).
- Changelog und Funktionsliste im Drive-Ordner (`clearlauncher-changelog.md`, `clearlauncher-funktionen.md`) nachführen.

## Review Focus

1. Homescreen gesperrt, Nutzer zieht eine nicht angeheftete App aus dem Drawer: kein Ziehen beginnt, Drawer bleibt offen (Test in Task 4).
2. Homescreen gesperrt, eine App wird deinstalliert: Icon verschwindet trotzdem (Task 4, `removePackage` geht nicht über `HomeEdits`).
3. Einstellungen gesperrt, Nutzer wählt Hintergrund festlegen → Android-Auswahl → zurück: Ergebnis wird übernommen, Einstellungen bleiben entsperrt; Home-Taste und zurück: gesperrt (Task 6, `SettingsRelock`-Test).
4. „Apps hinzufügen“ mit mehr Apps als freien Plätzen auf allen Seiten: neue Seiten entstehen, Reihenfolge der Liste bleibt, ein „Rückgängig“ nimmt alle zurück (Task 3).
5. Alte Sicherung ohne Randwerte wird eingelesen: heutige Werte, nichts verschiebt sich (Task 1).

---

### Task 1: Randabstand im Modell, in Homescreen, Dock und Drawer

**Files:**
- Modify: `app/src/main/java/eu/clearlauncher/app/model/Appearance.kt`
- Modify: `app/src/main/java/eu/clearlauncher/app/ui/LauncherScreen.kt:228,238`, `ui/Dock.kt:44,53`, `ui/AppDrawer.kt:290`, `ui/Preview.kt:196,202,289,478`
- Test: `app/src/test/java/eu/clearlauncher/app/model/MarginsTest.kt`

**Interfaces:**
- Produces: `@Serializable data class Margins(val horizontal: Int, val vertical: Int)`; in `Appearance`: `val homeMargins: Margins = DEFAULT_HOME_MARGINS`, `val dockMargins: Margins = DEFAULT_DOCK_MARGINS`, `val drawerMargins: Margins = DEFAULT_DRAWER_MARGINS`; Konstanten `DEFAULT_HOME_MARGINS = Margins(8, 8)`, `DEFAULT_DOCK_MARGINS = Margins(8, 4)`, `DEFAULT_DRAWER_MARGINS = Margins(8, 0)`, `MARGIN_MIN = 0`, `MARGIN_MAX = 48`, `MARGIN_STEP = 4`; `fun Margins.coerced(): Margins` (auf 0..48 begrenzt).
- Bedeutung senkrecht: Homescreen = Abstand über dem Raster (ersetzt `padding(top = 8.dp)`); Dock = innerer senkrechter Abstand des Dock-Hintergrunds (ersetzt `padding(vertical = 4.dp)`); Drawer = oberer und unterer `contentPadding` der Liste.

- [ ] **Step 1: Failing tests** in `MarginsTest`:
  - `defaultsKeepTodaysLook`: `Appearance()` hat `homeMargins == Margins(8, 8)`, `dockMargins == Margins(8, 4)`, `drawerMargins == Margins(8, 0)`.
  - `oldBackupWithoutMarginsReadsDefaults`: JSON einer `Layout` ohne die drei Felder (aus `Json.encodeToString(Layout())` die Felder entfernen) mit `Json { ignoreUnknownKeys = true }` lesen → Standardwerte.
  - `coercedStaysInRange`: `Margins(-4, 60).coerced() == Margins(0, 48)`.
  - `resetAppearanceRestoresMargins`: `Layout(appearance = Appearance(homeMargins = Margins(40, 0))).resetAppearance().appearance.homeMargins == DEFAULT_HOME_MARGINS`; ebenso `resetHomeLook`, `resetDockLook`, `resetDrawerLook` für ihren Bereich.
- [ ] **Step 2:** `.\gradlew.bat :app:testDebugUnitTest --tests "eu.clearlauncher.app.model.MarginsTest"` → FAIL (Margins unbekannt).
- [ ] **Step 3:** Modell und Reset-Funktionen ergänzen; die genannten festen `dp`-Werte in UI und Vorschau durch die Werte ersetzen.
- [ ] **Step 4:** Test → PASS; ganze Suite `.\gradlew.bat :app:testDebugUnitTest` → PASS.
- [ ] **Step 5:** Commit `Randabstand: Modell und Anzeige`.

### Task 2: Regler für den Randabstand und Rasterlinien

**Files:**
- Modify: `app/src/main/java/eu/clearlauncher/app/settings/SettingsActivity.kt` (Reiter Home, Dock, Apps), `settings/SettingSearch.kt`, `ui/Preview.kt`
- Modify: `res/values*/strings.xml`
- Test: `app/src/test/java/eu/clearlauncher/app/settings/SettingSearchTest.kt`, `app/src/test/java/eu/clearlauncher/app/ui/GridHintTest.kt`

**Interfaces:**
- Consumes: `Margins`, `MARGIN_*` aus Task 1.
- Produces: `SettingId.HomeMarginH`, `HomeMarginV`, `DockMarginH`, `DockMarginV`, `DrawerMarginH`, `DrawerMarginV`; Strings `margin_horizontal` („Side margin“ / „Rand seitlich“), `margin_vertical` („Top and bottom margin“ / „Rand oben und unten“), `search_margin` (Suchwörter u. a. „margin, padding, edge, spacing“ / „Rand, Abstand, Padding, Margin“).
- Produces: `class GridHint(private val holdMillis: Long = 1500)` mit `fun touched(now: Long)`, `fun visible(now: Long): Boolean`; `HomePreview(..., gridLines: Boolean = false)`, `DrawerPreview(..., gridLines: Boolean = false)`; Dock-Vorschau (`HomePreview(bottom = true)`) zeichnet Linien über den Dock-Plätzen, wenn `gridLines`.

- [ ] **Step 1: Failing tests**:
  - `GridHintTest.visibleWhileTouchedAndForHoldAfter`: nach `touched(1000)` ist `visible(2400) == true`, `visible(2600) == false`; ohne `touched` false.
  - `SettingSearchTest.findsMarginInEnglishAndGerman`: Suche „padding“ und (deutsche Wortliste) „Rand“ liefern `HomeMarginH`.
- [ ] **Step 2:** Tests → FAIL.
- [ ] **Step 3:** Sechs `ValueSlider` (Einheit dp, `MARGIN_MIN..MARGIN_MAX`, Schritt `MARGIN_STEP`, Radiergummi zum Standard) in die drei Reiter; jede Änderung an Spalten, Zeilen, Dock-Plätzen oder Rand ruft `gridHint.touched(now)`; die Vorschau zeigt `gridLines = gridHint.visible(now)` (mit `LaunchedEffect` nach Ablauf neu zeichnen). Das heutige dauerhafte `if (!showBottom) GridLines(...)` entfällt. Neue Texte in allen Sprachen.
- [ ] **Step 4:** Tests → PASS.
- [ ] **Step 5:** Commit `Randabstand: Regler und Rasterlinien`.

### Task 3: „Apps hinzufügen“

**Files:**
- Modify: `app/src/main/java/eu/clearlauncher/app/model/LayoutOps.kt`, `model/Undo.kt`, `ui/ItemMenu.kt` (`MenuKind.Home`), `ui/LauncherState.kt`, `ui/UndoBar.kt`, `ui/LauncherScreen.kt`
- Create: `app/src/main/java/eu/clearlauncher/app/ui/AddAppsSheet.kt`
- Test: `app/src/test/java/eu/clearlauncher/app/model/AddAppsTest.kt`, `UndoTest.kt`

**Interfaces:**
- Consumes: `Layout.addAppToHome(app, preferredPage)` (vorhanden).
- Produces: `fun Layout.addAppsToHome(apps: List<AppKey>, preferredPage: Int): Layout` (faltet `addAppToHome` in Listenreihenfolge); `UndoKind.Added`; `LauncherUiState.addAppsOpen: Boolean`, `LauncherUiState.addAppsPage: Int`; Strings `add_apps` („Add apps“ / „Apps hinzufügen“), `add_apps_confirm` (Plural: „Add %d“ / „%d hinzufügen“), `apps_added` (Plural für die Rückgängig-Pille: „%d apps added“ / „%d Apps hinzugefügt“).

- [ ] **Step 1: Failing tests** in `AddAppsTest`:
  - `keepsListOrderOnFreeCells`: Layout 2×2, ein Feld belegt, `addAppsToHome([a, b, c], 0)` → a, b, c in Reihenfolge auf den drei freien Feldern.
  - `overflowCreatesPages`: 2×2 mit 1 Seite, 6 Apps → `pageCount == 2`, alle 6 platziert.
  - `startsOnPreferredPage`: 2 Seiten, `preferredPage = 1` → erste App auf Seite 1.
  - `UndoTest.addedTakesAllBack`: `updateUndoable(UndoKind.Added, ...) { it.addAppsToHome(...) }` und `undo()` → Layout wie vorher.
- [ ] **Step 2:** Tests → FAIL.
- [ ] **Step 3:** `addAppsToHome` und `UndoKind.Added`; Menüeintrag „Apps hinzufügen“ im Homescreen-Menü unter „Widgets“; `AddAppsSheet` als Bottom-Sheet wie die Widget-Auswahl (Suchfeld oben, Tastatur erst beim Antippen, Liste der Drawer-Apps ohne versteckte, Haken je Zeile, Knopf `add_apps_confirm` mit Anzahl, deaktiviert bei 0); Bestätigen ruft über `HomeEdits` (Task 4; bis dahin `store.updateUndoable`) `UndoKind.Added` und springt zur Seite der ersten neuen App.
- [ ] **Step 4:** Tests → PASS.
- [ ] **Step 5:** Commit `Apps hinzufügen`.

### Task 4: Homescreen-Sperre

**Files:**
- Create: `app/src/main/java/eu/clearlauncher/app/data/Locks.kt`, `app/src/main/java/eu/clearlauncher/app/ui/HomeEdits.kt`
- Modify: `ClearLauncherApp.kt` (`LauncherModel.locks`), `DeviceAuth.kt`, `ui/LauncherState.kt` (`DragController`), `ui/LauncherScreen.kt`, `ui/ItemMenu.kt`, `ui/Widgets.kt`, `ui/BuiltinWidget.kt`, `ui/FolderOverlay.kt`, `ui/AppEditSheet.kt`, `ui/WeatherSettingsSheet.kt`, `MainActivity.kt`, `settings/SettingsActivity.kt` (Bereich „Sperren“, Schalter Homescreen)
- Test: `app/src/test/java/eu/clearlauncher/app/ui/HomeEditsTest.kt`

**Interfaces:**
- Produces: `class Locks(context: Context)` mit `val homeLocked: StateFlow<Boolean>`, `fun setHomeLocked(on: Boolean)`, `val settingsLocked: StateFlow<Boolean>`, `fun setSettingsLocked(on: Boolean)` (Prefs `"locks"`, Schlüssel `home`, `settings`, Standard false).
- Produces: `class HomeEdits(private val locked: () -> Boolean, private val update: ((Layout) -> Layout?) -> Boolean, private val updateUndoable: (UndoKind, String?, Int?, (Layout) -> Layout?) -> Boolean)` mit `fun edit(transform: (Layout) -> Layout?): Boolean` und `fun editUndoable(kind: UndoKind, name: String?, page: Int? = null, transform: (Layout) -> Layout?): Boolean`; beide geben bei Sperre `false` zurück und ändern nichts. `LauncherModel.homeEdits`.
- Produces: `fun canStartDrag(source: DragSource, homeLocked: Boolean, pinnedReorder: Boolean): Boolean` (top-level in `HomeEdits.kt`): gesperrt nur `true` für `DragSource.Drawer` mit `pinnedReorder`.
- Produces: `DeviceAuth.unlock(activity: Activity, title: String, confirmText: String, onSuccess: () -> Unit)`: mit Displaysperre wie `authenticate`; ohne ein `AlertDialog` mit `confirmText` (enthält den Hinweis, dass eine Displaysperre mehr Schutz bringt), „Entsperren“/„Abbrechen“. `authenticate` bleibt unverändert. `LauncherActions.unlock(title: String, confirmText: String, onSuccess: () -> Unit)`.
- Strings: `lock_home` („Lock home screen“ / „Homescreen sperren“), `unlock` („Unlock“ / „Entsperren“), `unlock_home_confirm`, `locks` (Abschnitt „Locks“ / „Sperren“), `lock_home_summary`, `locks_hint` („Each lock protects its own area. Turn on both to protect everything.“ / sinngemäß), `search_locks`; `SettingId.LockHome`.

- [ ] **Step 1: Failing tests** in `HomeEditsTest` (mit Fake-Lambdas, die mitzählen):
  - `lockedEditChangesNothing`: `locked = { true }` → `edit {...}` gibt false, `update` nie aufgerufen; ebenso `editUndoable`.
  - `unlockedEditPassesThrough`.
  - `dragRules`: `canStartDrag(Home(1), true, false) == false`, `canStartDrag(Drawer(a), true, true) == true`, `canStartDrag(Drawer(a), true, false) == false`, ungesperrt immer true.
- [ ] **Step 2:** Tests → FAIL.
- [ ] **Step 3:** Umsetzen:
  - Alle Homescreen-Schreibzugriffe über `model.homeEdits`: `DragController.end` und `addToHome`, Menü-Aktionen in `ItemMenu` (Entfernen, Seite hinzufügen/entfernen, Ordner umbenennen, Widget-Einstellungen, Glas/Wecker-Schalter), `LauncherScreen` (Seite entfernen nach Rückfrage), `FolderOverlay.renameFolder`, `AppEditSheet`, `WeatherSettingsSheet`, Widget hinzufügen in `MainActivity`, `AddAppsSheet` (Task 3). Ausdrücklich **nicht** über `homeEdits`: `store.removePackage`, `firstStart`, Drawer-Aktionen (Anheften, Ausblenden, Verstecken, Sortieren), alles aus `SettingsActivity`.
  - `DragController.start` bricht ab, wenn `!canStartDrag(...)`; `move` beendet bei Sperre das Ziehen, sobald eine angeheftete App den angehefteten Bereich verlässt (`cancel()`).
  - Gesperrt: `resizingWidgetId` wird nicht gesetzt; Menüs zeigen nur, was die Spec nennt (App: Name, App-Info, Shortcuts, „Entsperren“; freie Stelle: „Entsperren“, „Einstellungen“; Ordner und Widgets: „Entsperren“). Das Menü der freien Stelle bekommt ungesperrt „Homescreen sperren“.
  - Tipp auf ein Wetter-Widget ohne Ort öffnet weiter dessen Einstellungen (Einrichtung, keine Änderung am Layout).
  - Schalter im neuen Bereich „Sperren“ der Hauptseite der Einstellungen (über „Sichern & Wiederherstellen“) mit `locks_hint`; Ausschalten fragt per `DeviceAuth.unlock`.
- [ ] **Step 4:** Tests → PASS; ganze Suite → PASS.
- [ ] **Step 5:** Am Handy (Test-App): alle Wege bei Sperre durchprobieren (Ziehen auf Homescreen/Dock/Ordner, Entfernen-Zone, Menü-Entfernen, Widget-Größe, Seite hinzufügen/entfernen, Ordner umbenennen, „Zum Startbildschirm“, Drawer-Ziehen, App bearbeiten); App deinstallieren → Icon weg; „Verstecken“ im Drawer → Icon weg; Entsperren mit Displaysperre.
- [ ] **Step 6:** Commit `Homescreen sperren`.

### Task 5: Menüs beim langen Druck in Drawer und Agenda

**Files:**
- Modify: `app/src/main/java/eu/clearlauncher/app/ui/LauncherState.kt` (`MenuKind`), `ui/ItemMenu.kt`, `ui/AppDrawer.kt`, `ui/AgendaPage.kt`, `settings/SettingsActivity.kt` (Start-Ziel per Intent-Extra)
- Test: keiner automatisch (nur UI); am Handy prüfen.

**Interfaces:**
- Produces: `MenuKind.Drawer`, `MenuKind.Agenda` (data objects); Intent-Extra für `SettingsActivity`, das eine `SettingId` öffnet (vorhandenen Mechanismus der Einstellungssuche nutzen: Seite, Reiter, Zeile aufleuchten).
- Strings: `sort` (falls nicht vorhanden), `hidden_apps` („Hidden apps“ / „Ausgeblendete Apps“), `drawer_settings` („App drawer settings“ / „Einstellungen für Alle Apps“), `agenda_add_event` (falls nicht vorhanden), `agenda_choose_calendars` („Choose calendars“ / „Kalender auswählen“), `agenda_settings`.

- [ ] **Step 1:** Langer Druck auf freie Fläche im Drawer (unter der letzten App und auf Lücken der Liste, nicht auf Apps, Kopf oder Suchfeld) öffnet `MenuKind.Drawer`: „Sortieren“ (öffnet das vorhandene Sortiermenü), „Ausgeblendete Apps“ (Screen der Liste „Apps ausblenden“), „Einstellungen für Alle Apps“ (Darstellung, Reiter Apps).
- [ ] **Step 2:** Langer Druck auf freie Fläche der Agenda-Seite öffnet `MenuKind.Agenda`: „Termin hinzufügen“ (wie Plus-Knopf), „Kalender auswählen“ (Agenda-Einstellungen bei der Kalenderliste), „Agenda-Einstellungen“.
- [ ] **Step 3:** `.\gradlew.bat :app:testDebugUnitTest` → PASS (nichts kaputt).
- [ ] **Step 4:** Am Handy: beide Menüs, Deutsch und Arabisch (Sprechblase spiegelt sich).
- [ ] **Step 5:** Commit `Menüs im Drawer und in der Agenda`.

### Task 6: Einstellungen-Sperre

**Files:**
- Create: `app/src/main/java/eu/clearlauncher/app/settings/SettingsLock.kt`
- Modify: `settings/SettingsActivity.kt`, `settings/ValueSlider.kt`, `settings/LabelSettings.kt`, `settings/AgendaSettings.kt`, `settings/IconPackSettings.kt`, `settings/WallpaperSettings.kt`, `res/values*/strings.xml`
- Test: `app/src/test/java/eu/clearlauncher/app/settings/SettingsRelockTest.kt`

**Interfaces:**
- Consumes: `Locks.settingsLocked`, `DeviceAuth.unlock` (Task 4).
- Produces: `class SettingsLockState(val locked: Boolean, val requestUnlock: () -> Unit)`; `val LocalSettingsLock = staticCompositionLocalOf { SettingsLockState(false) {} }`; `fun Modifier.lockable(): Modifier` (liest `LocalSettingsLock`; gesperrt: Alpha 0,38, fängt jeden Tipp/Ziehen im Initial-Pass ab und ruft `requestUnlock`, Semantik `disabled()` und `stateDescription = "gesperrt"`/„locked“ aus String `locked`).
- Produces: `class SettingsRelock` mit `fun externalStarted()`, `fun onStop(): Boolean` (true = wieder sperren; false, wenn seit dem letzten `onResume` ein externer Bildschirm gestartet wurde), `fun onResume()` (setzt den Merker zurück).
- Strings: `settings_locked_banner` („Settings locked“ / „Einstellungen gesperrt“), `lock_settings` („Lock settings“ / „Einstellungen sperren“), `lock_settings_summary`, `unlock_settings_confirm`, `locked`; `SettingId.LockSettings`.

- [ ] **Step 1: Failing tests** in `SettingsRelockTest`:
  - `leavingOnOwnRelocks`: `onResume(); onStop() == true`.
  - `externalScreenKeepsUnlocked`: `onResume(); externalStarted(); onStop() == false`.
  - `flagClearsOnReturn`: nach `externalStarted(); onStop(); onResume()` ist das nächste `onStop() == true`.
- [ ] **Step 2:** Tests → FAIL.
- [ ] **Step 3:** Umsetzen:
  - `SettingsActivity` hält `unlocked` (Compose-State, Start false) und stellt `LocalSettingsLock` bereit: `locked = locks.settingsLocked && !unlocked`.
  - Streifen „Einstellungen gesperrt · Entsperren“ oben auf jeder Seite, solange gesperrt.
  - `Modifier.lockable()` an jedes Element, das etwas ändert. Vollständigkeit so sicherstellen: alle Aufrufe von `model.store.update`, `updateAppearance`, `updateDockPlaces`, `model.backup`, `lockAgenda.setOn`, Kalender- und Tasks-Auswahl, Hintergrund festlegen, Icon-Pack wählen in `settings/*.kt` suchen und das auslösende Element markieren. `ValueSlider` (samt Plus/Minus und Radiergummi), `SwitchRow`, `StepperRow`, `LabelSwitchRow`, `LabelDetails`, `ColorSwitchRow`, `ActionRow`, `PackRow`, `FolderPreviewPicker`, `ShapePicker`, `AppSwitchList` und alle Auswahl-Chips/-Kacheln tragen ihn. Navigation, Suche, Reiter, Kategorien und Vollbild von Fotos bleiben frei.
  - Sicherung im Code: `updateAppearance` und die übrigen Schreib-Helfer in `SettingsActivity` tun gesperrt nichts.
  - `SettingsRelock`: `externalStarted()` vor jedem `startActivity`/`launch` in den Einstellungen (Hintergrund, andere Hintergründe, Sicherung anlegen/öffnen, Kalender-Recht, Google-Anmeldung, Icon-Pack im Play Store, Home-Einstellungen, Links). In `onStop` bei `true` → `unlocked = false`. Das Entsperren selbst (BiometricPrompt) löst kein `onStop` aus; trotzdem `externalStarted()` davor rufen.
  - Schalter „Einstellungen sperren“ im Bereich „Sperren“: Einschalten sofort (setzt `unlocked = false`), Ausschalten nur entsperrt.
- [ ] **Step 4:** Tests → PASS; ganze Suite → PASS.
- [ ] **Step 5:** Am Handy: gesperrt alle Seiten durchgehen (jeder Regler grau, Tipp fragt nach Entsperren, Wert ändert sich erst beim nächsten Tipp); Suche geht; TalkBack sagt „gesperrt“; Hintergrund festlegen bei entsperrten Einstellungen → zurück noch entsperrt; Home-Taste → zurück gesperrt; ohne Displaysperre Rückfrage.
- [ ] **Step 6:** Commit `Einstellungen sperren`.

### Task 7: Sicherung, Abschluss und Dokumente

**Files:**
- Test: `app/src/test/java/eu/clearlauncher/app/model/BackupTest.kt`
- Modify: Drive `clearlauncher-changelog.md`, `clearlauncher-funktionen.md`

- [ ] **Step 1: Failing test** `BackupTest.backupHasMarginsButNoLocks`: kodierte Sicherung enthält `homeMargins`, aber keinen Schlüssel `home`/`settings` der Sperren (Sperren liegen nicht im `Layout`; Test sichert ab, dass das so bleibt, z. B. JSON enthält nicht „Locked“).
- [ ] **Step 2:** Test → PASS bzw. Anpassung, falls nötig.
- [ ] **Step 3:** Ganze Suite, `.\gradlew.bat :app:assemblePlayTest`, dann `installPlayTest` (fremden Testbuild vorher prüfen; Testvariante ansagen; danach Home-Rolle prüfen).
- [ ] **Step 4:** Changelog (Abschnitt „Nächste Version“, Update 2) und Funktionsliste nachführen, mit „Noch auf dem Handy zu prüfen“.
- [ ] **Step 5:** Commit `Update 2: Abschluss`.
