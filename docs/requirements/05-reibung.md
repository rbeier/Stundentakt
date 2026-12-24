# Reibung

Der Mechanismus, der verhindert, dass eine Regel im Moment des Verlangens in zwei Sekunden
abgeschaltet wird. Entscheidung und Begründung:
[ADR-0014](../adr/0014-reibung-feste-wartezeit.md) (ersetzt
[ADR-0005](../adr/0005-reibung-wartezeit-oder-begruendung.md)).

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
- **FRI-04** (MUSS) Das Ändern der Dauer des Freigabefensters unterliegt ebenfalls der
  Reibung.
- **FRI-05** *(entfallen durch ADR-0014)* — die Wartezeit ist nicht mehr einstellbar.
- **FRI-06** (SOLL) Ein Not-Aus, der alle Pläne gleichzeitig pausiert, existiert nicht.
  Wer mehrere Pläne abschalten will, durchläuft die Reibung mehrfach.
- **FRI-07** (MUSS) Es gibt genau **einen** Ort, an dem Pläne geändert werden: den Editor
  in der App ([PLAN-06](02-planmodell.md)). Der Einsprung aus dem Blockier-Overlay
  ([ENF-14](04-durchsetzung.md)) führt in genau diesen Editor und startet das Reibungstor
  sofort — er verkürzt den Weg, nicht die Hürde.

## Feste Wartezeit

Das Reibungstor nutzt ausschließlich eine feste Wartezeit von **60 Sekunden**. Der
Countdown startet sofort beim Öffnen des Vollbild-Reibungstors.

- **FRI-10** (MUSS) Ein Countdown von fest **60 Sekunden** läuft ab.
- **FRI-11** (MUSS) Der Countdown läuft **nur**, während der Reibungsbildschirm im
  Vordergrund und der Bildschirm an ist.
- **FRI-12** (MUSS) Verlässt der Nutzer die App oder schaltet den Bildschirm aus, wird der
  Countdown **zurückgesetzt**, nicht pausiert. Begründung: Sonst ließe sich die Wartezeit
  parallel zur Nutzung der blockierten App absitzen.
- **FRI-13** (MUSS) Der Bildschirm zeigt während des Countdowns keine ablenkenden Inhalte
  und keinen Abbrechen-Köder — nur den Fortschritt, die geplante Änderung im Klartext und
  einen unauffälligen Abbrechen-Eintrag.
- **FRI-14** (SOLL) Der Bildschirm bleibt während des Countdowns an (`keepScreenOn`).
- **FRI-15** *(entfallen durch ADR-0014)* — die Wartezeit ist fest auf 60 s gesetzt und
  nicht einstellbar.
- **FRI-20** bis **FRI-24** *(entfallen durch ADR-0014)* — der Weg „Begründen“ wurde
  vollständig entfernt.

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

- Plan pausieren → Vollbild-Reibungstor mit sofort laufendem 60-s-Countdown erscheint.
- Während des Countdowns zum Startbildschirm wechseln und zurückkehren → Countdown
  beginnt bei 60 s, nicht dort, wo er war.
- Nach bestandener Reibung Kontingent und Name ändern → nur eine Reibung war nötig.
- App schließen und wieder öffnen → Freigabefenster ist beendet, erneute Reibung nötig.
