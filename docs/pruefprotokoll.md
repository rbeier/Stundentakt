# Prüfprotokoll — Abnahme und Release (Plan 10)

> Stand: 2026-12-22 · Basis-Commit: `79ba60ef0edc114fc12a5685cdaa718fc339b563` · App-Version: `0.1.0` (`versionCode = 1`)
>
> **Ehrlichkeitshinweis:** Automatisierte Prüfungen in Abschnitt 2 wurden auf diesem Rechner tatsächlich ausgeführt und wörtlich dokumentiert. Alle Prüfpunkte in Abschnitt 1, die ein physisches Zielgerät, einen echten Anruf, einen Neustart oder 24 h Laufzeit erfordern, sind **offen** und enthalten Platzhalter — es wurden keine Geräte- oder Langzeitmesswerte erfunden.

---

## 1. Manuelle Prüfschritte (Zielgerät / Langzeitlauf)

Alle Schritte sind einmal vollständig auf dem Zielgerät zu durchlaufen.

### M01 — Overlay über echter Fremd-App, Latenz gestoppt (E2, ENF-05, ENF-10, ENF-11, ENF-12, ENF-15, ENF-16)
- **Vorbereitung:** Bedienungshilfen-Dienst und Overlay-Berechtigung sind erteilt. Ein aktiver Plan mit 1 min Kontingent und einer installierten Fremd-App (z. B. Instagram) ist angelegt und vollständig erschöpft.
- **Schritte:**
  1. Fremd-App vom Startbildschirm öffnen; Zeit zwischen Sichtbarwerden des App-Icons/Starts und vollständig deckendem Overlay stoppen.
  2. Versuchen, Inhalte der Fremd-App durch das Overlay zu berühren oder zu scrollen.
  3. Prüfen, dass Planname, Zeitpunkt/Wartedauer und die Schaltfläche „Zum Startbildschirm“ angezeigt werden (kein „noch 5 Minuten“-Knopf, keine Bearbeitungsfunktion).
  4. Zurück-Taste bzw. Zurück-Geste betätigen.
  5. Fremd-App erneut öffnen und „Zum Startbildschirm“ tippen.
  6. Vorgang 10× (bzw. für E2 bis zu 100×) wiederholen; bei erneuter Öffnung < 2 s auf Flackern achten (ENF-19).
  7. Über den Aufgabenwechsler zu einer anderen App wechseln und prüfen, dass das Overlay verschwindet.
- **Erwartetes Ergebnis:** Overlay erscheint in unter 1 s (E2: mind. 99/100 Versuche), verdeckt die App vollständig, lässt keine Berührungen durch. Zurück-Taste und „Zum Startbildschirm“ führen zum Launcher, ohne dass die Fremd-App dauerhaft unbedeckt bleibt.
- **Protokoll:** Datum: `____-__-__` · Gerät: `____________` · Android-Version: `____` · Status: `OFFEN` · Gemessene Latenz (Median / Max): `____ / ____ ms` · Notiz: `____________`

### M02 — Eingehender Anruf bei sichtbarem Overlay, Notruf (ENF-17)
- **Vorbereitung:** Blockier-Overlay ist über einer erschöpften Fremd-App sichtbar. Zweites Telefon für Testanruf verfügbar.
- **Schritte:**
  1. Bei sichtbarem Overlay einen regulären eingehenden Anruf auslösen.
  2. Prüfen, dass der Anrufbildschirm sichtbar ist und der Anruf angenommen werden kann.
  3. Während des Gesprächs prüfen, dass das Overlay entfernt bleibt; nach Auflegen prüfen, ob es über der gesperrten App wieder erscheint.
  4. (Ohne echte Notrufverbindung) prüfen, dass Statusleiste und Telefon-App/Notruf-Einstieg vom Sperrbildschirm aus ungehindert erreichbar sind.
- **Erwartetes Ergebnis:** Anruf und Notruf-Einstieg werden durch das Overlay zu keinem Zeitpunkt behindert; `AudioManager.OnModeChangedListener` entfernt das Overlay bei Klingeln/Gespräch.
- **Protokoll:** Datum: `____-__-__` · Gerät: `____________` · Android-Version: `____` · Status: `OFFEN` · Notiz: `____________`

### M03 — Geteilter Bildschirm und Bild-im-Bild (MEAS-03, Plan 00 F4)
- **Vorbereitung:** Aktiver Plan mit Restkontingent für eine App, die Splitscreen/PiP unterstützt (z. B. Browser/Video-App).
- **Schritte:**
  1. Überwachte App im Splitscreen zusammen mit einer nicht überwachten App öffnen.
  2. Fokus auf die nicht überwachte App legen und beobachten, ob Verbrauch ansteigt.
  3. Video-App in den Bild-im-Bild-Modus wechseln und eine andere App im Vordergrund nutzen.
  4. Prüfen, wie `TYPE_WINDOW_STATE_CHANGED` das Verhalten steuert (auch als Nachtrag für `docs/messungen/vordergrunderkennung.md` F4).
- **Erwartetes Ergebnis:** Verhalten dokumentiert; Fokus auf nicht überwachter App führt idealerweise zu keinem Verbrauch (bekannte Lücke ohne Fenstertyp gemäß Plan 05).
- **Protokoll:** Datum: `____-__-__` · Gerät: `____________` · Android-Version: `____` · Status: `OFFEN` · Notiz: `____________`

### M04 — Gerät neu starten mit angefangenem Kontingent (E3, ROB-01 bis ROB-04, Plan 00 F8)
- **Vorbereitung:** Aktiver Plan mit 5 min Kontingent; 2 min davon verbraucht (3 min Rest). Dienst ist aktiviert.
- **Schritte:**
  1. Restkontingent in der Übersicht notieren.
  2. Gerät vollständig neu starten.
  3. Nach dem Entsperren Stundentakt öffnen (ohne vorher manuell den Dienst neu zu aktivieren).
  4. Restkontingent prüfen und überwachte App öffnen.
  5. Restkontingent nach 1 min Nutzung erneut prüfen; Zeit zwischen `BOOT_COMPLETED` und Dienstbindung notieren (F8).
- **Erwartetes Ergebnis:** Restkontingent bleibt bei ca. 3 min (max. 15 s Verlust bei Nutzung unmittelbar vor Shutdown). Bedienungshilfen-Dienst wird automatisch vom System gebunden; Durchsetzung greift ohne Nutzerzutun.
- **Protokoll:** Datum: `____-__-__` · Gerät: `____________` · Android-Version: `____` · Status: `OFFEN` · Notiz: `____________`

### M05 — Systemzeit vor und zurück stellen inkl. Fenstergrenze (ROB-10 bis ROB-15, MEAS-10 bis MEAS-12)
- **Vorbereitung:** Festes 1-h-Fenster, Kontingent 2 min. Automatische Uhrzeit in den Systemeinstellungen deaktivieren.
- **Schritte:**
  1. Kontingent vollständig verbrauchen (Plan erschöpft, Overlay aktiv).
  2. Systemzeit um 1 h zurückstellen und überwachte App öffnen.
  3. Systemzeit um 2 h zurückstellen und prüfen, ob Verbrauch sinkt oder Sperre verschwindet.
  4. Systemzeit auf den Beginn des nächsten festen Fensters + 5 min vorstellen (z. B. 10:05 → 11:05) und prüfen, dass das Fenster regulär wechselt und das Overlay verschwindet.
  5. Systemzeit wieder zurück über die Fenstergrenze stellen (11:05 → 10:05) und prüfen, dass das abgeschlossene Fenster nicht wiederauflebt (ROB-15).
  6. Automatische Uhrzeit wieder einschalten.
- **Erwartetes Ergebnis:** Zurückstellen hebt keine Sperre auf und verringert keinen Verbrauch. Vorstellen über die Grenze erzeugt kein doppeltes Kontingent innerhalb derselben realen Stunde.
- **Protokoll:** Datum: `____-__-__` · Gerät: `____________` · Android-Version: `____` · Status: `OFFEN` · Notiz: `____________`

### M06 — Bedienungshilfen- und Overlay-Berechtigung entziehen und wieder erteilen (ENF-06, ENF-18, ONB-04, ONB-10, ONB-11)
- **Vorbereitung:** App vollständig eingerichtet, mindestens ein aktiver Plan vorhanden, Durchsetzung aktiv.
- **Schritte:**
  1. In den Systemeinstellungen die Bedienungshilfen-Berechtigung entziehen.
  2. Zurück zu Stundentakt wechseln: prüfen, dass binnen 2 s eine Warnkarte erscheint und alle Pläne als „Nicht durchgesetzt“ markiert sind.
  3. Über den Link in der Warnkarte Bedienungshilfen wieder aktivieren; Rückkehr prüfen (ohne App-Neustart).
  4. Overlay-Berechtigung entziehen und zurückkehren: prüfen, dass die Warnkarte für fehlendes Overlay erscheint.
  5. Erschöpfte App öffnen: prüfen, dass der Rückfall auf den Startbildschirm greift (ENF-18).
  6. Overlay-Berechtigung wieder erteilen; Rückkehr prüfen.
- **Erwartetes Ergebnis:** Kein stiller Ausfall; Status aktualisiert sich ohne Neustart; ohne Overlay-Berechtigung erfolgt Fallback zum Startbildschirm.
- **Protokoll:** Datum: `____-__-__` · Gerät: `____________` · Android-Version: `____` · Status: `OFFEN` · Notiz: `____________`

### M07 — Flugmodus: volle Funktion (PRIV-01, PRIV-02)
- **Vorbereitung:** WLAN und Mobilfunk aus (Flugmodus aktiv).
- **Schritte:**
  1. Plan anlegen, bearbeiten (mit Reibung), pausieren, löschen.
  2. Überwachte App nutzen, Vorwarnung beobachten, Kontingent erschöpfen, Blockier-Overlay prüfen.
  3. Übersicht und Einstellungen prüfen.
- **Erwartetes Ergebnis:** Volle Funktionalität ohne jede Fehlermeldung oder Einschränkung.
- **Protokoll:** Datum: `____-__-__` · Gerät: `____________` · Android-Version: `____` · Status: `OFFEN` · Notiz: `____________`

### M08 — 24 h Normalbetrieb: Akkuverbrauch unter 1 % (E6, Plan 00 F7)
- **Vorbereitung:** Akku auf 100 % geladen, mindestens ein aktiver Plan im Alltagseinsatz.
- **Schritte:**
  1. App 24 h im normalen Alltag nutzen.
  2. In den Android-Einstellungen unter Akku-Verbrauch den Anteil von *Stundentakt* ablesen (Hintergrund + Vordergrund).
- **Erwartetes Ergebnis:** Tagesmittel unter 1 % (E6).
- **Protokoll:** Datum: `____-__-__` · Gerät: `____________` · Android-Version: `____` · Status: `OFFEN` · Gemessener Wert: `____ %` · Notiz: `____________`

### M09 — Dunkelmodus, Schriftgröße 200 %, TalkBack (UI-01, UI-06, UI-50)
- **Vorbereitung:** Aktive, pausierte und erschöpfte Pläne vorhanden.
- **Schritte:**
  1. Dunkelmodus aktivieren; Übersicht, Editor, App-Auswahl, Reibungstor, Einstellungen, Datenschutz und Blockier-Overlay prüfen (Overlay muss deckend sein).
  2. System-Schriftgröße auf 200 % stellen; alle Bildschirme inklusive Overlay prüfen (kein abgeschnittener Text, keine Überlappung, Schaltflächen mind. 48 dp erreichbar).
  3. TalkBack aktivieren; Plan anlegen, App auswählen, Reibungstor starten und Abbrechen ohne Sicht durchführen.
- **Erwartetes Ergebnis:** Kontrast, Skalierung bis 200 % und vollständige TalkBack-Bedienbarkeit auf allen Bildschirmen und im Overlay.
- **Protokoll:** Datum: `____-__-__` · Gerät: `____________` · Android-Version: `____` · Status: `OFFEN` · Notiz: `____________`

### M10 — Überwachte App deinstallieren und neu installieren (PLAN-14)
- **Vorbereitung:** Eine Test-App ist in einem aktiven Plan gespeichert.
- **Schritte:**
  1. Test-App deinstallieren.
  2. Übersicht, Plan-Editor und App-Auswahl in Stundentakt prüfen.
  3. Test-App neu installieren.
  4. Prüfen, ob der Plan weiter für diese App greift (inkl. Sperre bei erschöpftem Kontingent).
- **Erwartetes Ergebnis:** Deinstallierte App bleibt im Plan erhalten und wird ausgegraut mit „(deinstalliert)“ dargestellt; nach Neuinstallation wird sie ohne erneutes Hinzufügen wieder überwacht.
- **Protokoll:** Datum: `____-__-__` · Gerät: `____________` · Android-Version: `____` · Status: `OFFEN` · Notiz: `____________`

### M11 — Plan „Social Media: 5 Min je Stunde, Instagram + TikTok“ in unter 60 s anlegen (E1)
- **Vorbereitung:** Stundentakt geöffnet (leere Übersicht oder nach Onboarding). Instagram und TikTok (oder zwei Ersatz-Apps) sind installiert.
- **Schritte:**
  1. Stoppuhr starten, „Plan hinzufügen“ tippen.
  2. Name „Social Media“ eingeben, Instagram + TikTok wählen, Festes Fenster 1 h, Kontingent 5 min, „Immer“ belassen.
  3. Speichern tippen; Stoppuhr stoppen.
- **Erwartetes Ergebnis:** Anlage reibungsfrei und in unter 60 s abgeschlossen (E1); Zusammenfassung lautet sinngemäß „Instagram und TikTok: zusammen 5 Minuten je voller Stunde, gilt immer.“
- **Protokoll:** Datum: `____-__-__` · Gerät: `____________` · Android-Version: `____` · Status: `OFFEN` · Gemessene Zeit: `____ s` · Notiz: `____________`

### M12 — Reibung mit 90 s Wartezeit / Begründungstext (E4, FRI-10 bis FRI-24, FRI-30 bis FRI-34) + App-Datenverzeichnis prüfen (PRIV-22, PRIV-23)
- **Vorbereitung:** Aktiver Plan vorhanden. Debug-Build oder gerootetes Gerät für Datenverzeichnis-Inspektion (`adb shell run-as de.stundentakt ...`) für den Begründungstest.
- **Schritte:**
  1. Plan pausieren → prüfen, dass das Vollbild-Reibungstor mit zwei gleichwertigen Optionen (Warten / Begründen) erscheint.
  2. Weg „Warten“ wählen: prüfen, dass Countdown bei 90 s startet und Bildschirm an bleibt (`keepScreenOn`). Bei ca. 60 s zum Startbildschirm wechseln und zurückkehren → Countdown steht wieder bei 90 s (FRI-12).
  3. 90 s komplett abwarten → Pausierung wird ausgeführt; danach innerhalb von 5 min ein zweites Feld desselben Plans ohne erneute Reibung ändern (FRI-30). App in den Hintergrund schicken und zurückkehren → erneute Reibung nötig (FRI-32).
  4. Weg „Begründen“ wählen: testen, dass Einfügen aus der Zwischenablage und Tastaturvorschläge deaktiviert sind (FRI-22). Einen eindeutigen Suchbegriff (z. B. `STUNDENTAKT_TEST_MARKER_9482`) in eine 120-Zeichen-Begründung mit ≥ 15 Wörtern einbauen und bestätigen.
  5. App-Datenverzeichnis (`databases/`, `files/datastore/`, `shared_prefs/`, `cache/`) nach `STUNDENTAKT_TEST_MARKER_9482` durchsuchen.
  6. Prüfen, dass kein Zähler für durchlaufene/abgebrochene Reibungen existiert.
- **Erwartetes Ergebnis:** Dauer ≥ 90 s oder Begründung ≥ 120 Zeichen & ≥ 15 Wörter (E4). Eindeutiger Marker kommt in keiner Datei, Datenbanktabelle, `-wal`/`-shm` oder Preference vor (PRIV-22).
- **Protokoll:** Datum: `____-__-__` · Gerät: `____________` · Android-Version: `____` · Status: `OFFEN` · Notiz: `____________`

### M13 — 24-h-Netzwerkmitschnitt als Nachweis zu PRIV-02
- **Vorbereitung:** PCAPdroid (lokales VPN-Logging) oder Router-/Proxy-Mitschnitt für das Zielgerät über 24 h aktiv; UID von Stundentakt notieren (`adb shell dumpsys package de.stundentakt | grep userId`).
- **Schritte:**
  1. Stundentakt 24 h im Normalbetrieb laufen lassen (inkl. Plananlage, Reibung, Sperre, Neustart).
  2. Mitschnitt nach UID/Prozess von Stundentakt filtern.
- **Erwartetes Ergebnis:** **0** ausgehende Verbindungen, **0** DNS-Anfragen, **0** übertragene Bytes.
- **Protokoll:** Datum: `____-__-__` · Gerät: `____________` · Android-Version: `____` · Status: `OFFEN` · Werkzeug: `____________` · Ausgehende Pakete: `____` · Notiz: `____________`

### M14 — `adb backup` liefert keine App-Daten (`allowBackup="false"`, `dataExtractionRules`, PRIV-12)
- **Vorbereitung:** Mindestens ein Plan ist angelegt. USB-Debugging aktiv.
- **Schritte:**
  1. `adb backup -f stundentakt-backup.ab -noapk de.stundentakt` ausführen und am Gerät bestätigen.
  2. Dateigröße und Inhalt von `stundentakt-backup.ab` prüfen (z. B. `dd if=stundentakt-backup.ab bs=24 skip=1 | python3 -c "import sys,zlib; print(zlib.decompress(sys.stdin.buffer.read()))"`).
  3. Prüfen, dass `adb shell dumpsys package de.stundentakt | grep -i backup` `ALLOW_BACKUP` nicht setzt.
  4. Temporäre Datei `stundentakt-backup.ab` danach löschen.
- **Erwartetes Ergebnis:** Backup-Archiv enthält keine App-Daten (leeres Payload bzw. abgelehnt durch `allowBackup="false"` und `data_extraction_rules.xml`).
- **Protokoll:** Datum: `____-__-__` · Gerät: `____________` · Android-Version: `____` · Status: `OFFEN` · Notiz: `____________`

### M15 — 100 App-Wechsel (Plan 05 / Plan 00 F1) & Ereignisreihenfolge (F6)
- **Vorbereitung:** Bedienungshilfen-Dienst aktiv, Testplan mit überwachter App.
- **Schritte:**
  1. 100 Wechsel *weg* von einer überwachten App durchführen (aufgeschlüsselt: Launcher, Aufgabenwechsler, Benachrichtigung, Zurück-Geste).
  2. Prüfen, ob die Sitzung jeweils sofort endet (kein weiterlaufender Verbrauch).
  3. Bildschirm sperren, einschalten (`SCREEN_ON`), entsperren (`USER_PRESENT`) und erstes `WINDOW_STATE_CHANGED` beobachten (F6).
  4. Ergebnisse zusätzlich in `docs/messungen/vordergrunderkennung.md` nachtragen.
- **Erwartetes Ergebnis:** Zuverlässige Erkennung aller Wechsel; fehlende Ereignisse dokumentiert.
- **Protokoll:** Datum: `____-__-__` · Gerät: `____________` · Android-Version: `____` · Status: `OFFEN` · Fehlereignisse: `___ / 100` · Notiz: `____________`

### M16 — Echte `BOOT_COMPLETED`-Zustellung nach Neustart (`exported="false"`, Plan 05)
- **Vorbereitung:** `BootReceiver` ist im Manifest mit `android:exported="false"` registriert. Ein Nutzungssegment älter als 24 h (oder Testzustand) liegt vor.
- **Schritte:**
  1. Gerät normal neu starten (kein `adb root` + `am broadcast`).
  2. Prüfen, ob die App bzw. der `BootReceiver` durch den echten System-Boot angestoßen wurde (Zustand wiederhergestellt, ggf. Bereinigung ausgeführt).
- **Erwartetes Ergebnis:** System liefert `BOOT_COMPLETED` trotz `android:exported="false"` zuverlässig zu. Falls das Hersteller-ROM dies verweigert: Befund anlegen und `exported="true"` + Eintrag in `build-config/allowed-exported.txt` prüfen.
- **Protokoll:** Datum: `____-__-__` · Gerät: `____________` · Android-Version: `____` · Status: `OFFEN` · Notiz: `____________`

### M17 — Statusleisten-Insets, Gestennavigation und Overlay-Klassenname im Accessibility-Event (Plan 06, ENF-16, ENF-17, UI-04)
- **Vorbereitung:** Gerät mit sichtbarer Statusleiste (ggf. Notch/Display-Cutout) und Gestennavigation. Blockier-Overlay wird über einer erschöpften App angezeigt.
- **Schritte:**
  1. Prüfen, dass Statusleiste (Uhrzeit, Benachrichtigungssymbole) und Navigationsleiste/-geste vollständig frei und bedienbar bleiben.
  2. Bei sichtbarem Overlay mit `adb shell dumpsys window` prüfen, dass das Fenster die Insets respektiert und nicht unter der Statusleiste verschwindet oder sie überdeckt.
  3. Prüfen, dass das Anzeigen des Overlays keinen falschen `ForegroundChanged`-Wechsel auslöst, der es sofort wieder schließt (Klassenname des Overlay-Events endet nicht auf `Activity`, `ForegroundEventFilter` liefert `Ignore`).
- **Erwartetes Ergebnis:** Statusleiste und Gestennavigation bleiben frei; Overlay schließt sich nicht selbst.
- **Protokoll:** Datum: `____-__-__` · Gerät: `____________` · Android-Version: `____` · Status: `OFFEN` · Notiz: `____________`

### M18 — 25 Stunden nach Nutzung: kein Segment mehr in der Datenbank (PRIV-20, PRIV-21)
- **Vorbereitung:** Debug-Build mit Zugriff auf `usage_segment` (`sqlite3`).
- **Schritte:**
  1. Überwachte App kurz nutzen; prüfen, dass in `usage_segment` nur `planId` (kein Paketname) gespeichert wird.
  2. 25 h warten (App normal weiterlaufen lassen bzw. danach öffnen).
  3. Tabelle `usage_segment` prüfen.
- **Erwartetes Ergebnis:** Kein Segment dieser Nutzung mehr vorhanden.
- **Protokoll:** Datum: `____-__-__` · Gerät: `____________` · Android-Version: `____` · Status: `OFFEN` · Notiz: `____________`

### M19 — Prozessabbruch (`adb shell am force-stop`) während laufender Sitzung (MEAS-05, ROB-20)
- **Vorbereitung:** Aktiver Plan mit 5 min Kontingent; überwachte App seit ca. 60 s im Vordergrund.
- **Schritte:**
  1. `adb shell am force-stop de.stundentakt` ausführen.
  2. Hinweis: Auf Stock-Android deaktiviert `force-stop` u. U. die Bindung bis zum nächsten Systemereignis/Entsperren/App-Start — Verhalten genau beobachten.
  3. Blockierte/überwachte App öffnen und Verbrauch in Stundentakt prüfen.
- **Erwartetes Ergebnis:** Höchstens 15 s Verbrauch verloren; Wiederherstellung aus der Datenbank vollständig.
- **Protokoll:** Datum: `____-__-__` · Gerät: `____________` · Android-Version: `____` · Status: `OFFEN` · Notiz: `____________`

### M20 — Material-You-Farbwechsel & Akku-Optimierungshinweis (UI-01, ONB-12, ROB-21)
- **Vorbereitung:** Zielgerät (und ggf. Gerät eines OEMs aus `BatteryHintPolicy`, z. B. Xiaomi/Samsung/OnePlus).
- **Schritte:**
  1. Systemhintergrund wechseln → prüfen, dass das Farbschema der App nachzieht.
  2. Auf einem OEM-Gerät aus `BatteryHintPolicy` prüfen, ob der einmalige Hinweis zur Akku-Optimierung erscheint und die passende Systemeinstellung öffnet.
- **Erwartetes Ergebnis:** Dynamische Farben folgen dem System; Akku-Hinweis erscheint einmalig auf unterstützten OEM-Geräten.
- **Protokoll:** Datum: `____-__-__` · Gerät: `____________` · Android-Version: `____` · Status: `OFFEN` · Notiz: `____________`

### M21 — Vollständiger CI-Durchlauf auf frischer Maschine / frischem Klon (Plan 01, Plan 10)
- **Vorbereitung:** GitHub-Repository oder frischer Klon ohne Gradle-Cache.
- **Schritte:**
  1. GitHub-Actions-Workflow `.github/workflows/ci.yml` (`assembleRelease`, `check`, `pixel8api37DebugAndroidTest`) auf einem frischen Runner ausführen.
- **Erwartetes Ergebnis:** Alle Jobs grün.
- **Protokoll:** Datum: `____-__-__` · Runner/Maschine: `____________` · Commit: `____________` · Status: `OFFEN` · Notiz: `____________`

---

## 2. Ausgeführte automatisierte Nachweise

### 2.1 `aapt dump permissions` und `aapt dump badging` der Release-APK (E5, PERM-01, PRIV-10, PRIV-11)

- Tool: `/Users/robin.beier/Library/Android/sdk/build-tools/36.0.0/aapt` (`Android Asset Packaging Tool, v0.2-13193326`)
- Artefakt: `app/build/outputs/apk/release/app-release-unsigned.apk` (`3006454` Bytes / `2.9M`)

Wörtliche Ausgabe von `aapt dump permissions`:
```text
package: de.stundentakt
uses-permission: name='android.permission.SYSTEM_ALERT_WINDOW'
uses-permission: name='android.permission.RECEIVE_BOOT_COMPLETED'
uses-permission: name='android.permission.POST_NOTIFICATIONS'
```

Prüfung **E5**: Keine `INTERNET`-Berechtigung, kein `ACCESS_NETWORK_STATE`, kein `QUERY_ALL_PACKAGES`, kein `PACKAGE_USAGE_STATS`, kein `READ_PHONE_STATE`, kein `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, kein `SCHEDULE_EXACT_ALARM`. `BIND_ACCESSIBILITY_SERVICE` steht technisch korrekt als `android:permission` am `<service>` (nicht als `<uses-permission>`).

Wörtliche Ausgabe von `aapt dump badging`:
```text
package: name='de.stundentakt' versionCode='1' versionName='0.1.0' platformBuildVersionName='17' platformBuildVersionCode='37' compileSdkVersion='37' compileSdkVersionCodename='17'
sdkVersion:'31'
targetSdkVersion:'37'
uses-permission: name='android.permission.SYSTEM_ALERT_WINDOW'
uses-permission: name='android.permission.RECEIVE_BOOT_COMPLETED'
uses-permission: name='android.permission.POST_NOTIFICATIONS'
application-label:'Stundentakt'
application-label-af:'Stundentakt'
[... identisch 'Stundentakt' für alle von AndroidX mitgelieferten Locales ...]
application: label='Stundentakt' icon=''
launchable-activity: name='de.stundentakt.ui.MainActivity'  label='' icon=''
uses-library-not-required:'androidx.window.extensions'
uses-library-not-required:'androidx.window.sidecar'
feature-group: label=''
  uses-feature: name='android.hardware.faketouch'
  uses-implied-feature: name='android.hardware.faketouch' reason='default feature for all apps'
provides-component:'accessibility'
main
other-receivers
other-services
supports-screens: 'small' 'normal' 'large' 'xlarge'
supports-any-density: 'true'
locales: '--_--' 'af' 'am' 'ar' 'as' 'az' 'be' 'bg' 'bn' 'bs' 'ca' 'cs' 'da' 'de' 'el' 'en' 'en-AU' 'en-CA' 'en-GB' 'en-IN' 'en-XC' 'es' 'es-US' 'et' 'eu' 'fa' 'fi' 'fr' 'fr-CA' 'gl' 'gu' 'hi' 'hr' 'hu' 'hy' 'in' 'is' 'it' 'iw' 'ja' 'ka' 'kk' 'km' 'kn' 'ko' 'ky' 'lo' 'lt' 'lv' 'mk' 'ml' 'mn' 'mr' 'ms' 'my' 'nb' 'ne' 'nl' 'or' 'pa' 'pl' 'pt' 'pt-BR' 'pt-PT' 'ro' 'ru' 'si' 'sk' 'sl' 'sq' 'sr' 'sr-Latn' 'sv' 'sw' 'ta' 'te' 'th' 'tl' 'tr' 'uk' 'ur' 'uz' 'vi' 'zh-CN' 'zh-HK' 'zh-TW' 'zu'
densities: '160'
native-code: 'arm64-v8a' 'armeabi-v7a' 'x86' 'x86_64'
```

*(Hinweis: `application: label='Stundentakt' icon=''` — siehe Befund B05.)*

### 2.2 Reproduzierbarer Release-Build (ARC-40)

Zwei aufeinanderfolgende `./gradlew clean assembleRelease --console=plain`-Läufe (Build 1: 49 s, Build 2: 57 s, beide `BUILD SUCCESSFUL`) auf demselben Checkout (`79ba60e`):

```text
3c21a4e0c73e4ae94a584caa1827b79f10e53741658879f1c39ee06e6238c7a9  build-1/app-release-unsigned.apk
3c21a4e0c73e4ae94a584caa1827b79f10e53741658879f1c39ee06e6238c7a9  build-2/app-release-unsigned.apk
```

- **Ergebnis:** **Identisch** (bit-für-bit reproduzierbar, SHA-256 stimmt überein).
- **Hinweis zu `META-INF/version-control-info.textproto`:** Der Kommentar in `app/build.gradle.kts` erwähnt „keine VCS-Info im APK“, tatsächlich enthält die APK jedoch `META-INF/version-control-info.textproto` (AGP-Standard `vcsInfo.include = true`, Inhalt: `system: GIT`, `revision: "79ba60ef0edc114fc12a5685cdaa718fc339b563"`). Bei gleichem Commit bleibt der Build reproduzierbar; siehe Befund B06.

### 2.3 Ergebnis von `./gradlew check --console=plain`

Ausgeführt nach den beiden Release-Builds (`BUILD SUCCESSFUL in 39s`):

| Prüfung / Task | Ergebnis | Details |
|---|---|---|
| `:app:checkManifestPermissions` | BESTANDEN | Gemergtes Release-Manifest entspricht exakt `build-config/allowed-permissions.txt` |
| `:app:checkExportedComponents` | BESTANDEN | Exportiert sind nur `MainActivity` und `StundentaktAccessibilityService` (`build-config/allowed-exported.txt`) |
| `:build-logic:check` (inkl. Negativtests) | BESTANDEN | 1 Suite, 6 Tests, 0 Fehler, 0 übersprungen |
| `:app:testDebugUnitTest` (JVM + Robolectric + Compose + `ForbiddenAccessTest` + `NoDestructiveMigrationTest` + `PrivacyManifestSyncTest`) | BESTANDEN | 48 Suites, 357 Tests, 0 Fehler, 0 übersprungen |
| `:app:verifyDomainCoverage` | BESTANDEN | `de.stundentakt.domain` Zweigabdeckung: **95,51 %** (`170/178`, Schwelle `>= 90 %`) |
| `:app:jacocoUnitTestReport` | ERSTELLT | `domain`: Instructions `2282/2307` (98,92 %), Lines `270/271` (99,63 %), Methods `108/110` (98,18 %), Classes `26/26` (100,00 %); Gesamt: Branches `495/1881` (26,32 %), Lines `823/5029` (16,37 %) |
| `:app:lint` (`lintDebug`) | BESTANDEN | **0 Fehler**, **22 Warnungen** (`GradleDependency`: 1, `NewerVersionAvailable`: 2, `LocalContextResourcesRead`: 4, `PluralsCandidate`: 7, `UnusedResources`: 2, `MissingApplicationIcon`: 1, `ViewConstructor`: 1, `UseKtx`: 4) |

*(Hinweis: Instrumentierte Tests via `./gradlew pixel8api37DebugAndroidTest` wurden in diesem Plan-10-Lauf nicht erneut gestartet; ihre Ergebnisse sind in den Plänen 01, 03, 05 und 06 dokumentiert.)*

### 2.4 Statische Quellcode-Prüfungen

| Prüfung | Ergebnis |
|---|---|
| `android.util.Log` in `app/src/main/kotlin/` | 0 Treffer (zusätzlich entfernt `proguard-rules.pro` alle `Log.*`-Aufrufe im Release) |
| `System.currentTimeMillis` in `app/src/main/kotlin/` | Nur in `data/SystemClock.kt` (und Kommentar in `domain/Clock.kt`) |
| `Thread.sleep` in `app/src/test/` und `app/src/androidTest/` | 0 Treffer (nur Kommentar in `OverlayWindowDeviceTest.kt`) |
| `android.*` / `androidx.*` in `domain/` | 0 Treffer |
| `de.stundentakt.ui` in `enforcement/` | 0 Treffer |
| DE/EN-Stringparität (`values/` vs. `values-en/`) | 100 %: `strings.xml` (1/1), `strings_overlay.xml` (12/12), `friction_strings.xml` (12/12), `ui_strings.xml` (122/122), `onboarding_settings_strings.xml` (129/129) |

---

## 3. Erfolgskriterien E1–E6 (`00-vision-und-scope.md`)

| ID | Kriterium | Status | Beleg / nächster Schritt |
|---|---|---|---|
| **E1** | Plan „Social Media: 5 Min je Stunde, Instagram + TikTok“ in < 60 s anlegen | teilweise (UI automatisiert, Zeitmessung offen) | Ablauf in `EditorScreenTest` & `AppCatalogAndPickerTest` grün; Stoppuhr-Messung am Zielgerät: **M11** |
| **E2** | Sperre innerhalb 1 s in ≥ 99/100 Versuchen | offen (manuelles Gerät) | Engine- und Overlay-Tests grün (`EnforcementEngineTest`, `OverlayWindowDeviceTest`: 21 ms Fenstermount am Emulator); echte Latenz über Fremd-App: **M01** |
| **E3** | Neustart setzt weder Kontingente zurück noch deaktiviert Durchsetzung | teilweise (Unit/Emulator grün, Gerät offen) | `SystemClock`/`BootReceiver`/`DefaultEnforcementEngine.restore` + `SystemBindingDeviceTest`; echter Neustart: **M04** & **M16** |
| **E4** | Abschalten eines aktiven Plans dauert ≥ 90 s oder erfordert Begründungstext | umgesetzt (automatisiert), manuelle Prüfung offen | `FrictionSession`, `TimedFrictionGate`, `GatedPlanRepository`, `FrictionScreenTest`, `JustificationNotPersistedTest`; Geräte- & Datenverzeichnis-Prüfung: **M12** |
| **E5** | Installierte APK deklariert keine `INTERNET`-Berechtigung | **erfüllt (automatisiert)** | `aapt dump permissions` & `aapt dump badging` (Abschnitt 2.1), `checkManifestPermissions` (Abschnitt 2.3) |
| **E6** | Akkuverbrauch im Tagesmittel < 1 % | offen (24-h-Lauf) | 24-h-Messung am Zielgerät ausstehend: **M08** (F7 in Plan 00 fallen gelassen) |

---

## 4. Vollständige Anforderungs-Abgleichtabelle

Erfasst alle **227 eindeutigen IDs** aus `docs/requirements/00-vision-und-scope.md` bis `10-architektur-und-stack.md` (`01-glossar.md` enthält keine IDs). Statuswerte: **umgesetzt**, **teilweise**, **offen (manuelles Gerät)**, **verschoben**, **nicht umgesetzt**.

### 4.1 Vision & Erfolgskriterien (`00-vision-und-scope.md`)
| ID | Status | Nachweis / Bemerkung |
|---|---|---|
| E1 | offen (manuelles Gerät) | UI-Ablauf grün (`EditorScreenTest`); Stoppuhr am Gerät: M11 |
| E2 | offen (manuelles Gerät) | Logik/Overlay-Mount grün; Fremd-App-Latenz (≥ 99/100): M01 |
| E3 | offen (manuelles Gerät) | `BootReceiver`, `DefaultEnforcementEngine.restore`, `SystemClock`; echter Neustart: M04, M16 |
| E4 | umgesetzt | `FrictionScreen`, `FrictionSession`, `GatedPlanRepository`, `FrictionScreenTest`; Gegenprobe Gerät: M12 |
| E5 | umgesetzt | `aapt dump permissions`/`badging` (Abschnitt 2.1), `checkManifestPermissions` |
| E6 | offen (manuelles Gerät) | 24-h-Akkuverbrauchsmessung ausstehend: M08 |

### 4.2 Planmodell (`02-planmodell.md`)
| ID | Status | Nachweis / Bemerkung |
|---|---|---|
| PLAN-01 | umgesetzt | `PlanValidator`, `RoomPlanRepository.upsert`, `EditorViewModel`, `EditorScreenTest` |
| PLAN-02 | umgesetzt | `EditorViewModel.kt:324-325` (Fallback auf Anzeigenamen der ersten App) |
| PLAN-03 | umgesetzt | `Plan.enabled`, `DefaultQuotaCalculator`, `OverviewScreen` |
| PLAN-04 | umgesetzt | `GatedPlanRepository`, `FrictionCoordinator`, `EditorViewModel`, `OverviewViewModel` |
| PLAN-05 | umgesetzt | Keine künstliche Obergrenze in Room/`PlanRepository`; `LazyColumn` in `OverviewScreen` |
| PLAN-06 | umgesetzt | Keine Widgets/Kacheln/Actions/externe Änderungs-Intents; `checkExportedComponents` |
| PLAN-10 | umgesetzt | `plan_app` (1..n), gemeinsames Kontingent in `DefaultQuotaCalculator` |
| PLAN-11 | umgesetzt | `plan_app` m:n, `ConflictResolver` |
| PLAN-12 | umgesetzt | `AndroidAppCatalog.protectedPackages()` + Info-Dialog (`AppPickerScreen.kt:104-147`) |
| PLAN-13 | umgesetzt | `ACTION_MAIN`/`CATEGORY_LAUNCHER` über `<queries>` (`AppCatalog`, `AppPickerScreen`) |
| PLAN-14 | umgesetzt | Kein FK auf installierte Apps; Anzeige „(deinstalliert)“ in `OverviewScreen`/`EditorScreen`/`AppPickerScreen`; Gerätetest: M10 |
| PLAN-20 | umgesetzt | `WindowMode.FIXED` / `WindowMode.SLIDING` |
| PLAN-21 | umgesetzt | Feste Liste (15 min bis 24 h) in `PlanValidator` und `EditorScreen` |
| PLAN-22 | umgesetzt | `FixedWindowCalculator` (Ausrichtung an Mitternacht Ortszeit) |
| PLAN-23 | umgesetzt | `PlanValidator` und `EditorScreen` (Slider-Obergrenze = Fensterlänge) |
| PLAN-24 | umgesetzt | `quotaSeconds = 0`, Beschriftung „gesperrt“ (`EditorScreen`, `PlanFormatting`) |
| PLAN-25 | umgesetzt | `PlanValidator` (max. 24 h für `SLIDING`) |
| PLAN-30 | umgesetzt | Leere `activePeriods`-Liste = gilt immer (`ActivePeriodEvaluator`) |
| PLAN-31 | umgesetzt | `ActivePeriod(days, startMinuteOfDay, endMinuteOfDay)` |
| PLAN-32 | umgesetzt | Vereinigung mehrerer `ActivePeriod`-Einträge (`ActivePeriodEvaluator`) |
| PLAN-33 | umgesetzt | Bereiche über Mitternacht bezogen auf Starttag (`ActivePeriodEvaluatorTest`) |
| PLAN-34 | umgesetzt | Vorlagen in `EditorScreen`/`ActivePeriodPreset` |
| PLAN-35 | umgesetzt | `DefaultQuotaCalculator` (`exhausted` nur bei `applicable == true`) |
| PLAN-36 | umgesetzt | Verbrauch bleibt beim Verlassen der Geltungszeit erhalten (`DefaultQuotaCalculator`, `ActivePeriodEvaluatorTest`) |
| PLAN-37 | umgesetzt | Geltungszeit kürzer als Fenster zulässig; `DefaultEnforcementEngine` trennt Segmente an Grenzen |
| PLAN-38 | umgesetzt | `PlanFormatting.formatPlanSummary` nennt Geltungszeit immer (auch „gilt immer“) |
| PLAN-40 | umgesetzt | `ConflictResolver` („strengste Regel gewinnt“) |
| PLAN-41 | umgesetzt | `DefaultEnforcementEngine` rechnet Sitzungszeit allen zutreffenden Plänen an |
| PLAN-42 | umgesetzt | `ConflictResolver` wählt Plan mit spätestem `nextStatusChangeMonotonic` (`null` = unendlich) |

### 4.3 Messung und Abrechnung (`03-messung-und-abrechnung.md`)
| ID | Status | Nachweis / Bemerkung |
|---|---|---|
| MEAS-01 | umgesetzt | `DefaultEnforcementEngine` (App + Screen an + entsperrt + Plan aktiv/geltend) |
| MEAS-02 | umgesetzt | `DefaultEnforcementEngine` (`ScreenOff`, `ForegroundChanged`) |
| MEAS-03 | teilweise | Ohne Fenstertyp nicht zuverlässig erkennbar (Plan 05); Gerätetest: M03 |
| MEAS-04 | umgesetzt | Interne ms-Auflösung, Ausgabe in 1-s-Schritten (`DefaultQuotaCalculator`) |
| MEAS-05 | umgesetzt | 15-s-Sicherungstakt und Sitzungsende (`DefaultEnforcementEngine`); Gerätetest: M19 |
| MEAS-10 | umgesetzt | `Clock.monotonicMillis()` (`SystemClock.elapsedRealtime`) |
| MEAS-11 | umgesetzt | `Clock.wallClockMillis()` und `Clock.zone()` für Fenstergrenzen/Geltungszeiten |
| MEAS-12 | umgesetzt | `TimeJumpDetector` (> 5 s Abweichung → monotones Delta maßgeblich) |
| MEAS-20 | umgesetzt | `FixedWindowCalculator` (Mitternacht Ortszeit + Vielfache) |
| MEAS-21 | umgesetzt | `FixedWindowCalculator` (neues Fenster beginnt bei 0) |
| MEAS-22 | umgesetzt | Teilung an Fenstergrenze (`FixedWindowTest`, `EnforcementEngineTest`) |
| MEAS-23 | umgesetzt | `HideBlock` bei Fensterwechsel durch `Tick` (`EnforcementEngineTest`) |
| MEAS-24 | umgesetzt | `DstAndZoneTest`; bekannte Restgrenze: nicht ganzstündige Zonenwechsel (Befund B04) |
| MEAS-30 | umgesetzt | `SlidingWindowCalculator` |
| MEAS-31 | umgesetzt | Kontinuierliches Freiwerden (`SlidingWindowTest`) |
| MEAS-32 | umgesetzt | `usage_segment`, 24-h-Löschung (`RetentionCleaner`, `UsageRepositoryTest`) |
| MEAS-33 | umgesetzt | Ereignisgesteuertes `ScheduleTick` über `nextStatusChangeMonotonic` |
| MEAS-40 | umgesetzt | `remainingSeconds = max(0, quota - consumed)` |
| MEAS-41 | umgesetzt | `exhausted` bei `remainingSeconds == 0`; reale Latenz: M01 |
| MEAS-42 | umgesetzt | 60 s Vorwarnung, unter 120 s Kontingent die Hälfte (`DefaultEnforcementEngine`) |
| MEAS-43 | umgesetzt | `warned`-Menge je Plan/Fenster (im Speicher; nach Prozessneustart ggf. einmal erneut) |
| MEAS-50 | umgesetzt | `Availability.kt`, `PlanFormatting.kt` („wieder ab HH:MM“) |
| MEAS-51 | umgesetzt | `Availability.kt`, `PlanFormatting.kt` (Wartezeit gleitendes Fenster) |

### 4.4 Durchsetzung (`04-durchsetzung.md`)
| ID | Status | Nachweis / Bemerkung |
|---|---|---|
| ENF-01 | umgesetzt | `StundentaktAccessibilityService`, `accessibility_service_config.xml` (`typeWindowStateChanged`) |
| ENF-02 | umgesetzt | `canRetrieveWindowContent="false"` (`ServiceConfigurationTest`) |
| ENF-03 | umgesetzt | `ForegroundEventFilter` (Paket- & Klassennamen; Fenstertyp nicht verfügbar → ADR-Abgleich) |
| ENF-04 | umgesetzt | `SystemBroadcasts.kt` (`ACTION_SCREEN_OFF`, `ACTION_SCREEN_ON`, `ACTION_USER_PRESENT`) |
| ENF-05 | offen (manuelles Gerät) | Emulator-Mount 21 ms; echte Gesamtlantenz über Fremd-App: M01 |
| ENF-06 | umgesetzt | `EnforcementStatusMonitor`, `StatusBanner`, `OverviewScreen` („Nicht durchgesetzt“); Gerät: M06 |
| ENF-07 | umgesetzt | Rein ereignisgesteuert über `AccessibilityService`, kein Vordergrund-Polling |
| ENF-10 | umgesetzt | `ComposeOverlayWindow` mit `TYPE_APPLICATION_OVERLAY`; Gerät: M01 |
| ENF-11 | umgesetzt | Kein `FLAG_NOT_TOUCHABLE`, `PixelFormat.OPAQUE` (`OverlayPresenterContractTest`); Gerät: M01 |
| ENF-12 | umgesetzt | `BlockContent.kt` (Planname, Zeitpunkt/Dauer, „Zum Startbildschirm“) |
| ENF-13 | umgesetzt | Kein Bearbeitungs- oder Verlängerungselement (`BlockScreenTest`, `OverlayPresenterContractTest`) |
| ENF-14 | verschoben (KANN) | In Plan 06 bewusst weggelassen; Einsprung in `MainActivity`/`EditPlanEntry` (Plan 07/08) ist bereits vorbereitet (Befund B03) |
| ENF-15 | umgesetzt | Tastenereignis + `OnBackInvokedDispatcher` → `goHome()` + Schließen; Gerät: M01 |
| ENF-16 | umgesetzt | `HideBlock` bei App-Wechsel/Kontingent; Overlay-Klassenname am Gerät prüfen: M17 |
| ENF-17 | teilweise | Statusleiste/Navigationsleiste frei + `AudioManager.OnModeChangedListener` für Anrufe (kein `READ_PHONE_STATE`). Vollbild-Intent-Benachrichtigungen nur indirekt über Activity-Wechsel. Gerät: M02, M17 |
| ENF-18 | umgesetzt | Rückfall auf `goHome()` bei fehlender Overlay-Berechtigung + Hinweis in Übersicht; Gerät: M06 |
| ENF-19 | umgesetzt | Keine Compose-/Fensteranimationen im Overlay; Gerät: M01 |
| ENF-20 | umgesetzt | Vorwarnungs-Banner oben, 4 s (`OverlayBlockPresenter`). Hinweis: ohne Plannamen, da `ShowWarning` ihn nicht trägt |
| ENF-21 | umgesetzt | `FLAG_NOT_FOCUSABLE \| FLAG_NOT_TOUCHABLE \| FLAG_NOT_TOUCH_MODAL` |
| ENF-22 | teilweise | Nur **global** als `Settings.warningsEnabled` umgesetzt, nicht pro Plan (Vertrag `Plan` enthält kein Feld; Befund B02) |
| ENF-30 | umgesetzt | `ForegroundEventFilter` meldet eigene Activities als `ForegroundChanged(null)` |
| ENF-31 | umgesetzt | `DefaultEnforcementEngine` beendet Sitzung sofort bei `ShowBlock` |
| ENF-32 | umgesetzt | Kein `ShowBlock` bei ausgeschaltetem Bildschirm (`EnforcementEngineTest`) |

### 4.5 Reibung (`05-reibung.md`)
| ID | Status | Nachweis / Bemerkung |
|---|---|---|
| FRI-01 | umgesetzt | `GatedPlanRepository`, `FrictionCoordinator` (jede Änderung bestehender Pläne) |
| FRI-02 | umgesetzt | Pausieren, Fortsetzen, Löschen, Umbenennen, Apps, Kontingent, Fenster, Geltungszeiten über `GatedPlanRepository` |
| FRI-03 | umgesetzt | Neuanlage (`PlanId(0)`) reibungsfrei (`GatedRepositoriesTest`, `EditorScreenTest`) |
| FRI-04 | umgesetzt | `GatedSettingsRepository` + `SettingsChangePolicy` (`planId == null`) |
| FRI-05 | umgesetzt | Erhöhen von `frictionWaitSeconds` reibungsfrei (`SettingsScreenTest`) |
| FRI-06 | umgesetzt | Kein globales „Alle Pläne pausieren“ vorhanden |
| FRI-07 | umgesetzt | Einziger Änderungsort ist `EditorScreen`; `EditPlanEntry` öffnet direkt mit Tor |
| FRI-10 | umgesetzt | Standardwert `90` s (`Settings.frictionWaitSeconds`) |
| FRI-11 | umgesetzt | `FrictionSession` zählt nur bei Vordergrund & Bildschirm an |
| FRI-12 | umgesetzt | Rücksetzung auf volle Wartezeit bei Hintergrund/ScreenOff (`FrictionSessionTest`); Gerät: M12 |
| FRI-13 | umgesetzt | `FrictionScreen` zeigt nur Fortschritt, Änderungstext und dezentes Abbrechen |
| FRI-14 | umgesetzt | `view.keepScreenOn = true` während des Countdowns (`FrictionScreen.kt:149-151`) |
| FRI-15 | umgesetzt | Einstellbar 30 s bis 10 min (`SettingsViewModel`) |
| FRI-20 | umgesetzt | Standardwert `120` Zeichen, einstellbar 60 bis 500 (`SettingsViewModel`) |
| FRI-21 | umgesetzt | Text nur in Compose-`remember`, nie persistiert/geloggt (`JustificationNotPersistedTest`); Gerät: M12 |
| FRI-22 | umgesetzt | `NoMenuTextToolbar`, `isPasteShortcut`, `NoSuggestionsInterceptor`, `PasteGuard` (`PasteGuardTest`) |
| FRI-23 | umgesetzt | `JustificationRules`: mind. 15 Wörter (`\s+`-getrennt), keine Inhaltsbewertung |
| FRI-24 | umgesetzt | Dezenter Zähler in `FrictionScreen` |
| FRI-30 | umgesetzt | `TimedFrictionGate`, Standard 5 min (`unlockWindowSeconds = 300`) |
| FRI-31 | umgesetzt | Freigabefenster pro `PlanId` (bzw. `null` für Einstellungen) |
| FRI-32 | umgesetzt | `GateRevocation` in `StundentaktApp.onCreate()` (`GateRevocationTest`) |
| FRI-33 | umgesetzt | `UnlockWindowIndicator` in `EditorScreen` und `SettingsScreen` |
| FRI-34 | umgesetzt | Entwurf im `EditorViewModel` bleibt bei Abbruch erhalten |

### 4.6 Berechtigungen und Onboarding (`06-berechtigungen-und-onboarding.md`)
| ID | Status | Nachweis / Bemerkung |
|---|---|---|
| PERM-01 | umgesetzt | `aapt dump permissions`: exakt 3 `<uses-permission>`; `BIND_ACCESSIBILITY_SERVICE` am `<service>` |
| PERM-02 | umgesetzt | `INTERNET` & `ACCESS_NETWORK_STATE` nicht deklariert + `tools:node="remove"` |
| PERM-03 | umgesetzt | `<queries>` mit `CATEGORY_LAUNCHER`, kein `QUERY_ALL_PACKAGES` |
| PERM-04 | umgesetzt | Kein `PACKAGE_USAGE_STATS` |
| PERM-05 | umgesetzt | Kein Device Admin / Device Owner |
| PERM-06 | umgesetzt | Kein Foreground Service |
| ONB-01 | umgesetzt | `OnboardingScreen` (3 Schritte, Erklärung vor Anfrage, `OnboardingScreenTest`) |
| ONB-02 | umgesetzt | Einzelne Erklärung je Berechtigung in `OnboardingScreen` |
| ONB-03 | umgesetzt | Datenschutzbox: kein Konto nötig, kein Internetzugriff oder Datenversand, kein Lesen von Bildschirminhalten (`OnboardingScreenTest`) |
| ONB-04 | umgesetzt | `SystemSettingsIntents`, `MainActivity.onResume()` → `statusMonitor.refresh()`; Gerät: M06 |
| ONB-05 | umgesetzt | Überspringbar und in `SettingsScreen` erneut aufrufbar |
| ONB-06 | umgesetzt | Führt ohne Pläne direkt in den Plan-Editor |
| ONB-10 | umgesetzt | `OverviewStatusHeader` / `StatusBanner` ganz oben mit Direktlink |
| ONB-11 | umgesetzt | Alle Pläne bei `!enforcementStatus.enforcing` als „Nicht durchgesetzt“ markiert |
| ONB-12 | umgesetzt | `BatteryHintPolicy` (18 OEM-Kennungen) + einmaliger Hinweis; Gerät: M20 |

### 4.7 Datenschutz (`07-datenschutz.md`)
| ID | Status | Nachweis / Bemerkung |
|---|---|---|
| PRIV-01 | umgesetzt | Keine Netzwerkberechtigung, keine Netzwerk-Abhängigkeit; Flugmodus: M07 |
| PRIV-02 | offen (manuelles Gerät) | Technisch ausgeschlossen durch fehlende `INTERNET`-Berechtigung; 24-h-Mitschnitt ausstehend: M13 |
| PRIV-03 | umgesetzt | Keine Konten, keine Geräte-IDs, keine Analytics/Crash-Reporter |
| PRIV-10 | umgesetzt | `tools:node="remove"` für `INTERNET` und `ACCESS_NETWORK_STATE` in `AndroidManifest.xml` |
| PRIV-11 | umgesetzt | `checkManifestPermissions` im Build (`build-config/allowed-permissions.txt`) |
| PRIV-12 | umgesetzt | `allowBackup="false"` und `data_extraction_rules.xml`; `adb backup`-Gegenprobe: M14 |
| PRIV-13 | umgesetzt | Keine Play Services / Firebase / Analytics in `gradle/libs.versions.toml` |
| PRIV-14 | umgesetzt | `proguard-rules.pro` (`-assumenosideeffects` für `Log.*`), zusätzlich 0 `Log.*`-Aufrufe |
| PRIV-15 | umgesetzt | `canRetrieveWindowContent="false"`, nur `typeWindowStateChanged` |
| PRIV-16 | umgesetzt | Strenger als gefordert: nur `MainActivity` und `StundentaktAccessibilityService` exportiert (`BootReceiver` ist `exported="false"`); Gegenprobe Gerät: M16 |
| PRIV-17 | umgesetzt | `ForbiddenAccessTest` grün |
| PRIV-20 | umgesetzt | `usage_segment` speichert `planId`, keinen Paketnamen (`UsageRepositoryTest`) |
| PRIV-21 | umgesetzt | `RetentionCleaner` an App-Start, stündlich und `BootReceiver`; 25-h-Probe: M18 |
| PRIV-22 | umgesetzt | Begründungstexte nie persistiert (`JustificationNotPersistedTest`); Gerät: M12 |
| PRIV-23 | umgesetzt | Kein Zähler/Log für Reibungsvorgänge |
| PRIV-24 | umgesetzt | `AppContainer.wipeAllData()` ohne Reibung (inkl. `AppFlagsRepository` und Engine-Reset) |
| PRIV-30 | umgesetzt | Nur aktuelles Fenster und heutiger Tagesverbrauch sichtbar (`consumedTodaySeconds`) |
| PRIV-31 | umgesetzt | Kein Mehrtagesverlauf, keine Diagramme, kein Export (`UsageSegmentDao`-Durchsicht in Plan 03) |
| PRIV-40 | umgesetzt | `PrivacyScreen` (DE + EN), durch `PrivacyManifestSyncTest` gegen Manifest geprüft |
| PRIV-41 | umgesetzt | GPL-3.0-or-later (`LICENSE`), reproduzierbarer Release-Build (Abschnitt 2.2); Veröffentlichung/Repo-Link: Plan 10 Offene Punkte |

### 4.8 Robustheit (`08-robustheit.md`)
| ID | Status | Nachweis / Bemerkung |
|---|---|---|
| ROB-01 | umgesetzt | `BootReceiver` (`BOOT_COMPLETED`) + automatische Systembindung; echter Neustart: M04, M16 |
| ROB-02 | umgesetzt | Persistente Segmente in Room, `DefaultEnforcementEngine.restore`; Gerät: M04 |
| ROB-03 | umgesetzt | Laufende Sitzung wird spätestens alle 15 s persistiert (`MEAS-05`) |
| ROB-04 | umgesetzt | `bootId` in jedem `UsageSegment` (`Settings.Global.BOOT_COUNT` mit Fallback) |
| ROB-10 | umgesetzt | Monotone Dauerberechnung (`SystemClock.elapsedRealtime`) |
| ROB-11 | umgesetzt | `SystemBroadcasts.kt` lauscht auf `ACTION_TIME_CHANGED` und `ACTION_TIMEZONE_CHANGED` |
| ROB-12 | umgesetzt | Doppeltes Fensterende (`FixedWindowCalculator`), späteres gewinnt |
| ROB-13 | umgesetzt | Rückwärtssprung verringert Verbrauch nicht (`TimeManipulationTest`); Gerät: M05 |
| ROB-14 | **nicht umgesetzt (Teilrest)** | Erkennung in `domain` vorhanden (`TimeJumpDetector.exceedsNoticeThreshold`), aber **kein** UI-Hinweis nach > 5 min Zeitsprung verdrahtet (Befund B01) |
| ROB-15 | umgesetzt | Rückwärtssprung über Fenstergrenze belebt altes Fenster nicht wieder (`TimeManipulationTest`); Gerät: M05 |
| ROB-20 | umgesetzt | Vollständige Rekonstruktion aus Room (`DefaultEnforcementEngine.restore`); Gerät: M19 |
| ROB-21 | umgesetzt | Einmaliger Hinweis zur Akku-Optimierung (`BatteryHintPolicy`); Gerät: M20 |
| ROB-22 | umgesetzt | Verbrauch im Speicher, asynchrone Schreibwarteschlange in `EnforcementRuntime` |
| ROB-30 | umgesetzt | Alle 7 bekannten Umgehungen in `PrivacyScreen` (inkl. App-Klone/Arbeitsprofil) |

### 4.9 Benutzeroberfläche (`09-ui.md`)
| ID | Status | Nachweis / Bemerkung |
|---|---|---|
| UI-01 | umgesetzt | `StundentaktTheme` (Material 3 dynamische Farbgebung, Hell/Dunkel nach System); Gerät: M09, M20 |
| UI-02 | umgesetzt | Kein Branding, keine Illustrationen, keine Maskottchen |
| UI-03 | umgesetzt | Keine untere Navigationsleiste |
| UI-04 | umgesetzt | `enableEdgeToEdge()`, Systemleisten-Insets; Gerät: M17 |
| UI-05 | umgesetzt | 100 % Parität Deutsch + Englisch (Abschnitt 2.4) |
| UI-06 | umgesetzt | Mind. 48 dp, Content-Descriptions, 200 %-Tests; manuelles TalkBack/200 %: M09 |
| UI-07 | umgesetzt | Keine verzögernden Animationen (insb. Overlay) |
| UI-10 | umgesetzt | `OverviewScreen` (Name, Icons, Restkontingent, Zurücksetzzeit) |
| UI-11 | umgesetzt | Erschöpfte Pläne in Fehler-Farbrolle |
| UI-12 | umgesetzt | Pausierte Pläne gedämpft und beschriftet |
| UI-13 | umgesetzt | `OverviewStatusHeader` / `StatusBanner` ganz oben |
| UI-14 | umgesetzt | FAB „Plan hinzufügen“ |
| UI-15 | umgesetzt | Leerzustand mit direktem Einstieg |
| UI-16 | umgesetzt | Heutiger Gesamtverbrauch als kleine Zeile |
| UI-17 | umgesetzt | Live-Aktualisierung bei sichtbarem Bildschirm |
| UI-18 | umgesetzt | „gilt ab …“ außerhalb der Geltungszeit (`OverviewScreen.kt:379`, `OverviewViewModel.kt:91`) |
| UI-20 | umgesetzt | Reihenfolge Name, Apps, Fenstermodus, Fensterlänge, Kontingent, Geltungszeiten |
| UI-21 | umgesetzt | Segmentschalter „Feste Uhrzeiten / Gleitend“ mit Erklärungssatz |
| UI-22 | umgesetzt | Schieberegler in 1-Min-Schritten, Obergrenze Fensterlänge, `0` = „gesperrt“ |
| UI-23 | umgesetzt | Zusammenfassung in Alltagssprache über Speichern-Knopf |
| UI-24 | umgesetzt | Reibungstor nur bei bestehendem Plan |
| UI-25 | umgesetzt | Auswahlchips (Immer · Täglich 07–20 · Werktags · Wochenende · Nachts · Benutzerdefiniert) |
| UI-26 | umgesetzt | Mehrere Geltungszeiten als Zeilenliste mit Hinzufügen/Entfernen |
| UI-30 | umgesetzt | Alphabetische Liste, Icons, Mehrfachauswahl, Suchfeld |
| UI-31 | umgesetzt | Geschützte Apps ausgeblendet (+ Info-Dialog) |
| UI-32 | umgesetzt | Hinweis „Auch in: …“ für bereits verwendete Apps |
| UI-40 | umgesetzt | Vollbild-Bildschirm (`FrictionScreen`), kein wegklickbarer Dialog |
| UI-41 | umgesetzt | Geplante Änderung im Klartext oben |
| UI-42 | umgesetzt | Zwei gleichwertige Wege (Warten / Begründen) |
| UI-43 | umgesetzt | Großer Countdown und linearer Fortschritt |
| UI-44 | umgesetzt | Textfeld mit Zeichenzähler und Einfügesperre |
| UI-45 | umgesetzt | Unauffälliger Abbrechen-Eintrag jederzeit verfügbar |
| UI-50 | umgesetzt | Vollflächig deckendes Overlay im Material-Schema; Dunkelmodus Gerät: M09 |
| UI-51 | umgesetzt | Planname, Verfügbarkeitszeit, „Zum Startbildschirm“ (optionales ENF-14 weggelassen) |
| UI-52 | umgesetzt | Keine Zählerstände/Vorwürfe/Bearbeitungselemente |
| UI-53 | umgesetzt | Live-Aktualisierung der Restzeit bei gleitendem Fenster im Overlay |
| UI-60 | umgesetzt | `SettingsScreen`: Wartezeit, Mindestzeichen, Freigabefenster, Vorwarnung, Status, Datenschutz, Alle Daten löschen, Version |
| UI-61 | umgesetzt | Änderungen über `GatedSettingsRepository` / `SettingsChangePolicy` |

### 4.10 Architektur und Technologie (`10-architektur-und-stack.md`)
| ID | Status | Nachweis / Bemerkung |
|---|---|---|
| ARC-01 | umgesetzt | `minSdk = 31` (`app/build.gradle.kts`, `aapt dump badging`) |
| ARC-02 | umgesetzt | `compileSdk = 37.1`, `targetSdk = 37` |
| ARC-03 | umgesetzt | Kotlin + Jetpack Compose + Material 3; XML nur für Manifest, Strings, Drawables, Accessibility/DataExtraction |
| ARC-10 | umgesetzt | `checkManifestPermissions` auf gemergtem Release-Manifest |
| ARC-11 | umgesetzt | Keine Netzwerk-/Telemetrie-/Werbe-/Play-Services-Abhängigkeiten |
| ARC-12 | umgesetzt | Feste Maven-Central-/Google-Maven-Versionen in `gradle/libs.versions.toml` |
| ARC-13 | umgesetzt | Minimaler Abhängigkeitsumfang (Room, DataStore, Compose, Coroutines, Core/Activity) |
| ARC-14 | umgesetzt | `checkManifestPermissions` in `build-logic/` |
| ARC-15 | umgesetzt | `checkExportedComponents` in `build-logic/` |
| ARC-16 | **nicht umgesetzt** | Kein eingecheckter Bericht über den Abhängigkeitsbaum im Repository (Befund B07) |
| ARC-17 | umgesetzt | Manuelle Verdrahtung in `AppContainer.kt` (kein DI-Framework) |
| ARC-18 | umgesetzt | Testbibliotheken nur in `testImplementation`/`androidTestImplementation` (Debug-only `kotlinx-serialization-core` gelangt nicht ins Release) |
| ARC-20 | umgesetzt | `de.stundentakt.domain` ohne Android-Imports |
| ARC-21 | umgesetzt | Zeit in `domain` ausschließlich über `Clock` |
| ARC-22 | umgesetzt | `enforcement` ohne Zugriffe auf `ui` (Overlay liegt in `enforcement.overlay`) |
| ARC-23 | umgesetzt | `DefaultEnforcementEngine` ohne Android-Abhängigkeiten |
| ARC-30 | teilweise | `plan`, `plan_app`, `active_period`, `usage_segment` vorhanden; **`window_state` bewusst weggelassen** (Befund B08 / Plan 03) |
| ARC-31 | umgesetzt | Versionierte Schemata; `NoDestructiveMigrationTest` verbietet `fallbackToDestructiveMigration` |
| ARC-32 | umgesetzt | Einstellungen in Preferences-DataStore (`DataStoreSettingsRepository`) |
| ARC-33 | umgesetzt | Asynchrone Schreibwarteschlange in `EnforcementRuntime` |
| ARC-40 | umgesetzt | Feste Versionen im Versionskatalog; bitidentischer Release-Build verifiziert (Abschnitt 2.2) |
| ARC-41 | teilweise | `LICENSE` (GPL-3.0-or-later), `metadata/de-DE/*`, `metadata/en-US/*`, `metadata/de.stundentakt.yml` aktualisiert (`commit: TODO` erst nach Release-Tag `v0.1.0` setzbar) |
| ARC-42 | umgesetzt | `isMinifyEnabled = true`, `isShrinkResources = true`, `proguard-rules.pro` |
| ARC-43 | umgesetzt | `checkManifestPermissions` und `checkExportedComponents` Teil von `check` |
| ARC-50 | umgesetzt | 10 Domain-Testsuiten (`FixedWindowTest`, `SlidingWindowTest`, `DstAndZoneTest`, `TimeManipulationTest`, `ActivePeriodEvaluatorTest`, `ConflictResolverTest`, `NextStatusChangeTest`, `PlanValidatorTest`, ...) |
| ARC-51 | umgesetzt | `PlanRepositoryTest`, `UsageRepositoryTest`, `SettingsRepositoryTest`, `MigrationTest` in `androidTest/` |
| ARC-52 | umgesetzt | Compose-UI-Tests für Reibungstor, Editor, Übersicht, Warnkarte (Robolectric + `androidTest/`) |
| ARC-53 | umgesetzt | `verifyDomainCoverage`: **95,51 %** Zweigabdeckung (`>= 90 %`) |
| ARC-54 | umgesetzt | 0 `Thread.sleep`-Aufrufe; überall `FakeClock` / virtuelle Zeit |
| ARC-55 | umgesetzt | `app/schemas/de.stundentakt.data.db.AppDatabase/1.json` eingecheckt |
| ARC-56 | umgesetzt | Handgeschriebene Fakes in allen Testpaketen, keine Mocking-Bibliothek |
| ARC-57 | umgesetzt | Gradle Managed Device `pixel8api37` in `app/build.gradle.kts` und `.github/workflows/ci.yml` |
| ARC-58 | umgesetzt | Dieses Dokument (`docs/pruefprotokoll.md`); Durchführung am Gerät ausstehend |
| OPEN-01 | offen (manuelles Gerät) | Durch `docs/messungen/vordergrunderkennung.md` (F1) nicht gemessen; konservativ 15-s-Takt in Plan 04/05 aktiv → M15 |
| OPEN-02 | **verschoben** | App-Klone und Arbeitsprofile ausdrücklich auf nach v1.0 verschoben; als bekannte Umgehung in `PrivacyScreen` (ROB-30) gelistet |
| OPEN-03 | umgesetzt | `Settings.Global.BOOT_COUNT` mit Fallback auf zufällige Kennung in privaten `SharedPreferences` (Plan 05) |

---

## 5. ADR-Abgleich (`docs/adr/0001` bis `0013`)

Bestehende ADRs werden durch Plan 10 nicht stillschweigend geändert. Abweichungen und Konkretisierungen aus der Umsetzung sind hier als Nachtragsvorschläge festgehalten:

| ADR | Status vs. gebauter Stand | Konkretisierung / Nachtragsvorschlag |
|---|---|---|
| ADR-0001 (Vertrieb über F-Droid) | konform | `LICENSE` (GPL-3.0-or-later), reproduzierbarer Release-Build (SHA-256 identisch), `metadata/de.stundentakt.yml`, `de-DE/*` und `en-US/*` vorhanden. `commit`-Feld folgt beim Release-Tag `v0.1.0`. |
| ADR-0002 (Vordergrund-Erkennung per AccessibilityService) | konform mit Präzisierung | `canRetrieveWindowContent = false`, nur `typeWindowStateChanged`. **Nachtragsvorschlag:** F3 (Systemfenster) und F1 (Wechsel *weg*) wurden noch nicht am Zielgerät gemessen (`docs/messungen/vordergrunderkennung.md`); Filterung erfolgt über Paket-/Klassennamen (`ForegroundEventFilter`), da kein Fenstertyp geliefert wird. |
| ADR-0003 (Feste und gleitende Fenster) | konform | Beide Modi umgesetzt und pro Plan wählbar (`FixedWindowCalculator`, `SlidingWindowCalculator`). |
| ADR-0004 (Blockade als Vollbild-Overlay) | konform mit Konkretisierung | `TYPE_APPLICATION_OVERLAY`, ohne „noch 5 Minuten“, Fallback auf Home-Wechsel bei fehlender Berechtigung. **Konkretisierung:** Anruferkennung über `AudioManager.OnModeChangedListener` (statt `READ_PHONE_STATE`); `ENF-14` („In Stundentakt öffnen“) vorerst weggelassen; Vollbild-Intents nur indirekt über Vordergrundwechsel. |
| ADR-0005 (Reibung: warten oder begründen) | konform | Beide Wege gleichwertig, 90 s / 120 Zeichen + 15 Wörter, Reset beim Verlassen, 5 min Freigabefenster pro Plan, keine Speicherung von Begründungstexten. |
| ADR-0006 (Kein Netzwerkzugriff, im Build erzwungen) | konform | `tools:node="remove"` für `INTERNET`/`ACCESS_NETWORK_STATE`, `checkManifestPermissions` im Build, `allowBackup="false"` + `data_extraction_rules.xml`, `aapt` sauber. |
| ADR-0007 (Room, Aufbewahrung max. 24 h) | konform mit Präzisierung | Room + 24-h-Löschung an 3 Auslösern + nur `planId` in `usage_segment`. **Nachtragsvorschlag (Plan 03):** Keine Tabelle `window_state` angelegt (widerspricht wörtlich `ARC-30`, hält aber eine einzige Quelle der Wahrheit); `ARC-30` sollte ggf. redaktionell angepasst werden. |
| ADR-0008 (Monotone Uhr) | konform mit Konkretisierung | `Clock`-Interface, doppelte Endzeit in `FixedWindowCalculator`. **Konkretisierung:** `OPEN-03` (Boot-Kennung) gelöst über `Settings.Global.BOOT_COUNT` mit Fallback auf zufällige ID in privaten `SharedPreferences`. |
| ADR-0009 (Technologie-Stack) | konform mit Präzisierung | Keine DI-Library (`AppContainer`), `minSdk = 31`, kein Play Services. **Konkretisierung:** Navigation ohne Bibliothek über eigenen `AppNavigator`-Zustandshalter (Plan 08). Debug-only `kotlinx-serialization-core` für `room-testing`. **Offen:** Abhängigkeitsbericht (`ARC-16`) fehlt noch. |
| ADR-0010 (Kein Deinstallationsschutz) | konform | Kein Device Admin/Owner, Ausfall sichtbar in Übersicht, alle 7 Umgehungen in `PrivacyScreen` (ROB-30). |
| ADR-0011 (Plan umfasst 1..n Apps) | konform | m:n-Tabelle `plan_app`, gleichzeitige Anrechnung, strengste Regel gewinnt. |
| ADR-0012 (Pläne nur in der App bearbeitbar) | konform mit Verschärfung | Keine Widgets/Kacheln/Actions/externe Änderungs-Intents. **Verschärfung (Plan 05):** `BootReceiver` ist `android:exported="false"` (strenger als `PRIV-16`). `ENF-14`-Button im Overlay nicht eingebaut (Option vorbereitet in Plan 07/08). |
| ADR-0013 (Teststrategie) | konform | 4 Testschichten vorhanden, `domain`-Zweigabdeckung 95,51 %, keine `Thread.sleep`, Fakes vor Mocks, Schema `1.json` eingecheckt, Managed Device `pixel8api37` konfiguriert. **Hinweis:** CI-Run auf frischer GitHub-Maschine steht noch aus (M21). |

---

## 6. Befunde und offene Restlücken

Es wurden im Rahmen von Plan 10 **keine** Produktivcode-Änderungen vorgenommen; alle Befunde sind ihren jeweiligen Plänen zugeordnet:

| Nr. | Befund | Betroffene ID(s) | Zugeordneter Plan | Schwere |
|---|---|---|---|---|
| **B01** | `TimeJumpDetector.exceedsNoticeThreshold` (> 5 min) existiert in `domain`, wird aber in der UI (`OverviewScreen`/Engine-Vertrag) nicht als neutraler Hinweis angezeigt. | ROB-14 (SOLL) | Plan 04 / Plan 09 | niedrig |
| **B02** | Vorwarnungs-Schalter existiert nur global (`Settings.warningsEnabled`), nicht pro Plan; `ShowWarning` trägt keinen Plannamen. | ENF-22 (KANN), ENF-20 (SOLL) | Plan 02 / Plan 04 / Plan 06 / Plan 08 | niedrig |
| **B03** | Overlay-Schaltfläche „In Stundentakt öffnen“ ist in `OverlayBlockPresenter`/`BlockContent` weggelassen, obwohl `MainActivity`/`EditPlanEntry` den Einstieg bereits unterstützen. | ENF-14 (KANN) | Plan 06 | optional |
| **B04** | Nicht ganzstündiger Zeitzonenwechsel kann ein laufendes festes Fenster verkürzen (bekannte Grenze aus Plan 02/04). | MEAS-24 (SOLL) | Plan 02 / Plan 04 | niedrig |
| **B05** | App-Icon fehlt im Manifest (`aapt dump badging`: `icon=''`, Lint: `MissingApplicationIcon`). | Release-Politur | Plan 01 / Plan 08 | mittel (vor Veröffentlichung) |
| **B06** | `app/build.gradle.kts` kommentiert „keine VCS-Info im APK“, aber `META-INF/version-control-info.textproto` ist enthalten (AGP-Default `vcsInfo.include = true`). Reproduzierbarkeit bei gleichem Commit ist dennoch gegeben. | ARC-40 | Plan 01 | niedrig |
| **B07** | Abhängigkeitsbaum-Bericht ist nicht im Repository eingecheckt. | ARC-16 (SOLL) | Plan 01 | niedrig |
| **B08** | Redaktioneller Widerspruch: `ARC-30` nennt Tabelle `window_state`, Plan 03 lässt sie bewusst weg; `PRIV-16` erlaubt exportierten `BootReceiver`, Plan 05 setzt `exported="false"`; `PERM-01` führt `BIND_ACCESSIBILITY_SERVICE` in der Tabelle, technisch steht es am `<service>`. | ARC-30, PRIV-16, PERM-01 | Doku-Nachtrag (Plan 03 / Plan 05) | niedrig |
| **B09** | `README.md` Abschnitt „Stand“ ist veraltet (beschreibt noch Plan 01 als aktuelles leeres Projektgerüst). | Doku | Projekt-Doku | niedrig |
| **B10** | `docs/messungen/vordergrunderkennung.md` enthält noch `_TODO_` für F1–F4, F6, F8; F5 und F7 wurden fallen gelassen. | OPEN-01, Plan 00 | Plan 00 / Plan 10 (M03, M04, M08, M15) | mittel (Geräteabnahme) |
| **B11** | `metadata/de.stundentakt.yml`: `commit: TODO` muss beim Erstellen des Release-Tags `v0.1.0` durch den Tag/Commit-Hash ersetzt werden; für F-Droid können Changelogs ergänzt werden. | ARC-41 | Plan 10 (Release-Tag) | mittel (vor F-Droid-Einreichung) |
| **B12** | Compiler- und Lint-Warnungen (0 Fehler, 22 Lint-Warnungen inkl. `UnusedResources`: 2, `PluralsCandidate`: 7, `UseKtx`: 4, `LocalContextResourcesRead`: 4; sowie deprecated `Slider`-Überladungen und unnötiges `!!`/`?.`). | Wartbarkeit | Plan 04 / Plan 08 / Plan 09 | niedrig |
| **B13** | GitHub-Actions-CI-Workflow (`.github/workflows/ci.yml`) ist noch nie auf einer frischen GitHub-Maschine gelaufen. | Plan 01, Plan 10 | Plan 10 (M21) | mittel |
| **B14** | `OPEN-02` (App-Klone und Arbeitsprofile) ist für v1.0 ausdrücklich auf später verschoben und bereits in `PrivacyScreen` (ROB-30) als bekannte Umgehung aufgeführt. | OPEN-02 | nach v1.0 | dokumentiert |
