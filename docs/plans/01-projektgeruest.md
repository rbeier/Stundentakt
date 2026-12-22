# Plan 01 — Projektgerüst, Build-Wächter, Teststack

## Ziel

Ein leeres, aber vollständig abgesichertes Android-Projekt: es baut, es testet, und es
bricht ab, sobald jemand eine Berechtigung oder eine exportierte Komponente einschleust,
die nicht auf der Positivliste steht.

## Abgrenzung

Keine Fachlogik, keine Oberfläche außer einer leeren `MainActivity`, keine Datenbank.
Dieser Plan liefert das Fundament, auf dem alle anderen bauen — und sonst nichts.

## Voraussetzungen

Keine.

## Abgedeckte Anforderungen

[ARC-01](../requirements/10-architektur-und-stack.md), [ARC-02](../requirements/10-architektur-und-stack.md),
[ARC-03](../requirements/10-architektur-und-stack.md), [ARC-10](../requirements/10-architektur-und-stack.md) bis
[ARC-18](../requirements/10-architektur-und-stack.md), [ARC-40](../requirements/10-architektur-und-stack.md) bis
[ARC-43](../requirements/10-architektur-und-stack.md), [ARC-57](../requirements/10-architektur-und-stack.md),
[ARC-56](../requirements/10-architektur-und-stack.md),
[PRIV-01](../requirements/07-datenschutz.md) bis [PRIV-03](../requirements/07-datenschutz.md),
[PRIV-10](../requirements/07-datenschutz.md) bis [PRIV-14](../requirements/07-datenschutz.md),
[PRIV-16](../requirements/07-datenschutz.md), [PRIV-17](../requirements/07-datenschutz.md), [PERM-01](../requirements/06-berechtigungen-und-onboarding.md) bis
[PERM-06](../requirements/06-berechtigungen-und-onboarding.md).

## Zu erstellende Artefakte

- Gradle-Projekt mit einem Modul `:app`, Kotlin, Compose, KSP, Versionskatalog
  (`gradle/libs.versions.toml`), feste Versionen ohne dynamische Bereiche.
- Paketstruktur `de.stundentakt.{domain,data,enforcement,ui}` plus `AppContainer`.
- `AndroidManifest.xml` mit `allowBackup="false"`, `dataExtractionRules`, den vier
  erlaubten Berechtigungen und `tools:node="remove"` für `INTERNET` und
  `ACCESS_NETWORK_STATE`.
- Gradle-Task `checkManifestPermissions`: liest das **gemergte** Release-Manifest, vergleicht
  die `uses-permission`-Einträge mit einer Positivliste in `build-config/allowed-permissions.txt`
  und schlägt bei jeder Abweichung fehl.
- Gradle-Task `checkExportedComponents`: dasselbe für `android:exported="true"` gegen
  `build-config/allowed-exported.txt`.
- Beide Tasks an `check` gehängt.
- R8-Regeln inklusive Entfernen von `android.util.Log` im Release.
- Teststack verdrahtet: JUnit, kotlinx-coroutines-test, Turbine, Robolectric, AndroidX
  Test, `room-testing`, `compose-ui-test-junit4`; Gradle Managed Device für
  instrumentierte Tests; Abdeckungsmessung mit Schwelle **nur** für `de.stundentakt.domain`.
- CI-Workflow: `assembleRelease`, `check`, instrumentierte Tests auf dem Managed Device.
- `LICENSE` (GPL-3.0-or-later), F-Droid-Metadatengerüst unter `metadata/`.
- `README.md` im Projektwurzelverzeichnis mit Bau- und Testanleitung.

## Schnittstellen

- Paketstruktur und `AppContainer` als Ort der manuellen Verdrahtung.
- Positivlisten als Dateien, die spätere Pläne erweitern **dürfen** — jede Erweiterung ist
  im jeweiligen Plan ausdrücklich genannt und sonst verboten.

## Tests

- `checkManifestPermissions` schlägt fehl, wenn eine Testabhängigkeit mit
  `INTERNET`-Berechtigung in den Release-Build gemischt wird. Als echter, automatisierter
  Negativtest umsetzen — nicht nur manuell einmal ausprobieren.
- `checkExportedComponents` schlägt fehl bei einer zusätzlich exportierten Activity.
- Ein Platzhaltertest je Testschicht (JVM, Robolectric, instrumentiert, Compose), damit
  nachgewiesen ist, dass alle vier Schichten tatsächlich laufen.
- Ein Test, der den Quelltext auf verbotene Zugriffe prüft: Kamera, Mikrofon, Standort,
  Kontakte, Zwischenablage ([PRIV-17](../requirements/07-datenschutz.md)). Eine einfache Textsuche über
  die Quellen genügt; sie muss aber in CI laufen, sonst schleicht sich so etwas später ein.

## Erfolgskriterien

- [ ] `./gradlew check` und `./gradlew assembleRelease` laufen auf einer frischen Maschine durch.
- [ ] `aapt dump permissions` auf der Release-APK zeigt genau die vier erlaubten Einträge.
- [ ] Die beiden Negativtests schlagen nachweislich fehl, wenn man die Verletzung einbaut.
- [ ] Alle vier Testschichten laufen in CI.
- [ ] Die App startet und zeigt einen leeren Bildschirm.

## Offene Punkte

- Konkrete Wahl der Abdeckungs- und Managed-Device-Konfiguration.
- Ob die Manifestprüfung als eigener Gradle-Task oder als Erweiterung eines bestehenden
  Verifizierungs-Tasks umgesetzt wird.
