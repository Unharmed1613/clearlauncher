# Agenda auf dem Sperrbildschirm: Entwurf

Stand 14.12.2026. Von Timo freigegeben.

## Absicht

Beim Blick aufs gesperrte Handy sehen, was heute noch ansteht, ohne zu entsperren.

## Wege

| Weg | Dafür | Dagegen |
|---|---|---|
| **Stille Mitteilung (von Timo gewählt)** | Sofort sichtbar, ab Android 12 überall | Sieht aus wie eine Mitteilung, kein Glas; steht auch in der Mitteilungsleiste, mit Symbol in der Statusleiste |
| Sperrbildschirm-Widget | Scrollbare Liste, näher an der Agenda | Erst wischen, selbst hinzufügen, Pixel erst ab Android 16 QPR2 |
| Beides | Schneller Blick und ganze Liste | Doppelter Aufwand |

## Entschieden (Timo)

- Stille Mitteilung
- Titel und Uhrzeit sind lesbar, Orte nicht

## Vorschläge (Claude)

**Inhalt**
- Alles, was heute noch kommt oder läuft: Termine und Google-Tasks-Aufgaben, auch überfällige, mit derselben Kalender- und Listenauswahl wie die Agenda. Beendete Termine verschwinden.
- Ist heute nichts mehr offen, steht dort der morgige Tag. Ist auch der leer, gibt es keine Mitteilung.
- Zugeklappt: oben der nächste Eintrag, darunter der zweite und „+ 2 weitere“. Was schon läuft oder eine Uhrzeit hat, kommt vor Ganztägigem. Aufgeklappt: bis zu sechs Einträge. Android zeigt stille Mitteilungen auf dem Sperrbildschirm meist zugeklappt.

**Verhalten**
- Kein Ton, keine Vibration, Bildschirm geht nicht an, kein Punkt am App-Icon.
- Tipp öffnet nach dem Entsperren den Kalender bei dem Tag, den die Mitteilung zeigt.
- Weggewischt bleibt sie bis zum nächsten Tag weg.
- Wer in Android vertrauliche Inhalte auf dem Sperrbildschirm ausblendet, sieht nur die Anzahl („3 Einträge heute“).

**Schalter**
- Einstellungen → Agenda → „Auf dem Sperrbildschirm“, Standard aus. Einschalten fragt nach dem Recht für Mitteilungen (ab Android 13) und, falls nötig, für den Kalender. Nach einer Ablehnung bleibt der Schalter aus, mit Hinweis und Weg in die Android-Einstellungen.
- Nicht auf der Willkommensseite. Teil von „Sichern & Wiederherstellen“; nach dem Wiederherstellen ohne Recht bleibt der Schalter aus.

**Aktualisierung**
- Bei Kalenderänderungen (JobScheduler mit Kalender-Auslöser), beim Beginn und Ende eines Eintrags und um Mitternacht (ungenauer Wecker, kein zusätzliches Recht), nach Neustart, App-Update und Wechsel von Uhrzeit, Zeitzone oder Sprache.
- Kein Dienst im Hintergrund. Im Ruhezustand kann Android eine Aktualisierung um einige Minuten verschieben.
- Google Tasks kommen aus dem letzten Abgleich; der läuft wie bisher beim Öffnen des Homescreens.

## Nicht dabei

Abhaken auf dem Sperrbildschirm, Terminerinnerungen, Widget, Schalter für Titel.

## Grenzen und Folgen

- Neue Rechte: `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`. Gilt auch für die Play-Version.
- Nachtrag 14.12.2026: Android blendet die Stufe „still“ auf dem Sperrbildschirm aus. Deshalb normale Stufe, ohne Ton, Vibration und Licht.
- Sind Mitteilungen auf dem Sperrbildschirm in Android aus oder ist „Nicht stören“ an, erscheint nichts. Darauf weist der Text beim Schalter hin.
- Datenschutzseite und `play-store/datensicherheit.md` vor der Veröffentlichung prüfen: Die Daten verlassen das Handy nicht, aber Titel werden auf dem Sperrbildschirm sichtbar.
- Texte auf Englisch (Standard) und Deutsch.

## Aufbau und Prüfung

- Auswahl und Reihenfolge der Einträge sowie der nächste Aktualisierungszeitpunkt als reine Funktionen im Paket `agenda`, mit Unit-Tests (leerer Tag, nur morgen, laufender, ganztägiger und mehrtägiger Termin, überfällige Aufgabe, Mitternacht).
- Mitteilung, Job und Empfänger getrennt davon, eine eigene Worktree von `main`.
- Am Handy: gesperrt ansehen, Termin anlegen und löschen, Terminende abwarten, wegwischen, neu starten, Recht ablehnen.
