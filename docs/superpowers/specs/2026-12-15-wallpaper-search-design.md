# Unsplash-Suche im Hintergrund-Menü – Design

Stand 15.12.2026, kurze Fassung (kleine Änderung).

## Wozu

In Einstellungen → „Hintergrund“ soll man neben den festen Kategorien nach einem eigenen Begriff suchen können („Berge“, „Neon“). Die Suche steht in `clearlauncher.md` seit dem 11.12.2026 als offener Punkt.

## Ziele, Nicht-Ziele, Anti-Ziele

- Ziel: Freitextsuche, deren Treffer im vorhandenen Raster landen. Vollbild, Nennung, Download-Meldung und Zielauswahl bleiben unverändert.
- Nicht-Ziel: Sammlungen, Suchverlauf, Filter nach Farbe, automatischer Wechsel.
- Anti-Ziel: Die Suche darf das Demo-Limit (50 Anfragen/Stunde für alle) nicht leer ziehen, sodass die Kategorien keine neuen Seiten mehr laden. Deshalb ist sie in der echten App erst nach der Production-Freigabe durch Unsplash zu sehen.

## Wege (entschieden: B)

- A: Der Server schaltet frei (Config-Schalter, die App blendet die Lupe nach Antwort ein). Kein App-Update nötig, dafür eine zusätzliche Anfrage.
- **B: Die App schaltet frei (gewählt).** Die Lupe gibt es zuerst nur in der Test-App (`playTest`) und in Debug-Builds. In `release` und `play` erscheint sie erst mit einem Update nach der Freigabe.
- C: Erst nach der Freigabe bauen. Verworfen, weil der Antrag bei Unsplash eine fertige Umsetzung zeigen sollte.

## Was gebaut wird

**Bedienung (entschieden, geändert am 16.12.2026):** Eine Lupe als erster Chip vor „Kuratiert“. Ein Tipp darauf macht die Chipreihe zum Suchfeld mit Zurück-Pfeil und ✕ und öffnet die Tastatur; das Feld bleibt beim Scrollen oben stehen. Bestätigen per Enter sucht, das Raster zeigt die Treffer. Zurück oder ✕ schließt die Suche, die zuletzt gewählte Kategorie steht wieder da.

**Schalter (entschieden: B):** `buildConfigField("boolean", "WALLPAPER_SEARCH", …)`, nach dem Muster von `UPDATE_CHECK`: `true` in `all` (Debug) und `playTest`, `false` in `release` und `play`. Nach der Freigabe kommt der Schalter überall auf `true`.

**Server (`website/wallpapers.php`), meine Vorschläge:**
- Neu `?search=<Begriff>&page=N&lang=<xx>` → `/search/photos?query=…&orientation=portrait&content_filter=high&per_page=30&page=N` (`lang` nur, wenn Unsplash die Sprache kennt). Die Antwort `{results: […]}` wird mit `slim()` auf dieselbe Liste wie bei den Kategorien gekürzt. Die App braucht dafür kein neues Format.
- Begriff: getrimmt, 1–60 Zeichen, kleingeschrieben. Als Cache-Datei dient der SHA-256 aus Begriff, Sprache und Seite. Jede Suchseite wird 6 Stunden aufgehoben, wie bei den Kategorien. Höchstens 10 Seiten je Begriff.
- Eingaben werden nicht protokolliert. Nur die zwischengespeicherte Trefferliste liegt auf dem Server, sie steht unter einem Hash und nicht unter dem Klartext.
- Die vorhandene Minutenpause nach Fehlern und die Behandlung von 429 gelten auch für die Suche.

**App, meine Vorschläge:**
- `Unsplash.searchUrl(query, page, lang)` und `UnsplashClient.search(…)` liefern `UnsplashResult` wie bisher.
- `WallpaperFeed` lädt entweder eine Kategorie oder eine Suche. `WallpaperBrowser` hält eine Suche zur Zeit und vergisst sie beim Schließen. Die Kategorie-Feeds bleiben erhalten.
- Leere Trefferliste: Hinweis „Keine Fotos zu „…““. Limit und Offline nutzen die vorhandenen Hinweise.
- Texte in allen 15 App-Sprachen (Suchfeld-Hinweis, leere Treffer, Beschreibung der Lupe für TalkBack).

**Mitzuführen:** changelog.md, funktionen.md, `clearlauncher.md` (Suche nicht mehr offen), Datenschutzseite der App. Die Suchbegriffe gehen an clearlauncher.eu und Unsplash. Der Text muss für die alte und die neue Version stimmen.

## Dem Bauenden überlassen

Aufteilung des Codes, Entprellung, Tests (reine Funktionen für URL-Bau, Begriffsprüfung und Ergebnisdeutung, wie in `UnsplashTest`).

## Danach (nicht Teil dieser Arbeit)

Production-Antrag bei Unsplash mit Screenshots aus der Test-App, danach den Schalter umlegen und ein Update veröffentlichen.
