# Plan 09 — Onboarding, Berechtigungsstatus, Einstellungen

## Ziel

Der Rahmen um die App: erklären, welche Privilegien wofür gebraucht werden, sichtbar
machen, wenn eines fehlt, und die wenigen Einstellungen zugänglich machen.

## Abgrenzung

Keine neuen fachlichen Funktionen. Dieser Plan zeigt an und führt hin.

## Voraussetzungen

Plan 08. Die Statusquelle stammt aus Plan 05.

## Abgedeckte Anforderungen

[ONB-01](../requirements/06-berechtigungen-und-onboarding.md) bis
[ONB-12](../requirements/06-berechtigungen-und-onboarding.md),
[UI-13](../requirements/09-ui.md), [UI-60](../requirements/09-ui.md), [UI-61](../requirements/09-ui.md),
[PRIV-24](../requirements/07-datenschutz.md), [PRIV-40](../requirements/07-datenschutz.md),
[PRIV-41](../requirements/07-datenschutz.md), [ROB-30](../requirements/08-robustheit.md),
[ENF-06](../requirements/04-durchsetzung.md), [FRI-04](../requirements/05-reibung.md), [FRI-05](../requirements/05-reibung.md),
[FRI-15](../requirements/05-reibung.md), [FRI-20](../requirements/05-reibung.md).

## Zu erstellende Artefakte

- Onboarding in drei Schritten: was die App tut, welche Berechtigungen wofür, erste
  Berechtigung anfordern. Erklärung **vor** jeder Abfrage.
- Ehrlicher Absatz zur Bedienungshilfen-Berechtigung: was damit möglich *wäre*, was
  Stundentakt abgeschaltet hat, dass es keinen Netzwerkzugriff gibt
  ([ONB-03](../requirements/06-berechtigungen-und-onboarding.md)).
- Direkte Intents in die passenden Systemeinstellungen, Statusaktualisierung bei Rückkehr
  ohne Neustart.
- Warnkarte in der Übersicht bei fehlender Berechtigung, mit Direktlink; alle Pläne
  sichtbar als „nicht durchgesetzt" markiert.
- Einmaliger Hinweis zur herstellerseitigen Akku-Optimierung.
- Einstellungen: Wartezeit, Mindestzeichenzahl, Dauer des Freigabefensters, Vorwarnung
  an/aus, Berechtigungsstatus, Datenschutz-Bildschirm, „Alle Daten löschen", Version.
- Änderungen an Reibungseinstellungen laufen durch das Reibungstor, außer sie verschärfen.
- Datenschutz-Bildschirm: Berechtigungen, was damit möglich wäre, was die App tut, was sie
  technisch nicht kann, und die Liste der bekannten Umgehungen aus
  [08-robustheit.md](../requirements/08-robustheit.md).

## Schnittstellen

Konsumiert `EnforcementStatus` (Plan 05), `SettingsRepository` (Plan 03), `FrictionGate`
(Plan 07).

## Tests

- Compose: Erklärung erscheint vor jeder Berechtigungsabfrage.
- Compose: Warnkarte erscheint, sobald der Status eine fehlende Berechtigung meldet, und
  verschwindet, wenn sie erteilt wird.
- Compose: bei fehlender Bedienungshilfen-Berechtigung sind alle Pläne als „nicht
  durchgesetzt" markiert.
- Compose: Wartezeit erhöhen geht ohne Tor, verringern nicht.
- Compose: „Alle Daten löschen" leert Pläne und Einstellungen und braucht **kein** Tor.
- Robolectric: Rückkehr aus den Systemeinstellungen aktualisiert den Status ohne Neustart.
- Der Datenschutz-Bildschirm nennt alle vier deklarierten Berechtigungen — als Test gegen
  das gemergte Manifest, damit Text und Wirklichkeit nicht auseinanderlaufen.

## Erfolgskriterien

- [ ] Frische Installation führt ohne Sackgasse bis zum ersten Plan.
- [ ] Entzug der Bedienungshilfen-Berechtigung ist in der Übersicht binnen 2 Sekunden
      sichtbar.
- [ ] Kein stiller Ausfall: in keinem Zustand wirkt die App funktionsfähig, während sie es
      nicht ist.
- [ ] Der Datenschutz-Bildschirm stimmt mit dem gemergten Manifest überein, automatisiert
      geprüft.

## Offene Punkte

- Erkennung der Hersteller, bei denen der Akku-Hinweis sinnvoll ist.
- Wortlaut des Datenschutz-Bildschirms.
