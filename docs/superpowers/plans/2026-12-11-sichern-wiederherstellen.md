# Sichern & Wiederherstellen Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** In den Einstellungen alle clearlauncher-Einstellungen in eine JSON-Datei sichern und daraus wiederherstellen.

**Architecture:** Reine Funktionen in `model/Backup.kt` (Format, Profil-Abbildung, fehlende Apps entfernen, Widgets neu binden), getestet mit JUnit. Android-Teil in `data/BackupManager.kt` (Dateien über SAF-URIs, Agenda-Prefs, Widget-Host). UI als neuer `Screen.Backup` in `SettingsActivity`.

**Tech Stack:** Kotlin, Compose, kotlinx.serialization, `ActivityResultContracts.CreateDocument/OpenDocument`, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-11-sichern-wiederherstellen-design.md`

Code liegt in `C:\Users\localuser\code\clearlauncher`, Arbeit auf Branch `backup`.

## Global Constraints

- Keine Displaysperre beim Sichern.
- Dateiname-Vorschlag `clearlauncher-JJJJ-MM-TT.json`, MIME `application/json`.
- Nicht in der Datei: Google-Anmeldung, Wetter-/Aufgaben-Cache, Hintergrundbild, Onboarding-Status.
- Texte deutsch: „Sichern & Wiederherstellen“, „Sichern“, „Wiederherstellen“, „Alles ersetzen?“, „Gesichert“, „Wiederhergestellt“, „Keine clearlauncher-Sicherung“.
- Unlesbare Datei ändert nichts.

## Review Focus

1. Datei aus neuerer Formatversion (version > 1) → „Keine clearlauncher-Sicherung“, nichts geändert (Test in Task 1).
2. Arbeitsprofil-Apps auf Gerät ohne Arbeitsprofil → landen im Hauptprofil statt ins Leere (Task 1, `mapUsers`).
3. Ordner, in dem nach dem Entfernen fehlender Apps nur eine App bleibt → wird zur App (Task 1, nutzt `removeApps`).
4. Wiederherstellen auf demselben Handy → alte Widget-Ids werden freigegeben, keine verwaisten Ids (LayoutStore `onWidgetsRemoved`, manuell prüfen in Task 3).
5. Wetter-Widgets (`BuiltinWidgetItem`) werden nicht als fremde Widgets behandelt und bleiben (Task 1).

---

### Task 1: Sicherungsformat und Layout-Umbau (rein, getestet)

**Files:**
- Create: `app/src/main/java/eu/clearlauncher/app/model/Backup.kt`
- Modify: `app/src/main/java/eu/clearlauncher/app/model/LayoutOps.kt:279` (`removeApps` von `private` auf `internal`)
- Test: `app/src/test/java/eu/clearlauncher/app/model/BackupTest.kt`

**Interfaces – Produces:**
- `@Serializable data class AgendaBackup(val pageEnabled: Boolean = true, val hiddenCalendarIds: List<Long> = emptyList(), val hiddenGoogleLists: List<String> = emptyList())`
- `@Serializable data class Backup(val app: String = "clearlauncher", val version: Int = BACKUP_VERSION, val createdAt: Long, val mainUserSerial: Long, val layout: Layout, val agenda: AgendaBackup = AgendaBackup())`
- `const val BACKUP_VERSION = 1`
- `fun encodeBackup(backup: Backup): String` (Json, `encodeDefaults = true`, `prettyPrint = true`)
- `fun decodeBackup(text: String): Backup?` – null bei Parse-Fehler, `app != "clearlauncher"` oder `version > BACKUP_VERSION`; `ignoreUnknownKeys = true`
- `fun Layout.mapUsers(map: (Long) -> Long): Layout` – ersetzt `userSerial` in allen `AppKey` (items, Ordner, dock, dockFolders, drawerPinned, drawerHidden, secretApps) und `WidgetItem.userSerial`
- `fun Layout.keepInstalled(installed: (AppKey) -> Boolean): Pair<Layout, Int>` – entfernt fehlende Apps über `removeApps` plus aus `drawerHidden`/`secretApps`; Zahl = verschiedene fehlende AppKeys
- `fun Layout.rebindWidgets(bind: (WidgetItem) -> Int?): Pair<Layout, Int>` – ersetzt `appWidgetId` durch Ergebnis, entfernt `WidgetItem` bei null (danach `trimPages()`); Zahl = entfernte; `BuiltinWidgetItem` unberührt
- `fun restoreMessage(missingWidgets: Int, missingApps: Int): String` – „Wiederhergestellt“, sonst z. B. „Wiederhergestellt, 2 Widgets und 1 App fehlen“ (Singular/Plural, Teile nur wenn > 0)

- [ ] **Step 1: Failing tests schreiben** – `BackupTest` mit:
  - `roundTripKeepsLayoutAndAgenda`: Layout mit AppItem, FolderItem, WidgetItem, BuiltinWidgetItem(Fixed-Ort), Dock, Appearance-Änderung → `decodeBackup(encodeBackup(b)) == b`
  - `rejectsGarbageForeignAndNewer`: `decodeBackup("x")`, `decodeBackup("{}")`, `app = "other"`, `version = 2` → alle null
  - `mapUsersRewritesEverySerial`: Serial 10 → 0 in items, Ordner-Apps, dock, dockFolders, pinned, hidden, secret, WidgetItem
  - `keepInstalledDropsMissingAndCollapsesFolder`: Ordner [a, b], b fehlt → AppItem a an Ordnerposition; Dock mit b → null; Zahl 1
  - `rebindWidgetsReplacesIdsAndDropsFailures`: Widget 5 → 50, Widget 6 → null, Builtin bleibt; Zahl 1
  - `restoreMessageWording`: (0,0) „Wiederhergestellt“; (1,0) „Wiederhergestellt, 1 Widget fehlt“; (2,3) „Wiederhergestellt, 2 Widgets und 3 Apps fehlen“; (0,1) „Wiederhergestellt, 1 App fehlt“
- [ ] **Step 2: Fehlschlag prüfen** – `.\gradlew.bat testDebugUnitTest --tests "eu.clearlauncher.app.model.BackupTest"` → Kompilierfehler
- [ ] **Step 3: `Backup.kt` implementieren, `removeApps` auf `internal`**
- [ ] **Step 4: Tests grün** – gleicher Befehl → PASS; dann gesamter `testDebugUnitTest` → PASS
- [ ] **Step 5: Commit** – `Add backup format and restore transforms`

### Task 2: BackupManager (Android-Teil)

**Files:**
- Create: `app/src/main/java/eu/clearlauncher/app/data/BackupManager.kt`
- Modify: `agenda/CalendarSelection.kt` (+ `fun setHiddenCalendarIds(ids: Set<Long>)`), `agenda/GoogleTasksSource.kt` `TaskSourceSettings` (+ `fun setHiddenGoogleLists(ids: Set<String>)`), `ClearLauncherApp.kt` (`val backup = BackupManager(app, this)` in `LauncherModel`)

**Interfaces:**
- Consumes: Task 1; `LayoutStore.update`, `AppRepository.apps/serialOf/userOf`, `widgetHost.allocateAppWidgetId/deleteAppWidgetId`, `widgetManager.bindAppWidgetIdIfAllowed(id, profile, provider, null)`, `AgendaRepository.setPageEnabled/reload`
- Produces:
  - `sealed interface RestoreResult { data class Done(val message: String) : RestoreResult; data object NotABackup : RestoreResult }`
  - `class BackupManager(context: Context, model: LauncherModel)` mit
    - `suspend fun export(uri: Uri)` – schreibt `encodeBackup(...)` über `contentResolver.openOutputStream(uri, "wt")`, speichert Zeitpunkt in Prefs `backup`/`last_backup`
    - `val lastBackup: StateFlow<Long>` (0 = nie)
    - `suspend fun read(uri: Uri): Backup?` – liest und `decodeBackup`, Fehler → null
    - `suspend fun restore(backup: Backup): RestoreResult.Done`
    - `fun suggestedFileName(now: LocalDate = LocalDate.now()): String`

Profil-Abbildung in `restore`: `backup.mainUserSerial` → Hauptprofil des Geräts (`serialOf(Process.myUserHandle())`); ein Serial, das auf dem Gerät existiert (`userOf != null`), bleibt; sonst das erste weitere Profil des Geräts (`UserManager.userProfiles`), ohne eins das Hauptprofil. Reihenfolge: `mapUsers` → auf geladene App-Liste warten (`apps.apps.first { it.isNotEmpty() }`) → `keepInstalled` → `rebindWidgets` (Provider per `ComponentName.unflattenFromString`, Profil per `userOf`, Id allokieren, bei Bindefehler Id wieder löschen und null) → `store.update { neu }` (gibt alte Widget-Ids frei) → Agenda-Prefs setzen, `agenda.reload()`.

- [ ] **Step 1: Agenda-Setter ergänzen, `BackupManager` schreiben, in `LauncherModel` anlegen**
- [ ] **Step 2: Bauen** – `.\gradlew.bat assembleDebug` → BUILD SUCCESSFUL; `testDebugUnitTest` → PASS
- [ ] **Step 3: Commit** – `Read, write and restore backup files`

### Task 3: Einstellungsseite „Sichern & Wiederherstellen“

**Files:**
- Modify: `settings/SettingsActivity.kt` (`Screen.Backup("Sichern & Wiederherstellen")`, NavigationRow in `MainSettings` vor `SectionDivider()` mit `Accent.Blue`/neuem Symbol, `back()` → Main, zwei `registerForActivityResult`)
- Modify: `ui/Symbols.kt` (+ `BackupSymbol`, Linien-Symbol Wolke/Pfeil im Stil der übrigen)

**Interfaces – Consumes:** Task 2.

Seite: Zeile „Sichern“ (Untertitel „Zuletzt am 11.12.2026, 14:03“ bzw. „Noch keine Sicherung“) → `CreateDocument("application/json").launch(suggestedFileName())` → `export` → Toast „Gesichert“. Zeile „Wiederherstellen“ (Untertitel „Ersetzt Homescreen, Aussehen und Agenda-Auswahl“) → `OpenDocument().launch(arrayOf("application/json", "application/octet-stream", "text/plain"))` → `read`; null → Toast „Keine clearlauncher-Sicherung“; sonst Rückfrage-Dialog wie bestehende (Titel „Alles ersetzen?“, Text mit Datum der Sicherung, Knopf „Wiederherstellen“) → `restore` → Toast mit Meldung. Hauptseiten-Untertitel: „Einstellungen in einer Datei sichern“.

- [ ] **Step 1: UI einbauen**
- [ ] **Step 2: Bauen und aufs Handy** – `$env:ANDROID_SERIAL=<gerät>; .\gradlew.bat installRelease` → Success
- [ ] **Step 3: Am Gerät prüfen** – Sichern nach Downloads; eine Einstellung ändern und ein Widget verschieben; Wiederherstellen → alter Stand, fremde Widgets da; `adb shell dumpsys appwidget` zeigt keine verwaisten Ids des Hosts 1024; fremde Datei wählen → „Keine clearlauncher-Sicherung“
- [ ] **Step 4: Commit** – `Add backup and restore to settings`

### Task 4: Doku

- [ ] `changelog.md` (Unveröffentlicht → Neu), `funktionen.md` (Abschnitt Einstellungen), `entscheidungen.md` (Weg A, keine Displaysperre) im Drive-Ordner nachführen.
