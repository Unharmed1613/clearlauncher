# Uhr-Widget – Kurzentwurf (11.12.2026)

## Wozu
Timo möchte neben dem Wetter ein eigenes Datum-Uhrzeit-Widget auf dem Homescreen, im selben Stil wie die übrigen eingebauten Widgets.

## Entschieden (Timo)
- Aufbau: Uhrzeit sehr groß, darunter das Datum ausgeschrieben („Freitag, 11. Dezember“).
- Darunter klein der nächste Wecker („Sa 07:00“ mit Wecker-Symbol), nur wenn einer gestellt ist.
- Hintergrund umschaltbar: frei auf dem Hintergrundbild (Standard) oder auf Glas wie das Wetter, im Menü des Widgets.
- Weckeranzeige ebenfalls abschaltbar (Nachtrag): Schalter „Wecker anzeigen“ im Menü, Standard an.

## Vorschläge (Claude), von Timo freigegeben
- Eingebautes Widget wie das Wetter: in der Auswahl unter „clearlauncher“ als „Uhr“, startet mit 4 × 2, Größe frei änderbar.
- Schrift wächst mit dem Widget (Höhe und Breite), ohne die Schriftgrößen-Einstellung des Systems (sonst läuft die Zeit über den Rand).
- 24/12 Stunden wie im System; ohne Sekunden; springt genau zur vollen Minute um.
- Frei auf dem Bild: weiße Schrift mit weichem Schatten. Auf Glas: dieselbe Fläche wie das Wetter.
- Tippen öffnet die Wecker der Uhr-App.
- Menü: „Auf Glas“ an/aus, „Entfernen“.

## Nicht dabei
Sekunden, Termine, analoges Zifferblatt, Weltzeit.

## Ansätze
- **Eingebautes Widget erweitern (gewählt):** zweite Art `Clock` am bestehenden `BuiltinWidgetItem`, gleiche Gesten, Größenänderung, Glas, Vorschau.
- Android-Systemwidget (TextClock-AppWidget): verworfen, weil es Glas und Verhalten der eingebauten Widgets nicht teilt und Timo „selbst gezeichnet“ gewählt hat.
- Eigener Elementtyp neben `BuiltinWidgetItem`: verworfen, verdoppelt Ziehen, Größenänderung und Menü ohne Gewinn.

## Für die Umsetzung wichtig
- Das Wetter wird heute für jedes eingebaute Widget geholt; Uhr-Widgets dürfen keine Wetter- oder Standortabfrage auslösen, und das Hinzufügen einer Uhr fragt nicht nach dem Standort.
- Alte Layouts ohne die neuen Felder müssen weiter laden.
