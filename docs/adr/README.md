# Entscheidungen (ADRs)

Jede Entscheidung, die nicht offensichtlich aus den Anforderungen folgt, steht hier als
eigener kurzer Eintrag: Kontext, betrachtete Optionen, Entscheidung, Konsequenzen.

Zweck ist, später nachvollziehen zu können, *warum* etwas so ist — besonders bei
Entscheidungen, die im Nachhinein willkürlich wirken.

| Nr. | Entscheidung | Status |
|---|---|---|
| [0001](0001-vertrieb-ueber-f-droid.md) | Vertrieb über F-Droid, FOSS-only | akzeptiert |
| [0002](0002-vordergrunderkennung-accessibility.md) | Vordergrund-Erkennung per AccessibilityService | akzeptiert |
| [0003](0003-fenstermodi-waehlbar.md) | Feste **und** gleitende Fenster, pro Plan wählbar | akzeptiert |
| [0004](0004-blockade-per-overlay.md) | Blockade als Vollbild-Overlay | akzeptiert |
| [0005](0005-reibung-wartezeit-oder-begruendung.md) | Reibung: 90 s warten oder 120 Zeichen begründen | ersetzt durch ADR-0014 |
| [0006](0006-kein-netzwerkzugriff.md) | Kein Netzwerkzugriff, erzwungen im Build | akzeptiert |
| [0007](0007-persistenz-und-aufbewahrung.md) | Room, Aufbewahrung maximal 24 Stunden | akzeptiert |
| [0008](0008-monotone-zeitbasis.md) | Monotone Uhr als Basis jeder Dauermessung | akzeptiert |
| [0009](0009-technologie-stack.md) | Technologie-Stack und Kriterien für Abhängigkeiten | akzeptiert |
| [0010](0010-kein-deinstallationsschutz.md) | Kein Deinstallationsschutz, kein Device Admin | akzeptiert |
| [0011](0011-plan-umfasst-mehrere-apps.md) | Ein Plan umfasst 1..n Apps mit geteiltem Kontingent | akzeptiert |
| [0012](0012-plaene-nur-in-der-app-bearbeitbar.md) | Pläne sind nur in der App bearbeitbar | akzeptiert |
| [0013](0013-teststrategie.md) | Testpyramide nach Android-Standard, Tests sind Teil der Definition of Done | akzeptiert |
| [0014](0014-reibung-feste-wartezeit.md) | Reibung: ausschließlich feste Wartezeit von 90 Sekunden | akzeptiert |
| [0015](0015-minimieren-beim-blockieren.md) | Blockierte App beim Anzeigen des Overlays minimieren | akzeptiert |

## Vorlage

```markdown
# ADR-nnnn — Titel

Status: vorgeschlagen | akzeptiert | ersetzt durch ADR-mmmm
Datum: JJJJ-MM-TT

## Kontext
## Optionen
## Entscheidung
## Konsequenzen
```
