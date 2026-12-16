# Glas-Effekt (Milchglas und Liquid Glass) – Entwurf

Stand 11.12.2026. Grundlage: Fragerunde mit Timo am 11.12.2026 und die Entscheidung zum Hintergrundbild in [entscheidungen.md](../../../entscheidungen.md) (Abschnitt „Nach dem MVP“, Punkt 1).

## Wozu

Flächen von clearlauncher sollen wie Glas über dem Hintergrundbild liegen, statt als flache, halb durchsichtige Farbe. Timo will dabei zwei Arten zur Wahl haben:

- **Milchglas:** Hintergrund stark weichgezeichnet und leicht getönt, wie Smart Launcher („Frosted glass“) oder Android 12.
- **Liquid Glass:** wie Apple seit iOS 26: Hintergrund weichgezeichnet, am Rand der Fläche wie durch eine Linse verzerrt, mit hellem Glanzrand.

## Ziele

- Glas auf diesen Flächen (von Timo gewählt):
  - Dock-Hintergrund
  - Ordner: geöffnetes Ordnerfenster und die Kachel hinter dem Ordner-Symbol (Homescreen und Dock)
  - App-Drawer (die ganze Fläche)
  - Menüs und Sheets: Kontextmenü (Sprechblase, `ItemMenu`) und die Sheets des Homescreens (z. B. Widget-Auswahl in `Widgets.kt`, später das geplante Sheet beim langen Druck auf eine freie Fläche)
- **Eine globale Einstellung** (von Timo gewählt) für alle Flächen gemeinsam.
- **Standard: aus** (von Timo gewählt). Nach dem Update sieht alles aus wie bisher, bis Timo Milchglas oder Liquid Glass wählt.
- Das Hintergrundbild liest clearlauncher selbst und lädt es beim Wechsel automatisch neu, ohne Nachfrage (Entscheidung vom 11.12.2026; die dort genannte Benachrichtigung entfällt, siehe Rückfälle).

## Nicht-Ziele

- Kein Glas hinter Widgets, Icons oder der Seitenanzeige.
- Kein Glas in der Einstellungs-App selbst (außer in deren Vorschau, siehe unten).
- Keine bewegten Lichteffekte (Lagesensor, Glanz, der der Neigung folgt).
- Keine Einstellung je Bereich (bewusst abgelehnt zugunsten einer globalen), **mit einer Ausnahme: der App-Drawer** (siehe unten).

## Was es auf keinen Fall werden darf

- **Ruckeln:** Drawer öffnen, Ordner öffnen und Seitenwechsel müssen so flüssig bleiben wie heute (Release-Build auf Timos Handy).
- **Verrutschtes Glas:** Der Ausschnitt hinter einer Fläche muss genau zu dem Hintergrundbild passen, das Android dahinter malt, auch während der Drawer hochfährt oder ein Ordner aufgeht. Sonst wirkt es unecht.
- **Unlesbarer Text:** Beschriftungen im Drawer, in Ordnern und Menüs müssen auf jedem Hintergrund lesbar bleiben.

## Rahmenbedingungen (aus dem Code)

- Das Fenster von clearlauncher ist durchsichtig (`windowShowWallpaper`); Android malt das Hintergrundbild selbst dahinter. Eine Fläche kann es deshalb nicht direkt weichzeichnen: clearlauncher muss das Bild selbst hinter die Fläche malen.
- clearlauncher verschiebt das Hintergrundbild beim Seitenwechsel nicht (kein `setWallpaperOffsets`). Das Bild steht also still, Android zeigt es mittig. Ein fester Ausschnitt je Fläche reicht.
- Lesen des Bildes braucht „Zugriff auf alle Dateien“ (`MANAGE_EXTERNAL_STORAGE`). Das gibt es schon: `hasWallpaperAccess()`, `rememberWallpaper()` in `ui/Wallpaper.kt` (bisher auf 720 px Breite verkleinert, nur für die Vorschau). Der Willkommensbildschirm fragt den Zugriff bereits ab.
- `MainActivity` hört schon auf `WallpaperManager.OnColorsChangedListener`; das meldet einen Hintergrundwechsel.
- minSdk 31 (Android 12), target 37. Eigene Shader (AGSL, `RuntimeShader`) gibt es erst ab Android 13.
- Heutige Flächen: Dock-Hintergrund (`DockRow` in `ui/Dock.kt`, Schalter, Farbe, Deckkraft, Eckenradius), Ordner (`FolderStyle`: Farbe, Deckkraft der Kachel, `FolderOverlay` mit `Surface`), Drawer (`AppDrawer`, `surfaceContainer` mit 97 % Deckkraft, fährt per `graphicsLayer` hoch), Kontextmenü (`Popup` mit `Surface` in `ui/ItemMenu.kt`, eigenes Fenster).

## Bauweisen

| Weg | Kurz | Ergebnis |
|---|---|---|
| **A. Eigene Lösung** | Hintergrundbild einmal pro Wechsel lesen und weichzeichnen; jede Glasfläche malt den passenden Ausschnitt hinter sich. Liquid Glass ab Android 13 über einen eigenen Shader. | **Gewählt (Timo).** Wenig Arbeit pro Bild, also flüssig; keine neue Bibliothek; volle Kontrolle. Nachteil: Den Shader-Look stimmen wir selbst ab. |
| B. Bibliothek „Backdrop“ (Kyant, AndroidLiquidGlass) | Hintergrundbild als eigene Ebene malen, die Bibliothek nimmt sie jedes Bild auf. | Abgelehnt: fremde Abhängigkeit, mehr Last bei Animationen, Milchglas bräuchte trotzdem eigenen Code. |
| C. Fensterunschärfe von Android | `setBackgroundBlurRadius` auf das Fenster. | Abgelehnt: wirkt nur auf ganze Fenster, nicht je Fläche, nicht auf jedem Gerät, kein Liquid Glass. |

## Entscheidungen

### Einstellung

- Neue Einstellung **„Glas“** mit:
  - **Art:** Aus (Standard) / Milchglas / Liquid Glass
  - **Unschärfe:** Stärke in Prozent (Regler in 5er-Schritten wie die übrigen)
  - **Tönung:** Farbe (Hintergrundbild / Hell / Dunkel, wie `PanelColor`) und Deckkraft
- Gilt für alle oben genannten Flächen gleich.
- *Mein Vorschlag:* Ort ist ein eigener Reiter „Glas“ auf der Seite „Darstellung“ (neben Icons, Home, Dock, Ordner, Drawer), mit Vorschau: Dock und ein geöffneter Ordner auf dem echten Hintergrundbild, der Drawer-Anfang darunter. Dazu ein Eintrag „Glas“ in der Liste der Hauptseite, der direkt diesen Reiter öffnet. Reset-Knopf der Seite setzt im Reiter „Glas“ auf „Aus“ und die Standardwerte zurück.
- *Mein Vorschlag:* Standardwerte, sobald man eine Art wählt: Unschärfe so, dass das Bild klar als weich erkennbar ist, Tönung „Hintergrundbild“ mit etwa 30 % Deckkraft. Feinabstimmung am Handy.

### Verhalten der Flächen

- **Dock:** Der bestehende Schalter „Hintergrund“ bleibt. Ist er an und Glas aktiv, wird die Fläche Glas statt Farbe (Eckenradius bleibt). Glas schaltet keinen Dock-Hintergrund ein. *(Mein Vorschlag.)*
- **Ordner:** Glas ersetzt die Farbe der Kachel hinter dem Ordner-Symbol und die Fläche des geöffneten Ordners. Deckkraft 0 % bei der Kachel heißt weiter „ohne Fläche“. *(Mein Vorschlag.)*
- **Drawer-Hintergrund eigens einstellbar** (Timo, 11.12.2026: manche wollen überall Liquid Glass, den Drawer aber weiter dunkel). Im Reiter „Drawer“ der Darstellungs-Seite ein Punkt **„Hintergrund“**: *Wie Glas-Einstellung* (Standard) / *Farbe* (Automatisch, Hintergrundbild, Hell, Dunkel, mit Deckkraft). „Automatisch“ ist die heutige Fläche (`surfaceContainer` des Themas, hell oder dunkel nach System) und mit 97 % der Standard, damit nach dem Update alles bleibt, wie es ist. Die Option „Automatisch“ gibt es nur beim Drawer, nicht in `PanelColor`. *(Mein Vorschlag.)* Wer den Drawer immer dunkel will, wählt „Dunkel“. / *Milchglas* / *Liquid Glass*. Die beiden Glas-Arten übernehmen Unschärfe und Tönung der globalen Glas-Einstellung, wirken aber auch, wenn global „Aus“ gewählt ist. *(Optionen und Standards: mein Vorschlag.)*- **Drawer:** Ist Glas gewählt (direkt oder über „Wie Glas-Einstellung“), wird die ganze Drawer-Fläche Glas. Das Glas fährt mit dem Drawer hoch, der Ausschnitt bleibt dabei bildschirmfest (das Bild „steht“, nur das Fenster darüber bewegt sich). Die Suchleiste behält in jedem Modus ihre eigene, etwas hellere Fläche darüber: eine halb durchsichtige Farbfläche auf dem Drawer, kein zweites Glas. *(Mein Vorschlag.)*
- **Menüs und Sheets:** Sprechblase des Kontextmenüs und die Sheets des Homescreens werden Glas. Die Sprechblase behält Spitze und dünnen Rand.
- **Menüs heißt:** Kontextmenü, Sortiermenü des Drawers (`DropdownMenu` in `AppDrawer.kt`) und die Sheets des Homescreens. Die geplante Agenda-Seite ist nicht Teil davon. *(Mein Vorschlag.)*
- **Lesbarkeit:** Auf Glas richtet sich die Textfarbe nach der Tönung, nicht nach dem Thema: bei „Hell“ dunkler Text, bei „Dunkel“ heller Text, bei „Hintergrundbild“ nach der Helligkeit des weichgezeichneten Bildes (wie heute `supportsDarkText` beim Homescreen). Ohne Glas bleibt alles wie heute. *(Mein Vorschlag.)*
- **Liquid Glass** verzerrt den Ausschnitt in einem schmalen Streifen am Rand der Fläche nach innen (Linse), die Mitte bleibt nur weichgezeichnet; dazu ein heller, oben stärkerer Glanzrand.

### Rückfälle

- **Android 12:** Liquid Glass wird zu Milchglas (ohne Linse, ohne Glanzrand oder mit einfachem hellen Rand).
- **Kein Dateizugriff:** Flächen zeigen die heutigen Farben. Im Reiter „Glas“ steht der Hinweis „Hintergrundbild lesen erlauben“, der zur Freigabe führt (wie heute in der Vorschau).
- **Keine Benachrichtigung** (Timo, 11.12.2026, ändert die frühere Entscheidung): Fehlt der Zugriff, reicht der Hinweis im Reiter „Glas“. Damit braucht clearlauncher kein Recht für Benachrichtigungen.
- **Live-Hintergrund oder Bild nicht lesbar:** Rückfall auf die heutigen Farben, Hinweis im Reiter „Glas“.

### Hintergrundbild

- clearlauncher liest das Hintergrundbild des Startbildschirms in Bildschirmgröße (nicht die 720-px-Vorschaufassung), ermittelt, wie Android es auf den Bildschirm legt (mittig zugeschnitten), und hält daraus eine weichgezeichnete Fassung bereit (gerne kleiner gerechnet, z. B. ein Viertel, weil sie ohnehin weich ist).
- Neu gelesen wird beim Hintergrundwechsel (Signal: der vorhandene `OnColorsChangedListener`), beim Ändern der Unschärfe und wenn der Zugriff neu erteilt wurde. Ohne Nachfrage.
- Liest nur, wenn irgendeine Fläche Glas nutzt (global oder nur der Drawer), damit „Aus“ nichts kostet.
- Der Reset-Knopf setzt im Reiter „Drawer“ auch den Drawer-Hintergrund zurück. *(Mein Vorschlag.)*

### Vorschau in den Einstellungen

Die Vorschau auf der Seite „Darstellung“ zeigt das Glas mit, auch in den Reitern Dock, Ordner und Drawer. Dort ist das Hintergrundbild verkleinert bzw. ausgeschnitten gemalt; das Glas muss zu diesem gemalten Bild passen, nicht zum Bildschirm.

## Abnahme

- Bei Unschärfe 0 und Tönung 0 % sieht man an der Glasfläche keine Kante: der Ausschnitt deckt sich genau mit dem Hintergrund (Prüfung am Handy, Dock und Drawer).
- Drawer öffnen/schließen und Ordner öffnen ruckeln im Release-Build nicht spürbar mehr als mit „Aus“.
- Hintergrund in Android wechseln → das Glas zeigt ohne Zutun das neue Bild.
- Zugriff entziehen → Flächen fallen auf Farben zurück, kein Absturz.

## Offen bzw. dem Bauenden überlassen

- Wie die Unschärfe gerechnet wird (z. B. `RenderEffect` über einen `RenderNode`/`HardwareRenderer`, oder eine eigene Stack-Blur), und die genaue Bildgröße.
- Wie jede Fläche ihre Lage auf dem Bildschirm kennt (auch in eigenen Fenstern wie `Popup` und Sheets, und während `graphicsLayer`-Verschiebungen) – Hauptsache, der Ausschnitt sitzt.
- Aufbau des Liquid-Glass-Shaders (Breite des Linsenrands, Stärke der Brechung, Glanz); wird am Handy mit Timo abgestimmt.
- Aufteilung in Teilschritte; sinnvoll erscheint: erst Bild lesen + Milchglas am Dock, dann die übrigen Flächen, dann Liquid Glass, zuletzt die Vorschau.

## Nachtrag nach dem Bau (11.12.2026)

- **Schriftfarbe:** Sie richtet sich nach der Mischung aus Tönung und der *durchschnittlichen* Helligkeit des ganzen Hintergrundbilds, nicht starr „Hell → dunkle Schrift“. Bei „Hell“ mit 30 % über einem dunklen Bild bleibt die Schrift also hell. Bekannte Grenze: Bei Bildern, die oben hell und unten dunkel sind, kann die Schrift an einer Stelle schwächer lesbar sein; dann hilft mehr Deckkraft der Tönung.
- **Linse:** folgt abgerundeten Rechtecken und Sprechblasen; Ordner-Kacheln in Icon-Formen wie dem Squircle bekommen Milchglas statt Linse.
- **Unschärfe 0 %:** Das Bild ist vierfach verkleinert und wirkt daher leicht weich, nie ganz scharf.
- **Drawer-Rückfall:** Kann gewähltes Glas nicht gezeigt werden, erscheint der Drawer wie bisher („Automatisch“, 97 %), nicht in einer ausgeblendeten Farbe.
