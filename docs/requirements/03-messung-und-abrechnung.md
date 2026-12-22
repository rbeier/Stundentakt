# Messung und Abrechnung

Was als Nutzung zählt und wie Verbrauch gegen ein Kontingent gerechnet wird.
Erkennung und Blockade stehen in [04-durchsetzung.md](04-durchsetzung.md).

Entscheidungen: [ADR-0003](../adr/0003-fenstermodi-waehlbar.md),
[ADR-0008](../adr/0008-monotone-zeitbasis.md).

## Was als Nutzung zählt

- **MEAS-01** (MUSS) Verbrauch entsteht genau dann, wenn **alle** Bedingungen gelten:
  1. eine überwachte App ist die Vordergrund-App,
  2. der Bildschirm ist an,
  3. das Gerät ist entsperrt,
  4. der zugehörige Plan ist aktiv und innerhalb seiner Geltungszeit.
- **MEAS-02** (MUSS) Bildschirm aus, Sperrbildschirm, App im Hintergrund oder Wechsel in
  eine andere App beenden die Sitzung sofort.
- **MEAS-03** (SOLL) Bild-im-Bild und Splitscreen zählen **nicht** als Vordergrund-Nutzung,
  solange eine andere App die fokussierte ist. Begründung: sonst läuft Verbrauch
  unbemerkt weiter. Diese Einschränkung ist als bekannte Lücke dokumentiert.
- **MEAS-04** (MUSS) Die Auflösung der Messung beträgt 1 Sekunde.
- **MEAS-05** (MUSS) Laufender Verbrauch wird mindestens alle **15 Sekunden** sowie bei
  jedem Sitzungsende persistiert, damit ein Prozessabbruch höchstens 15 Sekunden
  unterschlägt.

## Zeitbasis

- **MEAS-10** (MUSS) Jede **Dauermessung** verwendet die monotone Uhr
  (`SystemClock.elapsedRealtime`), nicht die Wanduhrzeit. Siehe
  [ADR-0008](../adr/0008-monotone-zeitbasis.md).
- **MEAS-11** (MUSS) **Fenstergrenzen** fester Fenster und Geltungszeiten verwenden die
  Wanduhrzeit, weil „jede volle Stunde" nur so definiert ist.
- **MEAS-12** (MUSS) Jedes Segment speichert beide Zeitbasen. Weicht beim Abschluss das
  Wanduhr-Delta um mehr als 5 Sekunden vom monotonen Delta ab, gilt das monotone Delta
  als Dauer und es wird ein Zeitsprung vermerkt ([08-robustheit.md](08-robustheit.md)).

## Feste Fenster

- **MEAS-20** (MUSS) Das aktuelle Fenster ergibt sich aus Mitternacht Ortszeit plus
  ganzzahligen Vielfachen der Fensterlänge.
- **MEAS-21** (MUSS) Beim Fensterwechsel beginnt der Verbrauch bei 0.
- **MEAS-22** (MUSS) Eine laufende Sitzung wird an der Fenstergrenze geteilt: die Sekunden
  davor zählen zum alten, die danach zum neuen Fenster. Die Sitzung selbst läuft weiter.
- **MEAS-23** (MUSS) Ein zum Zeitpunkt des Fensterwechsels aktives Overlay verschwindet
  automatisch, sobald wieder Kontingent vorhanden ist — ohne dass der Nutzer etwas tun muss.
- **MEAS-24** (SOLL) Zeitzonenwechsel und Sommerzeitumstellung verschieben die
  Fenstergrenzen auf die neue Ortszeit. Bereits verbrauchte Zeit im laufenden Fenster
  bleibt erhalten; das laufende Fenster wird höchstens verlängert, nie verkürzt.

### Bekannte Eigenschaft: Fenstergrenzen-Hopping

Bei festen Fenstern lassen sich zwei Kontingente aneinanderhängen (10:55 → 11:05 ergibt
10 Minuten am Stück). Das ist eine akzeptierte Eigenschaft des Modells, keine Lücke —
wem das zu weich ist, wählt den gleitenden Modus. Die UI SOLL diesen Zusammenhang bei der
Moduswahl in einem Satz erklären.

## Gleitende Fenster

- **MEAS-30** (MUSS) Verbrauch ist die Summe der Nutzungssekunden in den letzten
  `windowLength` Sekunden vor jetzt.
- **MEAS-31** (MUSS) Der Verbrauch sinkt kontinuierlich, wenn alte Segmente aus dem Fenster
  herausfallen. Eine Sperre endet also automatisch, sobald wieder genug Zeit frei ist.
- **MEAS-32** (MUSS) Dazu werden Nutzungs**segmente** mit Start und Ende gespeichert.
  Segmente älter als 24 h werden gelöscht ([07-datenschutz.md](07-datenschutz.md)).
- **MEAS-33** (SOLL) Die Neuberechnung erfolgt ereignisgesteuert: bei Sitzungsstart, alle
  15 Sekunden während einer Sitzung und zum Zeitpunkt, an dem das nächste Segment aus dem
  Fenster fällt. Kein Dauer-Polling.

## Rest und Vorwarnung

- **MEAS-40** (MUSS) Restkontingent = max(0, Kontingent − Verbrauch).
- **MEAS-41** (MUSS) Bei Restkontingent 0 gilt der Plan als erschöpft; die Durchsetzung
  greift innerhalb von 1 Sekunde.
- **MEAS-42** (SOLL) Bei **60 Sekunden** Restkontingent erscheint eine Vorwarnung
  ([04-durchsetzung.md](04-durchsetzung.md)). Ist das gesamte Kontingent kürzer als
  120 Sekunden, erfolgt die Vorwarnung bei der Hälfte.
- **MEAS-43** (MUSS) Die Vorwarnung erscheint höchstens einmal pro Fenster und Plan.

## Anzeige des Zurücksetzens

- **MEAS-50** (MUSS) Bei festen Fenstern wird die Uhrzeit des nächsten Zurücksetzens
  angezeigt („wieder ab 11:00").
- **MEAS-51** (MUSS) Bei gleitenden Fenstern wird die Wartezeit bis zur nächsten freien
  Minute angezeigt („in 7 Min wieder 1 Min verfügbar"), berechnet aus dem ältesten
  Segment im Fenster.

## Abnahmekriterien

- 5-Minuten-Kontingent, feste Stunde: nach 5 Minuten Nutzung blockiert; um Punkt zur
  vollen Stunde wieder frei, ohne Nutzerinteraktion.
- Bildschirm während der Nutzung ausschalten, 10 Minuten warten, wieder einschalten:
  der Verbrauch ist um die Bildschirm-Aus-Zeit **nicht** gestiegen.
- Systemzeit während einer Sitzung um 2 Stunden zurückstellen: der Verbrauch sinkt nicht
  und das Kontingent wird nicht zurückgesetzt.
- Prozess der App während einer laufenden Sitzung beenden: höchstens 15 Sekunden
  Verbrauch gehen verloren.
- Gleitendes Fenster 60 min / 5 min: nach Erschöpfung wird exakt 60 Minuten nach der
  ersten verbrauchten Minute wieder genau 1 Minute frei.
