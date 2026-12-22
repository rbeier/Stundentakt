# ADR-0008 — Monotone Uhr als Basis jeder Dauermessung

Status: akzeptiert
Datum: 2026-12-22

## Kontext

Die Systemzeit kann der Nutzer selbst verstellen. Eine Abrechnung, die auf Wanduhrzeit
basiert, ist mit zwei Taps in den Einstellungen zurücksetzbar — die trivialste aller
Umgehungen.

## Optionen

1. **Nur Wanduhrzeit** — einfach, aber trivial umgehbar.
2. **Nur monotone Zeit (`elapsedRealtime`)** — unmanipulierbar, aber „jede volle Stunde"
   ist ohne Wanduhrzeit nicht definierbar, und die monotone Uhr beginnt nach jedem Neustart
   bei null.
3. **Beide, mit klarer Zuständigkeit** — monoton für Dauern, Wanduhr für Grenzen.

## Entscheidung

Option 3. Dauern werden ausschließlich monoton gemessen
([MEAS-10](../requirements/03-messung-und-abrechnung.md)); Wanduhrzeit dient nur Fenstergrenzen,
Geltungszeiten und Anzeige. Fensterenden werden doppelt gespeichert und enden beim
**späteren** der beiden Zeitpunkte ([ROB-12](../requirements/08-robustheit.md)).

## Konsequenzen

- Die Uhr zurückzustellen verlängert eine Sperre, statt sie aufzuheben — das ist die
  gewünschte Asymmetrie.
- Jedes Segment braucht eine Boot-Kennung, weil monotone Werte aus verschiedenen
  Boot-Zyklen nicht vergleichbar sind ([ROB-04](../requirements/08-robustheit.md)).
- Nach einem Neustart steht für den laufenden Zeitraum keine monotone Referenz aus der
  Zeit davor zur Verfügung. Die Kombination „neu starten **und** Uhr zurückstellen" bleibt
  daher teilweise wirksam. Das ist eine bekannte Restlücke; sie kostet den Nutzer einen
  vollständigen Neustart und erfüllt damit den Zweck der Reibung.
- Alle Zeitzugriffe laufen in der Domänenschicht über eine `Clock`-Schnittstelle, damit
  Sprünge testbar sind ([ARC-21](../requirements/10-architektur-und-stack.md)).
