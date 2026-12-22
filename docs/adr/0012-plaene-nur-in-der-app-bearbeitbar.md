# ADR-0012 — Pläne sind nur in der App bearbeitbar

Status: akzeptiert
Datum: 2026-12-22

## Kontext

Je mehr Oberflächen eine Einstellung ändern können, desto mehr Wege gibt es, die Reibung
zu umgehen. Naheliegende Bequemlichkeiten — eine Schnelleinstellungen-Kachel zum
Pausieren, eine Benachrichtigungsaktion „15 Minuten mehr", ein Knopf direkt im
Blockier-Overlay — sind genau an den Stellen platziert, an denen der Impuls am stärksten
ist. Sie wären damit die wirksamste Selbstsabotage, die sich in diese App einbauen ließe.

## Optionen

1. **Schnellaktionen anbieten** (Kachel, Widget, Benachrichtigungsaktion, Overlay-Knopf) —
   bequem, hebelt aber den Zweck der App aus.
2. **Schnellaktionen mit eigener Reibung** — technisch möglich, aber ein zweiter
   Reibungspfad außerhalb der App, der separat gepflegt und abgesichert werden müsste.
3. **Genau ein Ort für Änderungen: der Editor in der App.**

## Entscheidung

Option 3 ([PLAN-06](../requirements/02-planmodell.md), [FRI-07](../requirements/05-reibung.md)). Das Blockier-Overlay
ändert nie selbst etwas. Erlaubt ist dort höchstens **eine** zusätzliche Schaltfläche, die
die App öffnet, in den Editor des auslösenden Plans springt und dort sofort das Reibungstor
startet ([ENF-14](../requirements/04-durchsetzung.md)). Sie verkürzt den Weg, nicht die Hürde.

## Konsequenzen

- Keine Schnelleinstellungen-Kachel, kein Widget, keine Benachrichtigungsaktion, kein von
  außen aufrufbarer Intent, der Zustand verändert.
- Die Zahl exportierter Komponenten bleibt minimal — was gleichzeitig ein
  Datenschutz- und Angriffsflächen-Gewinn ist ([PRIV-16](../requirements/07-datenschutz.md)) und sich
  im Build maschinell prüfen lässt ([ARC-15](../requirements/10-architektur-und-stack.md)).
- Der Einsprung aus dem Overlay ist mit KANN markiert: er ist Komfort, kein Fundament. Wenn
  sich im Gebrauch zeigt, dass er zu leicht zum Reflex wird, lässt er sich ersatzlos
  streichen, ohne dass etwas anderes nachgezogen werden muss.
