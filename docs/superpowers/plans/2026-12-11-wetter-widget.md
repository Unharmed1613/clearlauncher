# Wetter-Widget Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** clearlauncher bringt ein eigenes, selbst gezeichnetes Wetter-Widget mit, das im Raster platziert, verschoben und in der Größe geändert wird und seinen Inhalt mit der Größe ändert.

**Architecture:** Neuer Rastereintrag `BuiltinWidgetItem` neben App, Ordner und Android-Widget. Ein `WeatherRepository` im `LauncherModel` holt die Vorhersage von MET Norway pro Ort, speichert sie in `weather.json` und liefert sie als `StateFlow`. Die Compose-Ansicht `WeatherWidget` wählt ihre Stufe aus der Zellgröße.

**Tech Stack:** Kotlin, Jetpack Compose, kotlinx.serialization, OkHttp (schon da über coil-network-okhttp), `LocationManager` und `Geocoder` von Android (keine Play-Services-Location), JUnit 4.

**Spec:** `Meine Ablage/05 Projects/clearlauncher/docs/superpowers/specs/2026-12-11-wetter-widget-design.md`

**Code:** `C:\Users\localuser\code\clearlauncher`, Paket `eu.clearlauncher.app`. Pfade unten relativ zu `app/src/main/java/eu/clearlauncher/app/` bzw. `app/src/test/java/eu/clearlauncher/app/`.

## Global Constraints

- minSdk 31, targetSdk 37; keine neuen Bibliotheken
- Wetterdienst: MET Norway Locationforecast 2.0 compact, `https://api.met.no/weatherapi/locationforecast/2.0/compact?lat=..&lon=..`
- User-Agent: `clearlauncher/<versionName> github.com/Unharmed1613/clearlauncher`
- Koordinaten auf höchstens 4 Nachkommastellen; `Expires` beachten, sonst `If-Modified-Since` mit `Last-Modified`
- Neu abfragen beim Sichtbarwerden, wenn Daten älter als 30 Minuten (und `Expires` vorbei); „Stand HH:mm“ zeigen, wenn älter als 2 Stunden
- °C, 24-Stunden-Format, bis zu 7 Tage; Regenwahrscheinlichkeit nur ab 30 %
- Quellenangabe „Daten: MET Norway“ im Widget-Menü und unter „Über“
- Nur `ACCESS_COARSE_LOCATION`; ohne Recht gilt der feste Ort des Widgets
- Alle Texte für den Nutzer auf Deutsch

## Review Focus

- **Kein Internet beim ersten Platzieren:** das Widget zeigt „Keine Wetterdaten“ statt leer zu bleiben oder abzustürzen, und lädt beim nächsten Sichtbarwerden nach (Task 2).
- **Standortrecht verweigert und noch kein fester Ort:** das Widget zeigt „Ort wählen“ und Tippen öffnet die Einstellungen statt Google-Wetter (Task 5).
- **Ab 3 Zeilen, aber MET liefert nach Tag 3 nur 6-Stunden-Werte:** Tageshöchst/-tiefst müssen aus `next_6_hours` kommen, nicht nur aus Stundenwerten; ein Tag ohne Daten fällt weg (Task 1).
- **Mitternacht und Zeitzone:** Tage werden in der Zeitzone des Handys gebildet; „Heute“ beginnt mit der aktuellen Stunde, vergangene Stunden erscheinen nicht in der Stundenleiste (Task 1).
- **Alte Layout-Datei ohne neue Felder:** eine `layout.json` von vor dem Update lädt unverändert (Task 3).

---

### Task 1: Vorhersage-Modell und MET-Norway-Parser

**Files:**
- Create: `weather/Forecast.kt`, `weather/MetNorway.kt`
- Test: `weather/MetNorwayTest.kt`, Fixture `app/src/test/resources/met-compact.json` (eine echte, gekürzte Antwort: 30 Stundenwerte, dann 6-Stunden-Werte bis Tag 7)

**Interfaces:**
- Produces:
  - `enum class Sky { Clear, PartlyCloudy, Cloudy, Fog, Rain, Sleet, Snow, Thunder }`
  - `@Serializable data class Hour(val time: Long /*epoch ms*/, val tempC: Double, val sky: Sky, val night: Boolean, val rainChance: Int?)`
  - `@Serializable data class Day(val date: String /*ISO yyyy-MM-dd*/, val maxC: Double, val minC: Double, val sky: Sky, val rainChance: Int?)`
  - `@Serializable data class Forecast(val now: Hour, val hours: List<Hour>, val days: List<Day>)`
  - `object MetNorway { fun parse(body: String, zone: ZoneId, nowMillis: Long): Forecast; fun skyOf(symbolCode: String): Pair<Sky, Boolean /*night*/>; fun url(lat: Double, lon: Double): String }`
  - `fun conditionLabel(sky: Sky): String` (Deutsch: „Klar“, „Teils bewölkt“, „Bewölkt“, „Nebel“, „Regen“, „Schneeregen“, „Schnee“, „Gewitter“)

- [ ] **Step 1: Write the failing tests** in `MetNorwayTest`:
  - `skyOf("partlycloudy_night") == PartlyCloudy to true`, `skyOf("heavyrainshowersandthunder_day") == Thunder to false`, `skyOf("lightsleet") == Sleet to false`, `skyOf("fair_day") == PartlyCloudy to false`, `skyOf("clearsky_polartwilight") == Clear to false`
  - `url(52.520008, 13.404954)` endet auf `lat=52.52&lon=13.405` (4 Stellen, ohne Nullen am Ende)
  - Fixture, `now` = erste Zeit + 30 min: `forecast.hours.first().time` ist die erste volle Stunde nach `now`; `hours.size` ≥ 12
  - `forecast.days.size == 7`, `days[0].date` = heutiges Datum in `Europe/Berlin`; Tag 5 hat `maxC`/`minC` aus `next_6_hours.details.air_temperature_max/min`
  - `rainChance` ist `null`, wenn `probability_of_precipitation` fehlt
  - Ein Tag, für den keine Einträge existieren, fehlt in `days`

- [ ] **Step 2: Run** `./gradlew.bat :app:testDebugUnitTest --tests "*MetNorwayTest*"` → FAIL (nicht kompiliert)

- [ ] **Step 3: Implement** mit `kotlinx.serialization.json.Json { ignoreUnknownKeys = true }` auf eigene interne DTOs. `skyOf`: Suffix `_day`/`_night`/`_polartwilight` abtrennen; enthält `thunder` → Thunder; sonst `sleet` → Sleet, `snow` → Snow, `rain` → Rain, `fog` → Fog, `cloudy` → Cloudy, `partlycloudy`/`fair` → PartlyCloudy, `clearsky` → Clear. Tageswerte: max/min über alle Stundentemperaturen und alle `next_6_hours` max/min des Tages; Tages-`sky` = Symbol von 12:00 (sonst das nächstliegende); `rainChance` = Maximum des Tages.

- [ ] **Step 4: Run** → PASS

- [ ] **Step 5: Commit** `git commit -m "Parse MET Norway forecasts for the weather widget"`

### Task 2: WeatherRepository (Abruf, Cache, Aktualisierung)

**Files:**
- Create: `weather/WeatherRepository.kt`, `weather/WeatherPolicy.kt`
- Modify: `ClearLauncherApp.kt` (`LauncherModel` bekommt `val weather = WeatherRepository(app, scope)`)
- Test: `weather/WeatherPolicyTest.kt`

**Interfaces:**
- Consumes: `Forecast`, `MetNorway.parse/url` (Task 1)
- Produces:
  - `@Serializable data class Coord(val lat: Double, val lon: Double)` mit `fun key(): String` (gerundet auf 4 Stellen, z. B. `"52.52,13.405"`)
  - `@Serializable data class WeatherEntry(val forecast: Forecast, val fetchedAt: Long, val expiresAt: Long, val lastModified: String?, val placeName: String?)`
  - `object WeatherPolicy { const val MIN_AGE_MS = 30 * 60_000L; const val STALE_MS = 2 * 60 * 60_000L; fun shouldFetch(entry: WeatherEntry?, now: Long): Boolean; fun staleSince(entry: WeatherEntry, now: Long): Long? }`
  - `class WeatherRepository { val entries: StateFlow<Map<String, WeatherEntry>>; fun refresh(coord: Coord, placeName: String?) ; fun refreshAll(coords: List<Pair<Coord, String?>>) }`

- [ ] **Step 1: Write the failing tests** in `WeatherPolicyTest`:
  - `shouldFetch(null, now) == true`
  - Eintrag 10 min alt, `expiresAt` vorbei → `false`; 31 min alt, `expiresAt` in der Zukunft → `false`; 31 min alt, `expiresAt` vorbei → `true`
  - `staleSince` 90 min alt → `null`; 121 min alt → `fetchedAt`
  - `Coord(52.520008, 13.404954).key() == "52.52,13.405"`

- [ ] **Step 2: Run** `--tests "*WeatherPolicyTest*"` → FAIL

- [ ] **Step 3: Implement.** Eine `OkHttpClient`-Instanz; Header `User-Agent` wie in Global Constraints (`BuildConfig.VERSION_NAME`), `If-Modified-Since` wenn vorhanden. 200 → parsen und speichern; 304 → nur `fetchedAt`/`expiresAt` erneuern; Fehler/kein Netz → alten Eintrag behalten. `expiresAt` aus Header `Expires` (`HttpDate`), sonst `now + 30 min`. Speichern in `AtomicFile(filesDir/"weather.json")` als `Map<String, WeatherEntry>`; laden beim Start. Gleiche Coord nie parallel abrufen.

- [ ] **Step 4: Run** → PASS

- [ ] **Step 5: Commit** `git commit -m "Fetch and cache weather from MET Norway"`

### Task 3: Rastereintrag `BuiltinWidgetItem`

**Files:**
- Modify: `model/Layout.kt`, `model/LayoutOps.kt` (`withRect`, `addWidget`-Nachbar, `removeItem` unverändert)
- Test: `model/BuiltinWidgetTest.kt`

**Interfaces:**
- Produces:
  - `@Serializable sealed interface WeatherPlace { @SerialName("device") data object Device; @SerialName("fixed") data class Fixed(val name: String, val lat: Double, val lon: Double) }`
  - `@Serializable @SerialName("builtin") data class BuiltinWidgetItem(override val id: Long, override val rect: CellRect, val kind: BuiltinKind = BuiltinKind.Weather, val place: WeatherPlace = WeatherPlace.Device) : HomeItem`
  - `enum class BuiltinKind { Weather }` (später Uhr, Musik)
  - `fun Layout.addBuiltinWidget(kind: BuiltinKind, w: Int, h: Int, preferredPage: Int): Pair<Layout, Long>` (gleiche Platzsuche wie `addWidget`, gibt die neue id zurück)
  - `fun Layout.setWeatherPlace(itemId: Long, place: WeatherPlace): Layout`

- [ ] **Step 1: Write the failing tests:**
  - Eine `layout.json` als String von vor diesem Task (App, Ordner, Widget) lädt mit dem Json des `LayoutStore` und ergibt dieselben Items
  - `addBuiltinWidget(Weather, 4, 2, 0)` auf voller Seite 0 landet auf der nächsten Seite; Rundreise durch Json erhält `place = Fixed("Berlin", 52.52, 13.405)`
  - `resize` und `drop` (Home → HomeCell) funktionieren für `BuiltinWidgetItem` wie für `WidgetItem`
  - `setWeatherPlace` ändert nur das gemeinte Item

- [ ] **Step 2: Run** `--tests "*BuiltinWidgetTest*"` → FAIL
- [ ] **Step 3: Implement**; jede `when (item)`-Stelle (LayoutOps, Appearance.kt:279, LauncherScreen, Preview) um den neuen Fall ergänzen; in Preview reicht eine abgerundete halbdurchsichtige Fläche wie bei `WidgetPreview`
- [ ] **Step 4: Run** alle Unit-Tests → PASS
- [ ] **Step 5: Commit** `git commit -m "Add built-in widgets to the homescreen layout"`

### Task 4: Größenstufen

**Files:**
- Create: `weather/WeatherTier.kt`
- Test: `weather/WeatherTierTest.kt`

**Interfaces:**
- Produces: `sealed interface WeatherTier { data object Compact; data object Wide; data class Hours(val count: Int); data class Days(val count: Int) }` und `fun weatherTier(cellsW: Int, cellsH: Int, widthDp: Float, heightDp: Float): WeatherTier`

- [ ] **Step 1: Write the failing tests:**
  - `(2,1)` → `Compact`; `(1,1)` → `Compact`; `(3,1)` und `(4,1)` → `Wide`
  - `(4,2, 360f, 180f)` → `Hours(5)`; `(2,2, 180f, 180f)` → `Hours(2)` (n = (Breite − 32 dp Rand) / 64 dp Stundenspalte, höchstens 8)
  - `(4,3, 360f, 270f)` → `Days(n)` mit n = (Höhe − 84 dp Kopf) / 40 dp Zeile, höchstens 7, mindestens 1
  - `(4,8, 360f, 720f)` → `Days(7)`
- [ ] **Step 2: Run** → FAIL
- [ ] **Step 3: Implement** mit den Zahlen aus den Tests (Rand 32 dp, Kopf 84 dp, Tageszeile 40 dp, Stundenspalte 64 dp)
- [ ] **Step 4: Run** → PASS
- [ ] **Step 5: Commit** `git commit -m "Pick the weather widget's content by size"`

### Task 5: Ansicht, Gesten, Menü, Widget-Auswahl

**Files:**
- Create: `ui/WeatherWidget.kt`, `ui/WeatherSymbols.kt` (Linien-Icons als `ImageVector` je `Sky` und Tag/Nacht, im Stil von `ui/Symbols.kt`)
- Modify: `ui/LauncherScreen.kt` (Render-Fall, Langdruck-Ausschluss auch für `BuiltinWidgetItem`, `ResizeFrame` für beide Arten), `ui/Widgets.kt` (`ResizeFrame` nimmt `rect: CellRect, id: Long` statt `WidgetItem`; Gruppe „clearlauncher“ mit „Wetter“ ganz oben im `WidgetPicker`, Standardgröße 4 × 2), `ui/LauncherState.kt` (`MenuKind.Builtin(itemId: Long)`, `resizingWidgetId` gilt für beide), `ui/ItemMenu.kt` (Menü), `MainActivity.kt` (Platzieren)

**Interfaces:**
- Consumes: `WeatherRepository.entries`, `Coord`, `WeatherPolicy.staleSince`, `weatherTier`, `BuiltinWidgetItem`, `conditionLabel`
- Produces: `@Composable fun WeatherWidget(item: BuiltinWidgetItem, width: Dp, height: Dp, ui: LauncherUiState, drag: DragController)`; `LauncherActions.addBuiltinWidget(kind: BuiltinKind, page: Int)`; `LauncherActions.openWeather()`

- [ ] **Step 1: Ansicht bauen.** Hintergrund: `Modifier.glass(LocalGlass.current, RoundedCornerShape(24.dp), appearance.glass.kind)` wenn `glassActive`, sonst `Color.Black.copy(alpha = 0.35f)`; weiße Schrift. Stufen:
  - Compact: Symbol + „12°“
  - Wide: dazu Ort · Zustand, „↑15° ↓4°“
  - Hours(n): Wide-Kopf, darunter n Spalten „14“, Symbol, „13°“
  - Days(n): Wide-Kopf, darunter n Zeilen „Heute“/„Mo“, Symbol, „15° / 4°“, „· 80 %“ nur ab 30 %
  - Ohne Daten: „Keine Wetterdaten“; ohne Ort: „Ort wählen“; alt: kleine Zeile „Stand 14:05“
- [ ] **Step 2: Gesten** mit `Modifier.itemGestures`: Tap → `actions.openWeather()` (Intent `https://www.google.com/search?q=wetter` in der Google-App, sonst Browser) bzw. bei „Ort wählen“ die Einstellungen; Langdruck → `ui.resizingWidgetId = item.id`, `ui.menu = MenuRequest(bounds, MenuKind.Builtin(item.id))`; Ziehen → `drag.start(DragSource.Home(id), DragVisual.Widget(bitmap), …)` mit Bitmap aus `rememberGraphicsLayer().toImageBitmap()`
- [ ] **Step 3: Menü** `MenuKind.Builtin`: Kopf „Wetter“, „Einstellungen“ (öffnet Task 6), rot „Entfernen“; darunter klein „Daten: MET Norway“
- [ ] **Step 4: Widget-Auswahl und Platzieren:** Tippen auf „Wetter“ → `store.update { addBuiltinWidget(...) }`, dann wenn kein Standortrecht: Rechte-Abfrage (Task 6)
- [ ] **Step 5: Aktualisieren:** in `MainActivity.onStart` und bei Seitenwechsel `model.weather.refreshAll(...)` für alle Wetter-Items (Ort aus `place`)
- [ ] **Step 6: Build und Handy-Test:** `./gradlew.bat :app:testDebugUnitTest` grün, dann `installRelease`; auf dem Handy jede Stufe (2×1, 4×1, 4×2, 4×4) ansehen, verschieben, Größe ändern, entfernen
- [ ] **Step 7: Commit** `git commit -m "Show the built-in weather widget on the homescreen"`

### Task 6: Standort und Einstellungen des Widgets

**Files:**
- Create: `weather/LocationSource.kt`, `ui/WeatherSettingsSheet.kt`
- Modify: `AndroidManifest.xml` (`ACCESS_COARSE_LOCATION`), `MainActivity.kt` (Rechte-Abfrage über `ActivityResultContracts.RequestPermission`), `settings/SettingsActivity.kt` (unter „Über“: „Wetterdaten: MET Norway (CC BY 4.0)“, Link auf `https://www.met.no/en/free-meteorological-data`)

**Interfaces:**
- Produces:
  - `class LocationSource(context) { fun hasPermission(): Boolean; suspend fun current(): Coord?; suspend fun nameOf(coord: Coord): String?; suspend fun search(query: String): List<WeatherPlace.Fixed> }`
  - `LauncherActions.requestLocation(onResult: (Boolean) -> Unit)`
  - `@Composable fun WeatherSettingsSheet(item: BuiltinWidgetItem, onDismiss: () -> Unit)`

- [ ] **Step 1: LocationSource.** `LocationManager.getLastKnownLocation(NETWORK_PROVIDER)`, sonst `getCurrentLocation(NETWORK_PROVIDER, …)` mit 10 s Zeitlimit; Ortsname über `Geocoder.getFromLocation` (ab API 33 mit Listener, darunter auf `Dispatchers.IO`), `locality` oder `subAdminArea`; Suche über `Geocoder.getFromLocationName(query, 5)`
- [ ] **Step 2: Sheet** (`ModalBottomSheet` wie `WidgetPicker`): Titel „Wetter“; Auswahl „Aktueller Standort“ (bei fehlendem Recht mit Knopf „Erlauben“) oder „Fester Ort“ mit Suchfeld und Trefferliste; Auswahl → `setWeatherPlace` und `weather.refresh`
- [ ] **Step 3: Device-Ort in Task 5 auflösen:** `place == Device` und Recht da → `LocationSource.current()`; ohne Recht → „Ort wählen“
- [ ] **Step 4: Build, installRelease, Handy-Test:** Recht verweigern → „Ort wählen“ → festen Ort „Hamburg“ wählen → Wetter erscheint; Recht erteilen → Standort-Wetter mit Ortsname; Flugmodus → alte Daten bleiben
- [ ] **Step 5: Commit** `git commit -m "Let the weather widget use the location or a fixed place"`

### Task 7: Dokumentation

**Files (Drive-Ordner):** `changelog.md` (Unveröffentlicht), `funktionen.md` (neuer Abschnitt „Eingebaute Widgets“ unter Widgets), `entscheidungen.md` (MET Norway statt Open-Meteo wegen möglichem Pro-Kauf; eigener Rastereintrag), `clearlauncher.md` (Wetter-Widget als gebaut markieren)

- [ ] **Step 1:** Einträge schreiben
- [ ] **Step 2:** Code-Repo committen (nur auf Wunsch pushen)
