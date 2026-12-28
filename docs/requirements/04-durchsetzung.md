# Durchsetzung

Erkennung der Vordergrund-App, Blockade bei Erschöpfung, Vorwarnung.

Entscheidungen: [ADR-0002](../adr/0002-vordergrunderkennung-accessibility.md),
[ADR-0004](../adr/0004-blockade-per-overlay.md).

## Erkennung der Vordergrund-App

- **ENF-01** (MUSS) Die Vordergrund-App wird über einen `AccessibilityService` erkannt,
  der ausschließlich auf `TYPE_WINDOW_STATE_CHANGED` reagiert und den Paketnamen des
  Ereignisses auswertet.
- **ENF-02** (MUSS) Der Dienst MUSS mit `canRetrieveWindowContent = false` konfiguriert
  sein und darf Bildschirminhalte weder lesen noch speichern. Begründung und Prüfung:
  [07-datenschutz.md](07-datenschutz.md).
- **ENF-03** (MUSS) Ereignisse von Systemfenstern (Statusleiste, Lautstärkeregler,
  Berechtigungsdialoge, Eingabemethoden) dürfen eine laufende Sitzung **nicht** beenden.
  Sie werden anhand von Fenstertyp und Paketname gefiltert.
- **ENF-04** (MUSS) Bildschirm-an/-aus und Entsperren werden über
  `ACTION_SCREEN_OFF`, `ACTION_SCREEN_ON` und `ACTION_USER_PRESENT` verfolgt.
- **ENF-05** (MUSS) Die Latenz zwischen Erscheinen einer blockierten App und sichtbarem
  Overlay MUSS unter 1 Sekunde liegen.
- **ENF-06** (MUSS) Ohne erteilte Bedienungshilfen-Berechtigung findet keine Durchsetzung
  statt. Die App MUSS diesen Zustand in der Übersicht unübersehbar anzeigen
  ([06-berechtigungen-und-onboarding.md](06-berechtigungen-und-onboarding.md)).
- **ENF-07** (SOLL) Zusätzliches Polling der Vordergrund-App findet **nicht** statt.
  Ereignisgesteuert ist energiesparender und reicht aus.

## Blockade

- **ENF-10** (MUSS) Bei erschöpftem Plan wird ein bildschirmfüllendes Overlay vom Typ
  `TYPE_APPLICATION_OVERLAY` über der blockierten App angezeigt.
- **ENF-11** (MUSS) Das Overlay nimmt Berührungen entgegen und gibt sie **nicht** an die
  darunterliegende App weiter.
- **ENF-12** (MUSS) Das Overlay zeigt:
  - den Namen des auslösenden Plans,
  - wann wieder Zeit verfügbar ist (relative Wartedauer für feste und gleitende Fenster),
  - eine Schaltfläche **„Zum Startbildschirm"**.
- **ENF-13** (MUSS) Das Overlay ändert **nie selbst** einen Plan. Es enthält keine
  Möglichkeit, Zeit zu verlängern, zu überspringen, zu pausieren oder Werte zu bearbeiten.
  Pläne sind ausschließlich in der App änderbar ([PLAN-06](02-planmodell.md),
  [ADR-0012](../adr/0012-plaene-nur-in-der-app-bearbeitbar.md)).
- **ENF-14** (KANN) Zusätzlich zu „Zum Startbildschirm" darf das Overlay **höchstens eine**
  weitere Schaltfläche tragen: **„In Stundentakt öffnen"**. Sie schließt das Overlay,
  startet die App und führt direkt in den Editor des auslösenden Plans, wo sofort das
  Reibungstor läuft ([FRI-07](05-reibung.md)). Sie überspringt nichts — sie spart nur das
  Suchen.
- **ENF-15** (MUSS) Die Zurück-Taste schließt das Overlay und löst gleichzeitig einen
  Wechsel zum Startbildschirm aus. Sie darf nicht dazu führen, dass die blockierte App
  ohne Overlay sichtbar wird.
- **ENF-16** (MUSS) Das Overlay verschwindet automatisch, sobald zu einer anderen App
  (außer dem durch das automatische Minimieren geöffneten Startbildschirm) gewechselt wird,
  der Bildschirm ausgeht oder der Plan wieder Kontingent hat.
- **ENF-17** (MUSS) Das Overlay darf die Bedienbarkeit von Status- und Navigationsleiste
  sowie eingehende Anrufe oder Notrufe nicht behindern (seine Hintergrundfläche darf
  randlos *hinter* den Systemleisten liegen, [UI-04](09-ui.md)). Wird ein Telefongespräch
  aktiv oder erscheint eine Vollbild-Intent-Benachrichtigung, wird das Overlay entfernt.
- **ENF-18** (MUSS) Fehlt die Overlay-Berechtigung, fällt die App auf einen Wechsel zum
  Startbildschirm zurück und weist in der Übersicht auf die fehlende Berechtigung hin.
- **ENF-19** (SOLL) Wird die blockierte App in weniger als 2 Sekunden erneut geöffnet,
  erscheint das Overlay ohne Einblend-Animation, um Flackern zu vermeiden.

## Vorwarnung

- **ENF-20** (SOLL) 60 Sekunden vor Erschöpfung (Regel: [MEAS-42](03-messung-und-abrechnung.md))
  erscheint ein kleines, nicht interaktives Banner am oberen Bildschirmrand, das nach
  4 Sekunden von selbst verschwindet.
- **ENF-21** (MUSS) Die Vorwarnung darf keine Berührungen abfangen.
- **ENF-22** (KANN) Die Vorwarnung ist pro Plan abschaltbar.

## Verhalten in Sonderfällen

- **ENF-30** (MUSS) Stundentakt selbst wird nie blockiert.
- **ENF-31** (MUSS) Erscheint das Overlay während einer laufenden Sitzung (Kontingent
  genau aufgebraucht), wird die Sitzung im selben Moment beendet und der Verbrauch
  abgerechnet. Die Zeit, in der das Overlay sichtbar ist, zählt nicht als Nutzung.
- **ENF-32** (SOLL) Ist der Bildschirm beim Erschöpfen aus, wird kein Overlay erzeugt;
  es erscheint erst beim nächsten Öffnen der App.

## Abnahmekriterien

- Kontingent erschöpft, App öffnen → Overlay innerhalb 1 s, Inhalt der App nicht lesbar.
- Overlay sichtbar, Startbildschirm-Taste drücken → Overlay weg, keine Reste über dem Launcher.
- Overlay sichtbar, „In Stundentakt öffnen" tippen → Editor des richtigen Plans, Reibungstor
  läuft bereits; der Plan ist unverändert, solange die Reibung nicht bestanden ist.
- Overlay sichtbar, eingehender Anruf → Anruf ist annehmbar, Overlay verschwindet.
- Bedienungshilfen-Berechtigung in den Systemeinstellungen entziehen → Übersicht zeigt
  sofort einen deutlichen Warnhinweis.
- 1 Minute vor Erschöpfung → Banner erscheint einmal, nicht erneut im selben Fenster.
