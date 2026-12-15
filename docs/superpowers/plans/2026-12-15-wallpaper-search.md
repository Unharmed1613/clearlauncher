# Unsplash-Suche im Hintergrund-Menü – Umsetzungsplan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Freitextsuche nach Unsplash-Fotos im Hintergrund-Menü, deren Treffer im vorhandenen Raster landen. Sichtbar zunächst nur in Debug und `playTest`.

**Architecture:** `website/wallpapers.php` bekommt neben `?topic=` den Zugang `?search=…&page=…&lang=…`. Er fragt Unsplash `/search/photos` ab, kürzt die Antwort mit dem vorhandenen `slim()` und hebt sie 6 Stunden unter einem Hash auf. In der App lädt `WallpaperFeed` künftig eine `WallpaperSource` (Kategorie oder Suche). `WallpaperBrowser` hält höchstens eine Suche. Die Kopfzeile der Einstellungen bekommt eine Lupe, die sie zum Suchfeld macht, geschaltet über `BuildConfig.WALLPAPER_SEARCH`.

**Tech Stack:** Kotlin, Jetpack Compose (Material 3), OkHttp, kotlinx.serialization, JUnit 4; PHP 8.4 auf Hetzner, Test mit Node (`wallpapertest.mjs`).

**Spec:** `docs/superpowers/specs/2026-12-15-wallpaper-search-design.md`

## Global Constraints

- Code nur in der Worktree `C:\Users\localuser\code\clearlauncher-wallpaper-search` (Branch `wallpaper-search`), nie im Haupt-Checkout den Branch wechseln.
- Website-Dateien liegen in `C:\Users\localuser\Meine Ablage\05 Projects\clearlauncher\website` (kein Git, Drive ist die Sicherung).
- Begriff: getrimmt, Leerraum zu einem Leerzeichen zusammengezogen, kleingeschrieben, 1–60 Zeichen.
- Unsplash-Abfrage genau: `/search/photos?query=<Begriff>&orientation=portrait&content_filter=high&per_page=30&page=N` plus `&lang=xx`, wenn eine Sprache mitkam.
- Höchstens 10 Seiten je Begriff (`SEARCH_PAGES = 10`), danach liefert der Server `[]`.
- Cache 6 Stunden (`FRESH`), Dateiname `search-<sha256(lang + "\n" + Begriff + "\n" + Seite)>.json`. Der Klartext-Begriff steht nie in einem Dateinamen und nie in `error.log`.
- Schalter `WALLPAPER_SEARCH`: `true` in `all` und `playTest`, `false` in `release` (und damit `play`).
- Texte in allen 15 Sprachordnern unter `app/src/main/res/values*`.
- Hetzner: erst alles lokal testen, dann **ein** Deploy, danach nur eine einzelne Prüfanfrage, keine Schleifen. Bei Zeitüberschreitung sofort aufhören und Bescheid geben.
- Nach jeder Änderung `changelog.md` und `funktionen.md` im Drive-Projektordner nachführen.

## Review Focus

1. Ein Begriff mit Umlauten, `&`, `#`, `/` oder Emoji („Straße & Meer 🌊“) muss korrekt kodiert ankommen und darf weder die URL noch den Cache-Namen kaputt machen. → Test in Task 1 und Task 2.
2. Dieselbe Suche mit anderer Schreibweise („ Berge “, „BERGE“) darf Unsplash nicht ein zweites Mal kosten. → Test in Task 1.
3. Eine Suche ohne Treffer muss „Keine Fotos zu …“ zeigen und darf weder endlos laden noch einfach leer bleiben. → Test in Task 3 (`end` und leere Liste).
4. Zurück bei offener Suche schließt erst die Suche und nicht gleich das Hintergrund-Menü. Im Vollbild-Foto führt Zurück zurück zu den Treffern. → Prüfung auf dem Handy in Task 5.
5. Wer nach einer Suche eine Kategorie öffnet, sieht deren Fotos dort, wo er sie verlassen hat, ohne neues Laden. → Test in Task 3.

---

### Task 1: Suchzugang in `wallpapers.php`

**Files:**
- Modify: `website/wallpapers.php` (Kopfkommentar, Konstanten, `slim()`, Prüfung der Eingaben, neuer Zweig vor dem Themen-Zweig)
- Test: `website/.code/wallpapertest.mjs`

**Interfaces:**
- Produces: `GET /wallpapers.php?search=<Begriff>&page=<1–9999>[&lang=<a-z{2}>]` → 200 mit derselben JSON-Liste wie `?topic=`; `[]` ab Seite 11; 404 bei ungültigem Begriff, ungültiger Seite oder Sprache; 429/502/503 wie bisher.

- [ ] **Step 1: Tests in `wallpapertest.mjs` ergänzen** (im `try`-Block nach den Themen-Tests, gleicher `test()`-Stil). Das nachgestellte Unsplash antwortet auf `/search/photos` mit `{ total: 1, total_pages: 1, results: [photo('abc-DEF_123')] }`:
  - `fresh(); r = await get('?search=' + encodeURIComponent(' Straße  &  MEER 🌊 ') + '&page=1&lang=de')` → `asked[0].url === '/search/photos?query=stra%C3%9Fe+%26+meer+%F0%9F%8C%8A&orientation=portrait&content_filter=high&per_page=30&page=1&lang=de'`, `r.json[0].id === 'abc-DEF_123'`, `r.json[0].links.download_location` zeigt auf `${SITE}/wallpapers.php?download=abc-DEF_123…`
  - Gleich danach `get('?search=stra%C3%9Fe+%26+meer+%F0%9F%8C%8A&page=1&lang=de')` → 200, `asked.length === 1` (aus dem Cache)
  - `fs.readdirSync(cache).every((f) => !/stra|meer/i.test(f))` und es gibt genau eine Datei `^search-[0-9a-f]{64}\.json$`
  - ohne `lang`: `get('?search=berge&page=2')` → URL endet auf `&page=2` ohne `lang`
  - `get('?search=berge&page=11')` → 200, `r.text === '[]'`, keine neue Abfrage
  - 404 ohne Abfrage für: `?search=&page=1`, `?search=%20%20&page=1`, `?search=` + 61×`a` + `&page=1`, `?search=berge`, `?search=berge&page=0`, `?search=berge&page=1&lang=deu`, `?search=a%00b&page=1`
  - Unsplash antwortet 500 → `fresh(); reply = () => [500, {}]; get('?search=geheimwort&page=1')` → 502, und `data/error.log` enthält nicht `geheimwort`
  - Unsplash antwortet 429 → Antwort 429; die nächste Suche innerhalb der Pause fragt nicht ab

- [ ] **Step 2: Test laufen lassen, er muss scheitern**
  Run: `cd "C:\Users\localuser\Meine Ablage\05 Projects\clearlauncher\website\.code"; node wallpapertest.mjs`
  Expected: die neuen Zeilen `PROBLEM …`, die alten `OK`

- [ ] **Step 3: `wallpapers.php` erweitern**
  - `const SEARCH_PAGES = 10;`
  - `slim()` nimmt künftig `mixed $photos` (schon dekodiert) statt `string $body`. Der Themen-Zweig übergibt `json_decode($body, true)`, der Such-Zweig `json_decode($body, true)['results'] ?? null`.
  - Begriff normalisieren: `mb_strtolower(trim(preg_replace('~\s+~u', ' ', $q)))`. Ungültig (→ 404) bei ungültigem UTF-8, Steuerzeichen `~[\x00-\x1F\x7F]~` (nicht `\p{C}`, das träfe den Verbinder in Emoji wie 👨‍👩‍👧), Länge 0 oder über 60 (`mb_strlen`). `lang` leer oder `~^[a-z]{2}$~D`.
  - Seite > `SEARCH_PAGES` → `answer(200, '[]')` vor jeder Abfrage.
  - Cache, Sperre und „lieber alte Liste als keine“ wie im Themen-Zweig, Dateiname nach Global Constraints. Die Abfrage-URL baut `http_build_query` (ergibt `+` für Leerzeichen, wie im Test erwartet).
  - Kopfkommentar um die Zeile `?search=berge&page=1&lang=de` ergänzen.

- [ ] **Step 4: Test laufen lassen, alles grün**
  Run: wie Step 2. Expected: nur `OK`-Zeilen, Exit-Code 0

- [ ] **Step 5: Kein Commit** (Website liegt nicht in Git). Nicht deployen, das passiert in Task 6.

---

### Task 2: Such-URL und Begriff in der App

**Files:**
- Modify: `app/src/main/java/eu/clearlauncher/app/data/Unsplash.kt`
- Test: `app/src/test/java/eu/clearlauncher/app/data/UnsplashTest.kt`

**Interfaces:**
- Produces:
  - `sealed interface WallpaperSource { data class Topic(val category: WallpaperCategory) : WallpaperSource; data class Search(val query: String, val lang: String) : WallpaperSource }`
  - `Unsplash.MAX_QUERY = 60`
  - `Unsplash.normalizeQuery(text: String): String?`: getrimmt, Leerraum zusammengezogen, `lowercase(Locale.ROOT)`; `null`, wenn leer oder länger als 60
  - `Unsplash.searchLanguage(locale: Locale): String`: `locale.language` mit `"in"` → `"id"`, `"iw"` → `"he"`; leer, wenn nicht zwei Buchstaben
  - `Unsplash.searchUrl(query: String, page: Int, lang: String): String` (über `HttpUrl.Builder`, `lang` nur, wenn nicht leer)
  - `Unsplash.pageUrl(source: WallpaperSource, page: Int): String`: verteilt auf die vorhandene `pageUrl(category, page)` oder `searchUrl`
  - `UnsplashClient.page(source: WallpaperSource, page: Int): UnsplashResult` ersetzt `page(category, page)`

- [ ] **Step 1: Tests schreiben**

```kotlin
@Test fun searchUrlEncodesTheTerm() = assertEquals(
    "https://clearlauncher.eu/wallpapers.php?search=stra%C3%9Fe%20%26%20meer%20%F0%9F%8C%8A&page=1&lang=de",
    Unsplash.searchUrl("straße & meer 🌊", 1, "de"),
)
@Test fun searchUrlWithoutLanguage() = assertEquals(
    "https://clearlauncher.eu/wallpapers.php?search=berge&page=3", Unsplash.searchUrl("berge", 3, ""),
)
@Test fun queryIsNormalized() {
    assertEquals("berge am meer", Unsplash.normalizeQuery("  Berge\n am   MEER "))
    assertEquals(null, Unsplash.normalizeQuery("   "))
    assertEquals(null, Unsplash.normalizeQuery("a".repeat(61)))
    assertEquals("a".repeat(60), Unsplash.normalizeQuery("a".repeat(60)))
}
@Test fun languageForUnsplash() {
    assertEquals("de", Unsplash.searchLanguage(Locale.GERMANY))
    assertEquals("id", Unsplash.searchLanguage(Locale("in", "ID")))
    assertEquals("zh", Unsplash.searchLanguage(Locale.forLanguageTag("zh-Hant")))
}
@Test fun sourceUrls() {
    assertEquals(Unsplash.pageUrl(WallpaperCategory.Nature, 2), Unsplash.pageUrl(WallpaperSource.Topic(WallpaperCategory.Nature), 2))
    assertEquals(Unsplash.searchUrl("berge", 2, "de"), Unsplash.pageUrl(WallpaperSource.Search("berge", "de"), 2))
}
```

  Hinweis: Ob OkHttp das Leerzeichen als `%20` oder `+` kodiert, legt `addQueryParameter` fest (`%20`). PHP versteht beides, und der Server normalisiert ohnehin.

- [ ] **Step 2: Tests laufen lassen, sie müssen scheitern**
  Run: `cd C:\Users\localuser\code\clearlauncher-wallpaper-search; .\gradlew testDebugUnitTest --tests "eu.clearlauncher.app.data.UnsplashTest"`
  Expected: FAIL, Kompilierfehler (`searchUrl` unbekannt)

- [ ] **Step 3: Implementieren** wie unter Interfaces. Die vorhandenen Aufrufer von `client.page(category, …)` (`WallpaperFeed`) auf `WallpaperSource.Topic(category)` umstellen, damit alles kompiliert.

- [ ] **Step 4: Alle Unit-Tests laufen lassen**
  Run: `.\gradlew testDebugUnitTest`. Expected: BUILD SUCCESSFUL

- [ ] **Step 5: Commit**
  `git add -A app/src; git commit -m "Build Unsplash search URLs and normalize search terms"`

---

### Task 3: Suche im `WallpaperBrowser`

**Files:**
- Modify: `app/src/main/java/eu/clearlauncher/app/settings/WallpaperSettings.kt` (nur `WallpaperFeed` und `WallpaperBrowser`)
- Test: `app/src/test/java/eu/clearlauncher/app/settings/WallpaperBrowserTest.kt`

**Interfaces:**
- Consumes: `WallpaperSource`, `UnsplashClient.page(source, page)` aus Task 2
- Produces:
  - `class WallpaperFeed(client: UnsplashClient, val source: WallpaperSource)`. Feste Liste (nichts zu laden), wenn `source` ein `Topic` ohne `topic` ist.
  - `WallpaperBrowser.searching: Boolean` (State): Suchfeld offen
  - `WallpaperBrowser.query: String` (State): Text im Feld
  - `WallpaperBrowser.search: WallpaperFeed?` (State): laufende Suche
  - `WallpaperBrowser.feed`: `search ?: feeds[category]`
  - `fun openSearch()`, `fun closeSearch()` (setzt `searching = false`, `query = ""`, `search = null`)
  - `fun submitSearch(lang: String): Boolean`: normalisiert `query`; `false`, wenn ungültig. Ist der Begriff gleich dem laufenden, bleibt die Suche, sonst gibt es einen neuen Feed. Liefert `true`, wenn es etwas zu zeigen gibt.

- [ ] **Step 1: Tests schreiben.** Der Interceptor im Test antwortet zusätzlich auf `search` (Query-Parameter `search` statt `topic`): bei `"nichts"` mit `[]`, sonst wie bei Themen, mit Ids `"<search>-tall"` usw. In `asked` wird `"search:<begriff>"` eingetragen.
  - `searchShowsOnlyPortraitHits`: `query = " Berge "`, `submitSearch("de")` → `true`; `feed.loadMore()` → `ids() == listOf("berge-tall")`, `asked.last() == "search:berge"`
  - `sameSearchAgainDoesNotLoadAgain`: zweimal `submitSearch` mit „Berge“ und „BERGE“ → `asked.count { it.startsWith("search:") } == 1` nach je einem `loadMore()`
  - `emptySearchEnds`: „nichts“ → nach `loadMore()` `feed.photos` leer, `feed.end == true`, `feed.problem == null`
  - `blankSearchIsIgnored`: `query = "  "` → `submitSearch` liefert `false`, `search == null`
  - `closingSearchKeepsTheCategory`: Kategorie `Nature` laden, suchen, `closeSearch()` → `category == Nature`, `ids()` wie vor der Suche, kein neues `asked` für `nature`

- [ ] **Step 2: Laufen lassen, sie müssen scheitern**
  Run: `.\gradlew testDebugUnitTest --tests "eu.clearlauncher.app.settings.WallpaperBrowserTest"`. Expected: FAIL (Kompilierfehler)

- [ ] **Step 3: Implementieren** wie unter Interfaces; der Filter auf Hochformat und gegen kuratierte Doppelte gilt auch für Suchtreffer.

- [ ] **Step 4: Alle Unit-Tests laufen lassen.** Expected: BUILD SUCCESSFUL

- [ ] **Step 5: Commit** `git commit -am "Let the wallpaper browser hold one search"`

---

### Task 4: Lupe, Suchfeld und Texte

**Files:**
- Modify: `app/build.gradle.kts` (`buildTypes`)
- Modify: `app/src/main/java/eu/clearlauncher/app/settings/SettingsActivity.kt` (`ListScreen` um Parameter erweitern, Zweig `Screen.Wallpaper`, BackHandler)
- Modify: `app/src/main/java/eu/clearlauncher/app/settings/WallpaperSettings.kt` (Raster: Chips und kuratierte Fotos aus, solange `browser.searching`; Hinweis bei leeren Treffern; neue `@Composable fun WallpaperSearchBar(browser: WallpaperBrowser, scope: CoroutineScope)`)
- Modify: `app/src/main/res/values*/strings.xml` (15 Dateien)

**Interfaces:**
- Consumes: `WallpaperBrowser.searching/query/search/openSearch/closeSearch/submitSearch` aus Task 3, `Unsplash.searchLanguage`, `Unsplash.MAX_QUERY` aus Task 2
- Produces: `BuildConfig.WALLPAPER_SEARCH`; `ListScreen(screen, actions: @Composable RowScope.() -> Unit = {}, bar: (@Composable () -> Unit)? = null, content)`. Ist `bar` gesetzt, zeigt `ListScreen` statt der großen Kopfzeile eine feste `TopAppBar`, deren Titel `bar` ist und die einen Zurück-Pfeil hat, der `browser.closeSearch()` aufruft.

- [ ] **Step 1: Schalter.** In `all { … }` `buildConfigField("boolean", "WALLPAPER_SEARCH", "true")` mit einem Kommentar (erst nach der Production-Freigabe von Unsplash überall `true`), in `release` `"false"`, in `playTest` `"true"`.

- [ ] **Step 2: Texte** in `values/strings.xml` und `values-de/strings.xml` wörtlich, in den übrigen 13 übersetzt:
  - `wallpaper_search`: „Search photos“ / „Fotos suchen“ (Hinweis im Feld und Beschreibung der Lupe)
  - `wallpaper_search_close`: „Close search“ / „Suche schließen“
  - `wallpaper_search_none`: „No photos for “%1$s”“ / „Keine Fotos zu „%1$s““

- [ ] **Step 3: Kopfzeile.** Im Zweig `Screen.Wallpaper` (ohne `selected`): `actions` zeigt die Lupe (`Icons.Default.Search`), wenn `BuildConfig.WALLPAPER_SEARCH && !browser.searching`. `bar` ist gesetzt, solange `browser.searching`. `WallpaperSearchBar` ist ein einzeiliges `TextField` ohne Rahmen mit dem Hinweis `wallpaper_search`, höchstens `MAX_QUERY` Zeichen, `ImeAction.Search`, Fokus und Tastatur beim Öffnen, rechts ✕ (`wallpaper_search_close`: leert das Feld, ist es schon leer, schließt es die Suche). Bei Suchen ruft es `submitSearch(Unsplash.searchLanguage(Locale.getDefault()))` auf, blendet bei `true` die Tastatur aus und scrollt das Raster an den Anfang der Fotos.

- [ ] **Step 4: Zurück.** Direkt nach dem vorhandenen `BackHandler(screen != Screen.Main)` ein zweites `BackHandler(screen == Screen.Wallpaper && wallpapers.selected == null && wallpapers.searching) { wallpapers.closeSearch() }`. Der später registrierte Handler hat Vorrang.

- [ ] **Step 5: Raster.** Solange `browser.searching` gilt: kein `stickyHeader` mit Chips, keine kuratierten Fotos. Ist `feed.end && feed.photos.isEmpty() && feed.problem == null && browser.search != null`, steht im Fußbereich `wallpaper_search_none` mit dem Begriff.

- [ ] **Step 6: Bauen und Tests**
  Run: `.\gradlew testDebugUnitTest assemblePlayTest assemblePlay`. Expected: BUILD SUCCESSFUL. Danach mit `grep` prüfen, dass `WALLPAPER_SEARCH = false` in `app/build/generated/source/buildConfig/play/**/BuildConfig.java` steht und `true` in `…/playTest/…`.

- [ ] **Step 7: Commit** `git commit -am "Search Unsplash from the wallpaper settings (test app only)"`

---

### Task 5: Dokumente nachführen

**Files:**
- Modify: `C:\Users\localuser\Meine Ablage\05 Projects\clearlauncher\changelog.md`, `funktionen.md`, `clearlauncher.md` (Abschnitt „Hintergrundbilder aus Unsplash“: Suche gebaut am 15.12.2026, nur Test-App bis zur Freigabe; „Offen“ ohne „Suche“, dafür „Production-Antrag“)
- Modify: `website/app-privacy.html`, Abschnitt „Wallpapers“, ein Absatz nach dem ersten:
  > If you search for photos, the app sends your search term and your phone's language to clearlauncher.eu, which passes them on to Unsplash without your IP address. My server keeps the results for six hours under a coded name instead of the search term and does not log search terms.

  Der Absatz stimmt für alte Versionen ohne Suche und für neue Versionen mit Suche.

- [ ] **Step 1: Texte einfügen** (changelog im Stil der vorhandenen Einträge: was der Nutzer sieht, „nur in der Test-App“)
- [ ] **Step 2: Website-Prüfung** `node check.mjs` in `website/.code` (falls es `app-privacy.html` prüft). Expected: keine Fehler
- [ ] **Step 3: Commit** des Spec- und Plan-Stands in der Worktree, falls noch offen: `git add docs; git commit -m "Spec and plan for wallpaper search"`

---

### Task 6: Deploy und Test-App

- [ ] **Step 1: Ein Deploy der Website** mit `website/.code/deploy.ps1` (nur `wallpapers.php` und `app-privacy.html` haben sich geändert). Vorher prüfen, ob eine andere Sitzung gerade deployt hat (mindestens 10 Minuten Abstand).
- [ ] **Step 2: Eine Prüfanfrage** `curl -s -o NUL -w "%{http_code}" "https://clearlauncher.eu/wallpapers.php?search=berge&page=1&lang=de"`. Expected: `200`. Bei Zeitüberschreitung oder Fehler nicht wiederholen, sondern Timo Bescheid geben.
- [ ] **Step 3: Test-App aufs Handy** nach [[install-on-phone-after-changes]]: erst per `adb shell dumpsys package eu.clearlauncher.app.playtest | grep lastUpdateTime` prüfen, ob gerade ein anderer Testbuild drauf ist, dann `.\gradlew installPlayTest`. Timo sagen, dass es die Test-App ist, und die Home-Rolle prüfen.
- [ ] **Step 4: Auf dem Handy prüfen:** Lupe → „Berge“ → Treffer; Foto öffnen, Zurück → Treffer; Zurück → Kategorien an alter Stelle; „xqzxqz“ → Hinweis „Keine Fotos zu …“; Umlaut-Begriff.
- [ ] **Step 5: Timo fragen,** ob der Branch über `test-build` gesammelt oder direkt nach `main` geht (laut Notiz offen).
