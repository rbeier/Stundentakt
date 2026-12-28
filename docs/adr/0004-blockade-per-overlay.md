# ADR-0004 — Blockade als Vollbild-Overlay

Status: akzeptiert (ergänzt durch [ADR-0015](0015-minimieren-beim-blockieren.md))
Datum: 2026-12-22

## Kontext

Bei erschöpftem Kontingent muss die App unbenutzbar werden. Android bietet keine
Schnittstelle, eine Fremd-App direkt zu sperren.

## Optionen

1. **Stiller Wechsel zum Startbildschirm** — keine Overlay-Berechtigung nötig. Wirkt aber
   wie ein Absturz, erklärt nichts, und wiederholtes Öffnen erzeugt eine unangenehme
   Schleife aus Herauswerfen.
2. **Eigene Vollbild-Activity** — ebenfalls ohne Overlay-Berechtigung. Erscheint jedoch im
   Aufgabenwechsler, lässt sich wegwischen, und der Start einer Activity aus dem
   Hintergrund ist seit Android 10 stark eingeschränkt — also unzuverlässig.
3. **Overlay (`TYPE_APPLICATION_OVERLAY`)** — zuverlässig sichtbar, erklärbar, kein
   Eintrag im Aufgabenwechsler. Kostet die Berechtigung `SYSTEM_ALERT_WINDOW`.

## Entscheidung

Option 3. Option 1 bleibt als Rückfallebene, falls die Overlay-Berechtigung fehlt
([ENF-18](../requirements/04-durchsetzung.md)).

## Konsequenzen

- Eine weitere kritische Berechtigung, die erklärt werden muss.
- Das Overlay darf Notrufe, eingehende Anrufe und die Statusleiste nicht behindern — das
  ist explizite Anforderung ([ENF-17](../requirements/04-durchsetzung.md)) und ein Testfall.
- Bewusst **kein** „noch 5 Minuten"-Knopf im Overlay ([ENF-13](../requirements/04-durchsetzung.md)).
  Ein solcher Knopf wäre die bequemste Umgehung der gesamten App; wer verlängern will,
  durchläuft die Reibung ([ADR-0005](0005-reibung-wartezeit-oder-begruendung.md)).
- Das Overlay ändert grundsätzlich keine Pläne. Erlaubt ist höchstens eine Schaltfläche,
  die in den Editor der App springt und dort das Reibungstor startet
  ([ADR-0012](0012-plaene-nur-in-der-app-bearbeitbar.md)).
