# Update 3 „Drawer und Suche“ Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Drawer von unten, Bildlaufleiste A–Z, Rechnen, Verknüpfungen und Kontakte in der Suche, Such-Widget.

**Architecture:** Die beiden Drawer-Schalter liegen in `Appearance` (reisen durch Sicherung und „Aussehen zurücksetzen“), der Kontakte-Schalter in `Layout` (Sicherung ja, Zurücksetzen nein). Reine Logik (Buchstaben der A–Z-Leiste, Rechnen, Treffer-Auswahl, Reihenfolge) steht in eigenen, JVM-getesteten Dateien; `AppDrawer.kt` setzt sie nur zusammen. Drawer von unten ist dieselbe `LazyVerticalGrid` mit `reverseLayout = true` und einer festen Suchleiste unten statt der mitscrollenden Kopfzeile. Das Such-Widget ist eine vierte `BuiltinKind`.

**Tech Stack:** Kotlin, Jetpack Compose, kotlinx.serialization, JUnit 4 (JVM-Tests unter `app/src/test`), Android `LauncherApps` und `ContactsContract`.

**Spec:** `docs/superpowers/specs/2026-12-17-update-3-drawer-suche-design.md`

## Global Constraints

- Worktree `C:\Users\localuser\code\clearlauncher-update-3`, Branch `update-3`. Im Code-Ordner `C:\Users\localuser\code\clearlauncher` nie Branch wechseln.
- Gradle nur über PowerShell: `.\gradlew.bat :app:testDebugUnitTest --tests "<Klasse>"`. Ganzer Lauf: `.\gradlew.bat :app:testDebugUnitTest`.
- Zwei Etappen. Nach Task 4 und nach Task 10 die Test-App per `installPlayTest` aufs Handy (vorher `adb shell dumpsys package eu.clearlauncher.app.playtest | grep lastUpdateTime` prüfen, ob ein fremder Testbuild drauf ist; bei der Installation ansagen, dass es die Test-App „cldev“ ist, Home-Rolle prüfen). Nach `main` erst nach Timos OK am Ende; kein Release.
- Nach dem Update sehen Drawer und Homescreen bei bestehenden Nutzern unverändert aus: `drawerFromBottom = false`, `drawerScrollbar = false`, `searchContacts = false`. Das Such-Widget nur in `firstStart`.
- Keine fremde Bibliothek, kein Internet für die Suche. Neues Recht nur `android.permission.READ_CONTACTS`; kein `CALL_PHONE`.
- Neue Texte in allen 15 Sprachen (`values`, `values-de`, `values-ar`, `values-b+zh+Hans`, `values-b+zh+Hant`, `values-es`, `values-fr`, `values-hi`, `values-in`, `values-it`, `values-nl`, `values-pl`, `values-pt`, `values-ru`, `values-uk`). Englisch ist Standard. Jeder Task, der Texte braucht, legt sie in allen 15 an.
- Regex auf Android: `}` maskieren (Android strenger als JVM). Der Rechner kommt ohne Regex aus.
- Rechts nach links (Arabisch): A–Z-Leiste am linken Rand.
- Changelog und Funktionsliste im Drive-Ordner (`clearlauncher-changelog.md`, `clearlauncher-funktionen.md`) nachführen.

## Review Focus

1. Drawer von unten, Liste nur halb voll (wenige Apps): Die Apps liegen unten am Suchfeld, nicht oben mit Lücke darunter; ein Wisch nach unten in der Liste schließt trotzdem nicht. Test in Task 2 (`drawerRows` gespiegelt) und Handy-Prüfung.
2. Suchtext „1Password“, „7-Zip“, „2048“ oder „-5“: keine Rechenzeile, App-Treffer wie bisher. Test in Task 5.
3. Kontakte-Schalter an, Recht später in Android entzogen: keine Abstürze (`SecurityException`), Schalter springt beim nächsten Öffnen des Drawers auf aus. Test in Task 7 (`effectiveSearchContacts`).
4. Neue Installation ohne Standard-Apps oder mit nur 6 Reihen (kleines Gerät, falls `rows` anders ist): Suchleiste liegt in der untersten Reihe, nichts überlappt. Test in Task 9.
5. A–Z-Leiste bei Apps, deren Namen mit Emoji, Ziffer, „É“ oder chinesischen Zeichen beginnen: kein Absturz, Ziffern und Zeichen unter „#“, „É“ unter „E“. Test in Task 3.

---

## Etappe 1: Drawer

### Task 1: Neue Werte im Modell

**Files:**
- Modify: `app/src/main/java/eu/clearlauncher/app/model/Appearance.kt` (Klasse `Appearance` bei `drawerKeyboard`, `resetDrawerLook` Zeile ~459)
- Modify: `app/src/main/java/eu/clearlauncher/app/model/Layout.kt` (Klasse `Layout`)
- Test: `app/src/test/java/eu/clearlauncher/app/model/DrawerResetTest.kt`, `BackupTest.kt`

**Interfaces:**
- Produces: `Appearance.drawerFromBottom: Boolean = false`, `Appearance.drawerScrollbar: Boolean = false`, `Layout.searchContacts: Boolean = false`.

- [ ] **Step 1: Failing tests**
  - `DrawerResetTest.resetDrawerLookClearsBottomAndScrollbar`: Layout mit `drawerFromBottom = true, drawerScrollbar = true` → `resetDrawerLook()` → beide `false`.
  - `DrawerResetTest.resetDrawerLookKeepsSearchContacts`: `searchContacts = true` bleibt nach `resetDrawerLook()` und nach `resetDrawer()` `true`.
  - `BackupTest.oldBackupWithoutNewFieldsReadsDefaults`: JSON einer Sicherung ohne die drei Felder → `decodeBackup` liefert alle drei `false`.
  - `BackupTest.newFieldsRoundTrip`: `encodeBackup`/`decodeBackup` erhält alle drei `true`.
- [ ] **Step 2:** `.\gradlew.bat :app:testDebugUnitTest --tests "*DrawerResetTest" --tests "*BackupTest"` → FAIL (unbekannte Felder).
- [ ] **Step 3:** Felder anlegen (KDoc je Feld), `resetDrawerLook` um `drawerFromBottom` und `drawerScrollbar` auf `DefaultAppearance` ergänzen.
- [ ] **Step 4:** Tests → PASS.
- [ ] **Step 5:** Commit `Update 3: Schalter für Drawer von unten, A–Z und Kontakte im Modell`.

### Task 2: Drawer von unten

**Files:**
- Create: `app/src/main/java/eu/clearlauncher/app/model/DrawerRows.kt`
- Modify: `app/src/main/java/eu/clearlauncher/app/ui/AppDrawer.kt`
- Modify: `app/src/main/java/eu/clearlauncher/app/settings/SettingsActivity.kt` (`DrawerSettings`, Abschnitt `drawer_search`), `settings/SettingSearch.kt` (`SettingId`)
- Modify: `res/values*/strings.xml` (15×)
- Test: `app/src/test/java/eu/clearlauncher/app/model/DrawerRowsTest.kt`

**Interfaces:**
- Consumes: `Appearance.drawerFromBottom` (Task 1).
- Produces: `enum class DrawerSection { Pinned, UsageHint, Personal, WorkHeader, Work, SecretDivider, Secret }` und `fun drawerSections(hasPinned: Boolean, usageHint: Boolean, hasWork: Boolean, hasSecret: Boolean): List<DrawerSection>` – die Reihenfolge vom Suchfeld weg. `AppDrawer` legt die Items in dieser Reihenfolge an; mit `reverseLayout = true` ergibt das die Spiegelung von selbst. Task 4 und Task 8 hängen sich an dieselbe Liste.

- [ ] **Step 1: Failing test** `DrawerRowsTest`:
  - `allSectionsInOrder`: alle `true` → `[Pinned, UsageHint, Personal, WorkHeader, Work, SecretDivider, Secret]`.
  - `emptyOnesLeftOut`: nur Personal → `[Personal]`.
- [ ] **Step 2:** Test → FAIL.
- [ ] **Step 3:** `drawerSections` implementieren; `AppDrawer` baut seine Items daraus (kein Verhaltenswechsel bei `drawerFromBottom = false`).
- [ ] **Step 4:** In `AppDrawer` bei `drawerFromBottom`:
  - `LazyVerticalGrid(reverseLayout = true, …)`; die Kopfzeile (`SearchField`, `SortButton`, Play Store, Einstellungen) ist dann **kein** Grid-Item, sondern eine eigene `Row` unter dem Grid in der `Column`, mit `imePadding()` und `navigationBarsPadding()`. Das Spacer-Item `"bottom"` entfällt in diesem Modus, oben kommt stattdessen `statusBarsPadding` als Content-Padding.
  - Die `NestedScrollConnection` öffnet/schließt in diesem Modus nicht mehr (Liste blättert nur): `onPreScroll` zieht nur noch auf, solange `progress < 1f` und der Wisch nach oben geht; `onPostScroll` schließt nicht.
  - Die feste Kopfzeile bekommt `pointerInput` mit `detectVerticalDragGestures`: Wisch nach unten → `drawer.dragBy(-dy / heightPx)`, Loslassen → `drawer.settle(velocityY)`; dabei `focus.clearFocus()` und Tastatur schließen. Tippen ins Suchfeld bleibt Tippen.
  - Zurücksetzen beim Schließen: `gridState.scrollToItem(0)` gilt in beiden Modi (Index 0 ist das Item am Suchfeld).
  - `detectTapGestures(onLongPress)` für das Drawer-Menü: Die Prüfung „auf der Kopfzeile“ entfällt in diesem Modus, weil die Kopfzeile außerhalb des Grids liegt.
  - `ui.pinnedBounds` und `DropTarget.PinnedSlot` funktionieren unverändert (Bounds kommen aus `onGloballyPositioned`); Umsortieren angepinnter Apps am Handy prüfen.
- [ ] **Step 5:** Schalter in `DrawerSettings` unter `SectionHeader(drawer_search)` vor „Tastatur sofort öffnen“: `SwitchRow(stringResource(R.string.drawer_from_bottom), stringResource(R.string.drawer_from_bottom_summary), a.drawerFromBottom, Modifier.settingAnchor(SettingId.DrawerFromBottom))`. `SettingId.DrawerFromBottom(Screen.Look, Area.Drawer, R.string.drawer_from_bottom, R.string.search_drawer_from_bottom)`. Texte (en): „App drawer from the bottom“, „Search field and first apps at the bottom, within reach of your thumb. Swipe down on the search field to close.“; Suchwörter (en) „bottom, one hand, thumb, reverse“, (de) „unten, Einhand, Daumen, umgekehrt“; die übrigen Sprachen sinngemäß.
- [ ] **Step 6:** `.\gradlew.bat :app:testDebugUnitTest` → PASS; `.\gradlew.bat :app:assemblePlayTest` baut.
- [ ] **Step 7:** Commit `Update 3: Drawer von unten`.

### Task 3: Buchstaben der A–Z-Leiste

**Files:**
- Create: `app/src/main/java/eu/clearlauncher/app/model/ScrollIndex.kt`
- Test: `app/src/test/java/eu/clearlauncher/app/model/ScrollIndexTest.kt`

**Interfaces:**
- Produces: `data class IndexLetter(val letter: String, val firstIndex: Int)` und `fun scrollIndex(labels: List<String>, locale: Locale): List<IndexLetter>` – `labels` in der Reihenfolge der persönlichen Liste (bereits alphabetisch sortiert), `firstIndex` = Index in `labels`. Außerdem `fun indexLetterOf(label: String, locale: Locale): String`.

- [ ] **Step 1: Failing tests** `ScrollIndexTest`:
  - `accentsGroupWithBaseLetter`: `["Ärzte", "Amazon", "Bahn"]` (de) → Buchstaben `["A", "B"]`, `A.firstIndex == 0`.
  - `digitsAndSymbolsUnderHash`: `["1Password", "7-Zip", "@Home", "Bahn"]` → `["#", "B"]`, `#` zuerst.
  - `emojiDoesNotCrash`: `["😀 Smile", "Bahn"]` → `["#", "B"]`.
  - `nonLatinUsesFirstChar`: `["微信", "支付宝"]` → zwei Einträge mit `"微"` und `"支"`.
  - `onlyPresentLetters`: `["Bahn", "Zoom"]` → genau `["B", "Z"]`.
  - `eacuteUnderE`: `["École", "Email"]` (fr) → `["E"]`.
- [ ] **Step 2:** Test → FAIL.
- [ ] **Step 3:** Implementieren: erster Codepoint, `Character.isLetter` sonst `#`; lateinische Buchstaben per `java.text.Normalizer` (NFD, Akzente weg) und `uppercase(locale)`; gleiche aufeinanderfolgende Buchstaben zusammenfassen (die Liste ist schon sortiert).
- [ ] **Step 4:** Test → PASS.
- [ ] **Step 5:** Commit `Update 3: Buchstaben der A–Z-Leiste`.

### Task 4: A–Z-Leiste im Drawer

**Files:**
- Create: `app/src/main/java/eu/clearlauncher/app/ui/ScrollBar.kt`
- Modify: `ui/AppDrawer.kt`, `settings/SettingsActivity.kt`, `settings/SettingSearch.kt`, `res/values*/strings.xml` (15×)

**Interfaces:**
- Consumes: `scrollIndex`, `IndexLetter` (Task 3), `drawerSections` (Task 2), `Appearance.drawerScrollbar` (Task 1).
- Produces: `@Composable fun AlphabetScrollBar(letters: List<IndexLetter>, reversed: Boolean, onLetter: (IndexLetter) -> Unit, modifier: Modifier)`.

- [ ] **Step 1:** `AlphabetScrollBar` bauen: schmale Leiste (ca. 4 dp sichtbar, 24 dp Berührfläche) am Ende-Rand (`Alignment.CenterEnd`, folgt RTL von selbst); bei Berührung/Ziehen erscheinen die Buchstaben gleichmäßig über die Höhe verteilt, dazu eine Blase (ca. 56 dp) mit dem aktuellen Buchstaben links neben dem Finger. `reversed = true` legt den ersten Buchstaben unten. Bei jedem Wechsel `HapticFeedbackType.TextHandleMove` und `onLetter`. Semantik: `contentDescription` „Schnellauswahl A bis Z“, und mit `customActions` je Buchstabe für TalkBack.
- [ ] **Step 2:** In `AppDrawer` als Overlay über dem Grid einblenden, nur wenn `a.drawerScrollbar && sort == DrawerSort.Alphabetical && query.isBlank()`. `onLetter` → `gridState.scrollToItem(gridIndexOf(personal[letter.firstIndex]))`; den Grid-Index aus den vor `Personal` liegenden Abschnitten berechnen (Kopfzeile nur bei Drawer von oben).
- [ ] **Step 3:** Schalter in `DrawerSettings` (Abschnitt `drawer_grid`, nach den Rändern): `SwitchRow(R.string.drawer_scrollbar, summary)`; bei `layout.drawerSort != Alphabetical` als Summary `R.string.drawer_scrollbar_only_alpha` („Only with alphabetical order“). `SettingId.DrawerScrollbar` mit Suchwörtern (en) „letters, index, scrollbar, alphabet, fast scroll“, (de) „Buchstaben, Index, Bildlaufleiste, Alphabet, schnell“.
- [ ] **Step 4:** Tests → PASS, `assemblePlayTest` baut.
- [ ] **Step 5:** Commit `Update 3: Bildlaufleiste A–Z`.
- [ ] **Step 6: Etappe 1 aufs Handy.** Changelog-Abschnitt „Update 3 (in Arbeit)“ mit Etappe 1 und „Noch auf dem Handy zu prüfen“ anlegen, Funktionsliste nachführen. `installPlayTest`, Timo prüfen lassen: Drawer von unten öffnen/blättern/schließen (auch mit Tastatur, Arbeitsprofil, Versteckt), angepinnte Apps umsortieren und herausziehen, A–Z-Leiste in beiden Richtungen, bei Systemschrift 200 % und auf Arabisch. Erst nach seinem OK mit Etappe 2 weitermachen.

## Etappe 2: Suche

### Task 5: Rechner

**Files:**
- Create: `app/src/main/java/eu/clearlauncher/app/text/Calculator.kt`
- Test: `app/src/test/java/eu/clearlauncher/app/text/CalculatorTest.kt`

**Interfaces:**
- Produces: `fun calculate(input: String): BigDecimal?` (null = keine Rechnung oder ungültig) und `fun formatResult(value: BigDecimal, locale: Locale): String` (mit Tausendertrennzeichen der Sprache, höchstens 10 Nachkommastellen, ohne nachgestellte Nullen) und `fun copyText(value: BigDecimal, locale: Locale): String` (wie `formatResult`, ohne Tausendertrennzeichen).

- [ ] **Step 1: Failing tests** `CalculatorTest`:
  - Vorrang und Klammern: `"2+3*4"` → 14, `"(2+3)*4"` → 20, `"2 × 3"`, `"2x3"`, `"2*3"` → 6, `"8/2"`, `"8:2"`, `"8÷2"` → 4.
  - Dezimal: `"0.1+0.2"` → 0.3 exakt, `"1,5+1"` → 2.5, `"1.5+1"` → 2.5.
  - Prozent: `"50%"` → 0.5, `"200+10%"` → 220, `"200-10%"` → 180, `"200*10%"` → 20.
  - Minus vorne: `"-5+2"` → -3, `"3*-2"` → -6.
  - Keine Rechnung: `"2048"`, `"-5"`, `"1Password"`, `"7-Zip"`, `"Maps"`, `""`, `"2+"`, `"(2+3"`, `"1.234,5+1"` → null.
  - Division durch null: `"5/0"` → null.
  - Ausgabe: `formatResult(1234.5, de)` → `"1.234,5"`, `(1234.5, en)` → `"1,234.5"`, `(1/3)` → `"0,3333333333"` (de), `copyText(1234.5, de)` → `"1234,5"`.
- [ ] **Step 2:** Test → FAIL.
- [ ] **Step 3:** Rekursiver Abstiegsparser (Ausdruck → Term → Faktor → Zahl/Klammer/unäres Minus), `BigDecimal` mit `MathContext.DECIMAL64` bei Division. „Rechnung“ heißt: mindestens ein binärer Operator oder `%`, alle Zeichen aus Ziffern, `.,+-*/:x×÷%()` und Leerzeichen. Prozent-Regel: `a ± b%` = `a ± a*b/100`; sonst `b%` = `b/100`.
- [ ] **Step 4:** Test → PASS.
- [ ] **Step 5:** Commit `Update 3: Rechner`.

### Task 6: Verknüpfungen finden

**Files:**
- Create: `app/src/main/java/eu/clearlauncher/app/data/ShortcutSearch.kt`
- Modify: `app/src/main/java/eu/clearlauncher/app/data/AppRepository.kt` (neben `shortcuts`)
- Test: `app/src/test/java/eu/clearlauncher/app/data/ShortcutSearchTest.kt`

**Interfaces:**
- Produces:
  - `data class ShortcutEntry(val app: AppKey, val appLabel: String, val shortLabel: String, val longLabel: String?, val id: String)`
  - `fun matchShortcuts(entries: List<ShortcutEntry>, query: String, excluded: Set<AppKey>, limit: Int = 5): List<ShortcutEntry>` – ab 2 Zeichen, über `searchable()` (vorhanden in `data`), Wortanfang zuerst, `excluded` = versteckte Apps.
  - `AppRepository.allShortcuts(): List<Pair<ShortcutEntry, ShortcutInfo>>` – eine `ShortcutQuery` ohne Paket mit den drei `FLAG_MATCH_*` je Nutzerprofil (Arbeitsprofil nur, wenn nicht pausiert), gefiltert wie `shortcuts()` (`isEnabled && (isDynamic || isDeclaredInManifest)`). Leer ohne `hasShortcutHostPermission()`.
  - Zwischenspeicher in `AppRepository`: neu laden, wenn sich die App-Liste ändert (gleicher Auslöser wie das Neuladen der Apps).

- [ ] **Step 1: Failing tests** `ShortcutSearchTest`: `oneCharFindsNothing`, `matchesShortAndLongLabelAccentInsensitive` („nachricht“ findet „Neue Nachricht“, „cafe“ findet „Café“), `wordStartFirst`, `hiddenAppsExcluded`, `atMostFive`.
- [ ] **Step 2:** Test → FAIL.
- [ ] **Step 3:** `matchShortcuts` und `allShortcuts` implementieren.
- [ ] **Step 4:** Test → PASS.
- [ ] **Step 5:** Commit `Update 3: Verknüpfungen in der Suche finden`.

### Task 7: Kontakte finden und erlauben

**Files:**
- Create: `app/src/main/java/eu/clearlauncher/app/data/ContactSearch.kt`
- Modify: `app/src/main/AndroidManifest.xml` (`READ_CONTACTS`), `ui/Onboarding.kt` (`LauncherPermission.Contacts`), `MainActivity.kt` (Zustand Zeile ~345, `requestPermission` Zeile ~371, neuer `registerForActivityResult`), `settings/SettingsActivity.kt`, `settings/SettingSearch.kt`, `res/values*/strings.xml` (15×)
- Test: `app/src/test/java/eu/clearlauncher/app/data/ContactSearchTest.kt`

**Interfaces:**
- Produces:
  - `data class ContactHit(val lookupUri: Uri, val name: String, val photoUri: Uri?, val number: String?)`
  - `class ContactSearch(context: Context) { fun hasPermission(): Boolean; suspend fun find(query: String, limit: Int = 5): List<ContactHit> }` – auf `Dispatchers.IO`, ab 2 Zeichen, `ContactsContract.Contacts.CONTENT_FILTER_URI` (nur Name), Hauptnummer über `Phone.IS_SUPER_PRIMARY`, sonst erste; jede `SecurityException` → leere Liste. Nichts wird gespeichert.
  - `fun effectiveSearchContacts(setting: Boolean, granted: Boolean): Boolean = setting && granted` (in `ContactSearch.kt`, rein).
  - `fun Layout.restoreSearchContacts(fromBackup: Boolean, granted: Boolean): Layout` – Wiederherstellen schaltet nur mit Recht ein.
  - Intents: Kontakt öffnen `ACTION_VIEW lookupUri`; Anrufen `ACTION_DIAL tel:`; Nachricht `ACTION_SENDTO smsto:`.

- [ ] **Step 1: Failing tests** `ContactSearchTest`: `effectiveNeedsBoth` (4 Kombinationen), `restoreWithoutPermissionStaysOff`, `restoreWithPermissionTurnsOn`.
- [ ] **Step 2:** Test → FAIL.
- [ ] **Step 3:** `ContactSearch` und die beiden Funktionen implementieren; `BackupManager` ruft beim Wiederherstellen `restoreSearchContacts` auf.
- [ ] **Step 4:** Recht im Manifest (beide Varianten, kein `tools:node="remove"` in `play`). `LauncherPermission.Contacts(R.string.permission_contacts, R.string.permission_contacts_why)` nach `Calendar`; erlaubt → `store.update { it.copy(searchContacts = true) }`. Text (en) „Contacts“ / „Find people in the search. Read only on your phone, never sent anywhere.“
- [ ] **Step 5:** Schalter `SwitchRow(R.string.search_contacts)` in `DrawerSettings` unter `drawer_search`: Einschalten fragt per Rechte-Dialog, nur bei Erlaubnis an; verweigert und gesperrt → Android-App-Einstellungen wie bei Kalender (`openSettingsIfBlocked`). Ohne Recht zeigt der Schalter aus. `SettingId.SearchContacts`, Suchwörter (en) „contacts, people, phone book“, (de) „Kontakte, Personen, Telefonbuch“.
- [ ] **Step 6:** Beim Öffnen des Drawers: ist `searchContacts` an, aber kein Recht da, `searchContacts = false` speichern.
- [ ] **Step 7:** Tests → PASS, `assemblePlayTest` baut.
- [ ] **Step 8:** Commit `Update 3: Kontakte in der Suche, freiwillig`.

### Task 8: Treffer im Drawer

**Files:**
- Create: `app/src/main/java/eu/clearlauncher/app/model/SearchResults.kt`
- Create: `app/src/main/java/eu/clearlauncher/app/ui/SearchRows.kt`
- Modify: `ui/AppDrawer.kt`, `res/values*/strings.xml` (15×)
- Test: `app/src/test/java/eu/clearlauncher/app/model/SearchResultsTest.kt`

**Interfaces:**
- Consumes: `calculate`, `formatResult`, `copyText` (Task 5), `matchShortcuts`, `allShortcuts` (Task 6), `ContactSearch`, `effectiveSearchContacts` (Task 7), `drawerSections` (Task 2).
- Produces:
  - `enum class ResultGroup { Calculation, Apps, Shortcuts, Contacts }` und `fun resultGroups(hasCalc: Boolean, hasApps: Boolean, hasShortcuts: Boolean, hasContacts: Boolean): List<ResultGroup>` – Reihenfolge vom Suchfeld weg, leere weg; leere Liste = „Kein Treffer“.
  - `fun enterAction(query: String, firstApp: AppKey?): EnterAction` mit `sealed interface EnterAction { data class Copy(val value: BigDecimal); data class Launch(val app: AppKey); data object Nothing }`.
  - Composables `CalculationRow(text: String, onCopy: () -> Unit)`, `ShortcutRow(entry, icon, onClick)`, `ContactRow(hit, onOpen, onCall, onMessage)`, `GroupTitle(text)`.

- [ ] **Step 1: Failing tests** `SearchResultsTest`: `orderIsCalcAppsShortcutsContacts`, `emptyGroupsLeftOut`, `allEmptyMeansNoHit`, `enterCopiesCalculation` („2+2“ mit App-Treffer → `Copy(4)`), `enterLaunchesFirstAppOtherwise`, `enterWithNothing`.
- [ ] **Step 2:** Test → FAIL.
- [ ] **Step 3:** `SearchResults.kt` implementieren.
- [ ] **Step 4:** In `AppDrawer`: bei nicht leerem `query` die Gruppen in `resultGroups`-Reihenfolge als Items anlegen (beim Drawer von unten spiegelt `reverseLayout` sie). Verknüpfungen und Kontakte per `produceState(query)` laden (Kontakte nur bei `effectiveSearchContacts`). Tipp Rechenzeile → Zwischenablage (`ClipboardManager`), auf API 31–32 zusätzlich kurzer Hinweis „Kopiert“ (`R.string.copied`). Tipp Verknüpfung → `model.apps.startShortcut`. Kontakt: Zeile → öffnen, Knöpfe nur mit Nummer. `onGo` nutzt `enterAction`. „Kein Treffer“ (vorhandener Text, falls es ihn gibt, sonst `R.string.no_results`) nur bei leerer Gruppenliste.
- [ ] **Step 5:** Texte (en): „Shortcuts“, „Contacts“, „Copied“, „Call“, „Message“; alle 15 Sprachen.
- [ ] **Step 6:** Tests → PASS, `assemblePlayTest` baut.
- [ ] **Step 7:** Commit `Update 3: Rechnen, Verknüpfungen und Kontakte in den Treffern`.

### Task 9: Such-Widget

**Files:**
- Create: `app/src/main/java/eu/clearlauncher/app/ui/SearchWidget.kt`
- Modify: `model/Layout.kt` (`BuiltinKind`), `model/LayoutOps.kt` (`firstStart`, `defaultSize`, `minSize`), `model/Backup.kt` (`BACKUP_VERSION = 2`), `ui/LauncherScreen.kt` (~416), `ui/Preview.kt` (~244), `ui/Widgets.kt` (~294, ~412), `ui/UndoBar.kt` (~244), `ui/ItemMenu.kt` (falls Menü je Art), `ui/LauncherState.kt` (neues Feld), `ui/AppDrawer.kt`, `res/values*/strings.xml` (15×)
- Test: `app/src/test/java/eu/clearlauncher/app/model/FirstStartTest.kt`, `BuiltinWidgetTest.kt`, `BackupTest.kt`

**Interfaces:**
- Produces: `BuiltinKind.Search`; `defaultSize() = 4 to 1`, `minSize() = 2 to 1`; `LauncherUiState.drawerKeyboardOnce: Boolean` (vom Widget gesetzt, von `AppDrawer` beim vollständigen Öffnen gelesen und zurückgesetzt); `@Composable fun SearchWidget(item: BuiltinWidgetItem, ui: LauncherUiState, drag: DragController)` und `@Composable fun SearchBarFace(onGlass: Boolean)` für die Vorschau.

- [ ] **Step 1: Failing tests**
  - `FirstStartTest.searchBarInBottomRowAppsAbove`: 8 × 4, Dock und 3 Standard-Apps → Uhr Reihe 0–1, Wetter 2–5, Such-Widget `CellRect(0, 0, 7, 4, 1)` auf Glas, Apps in Reihe 6.
  - `FirstStartTest.noHomeAppsLeavesRowSixFree`: ohne Standard-Apps → Reihe 6 leer, Suchleiste Reihe 7.
  - `FirstStartTest.existingUserGetsNoSearchBar`: `dockInitialized = true` → `firstStart` liefert null (vorhandenes Verhalten bleibt).
  - `BuiltinWidgetTest.searchSizes`: `defaultSize == 4 to 1`, `minSize == 2 to 1`.
  - `BackupTest.versionTwoWritten` und `BackupTest.versionOneStillRead`; `BackupTest.searchWidgetRoundTrip`.
- [ ] **Step 2:** Tests → FAIL.
- [ ] **Step 3:** Modell: `BuiltinKind.Search`, Größen, `BACKUP_VERSION = 2`. `firstStart`: nach Uhr und Wetter das Such-Widget an `(page 0, x 0, y rows-1, w columns, h 1)` mit `setBuiltinOnGlass(id, true)`, App-Reihe auf `rows - 2`. Wenn `rows < 8` und es nicht passt: Such-Widget weglassen statt überlappen.
- [ ] **Step 4:** UI: `SearchWidget` über `BuiltinWidgetFrame` (wie `ClockWidget`), Tipp → `ui.drawerKeyboardOnce = true; drawer.open()`. Leiste mit Lupe und `R.string.search`, vertikal zentriert, Höhe der Leiste unabhängig von der Widget-Höhe. In `AppDrawer` den `LaunchedEffect` für die Tastatur auf `keyboardOnOpen || ui.drawerKeyboardOnce` erweitern. Eintrag in der Widget-Auswahl („Search“/„Suche“) mit Lupen-Symbol, Vorschau und Rückgängig-Name.
- [ ] **Step 5:** Tests → PASS, `assemblePlayTest` baut.
- [ ] **Step 6:** Commit `Update 3: Such-Widget`.

### Task 10: Abschluss Etappe 2

**Files:**
- Modify (Drive): `clearlauncher-changelog.md`, `clearlauncher-funktionen.md`
- Modify (Website-Ordner, nur Datei, kein Deploy): Datenschutzerklärung der App, Absatz zu Kontakten, gültig für alte und neue Version („Wenn du die Kontaktsuche einschaltest …“: nur auf dem Gerät gelesen, nie gespeichert oder übertragen, jederzeit in Android widerrufbar)
- Modify (Drive): `02 Play Store/CHECKLISTE.md` – Punkt „Datensicherheit: Kontakte nur auf dem Gerät verarbeitet, nicht erhoben – in der Play Console bestätigen“

- [ ] **Step 1:** `.\gradlew.bat :app:testDebugUnitTest` → alles grün; `.\gradlew.bat :app:lintPlayRelease` ohne neue Fehler.
- [ ] **Step 2:** Changelog („Update 3“, Etappe 2, „Noch auf dem Handy zu prüfen“) und Funktionsliste nachführen; Datenschutztext und Checkliste ergänzen.
- [ ] **Step 3:** Commit `Update 3: Abschluss`.
- [ ] **Step 4:** `installPlayTest`. Timo prüft: Rechnen auf Deutsch und Englisch, Verknüpfungen (WhatsApp, Maps), Kontakte erlauben/verweigern/Recht entziehen, Anrufen-Knopf wählt nicht, Treffer beim Drawer von unten gespiegelt, Such-Widget platzieren, Größe ändern, auf Glas, Tipp öffnet Tastatur, neue Installation (Daten der Test-App löschen) zeigt Uhr, Wetter, App-Reihe, Suchleiste, Dock; Arabisch.
- [ ] **Step 5:** Nach Timos OK: `main` per Fast-Forward auf `update-3`, pushen, Worktree aufräumen. Datenschutzseite geht mit dem nächsten Website-Deploy online (nicht in diesem Plan).
