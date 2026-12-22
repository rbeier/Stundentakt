# Messbericht — Vordergrund-Erkennung (Plan 00)

> Diese Datei enthält die **Ergebnisse** der Messung, keine Rohdaten. Die Logdatei
> (`spike_log.csv`) enthält die eigene Nutzungshistorie im Klartext und wird nach der
> Auswertung gelöscht — sie gehört nicht ins Repository (siehe `.gitignore`).

## Gerät und Umgebung

| Feld | Wert |
|---|---|
| Gerätemodell | _TODO_ |
| Android-Version | _TODO_ |
| Hersteller-ROM / Launcher | _TODO_ |
| Messdatum(e) | _TODO_ |
| Akku-Optimierung für die Spike-App | _TODO: deaktiviert? Hersteller-Autostart-Schutz?_ |

## Ergebnisse

### F1 — Zuverlässigkeit des Wechsels *weg* von einer App

- Anzahl ausgewerteter Wechsel: _TODO_ (mind. 100 verlangt)
- Aufgeschlüsselt nach Wechselart: Launcher / Aufgabenwechsler / Benachrichtigung / Zurück-Geste
- Fehlende Ereignisse: _TODO_ von _TODO_

### F2 — Latenz Sichtbarwerden → Ereignis

- Median: _TODO_ ms
- Schlechtester Wert: _TODO_ ms
- Messmethode: _TODO_ (manuelle Stoppuhr-Referenz, siehe Hinweis im Skript)

### F3 — Systemfenster (Statusleiste, Benachrichtigungsschublade, Lautstärke, Tastatur, Dialoge)

- Beobachtete Paket-/Klassennamen: _TODO_
- Zuverlässige Unterscheidungsmerkmale: _TODO_

### F4 — Splitscreen und Bild-im-Bild

- Verhalten: _TODO_
- Lässt sich die fokussierte App bestimmen? _TODO_

### F5 — AlarmManager vs. Coroutine über Nacht

**Fallen gelassen** (kein Langzeit-Testfenster verfügbar, siehe Plan 00 → Offene Punkte).
Ergebnis: unklar, konservative Annahme „Heartbeat während aktiver Sitzungen nötig" gilt
für Plan 04/05, bis diese Frage ggf. gesondert beantwortet wird.

### F6 — Reihenfolge SCREEN_ON / USER_PRESENT / erstes WINDOW_STATE_CHANGED

- Typische Reihenfolge und Abstände: _TODO_

### F7 — Stromverbrauch über 24 h ohne weitere Last

**Fallen gelassen** (kein Langzeit-Testfenster verfügbar, siehe Plan 00 → Offene Punkte).
Ergebnis: unklar, kein Zahlenwert. Beobachtung stattdessen im Feld statt am Spike.

### F8 — Neustart: automatische Bindung des Dienstes

- Dienst reaktiviert? _TODO_
- Nach wie langer Zeit nach `BOOT_COMPLETED`? _TODO_

## Folgeentscheidungen

- [ ] Heartbeat ja/nein, welche Frequenz → F5 fallen gelassen, konservativ „ja" annehmen
      bis zur gesonderten Klärung → Nachtrag in Plan 04 und Plan 05
- [ ] Filterkriterien für Systemfenster → Plan 05
- [ ] Tick-Mechanismus (AlarmManager vs. Coroutine) → F5 fallen gelassen, Entscheidung
      in Plan 05 vorerst offen/konservativ treffen
- [ ] Umgang mit Splitscreen/PiP → ggf. Korrektur von MEAS-03
- [ ] ADR-0002 bestätigt oder revidiert? → ggf. Nachtrag/neuer ADR

## Zeitrahmen

- Eingehalten: _TODO_ (ja/nein, bei Überschreitung kurz begründen)
