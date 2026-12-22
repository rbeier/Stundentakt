# Plan 05 — Systemanbindung: Dienst, Empfänger, Sitzungen

## Ziel

Die Engine aus Plan 04 mit dem echten Android verbinden: Vordergrundwechsel erkennen,
Bildschirm- und Zeitereignisse empfangen, nach einem Neustart wieder anlaufen und die
zurückgegebenen Aktionen ausführen.

## Abgrenzung

Keine Entscheidungslogik — alles, was eine Entscheidung ist, gehört in Plan 04. Keine
Darstellung des Overlays (Plan 06); dieser Plan reicht `ShowBlock` nur weiter.

## Voraussetzungen

Plan 04 sowie der Befund aus [Plan 00](00-spike-vordergrunderkennung.md).

## Abgedeckte Anforderungen

[ENF-01](../requirements/04-durchsetzung.md) bis [ENF-07](../requirements/04-durchsetzung.md),
[ENF-30](../requirements/04-durchsetzung.md),
[ROB-01](../requirements/08-robustheit.md) bis [ROB-04](../requirements/08-robustheit.md),
[ROB-11](../requirements/08-robustheit.md), [ROB-20](../requirements/08-robustheit.md),
[PRIV-15](../requirements/07-datenschutz.md), [PRIV-16](../requirements/07-datenschutz.md),
[PERM-01](../requirements/06-berechtigungen-und-onboarding.md),
[PERM-04](../requirements/06-berechtigungen-und-onboarding.md),
[PERM-06](../requirements/06-berechtigungen-und-onboarding.md),
[MEAS-11](../requirements/03-messung-und-abrechnung.md), [MEAS-12](../requirements/03-messung-und-abrechnung.md).

## Zu erstellende Artefakte

- `StundentaktAccessibilityService` mit einer XML-Konfiguration, die
  `canRetrieveWindowContent="false"` setzt und ausschließlich `typeWindowStateChanged`
  abonniert. Kein `flagRetrieveInteractiveWindows`.
- Ereignisfilter: Systemfenster, Eingabemethoden, Lautstärkeregler und Berechtigungsdialoge
  dürfen keine Sitzung beenden ([ENF-03](../requirements/04-durchsetzung.md)). Filterkriterien
  dokumentieren, denn sie sind gerätespezifisch heikel.
- Empfänger für `ACTION_SCREEN_OFF`, `ACTION_SCREEN_ON`, `ACTION_USER_PRESENT`,
  `ACTION_TIME_CHANGED`, `ACTION_TIMEZONE_CHANGED` — zur Laufzeit registriert, nicht im
  Manifest, damit keine exportierten Komponenten entstehen.
- `BootReceiver` für `BOOT_COMPLETED`: Zustand wiederherstellen, Aufbewahrungslöschung
  anstoßen.
- `SystemClock`-Implementierung des `Clock`-Vertrags inklusive **Boot-Kennung**.
- Ausführung der Engine-Aktionen: Segmente schreiben, Ticks planen (`AlarmManager` oder
  Coroutine-Verzögerung — Entscheidung begründen), Overlay-Aufrufe weiterreichen.
- Beobachtung von `observePlans()`, um `PlansChanged` in die Engine zu geben.
- `EnforcementStatus`, der der Oberfläche meldet, ob der Dienst gebunden und die
  Berechtigungen erteilt sind ([ONB-10](../requirements/06-berechtigungen-und-onboarding.md) wird in
  Plan 09 angezeigt, die Quelle entsteht hier).

## Schnittstellen

- Liefert `EnforcementStatus` als `Flow` für Plan 09.
- Ruft `BlockPresenter` (Plan 06) über eine schmale Schnittstelle auf:
  `showBlock(...)`, `hideBlock()`, `showWarning(...)`. Diese Schnittstelle definiert
  Plan 05 und Plan 06 implementiert sie.
- Erweitert die Positivliste exportierter Komponenten um den Bedienungshilfen-Dienst und
  den Boot-Empfänger — die einzigen beiden erlaubten Ergänzungen.

## Tests

- Robolectric: Ereignisfolgen auf dem Dienst erzeugen die erwarteten Engine-Ereignisse.
- Robolectric: Systemfenster-Ereignisse werden gefiltert und erzeugen **kein**
  `ForegroundChanged`.
- Robolectric: Bildschirm- und Zeitereignisse kommen an.
- `SystemClock`: Boot-Kennung ändert sich nach simuliertem Neustart; monotone und
  Wanduhrzeit sind unabhängig abfragbar.
- Instrumentiert: nach `BOOT_COMPLETED` ist der Zustand aus der Datenbank wiederhergestellt.
- Manuell (ins Protokoll von Plan 10): echte Latenzmessung des Overlays auf dem Zielgerät,
  Verhalten bei herstellerseitigem Prozessabbruch.

## Erfolgskriterien

- [ ] Die Dienstkonfiguration enthält nachweislich `canRetrieveWindowContent="false"` und
      nur `typeWindowStateChanged`.
- [ ] Außer Launcher-Activity, Bedienungshilfen-Dienst und Boot-Empfänger ist keine
      Komponente exportiert; `checkExportedComponents` bestätigt das.
- [ ] Vordergrundwechsel werden auf dem Zielgerät zuverlässig erkannt, gemessen über ein
      Protokoll von mindestens 100 Wechseln.
- [ ] Nach einem echten Neustart greift die Durchsetzung ohne Zutun des Nutzers.

## Offene Punkte

- **[OPEN-03](../requirements/10-architektur-und-stack.md)**: Form der Boot-Kennung.
- Umsetzungsdetails der Filterkriterien und der Tick-Planung. Die *Grundlage* beider
  Entscheidungen liefert [Plan 00](00-spike-vordergrunderkennung.md) (Fragen F3 und F5);
  dieser Plan setzt sie um und hält die konkrete Wahl hier fest. Braucht die Tick-Planung
  eine zusätzliche Berechtigung für exakte Alarme, wird sie **nicht** genommen — dann
  ungenaue Alarme verwenden und die Folgen dokumentieren.
- Ob der Befund aus Plan 00 einen Heartbeat nötig macht; falls ja, dessen Frequenz.
