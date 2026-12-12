# Icon-Packs und Icon pro App – Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Ein globaler Icon-Pack (ADW/Nova-Format) plus Name, Pack-Icon oder Galeriebild pro App, überall im Launcher, mit Sicherung.

**Architecture:** Die Einstellungen liegen im bestehenden `Layout` (damit automatisch in `layout.json` und in der Sicherung): `Appearance.iconPack`/`iconPackFallback` und `Layout.appEdits`. Ein neuer `IconPacks`-Dienst findet Packs, liest `appfilter.xml` und lädt Bilder. `AppRepository` bekommt den Zustand über `setIconSettings(...)` aus `LauncherModel` und löst Icons in der festgelegten Reihenfolge auf; eigene Namen setzt es direkt in `AppInfo.label`.

**Tech Stack:** Kotlin, Jetpack Compose, kotlinx.serialization, JUnit 4 (+ `net.sf.kxml:kxml2` nur für Tests als XmlPullParser).

**Spec:** `docs/superpowers/specs/2026-12-11-icon-packs-design.md`

## Global Constraints

- minSdk 31, Paket `eu.clearlauncher.app`, keine neuen Laufzeit-Abhängigkeiten.
- UI-Texte deutsch, exakt: Einstellung „Icon-Pack“, Option „System“, Schalter „Fehlende Icons an Pack anpassen“, Menüeintrag „Bearbeiten“, Blatt-Abschnitte „Name“, „Icon aus Pack“, „Eigenes Bild“, Knopf „Zurücksetzen“, Hinweis „Icon-Pack „<Name>“ nicht installiert“.
- Reihenfolge der Icon-Auflösung (Spec): eigenes Bild → Pro-App-Pack-Icon → globaler Pack-Eintrag → Vorlage (Schalter an, Vorlage vorhanden) → wie heute.
- Pack-Icons werden nie in die Icon-Form geschnitten; Arbeitsprofil-Abzeichen bleibt.
- Nicht installierter Pack: Wahl bleibt gespeichert, angezeigt wird das Original.
- App deinstalliert: ihre `AppEdit` und ihr PNG werden gelöscht.
- `resetGlobalIcons` setzt auch `iconPack = null`, `iconPackFallback = true`; `appEdits` bleiben bei allen Resets.
- `BACKUP_VERSION` bleibt 1.
- Gradle immer über das PowerShell-Tool (`.\gradlew.bat …`), nicht im Bash-Tool.

## Review Focus

1. **Kaputter oder exotischer Pack** (kein `appfilter.xml`, fehlerhaftes XML, Drawable-Name existiert nicht, Pack-Ressourcen werfen) → Original-Icon, kein Absturz, kein leeres Icon. Test in Task 2 (`malformedXmlGivesEmptyFilter`), Schutz per `runCatching` in Task 3.
2. **Pack während des Betriebs deinstalliert/aktualisiert** → Icons fallen ohne Neustart aufs Original zurück bzw. laden neu. Task 4 (`packNotInstalledFallsBackToOriginal`) + Paket-Callback in Task 4.
3. **Eigener Name leer oder nur Leerzeichen** → zählt als „kein eigener Name“. Test in Task 1 (`blankLabelClearsIt`).
4. **Suche nach dem Originalnamen einer umbenannten App** findet sie weiter. Test in Task 4 (`searchMatchesOriginalLabel`).
5. **Sicherung mit Pack oder Bild, das auf dem neuen Handy fehlt** → Wahl auf „System“, verlorene Pro-App-Icons in der Meldung gezählt, Name bleibt. Test in Task 6.

---

### Task 1: Datenmodell und Layout-Operationen

**Files:**
- Modify: `app/src/main/java/eu/clearlauncher/app/model/Appearance.kt` (Feld in `Appearance`, `resetGlobalIcons`)
- Modify: `app/src/main/java/eu/clearlauncher/app/model/Layout.kt` (neue Typen, Feld in `Layout`)
- Modify: `app/src/main/java/eu/clearlauncher/app/model/LayoutOps.kt` (`removePackage`, neue Ops)
- Modify: `app/src/main/java/eu/clearlauncher/app/model/Backup.kt` (`mapApps`, `keepInstalled`)
- Test: `app/src/test/java/eu/clearlauncher/app/model/AppEditsTest.kt`

**Interfaces:**
- Produces:
  - `Appearance.iconPack: String? = null` (Paketname), `Appearance.iconPackFallback: Boolean = true`
  - `@Serializable sealed interface CustomIcon` mit `@SerialName("pack") data class Pack(val pack: String, val drawable: String)` und `@SerialName("image") data class Image(val file: String)` (Dateiname in `filesDir/icons/`)
  - `@Serializable data class AppEdit(val app: AppKey, val label: String? = null, val icon: CustomIcon? = null)`
  - `Layout.appEdits: List<AppEdit> = emptyList()`
  - `fun Layout.appEdit(app: AppKey): AppEdit?`
  - `fun Layout.setAppLabel(app: AppKey, label: String?): Layout` (blank → null)
  - `fun Layout.setAppIcon(app: AppKey, icon: CustomIcon?): Layout`
  - `fun Layout.resetAppEdit(app: AppKey): Layout`
  - Eine `AppEdit` mit `label == null && icon == null` wird immer aus der Liste entfernt.

- [ ] **Step 1: Failing tests schreiben** – `AppEditsTest`:
  - `setLabelAddsEdit`: `Layout().setAppLabel(k, "Mail").appEdit(k) == AppEdit(k, "Mail")`
  - `blankLabelClearsIt`: Label „Mail“, dann `setAppLabel(k, "  ")` → `appEdits` leer
  - `setIconKeepsLabel`: Label + `setAppIcon(k, CustomIcon.Pack("p", "d"))` → beides gesetzt
  - `resetRemovesEdit`: → `appEdit(k) == null`
  - `removePackageDropsEdits`: Edits für `k` (pkg „a“, user 0) und `k2` (pkg „b“) → nach `removePackage("a", 0)` nur `k2`
  - `mapUsersMapsEdits`: `mapUsers { 10 }` → `appEdits[0].app.userSerial == 10`
  - `keepInstalledDropsMissingAndRenames`: resolve gibt für `k` null, für `k2` `k2b` → nur `AppEdit(k2b, …)`; die Zahl der fehlenden Apps ändert sich durch Edits **nicht** (Edits zählen nicht als platzierte Apps)
  - `resetGlobalIconsResetsPack`: `appearance.copy(iconPack = "p", iconPackFallback = false)` → nach `resetGlobalIcons()` `null`/`true`, `appEdits` unverändert
  - `oldLayoutJsonStillLoads`: JSON ohne die neuen Felder dekodiert (`Json { ignoreUnknownKeys = true }`) mit Standardwerten
- [ ] **Step 2: Ausführen, Fehlschlag prüfen** – `.\gradlew.bat :app:testDebugUnitTest --tests "*AppEditsTest"` → Kompilierfehler/FAIL
- [ ] **Step 3: Implementieren** wie in Interfaces; `removePackage`, `mapApps` und `keepInstalled` um `appEdits` ergänzen (filtern bzw. `app` mappen, `distinctBy { it.app }` nach dem Mappen).
- [ ] **Step 4: Alle Unit-Tests grün** – `.\gradlew.bat :app:testDebugUnitTest` → BUILD SUCCESSFUL
- [ ] **Step 5: Commit** – `git commit -m "Icon-Packs: Datenmodell für Pack-Wahl und Änderungen pro App"`

### Task 2: appfilter.xml lesen

**Files:**
- Create: `app/src/main/java/eu/clearlauncher/app/data/AppFilter.kt`
- Modify: `app/build.gradle.kts` (`testImplementation("net.sf.kxml:kxml2:2.3.0")`)
- Test: `app/src/test/java/eu/clearlauncher/app/data/AppFilterTest.kt`

**Interfaces:**
- Produces:
  - `data class AppFilter(val components: Map<ComponentKey, String>, val backs: List<String>, val mask: String?, val upon: String?, val scale: Float)` mit `scale` Standard `1f`
  - `data class ComponentKey(val packageName: String, val className: String)` (kein Android-`ComponentName`, damit JVM-testbar)
  - `fun parseAppFilter(parser: XmlPullParser): AppFilter` – liest `<item component="ComponentInfo{pkg/cls}" drawable="…"/>` (Klasse mit führendem `.` wird zu `pkg.cls` ergänzt), `<iconback img1="…" img2="…"/>` (alle `img*`-Attribute in Reihenfolge), `<iconmask img1="…"/>`, `<iconupon img1="…"/>`, `<scale factor="0.8"/>`. Ungültige Einträge werden übersprungen; jede Ausnahme beim Lesen → bis dahin Gelesenes bzw. leerer Filter, nie werfen.
  - `fun AppFilter.backFor(packageName: String): String?` – `backs[abs(packageName.hashCode()) % backs.size]`, null bei leerer Liste
  - `fun AppFilter.hasTemplate(): Boolean = backs.isNotEmpty() || mask != null || upon != null`
  - `fun parseDrawableList(parser: XmlPullParser): List<String>` – alle `drawable`-Attribute von `<item>` aus `drawable.xml`, ohne Duplikate, Reihenfolge erhalten

- [ ] **Step 1: Failing tests** – Parser in Tests: `KXmlParser().apply { setInput(StringReader(xml)) }`.
  - `readsComponentsAndTemplate`: zwei Items, `iconback img1="b1" img2="b2"`, `iconmask img1="m"`, `iconupon img1="u"`, `scale factor="0.75"` → Map mit 2 Einträgen, `backs == listOf("b1","b2")`, `mask == "m"`, `upon == "u"`, `scale == 0.75f`
  - `expandsRelativeClassName`: `ComponentInfo{com.a/.Main}` → `ComponentKey("com.a", "com.a.Main")`
  - `skipsBrokenItems`: Item ohne `drawable` bzw. ohne `ComponentInfo{…}` → ignoriert, andere bleiben
  - `malformedXmlGivesEmptyFilter`: `"<resources><item"` → wirft nicht, `components` leer
  - `backForIsStablePerPackage`: gleiche Eingabe → gleiches Ergebnis; leere `backs` → null
  - `drawableListDeduplicates`: `drawable.xml` mit `<category>` und doppeltem Item → eindeutige Liste in Reihenfolge
- [ ] **Step 2: Fehlschlag prüfen** – `.\gradlew.bat :app:testDebugUnitTest --tests "*AppFilterTest"`
- [ ] **Step 3: Implementieren** in `AppFilter.kt` (nur `org.xmlpull.v1.XmlPullParser`, keine Android-Klassen).
- [ ] **Step 4: Grün** – gleicher Befehl → PASS
- [ ] **Step 5: Commit** – `git commit -m "Icon-Packs: appfilter.xml und drawable.xml lesen"`

### Task 3: Icon-Packs finden und Bilder laden

**Files:**
- Create: `app/src/main/java/eu/clearlauncher/app/data/IconPacks.kt`
- Modify: `app/src/main/AndroidManifest.xml` (`<queries>` mit `<intent><action android:name="…"/></intent>` für `org.adw.launcher.THEMES`, `com.novalauncher.THEME`, `com.gau.go.launcherex.theme`, `org.adw.launcher.icons.ACTION_PICK_ICON`)

**Interfaces:**
- Consumes: `parseAppFilter`, `parseDrawableList`, `AppFilter`, `ComponentKey` (Task 2)
- Produces:
  - `data class IconPackInfo(val packageName: String, val label: String)`
  - `class IconPacks(private val context: Context)`:
    - `fun installed(): List<IconPackInfo>` – über die vier Aktionen per `queryIntentActivities`, nach Paket entdoppelt, nach Label sortiert
    - `fun isInstalled(pack: String): Boolean`
    - `suspend fun filter(pack: String): AppFilter?` – `res/xml/appfilter` (`getIdentifier("appfilter","xml",pack)`), sonst `assets/appfilter.xml`; je Pack im Speicher gecacht; null wenn nicht installiert
    - `suspend fun drawableNames(pack: String): List<String>` – `drawable.xml` (xml oder assets), sonst `filter(pack).components.values.distinct()`
    - `fun loadDrawable(pack: String, name: String, sizePx: Int): Bitmap?` – `getIdentifier(name, "drawable", pack)`, dann `getDrawableForDensity` in Gerätedichte; alles in `runCatching`
    - `fun applyTemplate(original: Drawable, filter: AppFilter, pack: String, packageName: String, sizePx: Int): Bitmap?` – Algorithmus unten; null wenn `!filter.hasTemplate()`
    - `fun invalidate(pack: String)` – Cache für diesen Pack verwerfen
  - Template-Algorithmus (wie Nova/ADW): Leinwand `sizePx`; `backFor(packageName)` vollflächig zeichnen; Original auf `sizePx * scale` mittig in eigene Ebene, darüber `mask` mit `PorterDuff.Mode.DST_OUT` (Maske stanzt aus), Ebene zurück; dann `upon` vollflächig.
- Kein Unit-Test (Android-Ressourcen); Prüfung am Gerät in Task 8.

- [ ] **Step 1: Manifest-`<queries>` ergänzen und `IconPacks` implementieren**
- [ ] **Step 2: Bauen** – `.\gradlew.bat :app:assembleDebug` → BUILD SUCCESSFUL
- [ ] **Step 3: Commit** – `git commit -m "Icon-Packs: installierte Packs finden und Bilder laden"`

### Task 4: Icon-Auflösung und eigene Namen in AppRepository

**Files:**
- Create: `app/src/main/java/eu/clearlauncher/app/data/IconSource.kt` (reine Logik)
- Create: `app/src/main/java/eu/clearlauncher/app/data/CustomIconStore.kt`
- Modify: `app/src/main/java/eu/clearlauncher/app/data/AppRepository.kt`
- Modify: `app/src/main/java/eu/clearlauncher/app/ClearLauncherApp.kt`
- Modify: `app/src/main/java/eu/clearlauncher/app/ui/AppDrawer.kt:160-165` (Suche)
- Test: `app/src/test/java/eu/clearlauncher/app/data/IconSourceTest.kt`

**Interfaces:**
- Consumes: `AppEdit`, `CustomIcon`, `Appearance.iconPack/iconPackFallback` (Task 1); `IconPacks`, `AppFilter` (Task 2/3)
- Produces:
  - `data class IconSettings(val pack: String?, val fallback: Boolean, val edits: Map<AppKey, AppEdit>)` plus `fun Layout.iconSettings(): IconSettings`
  - `sealed interface IconSource { data class Image(val file: String); data class PackDrawable(val pack: String, val drawable: String); data class Template(val pack: String); data object Original }`
  - `fun iconSource(app: AppKey, settings: IconSettings, isInstalled: (String) -> Boolean, packEntry: (String, ComponentKey) -> String?, hasTemplate: (String) -> Boolean): IconSource` – Reihenfolge laut Global Constraints; ein Pack-Schritt zählt nur, wenn `isInstalled(pack)`
  - `fun matchesQuery(info: AppInfo, q: String): Boolean` (in `AppDrawer.kt` oder neben `searchable`) – sucht in `label` **und** `originalLabel`
  - `AppInfo.originalLabel: String` (neues Feld; `label` = eigener Name oder Original)
  - `AppRepository.setIconSettings(settings: IconSettings)` – bei Änderung: Icon-Cache leeren, `iconVersion++`, Apps-Liste mit neuen Labels neu sortiert ausgeben (ohne PackageManager erneut zu fragen)
  - `AppRepository.iconPacks: IconPacks` (öffentlich, damit UI Packs listen kann)
  - `class CustomIconStore(dir: File)`: `fun save(bitmap: Bitmap): String` (quadratisch mittig zugeschnitten, 256 px, PNG, Name `UUID.png` in `dir/icons/`), `fun load(file: String): Bitmap?`, `fun delete(file: String)`, `fun read(file: String): ByteArray?`, `fun write(file: String, bytes: ByteArray)`
- Verhalten `icon()`: `Image` → Bild in `shape` schneiden (bei `System` Systemmaske, über `shape.path`); `PackDrawable` → `loadDrawable`, unverändert, bei null weiter mit `Original`; `Template` → `applyTemplate` auf `info.getIcon`, unverändert; Arbeitsprofil-Abzeichen in allen Fällen. Paket-Callback: geändertes Paket ist ein Pack → `iconPacks.invalidate(pack)`, ganzen Icon-Cache leeren.
- `LauncherModel`: `scope.launch { store.layout.map { it.iconSettings() }.distinctUntilChanged().collect(apps::setIconSettings) }`; bei `apps.removed` vor `removePackage` die `CustomIcon.Image`-Dateien der betroffenen Edits über `CustomIconStore.delete` löschen.

- [ ] **Step 1: Failing tests** – `IconSourceTest`:
  - `customImageWins`, `perAppPackBeatsGlobal`, `globalPackEntry`, `templateWhenFallbackOn`, `originalWhenFallbackOff`, `originalWhenNoTemplate`
  - `packNotInstalledFallsBackToOriginal`: globaler und Pro-App-Pack nicht installiert → `Original`
  - `searchMatchesOriginalLabel`: `AppInfo(label = "Post", originalLabel = "Gmail")` findet „gma“ und „pos“
- [ ] **Step 2: Fehlschlag prüfen** – `.\gradlew.bat :app:testDebugUnitTest --tests "*IconSourceTest"`
- [ ] **Step 3: Implementieren** (IconSource, CustomIconStore, AppRepository, LauncherModel, Drawer-Suche; alle bisherigen `AppInfo(...)`-Aufrufe in Tests um `originalLabel` ergänzen)
- [ ] **Step 4: Alle Unit-Tests grün + `assembleDebug`**
- [ ] **Step 5: Commit** – `git commit -m "Icon-Packs: Icons und Namen nach Pack und Änderungen pro App"`

### Task 5: Einstellung „Icon-Pack“

**Files:**
- Modify: `app/src/main/java/eu/clearlauncher/app/settings/SettingsActivity.kt` (`GlobalIconSettings` ab Zeile ~712, Reset-Rückfrage bei `Area.Icons` ~577)

**Interfaces:**
- Consumes: `IconPacks.installed()`, `isInstalled` (Task 3); `Appearance.iconPack/iconPackFallback` (Task 1)

- [ ] **Step 1: Implementieren** – Über „Icons für alle Bereiche“ ein eigener Abschnitt „Icon-Pack“: Auswahlzeile mit aktuellem Namen („System“ wenn null oder nicht installiert), öffnet Liste „System“ + installierte Packs (mit Pack-App-Icon). Wirkt sofort (`updateAppearance { it.copy(iconPack = …) }`), Vorschau oben zeigt es. Darunter, nur wenn ein installierter Pack gewählt ist, `SwitchRow("Fehlende Icons an Pack anpassen", "Apps ohne Pack-Icon auf die Vorlage des Packs setzen", …)`. Gespeicherter, aber fehlender Pack: Hinweistext „Icon-Pack „<Paketname>“ nicht installiert“. Ohne installierte Packs: Hinweis „Kein Icon-Pack installiert“ und, wenn `hasPlayStore()`, Knopf „Im Play Store suchen“ (`market://search?q=icon%20pack&c=apps`). Rückfragetext für Zurücksetzen bei Icons um „und Icon-Pack“ ergänzen.
- [ ] **Step 2: `assembleDebug`** → BUILD SUCCESSFUL
- [ ] **Step 3: Commit** – `git commit -m "Icon-Packs: Auswahl in den Einstellungen"`

### Task 6: Sicherung

**Files:**
- Modify: `app/src/main/java/eu/clearlauncher/app/model/Backup.kt`
- Modify: `app/src/main/java/eu/clearlauncher/app/data/BackupManager.kt`
- Test: `app/src/test/java/eu/clearlauncher/app/model/BackupTest.kt` (erweitern)

**Interfaces:**
- Produces:
  - `Backup.customImages: Map<String, String> = emptyMap()` (Dateiname → Base64-PNG)
  - `fun Layout.keepAvailableIcons(isInstalled: (String) -> Boolean, hasImage: (String) -> Boolean): Pair<Layout, Int>` – `iconPack` auf null, wenn nicht installiert; Pro-App-Icons mit fehlendem Pack oder fehlendem Bild auf `icon = null` (Name bleibt; leere Edits entfallen); Zahl = entfernte Pro-App-Icons
  - `restoreMessage(missingWidgets: Int, missingApps: Int, missingIcons: Int = 0)` – zusätzlicher Teil „n Icon“/„n Icons“
- [ ] **Step 1: Failing tests** – `keepAvailableIconsDropsMissingPackAndImages` (Pack fehlt → `iconPack == null`; Edit mit fehlendem Pack + Name → Name bleibt, Icon null; Edit nur mit fehlendem Bild → entfällt; Zahl == 2), `restoreMessageCountsIcons` („Wiederhergestellt, 1 Icon fehlt“; „…, 1 App und 2 Icons fehlen“), `backupRoundTripKeepsCustomImages`
- [ ] **Step 2: Fehlschlag prüfen** – `--tests "*BackupTest"`
- [ ] **Step 3: Implementieren** – `export`: alle `CustomIcon.Image`-Dateien aus `appEdits` per `CustomIconStore.read` als Base64 (`java.util.Base64`). `restore`: Bilder zuerst schreiben, dann `keepAvailableIcons` nach `keepInstalled`, Zahl an `restoreMessage`; alte, nicht mehr referenzierte Dateien in `icons/` löschen.
- [ ] **Step 4: Alle Unit-Tests grün**
- [ ] **Step 5: Commit** – `git commit -m "Icon-Packs: Pack-Wahl und eigene Icons in der Sicherung"`

### Task 7: Blatt „Bearbeiten“ pro App

**Files:**
- Create: `app/src/main/java/eu/clearlauncher/app/ui/AppEditSheet.kt`
- Modify: `app/src/main/java/eu/clearlauncher/app/ui/LauncherState.kt` (neben `weatherSettingsFor`: `var editAppFor by mutableStateOf<AppKey?>(null)`)
- Modify: `app/src/main/java/eu/clearlauncher/app/ui/ItemMenu.kt` (Kopf von `MenuKind.App` und `MenuKind.SecretApp`)
- Modify: `app/src/main/java/eu/clearlauncher/app/ui/LauncherScreen.kt:289` (Blatt anzeigen wie `WeatherSettingsSheet`)

**Interfaces:**
- Consumes: `setAppLabel`, `setAppIcon`, `resetAppEdit`, `appEdit` (Task 1); `IconPacks.installed/drawableNames/loadDrawable` (Task 3); `CustomIconStore.save/delete`, `AppInfo.originalLabel` (Task 4)
- Produces: `@Composable fun AppEditSheet(app: AppKey, onDismiss: () -> Unit)`
- Bestandteile (ModalBottomSheet, Stil wie `WeatherSettingsSheet`):
  - Kopf: aktuelles Icon groß + Name
  - „Name“: Textfeld, Platzhalter = `originalLabel`, speichert beim Schließen/Fertig
  - „Icon aus Pack“: Liste installierter Packs → Raster der `drawableNames` (lazy, Bilder per `loadDrawable` asynchron), Suchfeld; oben „Vorschläge“: Namen, die `searchable(originalLabel)` bzw. letzten Paketteil enthalten; Tippen setzt `CustomIcon.Pack`
  - „Eigenes Bild“: `rememberLauncherForActivityResult(PickVisualMedia())`, Bild dekodieren (`ImageDecoder`, max. 1024 px), `CustomIconStore.save`, `CustomIcon.Image`; altes Bild löschen
  - „Zurücksetzen“ (nur wenn `appEdit != null`): `resetAppEdit`, Bilddatei löschen
- `ItemMenu`: im `MenuHeader` vor „App-Info“ `HeaderButton(Icons.Outlined.Edit, "Bearbeiten") { dismiss(); ui.editAppFor = kind.key }`, in beiden Zweigen.

- [ ] **Step 1: Implementieren**
- [ ] **Step 2: `assembleDebug`** → BUILD SUCCESSFUL, alle Unit-Tests grün
- [ ] **Step 3: Commit** – `git commit -m "Icon-Packs: Name und Icon pro App bearbeiten"`

### Task 8: Gerät, Doku, Abschluss

**Files:**
- Modify (Drive-Ordner `C:\Users\localuser\Meine Ablage\05 Projects\clearlauncher`): `changelog.md` (Unveröffentlicht → Neu), `funktionen.md` (Abschnitt „Aussehen“/„Apps“), `entscheidungen.md` (Abschnitt „Icon-Packs“ mit den Entscheidungen aus der Spec), `clearlauncher.md` (Icon-Packs als gebaut markieren)

- [ ] **Step 1: Prüfen, ob gerade ein anderer Testbuild drauf ist** – `adb shell dumpsys package eu.clearlauncher.app | grep lastUpdateTime`
- [ ] **Step 2: Installieren** – `$env:ANDROID_SERIAL=<gerät>; .\gradlew.bat installRelease`
- [ ] **Step 3: Am Gerät prüfen**: Pack wählen (wenn keiner installiert ist, Timo bitten, einen kostenlosen zu installieren), Schalter an/aus, Pack deinstallieren → Originale, „Bearbeiten“ mit allen drei Wegen, Suche nach Originalnamen, Sicherung exportieren und zurückspielen
- [ ] **Step 4: Doku nachführen** (vier Dateien oben)
- [ ] **Step 5: Commit** – `git commit -m "Icon-Packs: Doku"` (nur Code-Repo-Dateien; Drive-Dateien sind nicht im Repo)
