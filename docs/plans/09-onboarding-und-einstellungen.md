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

- Onboarding in drei Schritten: (1) Zeitlimit am statischen Beispiel in höchstens drei
  erklärenden Sätzen, (2) „Datenschutz von Anfang an“: eine gemeinsame Box erklärt,
  dass kein Konto nötig ist, Stundentakt ohne Internetzugriff keine Daten senden kann
  und die offene App erkennt, aber keine Bildschirminhalte lesen kann
  ([ONB-03](../requirements/06-berechtigungen-und-onboarding.md)).
  Darunter zwei unabhängige Aufklappbereiche („Was wird gespeichert?“ und „Informationen zu
  Berechtigungen“ für Bedienungshilfen und Einblenden über anderen Apps), (3) geführte
  Einrichtung in den Android-Einstellungen mit realem Statusabgleich und direkter
  Rückmeldung zu ausstehendem, getrenntem, teilweisem und vollständig aktivem Zustand.
  Erklärung **vor** jeder Abfrage.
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

- [x] Frische Installation führt ohne Sackgasse bis zum ersten Plan.
      (`OnboardingScreen` in 3 Schritten inkl. Überspringen; nach Abschluss führt die
      App ohne Pläne direkt in den Plan-Editor; geprüft in `OnboardingScreenTest`.)
- [x] Entzug der Bedienungshilfen-Berechtigung ist in der Übersicht binnen 2 Sekunden
      sichtbar.
      (`EnforcementStatusMonitor` beobachtet per `ContentObserver` unmittelbar,
      `MainActivity.onResume()` ruft `refresh()` auf; geprüft in
      `MainActivityResumeStatusTest` und `StatusBannerTest`.)
- [x] Kein stiller Ausfall: in keinem Zustand wirkt die App funktionsfähig, während sie es
      nicht ist.
      (`OverviewStatusHeader` zeigt Warnkarten für fehlende/getrennte Bedienungshilfen und
      fehlende Overlay-Berechtigung; `enforcementReady = enforcementStatus.enforcing`
      markiert alle Pläne als „Nicht durchgesetzt“; geprüft in `StatusBannerTest`.)
- [x] Der Datenschutz-Bildschirm stimmt mit dem gemergten Manifest überein, automatisiert
      geprüft.
      (`PrivacyManifestSyncTest` gleicht `PrivacyScreen` gegen das gemergte Manifest ab:
      alle vier deklarierten Berechtigungen werden namentlich genannt, keine unbekannte
      fehlt.)

## Offene Punkte

- Erkennung der Hersteller, bei denen der Akku-Hinweis sinnvoll ist.
- Wortlaut des Datenschutz-Bildschirms.

### Entscheidungen (Umsetzung)

- **Erkennung der Hersteller für den Akku-Hinweis (`BatteryHintPolicy`).** Angelehnt an
  bekannte aggressive Energiespar-OEMs (dontkillmyapp.com): `xiaomi`, `redmi`, `poco`,
  `huawei`, `honor`, `oneplus`, `oppo`, `realme`, `vivo`, `iqoo`, `samsung`, `meizu`,
  `asus`, `hmd`, `nokia`, `tecno`, `infinix`, `itel` (normalisiert, Wortgrenzenprüfung).
  Stock-nahe Geräte (z. B. `Google`) erhalten keinen unnötigen Hinweis. Intent-Ziel:
  `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS` mit Fallback auf App-Details (ohne
  `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`-Berechtigung).
- **Wortlaut des Datenschutz-Bildschirms (`onboarding_settings_strings.xml`, `PrivacyScreen`).**
  Sachliche Alltagssprache (DE + EN) mit klarer Dreiteilung je Berechtigung (*Was damit
  möglich wäre / Was Stundentakt tatsächlich tut / Technische Grenze*), Abschnitt *Was
  Stundentakt technisch nicht kann* (ohne verbotene API-Bezeichner gemäß
  `ForbiddenAccessTest`) sowie allen 7 bekannten Umgehungen aus
  `docs/requirements/08-robustheit.md` (ROB-30).
- **Onboarding- & Akku-Hinweis-Flags (`AppFlagsRepository`).** Abgelegt als eigene Schlüssel
  (`onboardingCompleted`, `batteryHintDismissed`) im bestehenden DataStore `settingsStore`,
  sodass der Schnittstellenvertrag `Settings` unverändert bleibt und
  `container.wipeAllData()` sie automatisch mit zurücksetzt (PRIV-24).
