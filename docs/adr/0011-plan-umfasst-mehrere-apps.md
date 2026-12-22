# ADR-0011 — Ein Plan umfasst 1..n Apps mit geteiltem Kontingent

Status: akzeptiert
Datum: 2026-12-22

## Kontext

Wer Instagram schließt, öffnet TikTok. Ein Limit je einzelner App verschiebt das Verhalten,
statt es zu begrenzen: drei Apps mit je 5 Minuten ergeben faktisch 15 Minuten pro Stunde.

## Optionen

1. **Ein Plan = eine App** — einfachstes Datenmodell, verlagert das Problem aber nur.
2. **Nur Gruppen** — löst das Problem, zwingt aber auch bei einer einzelnen App zum Umweg
   über ein Gruppenkonzept.
3. **Ein Plan enthält 1..n Apps** — bei einer App verhält er sich wie Variante 1, bei
   mehreren teilen sie sich ein Kontingent. Kein zusätzliches Konzept, nur eine
   n:m-Beziehung.

## Entscheidung

Option 3 ([PLAN-10](../requirements/02-planmodell.md)). Eine App darf in mehreren Plänen vorkommen;
bei Überschneidung gewinnt die strengste Regel ([PLAN-40](../requirements/02-planmodell.md)).

## Konsequenzen

- Das Datenmodell braucht eine Zuordnungstabelle `plan_app`.
- Die Abrechnung muss eine Nutzungssekunde mehreren Plänen gleichzeitig anrechnen
  ([PLAN-41](../requirements/02-planmodell.md)) — ein Testfall, der leicht übersehen wird.
- Das Overlay muss entscheiden, welchen Plan es nennt, wenn mehrere sperren
  ([PLAN-42](../requirements/02-planmodell.md)).
- Das Wort „Gruppe" taucht in der UI nicht auf. Es gibt nur Pläne, die Apps enthalten —
  ein Konzept weniger im Kopf des Nutzers.
