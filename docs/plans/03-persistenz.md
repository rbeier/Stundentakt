# Plan 03 — Persistenz: Room, DataStore, Aufbewahrung

## Ziel

Pläne, Verbrauch und Einstellungen dauerhaft speichern — und die 24-Stunden-Löschung so
umsetzen, dass sie zuverlässig greift, ohne dass ein Hintergrunddienst mitläuft.

## Abgrenzung

Keine Fachlogik: dieser Plan rechnet nichts aus, er lädt und speichert. Keine Oberfläche.
Die Entscheidung, *wann* ein Segment entsteht, trifft Plan 04.

## Voraussetzungen

Plan 01, Plan 02 (Modelle).

## Abgedeckte Anforderungen

[ARC-30](../requirements/10-architektur-und-stack.md) bis [ARC-33](../requirements/10-architektur-und-stack.md),
[ARC-51](../requirements/10-architektur-und-stack.md), [ARC-55](../requirements/10-architektur-und-stack.md),
[PRIV-20](../requirements/07-datenschutz.md), [PRIV-21](../requirements/07-datenschutz.md),
[PRIV-24](../requirements/07-datenschutz.md), [PRIV-30](../requirements/07-datenschutz.md),
[PRIV-31](../requirements/07-datenschutz.md),
[PLAN-01](../requirements/02-planmodell.md), [PLAN-02](../requirements/02-planmodell.md),
[PLAN-11](../requirements/02-planmodell.md), [PLAN-14](../requirements/02-planmodell.md),
[MEAS-32](../requirements/03-messung-und-abrechnung.md).

## Zu erstellende Artefakte

- Room-Datenbank mit `plan`, `plan_app`, `active_period`, `window_state`, `usage_segment`.
  Schemaexport ins Repository eingeschaltet.
- `usage_segment` speichert **`planId`, nie einen Paketnamen** ([PRIV-20](../requirements/07-datenschutz.md)).
- DAOs und die Repository-Implementierungen aus dem Schnittstellenvertrag.
- Abbildung zwischen Room-Entitäten und Domänenmodellen in einer eigenen Schicht — die
  Domäne kennt Room nicht.
- `RetentionCleaner`: löscht Segmente älter als 24 h, angestoßen bei App-Start, bei
  `BOOT_COMPLETED` und stündlich während des Betriebs.
- DataStore für `Settings`.
- „Alle Daten löschen": Datenbank und Einstellungen in einem Schritt zurücksetzen.
- Migration von Schemaversion 1 an, `fallbackToDestructiveMigration` im Release verboten.

## Schnittstellen

Exakt der Vertrag „Persistenz" aus [README.md](README.md).

## Tests

Instrumentierte Tests gegen echtes SQLite:

- Plan mit mehreren Apps und mehreren Geltungszeiten speichern und unverändert zurücklesen.
- Plan löschen: zugehörige `plan_app`, `active_period` und Segmente verschwinden mit.
- `segmentsBetween` liefert auch Segmente, die das Intervall nur **schneiden**, nicht nur
  vollständig enthaltene — klassischer Randfehler.
- `pruneOlderThan`: Segment mit 23 h 59 min bleibt, mit 24 h 01 min verschwindet.
- `consumedTodaySeconds` rechnet an der Tagesgrenze der Ortszeit, nicht in UTC.
- Migrationstest von Version 1 auf die aktuelle Version mit echten Daten.
- `observePlans` liefert nach einem `upsert` einen neuen Wert (mit Turbine geprüft).
- DataStore: Standardwerte, Aktualisierung, Beobachtung.
- „Alle Daten löschen" hinterlässt eine leere, benutzbare Datenbank.
- Nach Speichern und Wiederauslesen taucht an keiner Stelle ein Paketname in
  `usage_segment` auf.
- Es existiert keine Abfrage, die Verbrauch über mehr als den heutigen Tag liefert
  ([PRIV-31](../requirements/07-datenschutz.md)) — als Durchsicht der DAO-Oberfläche im Review zu
  bestätigen und hier zu vermerken.

## Erfolgskriterien

- [ ] Alle DAOs haben instrumentierte Tests.
- [ ] Es existiert ein Migrationstest, und das Schemaverzeichnis ist eingecheckt.
- [ ] Die 24-Stunden-Löschung ist an allen drei Auslösern verdrahtet und getestet.
- [ ] Datenbankzugriffe sind durchgehend `suspend` oder `Flow`, keine Hauptthread-Zugriffe.
- [ ] Kein Paketname in der Verbrauchshistorie.

## Offene Punkte

- Konkretes Tabellenlayout und Indizes, solange die Repository-Verträge stimmen.
- Ob `window_state` als eigene Tabelle nötig ist oder sich aus Segmenten ableiten lässt —
  der ausführende Agent entscheidet und begründet es hier.
