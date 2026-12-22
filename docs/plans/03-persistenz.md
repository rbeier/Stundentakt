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

- [x] Alle DAOs haben instrumentierte Tests. (`PlanDao` über `PlanRepositoryTest`,
  `UsageSegmentDao` über `UsageRepositoryTest`; Managed Device `pixel8api37`: 36 Tests grün,
  davon 34 neu.)
- [x] Es existiert ein Migrationstest, und das Schemaverzeichnis ist eingecheckt
  (`app/schemas/`). *Einschränkung:* es gibt erst Version 1, also keine echte Migration; der
  Test prüft Schema 1 samt echten Daten gegen den echten Builder und läuft ohne Änderung
  über alle künftigen Migrationen.
- [ ] Die 24-Stunden-Löschung ist an allen drei Auslösern verdrahtet und getestet.
  *Offen:* App-Start und stündlich sind verdrahtet (`StundentaktApp`) und getestet (virtuelle
  Zeit). Der Boot-Auslöser ist `RetentionCleaner.run()`, aufzurufen vom `BootReceiver`, den
  Plan 05 anlegt (Plan 05, Artefaktliste) - der Receiver ist eine neue exportierte Komponente
  und darf hier nicht entstehen.
- [x] Datenbankzugriffe sind durchgehend `suspend` oder `Flow`, keine Hauptthread-Zugriffe.
  (DAO-Durchsicht; `allowMainThreadQueries` wird nicht verwendet; das blockierende
  `clearAllTables()` läuft auf `Dispatchers.IO`.)
- [x] Kein Paketname in der Verbrauchshistorie. (Test liest `usage_segment` roh aus;
  Spalten: `id`, `planId`, vier Zeitstempel, `bootId`.)

## Offene Punkte

- Konkretes Tabellenlayout und Indizes, solange die Repository-Verträge stimmen.
- Ob `window_state` als eigene Tabelle nötig ist oder sich aus Segmenten ableiten lässt —
  der ausführende Agent entscheidet und begründet es hier.

### Entscheidungen (Umsetzung)

- **Tabellenlayout (Schemaversion 1):** `plan(id, name, enabled, windowMode, windowLengthSeconds,
  quotaSeconds)`; `plan_app(planId, packageName)` mit Primärschlüssel beider Spalten;
  `active_period(id, planId, position, daysMask, startMinuteOfDay, endMinuteOfDay)`, wobei
  `position` die Listenreihenfolge und `daysMask` die Wochentage als Bits (Montag = Bit 0)
  speichert; `usage_segment(id, planId, startWallMillis, endWallMillis, startMonotonicMillis,
  endMonotonicMillis, bootId)`. Alle Kindtabellen hängen per Fremdschlüssel mit
  `ON DELETE CASCADE` am Plan - so verschwinden Apps, Geltungszeiten und Segmente beim Löschen
  mit. Indizes: `active_period(planId)`, `usage_segment(planId, startWallMillis)` und
  `usage_segment(endWallMillis)` (Aufbewahrungslöschung). `windowMode` liegt als Text
  (`FIXED`/`SLIDING`), nicht als Ordinalzahl.
- **`window_state` ist keine eigene Tabelle.** Der Fensterstand lässt sich vollständig aus den
  Segmenten und dem Plan berechnen (Plan 02 tut genau das; PRIV-30 verlangt nur Verbrauch
  des aktuellen Fensters, also etwas Abgeleitetes). Eine zusätzliche Tabelle wäre eine zweite
  Wahrheit, die mit den Segmenten auseinanderlaufen könnte, und sie wäre zusätzlicher
  Verhaltensdatenbestand. **Abweichung von ARC-30** (nennt `window_state` als Tabelle) - siehe
  Rückmeldung; Nachrüsten ist eine normale Migration.
- **Neue Pläne:** `upsert(plan)` mit `PlanId(0)` legt an und liefert die vergebene ID, jede
  andere ID aktualisiert. Update ersetzt Apps und Geltungszeiten, **Segmente bleiben**
  (`@Upsert` statt `REPLACE`, sonst würde die Kaskade die Segmente löschen).
- **PLAN-01:** `upsert` wirft `IllegalArgumentException` bei einem Plan ohne App. Mehr
  validiert das Repository nicht (Fachlogik gehört dem `PlanValidator`).
- **`segmentsBetween`:** halboffenes Intervall `[from, to)`; ein Segment zählt, wenn es das
  Intervall schneidet, bloßes Berühren genügt nicht. "Ende" ist das spätere von gespeichertem
  Wanduhr-Ende und `start + monotone Dauer` (so rechnet die Domäne in Plan 02); ein Wanduhrsprung
  mitten im Segment lässt es nicht aus dem Blick geraten.
- **`pruneOlderThan(t)`:** löscht Segmente, deren (wirksames) Ende **vor** `t` liegt; liefert die
  Anzahl. Der `RetentionCleaner` übergibt `jetzt - 24 h`.
- **`consumedTodaySeconds`:** Tag = Ortsmitternacht bis nächste Ortsmitternacht in der Zone der
  `Clock` (23-/25-h-Tage stimmen). Ein Segment über Mitternacht zählt nur mit seinem heutigen
  Anteil; Dauer = monotones Delta, platziert ab `startWallMillis`; Summe in Millisekunden, dann
  aufgerundet.
- **`append` für gelöschten Plan:** wird still verworfen (die Engine kann mit dem Löschen
  wettlaufen; ein Fremdschlüsselfehler darf sie nicht abstürzen lassen).
- **`RetentionCleaner`:** `run()` löscht einmal; `runPeriodically()` löscht sofort und dann alle
  60 Minuten (`delay`, in Tests virtuelle Zeit), ein Fehlschlag beendet die Schleife nicht.
  `StundentaktApp.onCreate` startet sie im Anwendungs-Scope. Kein WorkManager, kein
  Hintergrunddienst (ADR-0007).
- **DataStore:** Preferences-DataStore mit vier Schlüsseln; fehlende Schlüssel liefern die
  Standardwerte aus `Settings`. `update` liest, transformiert und schreibt atomar in einer
  `edit`-Transaktion.
- **"Alle Daten löschen":** `DataWiper.wipeAll()` (`clearAllTables()` plus `Preferences.clear()`).
  Es ist eine eigene Klasse und nicht Teil von `SettingsRepository`, weil der Vertrag
  unverändert bleibt. Die Oberfläche (Plan 09) ruft sie ohne Reibung auf; laufende
  Engine-Zustände im Speicher muss Plan 04/05 danach neu laden (`PlansChanged`).
- **Versionen (feste, im Versionskatalog):** Room 2.8.5 (Laufzeit + KSP-Compiler + Room-Gradle-
  Plugin für den Schema-Export nach `app/schemas`), DataStore-Preferences 1.2.1,
  `kotlinx-coroutines-android` 1.11.0. Nur im Debug-Build zusätzlich
  `kotlinx-serialization-core` 1.8.1: `room-testing` (MigrationTestHelper) bricht sonst mit
  `AbstractMethodError` gegen die von AndroidX gezogene 1.7.3.
- **Manifest nach Hinzufügen der Bibliotheken:** keine neue Berechtigung, keine neue exportierte
  Komponente; `checkManifestPermissions` und `checkExportedComponents` sind grün. Neu im
  gemergten Release-Manifest ist nur `androidx.room.MultiInstanceInvalidationService`
  (`exported="false"`); die Positivliste betrifft nur Berechtigungen und exportierte Komponenten,
  daher kein Eingriff nötig. Ein `tools:node="remove"` war nicht erforderlich.
- **`fallbackToDestructiveMigration`:** wird nirgends aufgerufen; `NoDestructiveMigrationTest`
  (JVM, Teil von `check`) sucht im Produktivcode danach.
- **DAO-Durchsicht zu PRIV-31 (hier vermerkt, im Review zu bestätigen):** `UsageSegmentDao`
  kennt nur `between(planId, from, to)`, `insert`, `insertIfPlanExists`, `planExists` und
  `deleteOlderThan`. Es gibt keine plan-übergreifende oder aggregierende Abfrage. Der Vertrag
  `segmentsBetween` nimmt ein beliebiges Intervall; mehr als etwa 24 h liefert er nur, solange
  noch Segmente da sind - die Aufbewahrung begrenzt das, nicht die Signatur.
- **Tests:** instrumentiert (`app/src/androidTest/.../data`): Pläne, Verbrauch, Einstellungen/
  Löschen, Migration; JVM: `PlanMappingTest`, `RetentionCleanerTest`, `NoDestructiveMigrationTest`.
  Die Testuhr der Geräteschicht (`TestClock`) ist eine kleine Kopie von `FakeClock`, weil
  `src/test` und `src/androidTest` keine Quellen teilen.

### Rückmeldung (nicht entschieden)

- **ARC-30 vs. Plan 03 (offener Punkt):** ARC-30 ist ein MUSS mit Tabelle `window_state`; der
  Plan überlässt die Entscheidung dem Ausführenden. Hier ohne Tabelle umgesetzt (s. o.); falls
  ARC-30 wörtlich gemeint ist, bitte Anforderung anpassen oder Tabelle beauftragen.
- **Boot-Auslöser:** Plan 03 verlangt "angestoßen bei `BOOT_COMPLETED`", der Receiver gehört aber
  zu Plan 05 (neue exportierte Komponente, Positivliste). Plan 05 muss `RetentionCleaner.run()`
  aufrufen. Faktisch läuft die Löschung ohnehin schon beim Prozessstart, den der Receiver
  auslöst.
- **Wanduhr zurückgestellt:** Segmente mit Wanduhr-Zeitstempeln in der Zukunft überleben die
  24-h-Grenze entsprechend länger (PRIV-21 gilt nach Wanduhr). Ob die monotone Achse innerhalb
  eines Boot-Zyklus zusätzlich löschen soll, ist unentschieden.
- **Migrationstest:** "Version 1 auf die aktuelle Version" ist bei Version 1 leer; der erste echte
  Test entsteht mit der ersten Schemaänderung.
- **Zeitzonenwechsel/`window_state`:** Die in Plan 02 gemeldete Grenze (nicht ganzstündiger
  Zonenwechsel) bleibt bestehen; eine Tabelle `window_state` allein löst sie nicht ohne
  Vertragsänderung.
