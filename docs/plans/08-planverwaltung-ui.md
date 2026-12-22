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
- **Übersicht**: Liste der Pläne mit Restkontingent, Zurücksetzzeitpunkt, heutigem
  Verbrauch; erschöpfte Pläne in der Fehler-Farbrolle, pausierte gedämpft, Pläne außerhalb
  ihrer Geltungszeit mit „gilt ab …"; Platz für die Warnkarte aus Plan 09; Leerzustand;
  schwebende Schaltfläche „Plan hinzufügen"; Live-Aktualisierung bei sichtbarem Bildschirm.
- **Plan-Editor**: Felder in der festgelegten Reihenfolge, Segmentschalter für den
  Fenstermodus mit je einem erklärenden Satz, Fensterlängen aus der festen Liste,
  Kontingent-Schieberegler mit „gesperrt" an unterster Stelle, Geltungszeit-Chips mit
  aufklappbarem Benutzerdefiniert-Bereich, dauerhaft sichtbare Zusammenfassung in
  Alltagssprache.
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

- [ ] Ein Plan „Social Media: 5 Min je Stunde, Instagram + TikTok" ist in unter 60 Sekunden
      angelegt ([E1](../requirements/00-vision-und-scope.md)).
- [ ] Kein Schreibpfad auf einen bestehenden Plan umgeht den `FrictionGate`.
- [ ] `QUERY_ALL_PACKAGES` taucht nirgends auf; `checkManifestPermissions` bestätigt das.
- [ ] Bei 200 % Schriftgröße ist kein Text abgeschnitten.
- [ ] Jeder Bedienschritt ist mit TalkBack durchführbar.

## Offene Punkte

- Navigationslösung zwischen den drei Bildschirmen. Eine Navigationsbibliothek ist
  zulässig, wenn sie die Kriterien aus [ADR-0009](../adr/0009-technologie-stack.md)
  erfüllt; bei drei Zielen reicht aber vermutlich ein eigener Zustandshalter.
- Formulierungsdetails der Zusammenfassung.
