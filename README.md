# Stundentakt

Android-App, die ausgewählte Apps auf ein Kontingent **pro Stunde** begrenzt — dort, wo
Androids eingebautes Digital Wellbeing nur Tageslimits kennt.

Ein Tageslimit von 30 Minuten Instagram lässt sich in einer einzigen Sitzung verbrauchen,
und es ist mit zwei Taps abgeschaltet. Stundentakt rechnet auf kurzen Fenstern ab und macht
das Abschalten einer Regel bewusst unbequem.

## Was die App tut

- **Zeitpläne** aus 1..n Apps mit gemeinsamem Kontingent, z. B. „Instagram und TikTok:
  zusammen 5 Minuten je voller Stunde".
- **Feste oder gleitende Fenster**, pro Plan wählbar. Fest ist vorhersehbar, gleitend
  verhindert das Aneinanderhängen zweier Kontingente an der Fenstergrenze.
- **Geltungszeiten** nach Wochentag und Uhrzeit. Kontingent 0 ergibt eine Totalsperre,
  etwa für die Nacht.
- **Reibung vor jeder Planänderung**: fest 60 Sekunden warten.
- **Sperre per Vollbild-Overlay**, ohne „noch 5 Minuten"-Knopf.

## Datenschutz ist Bauart, nicht Zusage

Die App braucht mit Bedienungshilfen- und Overlay-Zugriff zwei der mächtigsten Privilegien,
die Android kennt. Das Gegengewicht ist, dass ein Datenabfluss technisch ausgeschlossen ist
statt nur versprochen:

- **Keine `INTERNET`-Berechtigung.** Sie wird nicht deklariert, aktiv aus dem gemergten
  Manifest entfernt, und der Build bricht ab, wenn sie doch auftaucht.
- `allowBackup="false"` — sonst landen die Daten im Cloud-Backup des Systems.
- Der Bedienungshilfen-Dienst läuft mit `canRetrieveWindowContent="false"` und abonniert
  nur Fensterwechsel. Bildschirminhalte liefert das System gar nicht erst aus.
- Nutzungsdaten werden nach **24 Stunden** gelöscht. Keine Langzeitstatistik, kein Export,
  keine Konten, keine Analytik.
- Verbrauchssegmente speichern die Plan-ID, nicht den Paketnamen.

Was sich **nicht** verhindern lässt, steht offen in
[docs/requirements/08-robustheit.md](docs/requirements/08-robustheit.md): Deinstallation,
Entzug der Berechtigung, Nutzung derselben Inhalte im Browser. Es gibt bewusst keinen
Deinstallationsschutz — Stundentakt ist ein Werkzeug zur Selbstbindung, kein
Kontrollinstrument.

## Stand

**Spezifikation fertig, Projektgerüst steht** ([Plan 01](docs/plans/01-projektgeruest.md)):
leeres Android-Projekt mit Build-Wächtern und Teststack, noch ohne Fachlogik.

| Ordner | Inhalt |
|---|---|
| [docs/requirements/](docs/requirements/) | 183 nummerierte Anforderungen mit Abnahmekriterien |
| [docs/adr/](docs/adr/README.md) | 13 Entscheidungen mit Kontext und verworfenen Alternativen |
| [docs/plans/](docs/plans/README.md) | 11 Arbeitspakete mit Schnittstellenverträgen und Testfällen |
| [docs/messungen/](docs/messungen/) | Messberichte, derzeit der ausstehende Spike-Bericht |
| [docs/bildsprache.md](docs/bildsprache.md) | App-Icon „Stundenstück“ und Gestaltungsregeln für weitere Projektgrafiken |

Nächster Schritt ist [Plan 00](docs/plans/00-spike-vordergrunderkennung.md): eine Messung
auf echtem Gerät, ob Androids Fensterwechsel-Ereignisse zuverlässig genug sind. Davon hängt
das Design der Durchsetzung ab, deshalb kommt sie vor Plan 04.

## Technik

Kotlin, Jetpack Compose mit Material 3 (Material You), Room, minSdk 31. Kein
Dependency-Injection-Framework, keine Google Play Services. Fremdbibliotheken sind erlaubt,
solange sie dem Manifest keine Berechtigung hinzufügen — durchgesetzt durch eine
Positivliste, gegen die der Build prüft.

Vertrieb über F-Droid, quelloffen, reproduzierbarer Build.

## Bauen und testen

Voraussetzungen: JDK 21 und ein Android SDK (Umgebungsvariable `ANDROID_HOME` oder
`sdk.dir` in der nicht eingecheckten `local.properties`). Fehlende SDK-Pakete
(Plattform 37.1, Systemabbild des Managed Device) lädt Gradle nach, sofern die Lizenzen
akzeptiert sind.

```
./gradlew assembleRelease      # APK: app/build/outputs/apk/release/app-release-unsigned.apk
./gradlew check                # Unit- und Robolectric-Tests, Build-Wächter, Lint, Domänenabdeckung
./gradlew pixel8api37DebugAndroidTest   # instrumentierte und Compose-Tests auf dem Managed Device
```

`check` enthält die Build-Wächter `checkManifestPermissions` und `checkExportedComponents`.
Sie prüfen das **gemergte Release-Manifest** gegen die Positivlisten in
[`build-config/`](build-config/) und brechen bei jeder Abweichung ab. Ihre Negativtests
liegen in `build-logic/src/test` und laufen ebenfalls mit `check`.
Die Berechtigungen der APK lassen sich mit
`aapt dump permissions app/build/outputs/apk/release/app-release-unsigned.apk` ansehen.

Die Abdeckung wird gemessen (`app/build/reports/jacoco/`); nur `de.stundentakt.domain` hat
mit 90 % Zweigabdeckung eine Schwelle. Das Managed Device braucht auf Linux KVM; CI steht in
[`.github/workflows/ci.yml`](.github/workflows/ci.yml).

## Mitarbeit

Konventionen und Leitplanken stehen in [AGENTS.md](AGENTS.md) — kurz genug, um sie vor dem
ersten Commit zu lesen.
