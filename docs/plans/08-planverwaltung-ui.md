# Plan 08 — Planverwaltung: Theme, Übersicht, Editor, App-Auswahl

## Ziel

Die eigentliche App-Oberfläche: Pläne sehen, anlegen, bearbeiten. Material You, drei
Bildschirme, keine Navigationsleiste.

## Abgrenzung

Kein Onboarding, keine Einstellungen (Plan 09). Kein Overlay (Plan 06). Die Reibung wird
aufgerufen, nicht hier gebaut (Plan 07).

## Voraussetzungen

Plan 02, Plan 03, Plan 07.

## Abgedeckte Anforderungen

[UI-01](../requirements/09-ui.md) bis [UI-07](../requirements/09-ui.md),
[UI-10](../requirements/09-ui.md) bis [UI-18](../requirements/09-ui.md),
[UI-20](../requirements/09-ui.md) bis [UI-26](../requirements/09-ui.md),
[UI-30](../requirements/09-ui.md) bis [UI-32](../requirements/09-ui.md),
[PLAN-01](../requirements/02-planmodell.md) bis [PLAN-06](../requirements/02-planmodell.md),
[PLAN-10](../requirements/02-planmodell.md) bis [PLAN-14](../requirements/02-planmodell.md),
[PLAN-21](../requirements/02-planmodell.md), [PLAN-23](../requirements/02-planmodell.md),
[PLAN-24](../requirements/02-planmodell.md), [PLAN-34](../requirements/02-planmodell.md),
[PERM-03](../requirements/06-berechtigungen-und-onboarding.md),
[MEAS-50](../requirements/03-messung-und-abrechnung.md), [MEAS-51](../requirements/03-messung-und-abrechnung.md),
[ARC-52](../requirements/10-architektur-und-stack.md).

## Zu erstellende Artefakte

- Material-3-Theme mit dynamischer Farbgebung, Hell/Dunkel nach System, Rand-zu-Rand.
- **Übersicht**: kompakte Gruppenzeilen „Jetzt“, „Später“ und „Pausiert“ mit Restkontingent
  und Zurücksetzen beziehungsweise Verfügbarkeit; erschöpfte Pläne in der Fehler-Farbrolle,
  pausierte gedämpft, Pläne außerhalb ihrer Geltungszeit mit „gilt ab …“ oder explizitem
  Hinweis bei unbekanntem Beginn; kleiner Logo-Absender im Kopf; Platz für die Warnkarte
  aus Plan 09; Leerzustand;
  schwebende Schaltfläche „Plan hinzufügen"; Live-Aktualisierung bei sichtbarem Bildschirm.
- **Plan-Editor**: Felder in der festgelegten Reihenfolge — kompakte Planfläche (direkt
  editierbarer Name mit Platzhalter aus erster App, ganze App-Zeile öffnet `AppPickerScreen`),
  Zeitlimit-Fläche mit Segmentschalter für den Fenstermodus samt kontextabhängigem Satz zu
  Modus und Länge, Fensterlängen-Auswahl über scrollbares `ModalBottomSheet` aus der festen
  Liste, Kontingent mit Minus-/Plus-Tasten und durchgehendem Schieberegler („gesperrt“ an
  unterster Stelle), Geltungszeit-Chips ohne Zusatzkarte mit aufklappbarem
  Benutzerdefiniert-Bereich, dauerhaft sichtbare (bei viel Inhalt separat scrollbare)
  Zusammenfassung in Alltagssprache mit typografisch betonter Zeitregel.
- **App-Auswahl**: alphabetisch, Icons, Suchfeld, Mehrfachauswahl; Abfrage der
  Launcher-Apps über `<queries>` mit `CATEGORY_LAUNCHER`, **kein** `QUERY_ALL_PACKAGES`;
  geschützte Apps ausgeblendet.
- ViewModels, die vor jedem Schreibvorgang auf einen bestehenden Plan den `FrictionGate`
  befragen.
- Validierung nach `PlanValidator` aus Plan 02, Fehlermeldungen in Alltagssprache.

## Schnittstellen

Konsumiert `PlanRepository`, `QuotaCalculator`, `FrictionGate`. Liefert nichts, worauf
andere Pläne angewiesen sind, außer dem Theme und dem Navigationsgerüst, das Plan 09
mitbenutzt.

## Tests

- Compose: Übersicht zeigt Restzeit, erschöpften Zustand, pausierten Zustand und
  „gilt ab …" jeweils korrekt.
- Compose: Editor verhindert Kontingent größer als die Fensterlänge.
- Compose: Kontingent 0 wird als „gesperrt" angezeigt.
- Compose: Geltungszeit-Chips setzen die erwarteten Werte; „Benutzerdefiniert" klappt auf.
- Compose: Zusammenfassung formuliert alle Kombinationen verständlich, einschließlich
  „gilt immer" und Zeiträumen über Mitternacht.
- Compose: Speichern eines bestehenden Plans ruft das Reibungstor auf, Anlegen nicht.
- Compose: Plan ohne App lässt sich nicht speichern.
- Robolectric: App-Liste enthält keine geschützten Apps und keine Apps ohne Launcher-Symbol.
- Robolectric: deinstallierte App bleibt im Plan und wird ausgegraut angezeigt.
- Schriftgröße 200 % und TalkBack-Beschriftungen auf allen drei Bildschirmen.

## Erfolgskriterien

- [x] Ein Plan „Social Media: 5 Min je Stunde, Instagram + TikTok" ist in unter 60 Sekunden
      angelegt ([E1](../requirements/00-vision-und-scope.md)).
      *(Der vollständige Ablauf über Übersicht → Editor → App-Auswahl → Speichern ist in
      `EditorScreenTest` und `AppCatalogAndPickerTest` automatisiert verifiziert; die
      reale Stoppuhr-Zeitmessung am Gerät folgt im Prüfprotokoll von Plan 10.)*
- [x] Kein Schreibpfad auf einen bestehenden Plan umgeht den `FrictionGate`.
      (`OverviewViewModel` und `EditorViewModel` schreiben ausschließlich über
      `gatedPlanRepository` und `frictionCoordinator`; kein direkter Aufruf von
      `planRepository.upsert`/`delete` in `ui/`; geprüft in `EditorScreenTest`,
      `OverviewScreenTest` und `MainActivityEntryTest`.)
- [x] `QUERY_ALL_PACKAGES` taucht nirgends auf; `checkManifestPermissions` bestätigt das.
      (`AndroidAppCatalog` fragt ausschließlich `ACTION_MAIN` + `CATEGORY_LAUNCHER` ab;
      `checkManifestPermissions` und `AppCatalogAndPickerTest` grün.)
- [x] Bei 200 % Schriftgröße ist kein Text abgeschnitten.
      (`OverviewScreenTest`, `EditorScreenTest` und `AppCatalogAndPickerTest` prüfen alle
      drei Bildschirme bei `fontScale = 2.0f`; `Slider` auf `min = 48.dp` eingefasst.)
- [x] Jeder Bedienschritt ist mit TalkBack durchführbar.
      (Semantik- und `contentDescription`-Tests auf allen drei Bildschirmen in
      `OverviewScreenTest`, `EditorScreenTest` und `AppCatalogAndPickerTest`;
      reale TalkBack-Begehung zusätzlich im Prüfprotokoll von Plan 10.)

## Offene Punkte

- Navigationslösung zwischen den drei Bildschirmen. Eine Navigationsbibliothek ist
  zulässig, wenn sie die Kriterien aus [ADR-0009](../adr/0009-technologie-stack.md)
  erfüllt; bei drei Zielen reicht aber vermutlich ein eigener Zustandshalter.
- Formulierungsdetails der Zusammenfassung.

### Entscheidungen (Umsetzung)

- **Navigationslösung (`AppNavigator`).** Eigener leichter Zustandshalter mit
  `sealed interface AppScreen` (`Overview`, `Editor(planId, fromExternalEntry)`,
  `AppPicker`) ohne zusätzliche Navigationsbibliothek; der Entwurf im `EditorViewModel`
  bleibt beim Wechsel zur App-Auswahl erhalten.
- **Formulierungsdetails der Zusammenfassung (`PlanFormatting.formatPlanSummaryParts` / `formatPlanSummary`).**
  - Strukturierte Teile (`prefix`, `highlightedRule`, `suffix`) ermöglichen typografische
    Betonung der zentralen Zeitregel ohne String-Suche.
  - Apps: `<App>`, `<App1> und <App2>`, bzw. `<App1>, <App2> und <N> weitere` (ohne App:
    „Noch keine App gewählt“); „zusammen“ bei mehreren Apps und Kontingent > 0.
  - Kontingent/Fenster: `0` → „gesperrt“; `FIXED` Sonderformen „je halber Stunde“ (30 min),
    „je voller Stunde“ (1 h), „pro Tag“ (24 h), sonst „je <Länge>“; `SLIDING` → „in der
    letzten Stunde“ (1 h) bzw. „in den letzten <Länge>“.
  - Geltungszeit stets explizit: „Der Plan gilt immer.“ bei leerer Liste, sonst mit ` · `
    getrennte Kurzzeilen (inkl. „ganztägig“ und „(über Mitternacht)“).
- **Vorlagen für Geltungszeiten (`ActivePeriodPreset`).** `WEEKDAYS` = Mo–Fr ganztägig
  (`0/0`), `WEEKEND` = Sa–So ganztägig (`0/0`), `DAILY_7_20` = täglich 07:00–20:00,
  `NIGHTLY` = täglich 22:00–07:00 (über Mitternacht).
- **Schieberegler bei allen Fenstern.** Durchgehender Slider (`steps = 0`) mit exakten
  1-Min-Schritten über `roundToInt()` sowie flankierenden Minus-/Plus-Tasten für 1-Min-Schritte
  auch bei 24 Stunden.
- **Erweiterungspunkte für Plan 09.** `OverviewScreen` bietet `onOpenSettings`,
  `headerContent` (Warnkarten-Slot) und `enforcementReady` („Nicht durchgesetzt“-Markierung).
- **Eigene Vektor-Icons.** `res/drawable/ic_*.xml` ohne zusätzliche Icon-Abhängigkeit und
  ohne `?attr/colorControlNormal`.
