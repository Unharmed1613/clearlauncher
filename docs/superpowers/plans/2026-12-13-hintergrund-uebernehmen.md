# Hintergrund übernehmen – Bauplan

**Ziel:** Glas, Agenda und Vorschau nutzen eine eigene Kopie des Hintergrundbilds statt „Zugriff auf alle Dateien“, in beiden Versionen.

**Aufbau:** `WallpaperCopy` hält die Kopie (Dateiname = Nummer von Android) und meldet den Stand als `StateFlow`. Beim Setzen aus clearlauncher entsteht die Kopie sofort, sonst über eine einmalige Aufnahme (`MediaProjection`).

**Spec:** `docs/superpowers/specs/2026-12-13-hintergrund-uebernehmen-design.md`. Code: Branch `take-wallpaper` in `C:\Users\localuser\code\clearlauncher-default-view`. Ausführung: direkt in der Sitzung.

## Vorgaben

- minSdk 31, keine neuen Bibliotheken, Texte Englisch und Deutsch.
- Nie Glas mit dem alten Bild; die Aufnahme enthält nur den leeren Hintergrund und endet nach dem ersten Bild.
- Die Website bleibt bis zur Veröffentlichung der neuen Version unverändert, weil sie die Version 0.2.0 beschreibt.

## Worauf besonders zu achten ist

1. Bildwechsel während der Aufnahme: Nummer davor und danach vergleichen, sonst verwerfen.
2. Fokus verloren, geteilter Bildschirm oder Leisten sichtbar: nicht aufnehmen.
3. Live-Hintergrund: kein Hinweis „Übernehmen“, kein Glas.
4. Willkommensseite mit Wellenbild: Die Karte darf während des Setzens nicht aufblitzen.
5. Weggewischte Karte kommt erst beim nächsten Wechsel wieder.

## Aufgaben

1. **Kopie:** `data/WallpaperCopy.kt` mit `wallpaperState(live, id, copyId)`, `refresh`, `set`, `store`, `current`. Test `WallpaperCopyTest`.
2. **Quellen tauschen:** `GlassImages`, `rememberWallpaper()`, `ProvideGlass` folgen `WallpaperCopy.status`. Vorschau-Karte ohne Kopie durchsichtig.
3. **Aufnahme:** `wallpaper/WallpaperCaptureActivity.kt` (Erklärung, Androids Dialog, leere Seite) und `WallpaperCaptureService.kt` (ein Bild).
4. **Hinweis:** `ui/WallpaperHint.kt` mit Karte auf dem Homescreen, dazu Vorschau und Reiter „Glas“. Test für `showWallpaperHint`.
5. **Aufräumen:** `MANAGE_EXTERNAL_STORAGE`, `WALLPAPER_ACCESS`, `canReadWallpaper`, Zeile der Willkommensseite und Play-Sonderfälle; `queries` für `WallpaperService`.
6. **Dokumente, Installation, Prüfung** laut „Fertig, wenn“ im Entwurf.
