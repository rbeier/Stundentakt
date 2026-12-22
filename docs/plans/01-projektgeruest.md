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
  *Offen:* lokal grün (JDK 21, SDK vorhanden, Gradle-Cache warm); eine wirklich frische
  Maschine wurde nicht geprüft.
- [x] `aapt dump permissions` auf der Release-APK zeigt genau die vier erlaubten Einträge.
- [x] Die beiden Negativtests schlagen nachweislich fehl, wenn man die Verletzung einbaut.
  Automatisiert (TestKit, `build-logic/src/test`) und einmal von Hand mit einer echten
  Abhängigkeit (`firebase-installations` bringt `INTERNET`: mit der Entfernungsregel grün,
  ohne sie bricht `checkManifestPermissions` ab; eine zusätzlich exportierte Activity bricht
  `checkExportedComponents` ab).
- [ ] Alle vier Testschichten laufen in CI.
  *Offen:* lokal laufen alle vier (JVM, Robolectric, instrumentiert und Compose auf dem
  Managed Device). Der Workflow `.github/workflows/ci.yml` ist geschrieben, aber nie auf
  GitHub gelaufen.
- [x] Die App startet und zeigt einen leeren Bildschirm. (Compose-Test startet `MainActivity`
  auf dem Managed Device und findet den leeren Wurzelknoten.)

## Offene Punkte

- Konkrete Wahl der Abdeckungs- und Managed-Device-Konfiguration.
- Ob die Manifestprüfung als eigener Gradle-Task oder als Erweiterung eines bestehenden
  Verifizierungs-Tasks umgesetzt wird.

### Entscheidungen (Umsetzung)

- **Abdeckung:** JaCoCo 0.8.16 über AGP-`enableUnitTestCoverage` (Debug). `verifyDomainCoverage`
  prüft nur Klassen unter `de/stundentakt/domain/**` auf >= 90 % Zweigabdeckung und hängt an
  `check`; `jacocoUnitTestReport` beobachtet alle Pakete. Solange `domain` leer ist, besteht
  die Schwelle trivial; mit einer unabgedeckten Klasse schlägt sie nachweislich fehl.
  Instrumentierte Tests zählen nicht zur Schwelle (Domäne ist reine JVM).
- **Managed Device:** `pixel8api37` (Pixel 8, API 37, `aosp-atd`). Das lokal vorhandene
  Playstore-Abbild kann AGP nicht verwenden (`google-playstore` findet für API 37.0 kein
  Abbild); `aosp-atd` wird nachgeladen. Das Abbild ist API 37.0, `compileSdk` ist 37.1.
- **Manifestprüfung:** eigener Task je Prüfung, in einem Plugin im eingebundenen Build
  `build-logic/` (`stundentakt.manifest-guard`). Die Logik (`ManifestGuard`) ist frei von
  Gradle-Bezug; die Negativtests fahren die echten Tasks per TestKit gegen synthetische
  gemergte Manifeste. Das Wurzelprojekt hängt `build-logic:check` an sein `check`.
  Geprüft werden `uses-permission` und `uses-permission-sdk-23` sowie alle Komponenten mit
  `android:exported="true"`; Positivlisten sind Textdateien mit `#`-Kommentaren.
- **Versionen:** AGP 9.5.3 (eingebautes Kotlin, kein `kotlin-android`-Plugin), Kotlin 2.4.21,
  KSP 2.3.16, Gradle 9.9.4 mit Prüfsumme im Wrapper, Compose BOM 2026.12.00.
  `compileSdk` 37.1: Compose 1.13.1 und andere verlangen mindestens 37.1; `targetSdk` 37.
- **KSP/Room:** KSP-Plugin ist verdrahtet, aber ohne Prozessor. Room-Laufzeit, Room-Plugin
  (Schema-Export) und DataStore gehören zu Plan 03; `room-testing` ist nur als
  `androidTestImplementation` eingebunden.
- **Zwei Fremdeinträge im gemergten Manifest wurden entfernt**, damit die Positivlisten
  stimmen: die von `androidx.core` eingetragene
  `${applicationId}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` und der exportierte
  `androidx.profileinstaller.ProfileInstallReceiver` (je `tools:node="remove"`). Folge für
  Plan 05: dynamische Receiver auf API 31/32 nicht über `ContextCompat.registerReceiver` mit
  `RECEIVER_NOT_EXPORTED` registrieren.
- **`BIND_ACCESSIBILITY_SERVICE` als `uses-permission`:** Plan und PERM-01 verlangen vier
  Einträge, technisch gehört sie als `android:permission` an das `<service>`-Element
  (Plan 05). Sie steht vorerst als `uses-permission` im Manifest (Lint-Regel
  `ProtectedPermissions` unterdrückt); Plan 05 sollte klären, ob der Eintrag bleibt.
- **Quelltextsuche (PRIV-17):** `ForbiddenAccessTest` (JVM, Teil von `check`) sucht in
  `app/src/main` nach Kamera-, Mikrofon-, Standort-, Kontakt- und Zwischenablage-Begriffen.
  `src/main` ist als Eingabe des Test-Tasks deklariert, sonst bliebe er "up to date".
- **Platzhalter `.gitkeep`** hält die Pakete `domain`, `data`, `enforcement` im Repository,
  bis sie Code bekommen.
- **Nicht umgesetzt (außerhalb dieses Plans):** Prüfung der Schichtregeln
  (`domain` ohne Android-Typen, `enforcement` nie auf `ui`) und Abhängigkeitsbericht (ARC-16).
