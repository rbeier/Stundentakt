# ADR-0001 — Vertrieb über F-Droid

Status: akzeptiert
Datum: 2026-12-22

## Kontext

Der Vertriebsweg bestimmt, welche Durchsetzungsmechanismen überhaupt zulässig sind.
Google Play untersagt faktisch die Nutzung eines `AccessibilityService` für Zwecke, die
nicht der Barrierefreiheit dienen, und verlangt Datenschutzerklärung, Declared-Permissions-
Review und wiederkehrende Formalitäten.

## Optionen

1. **Google Play** — größte Reichweite, erzwingt aber `UsageStatsManager`-Polling statt
   ereignisbasierter Erkennung und bringt Richtlinienrisiko mit sich.
2. **Reines Sideload** — keine Einschränkungen, aber kein Verteilungsweg und keine
   Aktualisierungen für andere.
3. **F-Droid** — quelloffen, kein Review nach Store-Richtlinien, reproduzierbare Builds,
   Verbot proprietärer Abhängigkeiten.

## Entscheidung

F-Droid. Die App bleibt quelloffen, frei lizenziert und frei von Google Play Services.

## Konsequenzen

- Der `AccessibilityService` ist zulässig ([ADR-0002](0002-vordergrunderkennung-accessibility.md)).
- Keine Firebase, kein Crash-Reporting, keine proprietären Bibliotheken — was ohnehin dem
  Datenschutzziel entspricht ([07-datenschutz.md](../requirements/07-datenschutz.md)).
- Der Build muss reproduzierbar sein; F-Droid-Metadaten gehören ins Repository.
- Eine freie Lizenz ist Pflicht. Vorschlag GPL-3.0-or-later.
- Die Veröffentlichung dauert länger als im Play Store, und Nutzer müssen F-Droid
  installieren. Für die Zielgruppe akzeptabel.
