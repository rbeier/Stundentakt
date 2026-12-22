# Plan 02 — Domänenkern: Zeit, Fenster, Kontingente

## Ziel

Die gesamte Rechenlogik der App als reines Kotlin ohne einen einzigen Android-Typ:
Wann gilt ein Plan, wie viel ist verbraucht, wie viel bleibt, wann ändert sich das wieder.

## Abgrenzung

Keine Persistenz, keine Ereignisverarbeitung, kein Sitzungs-Lebenszyklus, keine
Oberfläche. Dieser Plan beantwortet Fragen, er beobachtet nichts und speichert nichts.

## Voraussetzungen

Plan 01.

## Abgedeckte Anforderungen

[PLAN-20](../requirements/02-planmodell.md) bis [PLAN-25](../requirements/02-planmodell.md),
[PLAN-30](../requirements/02-planmodell.md) bis [PLAN-38](../requirements/02-planmodell.md),
[PLAN-40](../requirements/02-planmodell.md) bis [PLAN-42](../requirements/02-planmodell.md),
das gesamte [03-messung-und-abrechnung.md](../requirements/03-messung-und-abrechnung.md) außer
MEAS-01 bis MEAS-05 (die gehören zu Plan 04/05),
[ROB-10](../requirements/08-robustheit.md) bis [ROB-15](../requirements/08-robustheit.md),
[ARC-20](../requirements/10-architektur-und-stack.md), [ARC-21](../requirements/10-architektur-und-stack.md),
[ARC-50](../requirements/10-architektur-und-stack.md), [ARC-53](../requirements/10-architektur-und-stack.md),
[ARC-54](../requirements/10-architektur-und-stack.md).

## Zu erstellende Artefakte

- Die Modelle aus dem Schnittstellenvertrag in [README.md](README.md): `Plan`,
  `ActivePeriod`, `UsageSegment`, `PlanStatus`, `Clock`, `QuotaCalculator`.
- `SystemClock`-Implementierung in `data` oder `enforcement` — **nicht** in `domain`.
- `FixedWindowCalculator`: Fenstergrenzen ausgehend von Mitternacht Ortszeit, Teilung an
  der Grenze, Zurücksetzen, doppelte Endzeit (Wanduhr und monoton) mit „das spätere gewinnt".
- `SlidingWindowCalculator`: Summe über das Intervall, Zeitpunkt des nächsten Freiwerdens.
- `ActivePeriodEvaluator`: Zutreffen inklusive Mitternachtsüberschreitung und Vereinigung
  mehrerer Zeiträume.
- `PlanValidator`: Kontingent ≤ Fensterlänge, mindestens eine App, gleitendes Fenster ≤ 24 h,
  erlaubte Fensterlängen.
- `ConflictResolver`: mehrere Pläne pro App, strengste Regel gewinnt, Anrechnung auf alle.
- `TimeJumpDetector`: Abweichung zwischen Wanduhr- und monotonem Delta, Schwelle 5 s.

## Schnittstellen

Exakt der Vertrag „Domäne" aus [README.md](README.md). Ergänzungen sind erlaubt,
Änderungen an den dort genannten Signaturen nicht.

## Tests

JVM-Unit-Tests mit einer `FakeClock`, die Wanduhr und monotone Zeit **unabhängig**
verstellen kann. Mindestens:

- Festes 1-h-Fenster, Kontingent 5 min: Verbrauch, Erschöpfung, Zurücksetzen um Punkt.
- Sitzung über die Fenstergrenze: Teilung, beide Fenster korrekt belastet.
- Fensterlängen 15 min bis 24 h, jeweils korrekte Ausrichtung an Mitternacht.
- Gleitendes Fenster: Freiwerden exakt beim Herausfallen des ältesten Segments, auf die
  Sekunde geprüft.
- Kontingent 0: ab der ersten Sekunde erschöpft, `remainingSeconds == 0`, kein negativer Wert.
- Geltungszeit Mo–Fr 07:00–20:00: Samstag nicht anwendbar, Montag 06:59 nicht, 07:00 ja.
- Geltungszeit 22:00–07:00 mit Starttag Freitag: Samstag 02:00 anwendbar, Sonntag 02:00 nicht.
- Zwei Geltungszeiten im selben Plan: Vereinigung, keine gegenseitige Aufhebung.
- Geltungszeit kürzer als das Fenster: Kontingent wird nicht anteilig gekürzt.
- Verbrauch bleibt beim Verlassen und Wiederbetreten der Geltungszeit erhalten.
- Wanduhr 2 h zurück während einer Sitzung: Verbrauch unverändert, Fenster endet zur
  monotonen Zeit.
- Wanduhr 1 h vor: kein doppeltes Kontingent innerhalb derselben realen Stunde.
- Rückwärtssprung über eine Fenstergrenze: abgeschlossenes Fenster lebt nicht wieder auf.
- Sommerzeitumstellung vorwärts und rückwärts, Zeitzonenwechsel: laufendes Fenster wird
  nie verkürzt.
- Boot-Kennungswechsel: monotone Werte aus altem Boot-Zyklus werden nicht verglichen.
- Dieselbe App in zwei Plänen: Anrechnung auf beide, Blockade durch den ersten erschöpften.
- `nextStatusChangeMonotonic` liefert für jede Konstellation den richtigen Zeitpunkt —
  das ist die Grundlage der Tick-Planung in Plan 04 und ein beliebter Fehlerort.

## Erfolgskriterien

- [ ] `de.stundentakt.domain` enthält keinen Import aus `android.*` oder `androidx.*`.
- [ ] Mindestens 90 % Zweigabdeckung in `domain`, als Build-Schwelle durchgesetzt.
- [ ] Alle oben genannten Testfälle existieren und sind grün.
- [ ] Kein Test verwendet `Thread.sleep` oder echte Wartezeit.
- [ ] Alle Pflicht-Testfälle aus [ADR-0013](../adr/0013-teststrategie.md), die die Domäne
      betreffen, sind abgedeckt.

## Offene Punkte

- Interne Datenstrukturen und Aufteilung in Klassen, solange der Vertrag eingehalten wird.
- Ob Fenstergrenzen über `java.time` oder eigene Arithmetik berechnet werden.
