# Wetter-Widget – Entwurf

Stand: 11.12.2026

## Wozu

Ein eigenes Wetter-Widget, das clearlauncher selbst mitbringt. Es ist das erste der geplanten eingebauten Widgets (Uhr, Wetter, Musik). Es soll ohne fremde Wetter-App auskommen und zum Look des Launchers passen.

## Entschieden (Timo)

- **Form:** ein eigenes Widget im Raster. Wird über die Widget-Auswahl platziert, verschoben und in der Größe geändert wie ein Android-Widget.
- **Ort:** ungefährer Standort. Ohne Standortrecht gilt ein fester Ort, der in den Einstellungen des Widgets gesucht wird.
- **Inhalt wächst mit der Größe:**
  - 1 Zeile, schmal (2×1): Symbol und Temperatur
  - 1 Zeile, breit (ab 3×1): dazu Ort, Zustand, Höchst- und Tiefstwert
  - 2 Zeilen: dazu die nächsten Stunden nebeneinander
  - ab 3 Zeilen: keine Stunden, dafür die nächsten Tage als Liste untereinander (Tag, Symbol, Höchst-/Tiefstwert), so viele wie hineinpassen
- **Bauweise A:** clearlauncher zeichnet das Widget selbst in Compose, als neue Art von Eintrag im Raster.

## Ansätze

- **A, selbst gezeichnet (gewählt):** neuer Eintrag `BuiltinWidgetItem` neben App, Ordner und Android-Widget. Milchglas, Material You und Animation sind möglich, Uhr und Musik können später denselben Weg nehmen. Verschieben, Größe ändern und das Menü müssen an diesen Eintrag angebunden werden.
- **B, echtes Android-Widget:** nutzt die vorhandene Widget-Technik und liefe auch in anderen Launchern, kann aber nur einfache Bausteine zeigen (kein Milchglas, starrere Größen). Abgelehnt, weil es nicht zum Look passt.

- **Wetterdienst:** MET Norway (api.met.no, Locationforecast 2.0 „compact“). Kostenlos ohne Schlüssel, auch bei kommerzieller Nutzung (wichtig, falls clearlauncher einen Pro-Kauf bekommt). Open-Meteo wurde verworfen, weil es nur nicht-kommerziell kostenlos ist.

## Vorgaben von MET Norway

- Eigene Kennung im User-Agent, z. B. `clearlauncher/<version> github.com/Unharmed1613/clearlauncher`
- `Expires` und `Last-Modified` beachten: nicht vor Ablauf neu abfragen, sonst mit `If-Modified-Since`
- Koordinaten auf höchstens 4 Nachkommastellen runden
- Quellenangabe (CC BY 4.0, „Daten: MET Norway“): klein im Menü des Widgets und unter „Über“
- Die Vorhersage kommt stündlich für etwa 2–3 Tage, danach in 6-Stunden-Schritten. Höchst- und Tiefstwerte je Tag rechnet clearlauncher daraus selbst aus. Die Symbole folgen dem `symbol_code` von MET Norway (z. B. `partlycloudy_night`)

## Meine Vorschläge (zum Korrigieren)

- **Ortssuche** für den festen Ort: über den Geocoder von Android, also ohne weiteren Dienst.
- **Standort:** nur das grobe Standortrecht (`ACCESS_COARSE_LOCATION`), abgefragt beim ersten Platzieren. Letzter bekannter Standort, kein GPS-Dauerbetrieb.
- **Aktualisierung:** beim Sichtbarwerden des Homescreens, wenn die letzten Daten älter als 30 Minuten sind. Die letzten Daten werden gespeichert und ohne Internet weiter angezeigt, dazu ein kleiner Hinweis „Stand 14:05“, wenn sie älter als 2 Stunden sind.
- **Einheiten:** °C und 24-Stunden-Format, Stunden in Schritten von 1 Stunde (so viele wie hineinpassen), bis zu 7 Tage. Regenwahrscheinlichkeit nur, wenn sie mindestens 30 % beträgt.
- **Aussehen:** Milchglas wie auf der Agenda-Seite (ohne Dateizugriff nur abgedunkelt), weiße Schrift, abgerundete Ecken, Symbole als eigene Linien-Icons (Sonne, Wolke, Regen, Schnee, Gewitter, Nebel, Nacht-Varianten).
- **Tippen:** öffnet die Google-Wetterseite (falls nicht vorhanden: Wetter-Suche im Browser).
- **Langer Druck:** Sprechblase wie bei Widgets: oben „Wetter“, darunter „Einstellungen“ (Ort: Standort oder fester Ort) und unten rot „Entfernen“.
- **Widget-Auswahl:** eine Gruppe „clearlauncher“ ganz oben mit dem Eintrag „Wetter“ und Vorschau.
- **Mehrere Wetter-Widgets:** erlaubt. Der Ort gilt pro Widget.

## Nicht Teil davon

- „Auf einen Blick“-Zeile, Uhr- und Musik-Widget (kommen später auf derselben Grundlage)
- Wetterwarnungen, Radar, eine eigene Detailansicht
- Fahrenheit und andere Einheiten

## Offen für den Bau

- Wie genau Verschieben und Ändern der Größe für Compose-Einträge an den vorhandenen Code (`WidgetCell`, `ResizeFrame`) angebunden werden
- Speicherort der Wetterdaten (eigene Datei neben dem Layout)
