# Architektur und Technologie

Entscheidungen: [ADR-0009](../adr/0009-technologie-stack.md),
[ADR-0001](../adr/0001-vertrieb-ueber-f-droid.md).

## Plattform

- **ARC-01** (MUSS) `minSdk = 31` (Android 12). Begründung: dynamische Farbgebung
  (Material You) ist erst ab 31 verfügbar; ein Fallback-Farbschema zu pflegen widerspricht
  dem Minimalismus, und das Zielgerät ist neuer.
- **ARC-02** (MUSS) `targetSdk` und `compileSdk` auf der jeweils aktuellen stabilen API.
- **ARC-03** (MUSS) Kotlin, Jetpack Compose mit Material 3. Keine XML-Layouts außer dem,
  was der `AccessibilityService` zwingend verlangt.

## Abhängigkeiten

Die Regel ist **nicht** „keine Fremdbibliotheken". Eine gute Bibliothek ersetzt
fehleranfälligen eigenen Code — ein SQL-Wrapper ist offensichtlich sinnvoller als von Hand
geschriebene Cursor-Behandlung. Die Regel ist: eine Abhängigkeit darf den
**Berechtigungs- und Angriffsabdruck der App nicht vergrößern**.

### Aufnahmekriterien

Eine Abhängigkeit ist zulässig, wenn **alle** Punkte erfüllt sind:

- **ARC-10** (MUSS) Sie fügt dem gemergten Manifest **keine Berechtigung** hinzu, die die
  App nicht ohnehin deklariert ([06-berechtigungen-und-onboarding.md](06-berechtigungen-und-onboarding.md)).
  Geprüft wird das maschinell, nicht gelesen (siehe ARC-14).
- **ARC-11** (MUSS) Sie enthält keinen Netzwerk-, Telemetrie-, Werbe- oder
  Crash-Reporting-Code und zieht keine Google Play Services nach.
- **ARC-12** (MUSS) Sie ist frei lizenziert, quelloffen und aus Maven Central oder Google
  Maven mit fester Version reproduzierbar beziehbar ([ADR-0001](../adr/0001-vertrieb-ueber-f-droid.md)).
- **ARC-13** (SOLL) Sie löst ein Problem, das spürbar mehr eigenen Code oder mehr
  Fehlerrisiko bedeuten würde — nicht eines, das drei Zeilen Plattform-API löst.

### Durchsetzung im Build

- **ARC-14** (MUSS) Der Build prüft das **gemergte** Manifest gegen eine
  Berechtigungs-Positivliste und bricht bei jeder Abweichung ab. Das deckt den
  Netzwerk-Sonderfall aus [PRIV-11](07-datenschutz.md) mit ab und greift auch dann, wenn
  eine transitive Abhängigkeit etwas einschleust.
- **ARC-15** (MUSS) Der Build prüft ebenso die Liste der **exportierten Komponenten** im
  gemergten Manifest gegen eine Positivliste ([PRIV-16](07-datenschutz.md),
  [PLAN-06](02-planmodell.md)).
- **ARC-16** (SOLL) Ein Bericht über den Abhängigkeitsbaum wird im Repository gepflegt und
  bei Versionswechseln geprüft, damit neue transitive Abhängigkeiten auffallen.

### Aktuell vorgesehen

| Abhängigkeit | Zweck |
|---|---|
| Kotlin Stdlib + Coroutines | Sprache, Nebenläufigkeit |
| AndroidX Core, Activity, Lifecycle | Plattformgrundlagen |
| Compose BOM, Material 3 | Oberfläche |
| AndroidX Room (+ KSP) | Persistenz |
| AndroidX DataStore (Preferences) | Einstellungen |
| JUnit, kotlinx-coroutines-test, Turbine | Unit-Tests (nur Testpfad) |
| Robolectric | Android-Typen ohne Gerät (nur Testpfad) |
| AndroidX Test, `room-testing`, `compose-ui-test-junit4` | Integrations- und UI-Tests (nur Testpfad) |

- **ARC-17** (SOLL) Kein Dependency-Injection-Framework. Begründung ist nicht
  Abhängigkeits-Askese — Hilt verletzt keines der Kriterien oben — sondern die Größe der
  App: bei einer Handvoll langlebiger Objekte ist die Verdrahtung von Hand in einem
  `AppContainer` kürzer als die Konfiguration des Frameworks. Wächst die Objektzahl
  deutlich, ist das neu zu bewerten ([ADR-0009](../adr/0009-technologie-stack.md)).
- **ARC-18** (SOLL) Testbibliotheken unterliegen den Kriterien nur insoweit, als sie nicht
  in den Release-Build gelangen dürfen.

## Modulschnitt

Ein einziges Gradle-Modul (`:app`), innen nach Paketen geschnitten. Mehrere Module wären
bei dieser Größe Zeremonie ohne Nutzen; der Schnitt bleibt aber so, dass eine spätere
Trennung billig ist.

```
de.stundentakt
├─ data          Room-Entitäten, DAOs, DataStore, Repositories
├─ domain        Plan, Fenster, Kontingentberechnung — reines Kotlin, keine Android-Typen
├─ enforcement   AccessibilityService, Sitzungsverfolgung, Overlay, Boot-Receiver
├─ ui            Compose-Bildschirme, ViewModels, Theme
└─ AppContainer  manuelle Verdrahtung
```

- **ARC-20** (MUSS) `domain` enthält **keine** Android-Abhängigkeiten und ist vollständig
  mit JVM-Unit-Tests prüfbar. Die Kontingent- und Fensterlogik ist der Kern und wird auch
  so getestet.
- **ARC-21** (MUSS) Zeit wird in `domain` nur über eine eigene `Clock`-Schnittstelle
  bezogen (monotone und Wanduhrzeit getrennt), damit Zeitsprünge testbar sind.
- **ARC-22** (MUSS) `enforcement` darf nicht auf `ui` zugreifen; das Overlay ist Teil von
  `enforcement` und nutzt eigene Compose-Inhalte über ein `ComposeView` im Overlay-Fenster.
- **ARC-23** (SOLL) Der Zustand der Durchsetzung wird in genau einer Klasse gehalten
  (`EnforcementEngine`), die Ereignisse entgegennimmt und Entscheidungen ausgibt. Sie ist
  ohne Android-Laufzeit testbar.

## Persistenz

- **ARC-30** (MUSS) Room mit den Tabellen `plan`, `plan_app`, `active_period`,
  `usage_segment`. Es gibt keine Tabelle `window_state`: Der Fensterstand wird immer aus
  Plan und Segmenten abgeleitet, damit es nur eine Quelle der Wahrheit gibt.
- **ARC-31** (MUSS) Migrationen werden von Beginn an versioniert; keine
  `fallbackToDestructiveMigration` im Release.
- **ARC-32** (MUSS) Einstellungen liegen in DataStore, nicht in Room.
- **ARC-33** (SOLL) Schreibzugriffe im Durchsetzungspfad erfolgen asynchron und dürfen
  die Erkennung nie blockieren ([ROB-22](08-robustheit.md)).

## Build und Auslieferung

- **ARC-40** (MUSS) Reproduzierbarer Build: feste Abhängigkeitsversionen über einen
  Versionskatalog, keine dynamischen Versionen, deterministische Build-Einstellungen.
- **ARC-41** (MUSS) F-Droid-Metadaten im Repository, Lizenz als freie Lizenz
  (Vorschlag: GPL-3.0-or-later, damit Weiterverbreitung quelloffen bleibt).
- **ARC-42** (MUSS) Release-Build mit R8, Verschleierungsregeln entfernen Log-Aufrufe
  ([PRIV-14](07-datenschutz.md)).
- **ARC-43** (MUSS) Die Manifest-Prüfungen aus [ARC-14](#durchsetzung-im-build) und
  [ARC-15](#durchsetzung-im-build) sind Teil der `check`-Aufgabe und laufen in CI.

## Testumfang

Strategie und Begründung: [ADR-0013](../adr/0013-teststrategie.md).

- **ARC-50** (MUSS) Unit-Tests für `domain` decken mindestens ab: feste und gleitende
  Fenster, Fenstergrenzen-Teilung, Zeitsprünge vorwärts/rückwärts, Sommerzeit- und
  Zeitzonenwechsel, Mehrfachplan-Konflikte, Kontingent 0, Geltungszeiten über Mitternacht.
- **ARC-51** (MUSS) Instrumentierte Tests für alle Room-DAOs, für jede Schemamigration ab
  Version 1 und für die 24-Stunden-Löschung.
- **ARC-52** (MUSS) Compose-UI-Tests für Reibungstor, Plan-Editor, Übersicht und die
  Warnkarte bei fehlender Berechtigung.
- **ARC-53** (MUSS) Mindestens 90 % Zweigabdeckung in `domain`, als Build-Schwelle
  durchgesetzt. Für andere Pakete wird Abdeckung gemessen, aber nicht als Tor verwendet.
- **ARC-54** (MUSS) Keine Tests mit `Thread.sleep` oder echter Wartezeit. Zeit wird über
  die `Clock`-Schnittstelle gesetzt (siehe ARC-21).
- **ARC-55** (MUSS) Room exportiert seine Schemata ins Repository, damit Migrationstests
  gegen echte alte Schemata laufen können.
- **ARC-56** (SOLL) Fakes statt Mocks für Repositories und Uhr; eine Mocking-Bibliothek
  nur mit Begründung im jeweiligen Plan.
- **ARC-57** (SOLL) Gerätegebundene Tests laufen über Gradle Managed Devices, damit die
  Emulator-Konfiguration versioniert ist.
- **ARC-58** (MUSS) Ein manuelles Prüfprotokoll im Repository deckt ab, was sich nicht
  automatisieren lässt: Overlay über Fremd-App, Verhalten bei eingehendem Anruf, Neustart,
  Entzug von Berechtigungen.

## Offene technische Punkte

Bewusst noch nicht entschieden, zu klären vor bzw. während der Implementierung:

- **OPEN-01** Wie zuverlässig liefert `TYPE_WINDOW_STATE_CHANGED` auf dem Zielgerät den
  Wechsel *weg* von einer App? Falls lückenhaft, braucht es einen leichten
  Heartbeat während aktiver Sitzungen. Wird in
  [Plan 00](../plans/00-spike-vordergrunderkennung.md) gemessen, bevor Plan 04 beginnt.
- **OPEN-02** Verhalten bei App-Klonen und Arbeitsprofilen — erst klären, wenn relevant.
- **OPEN-03** Ob die Boot-Kennung aus [ROB-04](08-robustheit.md) über
  `SystemClock.elapsedRealtime` plus Startzeitpunkt oder über eine beim Boot erzeugte
  Zufalls-ID gebildet wird.
