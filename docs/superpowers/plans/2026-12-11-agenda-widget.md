# Agenda-Widget Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Die Agenda-Seite zusätzlich als eingebautes, skalierbares Homescreen-Widget anbieten.

**Architecture:** Neues `BuiltinKind.Agenda` neben Wetter und Uhr. Das Widget rendert in `BuiltinWidgetFrame` + `BuiltinSurface` dieselben Composables (Kopfzeile, Hinweis, Liste), die aus `AgendaPage.kt` in eine gemeinsame Datei wandern. Daten kommen aus dem vorhandenen `AgendaRepository`.

**Tech Stack:** Kotlin, Jetpack Compose, kotlinx.serialization, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-11-agenda-widget-design.md` (Drive-Ordner)

## Global Constraints

- Code nur im Repo `C:\Users\localuser\code\clearlauncher`, gebaut in eigener Worktree `../clearlauncher-agenda-widget` (Branch `agenda-widget`, `local.properties` mitkopieren).
- Standardgröße 4×3, kleinste Größe 3×2.
- Kalender- und Listenauswahl ausschließlich aus Einstellungen → Agenda, keine Einstellungen pro Widget.
- Widget funktioniert unabhängig vom Schalter „Agenda-Seite“.
- UI-Texte auf Deutsch.

## Review Focus

- Alte gespeicherte Layouts (ohne `Agenda`) laden weiterhin; ein Layout mit Agenda-Widget übersteht Sichern/Wiederherstellen (Roundtrip-Test in Task 1).
- Skalieren unter 3×2 wird abgelehnt, Wetter/Uhr bleiben bis 1×1 skalierbar (Test in Task 1).
- Widget und offene Agenda-Seite gleichzeitig: kein doppelter Minuten-Ticker, der stört (beide rufen nur `reload()`; der cancelt den vorherigen Job – akzeptiert).
- Scrollen in der Widget-Liste darf nicht den Homescreen-Pager oder das Ziehen des Widgets auslösen; langer Druck auf die Liste muss weiterhin das Menü öffnen (manuell auf dem Handy prüfen).
- Kein Kalenderzugriff: Widget zeigt den Hinweis statt leer zu bleiben (manuell prüfen).

---

### Task 1: Modell – `BuiltinKind.Agenda`, Größen, Mindestgröße

**Files:**
- Modify: `app/src/main/java/eu/clearlauncher/app/model/Layout.kt:54`
- Modify: `app/src/main/java/eu/clearlauncher/app/model/LayoutOps.kt:250-276`
- Test: `app/src/test/java/eu/clearlauncher/app/model/BuiltinWidgetTest.kt`

**Interfaces:**
- Produces: `enum class BuiltinKind { Weather, Clock, Agenda }`, `fun BuiltinKind.defaultSize(): Pair<Int, Int>` (Agenda → `4 to 3`), `fun BuiltinKind.minSize(): Pair<Int, Int>` (Agenda → `3 to 2`, sonst `1 to 1`), `Layout.resize` gibt `null` zurück, wenn ein `BuiltinWidgetItem` kleiner als `minSize()` würde.

- [ ] **Step 1: Failing tests**

```kotlin
@Test fun agendaStartsAtFourByThree() = assertEquals(4 to 3, BuiltinKind.Agenda.defaultSize())

@Test fun agendaCannotShrinkBelowThreeByTwo() {
    val (layout, id) = Layout().addBuiltinWidget(BuiltinKind.Agenda, 4, 3, 0)
    val r = layout.item(id)!!.rect
    assertNull(layout.resize(id, r.copy(w = 2)))
    assertNull(layout.resize(id, r.copy(h = 1)))
    assertNotNull(layout.resize(id, r.copy(w = 3, h = 2)))
}

@Test fun clockStillShrinksToOneByOne() {
    val (layout, id) = Layout().addBuiltinWidget(BuiltinKind.Clock, 4, 2, 0)
    assertNotNull(layout.resize(id, layout.item(id)!!.rect.copy(w = 1, h = 1)))
}

@Test fun agendaWidgetSurvivesRoundTrip() {
    val (layout, id) = Layout().addBuiltinWidget(BuiltinKind.Agenda, 4, 3, 0)
    assertEquals(BuiltinKind.Agenda, (roundTrip(layout).item(id) as BuiltinWidgetItem).kind)
}
```

- [ ] **Step 2:** `.\gradlew.bat :app:testDebugUnitTest --tests "*BuiltinWidgetTest"` → FAIL (unresolved `Agenda`, `minSize`).
- [ ] **Step 3:** Enum, `defaultSize`, `minSize` und Prüfung in `Layout.resize` ergänzen. `when` in `LauncherScreen.kt:314`, `Preview.kt:203` vorerst mit `BuiltinKind.Agenda -> Unit` kompilierbar halten.
- [ ] **Step 4:** Tests erneut → PASS, dazu `.\gradlew.bat :app:testDebugUnitTest` komplett grün.
- [ ] **Step 5:** Commit `Agenda als eingebautes Widget im Modell`.

### Task 2: Gemeinsame Agenda-Teile und Widget

**Files:**
- Create: `app/src/main/java/eu/clearlauncher/app/ui/AgendaContent.kt` (aus `AgendaPage.kt` verschoben: `Header`, `Hint`, `AgendaList`, `AgendaLine`, `DateColumn`, `Pill`, Intents)
- Create: `app/src/main/java/eu/clearlauncher/app/ui/AgendaWidget.kt`
- Modify: `ui/AgendaPage.kt`, `ui/LauncherScreen.kt:314`, `ui/Preview.kt:203`, `ui/Widgets.kt:308` (Picker-Eintrag), `ui/ItemMenu.kt:284-318`

**Interfaces:**
- Consumes: `BuiltinKind.Agenda` aus Task 1; `AgendaRepository.snapshot/reload/syncTasks/complete/startWatching`.
- Produces:
  - `@Composable internal fun AgendaBody(snapshot: AgendaSnapshot?, accent: AgendaAccent, onRequestPermission: () -> Unit, modifier: Modifier = Modifier)` – Kopfzeile + Hinweis/Liste, von Seite und Widget genutzt.
  - `@Composable fun AgendaWidget(item: BuiltinWidgetItem, width: Dp, height: Dp, ui: LauncherUiState, drag: DragController)`
  - `@Composable fun AgendaWidgetFace(snapshot: AgendaSnapshot?)` für die Vorschau.

- [ ] **Step 1:** Composables verschieben, `AgendaPage` nutzt `AgendaBody`. Build: `.\gradlew.bat :app:assembleRelease` → grün; Seite optisch unverändert.
- [ ] **Step 2:** `AgendaWidget`: `BuiltinWidgetFrame(onTap = {})` → `BuiltinSurface` → `AgendaBody` mit kleinerem Innenabstand (12 dp). Aktualisierung: `LifecycleResumeEffect` → `syncTasks(5 * 60_000L)`; `LaunchedEffect` Minuten-Schleife `reload()`. Die Liste scrollt per `verticalScroll`/`LazyColumn` innerhalb der Karte (Scroll-Gesten verbrauchen, damit der Pager nicht blättert).
- [ ] **Step 3:** Registrieren: `LauncherScreen` und `Preview` rendern `AgendaWidget`/`AgendaWidgetFace`; Picker-Zeile „Agenda“ mit Größe „4 × 3“ und Kalender-Symbol; `ItemMenu`: Kopf „Agenda“, Zeile „Einstellungen“ startet `SettingsActivity` mit `EXTRA_SCREEN = SCREEN_AGENDA`, dann „Entfernen“; kein MET-Norway-Hinweis.
- [ ] **Step 4:** `addBuiltinWidget` in `MainActivity`: bei Agenda ohne Kalenderzugriff nichts anfordern (Widget zeigt Hinweis-Knopf).
- [ ] **Step 5:** `.\gradlew.bat :app:testDebugUnitTest :app:assembleRelease` → grün.
- [ ] **Step 6:** Commit `Agenda-Widget für den Homescreen`.

### Task 3: Doku und Handy

- [ ] `changelog.md` (Unveröffentlicht), `funktionen.md` (Agenda-Abschnitt), `entscheidungen.md` (Agenda-Widget: eingebaut, 4×3/min 3×2, Auswahl wie Seite) im Drive-Ordner nachführen.
- [ ] Branch nach `main` mergen, pushen.
- [ ] Auf dem Handy installieren (`installRelease`, vorher anderen Testbuild prüfen) und Review-Focus-Punkte 4 und 5 dort prüfen.
