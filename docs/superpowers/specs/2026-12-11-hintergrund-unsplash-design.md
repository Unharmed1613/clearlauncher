# Hintergrund-Bereich mit Unsplash – Design

Stand: 11.12.2026. Kleine Ausbaustufe, kurzes Design.

## Wozu

Timo will ein neues Hintergrundbild direkt in clearlauncher finden und setzen, ohne Suche: clearlauncher schlägt passende Fotos von Unsplash vor, man tippt eins an, sieht es groß und setzt es.

## Ziele

- Neuer Eintrag **„Hintergrund“** ganz oben in den Einstellungen (wie „Hintergrundbild“ bei Smart Launcher), eigener Abschnitt vor „Aussehen“
- Vorschläge aus dem Unsplash-Thema **„Wallpapers“**, nur **Hochformat**, neueste zuerst, Raster mit 2 Spalten, lädt beim Scrollen weitere Seiten nach (`GET /topics/wallpapers/photos?orientation=portrait&order_by=latest&per_page=30&page=N`)
- Antippen öffnet eine **Vollbild-Vorschau** des Fotos mit Zeile „Foto von *Name* auf Unsplash“ (beide verlinkt, mit `utm_source=clearlauncher&utm_medium=referral`)
- Knopf **„Als Hintergrund festlegen“** → Auswahl **Startbildschirm / Sperrbildschirm / Beides** → Download-Endpunkt melden (`links.download_location`), Foto in voller Auflösung laden (`urls.raw` mit `w=` Bildschirmbreite), `WallpaperManager.setStream` mit passendem Flag; währenddessen Fortschritt, danach kurze Bestätigung
- Langer Druck auf den Homescreen → „Hintergrund“ öffnet diesen Bereich statt der Android-Auswahl
- Im Bereich zusätzlich ein Eintrag „Andere Hintergründe“ (eigene Fotos, Android-Auswahl), der die bisherige Android-Auswahl öffnet

## Nicht dabei (diesmal)

Suche, Themen-Chips, Sammlungen, Zuschnitt, automatischer Wechsel, Querformat, Proxy-Server.

## Darf nicht passieren

- Foto ohne Nennung von Fotograf und Unsplash zeigen
- Bild setzen, ohne den Download zu melden (verstößt gegen die Unsplash-Richtlinien)
- Schlüssel im Git-Repo
- Ruckeln beim Scrollen durch das Raster

## Rahmen

- **Schlüssel:** `unsplash.accessKey` in `local.properties` (nicht im Repo), über `BuildConfig.UNSPLASH_ACCESS_KEY` in die APK. Fehlt er, zeigt der Bereich statt der Vorschläge einen Hinweis. Vor einer Play-Store-Veröffentlichung auf einen Proxy umstellen.
- **Limit:** Demo-Modus 50 Anfragen/Stunde. Eine Seite = 1 Anfrage, Melden = 1 Anfrage. Die geladenen Seiten bleiben für die Dauer der Einstellungen im Speicher; bei Fehler 403/Limit ein Hinweis „Unsplash-Limit erreicht, später noch einmal versuchen“.
- **Ohne Internet:** Hinweis mit „Erneut versuchen“.
- **Berechtigungen:** `INTERNET`, `SET_WALLPAPER` (beide ohne Rückfrage).

## Bauweisen

| Weg | Abwägung | Gewählt |
|---|---|---|
| A: Coil 3 für Bilder, Unsplash-Abfrage selbst mit `HttpURLConnection` + `kotlinx.serialization` | flüssiges Raster, Zwischenspeicher fertig, ~1 MB mehr APK | **ja (Timo)** |
| B: alles selbst | keine Bibliothek, aber Ruckel- und Speicherrisiko | nein |
| C: Ktor + Coil | zusätzlicher HTTP-Client für zwei Aufrufe, unnötig | nein |

## Von Timo entschieden

Schlüssel im Build; keine Suche, nur Vorschläge; nur Hochformat; Quelle Thema „Wallpapers“; Ziel wählbar; Bauweise A.

## Dem Builder überlassen (meine Vorschläge)

- Aufbau als neuer `Screen.Wallpaper` in `SettingsActivity`, Unsplash-Code in `data/Unsplash.kt`, Oberfläche in `settings/WallpaperSettings.kt`
- Vorschaubilder aus `urls.small`, Vollbild aus `urls.regular`; Platzhalterfarbe aus `color` des Fotos
- Unsplash-Abfrage und Antwort-Parsing mit Unit-Test gegen eine gespeicherte Beispielantwort
