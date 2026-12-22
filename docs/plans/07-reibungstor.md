# Plan 07 — Reibungstor

## Ziel

Der Mechanismus, der die App überhaupt wirksam macht: 90 Sekunden warten oder 120 Zeichen
begründen, bevor sich an einem bestehenden Plan etwas ändert.

## Abgrenzung

Kein Plan-Editor (Plan 08) und keine Einstellungsoberfläche (Plan 09) — dieser Plan
liefert das Tor und seinen Bildschirm, die anderen rufen es auf.

## Voraussetzungen

Plan 01, Plan 03 (Einstellungen).

## Abgedeckte Anforderungen

Das gesamte [05-reibung.md](../requirements/05-reibung.md),
[UI-40](../requirements/09-ui.md) bis [UI-45](../requirements/09-ui.md),
[PLAN-04](../requirements/02-planmodell.md), [PLAN-06](../requirements/02-planmodell.md),
[PRIV-22](../requirements/07-datenschutz.md), [PRIV-23](../requirements/07-datenschutz.md),
[ARC-52](../requirements/10-architektur-und-stack.md).

## Zu erstellende Artefakte

- `FrictionGate` nach dem Schnittstellenvertrag, mit Freigabefenster je Plan, Ablauf nach
  Zeit und sofortigem Verfall bei Hintergrund oder Bildschirm aus.
- Vollbild-Bildschirm (kein Dialog) mit der geplanten Änderung im Klartext und zwei
  gleichwertig dargestellten Wegen.
- Weg Warten: Countdown, der nur im Vordergrund bei eingeschaltetem Bildschirm läuft und
  bei Verlassen **zurückgesetzt** wird; `keepScreenOn`.
- Weg Begründen: Textfeld mit Zeichenzähler, Einfügen aus der Zwischenablage deaktiviert,
  Autovervollständigung und Vorschläge aus, Freigabe ab Mindestlänge **und** 15 Wörtern.
- Der eingegebene Text wird nirgends gespeichert und nirgends gezählt.
- Abbrechen jederzeit möglich, ohne den Planentwurf zu verlieren
  ([FRI-34](../requirements/05-reibung.md)).
- Einsprungpunkt für das Overlay: direkt in den Editor eines bestimmten Plans mit sofort
  laufendem Tor ([FRI-07](../requirements/05-reibung.md)).

## Schnittstellen

Der `FrictionGate`-Vertrag aus [README.md](README.md). Plan 08 und 09 rufen ihn auf,
bevor sie schreiben — und zwar im ViewModel, nicht in der Oberfläche, damit die Prüfung
nicht umgehbar ist.

## Tests

Compose-UI-Tests und Robolectric:

- Tor erscheint beim Speichern eines bestehenden Plans, nicht beim Anlegen eines neuen.
- Countdown bei 90 s Standardwert; nach Wechsel in den Hintergrund und zurück steht er
  wieder bei 90 s, nicht bei einem Zwischenwert.
- Bildschirm aus während des Countdowns → Rücksetzung.
- 119 Zeichen: Bestätigung gesperrt. 120 Zeichen mit 15 Wörtern: frei.
  120 Zeichen mit 3 Wörtern: gesperrt.
- Einfügen aus der Zwischenablage ist nicht möglich.
- Nach bestandener Reibung sind zwei aufeinanderfolgende Änderungen am selben Plan ohne
  erneutes Tor möglich.
- Freigabefenster gilt **nicht** für einen anderen Plan.
- App in den Hintergrund → Freigabefenster sofort beendet.
- Abbrechen: der Planentwurf im Editor ist unverändert erhalten.
- Verschärfen der Wartezeit ohne Tor möglich, Verringern nur mit Tor.
- Nach Durchlaufen der Reibung enthält weder Datenbank noch DataStore noch
  SharedPreferences den eingegebenen Text — als expliziter Test, nicht als Annahme.

## Erfolgskriterien

- [x] Alle Schreibpfade auf bestehende Pläne laufen nachweislich durch `FrictionGate`.
      (`GatedPlanRepository` und `GatedSettingsRepository` in `AppContainer` verdrahtet;
      `GatedRepositoriesTest`, `FrictionCoordinatorTest`, `FrictionHostTest`.)
- [x] Der Begründungstext ist nach dem Vorgang nirgends auffindbar.
      (Nur in `remember`, nie `rememberSaveable`/ViewModel/Log; nachweislich geprüft in
      `JustificationNotPersistedTest` über alle Room-Tabellen inkl. `-wal`/`-shm`,
      DataStore-Schlüssel & -Bytes, `shared_prefs/`, `filesDir/` und `cacheDir/`.)
- [x] Der Countdown lässt sich nicht durch App-Wechsel absitzen.
      (`FrictionSession` setzt bei Hintergrund und Bildschirm aus auf die volle Wartezeit
      zurück; `FrictionSessionTest` und `FrictionScreenTest`.)
- [x] Die beiden Wege sind in der Oberfläche gleichwertig dargestellt, keiner ist
      hervorgehoben.
      (`WayButton` in `FrictionScreen` mit identischer Breite, Höhe und Farbrolle;
      geprüft in `FrictionScreenTest` inkl. 200 %-Schriftgröße.)

## Offene Punkte

- Wie „15 Wörter" genau gezählt werden.
- Ob das Freigabefenster über eine Uhrzeit oder einen Countdown im Zustand gehalten wird.

### Entscheidungen (Umsetzung)

- **Wortzählung (`JustificationRules`).** Wörter = durch beliebigen Leerraum (`\s+`)
  getrennte, nicht leere Abschnitte ohne inhaltliche Bewertung (FRI-23). Zeichen =
  Unicode-Codepoints nach `trim()`.
- **Freigabefenster (`TimedFrictionGate`).** Gespeichert als monotoner Ablaufzeitpunkt
  (`clock.monotonicMillis() + unlockWindowSeconds * 1000L`) ausschließlich im Speicher —
  robust gegen Wanduhr-Manipulation (ADR-0008). `GateRevocation` (eingehängt in
  `StundentaktApp.onCreate()`) ruft `revokeAll()` bei `startedActivities == 0`
  (ohne `isChangingConfigurations`) sowie bei `ACTION_SCREEN_OFF` auf (FRI-32).
- **Einstellungs-Richtlinie (`SettingsChangePolicy`).** Wörtliche Lesart von FRI-04/FRI-05:
  frei sind nur das Erhöhen von `frictionWaitSeconds` und Felder außerhalb der Reibung
  (`warningsEnabled`); Verringern von `frictionWaitSeconds` sowie jede Änderung an
  `minJustificationChars` oder `unlockWindowSeconds` laufen durch `FrictionGate` mit
  `planId == null`.
- **Einfüge- und Vorschlagssperre (`FrictionScreen`, `PasteGuard`).** Mehrstufig ohne
  Zwischenablagezugriff (`PRIV-17`): `NoMenuTextToolbar` blendet das Textmenü aus,
  `isPasteShortcut` blockiert `Strg/Meta+V` und `Umschalt+Einfg`,
  `NoSuggestionsInterceptor` setzt `TYPE_TEXT_FLAG_NO_SUGGESTIONS` und
  `IME_FLAG_NO_PERSONALIZED_LEARNING`, `PasteGuard` verwirft einzelne Änderungen über
  30 Zeichen.
- **Koordination und Overlay-Einsprung (`FrictionCoordinator`, `EditPlanEntry`).**
  `guarded(request, block)` wiederholt Schreibzugriffe gegen die gesperrten Repositories
  nach bestandener Reibung; `ensureUnlocked(request, gate)` unterstützt den direkten
  Einsprung aus dem Blockier-Overlay (FRI-07, Plan 08). Der Schnittstellenvertrag
  `FrictionGate` aus `docs/plans/README.md` bleibt unverändert.
- **Zweisprachigkeit (UI-05, Lint).** Ressourcen in `res/values/` (`tools:locale="de"`)
  und `res/values-en/` ergänzt (`strings.xml`, `strings_overlay.xml`,
  `friction_strings.xml`); ungenutztes `friction_title` entfernt und `app_name` als
  `translatable="false"` markiert.
