# cleartasks in der Agenda: Bauplan

> **For agentic workers:** Ausführung nativ in einer Sitzung (superpowers:executing-plans).

**Goal:** Fällige Aufgaben aus cleartasks in der Agenda zeigen, abhaken und öffnen.

**Architecture:** cleartasks bekommt einen ContentProvider nach `TaskContract`. clearlauncher liest ihn in `CleartasksSource` und gibt die Aufgaben an den vorhandenen `AgendaBuilder`.

**Tech Stack:** Kotlin, ContentProvider, Compose, JUnit.

**Spec:** `docs/superpowers/specs/2026-12-26-cleartasks-agenda-design.md`

## Global Constraints

- cleartasks minSdk 26, clearlauncher minSdk 31; keine neue Bibliothek.
- Neue Texte in allen Sprachen der App (cleartasks 17, clearlauncher 16).
- Dev-Pakete: `eu.cleartasks.app.debug`, `eu.clearlauncher.app.playtest`.

## Review Focus

- Doppeltes Tippen auf eine wiederkehrende Aufgabe: nur ein Termin wird abgehakt.
- Zeitzone westlich von UTC: ganztägige Aufgabe bleibt am richtigen Tag.
- cleartasks fehlt, ist alt oder das Recht wurde entzogen: Agenda zeigt den Rest, kein Absturz.
- Aufgabe wurde inzwischen gelöscht: Abhaken ändert nichts.
- Einkaufslisten tauchen nirgends auf.

### Task 1: Schnittstelle in cleartasks (Repo cleartasks, Zweig `aufgaben-schnittstelle`)

**Files:** Create `share/TaskColumns.kt`, `share/TasksProvider.kt`; Modify `AndroidManifest.xml`, `App.kt`, `MainActivity.kt`, `values*/strings.xml`; Test `test/.../share/TaskColumnsTest.kt`, `androidTest/.../share/TasksProviderTest.kt`

**Produces:** `content://<Paket>.tasks/tasklists` mit `_id, _uid, list_name, list_color`; `/tasks` mit `_id, _uid, list_id, title, due, is_allday, status, list_name, list_color`; `update(/tasks/<id>?seen_due=, status=2)`.

- [ ] Tests: `Due.millis(zone)` ganztägig = UTC-Mitternacht, mit Uhrzeit = Zeitpunkt der Zone; Provider liefert offene Aufgaben ohne Einkaufsliste, hakt ab, lehnt alte `seen_due`, unbekannte IDs, andere Werte und SQL-Filter ab
- [ ] Rot laufen lassen, bauen, grün, Commit

### Task 2: Quelle und Agenda in clearlauncher

**Files:** Create `agenda/CleartasksSource.kt`; Modify `Agenda.kt`, `AgendaBuilder.kt`, `AgendaRepository.kt`, `GoogleTasksJson.kt`, `GoogleTasksSource.kt`, `LockAgenda.kt`, `AgendaPage.kt`, Manifeste; Test `CleartasksSourceTest.kt`, `AgendaTasksTest.kt`

**Produces:** `sealed interface TaskRef { GoogleTaskRef(listId, taskId, webLink); CleartasksRef(authority, id, seenDue) }`, `Task.color: Int`, `cleartasksDue(due, allDay, zone): Long`, `CleartasksSource.{state(), lists(), tasks(dueBefore, zone), complete(ref)}`

- [ ] Tests: ganztägig fällig in Los Angeles und Auckland am selben Tag; Farbe kommt in `AgendaItem` an
- [ ] Rot, bauen, grün, Commit

### Task 3: Einstellungen, Suche, Sicherung

**Files:** Modify `AgendaSettings.kt`, `SettingSearch.kt`, `Backup.kt`, `BackupManager.kt`, `values*/strings.xml`; Test `BackupTest.kt`

- [ ] Test: Sicherung behält `hiddenCleartasksLists`; alte Sicherung ohne das Feld lädt
- [ ] Rot, bauen, grün, Commit

### Task 4: Zusammen im Emulator

- [ ] Beide Dev-Apps installieren, Freigabe, Anzeige, Abhaken (auch wiederkehrend), Öffnen, Liste ausschalten, Recht entziehen; gebaut mit R8
