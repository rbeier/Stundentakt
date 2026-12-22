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

- [x] `de.stundentakt.domain` enthält keinen Import aus `android.*` oder `androidx.*`.
- [x] Mindestens 90 % Zweigabdeckung in `domain`, als Build-Schwelle durchgesetzt.
- [x] Alle oben genannten Testfälle existieren und sind grün.
- [x] Kein Test verwendet `Thread.sleep` oder echte Wartezeit.
- [x] Alle Pflicht-Testfälle aus [ADR-0013](../adr/0013-teststrategie.md), die die Domäne
      betreffen, sind abgedeckt.

## Offene Punkte

- Interne Datenstrukturen und Aufteilung in Klassen, solange der Vertrag eingehalten wird.
- Ob Fenstergrenzen über `java.time` oder eigene Arithmetik berechnet werden.

### Entscheidungen (Umsetzung)

- **Klassen:** Pakete `de.stundentakt.domain` (Vertrag und Rechenlogik) und `de.stundentakt.data`
  (`SystemClock`). `DefaultQuotaCalculator(clock)` implementiert `QuotaCalculator` und delegiert
  an `FixedWindowCalculator`, `SlidingWindowCalculator` und `ActivePeriodEvaluator`. Er ist
  zustandslos: er liest nur die `Clock` und die übergebenen Segmente. Ergänzungen zum Vertrag
  (erlaubt): `TimeSample`, `Clock.sample()`, `UsageSegment.durationMillis`.
- **`java.time` statt eigener Arithmetik:** Fenstergrenzen laufen über `java.time` mit der Zone
  aus der `Clock`.
- **Feste Fenster in echter Zeit:** Grenze = Ortsmitternacht plus Vielfache der Fensterlänge,
  gezählt in verstrichener Zeit ab dieser Mitternacht. Eine Zeitumstellung mitten im Tag
  verschiebt daher keine bereits berechnete Grenze (MEAS-24). Der letzte Block eines Tages
  reicht bis zur nächsten Ortsmitternacht: an 23-h-Tagen ist er kürzer, an 25-h-Tagen länger
  (kein Zwergfenster).
- **Doppelte Endzeit (ROB-12) und monotone Achse (ROB-15):** Verbrauch wird für ein Fenster auf
  der monotonen Achse summiert (nur Segmente desselben Boot-Zyklus). "Lebende" Fenster sind das
  Fenster der aktuellen Wanduhr und jedes Fenster, in dem ein Segment dieses Boot-Zyklus lag und
  dessen monotones Ende noch nicht erreicht ist. Ist eines davon erschöpft, sperrt der Plan, bis
  das späteste dieser Fenster endet. Ein auf der monotonen Achse abgeschlossenes Fenster lebt nie
  wieder auf. Segmente früherer Boot-Zyklen zählen nur über die Wanduhr (ROB-04).
  `resetAtWallMillis` ist das monotone Ende, umgerechnet in die aktuelle Wanduhr.
- **Auflösung:** Intern Millisekunden. `consumedSeconds` rundet auf, `remainingSeconds` ab;
  erschöpft heißt: keine volle Sekunde mehr frei. `exhausted` ist nur wahr, wenn der Plan jetzt
  gilt (PLAN-35). Verbrauch wird auch außerhalb der Geltungszeit ausgewiesen (PLAN-36).
- **Segmentdauer:** immer das monotone Delta (MEAS-10/12). Für die Zuordnung zu Fenstern gilt ein
  Segment als `[startWall, startWall + Dauer)`; die End-Wanduhr wird ignoriert.
- **`nextFreeInSeconds` (gleitend):** nur gesetzt, solange der Plan erschöpft ist: Sekunden bis
  mindestens eine volle Sekunde frei ist; `null`, wenn die Sperre nie von selbst endet
  (Kontingent 0). `resetAtWallMillis` ist bei FIXED immer gesetzt (Ende des maßgeblichen Fensters).
- **`nextStatusChangeMonotonic`:** frühester Zeitpunkt, an dem sich `applicable`, `exhausted`,
  `consumedSeconds` oder `remainingSeconds` ohne weitere Nutzung ändern: Beginn/Ende einer
  Geltungszeit (inklusive Zeitumstellungen der Zone), bei FIXED das Ende des maßgeblichen Fensters
  (nur wenn darin Verbrauch liegt), bei SLIDING der Moment des Freiwerdens (nur wenn erschöpft; das
  stetige Absinken des Verbrauchs ist keine eigene Zustandsänderung). Pausierter Plan: `null`.
  Das Ergebnis ist exakt in Millisekunden; die Durchsetzung plant daraus ihren Tick.
- **Geltungszeit mit `start == end`:** der Vertrag lässt das offen; die Domäne wertet es als 24 h
  ab dem Start, damit "Mo-Fr 00:00-24:00" als 0/0 darstellbar ist. Vorläufig, siehe Rückmeldung.
- **`PlanValidator`** meldet alle Verstöße als Liste (`PlanViolation`). Über die vier genannten
  Prüfungen hinaus: negatives Kontingent, Minuten außerhalb 0..1439, Geltungszeit ohne Wochentage.
- **`ConflictResolver`** kennt nur Pläne, die die App enthalten und jetzt gelten; die Anrechnung
  gilt nur für diese (PLAN-35, PLAN-41). Bei mehreren erschöpften Plänen gewinnt der mit dem
  spätesten `nextStatusChangeMonotonic` (`null` = unendlich), bei Gleichstand der erste (PLAN-42).
- **`TimeJumpDetector`:** Schwelle strikt größer als 5 s; über einen Boot-Wechsel hinweg kein Urteil.
  `TimeJump.exceedsNoticeThreshold` (> 5 min) liefert die Grundlage für den Hinweis aus ROB-14.
- **`SystemClock`** liegt in `data` und nimmt als Boot-Kennung den Systemzähler
  `Settings.Global.BOOT_COUNT` (ohne Berechtigung lesbar).
- **Platzhalter `.gitkeep`** in `domain` und `data` entfernt.

### Bekannte Grenzen (an Plan 04 und Plan 10 weitergereicht)

- Segmente tragen keine Zone und keinen Fenster-Bezug. Ein Zeitzonenwechsel mit nicht
  ganzstündigem Versatz richtet die Fenster neu aus, ein laufendes Fenster kann dabei früher
  enden und sein Verbrauch aus dem Blick geraten. Zeitumstellung und ganzstündige Wechsel sind
  abgedeckt. Eine volle Lösung bräuchte den Fensterzustand (`window_state`, ARC-30) als Eingabe
  und damit eine Vertragsänderung.
- Die Domäne zählt Segmente so, wie sie aufgezeichnet wurden (PLAN-37): Die Durchsetzung muss
  Segmente an Beginn und Ende der Geltungszeit beenden und neu beginnen.
