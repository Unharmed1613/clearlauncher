# Update 5: Optik (Schriftart und Looks) – Entwurf

Stand: 02.01.2027. Von Timo in Einzelfragen entschieden (15. und 28.12.2026, 02.01.2027), Rest als Vorschlag mit „(Claude)“ gekennzeichnet. Grundlage: „Update-Plan“ in `clearlauncher-entscheidungen.md` (Projektordner).

## Wozu

clearlauncher soll mit wenigen Tipps ganz anders aussehen können: eine Schrift für alles und fertige Looks, statt vieler einzelner Regler. Wer sich etwas Eigenes gebaut hat, kann es speichern, ausprobieren und zurückholen.

**Nicht Teil davon:** Schriften aus dem Internet laden, eigene Schrift je Bereich, Schriftstärke einstellen, Looks teilen oder als Datei exportieren, Farbe je Ordner (von Timo noch nicht entschieden), Ordner als Cover, Einlesen der Nova-Sicherung.

**Darf nicht passieren:**
- Nach dem Update sieht bei bestehenden Nutzern etwas anders aus. Ab Werk gilt die Systemschrift, kein Look wird von selbst angewendet.
- Ein Look verschiebt Apps, Ordner oder Widgets, ändert Raster oder Dock-Plätze oder blendet das Dock aus oder ein.
- Ein selbst gebautes Aussehen geht beim Ausprobieren von Looks verloren.
- Das Hintergrundbild wird ungefragt ersetzt.
- Eine kaputte oder fehlende Schriftdatei bringt den Homescreen zum Absturz.

## 1. Schriftart

- **Eine für alles (Timo):** Homescreen, Dock, Ordner, Drawer, Agenda, eigene Widgets, Menüs, Einstellungen und Willkommensseite. Fremde Widgets und Mitteilungen auf dem Sperrbildschirm zeichnet Android, dort ändert sich nichts.
- **Auswahl (Timo):** Systemschrift (ab Werk), Google Sans, Inter, Nunito, Literata, Atkinson Hyperlegible, dazu eine eigene Datei. Keine schmalen Schriften.

| Schrift | Charakter | Datei | Schriftzeichen neben Latein |
| --- | --- | --- | --- |
| Google Sans | wie auf Pixel-Handys | 4,97 MB | Kyrillisch, Arabisch, Hindi und viele mehr |
| Inter | sachlich | 0,88 MB | Kyrillisch |
| Nunito | rund und weich | 0,28 MB | Kyrillisch |
| Literata | mit Serifen | 0,96 MB | Kyrillisch |
| Atkinson Hyperlegible Next | besonders gut lesbar | 0,11 MB | keine |

- Größen und Schriftzeichen geprüft am 02.01.2027 in `github.com/google/fonts`, alle unter SIL Open Font License 1.1. Nur die aufrechten Schnitte, zusammen rund 7,2 MB unkomprimiert. Das letzte Play-Paket im Code-Ordner (26.12.2026) hat 6,9 MB. Der echte Zuwachs wird nach dem Einbau gemessen.
- **Fehlende Zeichen:** Android nimmt dafür die Systemschrift. Chinesisch fehlt in allen fünf. Unter der Auswahl steht ein Hinweis, wenn die gewählte Schrift die Sprache der App nicht abdeckt (Claude).
- Atkinson in der neueren Fassung „Next“, weil sie mehrere Strichstärken hat (Claude). In der App heißt sie „Atkinson Hyperlegible“.
- **Eigene Datei:** TTF oder OTF bis 10 MB über Androids Dateiauswahl, ohne neues Recht. clearlauncher speichert eine eigene Kopie. Sammeldateien (TTC) gehen nicht. Was keine Schrift ist, wird mit einem Satz abgelehnt und nichts ändert sich (Claude).
- Höchstens drei verschiedene eigene Schriften gleichzeitig, weil gespeicherte Looks ihre Schrift behalten. Danach erscheint ein Hinweis, welche Looks eine belegen (Claude).
- Lässt sich eine eigene Schrift später nicht laden, gilt still die Systemschrift (Claude).
- **Marke Google Sans:** Die Datei wird unverändert mitgeliefert und nur mit ihrem Namen genannt. „Google“ kommt weder in Look-Namen noch in Werbetexten vor, die eine Verbindung zu Google andeuten (`TRADEMARKS.md` der Schrift).

## 2. Looks

- **Umfang (Timo):** Glas, Farben, Icon-Form und -Größe, Icon-Hintergrund, Beschriftung, Abstände, Ecken, Ordner-Vorschau, Seitenpunkte, Drawer-Hintergrund und Schrift.
- **Bleibt immer, wie es ist:** Raster, Plätze, Dock an oder aus, Spalten in Drawer und Ordnern, „Wie Homescreen“, Tastatur, Drawer von unten, A–Z-Leiste, Benachrichtigungspunkte, versteckte Apps, einzeln bearbeitete Apps.
- **Icon-Pack (Claude):** Fertige Looks lassen es unverändert. Eigene Looks merken es sich; ist das Pack nicht mehr installiert, bleibt das jetzige.
- **Fünf fertige Looks (Timo):**

| Look | Aussehen |
| --- | --- |
| Standard | wie ab Werk: flüssiges Glas, Squircle |
| Milchglas | weiches, helles Glas |
| Ruhig | ohne Glas, schlichte Flächen, kein Dock-Hintergrund |
| Dunkel | dunkles Milchglas, dunkler Drawer, schwarze Icon-Hintergründe |
| Rund | runde Icons, Nunito, große Ecken |

  Die genauen Werte stehen im Bauplan und werden im Emulator abgestimmt. Endgültig entscheidet Timo in der Test-App.
- **Vorschau (Claude):** Antippen zeigt den Look oben in der großen Vorschau mit den eigenen Apps und ändert noch nichts. Erst „Übernehmen“ wendet ihn an.
- **Eigene Looks:** „Aktuelles Aussehen speichern“ mit Namen (höchstens 30 Zeichen), bis zu 20 Stück. Langer Druck oder das Menü am Look: Umbenennen, Mit jetzigem Aussehen überschreiben, Löschen mit Rückfrage (Claude).
- **Hintergrundbild auf Wunsch (Timo):**
  - Beim Speichern ein Schalter „Hintergrundbild mitspeichern“, aus. Er ist nur da, wenn clearlauncher eine Kopie des jetzigen Bildes hat.
  - Beim Übernehmen eines Looks mit Bild fragt ein Dialog mit dem Schalter „Auch das Hintergrundbild ändern“, aus. Es ändert sich nur der Homescreen, nie der Sperrbildschirm (Claude).
  - Die Vorschau zeigt immer das jetzige Hintergrundbild, das gespeicherte steht klein auf der Kachel (Claude).
- **Weg zurück (Claude):** Die Kachel „Vorher“ holt das Aussehen von vor dem ersten Look zurück, auch nach Tagen. Sie wird nur ersetzt, wenn sonst etwas Selbstgebautes verloren ginge. Wer zehn Looks durchprobiert, kommt also immer zum eigenen zurück. Wurde das Bild mit geändert und gab es eine Kopie, kommt es auf Wunsch mit zurück. Gab es keine, steht das vorher im Dialog.
- Der Look, der gerade gilt, ist markiert. Ändert man danach einen Regler, verschwindet die Markierung.

## 3. Einstellungen

- Zwei neue Einträge auf der Hauptseite über „Icons“: „Looks“ und „Schriftart“. Kein siebter Reiter unter „Darstellung“, dort ist schon jetzt kaum Platz (Claude).
- Jede Seite: oben die Vorschau, darunter die Auswahl. Jede Schrift ist in sich selbst geschrieben, mit einem Beispielsatz in der Sprache der App.
- „Aussehen zurücksetzen“ stellt auch die Systemschrift wieder her. Eigene Looks und die eigene Schriftdatei bleiben (Claude).
- Gesperrte Einstellungen machen alles grau. Die Einstellungssuche findet beide Seiten, „Look speichern“ und „Eigene Schrift“.

## 4. Sicherung

- **Mit enthalten (Timo):** eigene Looks, „Vorher“, eigene Schriftdateien und die Hintergrundbilder der Looks. Bilder werden in Bildschirmgröße als JPEG gespeichert. Unter „Sichern“ steht, was die Datei groß macht.
- Wiederherstellen ändert das Hintergrundbild nicht, es liegt danach im Look bereit (Claude).
- `BACKUP_VERSION` bleibt 3: 0.9.0 kann neue Dateien lesen und übergeht, was es nicht kennt. Alte Sicherungen bleiben lesbar (Claude).
- Dateien werden gelöscht, sobald weder Aussehen, Looks, „Vorher“ noch „Rückgängig“ sie brauchen.

## Wege

| Frage | Gewählt | Verworfen |
| --- | --- | --- |
| Schriften | Vier neben Google Sans (Timo) | Zwei; nur Google Sans |
| Umfang eines Looks | Alles, Bild auf Wunsch (Timo) | Nie das Bild; nur Glas, Farben, Form |
| Fertige Looks | Fünf (Timo) | Drei; nur Standard |
| Sicherung | Schrift und Bilder dabei (Timo) | Nur Schrift; nichts |
| Schrift liefern | In der App, unveränderte Dateien (Claude) | Herunterladen über Google: braucht Play-Dienste und Internet; verkleinerte Dateien: mehr Pflege |
| Look speichern | Als vollständiges `Appearance` im Layout (Claude) | Eigene Datei: zweite Stelle für Sicherung und Aufräumen |
| Weg zurück | Kachel „Vorher“, bleibt (Claude) | Leiste „Rückgängig“: weg, bevor man den Homescreen gesehen hat |
| Vorschau | Eine große, Übernehmen per Knopf (Claude) | Viele kleine Live-Vorschauen: mit Glas zu schwer |

## Google Play, Datenschutz, Lizenzen

- Kein neues Recht, nichts geht ins Internet. Im Datenschutztext den Satz zur Sicherungsdatei um Schriften und Hintergrundbilder ergänzen, gültig für alte und neue Version.
- Lizenztext der SIL Open Font License und die fünf Schriften auf der Infoseite.
- Neue Texte in allen 17 Sprachen.

## Bauen und Prüfen

- Worktree `C:\Users\localuser\code\clearlauncher-update-5`, Branch `update-5`, abgezweigt von `main` (0.9.0). Korrekturen an 0.9.0 gehen zuerst nach `main` und werden von dort übernommen.
- **Etappe 1 „Schriftart“**, danach Test-App. **Etappe 2 „Looks“**, danach Test-App, nach Timos OK nach `main`.
- **Automatische Tests:** was ein Look ändert und was nicht, Markierung, „Vorher“, Aufräumen, Prüfung der Schriftdatei, alte und neue Sicherungen, fehlendes Icon-Pack.
- **Im Emulator:** jede Schrift auf allen Flächen, Arabisch, Russisch, Hindi, Chinesisch, 200 % Schrift, hell und dunkel, gesperrte Einstellungen, große Sicherung.
- **Am Handy:** Gefühl der Schriften und Looks, Glas, Startzeit.

## Dem Umsetzer überlassen

Maße und Abstände der Kacheln, Wortlaut kleiner Texte, Symbole, Feinabstimmung der Look-Werte innerhalb der Beschreibung oben.
