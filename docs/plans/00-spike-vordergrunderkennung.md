# Plan 00 — Spike: Verhalten der Vordergrund-Erkennung messen

## Ziel

In einem Wegwerf-Prototypen auf dem echten Zielgerät messen, wie sich Androids
Bedienungshilfen-Ereignisse tatsächlich verhalten — **bevor** Plan 04 und 05 ihre
Architektur darauf stützen. Ergebnis ist ein Messbericht mit Zahlen, kein Produktivcode.

## Warum eigener Plan

[ADR-0002](../adr/0002-vordergrunderkennung-accessibility.md) setzt darauf, dass
`TYPE_WINDOW_STATE_CHANGED` ereignisgesteuert ausreicht und kein Polling nötig ist. Diese
Annahme trägt die gesamte Durchsetzung. Stimmt sie auf dem Zielgerät nicht, ändert sich
das Design der Engine in Plan 04 (Heartbeat, Tick-Planung, Sitzungsende) und der
Systemanbindung in Plan 05. Diese Messung nachträglich zu machen hieße, zwei fertige
Pläne umzubauen.

Entsprechend ist der Spike **zeitlich begrenzt auf einen Arbeitstag**. Er soll Fragen
beantworten, nicht eine App bauen. Wenn eine Frage nach einem Tag offen ist, wird das
Ergebnis „unklar, Annahme konservativ wählen" dokumentiert — auch das ist ein Ergebnis.

## Abgrenzung

- Kein Produktivcode. Nichts aus dem Prototyp wird übernommen außer Erkenntnissen und
  gegebenenfalls den ermittelten Filterkriterien.
- Keine Tests, keine Architektur, keine Oberfläche über das zum Messen Nötige hinaus.
- Keine Entscheidung über Funktionsumfang. Der Spike liefert Zahlen; die daraus folgenden
  Entscheidungen werden in den betroffenen Plänen und ADRs eingetragen.

## Voraussetzungen

Keine. Läuft vor oder parallel zu Plan 01.

## Zu beantwortende Fragen

Jede Frage braucht eine Antwort **mit Zahl**, nicht mit Eindruck.

| Nr. | Frage | Betrifft |
|---|---|---|
| F1 | Wird der Wechsel **weg** von einer App zuverlässig gemeldet, oder nur das Erscheinen der neuen? Bei wie vielen von 100 Wechseln fehlt ein Ereignis? | [OPEN-01](../requirements/10-architektur-und-stack.md), [ENF-07](../requirements/04-durchsetzung.md) |
| F2 | Latenz zwischen Sichtbarwerden einer App und Eintreffen des Ereignisses: Median und schlechtester Wert aus 100 Messungen | [ENF-05](../requirements/04-durchsetzung.md) |
| F3 | Welche Ereignisse erzeugen Statusleiste, Benachrichtigungsschublade, Lautstärkeregler, Tastatur, Berechtigungsdialoge und Systemdialoge? Welche Merkmale unterscheiden sie zuverlässig von echten App-Wechseln? | [ENF-03](../requirements/04-durchsetzung.md) |
| F4 | Was wird bei geteiltem Bildschirm und Bild-im-Bild gemeldet? Lässt sich die *fokussierte* App erkennen? | [MEAS-03](../requirements/03-messung-und-abrechnung.md) |
| F5 | Werden geplante Weckrufe in Doze rechtzeitig ausgelöst? Vergleich ungenauer `AlarmManager`-Alarm gegen Coroutine-Verzögerung über eine Nacht | Plan 05, Tick-Planung |
| F6 | In welcher Reihenfolge und mit welchem Abstand treffen `SCREEN_ON`, `USER_PRESENT` und das erste `WINDOW_STATE_CHANGED` nach dem Entsperren ein? | [MEAS-01](../requirements/03-messung-und-abrechnung.md), [ENF-04](../requirements/04-durchsetzung.md) |
| F7 | Stromverbrauch des reinen Dienstes über 24 h ohne weitere Last | [E6](../requirements/00-vision-und-scope.md) |
| F8 | Wird der Dienst nach einem Neustart automatisch wieder gebunden, und wie lange nach `BOOT_COMPLETED`? | [ROB-01](../requirements/08-robustheit.md) |

## Vorgehen

- Minimale App mit einem `AccessibilityService`, der jedes Ereignis mit Wanduhrzeit,
  monotoner Zeit, Ereignistyp, Paket- und Klassenname in eine lokale Datei schreibt.
- Dazu ein Empfänger für die Bildschirm- und Boot-Ereignisse und zwei konkurrierende
  Weckruf-Mechanismen für F5.
- Messreihe für F1 und F2: mindestens 100 protokollierte Wechsel zwischen mehreren Apps,
  darunter die später tatsächlich überwachten. Wechsel über Launcher, Aufgabenwechsler,
  Benachrichtigung und Zurück-Geste getrennt auswerten — sie verhalten sich erfahrungsgemäß
  unterschiedlich.
- Auswertung mit einem kleinen Skript, nicht per Augenmaß.

Auch der Prototyp kommt **ohne `INTERNET`-Berechtigung** aus. Das Protokoll enthält die
eigene Nutzungshistorie im Klartext; es wird nach der Auswertung gelöscht und gelangt
nicht ins Repository.

## Artefakte

- `docs/messungen/vordergrunderkennung.md`: Gerät, Android-Version, Hersteller-ROM,
  Messdatum, Rohzahlen und die Antworten F1 bis F8.
- Daraus abgeleitete Folgeentscheidungen, eingetragen an ihrem Platz:
  - Heartbeat ja/nein und in welcher Frequenz → Nachtrag in
    [Plan 04](04-durchsetzungs-engine.md) und [Plan 05](05-systemanbindung.md)
  - Filterkriterien für Systemfenster → [Plan 05](05-systemanbindung.md)
  - Tick-Mechanismus → [Plan 05](05-systemanbindung.md)
  - Umgang mit geteiltem Bildschirm und Bild-im-Bild → gegebenenfalls Korrektur von
    [MEAS-03](../requirements/03-messung-und-abrechnung.md)
  - Falls eine Annahme von [ADR-0002](../adr/0002-vordergrunderkennung-accessibility.md)
    nicht trägt: Nachtrag oder ersetzender ADR, **nicht** eine stille Abweichung im Code.
- Der Prototyp-Code bleibt auf einem eigenen Zweig oder wird gelöscht. Er wird nicht in
  den Hauptzweig gemischt.

## Erfolgskriterien

- [ ] Alle acht Fragen sind mit Zahlen beantwortet, einschließlich der ausdrücklichen
      Antwort „unklar" dort, wo die Messung nichts hergab.
- [ ] F1 beruht auf mindestens 100 protokollierten Wechseln, nach Wechselart aufgeschlüsselt.
- [ ] Die Folgeentscheidungen sind in Plan 04 und Plan 05 eingetragen, bevor diese
      begonnen werden.
- [ ] Kein Prototyp-Code im Hauptzweig; das Messprotokoll mit Nutzungsdaten ist gelöscht.
- [ ] Der Zeitrahmen von einem Arbeitstag wurde eingehalten oder die Überschreitung ist
      im Bericht begründet.

## Offene Punkte

- Auf welchen Geräten und Android-Versionen gemessen wird. Mindestens auf dem tatsächlich
  genutzten Gerät; weitere Geräte sind Zugabe, kein Anspruch.
- Ob F5 und F7 eine zweite Nacht brauchen, weil eine einzelne Messung zu verrauscht ist.
