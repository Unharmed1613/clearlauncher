# Icon-Packs und Icon pro App – Design

Stand: 11.12.2026 · Branch `icon-packs`

## Warum

Icon-Packs sind der letzte offene MVP-Punkt (siehe `clearlauncher.md`, Ausbaustufe 1). Timo will beides gleich stark: mit einem Pack den ganzen Look wechseln **und** einzelne Icons gezielt tauschen. Vorbilder: Nova und Lawnchair.

## Ziele

1. **Globaler Icon-Pack:** Einstellungen → Icons → „Icon-Pack“: Liste aller installierten Packs plus „System“ (Standard). Gilt überall: Homescreen, Dock, Ordner(-Vorschau), Drawer, Suche, Live-Vorschau.
2. **Apps ohne Pack-Icon:** Schalter „Fehlende Icons an Pack anpassen“ (nur sichtbar, wenn ein Pack gewählt ist):
   - an: Original-Icon auf die Pack-Vorlage setzen (`iconback`/`iconmask`/`iconupon`/`scale` aus `appfilter.xml`), wie Nova/Lawnchair. Hat der Pack keine Vorlage, wie „aus“.
   - aus: Original-Icon in der eingestellten Icon-Form.
   - Standard: an.
3. **Pro App „Bearbeiten“:** im Kontextmenü einer App (Homescreen, Dock, Ordner, Drawer) ein Eintrag, der ein Blatt öffnet mit:
   - **Name** ändern (leer = Original)
   - **Icon aus Pack:** installierten Pack wählen → Raster aller Bilder des Packs, mit Suche; vorgeschlagen werden die Bilder, deren Name zur App passt
   - **Eigenes Bild** aus der Galerie (Android-Bildauswahl), in die Icon-Form geschnitten
   - **Zurücksetzen** auf Original (Name und Icon)
   Gilt für diese App überall (alle Bereiche, alle Positionen).
4. **Sicherung:** gewählter Pack, Schalter, alle Pro-App-Änderungen inkl. eigener Bilder (als PNG, Base64 im JSON) gehen in die bestehende Sicherung. Fehlt beim Wiederherstellen der Pack, fällt die Einstellung auf „System“, Pro-App-Icons aus dem fehlenden Pack fallen weg (in der Meldung mitgezählt).

## Nicht-Ziele (erste Version)

- Dynamische Kalender-/Uhr-Icons aus Packs (`<calendar>`, `<clock>`)
- Themed Icons / Material-You-Einfärbung
- Icon-Packs getrennt pro Bereich (Homescreen/Dock/Drawer)
- Pack-Icons in die Icon-Form umformen
- Umbenennen/Icon tauschen für Ordner, Shortcuts oder Widgets

## Anti-Ziele

- Spürbar langsamerer Start oder Ruckeln beim Scrollen im Drawer, weil Packs geparst werden.
- Pack-Icons, die von der Icon-Form abgeschnitten werden.
- Ein deinstallierter Pack, der leere Icons oder einen Absturz hinterlässt.

## Ansatz (von Timo gewählt: A)

| | Ansatz | Abwägung |
|---|---|---|
| **A** ✔ | Eigener schlanker Leser für `appfilter.xml` (ADW/Nova-Format), eingebaut in `AppRepository.icon()` | ~300 Zeilen, keine Abhängigkeit, passt zum vorhandenen Cache. Kalender-Icons fehlen vorerst. |
| B | Icon-Pack-Code aus Lawnchair (GPL-3) übernehmen | Erprobt, kann Kalender-Icons, hängt aber an Launcher3-Klassen → starker Umbau, fremder Code. |
| C | Fertige Bibliothek | Keine aktiv gepflegte, nicht für Compose; Risiko ohne Vorteil. |

## Technischer Rahmen

- **Packs finden:** `PackageManager.queryIntentActivities` für die üblichen Aktionen `org.adw.launcher.THEMES`, `com.novalauncher.THEME`, `com.gau.go.launcherex.theme`, `org.adw.launcher.icons.ACTION_PICK_ICON`; nach Paket entdoppeln. Manifest: `<queries>` mit diesen Intent-Aktionen (Paketsichtbarkeit ab Android 11).
- **appfilter.xml lesen:** zuerst `res/xml/appfilter` (XmlResourceParser), sonst `assets/appfilter.xml`. Einträge `<item component="ComponentInfo{pkg/cls}" drawable="…"/>`, dazu `iconback` (ggf. mehrere `img1..n`, dann eins per Hash des Pakets), `iconmask`, `iconupon`, `scale factor`. Ergebnis pro Pack im Speicher zwischenhalten; Parsen im Hintergrund.
- **Icon-Auflösung** in `AppRepository.icon(key, sizePx, shape)` in dieser Reihenfolge:
  1. eigenes Bild der App → in Icon-Form geschnitten
  2. Pro-App-Pack-Icon → unverändert
  3. globaler Pack hat Eintrag für die Komponente → unverändert
  4. globaler Pack + Schalter an + Vorlage vorhanden → Original auf Vorlage
  5. sonst wie heute (System bzw. Icon-Form)
  Pack-Icons bekommen weiterhin das Arbeitsprofil-Abzeichen. Der Cache-Schlüssel umfasst damit auch Pack und Pro-App-Zustand; bei jeder Änderung `iconVersion` erhöhen und Cache leeren. Wird ein Pack installiert, aktualisiert oder entfernt (vorhandener Paket-Callback), Pack-Cache und Icons neu laden.
- **Pro-App-Daten:** neue Struktur je `AppKey` (Paket, Klasse, Nutzer): `label`, `iconPack` + `drawableName` oder `customImage` (PNG-Datei im App-Speicher). Gespeichert neben den bestehenden Drawer-Einstellungen; der Name ersetzt das Label überall, auch für die Suche (Suche findet zusätzlich weiter den Originalnamen).
- **Einstellung „Icon-Pack“:** im Reiter „Icons“ der Darstellungs-Seite (mit Live-Vorschau) und damit global; die Vorschau zeigt sofort die Pack-Icons.

## Festgelegt nach der Prüfung (Claudes Entscheidungen, korrigierbar)

- **Pack deinstalliert (im Alltag):** Die gespeicherte Wahl bleibt ruhend; `icon()` überspringt nicht installierte Packs (→ Original). Die Pack-Liste zeigt dann „System“ ausgewählt plus Hinweis „Icon-Pack … nicht installiert“. Kommt der Pack zurück, ist alles wieder da.
- **App deinstalliert:** Ihre Pro-App-Änderungen (Name, Icon, eigenes PNG) werden gelöscht, wie das Layout entfernte Apps heute auch entfernt.
- **Zurücksetzen:** „Zurücksetzen“ im Reiter Icons setzt den Pack auf „System“ und den Schalter auf Standard (Rückfragetext ergänzt). Pro-App-Änderungen bleiben bei beiden Zurücksetzen-Knöpfen unberührt; sie werden nur einzeln im Blatt „Bearbeiten“ zurückgesetzt.
- Eigene Bilder werden ungeschnitten quadratisch gespeichert und je Bereich in dessen Form geschnitten (bei „System“ mit der Systemmaske).
- Eigene Namen gelten auch für die A–Z-Sortierung und den Kopf des Kontextmenüs.
- Das Bild-Raster zeigt die Bilder aus `drawable.xml` des Packs, sonst die aus `appfilter.xml`.
- Sicherungsversion bleibt 1, die neuen Felder sind optional.
- „Bearbeiten“ gibt es auch im Menü des versteckten Ordners.

## Den Bauenden überlassen

Aufteilung in Dateien, Gestaltung von Pack-Liste und Icon-Raster (im Stil der bestehenden Einstellungen und Blätter), Zuschnitt des Galeriebilds (quadratisch mittig), Größe der Vorschläge.
