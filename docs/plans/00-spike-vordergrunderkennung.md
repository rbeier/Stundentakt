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

| Nr. | Frage | Betrifft | Status |
|---|---|---|---|
| F1 | Wird der Wechsel **weg** von einer App zuverlässig gemeldet, oder nur das Erscheinen der neuen? Bei wie vielen von 100 Wechseln fehlt ein Ereignis? | [OPEN-01](../requirements/10-architektur-und-stack.md), [ENF-07](../requirements/04-durchsetzung.md) | offen |
| F2 | Latenz zwischen Sichtbarwerden einer App und Eintreffen des Ereignisses: Median und schlechtester Wert aus 100 Messungen | [ENF-05](../requirements/04-durchsetzung.md) | offen |
| F3 | Welche Ereignisse erzeugen Statusleiste, Benachrichtigungsschublade, Lautstärkeregler, Tastatur, Berechtigungsdialoge und Systemdialoge? Welche Merkmale unterscheiden sie zuverlässig von echten App-Wechseln? | [ENF-03](../requirements/04-durchsetzung.md) | offen |
| F4 | Was wird bei geteiltem Bildschirm und Bild-im-Bild gemeldet? Lässt sich die *fokussierte* App erkennen? | [MEAS-03](../requirements/03-messung-und-abrechnung.md) | offen |
| F5 | Werden geplante Weckrufe in Doze rechtzeitig ausgelöst? Vergleich ungenauer `AlarmManager`-Alarm gegen Coroutine-Verzögerung über eine Nacht | Plan 05, Tick-Planung | **unklar — fallen gelassen** |
| F6 | In welcher Reihenfolge und mit welchem Abstand treffen `SCREEN_ON`, `USER_PRESENT` und das erste `WINDOW_STATE_CHANGED` nach dem Entsperren ein? | [MEAS-01](../requirements/03-messung-und-abrechnung.md), [ENF-04](../requirements/04-durchsetzung.md) | offen |
| F7 | Stromverbrauch des reinen Dienstes über 24 h ohne weitere Last | [E6](../requirements/00-vision-und-scope.md) | **unklar — fallen gelassen** |
| F8 | Wird der Dienst nach einem Neustart automatisch wieder gebunden, und wie lange nach `BOOT_COMPLETED`? | [ROB-01](../requirements/08-robustheit.md) | offen |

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

## Erkenntnisse aus dem Bau des Prototyps

Diese Erkenntnisse stammen aus der Implementierung des Wegwerf-Prototyps, **nicht** aus
einer Gerätemessung — Letztere steht noch aus und gehört nach
[docs/messungen/vordergrunderkennung.md](../messungen/vordergrunderkennung.md). Sie sind
trotzdem für Plan 04/05 relevant, weil sie bereits jetzt Annahmen aus ADR-0002 und dem
Vorgehen oben korrigieren:

- **SCREEN_ON/SCREEN_OFF/USER_PRESENT sind keine Manifest-Broadcasts.** Diese drei
  Intents lassen sich seit jeher nicht per `<receiver>` im Manifest empfangen (implicit
  broadcast exception), nur `BOOT_COMPLETED` geht statisch. Für F6 mussten sie dynamisch
  registriert werden — im Prototyp im `AccessibilityService` selbst, weil der ohnehin
  durchgehend läuft. Für Plan 05 heißt das: der `AccessibilityService` ist auch der
  richtige Ort für diese Registrierung, nicht ein separater Receiver wie ursprünglich im
  Vorgehen oben skizziert.
- **Die F5-Coroutine-Variante gehört in den `AccessibilityService`-Prozess, nicht in
  einen eigenen Dienst.** Ein zusätzlicher Vordergrunddienst nur für die
  Coroutine-Kette hätte ADR-0002s Konsequenz „kein zusätzlicher Dienst" unterlaufen und
  wäre kein fairer Vergleich zur späteren Architektur gewesen. Der Prototyp startet die
  `delay()`-Kette deshalb direkt im Service-Scope.
- **F5 braucht kein `SCHEDULE_EXACT_ALARM`.** Der Vergleich ist bewusst „ungenauer Alarm"
  (`setAndAllowWhileIdle`) gegen Coroutine — eine exakte Alarmberechtigung würde eine
  stärkere Zusage testen, als Plan 05 später tatsächlich braucht.
- **F1 lässt sich nicht allein aus dem eigenen Log berechnen.** Ein fehlendes „Wechsel
  weg"-Ereignis zeigt sich im Log per Definition als *Abwesenheit* einer Zeile — das
  Auswertungsskript kann nur Auffälligkeiten (z. B. doppelte identische Ereignisse)
  markieren, nicht fehlende Ereignisse zählen. F1 braucht zusätzlich ein manuell
  geführtes Wechselprotokoll während der Messung, gegen das die Logzeilen abgeglichen
  werden.
- **F2 (Latenz) ist aus denselben Gründen nicht automatisch messbar.** Ohne externe
  Referenzzeit gibt es keinen „Sichtbarwerden"-Zeitpunkt, gegen den das Ereignis
  verglichen werden könnte. Der Prototyp sieht dafür eine manuelle Stoppuhr-Referenz bei
  einzelnen, bewusst langsamen Wechseln vor.
- **`getWindows()`/`AccessibilityWindowInfo.root` scheitern still, nicht laut**, wenn
  `canRetrieveWindowContent = false` gesetzt ist (kein `SecurityException`, nur `null`).
  Die F4-Auswertung im Prototyp ist entsprechend defensiv (`root` kann `null` sein) statt
  auf einen Fehler zu prüfen.
- **F7 (24-Stunden-Akkutest) ist mit den hier verfügbaren Mitteln nicht durchführbar.**
  Es gibt kein Testfenster, in dem ein Gerät 24 Stunden lang unbeaufsichtigt isoliert
  mitläuft — weder in dieser Umgebung noch im bisherigen Ablauf. Vorschlag: F7 entweder
  auf eine kürzere, dafür wiederholte Stichprobe umstellen (z. B. dreimal 2 Stunden
  Leerlauf mit Akku-Prozentpunkten statt mAh) oder als eigenständige, zeitlich
  entkoppelte Aufgabe führen, die nicht den Ein-Tag-Rahmen des Spikes belastet. Beides
  ist in [docs/messungen/vordergrunderkennung.md](../messungen/vordergrunderkennung.md)
  als offene Methodikfrage einzutragen, bevor F7 beantwortet wird.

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

- [ ] F1–F4, F6 und F8 sind mit Zahlen beantwortet, einschließlich der ausdrücklichen
      Antwort „unklar" dort, wo die Messung nichts hergab. F5 und F7 sind fallen gelassen
      und mit „unklar, Annahme konservativ" abgeschlossen (siehe Offene Punkte) —
      **kein** Pendenzpunkt für eine spätere Runde.
- [ ] F1 beruht auf mindestens 100 protokollierten Wechseln, nach Wechselart aufgeschlüsselt.
- [ ] Die Folgeentscheidungen aus F1–F4, F6, F8 sind in Plan 04 und Plan 05 eingetragen,
      bevor diese begonnen werden. Für F5/F7 wird dort stattdessen die konservative
      Annahme aus „Offene Punkte" eingetragen.
- [ ] Kein Prototyp-Code im Hauptzweig; das Messprotokoll mit Nutzungsdaten ist gelöscht.
- [ ] Der Zeitrahmen von einem Arbeitstag wurde eingehalten oder die Überschreitung ist
      im Bericht begründet.

## Offene Punkte

- Auf welchen Geräten und Android-Versionen gemessen wird. Mindestens auf dem tatsächlich
  genutzten Gerät; weitere Geräte sind Zugabe, kein Anspruch.
- **F5 und F7 werden fallen gelassen, nicht zurückgestellt.** Beide bräuchten ein
  unbeaufsichtigtes Langzeit-Testfenster (eine Nacht bzw. 24 h) auf einem echten Gerät,
  das nicht verfügbar ist, und es ist keines vorgesehen. Statt auf „später" zu vertagen,
  greift die eigene Regel aus diesem Plan: eine nach einem Tag offene Frage wird als
  „unklar, Annahme konservativ wählen" dokumentiert — das *ist* das Ergebnis für F5 und
  F7, nicht ein Pendenzpunkt. Für Plan 04/05 heißt das konkret:
  - F5 unklar → konservativ von einem Heartbeat während aktiver Sitzungen ausgehen
    (ADR-0002 revidiert sich damit selbst in Richtung „Heartbeat ja"), bis Gegenbeweis.
  - F7 unklar → kein Zahlenwert für den Stromverbrauch; stattdessen im Feld beobachten
    (z. B. über Nutzerrückmeldungen oder einen späteren, bewusst separaten Messauftrag),
    statt die Entscheidung am Spike-Ergebnis aufzuhängen.
  - Der Prototyp-Code für F5/F7 (AlarmManager- vs. Coroutine-Kette, Akku-Vergleich)
    bleibt im Repository erhalten, falls die Fragen doch einmal beantwortet werden sollen
    — er wird dafür aber nicht aktiv eingeplant.
