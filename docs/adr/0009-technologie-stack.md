# ADR-0009 — Technologie-Stack und Kriterien für Abhängigkeiten

Status: akzeptiert
Datum: 2026-12-22 (Kriterium überarbeitet am 2026-12-22 nach Rückmeldung)

## Kontext

Ziel Z4 fordert Minimalismus. Ein erster Entwurf dieses ADR übersetzte das in „so wenige
Fremdbibliotheken wie irgend möglich". Das ist zu grob: eine Bibliothek wie Room ersetzt
fehleranfälligen eigenen Code im heikelsten Bereich der App. Selbst geschriebene
Cursor-Behandlung ist kein Gewinn an Sicherheit, sondern einer an Fehlerquellen.

Das eigentliche Risiko einer Abhängigkeit ist in diesem Projekt ein anderes: dass sie dem
gemergten Manifest **Berechtigungen** hinzufügt, Telemetrie mitbringt oder Google Play
Services nachzieht — und damit genau die Zusagen bricht, die die App überprüfbar machen
sollen ([ADR-0006](0006-kein-netzwerkzugriff.md)).

## Optionen für das Kriterium

1. **Harte Obergrenze an Abhängigkeiten** — leicht zu prüfen, aber willkürlich: sie
   bestraft die nützliche Bibliothek genauso wie die riskante.
2. **ADR-Pflicht für jede Abhängigkeit** — erzeugt Reibung an der falschen Stelle und
   verleitet dazu, stattdessen schlechten eigenen Code zu schreiben.
3. **Wirkungsbezogenes Kriterium** — eine Abhängigkeit ist zulässig, solange sie den
   Berechtigungs- und Angriffsabdruck nicht vergrößert; durchgesetzt durch eine
   Build-Prüfung statt durch Disziplin.

## Entscheidung

Option 3. Die Aufnahmekriterien stehen in
[10-architektur-und-stack.md](../requirements/10-architektur-und-stack.md) als ARC-10 bis ARC-13; die
Durchsetzung erfolgt über eine Berechtigungs-Positivliste gegen das gemergte Manifest
(ARC-14) und eine Positivliste exportierter Komponenten (ARC-15).

Konkreter Stack: Kotlin, Coroutines, Jetpack Compose mit Material 3, AndroidX, Room für
Persistenz, DataStore für Einstellungen. `minSdk = 31`, damit dynamische Farbgebung ohne
Fallback-Schema nutzbar ist ([ARC-01](../requirements/10-architektur-und-stack.md)).

Kein Dependency-Injection-Framework ([ARC-17](../requirements/10-architektur-und-stack.md)) — nicht,
weil Hilt die Kriterien verletzen würde, sondern weil die App dafür zu klein ist.

## Konsequenzen

- Nützliche Bibliotheken sind willkommen; die Hürde liegt bei Wirkung, nicht bei Anzahl.
- KSP gehört zum Build (Room).
- Die Build-Prüfung ist der eigentliche Kern dieser Entscheidung: Sie macht aus einer
  Absicht eine Eigenschaft. Fällt sie weg, verliert das Kriterium seinen Wert.
- Bei jedem Versionswechsel einer Abhängigkeit ist der transitive Baum zu prüfen
  ([ARC-16](../requirements/10-architektur-und-stack.md)); neue Berechtigungen lässt die Prüfung
  ohnehin nicht durch.
- Die Domänenschicht bleibt frei von Android-Typen, damit die Kernlogik als reine
  JVM-Tests prüfbar ist ([ARC-20](../requirements/10-architektur-und-stack.md)).
