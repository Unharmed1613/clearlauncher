# clearlauncher MVP – Design

Stand: 11.12.2026 · Grundlage: [clearlauncher.md](../../../clearlauncher.md), Ausbaustufe 1

## 1. Absicht und Warum

Nova Launcher ist seit Januar 2026 bei einem neuen Eigentümer und enthält Werbe- und Tracking-Code. Es fehlt ein klassischer, stark anpassbarer Launcher (Raster, Dock, Drawer) **ohne Werbung und Tracking**. clearlauncher soll diese Lücke füllen.

Das MVP ist zuerst **für den eigenen Alltagsgebrauch von Timo** auf dem eigenen Handy gedacht, nicht für den Play Store. Es muss stabil genug sein, um es als Standard-Launcher zu nutzen.

Das Alleinstellungsmerkmal ist die **Live-Vorschau in jeder Einstellung**: Man sieht das Ergebnis, während man den Regler zieht, statt blind zu ändern und zum Homescreen zu wechseln.

## 2. Ziele (MVP-Umfang)

1. Homescreen mit frei wählbarem Raster (Spalten × Zeilen), mehreren Seiten und Innenabständen
2. Dock mit einstellbarer Icon-Anzahl und Hintergrund (Farbe, Transparenz, Eckenradius, schwebend oder randlos)
3. Vertikaler App-Drawer, A–Z sortiert, mit Suchfeld; eigenes Raster (Spalten)
4. Icongröße und Beschriftung **getrennt** für Homescreen, Dock und Drawer
5. Icon-Packs (ein globales Pack)
6. Einfache Ordner auf Homescreen und im Dock
7. Normale Android-Widgets platzieren und in der Größe ändern
8. Backup und Wiederherstellung von Layout und Einstellungen als Datei
9. Live-Vorschau in allen Einstellungen (Details in Abschnitt 7)

## 3. Nicht-Ziele (kommen später oder gar nicht)

- Alles aus Stufe 2 und 3: Agenda-Widget, Gesten, Benachrichtigungspunkte, Apps ausblenden, Drawer-Tabs und -Ordner, Material-You-Farben, Dock-Seiten, automatische Kategorien, Subgrid, Widget-Stapel, Scroll-Effekte, Nova-Import, eigene Widgets
- Querformat- und Tablet-Layouts: Der Launcher ist im MVP auf Hochformat fixiert
- Unschärfe („Frosted glass“), Drawer als Karte oder horizontal, andere Sortierungen als A–Z
- App-Shortcuts (Long-Press-Shortcuts der Apps, angepinnte Shortcuts von Apps)
- Icon-Pack pro Bereich und Icon pro App einzeln tauschen
- Unsplash-Hintergründe; Hintergrund wird über die System-Auswahl gesetzt
- Play-Store-Veröffentlichung, Release-Signierung, Datenschutzerklärung

## 4. Anti-Ziele (wäre ein Fehlschlag, auch wenn es technisch funktioniert)

- **Jegliche Netzwerkverbindung, Analytics, Crash-Reporting-Dienste, Werbung.** Das MVP deklariert keine `INTERNET`-Berechtigung.
- Eine Vorschau, die anders aussieht als das echte Ergebnis
- Ein Homescreen, der ruckelt oder beim Zurückkehren sichtbar neu lädt
- Datenverlust des Layouts (z. B. nach Absturz, App-Update oder fehlerhaftem Import)

## 5. Rahmenbedingungen

- **Plattform:** Android, Kotlin, Jetpack Compose (Material 3)
- **minSdk 31** (Android 12), compileSdk/targetSdk 36. Installiert sind die SDK-Plattformen 35–37.1 und Build-Tools 36.
- Lokal vorhanden: JDK 17, Android SDK unter `%LOCALAPPDATA%\Android\Sdk`. Gradle läuft über den Wrapper.
- Die globale Web-Frontend-Vorgabe (shadcn usw.) gilt hier nicht, weil es eine native Android-App ist.

## 6. Ansätze

| Ansatz | Vorteil | Nachteil |
| --- | --- | --- |
| **A) Neu in Compose (gewählt)** | Die Vorschau nutzt dieselben Komponenten wie der Homescreen. Der Code ist überschaubar. | Drag & Drop, Widget-Größenänderung und Paketänderungen müssen selbst gebaut werden. |
| B) Lawnchair (Launcher3) forken | Drag & Drop, Widgets und Icon-Packs sind ausgereift. | Riesige View-basierte Codebasis. Eine Live-Vorschau mit denselben Komponenten ist praktisch nicht machbar. GPL und ständiges Nachziehen von Upstream. |
| C) Kvaesitso forken | Compose-basiert | Auf Suche ausgelegt, ohne klassisches Raster und Dock. Fast alles müsste umgebaut werden. |

**Entscheidung:** A. Ich habe A empfohlen, weil die Live-Vorschau das Kernprinzip ist und nur bei A natürlich entsteht. Timo hat nicht widersprochen und ist mit dem Icon weitergegangen. Die Wahl ist also meine Empfehlung, nicht ausdrücklich von ihm getroffen.

## 7. Aufbau

### 7.1 Projekt und Ordner *(meine Entscheidung)*

- Der Code liegt in **`C:\dev\clearlauncher`** mit eigenem Git-Repo, **nicht** in „Meine Ablage“. Gradle erzeugt tausende Build-Dateien, und Google Drive würde sie synchronisieren und sperren.
- Dieses Dokument und die Feature-Liste bleiben in Drive. Eine Kopie des Dokuments kommt beim Anlegen ins Repo unter `docs/`.
- Ein einziges Gradle-Modul `app`, Paketname `app.clearlauncher`, Version-Catalog (`libs.versions.toml`)
- Icon-Ressourcen aus `design/icon/res/` werden nach `app/src/main/res/` kopiert.

### 7.2 Bibliotheken *(meine Entscheidung)*

Compose-BOM, Material 3, Navigation Compose, DataStore, Room (über KSP), kotlinx.serialization, Coroutines/Flow. **Keine Dependency-Injection-Bibliothek**: ein einfacher, manueller `AppContainer` reicht. Keine Drag-&-Drop-Bibliothek: Das Ziehen wird selbst auf Compose-Gesten gebaut, weil es zwischen Seiten, Dock und Ordnern funktionieren muss.

### 7.3 Pakete

```
app.clearlauncher
├─ data/apps        App-Liste über LauncherApps, Paket-Änderungen, Icon-Laden und -Cache
├─ data/iconpack    Icon-Packs finden und appfilter.xml parsen
├─ data/layout      Room: Homescreen-, Dock- und Ordnerinhalte
├─ data/settings    Einstellungsmodell und DataStore
├─ data/backup      Export und Import als JSON
├─ widgets          AppWidgetHost, Binden, Konfigurieren, Größen
├─ ui/launcher      Hauptaktivität: Homescreen, Dock, Drawer, Ordner, Drag & Drop
├─ ui/components    gemeinsame Komponenten: Icon, Raster, Dock, Drawer-Raster, Ordner
└─ ui/settings      Einstellungsbildschirme mit Vorschau
```

### 7.4 Einstellungsmodell

Ein unveränderliches `LauncherSettings` (data class, `@Serializable`), gespeichert als JSON in DataStore:

```
LauncherSettings
├─ home:   gridColumns, gridRows, paddingH, paddingV, pageCount, defaultPage, icon: IconStyle
├─ dock:   enabled, iconCount, background: DockBackground, marginH, marginBottom, iconSpacing, icon: IconStyle
├─ drawer: columns, backgroundColor, backgroundAlpha, searchOnTop, icon: IconStyle
├─ folder: previewBackgroundColor, previewBackgroundAlpha, openBackgroundColor, columns
└─ iconPack: packageName?           (null = System-Icons)

IconStyle:      sizePercent (50–150), labelVisible, labelSizeSp, labelColor, labelMaxLines (1|2), labelShadow
DockBackground: style (NONE | FLOATING | EDGE_TO_EDGE), color, alpha, cornerRadiusDp
```

Jedes Feld hat einen Standardwert. Eine `schemaVersion` steht im JSON, damit sich spätere Felder migrieren lassen. Unbekannte Felder werden beim Lesen ignoriert, fehlende bekommen den Standardwert.

### 7.5 Layout-Datenmodell (Room)

Tabelle `items`:

| Spalte | Bedeutung |
| --- | --- |
| id | Primärschlüssel |
| container | `HOME`, `DOCK` oder die id eines Ordners |
| page | Seite auf dem Homescreen (bei Dock/Ordner 0) |
| x, y | Rasterzelle; im Dock ist x die Position, im Ordner die Reihenfolge |
| spanX, spanY | Größe (Apps 1×1, Widgets beliebig) |
| type | `APP`, `FOLDER`, `WIDGET` |
| packageName, className, userSerial | für Apps; `userSerial` unterscheidet das Arbeitsprofil |
| appWidgetId, providerPackage, providerClass | für Widgets |
| title | Ordnername oder eigener App-Name (MVP: nur Ordner) |

Alle Änderungen laufen über ein `LayoutRepository` mit Transaktionen. Die UI beobachtet einen `Flow<Workspace>`.

**Kollisionsregel:** Auf dem Homescreen darf sich nichts überlappen. Ein Ablegen auf einer belegten Zelle verschiebt nichts. Ist die Zelle von einer App belegt, entsteht ein Ordner, ist sie von einem Ordner belegt, wird die App hinzugefügt, sonst wird das Ablegen abgewiesen und das Element springt zurück. Die Platzierungslogik (`GridOccupancy`) ist reiner Kotlin-Code ohne Android-Abhängigkeit und vollständig unit-getestet.

**Verkleinern des Rasters:** Passen Elemente nicht mehr hinein, werden sie auf freie Zellen derselben Seite verschoben, sonst auf neue Seiten am Ende. Es wird nie etwas gelöscht. Die Vorschau zeigt das Ergebnis, bevor gespeichert wird.

- **Untergrenze** *(meine Entscheidung)*: Das Raster lässt sich nicht kleiner stellen als das größte Widget in seiner Mindestgröße (`minResizeWidth/Height`, in Zellen umgerechnet). Widgets, die größer als das neue Raster sind, werden zuerst auf ihre Mindestgröße verkleinert. Der Regler stoppt an dieser Grenze, und ein Hinweis nennt das Widget, das sie setzt.
- **Umschreiben erst beim Verlassen** *(meine Entscheidung)*: Rasteränderungen verändern Room nicht beim Loslassen des Reglers. Solange der Homescreen-Bildschirm offen ist, berechnet die Vorschau die Verschiebung immer **vom Layout beim Öffnen** aus. Stellt man das Raster wieder größer oder drückt Rückgängig, stehen die Elemente also wieder an ihrem alten Platz. Erst beim Verlassen des Bildschirms werden Rastergröße und verschobenes Layout gemeinsam in einer Transaktion gespeichert. Zusätzlich wird vorher eine interne Sicherung des Layouts abgelegt (dieselbe wie vor einem Import, siehe 7.12).

### 7.6 Apps und Icons

- Die App-Liste kommt aus `LauncherApps.getActivityList` für alle Nutzerprofile. Apps aus dem Arbeitsprofil tragen das System-Badge. `LauncherApps.Callback` hält die Liste aktuell. Deinstallierte Apps verschwinden auch vom Homescreen, aus dem Dock und aus Ordnern. Leere Ordner werden aufgelöst.
- Icons werden als Bitmap in passender Größe geladen und in einem `LruCache` gehalten. Damit der Homescreen nicht neu lädt, wird der Cache beim Start vorgewärmt.
- Die Sortierung erfolgt mit `Collator` (Deutsch, Umlaute korrekt), die Suche ist ein Teilstring-Vergleich ohne Groß-/Kleinschreibung und ohne Akzente.

### 7.7 Icon-Packs

- Packs werden über die üblichen Intents gefunden (`org.adw.launcher.THEMES`, `com.novalauncher.THEME`, `com.gau.go.launcherex.theme`).
- `appfilter.xml` wird aus `res/xml` oder `assets` gelesen: `ComponentInfo{paket/klasse}` → Drawable-Name.
- Nicht abgedeckte Apps behalten ihr System-Icon. `iconback`/`iconmask`/`iconupon`/`scale` werden im MVP **nicht** angewendet *(meine Entscheidung; das wäre ein kleines Folgepaket)*.
- Der Parser ist unit-getestet mit Beispiel-XML-Dateien.

### 7.8 Homescreen, Dock, Drawer, Ordner

- **Homescreen:** `HorizontalPager` mit N Seiten, Raster als eigenes Layout. Langes Drücken auf eine leere Stelle öffnet ein Menü: Widgets, Hintergrund (System-Auswahl), Einstellungen. Seiten werden im Einstellungsbildschirm hinzugefügt und entfernt; eine Seite mit Inhalt lässt sich nur entfernen, wenn man bestätigt, dass ihr Inhalt auf die vorherige Seite verschoben wird (bzw. auf neue freie Plätze).
- **Dock:** eine Zeile mit `iconCount` Plätzen. Bei `EDGE_TO_EDGE` reicht der Hintergrund bis hinter die Navigationsleiste.
- **Drawer:** wird per Wisch nach oben auf dem Homescreen geöffnet. Vertikales Raster, Suchfeld oben (Tastatur erst nach Tippen). Wisch nach unten am Listenanfang oder Zurück schließt ihn.
- **Long-Press auf eine App:** Menü mit App-Info, Deinstallieren, Vom Homescreen entfernen (nur auf Homescreen/Dock). Weiterziehen startet Drag & Drop.
- **Drag & Drop:** von Homescreen, Dock, Drawer und aus einem geöffneten Ordner. Am Bildschirmrand wird nach kurzer Verzögerung die Seite gewechselt. Oben erscheint ein Ziel „Entfernen“ (entfernt nur die Verknüpfung, nicht die App).
- **Ordner:** entsteht durch Ablegen einer App auf einer anderen. Symbol: 2×2-Vorschau der ersten vier Apps auf rundem Hintergrund. Tippen öffnet ein Overlay mit Raster und Namen, der Name ist dort editierbar. Ein Ordner mit nur einer App wird aufgelöst.
- **Statusleiste und Navigationsleiste** sind transparent (edge-to-edge). Die Hintergrundbild-Darstellung übernimmt das System über das Theme-Attribut `windowShowWallpaper`.

### 7.9 Widgets

- Eigener `AppWidgetHost` (Host-ID fest), `startListening` in `onStart`, `stopListening` in `onStop`.
- **Widget-Auswahl:** eigener Bildschirm, nach App gruppiert, mit Vorschaubild (`previewImage` bzw. `previewLayout`) und Standardgröße
- **Hinzufügen:** `allocateAppWidgetId`, dann `bindAppWidgetIdIfAllowed`. Ist das nicht erlaubt, folgt der System-Dialog `ACTION_APPWIDGET_BIND`. Danach wird, falls vorhanden, die Konfigurations-Aktivität über `startAppWidgetConfigureActivityForResult` gestartet. Bei Abbruch wird die ID wieder freigegeben.
- **Anzeige:** `AppWidgetHostView` über `AndroidView` in Compose eingebettet. Nach jeder Größenänderung wird `updateAppWidgetSize` mit der Liste der `SizeF`-Größen gemeldet (API 31).
- **Größe ändern:** Langes Drücken auf ein Widget zeigt einen Rahmen mit Griffen. Er rastet an Zellen ein und respektiert `minResizeWidth/Height` und `maxResizeWidth/Height`.
- **Entfernen** gibt die ID mit `deleteAppWidgetId` frei. Beim Start werden verwaiste IDs (im Host, aber nicht in Room) aufgeräumt.

### 7.10 Live-Vorschau in den Einstellungen

Das Herzstück, darum konkret:

- **Gleiche Komponenten:** `HomeContent`, `DockContent`, `DrawerContent` und `FolderContent` sind reine Composables. Sie bekommen `settings`, `workspace` und `apps` als Parameter und haben einen `mode: Live | Preview`. Der echte Launcher und die Vorschau rufen sie gleich auf. Im Preview-Modus sind Gesten ausgeschaltet. Die Vorschau zeigt die **echten** Apps, Icons und Layout-Inhalte.
- **Bildschirmaufteilung:** Oben steht die Vorschau (etwa 45 % der Höhe, feste Position), darunter scrollen die Regler. Die Vorschau rendert in der echten Bildschirmgröße und wird per `graphicsLayer` verkleinert, damit Abstände und Proportionen stimmen.
- **Echtes Hintergrundbild:** Die Einstellungs-Aktivität hat ebenfalls `windowShowWallpaper`. Der Bereich hinter der Vorschau ist transparent, der Bereich der Regler hat einen deckenden Hintergrund.
- **Widgets in der Vorschau:** Ein `AppWidgetHostView` kann nicht an zwei Stellen gleichzeitig hängen. Die Vorschau zeigt daher ein **Bild des Widgets**, das beim Verlassen des Homescreens aufgenommen wird. Fehlt es, wird das Vorschaubild des Anbieters gezeigt.
- **Entwurf:** Ein `SettingsEditor` hält `committed` (Stand beim Öffnen) und `draft` als `StateFlow`. Jede Regleränderung aktualisiert `draft` sofort (auch während des Ziehens), die Vorschau rendert `draft`. Gespeichert wird beim Loslassen des Reglers und beim Verlassen des Bildschirms; ein Verwerfen-Schritt existiert nicht, dafür gibt es Rückgängig.
- **Welcher Bereich:** Jeder Einstellungsbildschirm sagt der Vorschau, was sie zeigen soll: Homescreen mit Dock, nur Dock vergrößert, geöffneter Drawer oder geöffneter Ordner.
- **Vorher/Nachher:** Ein Schalter an der Vorschau zeigt, solange er gedrückt wird, `committed` statt `draft`.
- **Rückgängig pro Einstellung:** Jedes Feld merkt sich seinen Wert beim Öffnen des Bildschirms. Ein kleines Rückgängig-Symbol erscheint neben geänderten Reglern und setzt das Feld auf diesen Wert zurück.
- **Auf Standard zurücksetzen** pro Bereich (Homescreen, Dock, Drawer, Ordner) mit Bestätigung
- **Tippen in der Vorschau:** Jedes Element meldet seinen Bereich (z. B. Dock). Ein Tippen springt zu dessen Einstellungen.
- **Raster ändern:** Die Vorschau zeigt, wie Elemente verschoben würden (siehe 7.5). Erst beim Speichern wird das Layout in Room umgeschrieben.

### 7.11 Einstellungen: Gliederung

Startseite der Einstellungen: Homescreen · Dock · App-Drawer · Icons (Icon-Pack) · Ordner · Backup · Info (Version, „keine Daten verlassen das Gerät“) · Als Standard-Launcher festlegen (`RoleManager.ROLE_HOME`).

### 7.12 Backup

- **Export:** eine Datei `clearlauncher-backup-JJJJ-MM-TT.json` über den System-Dateidialog (`CreateDocument`). Inhalt: `schemaVersion`, `settings`, `items` (Widgets mit Anbieter, aber ohne ID)
- **Import:** `OpenDocument`, Prüfung von Version und Struktur, dann **Vorschau** der importierten Einstellungen und Bestätigung. Vor dem Import wird der aktuelle Stand automatisch als interne Sicherung abgelegt, damit ein Fehlimport rückgängig zu machen ist.
- Apps, die nicht installiert sind, werden übersprungen und in einer Meldung gezählt. Widgets werden zu Platzhaltern „Tippen zum Einrichten“, die das Binden neu anstoßen.
- Android Auto Backup wird abgeschaltet (`allowBackup=false`), damit es nur einen Weg gibt *(meine Entscheidung)*.

## 8. Tests und Qualität

- **Unit-Tests (JVM)**, testgetrieben geschrieben: `GridOccupancy` und Platzierung, Raster-Verkleinerung, `appfilter.xml`-Parser, Backup-Roundtrip und Migration, `SettingsEditor` (Entwurf, Rückgängig, Zurücksetzen), Such- und Sortierlogik.
- **Room-Tests** für das `LayoutRepository` (instrumentiert oder Robolectric, Wahl beim Entwickler)
- **Manuell auf dem Gerät** nach jedem größeren Schritt: als Standard-Launcher setzen, App installieren/deinstallieren, Widgets hinzufügen und skalieren, Backup exportieren und in einer frischen Installation importieren
- Debug-Builds werden über adb (`platform-tools`) installiert.

## 9. Reihenfolge *(Vorschlag für den Plan)*

1. Projekt anlegen, Icon einbinden, als Home-App startbar, App-Liste im Drawer mit Suche
2. Einstellungsmodell, DataStore, Icon-Darstellung pro Bereich
3. Homescreen-Raster mit Seiten und Dock, Room-Layout
4. Drag & Drop und Ordner
5. Einstellungsbildschirme mit Live-Vorschau
6. Widgets
7. Icon-Packs
8. Backup

So ist nach Schritt 3 bereits ein benutzbarer Launcher da, und die Vorschau (Schritt 5) baut auf fertigen Komponenten auf.

## 10. Dem Entwickler überlassen

Konkrete Standardwerte (Rastergröße, Farben, Abstände), Animationen und Übergänge, die genaue Optik der Einstellungsbildschirme im Rahmen von Material 3, Klassen- und Dateinamen unterhalb der Paketstruktur, Robolectric oder instrumentierte Tests.

## 11. Meine Entscheidungen auf einen Blick (bitte prüfen)

- Code in `C:\dev\clearlauncher`, nicht in Drive
- minSdk 31, nur Hochformat
- Ein globales Icon-Pack; keine `iconback/iconmask`-Behandlung; kein Icon-Tausch pro App
- Keine App-Shortcuts im MVP
- Kein `INTERNET`-Recht
- Widgets in der Vorschau als Bild
- Speichern beim Loslassen des Reglers, kein „Abbrechen“ – außer bei der Rastergröße: Die wird erst beim Verlassen des Bildschirms ins Layout geschrieben, bis dahin lässt sie sich verlustfrei zurückdrehen
- Raster nicht kleiner als das größte Widget in Mindestgröße
- Android Auto Backup aus
- Long-Press-Menü mit App-Info, Deinstallieren, Entfernen
