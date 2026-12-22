# Plan 04 — Durchsetzungs-Engine

## Ziel

Die Entscheidungslogik der Durchsetzung als eine testbare Klasse: Ereignisse hinein,
Aktionen heraus. Sie weiß, wann eine Sitzung beginnt und endet, wann gewarnt und wann
blockiert wird — ohne Android anzufassen.

## Abgrenzung

Dieser Plan empfängt keine echten Systemereignisse (Plan 05) und zeigt nichts an
(Plan 06). Er berechnet auch keine Kontingente selbst, sondern nutzt den
`QuotaCalculator` aus Plan 02.

## Voraussetzungen

Plan 02, Plan 03 sowie der Befund aus
[Plan 00](00-spike-vordergrunderkennung.md) — er entscheidet, ob die Engine einen
Heartbeat für das Sitzungsende braucht oder rein ereignisgesteuert arbeiten kann.

## Abgedeckte Anforderungen

[MEAS-01](../requirements/03-messung-und-abrechnung.md) bis [MEAS-05](../requirements/03-messung-und-abrechnung.md),
[MEAS-40](../requirements/03-messung-und-abrechnung.md) bis [MEAS-43](../requirements/03-messung-und-abrechnung.md),
[ENF-31](../requirements/04-durchsetzung.md), [ENF-32](../requirements/04-durchsetzung.md),
[ROB-20](../requirements/08-robustheit.md), [ROB-22](../requirements/08-robustheit.md),
[ARC-23](../requirements/10-architektur-und-stack.md), [PLAN-40](../requirements/02-planmodell.md),
[PLAN-41](../requirements/02-planmodell.md), [PLAN-42](../requirements/02-planmodell.md).

## Zu erstellende Artefakte

- `EnforcementEngine` nach dem Schnittstellenvertrag, als Zustandsmaschine über
  Sitzung, Blockadezustand und Vorwarnungszustand.
- Sitzungsverwaltung: Start bei Vordergrundwechsel auf eine überwachte App bei entsperrtem
  Bildschirm, Ende bei Wechsel, Sperre, Bildschirm aus oder Blockade.
- Regelmäßiges Sichern: alle 15 s ein `PersistSegment` für den bisher gelaufenen Teil,
  damit ein Prozessabbruch höchstens 15 s kostet.
- Tick-Planung über `nextStatusChangeMonotonic`: die Engine fordert über `ScheduleTick`
  genau dann einen Weckruf an, wenn sich ohne weitere Nutzung etwas ändert. Kein Polling.
- Entscheidung über `ShowBlock` / `HideBlock` inklusive Auswahl des zu nennenden Plans bei
  mehreren erschöpften ([PLAN-42](../requirements/02-planmodell.md)).
- Vorwarnung einmal pro Fenster und Plan ([MEAS-43](../requirements/03-messung-und-abrechnung.md)).
- Wiederherstellung des Zustands aus der Datenbank beim Start, ohne Verbrauchsverlust.
- Verbrauchsstand wird im Speicher gehalten und nur geschrieben, nie im
  Entscheidungspfad gelesen ([ROB-22](../requirements/08-robustheit.md)).

## Schnittstellen

Exakt der Vertrag „Durchsetzung" aus [README.md](README.md). Plan 05 ruft `onEvent` auf
und führt die zurückgegebenen Aktionen aus; Plan 06 setzt `ShowBlock` und `ShowWarning` um.

## Tests

Reine JVM-Tests mit `FakeClock` und Fake-Repositories, Ereignisfolgen als Szenarien:

- Öffnen → 5 min Nutzung → `ShowBlock` genau bei Sekunde 300, nicht früher, nicht später.
- Bildschirm aus mitten in der Sitzung → Segment endet, kein weiterer Verbrauch; Bildschirm
  an und entsperrt → neue Sitzung.
- Bildschirm an, aber **nicht** entsperrt → kein Verbrauch.
- Wechsel in eine nicht überwachte App → Sitzung endet sofort.
- Wechsel zwischen zwei Apps **desselben** Plans → Sitzung läuft durch, keine Lücke,
  kein doppelter Verbrauch.
- Systemfenster (Lautstärke, Tastatur, Berechtigungsdialog) → Sitzung läuft weiter.
- Erschöpfung während laufender Sitzung → Sitzung endet, Overlay-Zeit zählt nicht als Nutzung.
- Erschöpfung bei ausgeschaltetem Bildschirm → kein `ShowBlock`, erst beim nächsten Öffnen.
- Fensterwechsel bei sichtbarem Overlay → `HideBlock` ohne Nutzerinteraktion.
- Vorwarnung: genau einmal pro Fenster, auch wenn die App zwischendurch verlassen wird.
- Kontingent unter 120 s: Vorwarnung bei der Hälfte.
- Alle 15 s ein `PersistSegment`; nach simuliertem Abbruch fehlen höchstens 15 s.
- `PlansChanged` mitten in einer Sitzung: Plan verschärft, Plan pausiert, Plan gelöscht,
  App aus dem Plan entfernt — jeweils korrekte Folgeaktion.
- `TimeChanged` während einer Sitzung → kein Verbrauchssprung, kein vorzeitiges Freiwerden.
- Zustandswiederherstellung nach Neustart: Verbrauch aus der Datenbank, sofort korrekt.
- `ScheduleTick` wird nie häufiger als nötig angefordert — ein Test, der die Anzahl der
  geplanten Ticks über ein 24-h-Szenario zählt.

## Erfolgskriterien

- [ ] Die Engine hat keine Android-Abhängigkeit und wird ausschließlich mit JVM-Tests geprüft.
- [ ] Alle oben genannten Szenarien sind als Tests vorhanden und grün.
- [ ] Kein Polling: über ein 24-h-Szenario ohne Nutzung wird kein überflüssiger Tick geplant.
- [ ] `onEvent` ist frei von Nebenwirkungen — es gibt nur Aktionen zurück.

## Offene Punkte

- Interne Zustandsdarstellung.
- Ob die Engine Ein-Thread-Annahmen macht oder selbst synchronisiert. Entscheidung hier
  dokumentieren, weil Plan 05 sich darauf verlässt.
