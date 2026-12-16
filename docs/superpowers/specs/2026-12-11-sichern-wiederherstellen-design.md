# Sichern & Wiederherstellen – Entwurf

Stand: 11.12.2026, von Timo freigegeben.

## Zweck

Timo will die clearlauncher-Einstellungen „alles, was geht“ sichern und wieder einspielen können, auf demselben Handy (nach Herumprobieren) wie auf einem neuen Gerät oder nach einer Neuinstallation.

## Ansätze

- **A – Datei per Dateiauswahl von Android (gewählt):** Nutzer bestimmt Ort (Downloads, Drive …), kann mehrere Stände behalten und die Datei mitnehmen.
- B – Automatische Android-Sicherung: kein Menüpunkt, kein Stand wählbar, schwer testbar. Verworfen.
- C – A plus regelmäßige automatische Sicherung: mehr Aufwand, später nachrüstbar.

## Verhalten

- Einstellungen → Hauptseite: neuer Eintrag „Sichern & Wiederherstellen“ (eigenes farbiges Symbol) über „Über“. Darin „Sichern“ (mit Zeitpunkt der letzten Sicherung) und „Wiederherstellen“.
- **Sichern:** `ACTION_CREATE_DOCUMENT`, Vorschlag `clearlauncher-JJJJ-MM-TT.json`, danach „Gesichert“. Keine Displaysperre (Timos Entscheidung), auch wenn versteckte Apps darin stehen.
- **Inhalt:** Formatversion, ganzes `Layout` (Aussehen, Seiten, Apps, Ordner, Widgets inkl. Anbieter, Dock, Drawer-Pins/-Ausgeblendet/-Versteckt/-Sortierung, Wetter-Orte), Agenda (Seite an/aus, gewählte Kalender, ausgeblendete Aufgabenlisten).
- **Nicht drin:** Google-Anmeldung, Wetter-/Aufgaben-Zwischenspeicher, Hintergrundbild, Onboarding-Status.
- **Wiederherstellen:** `ACTION_OPEN_DOCUMENT`, Rückfrage „Alles ersetzen?“, dann:
  - Profile: Seriennummern in der Datei werden auf die Profile des Geräts abgebildet (Hauptprofil → Hauptprofil, Arbeitsprofil → Arbeitsprofil; unbekannt → Hauptprofil).
  - Fremde Widgets: neue Widget-Id anlegen und per `bindAppWidgetIdIfAllowed` an den Anbieter binden; scheitert das (App fehlt, Recht fehlt), fällt das Widget weg. Alte Widget-Ids des bisherigen Layouts werden freigegeben.
  - Fehlende Apps fallen aus Homescreen, Ordnern und Dock weg (Ordner mit einer App wird zur App).
  - Meldung: „Wiederhergestellt“, ggf. mit „n Widgets und m Apps fehlen“.
  - Unlesbare oder fremde Datei: „Keine clearlauncher-Sicherung“, nichts wird verändert.

## Dem Bauenden überlassen

Name und Farbe des Symbols, genaue Texte der Meldungen, Aufteilung in Klassen.
