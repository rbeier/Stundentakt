# Planmodell

Beschreibt die zentrale Entität der App. Zur Abrechnung siehe
[03-messung-und-abrechnung.md](03-messung-und-abrechnung.md), zur Durchsetzung
[04-durchsetzung.md](04-durchsetzung.md).

Entscheidungen: [ADR-0003](../adr/0003-fenstermodi-waehlbar.md),
[ADR-0011](../adr/0011-plan-umfasst-mehrere-apps.md).

## Struktur eines Plans

```
Plan
├─ id            : stabile ID
├─ name          : frei wählbar, z. B. "Social Media"
├─ enabled       : aktiv / pausiert
├─ apps          : 1..n Paketnamen
├─ windowMode    : FIXED | SLIDING
├─ windowLength  : Dauer des Fensters (Sekunden)
├─ quota         : erlaubte Nutzung je Fenster (Sekunden, 0 = Totalsperre)
└─ activePeriods : 0..n Geltungszeiten (Wochentage + Uhrzeitbereich)
```

## Anforderungen

### Plan allgemein

- **PLAN-01** (MUSS) Ein Plan MUSS mindestens eine App enthalten. Ein Plan ohne App
  kann nicht gespeichert werden.
- **PLAN-02** (MUSS) Ein Plan hat einen vom Nutzer vergebenen Namen. Fehlt er, wird der
  Anzeigename der ersten App verwendet.
- **PLAN-03** (MUSS) Pläne können pausiert werden, ohne gelöscht zu werden. Ein pausierter
  Plan zählt keinen Verbrauch und blockiert nicht.
- **PLAN-04** (MUSS) Pausieren, Bearbeiten und Löschen unterliegen der Reibung
  ([05-reibung.md](05-reibung.md)). Das **Anlegen** eines Plans ist reibungsfrei.
- **PLAN-05** (SOLL) Die Anzahl der Pläne ist nicht künstlich begrenzt; die UI ist auf
  eine zweistellige Anzahl ausgelegt.
- **PLAN-06** (MUSS) Pläne sind **ausschließlich innerhalb der App** bearbeitbar. Es gibt
  keine Schnelleinstellungen-Kachel, kein Startbildschirm-Widget, keine
  Benachrichtigungsaktion und keinen von außen aufrufbaren Intent, der einen Plan ändert.
  Jeder Weg zu einer Änderung führt durch das Reibungstor. Siehe
  [ADR-0012](../adr/0012-plaene-nur-in-der-app-bearbeitbar.md).

### App-Zuordnung

- **PLAN-10** (MUSS) Ein Plan umfasst 1..n Apps. Alle Apps eines Plans teilen sich **ein
  gemeinsames** Kontingent. Zwei Apps in einem Plan mit 5 Min/Stunde ergeben zusammen
  5 Minuten, nicht zweimal 5.
- **PLAN-11** (MUSS) Dieselbe App darf in mehreren Plänen vorkommen.
- **PLAN-12** (MUSS) Geschützte Apps dürfen nicht ausgewählt werden. Geschützt sind
  mindestens: Standard-Telefon-App, Standard-SMS-App, die Systemeinstellungen, der
  aktive Launcher und Stundentakt selbst. Die UI blendet sie aus und begründet das
  bei Nachfrage.
- **PLAN-13** (SOLL) Die App-Auswahlliste zeigt nur Apps mit Launcher-Einstiegspunkt,
  alphabetisch, mit Icon und Suchfeld. Hintergrund: so wird die
  `QUERY_ALL_PACKAGES`-Berechtigung vermieden, siehe [07-datenschutz.md](07-datenschutz.md).
- **PLAN-14** (KANN) Deinstallierte Apps bleiben im Plan gespeichert und werden ausgegraut
  dargestellt, damit eine Neuinstallation den Plan nicht umgeht.

### Kontingent und Fenster

- **PLAN-20** (MUSS) Pro Plan wählt der Nutzer den Fenstermodus: **fest** (an der Uhr
  ausgerichtet) oder **gleitend**.
- **PLAN-21** (MUSS) Fensterlängen sind aus einer Liste wählbar: 15 min, 30 min, 1 h, 2 h,
  3 h, 4 h, 6 h, 12 h, 24 h. Freie Eingabe ist nicht vorgesehen (Minimalismus).
- **PLAN-22** (MUSS) Feste Fenster MÜSSEN an Mitternacht Ortszeit ausgerichtet sein. Eine
  Fensterlänge von 1 h ergibt also 00:00, 01:00, …; 90-Minuten-Fenster sind deshalb nicht
  in der Liste.
- **PLAN-23** (MUSS) Das Kontingent MUSS kleiner oder gleich der Fensterlänge sein. Die UI
  verhindert andere Eingaben.
- **PLAN-24** (MUSS) Kontingent `0` ist zulässig und bedeutet vollständige Sperre. Damit
  wird eine separate „Blockzeit"-Funktion überflüssig: ein Plan mit Kontingent 0 und
  Geltungszeit 22:00–07:00 ist eine Nachtsperre. Damit das auffindbar bleibt, MUSS die
  unterste Stellung des Kontingent-Reglers im Editor mit **„gesperrt"** beschriftet sein
  ([UI-22](09-ui.md)).
- **PLAN-25** (MUSS) Gleitende Fenster sind auf maximal 24 h begrenzt, weil die
  Datenaufbewahrung nicht weiter zurückreicht ([ADR-0007](../adr/0007-persistenz-und-aufbewahrung.md)).

### Geltungszeiten

Die Geltungszeit beantwortet „wann gilt dieser Plan überhaupt?". Sie ist bewusst getrennt
vom Kontingent: *wann* eine Regel greift und *wie viel* sie erlaubt, sind zwei Fragen.

- **PLAN-30** (MUSS) Ein Plan ohne Geltungszeit gilt durchgehend. Das ist die Vorgabe.
- **PLAN-31** (MUSS) Eine Geltungszeit besteht aus einer Menge von **Wochentagen** und
  einem **Uhrzeitbereich** (von–bis, Minutengenauigkeit).
- **PLAN-32** (MUSS) Ein Plan hat 0..n Geltungszeiten. Mehrere Geltungszeiten werden
  **vereinigt**: der Plan gilt, sobald eine davon zutrifft. So lässt sich „werktags 07–20,
  samstags 10–22" als zwei Einträge abbilden, ohne ein Regelwerk mit Prioritäten.
- **PLAN-33** (MUSS) Bereiche über Mitternacht (22:00–07:00) MÜSSEN unterstützt werden.
  Die gewählten Wochentage beziehen sich auf den **Starttag**: „Fr 22:00–07:00" endet
  Samstagmorgen.
- **PLAN-34** (SOLL) Der Editor bietet Vorlagen, die in einem Tipp gesetzt sind und
  danach frei anpassbar bleiben: **Immer**, **Täglich 07:00–20:00**, **Nur werktags**,
  **Nur am Wochenende**, **Nachts (22:00–07:00)**, **Benutzerdefiniert**. Mehr Vorlagen
  sind nicht vorgesehen.
- **PLAN-35** (MUSS) Außerhalb seiner Geltungszeiten ist ein Plan wirkungslos: kein
  Verbrauch, keine Blockade.
- **PLAN-36** (MUSS) Der Verbrauch läuft beim Verlassen der Geltungszeit **nicht** zurück.
  Betritt man dieselbe Geltungszeit im selben festen Fenster erneut, gilt der vorherige
  Verbrauch weiter.
- **PLAN-37** (MUSS) Eine Geltungszeit, die kürzer ist als das Abrechnungsfenster, ist
  zulässig. Der Verbrauch wird dann nur in den überlappenden Minuten gezählt — das
  Kontingent wird dadurch nicht anteilig gekürzt.
- **PLAN-38** (SOLL) Die Zusammenfassung im Editor ([UI-23](09-ui.md)) nennt die
  Geltungszeit immer in Alltagssprache, auch wenn sie „gilt immer" lautet.

Bewusst **nicht** vorgesehen, um das Konzept klein zu halten: einzelne Kalenderdaten,
Feiertage, Urlaubsmodus, Ausnahmen vom Muster und jede Form von Wiederholung jenseits
der Wochentage. Wer so etwas braucht, legt einen zweiten Plan an.

### Konfliktauflösung

- **PLAN-40** (MUSS) Gehört eine App zu mehreren aktiven Plänen, wird sie blockiert,
  sobald **mindestens einer** dieser Pläne erschöpft ist („strengste Regel gewinnt").
- **PLAN-41** (MUSS) Nutzungszeit wird dem Verbrauch **aller** zutreffenden Pläne
  gleichzeitig angerechnet.
- **PLAN-42** (SOLL) Das Overlay nennt den Plan, der die Sperre ausgelöst hat. Sind es
  mehrere, nennt es den mit der längsten verbleibenden Sperrdauer.

## Beispiele

| Wunsch | Konfiguration |
|---|---|
| „Jede Stunde 5 Minuten Instagram" | 1 App, FIXED, 1 h, Kontingent 5 min, keine Geltungszeit |
| „Social Media insgesamt 10 Min/Stunde" | 3 Apps, FIXED, 1 h, Kontingent 10 min |
| „Nie mehr als 15 Min in zwei Stunden" | SLIDING, 2 h, Kontingent 15 min |
| „Während der Arbeitszeit streng" | FIXED, 1 h, Kontingent 5 min, Geltungszeit Mo–Fr 07:00–20:00 |
| „Am Wochenende lockerer" | Zweiter Plan, gleiche Apps, Kontingent 20 min, Geltungszeit Sa+So |
| „Nachts gar nicht" | Kontingent 0 („gesperrt"), Geltungszeit täglich 22:00–07:00 |
| „Werktags gesperrt, Wochenende frei" | Kontingent 0, Geltungszeit Mo–Fr 00:00–24:00 |

Der vorletzte und der drittletzte Fall zeigen das Muster für abgestufte Regeln: **mehrere
Pläne mit disjunkten Geltungszeiten** statt eines Plans mit Ausnahmen. Das hält das
Datenmodell flach und bleibt in der Übersicht ablesbar.

## Abnahmekriterien

- Ein Plan mit zwei Apps und 5 Min Kontingent blockiert beide Apps, nachdem insgesamt
  5 Minuten verbraucht wurden — unabhängig von der Aufteilung.
- Ein Plan mit Kontingent 0 blockiert ab der ersten Sekunde innerhalb seiner Geltungszeit.
- Ein Plan außerhalb seiner Geltungszeit erzeugt weder Verbrauch noch Overlay.
- Geltungszeit Mo–Fr 07:00–20:00: Samstag 10:00 greift der Plan nicht, Montag 07:00 sofort.
- Geltungszeit 22:00–07:00 mit Starttag Freitag: Samstag 02:00 greift der Plan.
- Zwei Geltungszeiten in einem Plan (Mo–Fr 07–20 und Sa 10–22): beide wirken, ohne dass
  eine die andere überschreibt.
- Zwei überlappende Pläne auf derselben App: der mit dem kleineren Restkontingent bestimmt
  den Blockadezeitpunkt.
- Keine Oberfläche außerhalb der App kann einen Plan verändern — geprüft über die Liste
  der exportierten Komponenten im gemergten Manifest.
