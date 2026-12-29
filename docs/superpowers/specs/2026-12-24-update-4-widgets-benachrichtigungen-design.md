# Update 4: Widgets und Benachrichtigungen – Entwurf

Stand: 24.12.2026. Von Timo in Einzelfragen entschieden (14., 15. und 24.12.2026), Rest als Vorschlag mit „(Claude)“ gekennzeichnet. Grundlage: „Update-Plan“ in `clearlauncher-entscheidungen.md` (Projektordner).

## Wozu

Auf dem Homescreen soll man sehen, was gerade wichtig ist, ohne eine App zu öffnen: welche App eine neue Mitteilung hat, wie voll der Akku ist, welche Musik läuft. Dazu ein Foto-Widget für etwas Persönliches. Bei Nova kosten Benachrichtigungspunkte Geld, hier sind sie kostenlos.

**Nicht Teil davon:** Mitteilungen im App-Menü (Timo, 24.12.2026: später), Zahlen in den Punkten, Akkustand von Kopfhörern oder Uhr (bräuchte ein weiteres Recht), ganze Fotoalben, Gesten, Widget-Stapel, Notiz- und Kompass-Widget.

**Darf nicht passieren:**
- Texte von Mitteilungen werden gelesen, gespeichert oder übertragen.
- Nach dem Update sieht bei bestehenden Nutzern etwas anders aus. Punkte sind ab Werk aus, neue Widgets kommen nur von Hand dazu.
- Ein Punkt oder ein Lied verrät eine App aus „Versteckt“.
- clearlauncher verbraucht spürbar Akku, während man es nicht sieht. Widgets und Musik ruhen dann ganz. Nur der Dienst für die Punkte bleibt verbunden, wenn sie an sind (siehe 1).
- Fotos gehen beim Entfernen und „Rückgängig“ verloren oder bleiben danach als Datenmüll liegen.

## 1. Zugriff auf Benachrichtigungen

- Punkte und Musik brauchen beide Androids „Zugriff auf Benachrichtigungen“. Ein Dienst (`NotificationListenerService`) für beides, in allen Varianten.
- **Wo gefragt wird (Timo):** eine Zeile auf der Willkommensseite (nach den Kontakten), der Schalter „Benachrichtigungspunkte“ und das Musik-Widget. Erlauben auf der Willkommensseite schaltet die Punkte gleich ein. Über das Musik-Widget erlaubt: nur Musik, die Punkte bleiben aus (Claude).
- **Erklärung vorher (Claude):** An allen drei Stellen erscheint zuerst derselbe kurze Dialog: wofür, was gelesen wird (welche App eine Mitteilung hat, und das laufende Lied), was nicht (keine Texte), alles bleibt auf dem Handy. „Weiter“ öffnet Androids Seite für genau clearlauncher, „Nicht jetzt“ schließt.
- **Nur wenn nötig verbunden (Claude):** Sind die Punkte aus, meldet sich der Dienst bei Android sofort wieder ab und wertet nichts aus. Android verbindet ihn nach dem Erlauben, einem Neustart oder Update von selbst kurz; deshalb versprechen die Texte „wird nicht gelesen oder gespeichert“, nicht „kommt nie an“. Das Musik-Widget braucht nur die Erlaubnis, nicht den laufenden Dienst.
- **Punkte an (Claude):** Der Dienst bleibt auch bei ausgeblendetem Homescreen verbunden, damit die Punkte beim Zurückkommen sofort stimmen. Je Mitteilung wird nur eine kleine Liste im Speicher angepasst: kein Zeichnen, kein Schreiben, kein Internet.
- Wird der Zugriff entzogen, springen die Punkte beim nächsten Öffnen auf aus, das Musik-Widget zeigt „Zugriff erlauben“.
- **APK von der Website (Claude):** Ab Android 13 sperrt Android diesen Zugriff bei Apps, die als Datei installiert wurden. Der Menüpunkt „Eingeschränkte Einstellungen zulassen“ (App-Info, ⋮) erscheint erst nach einem vergeblichen Versuch. Deshalb kommt die Hilfe erst danach: Kehrt man in der Website-Version ab Android 13 ohne Zugriff zurück, erklärt ein zweiter Dialog den Weg, mit den Knöpfen „App-Info“ und „Erneut versuchen“. In der Play-Version und auf Android 12 gibt es ihn nicht. (Ablauf aus Kenntnis von Android, am Gerät zu bestätigen.)

## 2. Benachrichtigungspunkte

- Schalter „Benachrichtigungspunkte“ in den Einstellungen, Bereich „Symbole“. **Ab Werk aus.**
- Punkt am Icon auf dem Homescreen, im Dock, im geöffneten Ordner, am Ordner selbst und im Drawer (Timo). Nicht in Suchtreffern, Auswahllisten, beim Ziehen oder in den kleinen Bildern der Ordner-Vorschau (Claude).
- **Farbe (Timo):** Hauptfarbe des Icons mit dünnem Rand. Icons ohne klare Farbe bekommen die Akzentfarbe des Systems. Rand hell, bei sehr hellen Punkten dunkel (Claude). Ein Ordner nimmt die Farbe der ersten seiner Apps, die eine Mitteilung hat (Claude).
- Lage oben am Ende des Icons (rechts, bei Arabisch links), etwa ein Viertel der Icongröße (Claude).
- **Welche Mitteilungen zählen (Claude):** wie bei Android. Nicht mitgezählt werden dauerhafte (Navigation, laufende Downloads), Musiksteuerung auch bei Pause, solche, für die Punkte in Android abgeschaltet sind, von „Nicht stören“ ausgeblendete, angehaltene Apps, Gruppen-Überschriften neben ihren Einzelmitteilungen und clearlauncher selbst.
- Der Punkt verschwindet, sobald die Mitteilung weg ist. Arbeits-Apps haben eigene Punkte, soweit das Arbeitsprofil es zulässt.
- Versteckte Apps: Punkt nur im geöffneten, entsperrten Ordner „Versteckt“.
- TalkBack sagt „Neue Mitteilung“ dazu.
- Ein fertiger Download zählt. Gelesen werden nur Paketname, Profil, Gruppe, Art (Kategorie) und Androids Angaben zur Einstufung, nie Titel oder Text. Nichts wird gespeichert.
- Die Live-Vorschau zeigt bei eingeschaltetem Schalter Beispielpunkte, auch ohne echte Mitteilung.

## 3. Akku-Widget

- `BuiltinKind.Battery`, Standard 2 × 2, mindestens 1 × 1, „Auf Glas“ umschaltbar, neu hinzugefügt auf Glas (Claude).
- Ring mit Prozentzahl in der Mitte. Beim Laden ein Blitz und, wenn Platz und Android eine Schätzung liefert, „Voll in 45 min“. Ring rot ab 15 %, grün beim Laden, sonst Textfarbe (Claude).
- Breiter als hoch (z. B. 2 × 1): Ring links, Text rechts. 1 × 1: nur Ring und Zahl.
- Tipp öffnet Androids Akku-Einstellungen. Nur das Handy, kein Recht nötig.

## 4. Foto-Widget

- `BuiltinKind.Photo`, Standard 2 × 2, mindestens 1 × 1. Bild füllt die Fläche, Ecken wie Dock und Widgets.
- **1 bis 10 Fotos (Timo)** über Androids Fotoauswahl, ohne Galerie-Recht. Nach dem Hinzufügen öffnet sich die Auswahl gleich; bricht man ab, zeigt das Widget „Fotos auswählen“.
- Bei mehreren jeden Tag ein anderes, ein Tipp blättert weiter (Timo). Das Blättern gilt bis zum nächsten Tag oder Neustart (Claude). Bei einem Foto passiert beim Tipp nichts.
- Menü beim langen Druck: „Fotos auswählen“ (ersetzt die Auswahl), Entfernen. Blättern geht auch bei gesperrtem Homescreen, Auswählen nicht.
- clearlauncher speichert eigene, verkleinerte Kopien (längste Seite 1280 px, JPEG) ohne Aufnahmeort und andere Bilddaten. Das Original kann danach gelöscht werden.
- Dateien werden gelöscht, sobald weder Homescreen noch „Rückgängig“ sie braucht.
- **In der Sicherung enthalten (Claude)**, wie eigene App-Bilder. Die Datei wächst um etwa 0,3 MB je Foto. Unter „Sichern“ steht dann, dass Fotos enthalten sind.

## 5. Musik-Widget

- `BuiltinKind.Music`, Standard 4 × 2, mindestens 2 × 1, „Auf Glas“ umschaltbar, neu auf Glas (Claude).
- Zeigt Bild, Titel, Künstler und Zurück, Abspielen/Pause, Weiter. Knöpfe, die die Musik-App nicht anbietet, sind blass und ohne Wirkung. Kleiner: 2 × 1 nur Bild und Abspielen, 4 × 1 mit Titel.
- Gilt für jede App, die sich bei Android als Medien-App meldet (Musik, Podcasts, Videos). Bei mehreren zählt die, die gerade spielt, sonst die zuletzt aktive.
- Tipp auf Bild oder Titel öffnet die Musik-App.
- **Ohne laufende Musik (Timo):** Das letzte Lied bleibt stehen. Ist die Musik-App noch bereit, setzt Abspielen fort. Sonst öffnet Abspielen die App, Zurück und Weiter sind blass.
- Dafür merkt sich clearlauncher Titel, Künstler, App und ein kleines Bild auf dem Handy, auch über einen Neustart. Nicht in der Sicherung. Gelöscht, wenn das letzte Musik-Widget oder die Musik-App entfernt oder der Zugriff entzogen wird (Claude).
- Noch nie etwas gespielt: Notensymbol und „Keine Musik“, ein Tipp öffnet die Musik-App des Handys.
- Bilder nur direkt von der Musik-App, nie aus dem Internet geladen. Fehlt es, steht das App-Icon da (Claude).
- Musik aus einer versteckten App wird nicht gezeigt und nicht gemerkt (Claude). Musik aus dem Arbeitsprofil gibt Android nicht heraus.
- Android wird nur beobachtet, solange der Homescreen sichtbar ist. „Letztes Lied“ heißt deshalb: das letzte, das clearlauncher gesehen hat. Bei jeder Rückkehr wird sofort nachgesehen, und Musik-Apps bleiben nach dem Pausieren meist bereit. Beendet sich die App vorher ganz, steht ein älteres Lied da (Claude; die Alternative wäre ein Dienst rund um die Uhr).

## 6. Kleine Ergänzungen (von Timo freigegeben am 29.12.2026, Etappe 1)

Version 0.9.0 = Update 4 plus diese drei Punkte.

- **Wetter-Tipp:** Der gemeldete Fehler (24.12.2026, „Tipp tut nichts“) ließ sich im Emulator nicht nachstellen, yr.no öffnet sich. Zwei Fälle taten aber wirklich nichts: Ort noch unbekannt, kein Browser nimmt den Link an. Künftig öffnet der Tipp im ersten Fall die Wetter-Einstellungen des Widgets, im zweiten erscheint ein kurzer Hinweis.
- **App-Menü „Im Store öffnen“:** nur bei Apps, die der Play Store installiert hat, und nur im eigenen Profil; auch bei versteckten Apps und gesperrtem Homescreen. Verworfen (Claude): bei allen Apps zeigen, dann landet man bei anderen Quellen auf „Nicht gefunden“.
- **App-Menü „Widgets“:** nur bei Apps mit Widgets und nur bei entsperrtem Homescreen; öffnet die Widget-Auswahl mit nur dieser App und ohne Suchfeld (Claude). Nicht bei versteckten Apps, ein Widget würde sie verraten. Bei clearlauncher selbst zeigt es die eigenen Widgets (Claude).
- **Kachel in den Schnelleinstellungen:** Antippen öffnet die Einstellungen von clearlauncher (Timo). Der Nutzer fügt sie selbst hinzu, kein Recht nötig. Bei gesperrtem Handy wird zuerst entsperrt.

## Einstellungen, Sicherung, Suche

- `Layout.notificationDots` (aus). In der Sicherung als Wunsch: beim Wiederherstellen nur an, wenn der Zugriff da ist. „Aussehen zurücksetzen“ lässt ihn unverändert.
- `BuiltinWidgetItem.photos`: Dateinamen der Fotos.
- `BACKUP_VERSION` 3, weil Update 3 (Version 2) die neuen Widget-Arten nicht kennt. Versionen 1 und 2 bleiben lesbar. Erscheinen Update 3 und 4 zusammen, bleibt es trotzdem bei 3.
- Einstellungssuche findet den Schalter. Gesperrte Einstellungen machen ihn grau.

## Wege

| Frage | Gewählt | Verworfen |
| --- | --- | --- |
| Mitteilungen im App-Menü | Später (Timo) | Gleich mitbauen: größer, müsste Texte lesen |
| Musik-Widget ohne Musik | Letztes Lied (Timo) | Musik-App zum Antippen; unsichtbar |
| Foto | 1 bis 10 Fotos (Timo) | Ein Foto; ganzes Album (Galerie-Recht, strenge Prüfung) |
| Wo nach dem Zugriff gefragt wird | Willkommensseite, Schalter, Widget (Timo) | Nur bei Bedarf |
| Laufende Musik erkennen | Androids Medien-Sitzungen (Claude) | Musik-Mitteilung auswerten: müsste Inhalte lesen, je App anders |
| Punkte zeichnen | Eigene Hülle um das Icon, nur an den gewählten Stellen (Claude) | In `AppIconImage`: Punkte auch in Listen und Ordner-Vorschau |
| Neue Widgets | Weitere `BuiltinKind` wie Uhr und Suche (Claude) | Echte Android-Widgets: kein Glas, mehr Aufwand |
| Lieferung | Zwei Etappen mit Test-App dazwischen, wie Update 3 (Claude) | Alles auf einmal |

## Google Play und Datenschutz

- Für den Zugriff auf Benachrichtigungen war am 24.12.2026 auf den gelesenen Google-Play-Seiten keine eigene Erklärung zu finden. Das ist kein Beweis, dass keine nötig ist; vor dem Upload in der Play Console prüfen.
- Datenschutzerklärung: Absätze zu Zugriff auf Benachrichtigungen, Musik und Fotos, gültig für alte und neue Version. Der Satz zur Sicherungsdatei nennt auch die Fotos.
- Neue Texte in allen 17 Sprachen (Türkisch seit 26.12.2026).

## Bauen und Prüfen

- Worktree `C:\Users\localuser\code\clearlauncher-update-4`, Branch `update-4`, abgezweigt von `update-3`. Kommen dort nach Timos Test Korrekturen dazu, vor jeder Etappe übernehmen. Nach `main` erst nach Update 3.
- **Reihenfolge der Test-App:** Beide Zweige bauen dieselbe Test-App. Ein Update-3-Stand kennt die neuen Widgets nicht und würde den Homescreen leeren. Sobald ein Update-4-Stand installiert ist, kommen Korrekturen aus `update-3` nur noch über `update-4` auf das Gerät.
- **Etappe 1 „Akku und Foto“:** ohne neues Recht. Danach Test-App.
- **Etappe 2 „Punkte und Musik“:** Zugriff, Punkte, Musik, Datenschutztext. Danach Test-App, nach Timos OK nach `main`.
- **Automatische Tests:** welche Mitteilungen zählen, Farbe des Punkts, Ordnerfarbe, Foto des Tages, nicht mehr gebrauchte Fotos, Auswahl der Medien-Sitzung, Knöpfe ohne laufende App, Akku-Texte und Farben, alte Sicherungen, Wiederherstellen ohne Zugriff.
- **Im Emulator:** alles bis auf die Handy-Punkte, samt Arabisch, 200 % Schrift, hell und dunkel, gesperrtem Homescreen.
- **Am Handy:** echte Musik-App, Arbeitsprofil, Akku beim Laden, Akkuverbrauch über einen Tag mit Punkten an. Den Hinweis der Website-Version im Emulator mit einer eigenen Test-App prüfen, die dort als Datei installiert wird (`-PsideloadHelp`). Per adb installierte Apps sperrt Android nicht, und die `release`-APK würde die Play-Version überschreiben.

## Dem Umsetzer überlassen

Genaue Maße, Strichstärken und Übergänge, Wortlaut kleiner Texte, Symbole der Knöpfe, Komprimierung der Fotos innerhalb der genannten Grenzen.
