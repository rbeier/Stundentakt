# ADR-0014 — Reibung: ausschließlich feste Wartezeit von 60 Sekunden

Status: akzeptiert
Datum: 2026-12-24
Ersetzt: [ADR-0005](0005-reibung-wartezeit-oder-begruendung.md)

## Kontext

In der praktischen Nutzung haben sich zwei Teile des bisherigen Reibungstors aus
[ADR-0005](0005-reibung-wartezeit-oder-begruendung.md) als nicht sinnvoll herausgestellt:

1. Die optionale Eingabe eines Begründungstexts machte den Ablauf unnötig komplex und wurde
   im Alltag nicht mehr gewünscht.
2. Eine einstellbare Wartezeit fügte zusätzliche Konfigurationsoberfläche und Sonderregeln
   („Erhöhen ohne Tor, Verringern mit Tor“) hinzu, ohne einen klaren Mehrwert zu bieten.

## Entscheidung

- Der Weg „Begründen“ wird vollständig entfernt. Das Reibungstor nutzt ausschließlich die
  Wartezeit; der Countdown startet direkt beim Öffnen des Vollbild-Reibungstors.
- Die Wartezeit ist fest auf **60 Sekunden** gesetzt und nicht einstellbar.
- Unverändert bleiben:
  - Reibung gilt bei jeder Änderung an einem bestehenden Plan sowie beim Ändern der Dauer
    des Freigabefensters ([FRI-01](../requirements/05-reibung.md), [FRI-04](../requirements/05-reibung.md)).
  - Der Countdown läuft nur im Vordergrund bei eingeschaltetem Bildschirm und wird bei
    Verlassen auf die vollen 60 s zurückgesetzt ([FRI-11](../requirements/05-reibung.md), [FRI-12](../requirements/05-reibung.md)).
  - Das Freigabefenster (Standard 5 min, einstellbar 1–15 min) gilt je Plan und endet
    vorzeitig bei Hintergrund oder Bildschirm aus ([FRI-30](../requirements/05-reibung.md) bis [FRI-34](../requirements/05-reibung.md)).

## Konsequenzen

- `FrictionScreen` zeigt keine Auswahl zwischen zwei Wegen mehr, sondern direkt die
  geplante Änderung, den 60-Sekunden-Countdown, den Fortschrittsbalken, die
  Bestätigungs-Schaltfläche und „Abbrechen“.
- `Settings` enthält nur noch `unlockWindowSeconds` und `warningsEnabled`.
  Bestehende DataStore-Schlüssel für die entfernten Werte (`frictionWaitSeconds`,
  `minJustificationChars`) werden beim Lesen ignoriert.
- `JustificationRules`, `PasteGuard` sowie die zugehörigen Einstellungen, Strings und
  Tests entfallen.
- Es werden weiterhin weder Reibungsdurchläufe noch Abbrüche gespeichert oder gezählt
  ([PRIV-23](../requirements/07-datenschutz.md)).
