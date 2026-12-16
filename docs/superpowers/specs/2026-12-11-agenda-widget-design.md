# Agenda-Widget auf dem Homescreen – Design

Stand 11.12.2026, von Timo freigegeben.

## Warum

Die Agenda gibt es bisher nur als Wisch-Seite links vom Homescreen. Timo will sie wie früher in der eigenen Widget-App direkt auf dem Homescreen sehen. Die alte App (`dev/agenda-widget`) ist abgelöst, ihr Code liegt nur noch im privaten Repo.

## Ziele

- „Agenda“ als drittes eingebautes Widget neben Wetter und Uhr, in der Widget-Auswahl wählbar.
- Gleicher Look und gleiche Bedienung wie die Agenda-Seite.
- Funktioniert unabhängig davon, ob die Agenda-Seite an ist.

## Nicht-Ziele

- Kein echtes Android-Widget (`AppWidgetProvider`) für andere Launcher.
- Keine eigene Kalender- oder Listenauswahl pro Widget (Timo: „wie die Seite“).

## Ansätze

1. **Eingebautes Widget (gewählt):** neues `BuiltinKind.Agenda`, Compose direkt im Launcher, Milchglas-Karte wie Wetter und Uhr, gemeinsame Teile mit der Seite.
2. **Echtes Android-Widget (Glance/RemoteViews):** auch in anderen Launchern nutzbar, aber kein Milchglas, enge Gestaltungsgrenzen, doppelter Code. Verworfen.

## Entwurf

- Widget-Auswahl: Eintrag „Agenda“, Standardgröße 4×3, kleinste Größe 3×2.
- `BuiltinSurface` (Glas bzw. dunkle Tönung). Oben Monatsname und Plus-Knopf, darunter dieselbe Liste wie auf der Seite (Tagesspalte, Heute-Kreis, Pillen, Häkchen-Kreis). Scrollt im Widget, wenn sie nicht passt.
- Tipp auf Termin, Aufgabe, Häkchen, Plus und Monat wie auf der Seite. Langer Druck: bekanntes Menü (Verschieben, Skalieren, Entfernen); „Einstellungen“ öffnet Einstellungen → Agenda.
- Ohne Kalenderzugriff: Hinweis mit „Kalender erlauben“ im Widget.
- Aktualisierung: beim Sichtbarwerden und Zurückkehren, über den vorhandenen ContentObserver und jede Minute, solange sichtbar. Google Tasks höchstens alle 5 Minuten.
- Daten, Kalenderauswahl und Anmeldung kommen aus dem vorhandenen `AgendaRepository` und Einstellungen → Agenda.
- Kopfzeile, Liste und Hinweis wandern aus `AgendaPage.kt` in gemeinsame Composables.

## Dem Umsetzer überlassen

Schriftgrößen und Abstände im Widget, Verhalten bei sehr kleiner Höhe, Aufteilung der gemeinsamen Composables.
