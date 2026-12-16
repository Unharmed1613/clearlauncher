# Hintergrund-Bereich mit Unsplash – Umsetzungsplan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Einstellungsbereich „Hintergrund“, der Hochformat-Fotos aus dem Unsplash-Thema „Wallpapers“ vorschlägt und eins als Hintergrund für Start-, Sperrbildschirm oder beide setzt.

**Architecture:** `data/Unsplash.kt` baut die URLs, parst die Antworten und ruft die API (OkHttp, kommt mit Coil ohnehin mit). `data/WallpaperSetter.kt` meldet den Download, lädt das Foto und setzt es per `WallpaperManager`. `settings/WallpaperSettings.kt` zeigt Raster, Vollbild und Zielauswahl als neuer `Screen.Wallpaper` in `SettingsActivity`.

**Tech Stack:** Kotlin, Compose/Material 3, Coil 3.7.0 (`coil-compose`, `coil-network-okhttp`), kotlinx.serialization, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-11-hintergrund-unsplash-design.md`

**Code:** `C:\Users\localuser\code\clearlauncher` (nicht im Drive-Ordner).

## Global Constraints

- Schlüssel: `unsplash.accessKey` in `local.properties`, nie im Repo; im Code nur `BuildConfig.UNSPLASH_ACCESS_KEY` (leer, wenn nicht gesetzt)
- Header bei jeder API-Anfrage: `Authorization: Client-ID <key>`, `Accept-Version: v1`
- Liste: `https://api.unsplash.com/topics/wallpapers/photos?orientation=portrait&order_by=latest&per_page=30&page=N`
- Nennung: „Foto von *Name* auf Unsplash“, Name → `user.links.html`, „Unsplash“ → `https://unsplash.com`, beide mit `?utm_source=clearlauncher&utm_medium=referral`
- Vor jedem Setzen `links.download_location` mit Schlüssel abrufen
- Berechtigungen: `INTERNET`, `SET_WALLPAPER`
- Texte deutsch, keine Suche, kein Querformat

## Review Focus

1. Schlüssel fehlt → Hinweis „Unsplash-Schlüssel fehlt“ statt Absturz oder leerer Seite (Test in Task 1: `UnsplashClient` liefert `UnsplashResult.NoKey`)
2. Limit erreicht (HTTP 403 mit `X-Ratelimit-Remaining: 0`, oder 429) → Hinweis „Unsplash-Limit erreicht, später noch einmal versuchen“ (Test in Task 1: `resultFor(403, remaining = "0")`)
3. Kein Internet / Zeitüberschreitung → Hinweis mit „Erneut versuchen“ (Test in Task 1: `resultFor` bei Ausnahme → `Offline`)
4. Setzen schlägt fehl (Download bricht ab) → Meldung, alter Hintergrund bleibt (Task 2 fängt Ausnahmen, gibt `false` zurück)
5. Antwort mit fehlenden optionalen Feldern (`color`, `description`, `user.links`) → wird trotzdem angezeigt (Test in Task 1: Parsen mit `ignoreUnknownKeys` und Standardwerten)

---

### Task 1: Unsplash-Daten und Abfrage

**Files:**
- Modify: `app/build.gradle.kts` (BuildConfig an, Feld aus `local.properties`, Coil-Abhängigkeiten)
- Modify: `app/src/main/AndroidManifest.xml` (`INTERNET`, `SET_WALLPAPER`)
- Create: `app/src/main/java/eu/clearlauncher/app/data/Unsplash.kt`
- Test: `app/src/test/java/eu/clearlauncher/app/UnsplashTest.kt`

**Interfaces:**
- Produces:
  - `@Serializable data class UnsplashPhoto(id: String, width: Int, height: Int, color: String = "#808080", urls: Urls, links: Links, user: User)` mit `Urls(raw, full, regular, small)`, `Links(html, download_location)`, `User(name: String, links: UserLinks = UserLinks())`, `UserLinks(html: String = "https://unsplash.com")`
  - `object Unsplash { fun pageUrl(page: Int): String; fun parsePage(json: String): List<UnsplashPhoto>; fun withReferral(url: String): String; fun wallpaperUrl(photo: UnsplashPhoto, widthPx: Int): String }`
  - `sealed interface UnsplashResult { data class Page(val photos: List<UnsplashPhoto>) ; data object NoKey; data object RateLimited; data object Offline; data class Failed(val code: Int) }`
  - `fun resultFor(code: Int, remaining: String?, body: String?): UnsplashResult` (reine Funktion für Tests)
  - `class UnsplashClient(key: String, http: OkHttpClient) { suspend fun page(page: Int): UnsplashResult; suspend fun reportDownload(photo: UnsplashPhoto) }`

- [ ] **Step 1: Tests schreiben** – `pageUrl(2)` gleicht der URL aus den Constraints mit `page=2`; `parsePage` einer gespeicherten Beispielantwort (2 Fotos, eins ohne `color` und `user.links`) liefert 2 Fotos, Name und Standardwerte stimmen; `withReferral("https://unsplash.com/@a")` hängt `?utm_source=clearlauncher&utm_medium=referral` an, bei vorhandenem `?` mit `&`; `wallpaperUrl` hängt `&w=1080&fm=jpg&q=90` an `urls.raw`; `resultFor(200, …, body)` → `Page`, `resultFor(403, "0", …)` → `RateLimited`, `resultFor(429, null, …)` → `RateLimited`, `resultFor(500, …)` → `Failed(500)`; `UnsplashClient("", …).page(1)` → `NoKey`
- [ ] **Step 2: Laufen lassen, schlägt fehl** – `./gradlew.bat testDebugUnitTest --tests "*UnsplashTest*"`
- [ ] **Step 3: Umsetzen** – Gradle: `buildFeatures.buildConfig = true`, `buildConfigField("String", "UNSPLASH_ACCESS_KEY", "\"$key\"")` aus `local.properties` (fehlend → `""`), `io.coil-kt.coil3:coil-compose:3.7.0` und `coil-network-okhttp:3.7.0`. `UnsplashClient` nutzt OkHttp auf `Dispatchers.IO`; `IOException` → `Offline`
- [ ] **Step 4: Tests grün**
- [ ] **Step 5: Commit** – „Add Unsplash client for wallpaper suggestions“

### Task 2: Hintergrund setzen

**Files:**
- Create: `app/src/main/java/eu/clearlauncher/app/data/WallpaperSetter.kt`
- Test: `app/src/test/java/eu/clearlauncher/app/WallpaperTargetTest.kt`

**Interfaces:**
- Consumes: `UnsplashClient.reportDownload`, `Unsplash.wallpaperUrl`
- Produces: `enum class WallpaperTarget(val label: String) { Home("Startbildschirm"), Lock("Sperrbildschirm"), Both("Beides") }` mit `val flags: Int` (`FLAG_SYSTEM`, `FLAG_LOCK`, beide verodert); `suspend fun setUnsplashWallpaper(context: Context, client: UnsplashClient, photo: UnsplashPhoto, target: WallpaperTarget): Boolean`

- [ ] **Step 1: Test** – `Home.flags == 1`, `Lock.flags == 2`, `Both.flags == 3`
- [ ] **Step 2: Rot**
- [ ] **Step 3: Umsetzen** – erst `reportDownload`, dann Bild mit Bildschirmbreite laden und `WallpaperManager.setStream(stream, null, true, target.flags)`; jede Ausnahme → `false`
- [ ] **Step 4: Grün**
- [ ] **Step 5: Commit** – „Set an Unsplash photo as wallpaper“

### Task 3: Bereich „Hintergrund“ in den Einstellungen

**Files:**
- Create: `app/src/main/java/eu/clearlauncher/app/settings/WallpaperSettings.kt`
- Modify: `app/src/main/java/eu/clearlauncher/app/settings/SettingsActivity.kt` (`Screen.Wallpaper("Hintergrund")`, `back()`, Eintrag oben in `MainSettings`, Intent-Extra `EXTRA_SCREEN = "screen"` mit Wert `"wallpaper"` öffnet direkt diesen Screen)

**Interfaces:**
- Consumes: Task 1 und 2
- Produces: `@Composable fun WallpaperSettings(padding: PaddingValues, client: UnsplashClient, onOtherWallpapers: () -> Unit)`; `SettingsActivity.EXTRA_SCREEN`

- [ ] **Step 1: Umsetzen** – oben Zeile „Andere Hintergründe“ (öffnet `Intent.createChooser(Intent(ACTION_SET_WALLPAPER), "Hintergrund")`); darunter `LazyVerticalGrid` mit 2 Spalten, Kacheln im Seitenverhältnis des Fotos (höchstens 9:16), `AsyncImage(urls.small)` auf Platzhalterfarbe `color`, Name des Fotografen klein unten; lädt die nächste Seite, wenn das Ende auf 6 Kacheln nah ist; Zustände `NoKey`/`RateLimited`/`Offline`/`Failed` als Hinweis mit „Erneut versuchen“ (außer `NoKey`). Antippen → Vollbild (`AsyncImage(urls.regular)`, `ContentScale.Crop`), unten Nennungszeile mit Links (`LinkAnnotation.Url`) und Knopf „Als Hintergrund festlegen“ → Dialog mit den drei `WallpaperTarget`-Optionen → Fortschritt im Knopf → Toast „Hintergrund festgelegt“ bzw. „Hintergrund konnte nicht festgelegt werden“. Zurück schließt erst das Vollbild. Geladene Seiten in einem `ViewModel`-freien `remember`-Zustand der Activity halten, damit Vollbild hin und zurück nicht neu lädt.
- [ ] **Step 2: Bauen** – `./gradlew.bat assembleRelease` ohne Fehler
- [ ] **Step 3: Commit** – „Add the wallpaper settings with Unsplash suggestions“

### Task 4: Langer Druck → „Hintergrund“ öffnet den Bereich

**Files:**
- Modify: `app/src/main/java/eu/clearlauncher/app/data/AppRepository.kt` (`fun openSettings(screen: String? = null)` setzt `EXTRA_SCREEN`)
- Modify: `app/src/main/java/eu/clearlauncher/app/MainActivity.kt:301` (`openWallpaperPicker()` → `model.apps.openSettings("wallpaper")`)

- [ ] **Step 1: Umsetzen**
- [ ] **Step 2: Aufs Handy** – adb-Gerät suchen, `ANDROID_SERIAL=<gerät> ./gradlew.bat installRelease`; prüfen: Einstellungen oben „Hintergrund“, Raster lädt und scrollt nach, Vollbild mit Nennung, Setzen für jedes Ziel, langer Druck → „Hintergrund“ landet im Bereich
- [ ] **Step 3: Commit** – „Open the wallpaper settings from the homescreen menu“

### Task 5: Dokumente

- [ ] `changelog.md` (Unveröffentlicht → Neu/Geändert), `funktionen.md` (Abschnitt Einstellungen + Homescreen-Menü), `entscheidungen.md` (Abschnitt „Hintergrund mit Unsplash“ mit Timos Entscheidungen), `clearlauncher.md` (umgesetzte Punkte der Unsplash-Wunschliste markieren)
