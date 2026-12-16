# Update 1: Einstellungen und Sicherheit – Entwurf

Stand: 15.12.2026. Von Timo in Einzelfragen entschieden und am 15.12.2026 freigegeben. Grundlage: „Update-Plan“ in [entscheidungen.md](../../../entscheidungen.md), [Nova-Analyse](../../../nova-launcher-analyse.md), [Smart-Launcher-Analyse](../../../smart-launcher-analyse.md).

## Wozu

Wer clearlauncher einrichtet, soll ohne Angst ausprobieren können: Versehen lassen sich zurücknehmen, Werte genau treffen und einzeln zurücksetzen, Einstellungen und Widgets schnell finden.

**Nicht Teil davon:** Gesten, Randabstand, Rasterlinien, Benachrichtigungspunkte, Schriftart, neue Ordner-Arten, zugeklappte „Erweiterte Einstellungen“. Keine neuen Rechte, kein Internet.

**Darf nicht passieren:** Nach dem Update ist der Homescreen verändert (Ausnahme: dunkle Schrift auf hellem Hintergrund, siehe 3). Ein zurückgeholtes Widget ist leer oder muss neu eingerichtet werden.

## 1. Rückgängig

| Punkt | Entscheidung |
| --- | --- |
| Gilt für | Apps, Ordner, Widgets und Seiten auf dem Homescreen, Apps und Ordner im Dock, Apps aus Ordnern (Timo). Im Drawer: Ausblenden und Verstecken (Timo), nicht Anpinnen |
| Auslöser | Menü und Ziehen auf die Entfernen-Zone |
| Aussehen | Glas-Pille über dem Dock, im Drawer am unteren Rand (Timo). Ohne Glas in der Farbe der Menüs |
| Dauer | 6 Sekunden; früher weg beim Wegwischen oder wenn sich am Homescreen etwas anderes ändert (Timo) |
| Text | „Entfernt“, „Seite entfernt“, „Ausgeblendet“, „Versteckt“, daneben „Rückgängig“. Bei „Versteckt“ ohne App-Namen |
| Wirkung | Alles liegt wieder genau am alten Platz. Nach einer zurückgeholten Seite springt die Ansicht dorthin |
| Rückfrage bei vollen Seiten | Bleibt |

- Nur der letzte Schritt lässt sich zurücknehmen. Die nächste Aktion ersetzt die Leiste.
- Deinstallieren ist nicht dabei, das macht Android.
- TalkBack liest die Leiste vor. Hat der Nutzer in Android eine längere Anzeigedauer eingestellt, gilt diese.

**Technik:** `LayoutStore` merkt sich den Stand vor und nach der Aktion und stellt den alten nur wieder her, solange der neue unverändert ist. Wird zum Beispiel währenddessen eine App deinstalliert, verschwindet die Leiste. Heute gibt der Store ein entferntes Widget sofort frei (`deleteAppWidgetId`); künftig erst, wenn die Leiste weg ist. Beendet Android die App vorher, räumt der vorhandene Aufräumschritt beim Start auf.

## 2. Regler

```
Icongröße              [Radierer]  125 %
 (−) ━━━━━━━━━━●──── (+)
```

- Minus und Plus links und rechts, ein Tipp ist ein Schritt, Gedrückthalten läuft weiter. Am Anschlag sind sie grau.
- **Radiergummi** links neben dem Wert, nur bei Abweichung vom Standard (Timo). Ein Tipp setzt diesen einen Wert zurück, ohne Rückfrage. Vorlesetext: „Auf Standard zurücksetzen“.
- Der Regler ist immer gleich breit, nichts springt.
- Gilt für alle Regler: Icongröße, Eckenradius, Deckkraft, Unschärfe, Abdunkeln und die neue Schriftgröße.
- Das Zurücksetzen ganzer Bereiche oben rechts bleibt, mit seinem bisherigen Symbol.

**Technik:** eine Änderung an `StepSlider`, `SliderRow` und `IconSizeRow`, die zusätzlich den Standardwert bekommen. Die Standardwerte kommen aus `Appearance()`, nicht aus neuen Zahlen.

## 3. Beschriftung

Unter dem Schalter „Beschriftung“ klappt ein Pfeil die Details auf. Getrennt für Homescreen, Dock und Drawer.

| Detail | Auswahl | Ab Werk |
| --- | --- | --- |
| Schriftgröße | 10–18 sp in Schritten von 1 | 12 sp, wie heute |
| Zeilen | Eine, Zwei | Eine |
| Schatten | An, Aus | Homescreen und Dock an, Drawer aus, wie heute |
| Schriftfarbe | Automatisch, Hell, Dunkel | Automatisch (Timo) |

- **Automatisch** entscheidet einmal je Bereich, nicht je Icon, damit die Schrift einheitlich bleibt. Homescreen und Dock richten sich nach dem Hintergrundbild darunter, das Dock mit Hintergrund nach diesem, der Drawer nach seinem Hintergrund. Ist das Bild nicht übernommen, gilt der Hinweis von Android, ob dunkle Schrift passt.
- **Auf hellen Bildern wird die Schrift nach dem Update dunkel.** Das gehört in den Changelog.
- **Reicht die Höhe nicht, werden die Icons kleiner**, alle im Bereich gleich (Timo). Beim Standard ändert sich keine Icongröße.
- **Geöffnete Ordner:** Größe und Zeilen wie Homescreen, Farbe und Schatten passend zum Ordner (Timo).
- **Drawer „Wie Homescreen“:** übernimmt Größe und Zeilen; Farbe und Schatten bleiben eigene Werte des Drawers.
- **„In alle Bereiche übernehmen“** überträgt wie bisher nur den Schalter, nicht die Details.
- Die Vorschau zeigt alles sofort. Sichern, Wiederherstellen und Zurücksetzen schließen die Details ein.

## 4. Suche in den Einstellungen

- Feld unter dem Titel der Hauptseite. Beim Tippen ersetzt die Trefferliste die Einträge. Jeder Treffer zeigt Name, Bereich und das farbige Symbol des Bereichs.
- Ein Tipp öffnet die Seite mit dem richtigen Reiter, scrollt zur Zeile und hebt sie kurz hervor. Zurück führt wieder zur Trefferliste.
- Findet auch andere Wörter (Timo): „Transparenz“ findet Deckkraft, „Text“ findet Beschriftung, „Wallpaper“ findet Hintergrund. Je Sprache eine eigene Wortliste. Groß- und Kleinschreibung und Akzente sind egal.
- Zurzeit ausgeblendete Einstellungen (zum Beispiel die Dock-Farbe, solange Glas an ist) erscheinen nicht.
- „Apps verstecken“ fragt auch über die Suche nach der Displaysperre.
- Ohne Treffer: „Keine Einstellung gefunden“.

**Technik:** Jede Einstellung bekommt eine Kennung, aus der Suchliste, Sprungziel und Hervorhebung entstehen. Ein Test prüft, dass jede Kennung Namen, Seite und Suchwörter in beiden Sprachen hat.

## 5. Ordner-Vorschau als Kacheln

Raster, Stapel und Linie als kleine gezeichnete Bilder mit Namen darunter, im Stil der vorhandenen Auswahl für die Icon-Form. Keine neuen Arten (Timo).

## 6. Suche in der Widget-Auswahl

- Suchfeld über der Liste, Tastatur erst beim Antippen (Timo).
- Sucht in App- und Widget-Namen, auch in den eigenen Widgets. Passt der App-Name, bleiben alle ihre Widgets stehen; sonst nur die passenden.
- Ohne Treffer: „Kein Widget gefunden“.
- Gleiche Suchregeln wie im Drawer.

## Wege

| Frage | Gewählt | Verworfen |
| --- | --- | --- |
| Rückgängig | Alten Stand merken und wiederherstellen | Jede Aktion einzeln umkehren: viele Sonderfälle, zum Beispiel wenn ein Ordner zur App geworden ist |
| Suchliste | Aus den Kennungen der Einstellungen | Getrennt gepflegte Liste: veraltet, sobald jemand eine Einstellung vergisst |
| Auslieferung | Ein Update in sechs Schritten, jeder für sich testbar | Sechs einzelne Versionen: mehr Aufwand beim Installieren und Prüfen |

Diese drei Wege hat Claude gewählt.

## Bauen und Prüfen

- Eigene Worktree und eigener Branch ab `main`, danach in `test-build` für die Test-App. Nicht nach `main` und kein Release, bis Timo es freigibt.
- Reihenfolge: Regler, Rückgängig, Beschriftung, Ordner-Kacheln, Widget-Suche, Einstellungssuche. Die Suche kommt zuletzt, damit sie alle neuen Einstellungen kennt.
- Automatische Tests: Zurückholen für jede Art von Eintrag samt Ordner im Dock und Seite, spätes Freigeben der Widgets, Standardwerte, alte Sicherungen einlesen, Suchregeln.
- Am Handy: Widget mit eigener Einrichtung entfernen und zurückholen, helles und dunkles Hintergrundbild, Raster 4 × 8 mit zwei Zeilen, TalkBack, Deutsch und Englisch.
- Changelog und Funktionsliste nachführen.

## Dem Umsetzer überlassen

Genaue Abstände, Animation der Leiste, Zeichnung von Radiergummi und Ordner-Kacheln, Dauer der Hervorhebung, Umfang der Wortlisten.
