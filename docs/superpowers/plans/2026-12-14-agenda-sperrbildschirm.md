# Agenda auf dem Sperrbildschirm: Bauplan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Eine stille Mitteilung zeigt auf dem Sperrbildschirm, was heute (sonst morgen) noch ansteht.

**Architecture:** Reine Funktionen wählen und ordnen die Einträge und bestimmen den nächsten Aktualisierungszeitpunkt. `LockAgenda` postet die Mitteilung und plant Wecker und Kalender-Job. Schalter in den Agenda-Einstellungen.

**Tech Stack:** Kotlin, NotificationManager, AlarmManager, JobScheduler, Compose; keine neue Bibliothek.

**Spec:** `docs/superpowers/specs/2026-12-14-agenda-sperrbildschirm-design.md` (von Timo am 14.12.2026 freigegeben, Ausführung in derselben Sitzung)

## Global Constraints

- minSdk 31; neue Rechte nur `POST_NOTIFICATIONS` und `RECEIVE_BOOT_COMPLETED`
- Schalter Standard aus; keine Orte in der Mitteilung; höchstens sechs Einträge aufgeklappt
- Texte Englisch (Standard) und Deutsch; kein Dienst im Hintergrund
- Worktree `../clearlauncher-lock-agenda`, Branch `lock-agenda` von `main`

## Review Focus

- Aufgabe mit Uhrzeit, die schon vorbei ist: bleibt offen, steht aber hinter dem nächsten Termin
- „Alle löschen“ in der Mitteilungsleiste: Mitteilung soll bleiben (ab Android 14 als laufend markiert), nur gezieltes Wegwischen gilt bis zum nächsten Tag
- Titel mit Zeilenumbruch: eine Zeile
- Termin über Mitternacht: abends „ab“, nach Mitternacht „bis“; Aktualisierung um Mitternacht
- Recht nachträglich entzogen: Schalter zeigt aus, kein Absturz

## Task 1: Auswahl und Zeilen

**Files:** Create `agenda/LockAgendaContent.kt`, Test `agenda/LockAgendaContentTest.kt`

**Produces:**
- `data class LockAgendaContent(val date: LocalDate, val isToday: Boolean, val items: List<AgendaItem>)`
- `fun lockAgendaContent(agenda: Agenda, now: Long): LockAgendaContent?`
- `fun nextLockRefresh(agenda: Agenda, now: Long, zone: ZoneId): Long`
- `fun AgendaItem.lockLine(text: AppText): String`

- [ ] Tests schreiben: nichts ansteht → null; heute leer → morgen; übermorgen zählt nicht; Uhrzeit vor Ganztägigem; vergangene Aufgabe hinter Termin; Zeilenformat („11:00–12:00 Zahnarzt“, „○ Paket abholen“, „Reise · ab 22:00 Uhr“); nächster Zeitpunkt = Terminende, Aufgabenzeit oder Mitternacht
- [ ] Rot sehen, umsetzen, grün sehen, committen

## Task 2: Mitteilung und Aktualisierung

**Files:** Create `agenda/LockAgenda.kt` (mit `LockAgendaReceiver`, `LockAgendaJob`), `drawable/ic_notification_agenda.xml`; Modify `AgendaRepository.kt`, `ClearLauncherApp.kt`, `AndroidManifest.xml`, `AgendaPage.kt` (`calendarTimeUri` ins Paket `agenda`), Strings

**Produces:** `LockAgenda.isOn(): Boolean`, `canNotify(): Boolean`, `setOn(on: Boolean)`, `refresh()`, `suspend refreshNow()`

- [ ] Kanal `IMPORTANCE_LOW` ohne Punkt; `VISIBILITY_PRIVATE` mit `publicVersion` (nur Anzahl)
- [ ] Wecker `setWindow(RTC, …, 10 min)`; Job mit `TriggerContentUri` auf `CalendarContract.CONTENT_URI`, nach jedem Lauf neu geplant
- [ ] Empfänger: Wecker, Wegwischen, Neustart, App-Update, Uhrzeit, Zeitzone, Sprache
- [ ] Jeder Ladevorgang der Agenda aktualisiert auch die Mitteilung; committen

## Task 3: Schalter und Sicherung

**Files:** Modify `AgendaSettings.kt`, `Backup.kt`, `BackupManager.kt`, Strings, `BackupTest.kt`

- [ ] Test: alte Sicherung ohne `lockScreen` liest als aus, neue behält den Wert
- [ ] Schalter „Auf dem Sperrbildschirm“ mit Rechteabfrage, Hinweis und Knopf bei Ablehnung; Wiederherstellen nur mit Recht an; committen

## Task 4: Abschluss

- [ ] Alle Unit-Tests, Lint und Release-Build; Review durch einen frischen Agenten
- [ ] `changelog.md`, `funktionen.md`, `entscheidungen.md`, `play-store/datensicherheit.md`
- [ ] `installRelease` und Prüfung am Handy laut Entwurf
