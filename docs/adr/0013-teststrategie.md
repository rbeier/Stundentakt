# ADR-0013 — Teststrategie

Status: akzeptiert
Datum: 2026-12-22

## Kontext

Stundentakt ist eine App, deren Fehler leise sind. Ein Limit, das nicht greift, meldet sich
nicht — man merkt es erst daran, dass man wieder eine Stunde gescrollt hat. Ein Limit, das
falsch greift, sperrt zum falschen Zeitpunkt aus. Beides ist manuell schwer zu entdecken,
weil die kritischen Pfade zeit- und zustandsabhängig sind: Fenstergrenzen, Zeitsprünge,
Neustarts, überlappende Pläne.

Dazu kommt, dass sich die riskantesten Teile **nicht** sinnvoll manuell testen lassen. Um
zu prüfen, was bei einer Fenstergrenze um Mitternacht während einer laufenden Sitzung bei
gleichzeitiger Sommerzeitumstellung passiert, müsste man warten oder das Gerät
manipulieren. Automatisiert ist dieser Fall eine Zeile.

## Optionen

1. **Manuelles Durchklicken** — bei zeitabhängiger Logik untauglich, Regressionen bleiben
   unentdeckt.
2. **Nur Unit-Tests der Domäne** — deckt den Kern ab, lässt aber Persistenz, Migrationen
   und das Zusammenspiel der Durchsetzung ungeprüft. Genau dort sitzen Datenverlust und
   stille Ausfälle.
3. **Testpyramide nach Android-Standard** — viele schnelle JVM-Tests, eine mittlere Schicht
   Integrationstests gegen echte Room-Datenbank und Compose-Oberfläche, wenige
   gerätegebundene Tests, plus ein kurzes manuelles Protokoll für das wirklich nicht
   Automatisierbare.

## Entscheidung

Option 3. Die Teststrategie ist Teil der Definition of Done, nicht ein späterer Schritt:
**kein Plan gilt als abgeschlossen, dessen Tests fehlen.**

### Schichten

| Schicht | Ort | Werkzeuge | Gegenstand |
|---|---|---|---|
| Unit (JVM) | `src/test` | JUnit, kotlinx-coroutines-test, Turbine | Domäne: Fenster, Kontingente, Geltungszeiten, Konflikte, Zeitsprünge. Keine Android-Typen. |
| Unit mit Android-Bezug | `src/test` | zusätzlich Robolectric | ViewModels, Ereignisauswertung, alles mit Android-Typen, aber ohne Gerätebedarf |
| Integration (Gerät/Emulator) | `src/androidTest` | AndroidX Test, `room-testing` | DAOs gegen echtes SQLite, **Migrationen**, Aufbewahrungslöschung, DataStore |
| Oberfläche | `src/androidTest` | `compose-ui-test-junit4` | Reibungstor, Editor, Übersicht, Berechtigungs-Warnkarte |
| Manuell | Protokoll im Repository | — | Overlay über Fremd-App, eingehender Anruf, Neustart, Entzug von Berechtigungen |

### Verbindliche Regeln

- **Die Domäne wird gegen eine `Clock`-Schnittstelle getestet**, nie gegen die echte Uhr.
  Jeder Test, der „warten" müsste, setzt stattdessen die Testuhr. Tests, die
  `Thread.sleep` verwenden, sind nicht zulässig.
- **Fakes vor Mocks.** Für Repositories und die Uhr werden handgeschriebene Fakes
  verwendet. Eine Mocking-Bibliothek wird nur dort eingesetzt, wo ein Fake unverhältnismäßig
  wäre — und das ist zu begründen. Begründung: Mocks prüfen Aufrufe, Fakes prüfen Verhalten;
  bei zeitabhängiger Logik ist Verhalten die interessantere Frage.
- **Room-Migrationen werden ab Schemaversion 1 getestet**, mit exportierten Schemata im
  Repository. `fallbackToDestructiveMigration` ist im Release verboten
  ([ARC-31](../requirements/10-architektur-und-stack.md)) — ein Datenverlust hieße hier: alle Pläne weg,
  also faktisch die Deinstallation der Selbstbindung.
- **Jeder behobene Fehler bekommt zuerst einen fehlschlagenden Test.**
- **Abdeckung** wird gemessen, aber nur für die Domänenschicht als Schwelle verwendet:
  dort mindestens **90 % Zweigabdeckung**. Für die übrigen Schichten ist die Zahl eine
  Beobachtung, kein Tor — eine Abdeckungsquote als Gesamtziel erzeugt Tests, die Zeilen
  berühren statt Verhalten zu prüfen.
- **Jeder Plan in [`docs/plans/`](../plans/README.md) listet seine Testfälle** und gilt
  erst als erfüllt, wenn sie grün sind und in CI laufen.

### Pflicht-Testfälle

Diese Fälle MÜSSEN abgedeckt sein, weil sie bei manueller Prüfung praktisch nie entdeckt
werden:

- Fenstergrenze während laufender Sitzung — Teilung des Verbrauchs
  ([MEAS-22](../requirements/03-messung-und-abrechnung.md))
- Systemzeit vorwärts und rückwärts, über eine Fenstergrenze hinweg
  ([ROB-12](../requirements/08-robustheit.md) bis [ROB-15](../requirements/08-robustheit.md))
- Neustart mit Boot-Kennungswechsel ([ROB-04](../requirements/08-robustheit.md))
- Sommerzeitumstellung und Zeitzonenwechsel ([MEAS-24](../requirements/03-messung-und-abrechnung.md))
- Geltungszeit über Mitternacht, am Wochentagswechsel ([PLAN-33](../requirements/02-planmodell.md))
- Dieselbe App in mehreren Plänen, gleichzeitige Anrechnung
  ([PLAN-40](../requirements/02-planmodell.md), [PLAN-41](../requirements/02-planmodell.md))
- Kontingent 0 ([PLAN-24](../requirements/02-planmodell.md))
- Gleitendes Fenster: Freiwerden exakt beim Herausfallen des ältesten Segments
  ([MEAS-31](../requirements/03-messung-und-abrechnung.md))
- Prozessabbruch während einer Sitzung, Verlust höchstens 15 s
  ([MEAS-05](../requirements/03-messung-und-abrechnung.md))
- Reibung: Countdown-Rücksetzung beim Verlassen ([FRI-12](../requirements/05-reibung.md)),
  Freigabefenster ([FRI-30](../requirements/05-reibung.md)), Begründungstext wird nicht persistiert
  ([FRI-21](../requirements/05-reibung.md))
- Aufbewahrung: Segmente älter als 24 h verschwinden ([PRIV-21](../requirements/07-datenschutz.md))

## Konsequenzen

- Testbibliotheken kommen hinzu. Sie unterliegen den Aufnahmekriterien aus
  [ADR-0009](0009-technologie-stack.md) nur insoweit, als sie nicht in den Release-Build
  gelangen dürfen ([ARC-18](../requirements/10-architektur-und-stack.md)); Berechtigungen können sie
  ohnehin nicht einschleusen, weil die Manifestprüfung gegen den Release-Build läuft.
- Die Architektur muss testbar **bleiben**: Domäne ohne Android-Typen
  ([ARC-20](../requirements/10-architektur-und-stack.md)), Zeit nur über `Clock`
  ([ARC-21](../requirements/10-architektur-und-stack.md)), die Durchsetzungslogik als ereignisgetriebene
  Klasse ohne Android-Laufzeit ([ARC-23](../requirements/10-architektur-und-stack.md)). Diese drei
  Anforderungen sind damit nicht mehr nur Stilfragen, sondern Voraussetzung dieses ADR.
- Gerätegebundene Tests brauchen einen Emulator in CI. Umsetzung über Gradle Managed
  Devices, damit die Konfiguration im Repository steht und nicht in der CI-Oberfläche.
- Der Aufwand ist real und liegt grob in der Größenordnung des Produktivcodes. Das ist für
  eine App dieser Größe vertretbar, weil die Alternative — stille Fehlfunktion — den Zweck
  der App vollständig aushebelt.
- Was sich nicht automatisieren lässt, wird nicht wegdiskutiert, sondern als manuelles
  Protokoll geführt ([10-abnahme-und-release.md](../plans/10-abnahme-und-release.md)).
