# Aufgaben aus cleartasks in der Agenda

Von Timo am 26.12.2026 freigegeben (Weg A).

**Ziel:** Fällige Aufgaben aus cleartasks stehen neben Terminen und Google Tasks in der Agenda (Seite, Widget, Sperrbildschirm). Abhaken und Öffnen gehen von dort. Alles bleibt auf dem Handy.

**Nicht dabei:** Aufgaben ohne Datum, Einkaufslisten, Anlegen und Ändern von Aufgaben, Unteraufgaben, eigene Zeile auf der Willkommensseite.

## Wege

- **A, gewählt:** cleartasks bietet einen ContentProvider nach dem OpenTasks-`TaskContract` an (cleartasks ADR 0004). clearcal kann ihn später mitnutzen.
- **B:** eigene Schnittstelle nur für clearlauncher. Verworfen am 21.12.2026.
- **C:** Aufgaben als Termine im Android-Kalender. Kein Abhaken, doppelte Daten.

## Schnittstelle in cleartasks

- Adresse `<Paket>.tasks`, Tabellen `tasklists` und `tasks`, Spaltennamen wie bei OpenTasks.
- `tasks`: alle offenen Aufgaben außer denen auf Einkaufslisten. Fälligkeit ohne Uhrzeit ist Mitternacht UTC mit `is_allday = 1`, sonst der Zeitpunkt in der Zeitzone des Handys.
- Filter und Sortierung per SQL gibt es noch nicht; wer sie mitschickt, bekommt einen Fehler statt falscher Daten.
- Einzige Änderung: `status = 2` (erledigt) auf eine Aufgabe. Läuft über `TaskRepository.checkOff`, also mit nächstem Termin bei Wiederholungen. `?seen_due=<ms>` nennt die Fälligkeit, die der Nutzer gesehen hat; stimmt sie nicht mehr, passiert nichts. So hakt ein doppeltes Tippen nicht den nächsten Termin ab.
- Zwei Rechte, `READ_TASKS` und `WRITE_TASKS`, in einer Gruppe: eine Nachfrage von Android.
- `ACTION_VIEW` auf `content://<Paket>.tasks/tasks/<id>` öffnet die Aufgabe.

Vorab getestet (Android 16): Das Recht lässt sich auch erteilen, wenn cleartasks nach clearlauncher installiert wird. Nach dem Deinstallieren von cleartasks ist es weg und muss neu erteilt werden.

## clearlauncher

- Einstellungen, Agenda: Abschnitt „cleartasks“ über Google Tasks mit einem Schalter und den Listen. Fehlt cleartasks oder ist es zu alt, steht das dort.
- Farbe der Aufgabe: die Farbe ihrer Liste, ohne Farbe das Blau von cleartasks. So sind sie von Google Tasks (orange) zu unterscheiden.
- Änderungen in cleartasks erscheinen sofort, auch auf dem Sperrbildschirm.
- Ausgeschaltete Listen stehen in der Sicherung.
- Die Test-App sucht zuerst „dev cleartasks“, dann cleartasks. Die echte App kennt nur cleartasks.
