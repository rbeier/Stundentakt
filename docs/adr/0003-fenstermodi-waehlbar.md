# ADR-0003 — Feste und gleitende Fenster, pro Plan wählbar

Status: akzeptiert
Datum: 2026-12-22

## Kontext

„Jede Stunde 5 Minuten" lässt sich auf zwei grundverschiedene Arten abrechnen. Beide haben
einen echten Nachteil, und welcher schwerer wiegt, hängt vom Nutzungsmuster ab.

## Optionen

1. **Feste Fenster an der Uhr** — vorhersehbar („ab 11:00 wieder"), leicht zu erklären,
   billig zu speichern. Nachteil: an der Fenstergrenze lassen sich zwei Kontingente
   aneinanderhängen.
2. **Gleitendes Fenster** — kein Aneinanderhängen möglich, strenger. Nachteil: schwer
   vorherzusagen, erfordert das Speichern einzelner Nutzungssegmente, und die Antwort auf
   „wann darf ich wieder?" ist unscharf.
3. **Feste Fenster plus erzwungene Mindestpause** — Kompromiss, aber ein drittes Konzept
   im Datenmodell und in der UI.

## Entscheidung

Optionen 1 und 2 werden beide umgesetzt und pro Plan gewählt. Option 3 entfällt, weil sie
sich zu großen Teilen durch ein gleitendes Fenster nachbilden lässt und ein weiteres
Konzept dem Minimalismus widerspricht.

## Konsequenzen

- Die Abrechnungslogik braucht zwei Implementierungen hinter einer gemeinsamen
  Schnittstelle; die Testmatrix verdoppelt sich für diesen Bereich.
- Für gleitende Fenster müssen Nutzungssegmente persistiert werden, was die
  Aufbewahrungsfrage aufwirft ([ADR-0007](0007-persistenz-und-aufbewahrung.md)) und
  gleitende Fenster auf 24 h begrenzt ([PLAN-25](../requirements/02-planmodell.md)).
- Die UI muss den Unterschied in je einem Satz erklären ([UI-21](../requirements/09-ui.md)), sonst ist
  die Wahl eine Zumutung.
- Das Aneinanderhängen an Fenstergrenzen bleibt im festen Modus bestehen und wird als
  Eigenschaft dokumentiert, nicht als Fehler behandelt.
