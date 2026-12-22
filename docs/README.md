# Stundentakt — Requirements

Android-App, die die Nutzung ausgewählter Apps **stundenbasiert** begrenzt — dort, wo
Androids eingebautes Digital Wellbeing nur Tageslimits kennt.

Dieser Ordner enthält die Anforderungen **vor** der Implementierung. Er beschreibt *was*
gebaut wird und *warum* so entschieden wurde, nicht *wie* es codiert wird.

## Lesereihenfolge

| Datei | Inhalt |
|---|---|
| [00-vision-und-scope.md](requirements/00-vision-und-scope.md) | Problem, Ziele, Nicht-Ziele, Erfolgskriterien |
| [01-glossar.md](requirements/01-glossar.md) | Begriffe (Plan, Fenster, Kontingent, Reibung …) |
| [02-planmodell.md](requirements/02-planmodell.md) | Datenmodell der Zeitpläne, Konfliktauflösung |
| [03-messung-und-abrechnung.md](requirements/03-messung-und-abrechnung.md) | Was zählt als Nutzung, feste vs. gleitende Fenster |
| [04-durchsetzung.md](requirements/04-durchsetzung.md) | Vordergrund-Erkennung, Blockier-Overlay, Vorwarnung |
| [05-reibung.md](requirements/05-reibung.md) | 90-Sekunden-Sperre bzw. Begründungstext |
| [06-berechtigungen-und-onboarding.md](requirements/06-berechtigungen-und-onboarding.md) | Benötigte Privilegien und ihre Einrichtung |
| [07-datenschutz.md](requirements/07-datenschutz.md) | Kein Internet, Datenhaltung, Aufbewahrung |
| [08-robustheit.md](requirements/08-robustheit.md) | Neustart, Zeitmanipulation, bekannte Lücken |
| [09-ui.md](requirements/09-ui.md) | Screens, Material You, Interaktionsdetails |
| [10-architektur-und-stack.md](requirements/10-architektur-und-stack.md) | Module, Technologien, Abhängigkeiten, Testumfang |
| [adr/](adr/README.md) | Entscheidungen mit Begründung und verworfenen Alternativen |
| [plans/](plans/README.md) | Implementierungspläne als einzeln vergebbare Arbeitspakete |

## Konventionen

**Requirement-IDs.** Jede Anforderung trägt eine stabile ID der Form `BEREICH-nn`
(z. B. `PLAN-03`, `ENF-07`). IDs werden nie neu vergeben; entfällt eine Anforderung,
bleibt die ID als „entfallen" stehen. Commits und Issues referenzieren diese IDs.

**Verbindlichkeit** nach RFC 2119:

- **MUSS** — zwingend, ohne das ist die App unvollständig oder unsicher.
- **SOLL** — stark empfohlen; Abweichung braucht eine Notiz im zugehörigen ADR.
- **KANN** — optional, bewusst dem Umsetzungszeitpunkt überlassen.

**Entscheidungen** stehen nicht in den Feature-Dokumenten, sondern in `adr/`. Feature-Dokumente
verlinken sie. Wer wissen will *warum etwas so ist*, liest den ADR; wer wissen will
*was gebaut wird*, liest das Feature-Dokument.

## Status

Entwurf, Stand 2026-12-22. Anforderungen und Entscheidungen stehen, die Umsetzung ist in
zehn Arbeitspakete geschnitten ([plans/](plans/README.md)) und noch nicht begonnen.
