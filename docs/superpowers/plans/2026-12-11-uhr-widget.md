# Uhr-Widget Implementation Plan

> Ausführung inline (wie beim Wetter-Widget: selbst bauen, Prüfung am Ende durch einen frischen Reviewer).

**Goal:** Eingebautes Uhr-Widget: große Uhrzeit, Datum, nächster Wecker; frei oder auf Glas.
**Architecture:** Zweite `BuiltinKind.Clock` am bestehenden `BuiltinWidgetItem` mit neuem Feld `onGlass`; reine Text-/Größenfunktionen im Paket `clock`, Zeichnen in `ui/ClockWidget.kt`; Gesten-/Snapshot-Rahmen aus dem Wetter-Widget wird geteilt.
**Tech Stack:** Kotlin, Compose, kotlinx.serialization, JUnit4.
**Spec:** `docs/superpowers/specs/2026-12-11-uhr-widget-design.md`

## Global Constraints
- Code nur in `C:\Users\localuser\code\clearlauncher`; Gradle über PowerShell.
- Alte Layouts laden weiter (`ignoreUnknownKeys`, Defaults für neue Felder).
- Texte deutsch; Datum `Locale.GERMAN`.

## Review Focus
- Uhr-Widget löst keine Wetter-/Standortabfrage aus (MainActivity-Sammlung, Hinzufügen).
- Große Schrift bei System-Schriftgröße 130 % läuft nicht über den Rand.
- Mitternacht: Datum springt um; Wecker-Text nach Auslösen/Löschen aktualisiert sich (Broadcast).
- 12-Stunden-Format zeigt keine führende Null und kein „AM/PM“-Überlaufen.
- Kleinste Größe (1 × 1, 2 × 1) bleibt lesbar und ohne Absturz.

### Task 1: Modell
**Files:** `model/Layout.kt`, `model/LayoutOps.kt`, Test `model/BuiltinWidgetTest.kt`
- `enum BuiltinKind { Weather, Clock }`; `BuiltinWidgetItem.onGlass: Boolean = false`.
- `fun BuiltinKind.defaultSize(): Pair<Int, Int>` → Weather 4 to 2, Clock 4 to 2 (ersetzt `BUILTIN_WEATHER_SIZE`).
- `fun Layout.setBuiltinOnGlass(itemId: Long, onGlass: Boolean): Layout`.
- `fun Layout.weatherPlaces(): Set<WeatherPlace>` → nur `kind == Weather`.
- Tests: `clockOnGlassSurvivesSaving`, `oldBuiltinWithoutOnGlassLoads`, `setBuiltinOnGlassChangesOnlyThatItem`, `weatherPlacesIgnoreClocks`.

### Task 2: Texte und Größen
**Files:** `clock/ClockText.kt`, Test `clock/ClockTextTest.kt`
- `timeText(epochMs: Long, zone: ZoneId, is24h: Boolean): String` → „22:41“ / „10:41“, „07:05“ / „7:05“.
- `dateText(date: LocalDate): String` → „Freitag, 11. Dezember“.
- `alarmText(triggerMs: Long, zone: ZoneId, is24h: Boolean): String` → „Sa 07:00“.
- `clockSizes(widthDp: Float, heightDp: Float, hasAlarm: Boolean): ClockSizes(timeSp, dateSp)`; Zeit passt in Breite (≈ 3,1 × timeSp + 24) und Höhe; timeSp 18..140, dateSp = timeSp × 0,28 in 11..24.

### Task 3: Zeichnen und Einbinden
**Files:** neu `ui/ClockWidget.kt`, `ui/BuiltinWidget.kt` (geteilter Rahmen + Minutentakt), Änderungen `WeatherWidget.kt`, `LauncherScreen.kt`, `Preview.kt`, `ItemMenu.kt`, `Widgets.kt`, `MainActivity.kt`
- Nächster Wecker: `AlarmManager.nextAlarmClock`, aktualisiert über `ACTION_NEXT_ALARM_CLOCK_CHANGED`.
- Wecker-Symbol als Linienzeichnung (einfarbig).
- Tippen: `AlarmClock.ACTION_SHOW_ALARMS`.
- Menü der Uhr: Kopf „Uhr“, Schalter „Auf Glas“, „Entfernen“.
- Prüfen: Build, alle Tests, Handy-Screenshot frei und auf Glas.

### Task 4: Doku
changelog.md, funktionen.md, entscheidungen.md.
