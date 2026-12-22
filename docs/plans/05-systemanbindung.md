# Plan 05 — Systemanbindung: Dienst, Empfänger, Sitzungen

## Ziel

Die Engine aus Plan 04 mit dem echten Android verbinden: Vordergrundwechsel erkennen,
Bildschirm- und Zeitereignisse empfangen, nach einem Neustart wieder anlaufen und die
zurückgegebenen Aktionen ausführen.

## Abgrenzung

Keine Entscheidungslogik — alles, was eine Entscheidung ist, gehört in Plan 04. Keine
Darstellung des Overlays (Plan 06); dieser Plan reicht `ShowBlock` nur weiter.

## Voraussetzungen

Plan 04 sowie der Befund aus [Plan 00](00-spike-vordergrunderkennung.md).

## Abgedeckte Anforderungen

[ENF-01](../requirements/04-durchsetzung.md) bis [ENF-07](../requirements/04-durchsetzung.md),
[ENF-30](../requirements/04-durchsetzung.md),
[ROB-01](../requirements/08-robustheit.md) bis [ROB-04](../requirements/08-robustheit.md),
[ROB-11](../requirements/08-robustheit.md), [ROB-20](../requirements/08-robustheit.md),
[PRIV-15](../requirements/07-datenschutz.md), [PRIV-16](../requirements/07-datenschutz.md),
[PERM-01](../requirements/06-berechtigungen-und-onboarding.md),
[PERM-04](../requirements/06-berechtigungen-und-onboarding.md),
[PERM-06](../requirements/06-berechtigungen-und-onboarding.md),
[MEAS-11](../requirements/03-messung-und-abrechnung.md), [MEAS-12](../requirements/03-messung-und-abrechnung.md).

## Zu erstellende Artefakte

- `StundentaktAccessibilityService` mit einer XML-Konfiguration, die
  `canRetrieveWindowContent="false"` setzt und ausschließlich `typeWindowStateChanged`
  abonniert. Kein `flagRetrieveInteractiveWindows`.
- Ereignisfilter: Systemfenster, Eingabemethoden, Lautstärkeregler und Berechtigungsdialoge
  dürfen keine Sitzung beenden ([ENF-03](../requirements/04-durchsetzung.md)). Filterkriterien
  dokumentieren, denn sie sind gerätespezifisch heikel.
- Empfänger für `ACTION_SCREEN_OFF`, `ACTION_SCREEN_ON`, `ACTION_USER_PRESENT`,
  `ACTION_TIME_CHANGED`, `ACTION_TIMEZONE_CHANGED` — zur Laufzeit registriert, nicht im
  Manifest, damit keine exportierten Komponenten entstehen.
- `BootReceiver` für `BOOT_COMPLETED`: Zustand wiederherstellen, Aufbewahrungslöschung
  anstoßen.
- `SystemClock`-Implementierung des `Clock`-Vertrags inklusive **Boot-Kennung**.
- Ausführung der Engine-Aktionen: Segmente schreiben, Ticks planen (`AlarmManager` oder
  Coroutine-Verzögerung — Entscheidung begründen), Overlay-Aufrufe weiterreichen.
- Beobachtung von `observePlans()`, um `PlansChanged` in die Engine zu geben.
- `EnforcementStatus`, der der Oberfläche meldet, ob der Dienst gebunden und die
  Berechtigungen erteilt sind ([ONB-10](../requirements/06-berechtigungen-und-onboarding.md) wird in
  Plan 09 angezeigt, die Quelle entsteht hier).

## Schnittstellen

- Liefert `EnforcementStatus` als `Flow` für Plan 09.
- Ruft `BlockPresenter` (Plan 06) über eine schmale Schnittstelle auf:
  `showBlock(...)`, `hideBlock()`, `showWarning(...)`. Diese Schnittstelle definiert
  Plan 05 und Plan 06 implementiert sie.
- Erweitert die Positivliste exportierter Komponenten um den Bedienungshilfen-Dienst und
  den Boot-Empfänger — die einzigen beiden erlaubten Ergänzungen.

## Tests

- Robolectric: Ereignisfolgen auf dem Dienst erzeugen die erwarteten Engine-Ereignisse.
- Robolectric: Systemfenster-Ereignisse werden gefiltert und erzeugen **kein**
  `ForegroundChanged`.
- Robolectric: Bildschirm- und Zeitereignisse kommen an.
- `SystemClock`: Boot-Kennung ändert sich nach simuliertem Neustart; monotone und
  Wanduhrzeit sind unabhängig abfragbar.
- Instrumentiert: nach `BOOT_COMPLETED` ist der Zustand aus der Datenbank wiederhergestellt.
- Manuell (ins Protokoll von Plan 10): echte Latenzmessung des Overlays auf dem Zielgerät,
  Verhalten bei herstellerseitigem Prozessabbruch.

## Erfolgskriterien

- [x] Die Dienstkonfiguration enthält nachweislich `canRetrieveWindowContent="false"` und
      nur `typeWindowStateChanged`. (`ServiceConfigurationTest` liest die XML-Datei und das
      Manifest; zusätzlich: keine `accessibilityFlags`, keine weiteren Fähigkeiten.)
- [x] Außer Launcher-Activity, Bedienungshilfen-Dienst und Boot-Empfänger ist keine
      Komponente exportiert; `checkExportedComponents` bestätigt das. *Präzisierung:* der
      Boot-Empfänger ist sogar **nicht** exportiert (siehe Entscheidungen), exportiert sind
      nur Launcher-Activity und Dienst.
- [ ] Vordergrundwechsel werden auf dem Zielgerät zuverlässig erkannt, gemessen über ein
      Protokoll von mindestens 100 Wechseln. *Offen:* braucht ein echtes Gerät, aktivierten
      Dienst und ein manuelles Wechselprotokoll (Plan 10). Verifiziert ist nur, dass der Dienst
      auf dem Emulator bindet (Gerätetest) und Ereignisfolgen in Robolectric stimmen.
- [ ] Nach einem echten Neustart greift die Durchsetzung ohne Zutun des Nutzers. *Offen:* braucht
      ein echtes Gerät mit dauerhaft aktiviertem Dienst. Verifiziert: `BOOT_COMPLETED` erreicht den
      Empfänger (Emulator, `adb root`), der Empfänger lädt Pläne in die Engine und stößt die
      Aufbewahrung an (Gerätetest).

## Offene Punkte

- **[OPEN-03](../requirements/10-architektur-und-stack.md)**: Form der Boot-Kennung.
- Umsetzungsdetails der Filterkriterien und der Tick-Planung. Die *Grundlage* beider
  Entscheidungen liefert [Plan 00](00-spike-vordergrunderkennung.md) (Fragen F3 und F5);
  dieser Plan setzt sie um und hält die konkrete Wahl hier fest. Braucht die Tick-Planung
  eine zusätzliche Berechtigung für exakte Alarme, wird sie **nicht** genommen — dann
  ungenaue Alarme verwenden und die Folgen dokumentieren.
- Ob der Befund aus Plan 00 einen Heartbeat nötig macht; falls ja, dessen Frequenz.

### Entscheidungen (Umsetzung)

Code liegt im Paket `de.stundentakt.system` (nicht in `enforcement`, damit dieses frei von
Android-Typen bleibt). Tests: `app/src/test/.../system/` (JVM und Robolectric) und
`app/src/androidTest/.../system/SystemBindingDeviceTest.kt`.

**Aufbau.** Der `AccessibilityService` filtert Ereignisse und reicht sie an
`EnforcementRuntime` weiter. Diese Laufzeit gehört dem `AppContainer` (nicht dem Dienst), damit der
`BootReceiver` sie ebenfalls starten kann. Sie reiht alle Ereignisse in eine Warteschlange, die
**eine** Coroutine nacheinander in `engine.onEvent` gibt (die Engine ist zusätzlich
`@Synchronized`), und führt die Aktionen in der zurückgegebenen Reihenfolge aus:
`PersistSegment` in eine eigene Schreibwarteschlange (Datenbank hält den Entscheidungspfad nicht
auf), `ShowBlock`/`HideBlock`/`ShowWarning` auf dem Hauptthread am `BlockPresenter`,
`ScheduleTick` als Coroutine. Fehler eines einzelnen Ereignisses beenden die Schleife nicht.

**`BIND_ACCESSIBILITY_SERVICE`.** Steht jetzt als `android:permission` am `<service>`, nicht mehr
als `<uses-permission>` (dort wirkungslos, nur das System kann sie halten). Konsequenz:
`allowed-permissions.txt` führt nur noch drei Einträge (die Wächterprüfung betrachtet
`<uses-permission>`); PERM-01 bleibt inhaltlich unverändert („genau diese vier"), die Tabelle in
`06-berechtigungen-und-onboarding.md` ist nur technisch zu lesen. Der Dienst ist `exported="true"`
(für Bedienungshilfen vorgeschrieben) und steht in `allowed-exported.txt`.

**Boot-Empfänger nicht exportiert (Abweichung vom Plantext, strenger).** `BOOT_COMPLETED` erreicht
auch `exported="false"`-Empfänger: am Emulator mit `adb root` + `am broadcast` geprüft (Prozess
startet, Datenbankzugriff erfolgt); die Android-Doku zeigt dasselbe Muster. Deshalb steht der
`BootReceiver` **nicht** in `allowed-exported.txt` (ein versehentlicher Export fällt im Build auf).
Eine Zustellung vom echten Systemstart bleibt ungeprüft; falls ein ROM sie verweigert:
`exported="true"` und Eintrag in die Positivliste (die Zeile steht auskommentiert dort).
Ein Shell-Broadcast aus dem Test scheitert (`BOOT_COMPLETED` ist geschützt, `uid=2000` abgelehnt),
daher ruft der Gerätetest `onReceive` direkt auf.

**Ereignisfilter (ENF-03, F3 ungemessen, deshalb konservativ).** Ohne
`canRetrieveWindowContent` und ohne `flagRetrieveInteractiveWindows` liefert das System weder
Fensterliste noch Fenstertyp; Paketname und Klassenname des Ereignisses sind die einzigen Merkmale
(ENF-03 spricht von „Fenstertyp und Paketname": Fenstertyp ist nicht verfügbar). Ignoriert werden:
Ereignisse ohne Paket; Eingabemethoden (Paket einer aktivierten IME oder Klasse
`android.inputmethodservice.*`); die Pakete `com.android.systemui` (Statusleiste, Schublade,
Lautstärke, Navigation), `android` (Systemdialoge), `com.google.android.permissioncontroller`,
`com.android.permissioncontroller` (Berechtigungsdialoge), `com.android.intentresolver`
(„Teilen mit"). Eigenes Paket: nur Klassen, die auf `Activity` enden, zählen und werden als
`ForegroundChanged(null)` gemeldet (Stundentakt selbst ist nie eine überwachte App, ENF-30);
alle anderen eigenen Fenster (das Overlay) werden ignoriert, sonst würde das Einblenden des Overlays
einen Wechsel melden, der es sofort wieder entfernt (ENF-16). Launcher und Aufgabenwechsler sind
echte Wechsel. Die Liste ist eine Annahme und gehört in das Messprotokoll von Plan 10, sobald ein
Gerät vorliegt (Plan 06: Klassenname des Overlay-Fensters prüfen, er darf nicht auf `Activity`
enden).

**Bildschirm- und Zeitereignisse.** Zur Laufzeit im Dienst registriert (solange er verbunden ist),
`RECEIVER_NOT_EXPORTED` ab API 33, auf API 31/32 `Context.registerReceiver` ohne Flag
(`ContextCompat` würde die nicht gelistete Berechtigung ins Manifest tragen). Abbildung:
`SCREEN_OFF`→`ScreenOff`, `USER_PRESENT`→`ScreenUnlocked`, `TIME_SET`/`TIMEZONE_CHANGED`→`TimeChanged`.
`SCREEN_ON` hat im Vertrag kein Ereignis; es wird nur zu `ScreenUnlocked`, wenn keine Sperre aktiv
ist (Geräte ohne Sperrbildschirm), sonst ignoriert (MEAS-01). Beim Verbinden meldet der Dienst den
aktuellen Zustand (`PowerManager.isInteractive` und `KeyguardManager.isKeyguardLocked`) nach.

**Tick-Planung: Coroutine, nicht `AlarmManager`.** Sitzungen laufen nur bei eingeschaltetem
Bildschirm, das Gerät ist dann wach; die Verzögerung ist dort genau genug. Bei ausgeschaltetem
Bildschirm gibt es keine Sitzung, und die Engine rechnet beim Entsperren neu. Ein `AlarmManager`
brächte keine Genauigkeit (ungenaue Alarme sind in Doze Minuten verspätet), und exakte Alarme
bräuchten `SCHEDULE_EXACT_ALARM` (nicht erlaubt). Der Tick trägt die tatsächliche Zeit bei Eintreffen;
gleiche Zeitpunkte werden zusammengelegt, mehrere offene Ticks sind erlaubt (die Engine verträgt
überholte Ticks). F5 ist unklar; das ist die konservative Wahl ohne neue Berechtigung.

**Heartbeat (F5 unklar → konservativ „ja").** Der 15-s-Takt der Engine ist der Heartbeat (siehe
Plan 04). Mehr kann Plan 05 nicht liefern: Die aktuelle Vordergrund-App lässt sich ohne
`canRetrieveWindowContent`/`getWindows()` und ohne `PACKAGE_USAGE_STATS` nicht erfragen, also kann
ein Tick kein `ForegroundChanged` nachschieben. Restlücke wie in Plan 04 benannt: fällt das Ereignis
„weg von der App" aus, läuft die Sitzung bis zur Kontingentgrenze weiter. Auch nach einem
Prozess-/Dienstneustart mitten in einer überwachten App misst die Engine erst ab dem nächsten
Wechsel. Beides sind offene Messfragen für Plan 10 (F1).

**Boot-Kennung (OPEN-03).** Beibehalten: `Settings.Global.BOOT_COUNT` (ohne Berechtigung, ändert sich
bei jedem Start). Am Gerät geprüft: liefert einen Wert >= 0, stabil innerhalb eines Boots. Rückfall,
falls ein ROM keinen Wert liefert: zufällige Kennung in privaten `SharedPreferences`, neu gewürfelt,
sobald die monotone Uhr rückwärts gelaufen ist. Schwäche: bleibt unbemerkt, wenn die monotone Uhr
beim ersten Aufruf nach dem Neustart den alten Stand schon überholt hat; die Wanduhr bleibt außen
vor, damit sich über Zeitverstellen kein „neuer Boot" erzeugen lässt. Kein Rückfall wurde am
Gerät benötigt.

**Warnschalter.** `Settings.warningsEnabled` hat im Vertrag kein Ereignis; die Laufzeit
verwirft `ShowWarning`, wenn der Schalter aus ist.

**"Alle Daten löschen".** Die Plan-Flow `observePlans()` meldet nach `clearAllTables()` eine leere
Liste (Gerätetest), die Engine bekommt also `PlansChanged`. Zusätzlich baut
`AppContainer.wipeAllData()` (ruft `dataWiper.wipeAll()` und `enforcement.reset()`) die Engine neu
auf und verwirft offene Ticks. **Plan 09 soll `container.wipeAllData()` aufrufen**, nicht
`dataWiper` direkt.

**Status für die Oberfläche.** `container.statusMonitor.status` ist ein `StateFlow<EnforcementStatus>`
(`serviceEnabled`, `serviceConnected`, `overlayPermissionGranted`, abgeleitet `enforcing`). Ein
`ContentObserver` auf die Bedienungshilfen-Einstellung aktualisiert ihn sofort; die
Overlay-Berechtigung meldet das System nicht, Plan 09 ruft `statusMonitor.refresh()` bei `onResume`.

**Schnittstelle zu Plan 06.** `de.stundentakt.system.BlockPresenter` mit `showBlock(planId,
planName, resetAtWallMillis, nextFreeInSeconds)`, `hideBlock()`, `showWarning(planId,
secondsLeft)`; Aufruf auf dem Hauptthread, idempotent zu behandeln. Standard ist `NoopBlockPresenter`;
Plan 06 überschreibt `AppContainer.createBlockPresenter()`. Für „Zum Startbildschirm" und die
Zurück-Taste gibt es `container.systemActions.goHome()` (führt `GLOBAL_ACTION_HOME` des Dienstes aus,
`false` ohne Dienst, dann ENF-18).

**Verdrahtung Plan 04.** `AppContainer.createEngine()` ruft
`DefaultEnforcementEngine.restore(...)`; verdrahtet, sobald die Klasse existiert.

### Grenzen / nicht ausgeführt

- Echte Latenzmessung des Overlays (ENF-05), Verhalten bei herstellerseitigem Prozessabbruch,
  100-Wechsel-Protokoll und Neustart am echten Gerät: manuell, Plan 10.
- Zustellung von `BOOT_COMPLETED` durch das echte System nach Neustart (nur per `adb root` geprüft).
- Fensterliste/Splitscreen/PiP (MEAS-03, F4): ohne Fenstertyp nicht unterscheidbar, unverändert
  Restlücke.
