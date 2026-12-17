# Update 2: Homescreen – Entwurf

Stand: 16.12.2026. Von Timo in Einzelfragen entschieden (15. und 16.12.2026). Grundlage: „Update-Plan“ und „Vorschläge aus dem Smart-Launcher-Vergleich“ in `clearlauncher-entscheidungen.md` (Drive-Ordner), Nova- und Smart-Launcher-Analyse.

## Wozu

Wer seinen Homescreen eingerichtet hat, soll ihn schützen können: vor versehentlichem Verschieben und vor ungewollten Änderungen an den Einstellungen, auch wenn jemand anderes das Handy in der Hand hat (Kinder, ältere Menschen). Wer ihn einrichtet, soll schneller sein: mehrere Apps auf einmal hinzufügen, an jeder Stelle ein passendes Menü per langem Druck, Ränder nach Geschmack mit sichtbarem Raster beim Einstellen.

**Nicht Teil davon:** Drawer von unten, Bildlaufleiste A–Z, Rechnen, Such-Widget (Update 3), Gesten, Widget-Stapel. Keine neuen Rechte, kein Internet. Aktionen im Drawer (Anheften, Ausblenden, Verstecken) bleiben auch bei gesperrtem Homescreen möglich, sie gehören nicht zum Homescreen.

**Darf nicht passieren:**
- Nach dem Update sieht der Homescreen anders aus. Alle neuen Werte stehen ab Werk so, dass sich nichts ändert.
- Bei gesperrtem Homescreen lässt sich auf dem Homescreen, im Dock oder aus dem Drawer heraus doch etwas verschieben, entfernen oder hinzufügen.
- Jemand sperrt sich aus: Entsperren muss immer möglich sein, auch ohne Displaysperre.
- Bei gesperrten Einstellungen lässt sich im Bildschirm „Einstellungen“ irgendein Wert ändern, ohne zu entsperren.

## 1. Homescreen sperren

- **Einschalten:** im Menü beim langen Druck auf eine freie Stelle („Homescreen sperren“) und als Schalter in den Einstellungen (Hauptseite, Bereich „Sperren“ zusammen mit der Einstellungen-Sperre, siehe 2). Sperren geht ohne Rückfrage.
- **Was gesperrt ist:** alles am Homescreen samt Dock: Apps, Ordner und Widgets verschieben, entfernen, hinzufügen; Widget-Größe ändern; Seiten hinzufügen und entfernen; in Ordnern umsortieren, herausziehen, umbenennen; Icon einer App ändern (App bearbeiten); „Zum Startbildschirm“ und Ziehen aus dem Drawer auf den Homescreen; „Apps hinzufügen“; Einrichten eines Widgets per Menü (Wetter-Einstellungen, Widget neu einrichten).
- **Was weiter geht:** Apps, Ordner und Widgets antippen und benutzen, Ordner öffnen, Seiten wechseln, Drawer und Agenda öffnen, App-Shortcuts.
- **Langer Druck bei Sperre:** auf einer App das Menü mit App-Name, App-Info und Shortcuts, ohne Bearbeiten/Entfernen; dazu unten „Entsperren“. Auf einer freien Stelle, einem Ordner oder einem Widget ein kleines Menü nur mit „Entsperren“ (bei freier Stelle auch „Einstellungen“). Kein Anheben, kein Ziehen.
- **Entsperren:** Displaysperre des Handys (Fingerabdruck, Gesicht, PIN, Muster). Ist keine eingerichtet: Rückfrage „Homescreen entsperren?“ mit Hinweis, dass eine Displaysperre mehr Schutz bringt. Entsperrt bleibt er, bis man ihn wieder sperrt.
- **Umsetzung:** eine zentrale Prüfung für alle Änderungen, die man **auf dem Homescreen** auslöst (Aktionen aus LauncherState, Menüs, Ziehen, Sheets), dazu die Einstiege (langer Druck, Ziehen) abfangen, damit gar nicht erst ein Ziehen beginnt. Die zentrale Prüfung ist die Sicherung, falls ein Einstieg übersehen wird. Sie sitzt auf dem Weg der Bedienung, nicht in `store.update` selbst, denn andere Änderungen müssen durchgehen (siehe nächste Punkte).
- **Einstellungen sind ausgenommen (Timo, 16.12.2026):** Spalten, Zeilen, Dock-Plätze, Sicherung wiederherstellen, „Aussehen zurücksetzen“, „Apps zurücksetzen“ und alle übrigen Einstellungen wirken auch bei gesperrtem Homescreen. Sie haben ihre eigene Sperre (2). Wer beides schützen will, schaltet beide ein. Ein Hinweis im Bereich „Sperren“ sagt das.
- **Änderungen, die nicht vom Nutzer kommen, sind ausgenommen (Claude):** Eine deinstallierte App verschwindet weiter vom Homescreen, der erste Start legt weiter Dock und Apps an, Umzug von Paketen (Update, Arbeitsprofil) wie bisher.
- **„Verstecken“ im Drawer bei gesperrtem Homescreen (Claude):** geht weiter und nimmt die App wie heute auch vom Homescreen und aus dem Dock. Wer eine App verstecken will, will nicht, dass sie sichtbar liegen bleibt; der Schutz von „Versteckt“ geht vor. Das gilt auch für „Rückgängig“ danach.

## 2. Einstellungen sperren (eigener Schalter)

- Unabhängig von der Homescreen-Sperre; beide Schalter im Bereich „Sperren“ der Einstellungen.
- **Gesperrt:** Einstellungen lassen sich öffnen, durchsehen, durchsuchen; Unterseiten und Reiter wechseln geht. Alle Bedienelemente, die etwas ändern, sind grau: Regler, Plus/Minus, Radiergummi, Schalter, Auswahl (Kacheln, Chips, Listen), Farbwahl, Icon-Packs, Hintergrund festlegen, Agenda-Kalender, Apps ausblenden/verstecken, Sichern & Wiederherstellen, Zurücksetzen.
- Oben auf jeder Seite ein Streifen „Einstellungen gesperrt · Entsperren“. Ein Tipp auf ein graues Element fragt direkt nach dem Entsperren; nach Erfolg ist alles frei, der angetippte Wert ändert sich aber noch nicht (erst der nächste Tipp).
- Nach dem Entsperren bleibt alles frei, bis man die Einstellungen verlässt. Beim nächsten Öffnen ist wieder gesperrt. **Ausnahme (Claude):** Öffnen die Einstellungen selbst einen Bildschirm von Android oder einer anderen App (Hintergrund festlegen, Datei für Sicherung wählen, andere Hintergründe, Kalender-Recht, Icon-Pack, Displaysperre), bleibt es beim Zurückkommen entsperrt, und das Ergebnis wird übernommen. Nur wer die Einstellungen von sich aus verlässt (Home, App-Wechsel, Bildschirm aus), kommt gesperrt zurück.
- **Reichweite (Claude):** Die Einstellungen-Sperre gilt nur im Bildschirm „Einstellungen“ samt Unterseiten. Was auf dem Homescreen geändert wird (App bearbeiten, Ordner umbenennen, Wetter-Einstellungen am Widget, Schalter im Widget-Menü wie „Auf Glas“), gehört zum Homescreen und fällt unter die Homescreen-Sperre (1). Sortieren, Anheften, Ausblenden und Verstecken im Drawer bleiben frei.
- Der Schalter „Einstellungen sperren“ selbst: Einschalten geht immer; Ausschalten nur entsperrt.
- Entsperren wie beim Homescreen: Displaysperre, sonst Rückfrage mit Hinweis.
- **Umsetzung:** Die gemeinsamen Bausteine der Einstellungen (ValueSlider, SwitchRow, StepperRow, Auswahl-Zeilen, Radiergummi, Plus/Minus und die übrigen eigenen Zeilen) lesen den Sperrzustand aus einem gemeinsamen Wert (z. B. CompositionLocal) und zeichnen sich grau. TalkBack sagt „gesperrt“ an. Eine unsichtbare Schicht über allem wurde verworfen (siehe „Wege“).
- Wege aus dem Homescreen in die Einstellungen (Menü „Hintergrund“, „Einstellungen“, „Ordner-Darstellung“, Agenda-Einstellungen) landen ebenfalls in den gesperrten Einstellungen.

## 3. Displaysperre ohne PIN

`DeviceAuth` zeigt heute ohne Displaysperre nur einen Hinweis und bricht ab. Für die beiden neuen Sperren gibt es stattdessen die Rückfrage (siehe oben). „Versteckt“ und „Apps verstecken“ bleiben wie heute: ohne Displaysperre kein Zugang.

## 4. Apps hinzufügen

- Im Menü beim langen Druck auf eine freie Stelle des Homescreens: „Apps hinzufügen“.
- Liste aller Apps des Drawers mit Suchfeld oben (Tastatur erst beim Antippen) und einem Haken je App. Versteckte Apps erscheinen nicht. Apps, die schon auf dem Homescreen liegen, stehen mit drin (ein Hinweis „schon auf dem Homescreen“ ist dem Umsetzer überlassen).
- „Hinzufügen (n)“ legt die gewählten Apps in Reihenfolge der Liste auf die nächsten freien Plätze ab der Seite, auf der man gedrückt hat; reicht der Platz nicht, auf die folgenden Seiten mit Platz und bei Bedarf auf neue Seiten. Nicht in Ordner.
- Danach „Rückgängig“ wie bei Update 1 (eine Pille, nimmt alle zusammen zurück).

## 5. Langer Druck passend zur Seite

Kleines Menü im Stil der übrigen Menüs, per langem Druck auf eine freie Stelle:

- **Drawer:** „Sortieren“ (öffnet das vorhandene Sortiermenü), „Ausgeblendete Apps“ (Einstellungen → Alle Apps → Apps ausblenden), „Drawer-Einstellungen“ (Darstellung, Reiter „Apps“).
- **Agenda-Seite:** „Termin hinzufügen“ (wie der Plus-Knopf), „Kalender auswählen“ (Agenda-Einstellungen bei der Kalenderliste), „Agenda-Einstellungen“.

Die Sperren ändern an diesen Menüs nichts, außer dass die Einstellungen gesperrt geöffnet werden.

## 6. Randabstand mit Rasterlinien

- Für Homescreen, Dock und Drawer je zwei Regler: waagerecht und senkrecht. 0 bis 48 dp in 4er-Schritten, mit Plus/Minus und Radiergummi wie alle Regler aus Update 1. Ab Werk die heutigen Werte (z. B. 8 dp waagerecht am Homescreen), damit sich nichts ändert; der Umsetzer liest die heutigen Werte je Bereich aus dem Code ab.
- Das Raster füllt weiter die Fläche innerhalb des Rands; mehr Rand macht alle Felder gleichmäßig kleiner. Apps und Widgets behalten Platz und Größe in Feldern, Widgets werden nur kleiner gezeichnet.
- **Rasterlinien (Claude: in allen drei Vorschauen, Homescreen, Dock und Drawer):** in der Live-Vorschau, nur solange man Spalten, Zeilen oder einen Randabstand ändert (Finger auf dem Regler oder kurz nach Plus/Minus), dann ausblenden. `Preview.kt` hat schon `GridLines`, darauf aufbauen.
- Sicherung, Wiederherstellen, „Aussehen zurücksetzen“ und die Einstellungssuche schließen die neuen Werte ein (Suchwörter z. B. „Rand“, „Abstand“, „Padding“, „Margin“).

## Sperren in Sicherung und Zurücksetzen

- **Speicherort (Claude):** Beide Sperren liegen getrennt vom `Layout` in eigenen Einstellungen der App (je Nutzerprofil, wie alles andere). Sie überstehen Neustarts: Ein gesperrter Homescreen bleibt nach einem Neustart gesperrt, ein entsperrter entsperrt. Die Einstellungen-Sperre ist der Schalter; „entsperrt“ gilt dort nur bis zum Verlassen (siehe 2).
- Beide Sperr-Schalter kommen nicht in die Sicherung, damit eine fremde oder alte Sicherung niemanden aussperrt oder eine Sperre aufhebt.
- „Aussehen zurücksetzen“ und „Apps zurücksetzen“ lassen die Sperren unverändert.

## Wege

| Frage | Gewählt | Verworfen |
| --- | --- | --- |
| Gesperrte Einstellungen | Jeder Baustein wird selbst grau (Timo) | Unsichtbare Schicht, die Tipps abfängt: nicht erkennbar, was gesperrt ist; fehleranfällig mit TalkBack und Scrollen |
| Homescreen-Sperre | Zentrale Prüfung auf dem Weg der Bedienung plus abgefangene Einstiege (Claude) | Nur Einstiege abfangen: ein übersehener Weg hebelt die Sperre aus |
| Ohne Displaysperre | Rückfrage statt Verweigern (Timo) | Sperre nur mit Displaysperre: wer keine PIN will, kann nicht sperren |
| Sperrumfang Homescreen | Alles am Homescreen samt Dock; Einstellungen bleiben frei, sie haben ihre eigene Sperre (Timo) | Nur Verschieben/Entfernen; zusätzlich die Einstellungen (jetzt eigener Schalter) |
| Randabstand | 0–48 dp fest (Timo) | 0–24 dp; Grenze abhängig vom Raster |
| Menüs Drawer/Agenda | Kurz und passend (Timo) | Nur „Einstellungen“; wie am Homescreen |

## Bauen und Prüfen

- Worktree `clearlauncher-update-2`, Branch `update-2` ab `main`. Test-App per `installPlayTest`; nach `main` und Release erst nach Timos Freigabe.
- Reihenfolge: Randabstand mit Rasterlinien, Menüs Drawer/Agenda, Apps hinzufügen, Homescreen-Sperre, Einstellungen-Sperre (zuletzt, damit sie alle neuen Bausteine kennt).
- Automatische Tests: Platzierung von „Apps hinzufügen“ (volle Seiten, neue Seiten), jede Layout-Änderung wird bei Sperre abgelehnt, Standardwerte des Randabstands ergeben das heutige Layout, alte Sicherungen einlesen, Sperren nicht in der Sicherung.
- Am Handy: jeden Weg zum Verschieben/Entfernen bei Sperre ausprobieren (Ziehen, Menü, Entfernen-Zone, Drawer, Ordner, Dock, Widget-Größe); Entsperren mit und ohne Displaysperre; Einstellungen gesperrt durchgehen inkl. Suche und TalkBack; Randabstand 0 und 48 dp mit Widgets; Deutsch, Englisch, Arabisch (rechts nach links).
- Neue Texte in allen 15 Sprachen. Changelog und Funktionsliste nachführen.

## Dem Umsetzer überlassen

Genaue Darstellung des Streifens „Einstellungen gesperrt“, Symbol für Sperre und Entsperren, wie lange die Rasterlinien nach dem Loslassen stehen bleiben, Hinweis bei Apps, die schon auf dem Homescreen liegen, wo im Drawer genau eine „freie Stelle“ ist.
