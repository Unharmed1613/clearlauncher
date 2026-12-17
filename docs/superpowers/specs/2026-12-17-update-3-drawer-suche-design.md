# Update 3: Drawer und Suche – Entwurf

Stand: 17.12.2026. Von Timo in Einzelfragen entschieden (14., 15. und 17.12.2026). Grundlage: „Update-Plan“ und „Vorschläge aus dem Nova-Vergleich“ in `clearlauncher-entscheidungen.md` (Drive-Ordner).

## Wozu

Der Drawer soll sich mit einer Hand bedienen lassen. Wer will, hat Suchfeld und erste Apps unten am Daumen und kommt mit einer A–Z-Leiste schnell zu jeder App. Die Suche soll mehr finden als Apps: Sie rechnet, findet Verknüpfungen von Apps (z. B. „Neue Nachricht“) und auf Wunsch Kontakte. Über ein Such-Widget kommt man vom Homescreen mit einem Tipp hinein.

**Nicht Teil davon:** Einheiten umrechnen, Websuche oder Vorschläge aus dem Internet, Dateien, Einstellungen von Android in der Suche, Gesten, Widget-Stapel, Benachrichtigungspunkte (Update 4). Kein Internet für die Suche.

**Darf nicht passieren:**
- Nach dem Update sehen Drawer und Homescreen bei bestehenden Nutzern anders aus. Alle neuen Schalter stehen ab Werk aus. Das Such-Widget kommt nur bei neuen Installationen von selbst auf den Homescreen.
- Kontakte werden ohne ausdrückliche Zustimmung gelesen, gespeichert oder irgendwohin übertragen.
- Ein Tipp in der Suche ruft jemanden an oder schickt etwas ab.
- Beim Drawer von unten bekommt man ihn nicht mehr zu.

## 1. Bildlaufleiste A–Z

- Schalter „Bildlaufleiste A–Z“ in den Drawer-Einstellungen (Darstellung, Reiter „Apps“). **Ab Werk aus (Timo).**
- Wirkt nur bei Sortierung „Alphabetisch“ und nur ohne Suchtext. Bei anderer Sortierung ist der Schalter sichtbar, mit dem Hinweis „nur bei alphabetischer Sortierung“.
- **Aussehen (Claude):** Am rechten Rand (bei Sprachen von rechts nach links am linken) liegt eine schmale, unauffällige Leiste. Beim Berühren oder Ziehen erscheinen die Buchstaben, und neben dem Finger steht eine große Blase mit dem aktuellen Buchstaben. Die Liste springt beim Ziehen zur ersten App mit diesem Anfang.
- Buchstaben: die Anfangsbuchstaben, die in der Liste wirklich vorkommen, gruppiert nach der vorhandenen Sortierung (Collator) und unabhängig von Akzenten (Ä bei A). Ziffern und Zeichen werden unter „#“ zusammengefasst. Bei Schriften ohne lateinische Buchstaben zählt das erste Zeichen.
- Angepinnte Apps, „Arbeit“ und „Versteckt“ bekommen keinen Buchstaben. „Arbeit“ hat sein eigenes A–Z, das in dieselben Buchstaben einsortiert wird: Ein Sprung geht immer zum ersten Treffer im persönlichen Teil.
- Leichtes Rütteln (Haptik) bei jedem Buchstabenwechsel. Mit TalkBack ist die Leiste schrittweise bedienbar oder wird ausgelassen.
- Beim Drawer von unten (2) gilt die Leiste genauso. A liegt dann unten, Z oben.

## 2. Drawer von unten

- Schalter „Drawer von unten“ in den Drawer-Einstellungen. **Ab Werk aus.**
- **Alles gespiegelt (Timo):** Von unten nach oben liegen Suchfeld mit den Knöpfen daneben (Sortieren, Play Store, Android-Einstellungen), dann angepinnte Apps, dann A bis Z, dann „Arbeit“ und ganz oben „Versteckt“. Beim Öffnen steht die Liste am unteren Ende, also bei Suchfeld und angepinnten Apps.
- Innerhalb einer Reihe bleibt die Leserichtung wie gewohnt (links nach rechts). Gespiegelt wird nur die Reihenfolge der Reihen.
- **Schließen (Timo):** Ein Wisch nach unten auf dem Suchfeld oder der Leiste daneben schließt den Drawer, mit derselben Bewegung wie heute (folgt dem Finger, schnappt zu oder zurück). In der Liste blättert ein Wisch nur. Zurück und Home schließen wie immer.
- **Kopfzeile (Claude):** Das Suchfeld bleibt beim Drawer von unten fest am unteren Rand über der Tastatur bzw. der Navigationsleiste und scrollt nicht mit. Sonst wäre es nach dem Blättern nicht mehr zum Schließen erreichbar. Beim Drawer von oben bleibt alles wie heute.
- Öffnen per Wisch nach oben auf dem Homescreen wie bisher. „Tastatur sofort öffnen“ gilt weiter.
- Treffer der Suche liegen ebenfalls gespiegelt: Der beste Treffer steht direkt am Suchfeld.
- Langer Druck auf freie Stellen (Update 2), Ziehen aus dem Drawer, Anheften und Umsortieren der angepinnten Apps funktionieren in beiden Richtungen.

## 3. Rechnen in der Suche

- Erkennt die Eingabe als Rechnung, sobald sie mindestens einen Rechenzeichen-Operator und eine Zahl enthält. Erlaubt sind Plus, Minus, Mal (`*`, `x`, `×`), Geteilt (`/`, `:`, `÷`), Klammern und Prozent. **Dezimalzeichen (Claude):** In allen Sprachen sind Komma und Punkt beide Dezimalzeichen (`1.5` = `1,5` = 1,5), weil viele Zahlentastaturen nur eines davon zeigen. Tausendertrennzeichen in der Eingabe gibt es nicht. Bei bloßen Zahlen ohne Rechenzeichen gibt es kein Ergebnis.
- **Prozent:** `50%` = 0,5. `200 + 10%` = 220 und `200 - 10%` = 180, wie bei Taschenrechnern üblich. `200 * 10%` = 20.
- Ergebnis als eigene Zeile direkt am Suchfeld, vor den Apps: „= 1.234,5“ im Zahlenformat der Sprache. Höchstens 10 Nachkommastellen, ohne nachgestellte Nullen. Bei Division durch null oder Unsinn gibt es keine Zeile (keine Fehlermeldung).
- Ein Tipp kopiert das Ergebnis (ohne Tausenderpunkte) in die Zwischenablage. Android 13 und neuer zeigt selbst einen Hinweis, auf Android 12 zeigt clearlauncher kurz „Kopiert“.
- **Eingabetaste (Claude):** Ist die Eingabe eine Rechnung, kopiert sie das Ergebnis. Sonst startet sie wie bisher den ersten Treffer.
- Rechnet ohne Internet und ohne fremde Bibliothek. Ein kleiner eigener Parser mit genauen Dezimalzahlen (`BigDecimal`), damit 0,1 + 0,2 = 0,3 ergibt.
- Kein eigener Schalter. Rechnen ist immer an.

## 4. Verknüpfungen in der Suche

- Durchsucht die App-Verknüpfungen (Shortcuts) aller Apps im Drawer, die nicht versteckt sind. Das sind dieselben, die beim langen Druck auf eine App erscheinen: statische, dynamische und angeheftete. Es braucht kein neues Recht, weil clearlauncher der Startbildschirm ist.
- **Treffer (Claude):** eine Zeile pro Verknüpfung mit dem Symbol der Verknüpfung (sonst dem der App), Name der Verknüpfung und klein darunter der App-Name. Ein Tipp startet die Verknüpfung wie im App-Menü.
- Gefunden wird über den kurzen und den langen Namen der Verknüpfung, unabhängig von Akzenten wie bei Apps. Höchstens 5 Treffer, damit Apps nicht nach hinten rutschen.
- Abfrage erst ab 2 Zeichen und zwischengespeichert, bis sich Apps ändern (Installation, Update). Die Suche darf beim Tippen nicht ruckeln.
- Ausgeblendete Apps: Ihre Verknüpfungen erscheinen, so wie die App selbst in der Suche erscheint. Versteckte Apps: nie.
- Kein eigener Schalter. Bei „Arbeit“-Apps nur, wenn das Arbeitsprofil an ist.

## 5. Kontakte in der Suche

- **Freiwillig:** Recht „Kontakte lesen“ (`READ_CONTACTS`), in beiden Varianten (auch Google Play).
- **Einschalten (Timo):** eine eigene Zeile auf der Willkommensseite (wie Kalender und Standort), die das Recht erfragt, und ein Schalter „Kontakte durchsuchen“ in den Drawer-Einstellungen. Der Schalter fragt beim Einschalten nach dem Recht. Wird das Recht verweigert oder später entzogen, bleibt der Schalter aus bzw. springt auf aus. Bestehende Nutzer sehen die Willkommensseite nicht mehr, sie schalten über die Einstellungen ein.
- **Ab Werk aus.** Ein Erlauben auf der Willkommensseite schaltet den Schalter gleich ein.
- **Treffer:** Zeile mit Kontaktbild (sonst Anfangsbuchstabe im Kreis) und Name. Gesucht wird nur im Namen, nicht in Nummern oder Adressen (Claude). Höchstens 5 Treffer, ab 2 Zeichen.
- **Tipp (Timo):** öffnet den Kontakt in der Kontakte-App. Rechts in der Zeile sitzen zwei Knöpfe: Anrufen öffnet die Telefon-App mit der Hauptnummer (`ACTION_DIAL`, wählt nicht), Nachricht öffnet die SMS-App (`ACTION_SENDTO smsto:`). Ohne Nummer fehlen die Knöpfe. Kein Recht „Anrufe tätigen“.
- Abfrage direkt beim Content Provider zur Laufzeit. Nichts wird gespeichert, nichts verlässt das Gerät, nichts kommt in die Sicherung. Nur Kontakte des eigenen Profils. Arbeitskontakte bleiben außen vor (Claude).
- Datenschutzerklärung (App und Website): ein Absatz zu Kontakten, der für alte und neue Version gilt („Wenn du die Kontaktsuche einschaltest …“). Google Play: Datensicherheit prüfen. Daten, die nur auf dem Gerät verarbeitet werden, gelten nicht als „erhoben“, das wird festgehalten. Begründung für das Recht im Store-Eintrag nicht nötig (kein eingeschränktes Recht).

## 6. Reihenfolge der Treffer

Vom Suchfeld aus gesehen (oben → unten, beim Drawer von unten gespiegelt):

1. Rechenergebnis (3)
2. Apps wie heute (Treffer am Wortanfang zuerst)
3. Verknüpfungen (4) unter einer kleinen Überschrift „Verknüpfungen“
4. Kontakte (5) unter einer kleinen Überschrift „Kontakte“

„Kein Treffer“ erscheint nur, wenn alle vier Gruppen leer sind.

## 7. Such-Widget

- Neues eigenes Widget (`BuiltinKind.Search`) neben Uhr, Wetter und Agenda in der Widget-Auswahl. Frei platzierbar, Größe änderbar (mindestens 2 × 1, Standard 4 × 1), „Auf Glas“ wie die anderen, Eckenradius wie Dock und Widgets.
- Aussehen: eine Suchleiste mit Lupe und „Suchen“, in der Höhe zentriert. Bei mehr als einer Reihe Höhe bleibt die Leiste eine Leiste und steht mittig (Claude).
- **Tipp:** öffnet den Drawer und gleich die Tastatur, unabhängig von „Tastatur sofort öffnen“. Langer Druck: das übliche Widget-Menü (Verschieben, Größe, Entfernen, Auf Glas), bei gesperrtem Homescreen wie bei den anderen Widgets.
- **Ab Werk (Timo):** Bei neuen Installationen (`firstStart`) liegt eine Suchleiste 4 × 1 auf der ersten Seite in der untersten Reihe (Reihe 7 bei 8 Reihen), direkt über dem Dock, auf Glas wie die Uhr. Die Reihe mit den Standard-Apps rückt dafür eine Reihe nach oben (Reihe 6, unter das Wetter). Gibt es keine Standard-Apps, bleibt Reihe 6 frei. Bestehende Nutzer bekommen die Suchleiste nicht.
- Sicherung und Wiederherstellen kennen die neue Art. **Ältere Versionen (Claude):** Die freigegebenen Versionen brechen beim unbekannten `kind` ab und lehnen dann die ganze Sicherung ab. Deshalb wird `BACKUP_VERSION` auf 2 erhöht, sodass ältere Versionen neue Sicherungen sauber als „zu neu“ ablehnen. Alte Sicherungen (Version 1) liest die neue Version weiter ein. Ein Downgrade der App ist auf Android ohne Löschen der Daten nicht möglich, deshalb wird dafür nichts gebaut.

## Einstellungen, Sicherung, Suche

- Neue Werte im `Layout`/`Appearance`: `drawerScrollbar` (aus), `drawerFromBottom` (aus), `searchContacts` (aus).
- Bildlaufleiste und Drawer von unten: in Sicherung, Wiederherstellen und „Aussehen zurücksetzen“ (Drawer-Bereich). Kontakte durchsuchen: in der Sicherung als Wunsch. Beim Wiederherstellen wird er nur eingeschaltet, wenn das Recht da ist, sonst bleibt er aus (kein ungefragter Rechte-Dialog). „Aussehen zurücksetzen“ lässt ihn unverändert, weil er kein Aussehen ist.
- Einstellungssuche: alle drei Schalter mit Suchwörtern je Sprache (z. B. „Buchstaben“, „Index“, „Scrollbar“, „unten“, „Einhand“, „Kontakte“, „Telefonbuch“).
- Gesperrte Einstellungen (Update 2) machen die neuen Schalter grau wie alle anderen.

## Wege

| Frage | Gewählt | Verworfen |
| --- | --- | --- |
| Schließen beim Drawer von unten | Wisch nach unten auf dem Suchfeld (Timo) | Wisch am Listenende (erst durch alle Apps); nur Zurück und Home |
| Reihenfolge beim Drawer von unten | Alles gespiegelt (Timo) | Angepinnte oben (schwer erreichbar); nur Suchfeld unten (widerspricht „erste Apps unten“) |
| Bildlaufleiste ab Werk | Aus (Timo) | An mit Buchstaben beim Berühren; an mit Buchstaben immer sichtbar |
| Kontakt antippen | Kontakt öffnen, Knöpfe für Anrufen und Nachricht ohne Wählen (Timo) | Nur öffnen; direkt anrufen (Fehlanrufe, weiteres Recht) |
| Kontaktsuche anbieten | Willkommensseite und Schalter (Timo) | Nur Schalter; Schalter und Hinweis in der Suche |
| Such-Widget ab Werk | Ja, 4 × 1 direkt über dem Dock, App-Reihe darüber, nur neue Installationen (Timo) | Nur zum Hinzufügen; unter Uhr und Wetter; über der App-Reihe |
| Neue Sicherungen in alten Versionen | `BACKUP_VERSION` 2, alte Versionen lehnen sauber ab (Claude) | Such-Widget in eigenem Feld, das alte Versionen überspringen: mehr Code für einen seltenen Fall |
| Drawer von unten bauen | Dieselbe Liste mit umgekehrter Reihenfolge (`reverseLayout`) und festem Suchfeld unten (Claude) | Eigene zweite Drawer-Ansicht: doppelter Code für Anheften, Ziehen, Menüs |
| Rechnen | Eigener kleiner Parser mit `BigDecimal` (Claude) | Fremde Bibliothek (Größe, Lizenz); `Double` (Rundungsfehler wie 0,30000000000000004) |
| Lieferung | Ein Update, zwei Etappen mit Test-App dazwischen (Timo) | Alles auf einmal; fünf einzelne Schritte direkt nach `main` |

## Bauen und Prüfen

- Worktree `C:\Users\localuser\code\clearlauncher-update-3`, Branch `update-3` ab `main`. Im Code-Ordner `C:\Users\localuser\code\clearlauncher` nie Branch wechseln.
- **Etappe 1 „Drawer“:** Drawer von unten, dann Bildlaufleiste A–Z (sie muss beide Richtungen kennen). Danach Test-App per `installPlayTest` aufs Handy, Timo prüft.
- **Etappe 2 „Suche“:** Rechnen, Verknüpfungen, Kontakte (mit Willkommensseite, Recht, Datenschutztext), Reihenfolge der Treffer, Such-Widget. Danach Test-App, Timo prüft. Nach seinem OK alles zusammen nach `main`. Release erst nach Timos Freigabe.
- **Automatische Tests:** Rechnen (Vorrang, Klammern, Prozent-Regeln, Komma und Punkt als Dezimalzeichen, Ausgabe im Zahlenformat der Sprache, Division durch null, keine Rechnung bei bloßer Zahl oder App-Namen wie „1Password“ oder „7-Zip“), Buchstaben der A–Z-Leiste (Akzente, Ziffern unter #, nur vorhandene Buchstaben), Reihenfolge der Treffer, `firstStart` mit Such-Widget (Suchleiste in der untersten Reihe, App-Reihe darüber, auch ohne Standard-Apps), alte Sicherungen ohne neue Felder einlesen, `BACKUP_VERSION` 2, neue Werte in Sicherung und „Aussehen zurücksetzen“.
- **Am Handy:** Drawer von unten öffnen, blättern, schließen per Wisch am Suchfeld, mit Tastatur offen, mit Arbeitsprofil und „Versteckt“; Anheften und Ziehen in beiden Richtungen; A–Z-Leiste in beiden Richtungen und bei Systemschrift 200 %; Rechnen auf Deutsch und Englisch; Verknüpfungen (z. B. WhatsApp, Maps); Kontakte erlauben, verweigern, Recht entziehen; Such-Widget platzieren, Größe ändern, auf Glas; neue Installation (Daten löschen) zeigt Uhr, Wetter, Suchleiste und Dock; Arabisch (rechts nach links).
- Neue Texte in allen 15 Sprachen. Changelog und Funktionsliste nachführen, Datenschutzerklärung ergänzen.

## Dem Umsetzer überlassen

Genaue Breite und Farbe der A–Z-Leiste und der Blase, Animation beim Ein- und Ausblenden, Wortlaut der kleinen Überschriften, Symbol für „Kopiert“, wie lange Verknüpfungen zwischengespeichert werden, Darstellung des Kontaktbilds.
