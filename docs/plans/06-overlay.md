# Plan 06 — Blockier-Overlay und Vorwarnung

## Ziel

Das sichtbare Ergebnis der ganzen App: ein ruhiges, deckendes Vollbild über der
blockierten App, das sich korrekt verhält, wenn das System etwas Wichtigeres zu tun hat.

## Abgrenzung

Keine Entscheidung darüber, *ob* blockiert wird. Keine Planbearbeitung — das Overlay
ändert nie etwas ([ADR-0012](../adr/0012-plaene-nur-in-der-app-bearbeitbar.md)).

## Voraussetzungen

Plan 04, Plan 05.

## Abgedeckte Anforderungen

[ENF-10](../requirements/04-durchsetzung.md) bis [ENF-22](../requirements/04-durchsetzung.md),
[UI-50](../requirements/09-ui.md) bis [UI-53](../requirements/09-ui.md),
[UI-07](../requirements/09-ui.md), [PLAN-06](../requirements/02-planmodell.md) (Einhaltung),
[ARC-22](../requirements/10-architektur-und-stack.md),
[PERM-02](../requirements/06-berechtigungen-und-onboarding.md) (Overlay-Berechtigung).

## Zu erstellende Artefakte

- `BlockPresenter`, der die Schnittstelle aus Plan 05 implementiert.
- Overlay-Fenster über `WindowManager` mit `TYPE_APPLICATION_OVERLAY`, Inhalt als
  `ComposeView` mit eigenem Lifecycle-, ViewModelStore- und SavedState-Besitzer.
- Darstellung: Planname, Zeitpunkt bzw. Restdauer, Schaltfläche „Zum Startbildschirm",
  optional „In Stundentakt öffnen" ([ENF-14](../requirements/04-durchsetzung.md)).
- Zurück-Taste abfangen: Overlay schließen **und** zum Startbildschirm wechseln.
- Automatisches Entfernen bei Vordergrundwechsel, bei wieder vorhandenem Kontingent, bei
  aktivem Telefongespräch und bei Vollbild-Intent-Benachrichtigungen.
- Statusleiste bleibt frei; Berührungen werden nicht durchgereicht.
- Vorwarnungs-Banner: oben, nicht interaktiv, verschwindet nach 4 s, fängt keine
  Berührungen ab.
- Rückfallebene ohne Overlay-Berechtigung: Wechsel zum Startbildschirm
  ([ENF-18](../requirements/04-durchsetzung.md)).
- Live-Aktualisierung der Restdauer, solange das Overlay sichtbar ist.

## Schnittstellen

Implementiert die von Plan 05 definierte Presenter-Schnittstelle. Erweitert die
Berechtigungs-Positivliste um `SYSTEM_ALERT_WINDOW`.

## Tests

- Compose-UI-Tests des Overlay-Inhalts: beide Textvarianten (feste Uhrzeit und Restdauer),
  Schaltflächen vorhanden, **keine** Bedienelemente, die einen Plan ändern.
- Test, der sicherstellt, dass der Overlay-Inhalt keinerlei Schreibpfad zu einem
  Repository hat — am einfachsten dadurch, dass dem Presenter nur lesende Abhängigkeiten
  übergeben werden und das als Test über die Konstruktorsignatur geprüft wird.
- Robolectric: Hinzufügen und Entfernen des Fensters am `WindowManager`, kein Leck bei
  mehrfachem `showBlock`.
- Robolectric: ohne erteilte Overlay-Berechtigung wird kein Fenster erzeugt, sondern der
  Rückfall ausgelöst.
- Zurück-Taste führt zu genau einem Startbildschirm-Wechsel, nicht zu zweien.
- Vorwarnung: erscheint, verschwindet nach 4 s, fängt keine Berührung ab.
- Manuell (Protokoll Plan 10): Overlay über einer echten Fremd-App, eingehender Anruf,
  Notruf, geteilter Bildschirm, Dunkelmodus, Schriftgröße 200 %.

## Erfolgskriterien

- [ ] Das Overlay erscheint auf dem Zielgerät in unter 1 s und verdeckt die App vollständig.
- [ ] Ein eingehender Anruf ist jederzeit annehmbar.
- [ ] Mehrfaches Öffnen und Schließen hinterlässt kein Fenster am `WindowManager` — über
      einen Zähler im Test geprüft.
- [ ] Das Overlay enthält kein Bedienelement, das einen Plan verändert.
- [ ] `enforcement` greift nirgends auf `ui` zu ([ARC-22](../requirements/10-architektur-und-stack.md));
      der Overlay-Inhalt liegt in `enforcement` und bringt seine Compose-Bestandteile selbst mit.
- [ ] Ohne Overlay-Berechtigung funktioniert die Rückfallebene.

## Offene Punkte

- Genaue Fenster-Flags. Sie sind der heikelste Teil dieses Plans: zu restriktiv blockiert
  das Overlay Systemfunktionen, zu lax lässt es Berührungen durch. Die gewählte
  Kombination ist hier zu dokumentieren.
- Ob die Schaltfläche „In Stundentakt öffnen" in der ersten Fassung mitkommt. Sie ist als
  KANN markiert; im Zweifel weglassen und später ergänzen.
