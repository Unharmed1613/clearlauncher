# Hintergrund übernehmen (ohne „Zugriff auf alle Dateien“) – Entwurf

Stand 13.12.2026. Grundlage: Gespräch mit Timo am 13.12.2026 und der Ablauf von Smart Launcher, am Handy angesehen. Von Timo freigegeben und am 13.12.2026 im Branch `take-wallpaper` gebaut. Der Aufnahme-Versuch auf dem A069 ist gelungen (siehe Risiken). Code der Test-App: `C:\Users\localuser\code\clearlauncher-capture-test`.

## Wozu

In den Einstellungen soll man Änderungen sofort auf dem echten Hintergrundbild mit echten Apps sehen, auch in der Version aus dem Play Store. Heute fehlen dort das Hintergrundbild in der Vorschau und das ganze Glas, weil clearlauncher das Bild nur mit „Zugriff auf alle Dateien“ lesen kann und Google dieses Recht für Launcher nicht vorsieht.

## Ziele

- Vorschau mit echtem Hintergrund und Live-Änderungen in beiden Versionen
- Milchglas, Liquid Glass und weicher Agenda-Hintergrund in beiden Versionen
- „Zugriff auf alle Dateien“ fällt überall weg, auch auf der Willkommensseite

## Nicht-Ziele

- Kein Glas bei Live-Hintergründen
- Keine Auswahl eigener Fotos in clearlauncher („Andere Hintergründe“ bleibt)
- Keine Benachrichtigung von Android; die bräuchte ein weiteres Recht

## Was es auf keinen Fall werden darf

- Eine Aufnahme, die etwas anderes als den leeren Hintergrund enthält oder länger läuft als für ein Bild nötig
- Glas, das noch das alte Hintergrundbild zeigt

## Wege

| Weg | Abwägung |
|---|---|
| **Eigene Kopie, sonst Aufnahme** | Vorschlag, auf Basis von Timos Wunsch „wie Smart Launcher“. Geht mit jedem festen Bild. Androids Dialog nur bei Bildern, die woanders gesetzt wurden. |
| Immer Aufnahme | Genau wie Smart Launcher, aber auch bei Bildern aus clearlauncher mit Dialog. |
| Nur eigene Kopie | Ganz ohne Dialog, aber kein Glas bei Bildern von woanders. |
| Zugriff auf alle Dateien | Wie bisher; im Play Store nicht möglich. |

## Ablauf

**Bild in clearlauncher gewählt (Unsplash):** clearlauncher setzt das Bild und speichert zugleich eine Kopie. Keine Rückfrage. Nur wenn der Startbildschirm betroffen ist, nicht beim Sperrbildschirm allein.

**Mitgeliefertes Wellenbild (Schalter auf der Willkommensseite, ab Werk an):** Wie ein Bild aus clearlauncher: Beim Setzen wird zugleich die Kopie gespeichert. Wer den Schalter anlässt, sieht Liquid Glass also direkt nach der Einrichtung, ohne Rückfrage und ohne Aufnahme. Das gilt auch in der Play-Version. Wer ihn ausschaltet, behält sein Bild und bekommt den Hinweis „Übernehmen“ wie unten.

**Bild woanders gewählt:**

1. clearlauncher erkennt den Wechsel an der Nummer, die Android jedem Hintergrundbild gibt (`getWallpaperId`, braucht kein Recht).
2. Glas und Agenda zeigen bis dahin normale Farben. In der Vorschau scheint der echte Hintergrund durch, sie stimmt also auch ohne Aufnahme.
3. Hinweis „Hintergrund geändert – Übernehmen“: in der Vorschau, im Reiter „Glas“ und, nur bei eingeschaltetem Glas, einmal je Wechsel als wegwischbare Karte auf dem Homescreen.
4. Nach dem Tippen eine kurze Erklärung: „Android fragt gleich, ob du den Bildschirm teilen willst. clearlauncher nimmt ein einziges Bild von deinem leeren Hintergrund auf. Es bleibt auf dem Handy.“
5. Androids Dialog „Bildschirm teilen“.
6. Eine leere Seite ohne Leisten zeigt nur den Hintergrund. clearlauncher nimmt ein Bild auf und beendet das Teilen sofort.
7. Vorschau, Glas und Agenda nutzen das neue Bild.

Bei Abbruch bleibt alles, wie es war, und der Hinweis in den Einstellungen bleibt stehen.

## Technik

- **Speicher:** ein Bild in Bildschirmgröße im privaten Ordner der App, dazu die Nummer des Hintergrundbilds. Passt die Nummer nicht mehr, gilt das Bild als veraltet. Nicht Teil der Sicherung.
- **Aufnahme:** `MediaProjection` mit `createConfigForDefaultDisplay()`, Vordergrunddienst vom Typ `mediaProjection`, ein Bild über `ImageReader`, danach sofort beenden. Aufgenommen wird erst, wenn die eigene leere Seite den Fokus hat. Die Zustimmung gilt je Aufnahme, Android erlaubt keine Wiederverwendung.
- **Quelle tauschen:** `GlassImages` und `rememberWallpaper` lesen die gespeicherte Kopie statt `WallpaperManager.drawable`. Unschärfe, Shader und Ausschnitte bleiben.
- **Vorschau ohne Kopie:** Die Vorschau-Karte wird durchsichtig; heute liegt eine deckende Farbfläche dahinter.
- **Aufräumen:** `MANAGE_EXTERNAL_STORAGE`, `WALLPAPER_ACCESS`/`canReadWallpaper`, die Zeile auf der Willkommensseite und die Play-Sonderfälle („Auf dunkler Fläche“, fehlender Reiter „Glas“) entfallen.
- **Play-Variante:** braucht einen `queries`-Eintrag für `WallpaperService`, damit sie Live-Hintergründe erkennt.

## Risiken

- **Saubere Aufnahme (geklärt am 13.12.2026 auf dem A069):** Das erste Bild kam nach 58 ms in voller Auflösung (1224 x 2720), ohne Statusleiste, Navigationsleiste oder Teilen-Symbol. Im Vergleich mit dem echten Hintergrund sah Timo keine Kante. Das erste Bild reicht, eine Wartezeit ist nicht nötig; gestartet wurde 600 ms, nachdem die leere Seite den Fokus hatte. Andere Handys sind nicht geprüft.
- **Google:** Die Aufnahme muss in der Play Console erklärt werden, mit Beschreibung und Video. Googles Beispiel spricht vom Übertragen auf einen externen Bildschirm; ein einzelnes Bild kommt dort nicht vor. Lehnt Google ab, bleibt im Play Store der Weg mit der eigenen Kopie; mit dem Wellenbild hat dann trotzdem jeder Glas, der es beim Start übernimmt.
- **Nach dem Update:** Wer Glas nutzt, sieht normale Farben, bis er den Hintergrund einmal übernommen hat.

## Dokumente

Datenschutzerklärung der App, Play-Checkliste, Datensicherheit, Changelog, Funktionsliste und Entscheidungen im selben Zug nachführen.

## Fertig, wenn

- Play-Testvariante auf dem A069: Vorschau, Milchglas und Liquid Glass mit einem Unsplash-Bild ohne Rückfrage und mit einem fremden Bild nach „Übernehmen“
- Play-Testvariante frisch installiert, Wellenbild übernommen: Liquid Glass ist sofort da, ohne Dialog
- Der Glas-Ausschnitt passt genau zum Hintergrund dahinter
- Nach einem Wechsel nie Glas mit dem alten Bild
- Abbruch, Live-Hintergrund und Neustart der App geprüft
