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

- [x] Die Engine hat keine Android-Abhängigkeit und wird ausschließlich mit JVM-Tests geprüft.
- [x] Alle oben genannten Szenarien sind als Tests vorhanden und grün. (Systemfenster:
      die Filterung selbst liegt in Plan 05; die Engine wird mit wiederholten Ereignissen für
      dieselbe App geprüft, die Sitzung läuft dann durch.)
- [x] Kein Polling: über ein 24-h-Szenario ohne Nutzung wird kein überflüssiger Tick geplant.
- [x] `onEvent` ist frei von Nebenwirkungen — es gibt nur Aktionen zurück. (Die Engine ändert
      nur ihren eigenen Speicherzustand; sie hält keine Referenz auf Datenbank, Overlay oder
      Alarme.)

## Offene Punkte

- Interne Zustandsdarstellung.
- Ob die Engine Ein-Thread-Annahmen macht oder selbst synchronisiert. Entscheidung hier
  dokumentieren, weil Plan 05 sich darauf verlässt.

### Entscheidungen (Umsetzung)

Klasse: `de.stundentakt.enforcement.DefaultEnforcementEngine` (Datei `DefaultEnforcementEngine.kt`),
implementiert `EnforcementEngine` unverändert aus `EnforcementContract.kt`. Reine Kotlin, kein
Android-Import. Tests: `app/src/test/kotlin/de/stundentakt/enforcement/` (44 Tests, ein Testrahmen
`Sim`, der die Rolle von Plan 05 spielt: Ticks ausführen, `FakeClock` springen lassen).

**Befund aus Plan 00 und Heartbeat.** Der Messbericht ist leer (alle Felder `TODO`), F5 ist
fallen gelassen. Nach der Regel des Spikes gilt die konservative Annahme „Heartbeat während
aktiver Sitzungen: ja". Umsetzung ohne Vertragsänderung: Der 15-Sekunden-Takt, den MEAS-05
ohnehin verlangt, *ist* der Heartbeat. Solange eine Sitzung läuft, hat die Engine immer
höchstens 15 s später einen Tick angefordert. Die Engine kann das Sitzungsende nicht selbst
erraten (der Vertrag kennt kein Ereignis dafür). Plan 05 kann bei jedem dieser Ticks, falls es
einen Weg gibt, die aktuelle Vordergrund-App zu erfragen, ein `ForegroundChanged` einspeisen:
Wiederholungen derselben App sind folgenlos, ein Wechsel beendet die Sitzung. Ob es diesen
Weg ohne `canRetrieveWindowContent` gibt, ist offen (Plan 05). Fällt ein Ereignis „weg von der
App" aus und gibt es keine Rückfrage, läuft die Sitzung zu lange, bis die Kontingentgrenze
sie beendet - das ist die bewusst benannte Restlücke.

**Threading.** `onEvent` ist `@Synchronized`: von jedem Thread aufrufbar, Zustand wird nie
nebenläufig verändert. Plan 05 muss trotzdem die *Reihenfolge* der Ereignisse sicherstellen
und die zurückgegebenen Aktionen in genau dieser Reihenfolge ausführen (z. B. alles über
einen Eingangskanal).

**Zustandsdarstellung.** Pläne, Segmente der letzten 24 h (je Plan, im Speicher), zuletzt
gemeldete Vordergrund-App, Entsperrt-Flag, pro angerechnetem Plan ein offener Abschnitt der
Sitzung, angezeigter Block, ausgesprochene Vorwarnungen, zuletzt angeforderter Tick. Der
Verbrauch wird nur geschrieben, nie aus der Datenbank gelesen (ROB-22). Der Entscheidungspfad
nutzt `ConflictResolver` und `QuotaCalculator` aus Plan 02; die Engine rechnet kein Kontingent
selbst.

**Konstruktion und Wiederherstellung.** `DefaultEnforcementEngine(clock, initialPlans,
initialSegments, screenUnlocked = true, warningsEnabled = { true })`. Da `onEvent` nicht
`suspend` ist, kann die Engine die Datenbank nicht selbst lesen: Plan 05 baut sie mit
`DefaultEnforcementEngine.restore(clock, planRepository, usageRepository)`, das Pläne und die
Segmente der letzten 24 h lädt. Eine beim Absturz laufende Sitzung gilt mit ihrem letzten
gesicherten Stand als beendet (ROB-03); die Engine startet ohne bekannte Vordergrund-App und
misst ab dem nächsten `ForegroundChanged`. `screenUnlocked` sollte Plan 05 mit dem echten Stand
füllen. `warningsEnabled` ist ein Lambda, weil `Settings.warningsEnabled` im Vertrag kein
Ereignis hat; Plan 05 übergibt `{ settings.warningsEnabled }` oder filtert `ShowWarning` selbst.

**Ereignisse.**
- `ForegroundChanged(pkg)`: `null` oder ein Paket ohne Plan beendet die Sitzung. Dasselbe Paket
  erneut ändert nichts. Wechsel zwischen zwei Apps desselben Plans schneiden keinen Abschnitt.
  Ereignisse bei gesperrtem Bildschirm werden gemerkt, zählen aber nicht.
- `ScreenOff`: Sitzung beenden, sichtbaren Block per `HideBlock` entfernen.
- `ScreenUnlocked`: Sitzung mit der zuletzt bekannten Vordergrund-App wieder aufnehmen (sonst
  ließe sich die Messung durch Sperren/Entsperren aussetzen, wenn Android kein neues
  Fensterereignis schickt; F6 ist nicht gemessen). Ist diese App erschöpft, kommt `ShowBlock`.
- `PlansChanged`: ersetzt die Pläne; Abschnitte gelöschter Pläne werden verworfen (das
  Repository würde sie ohnehin ablehnen), andere werden gesichert und je nach neuem Stand
  fortgesetzt oder beendet. So lädt die Engine auch nach „Alle Daten löschen" neu: Plan 05
  schickt dann `PlansChanged`; der Speicherverbrauch gelöschter Pläne verschwindet, ein neuer
  Plan beginnt bei 0.
- `Tick`: reine Neubewertung. Ein verspäteter oder veralteter Tick ist harmlos.
- `TimeChanged`: Abschnitte trennen, Tick verwerfen und neu planen. Ein Segment, dessen
  Wanduhr-Delta um mehr als 5 s vom monotonen abweicht, bekommt als Ende-Wanduhr
  `Start + monotone Dauer` (MEAS-12); Zeitsprünge ohne Broadcast werden spätestens an der
  nächsten 15-s-Sicherung genauso behandelt.

**Sitzung und Segmente.** Pro angerechnetem Plan ein offener Abschnitt (PLAN-41). Alle 15 s
werden alle Abschnitte gesichert und neu begonnen (je ein `PersistSegment`), ebenso bei
Sitzungsende, Planänderung, Blockade und Zeitsprung. Abschnitte enden und beginnen an den
Grenzen der Geltungszeit, weil der Tick auf `nextStatusChangeMonotonic` fällt (PLAN-37). Fällt
ein Tick verspätet, endet der Abschnitt zum Zeitpunkt des Ticks, nicht der Grenze - Plan 05
sollte den Tick deshalb nicht übermäßig ungenau planen.

**Tick-Planung (kein Polling).** Nach jeder Bewertung wird der früheste der folgenden
Zeitpunkte als `ScheduleTick` angefordert, nur wenn die Vordergrund-App bei entsperrtem
Bildschirm in mindestens einem aktiven Plan steht: `nextStatusChangeMonotonic` jedes
solchen Plans, bei laufender Sitzung die nächste 15-s-Sicherung sowie Vorwarnung und
Erschöpfung. Letztere beiden berechnet die Engine über denselben `QuotaCalculator` mit einer
um den Versatz verschobenen Uhr (Bisektion, Millisekunden genau); die Engine enthält keine
eigene Kontingentformel. Ohne überwachte Vordergrund-App oder bei gesperrtem Bildschirm wird
nichts angefordert. Ein neuer `ScheduleTick` kommt nur, wenn er früher liegt als der noch
ausstehende. Der Vertrag kennt kein Abbrechen: ein überholter Tick löst eine folgenlose
Neubewertung aus. Plan 05 darf einen einzelnen Slot (neuer ersetzt alten) oder eine Warteschlange
verwenden; beides funktioniert.

**Erschöpfung ist 1-s-genau, nicht ms-genau.** Plan 02 wertet einen Plan als erschöpft, sobald
keine *volle* Sekunde mehr frei ist. Bei 300 s Kontingent kommt `ShowBlock` daher 1 ms nach
299 s Nutzung, also in der 300. Sekunde, nicht bei 300,000 s. „Genau bei Sekunde 300" aus dem
Testplan ist so zu lesen; die Tests nageln 299,001 s fest. Dasselbe gilt für die Vorwarnung
(bei 60 s Rest: 1 ms nach 239 s).

**Block.** `ShowBlock` kommt beim Eintritt in die Blockade und wenn sich Plan, Name,
Rücksetzzeit oder Wartezeit ändern (z. B. nach `TimeChanged` oder `PlansChanged`), sonst nicht
erneut. `HideBlock`, sobald die App wechselt, der Plan wieder Kontingent hat oder
nicht mehr gilt, bei `ScreenOff` und bei Planänderung. Bei mehreren erschöpften Plänen wählt
der `ConflictResolver` (PLAN-42). Verschwindet ein Block, weil der Plan wieder Kontingent hat,
beginnt im selben Zug die neue Sitzung.

**Vorwarnung.** Schwelle: 60 s, bei Kontingent unter 120 s die Hälfte (MEAS-42). Einmal pro
Plan, bis der Rest wieder über die Schwelle steigt (neues festes Fenster, gleitend: genug Zeit
frei geworden) - das deckt „auch wenn die App zwischendurch verlassen wird" ab (MEAS-43). Wird
eine App mit weniger als der Schwelle Rest geöffnet und war noch nicht gewarnt, kommt die Warnung
sofort. Der Warnstand liegt nur im Speicher: nach einem Prozessneustart innerhalb desselben
Fensters kann die Warnung einmal erneut erscheinen.

**Speicherverbrauch.** Segmente, die älter als 24 h sind (monoton im selben Boot, sonst über die
Wanduhr), werden aus dem Speicher entfernt.

### Bekannte Grenzen

- Zeitzonenwechsel mit nicht ganzstündigem Versatz richtet die Fenster neu aus; ein laufendes
  Fenster kann früher enden und sein Verbrauch aus dem Blick geraten (Plan 02, Vertrag kennt
  keinen Fensterstand). Zeitumstellung und ganzstündige Wechsel sind abgedeckt. Für Plan 10.
- Nach Prozessneustart kennt die Engine die Vordergrund-App nicht, bis das nächste
  Fensterereignis kommt. Wird der Dienst neu gestartet, während die Nutzer gerade in einer
  überwachten App sind, läuft bis zum nächsten Wechsel keine Messung. Plan 05 sollte, wenn
  möglich, beim Binden die aktuelle App einspeisen.
- ENF-30 (Stundentakt wird nie blockiert) setzt Plan 05 um; die Engine kennt das eigene Paket
  nicht. Plan 05 sollte Ereignisse des eigenen Pakets als „nicht überwacht" melden.
