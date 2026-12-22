# ADR-0006 — Kein Netzwerkzugriff, im Build erzwungen

Status: akzeptiert
Datum: 2026-12-22

## Kontext

Die App sieht durch den `AccessibilityService`, welche Apps wann benutzt werden. Das ist
ein sensibles Verhaltensprofil. Die Zusage „wir senden nichts" ist für den Nutzer nicht
überprüfbar und bei jeder künftigen Codeänderung neu zu glauben.

## Optionen

1. **Zusage in der Datenschutzerklärung** — nicht überprüfbar, nicht durchgesetzt.
2. **`INTERNET` weglassen** — die App kann keine Sockets öffnen. Risiko: eine
   Abhängigkeit trägt die Berechtigung per Manifest-Merger nach, unbemerkt.
3. **Weglassen plus aktives Entfernen plus Build-Prüfung** — Durchsetzung statt Zusage.

## Entscheidung

Option 3: `INTERNET` und `ACCESS_NETWORK_STATE` werden mit `tools:node="remove"` aktiv
entfernt, und eine Gradle-Prüfung lässt den Build scheitern, wenn das gemergte Manifest
eine Netzwerkberechtigung enthält ([PRIV-10](../requirements/07-datenschutz.md),
[PRIV-11](../requirements/07-datenschutz.md)).

## Konsequenzen

- Datenabfluss über das Netz ist nicht Richtlinie, sondern Unmöglichkeit — nachprüfbar mit
  `aapt dump badging`.
- Kein Crash-Reporting, keine Telemetrie, keine Update-Prüfung in der App. Updates laufen
  über F-Droid.
- Jede künftige Funktion, die Netz bräuchte, scheitert am Build und erzwingt damit eine
  bewusste Entscheidung samt neuem ADR.
- `allowBackup="false"` gehört zwingend dazu ([PRIV-12](../requirements/07-datenschutz.md)) — sonst
  fließen die Daten über das Cloud-Backup des Systems ab, ganz ohne Netzwerkberechtigung
  der App.
