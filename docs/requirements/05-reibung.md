# Reibung

Der Mechanismus, der verhindert, dass eine Regel im Moment des Verlangens in zwei Sekunden
abgeschaltet wird. Entscheidung und Begründung: [ADR-0005](../adr/0005-reibung-wartezeit-oder-begruendung.md).

## Leitgedanke

Reibung ist kein Schutz gegen einen Angreifer — der Nutzer hat volle Kontrolle über sein
Gerät. Sie ist ein Puffer zwischen Impuls und Handlung. Sie darf deshalb unbequem sein,
muss aber immer zum Ziel führen und darf nie täuschen oder bevormunden.

## Wann Reibung greift

- **FRI-01** (MUSS) Reibung greift bei **jeder Änderung an einem bestehenden Plan** —
  auch bei verschärfenden Änderungen. Einheitliche Regel ohne Ausnahmen, weil jede
  Ausnahme eine Umgehung wäre und weil die Unterscheidung „verschärfend / lockernd"
  bei mehreren geänderten Feldern mehrdeutig ist.
- **FRI-02** (MUSS) Konkret gilt Reibung für: Pausieren, Fortsetzen, Löschen, Umbenennen,
  Ändern von Apps, Kontingent, Fenstermodus, Fensterlänge und Geltungszeiten.
- **FRI-03** (MUSS) Das **Anlegen** eines neuen Plans ist reibungsfrei.
- **FRI-04** (MUSS) Das Ändern der Reibungs-Einstellungen selbst (Wartezeit,
  Mindestlänge der Begründung, Dauer des Freigabefensters) unterliegt ebenfalls der
  Reibung — sonst ließe sich die Wartezeit erst auf 0 setzen und dann alles ändern.
- **FRI-05** (MUSS) Das **Erhöhen** der Wartezeit ist davon ausgenommen und reibungsfrei
  möglich. Strenger werden darf immer sofort gehen.
- **FRI-06** (SOLL) Ein Not-Aus, der alle Pläne gleichzeitig pausiert, existiert nicht.
  Wer mehrere Pläne abschalten will, durchläuft die Reibung mehrfach.
- **FRI-07** (MUSS) Es gibt genau **einen** Ort, an dem Pläne geändert werden: den Editor
  in der App ([PLAN-06](02-planmodell.md)). Der Einsprung aus dem Blockier-Overlay
  ([ENF-14](04-durchsetzung.md)) führt in genau diesen Editor und startet das Reibungstor
  sofort — er verkürzt den Weg, nicht die Hürde.

## Die zwei Wege

Der Nutzer wählt pro Vorgang frei zwischen Warten und Begründen. Beide Wege sind
gleichwertig; es gibt keine Rangfolge und keinen „richtigen" Weg.

### Weg A — Warten

- **FRI-10** (MUSS) Ein Countdown von standardmäßig **90 Sekunden** läuft ab.
- **FRI-11** (MUSS) Der Countdown läuft **nur**, während der Reibungs-Dialog im
  Vordergrund und der Bildschirm an ist.
- **FRI-12** (MUSS) Verlässt der Nutzer die App oder schaltet den Bildschirm aus, wird der
  Countdown **zurückgesetzt**, nicht pausiert. Begründung: Sonst ließe sich die Wartezeit
  parallel zur Nutzung der blockierten App absitzen.
- **FRI-13** (MUSS) Der Bildschirm zeigt während des Countdowns keine ablenkenden Inhalte
  und keinen Abbrechen-Köder — nur den Fortschritt, die geplante Änderung im Klartext und
  einen unauffälligen Abbrechen-Eintrag.
- **FRI-14** (SOLL) Der Bildschirm bleibt während des Countdowns an (`keepScreenOn`).
- **FRI-15** (SOLL) Die Wartezeit ist einstellbar zwischen 30 s und 10 min, Standard 90 s.

### Weg B — Begründen

- **FRI-20** (MUSS) Der Nutzer tippt eine freie Begründung in ein Textfeld. Die Bestätigung
  wird freigegeben, sobald der Text mindestens **120 Zeichen** lang ist (einstellbar
  zwischen 60 und 500).
- **FRI-21** (MUSS) Der Text wird **nirgends gespeichert, geloggt oder gezählt**. Er
  existiert nur im Speicher des Bildschirms und wird beim Verlassen verworfen. Es gibt
  keine Historie der Begründungen. Siehe [07-datenschutz.md](07-datenschutz.md).
- **FRI-22** (MUSS) Einfügen aus der Zwischenablage ist im Feld deaktiviert, ebenso
  automatische Vervollständigung und Textvorschläge der Tastatur.
- **FRI-23** (SOLL) Zusätzlich zur Zeichenzahl MUSS der Text mindestens 15 durch
  Leerzeichen getrennte Wörter enthalten, um reines Tastatur-Hämmern zu erschweren. Weiter
  gehende Plausibilitätsprüfungen sind ausdrücklich **nicht** gewollt — die App bewertet
  den Inhalt nicht.
- **FRI-24** (MUSS) Der Fortschritt wird als dezenter Zähler („98 / 120") angezeigt,
  nicht als Fehlermeldung.

## Nach bestandener Reibung

- **FRI-30** (MUSS) Nach erfolgreicher Reibung öffnet sich ein **Freigabefenster** von
  standardmäßig 5 Minuten, in dem weitere Änderungen am **selben** Plan ohne erneute
  Reibung möglich sind. Ohne das wäre das Bearbeiten eines Plans mit mehreren Feldern
  unbenutzbar.
- **FRI-31** (MUSS) Das Freigabefenster gilt nur für den Plan, für den die Reibung
  durchlaufen wurde, nicht global.
- **FRI-32** (MUSS) Das Freigabefenster endet vorzeitig, sobald die App in den Hintergrund
  geht oder der Bildschirm ausgeht.
- **FRI-33** (SOLL) Die verbleibende Dauer des Freigabefensters ist im Editor sichtbar.
- **FRI-34** (MUSS) Beim Abbrechen des Reibungsvorgangs geht kein eingegebener Planentwurf
  verloren; die Änderungen bleiben ungespeichert im Editor stehen.

## Grenzen — ehrlich benannt

Reibung lässt sich immer umgehen: App deinstallieren, Bedienungshilfen-Berechtigung
entziehen, Gerät zurücksetzen. Das ist bewusst so ([ADR-0010](../adr/0010-kein-deinstallationsschutz.md)).
Ziel ist nicht Unmöglichkeit, sondern dass die Umgehung mehr Aufwand kostet als das
Durchhalten.

## Abnahmekriterien

- Plan pausieren → Reibungs-Dialog mit zwei gleichwertigen Optionen erscheint.
- Während des Countdowns zum Startbildschirm wechseln und zurückkehren → Countdown
  beginnt bei 90 s, nicht dort, wo er war.
- 119 Zeichen eingeben → Bestätigung bleibt gesperrt; bei 120 wird sie frei.
- Nach bestandener Reibung Kontingent und Name ändern → nur eine Reibung war nötig.
- App schließen und wieder öffnen → Freigabefenster ist beendet, erneute Reibung nötig.
- Begründungstext eingeben, bestätigen, App-Datenverzeichnis inspizieren → der Text ist
  in keiner Datei und keiner Datenbanktabelle auffindbar.
