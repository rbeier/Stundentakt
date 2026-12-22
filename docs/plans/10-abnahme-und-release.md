# Plan 10 — Abnahme, manuelles Protokoll, Release

## Ziel

Prüfen, was sich nicht automatisieren lässt, die Dokumentation mit dem gebauten Stand
abgleichen und eine veröffentlichbare Fassung herstellen.

## Abgrenzung

Keine neuen Funktionen. Findet dieser Plan eine Lücke, wird sie als Befund festgehalten
und einem Plan zugeordnet — nicht nebenbei behoben.

## Voraussetzungen

Alle Pläne.

## Abgedeckte Anforderungen

[E1](../requirements/00-vision-und-scope.md) bis [E6](../requirements/00-vision-und-scope.md),
[ARC-40](../requirements/10-architektur-und-stack.md) bis [ARC-42](../requirements/10-architektur-und-stack.md),
[ARC-58](../requirements/10-architektur-und-stack.md),
[PRIV-41](../requirements/07-datenschutz.md), [ROB-21](../requirements/08-robustheit.md),
[ADR-0001](../adr/0001-vertrieb-ueber-f-droid.md).

## Zu erstellende Artefakte

- `docs/pruefprotokoll.md`: nummerierte manuelle Prüfschritte mit erwartetem Ergebnis und
  Platz für Datum, Gerät und Android-Version. Mindestens:
  - Overlay über echter Fremd-App, Latenz gestoppt
  - Eingehender Anruf bei sichtbarem Overlay, Notruf
  - Geteilter Bildschirm und Bild-im-Bild
  - Gerät neu starten mit angefangenem Kontingent
  - Systemzeit vor und zurück stellen
  - Bedienungshilfen- und Overlay-Berechtigung entziehen und wieder erteilen
  - Flugmodus: volle Funktion
  - 24 h Normalbetrieb: Akkuverbrauch unter 1 %
  - Dunkelmodus, Schriftgröße 200 %, TalkBack
  - Überwachte App deinstallieren und neu installieren
- Netzwerkmitschnitt über 24 h Betrieb als Nachweis zu [PRIV-02](../requirements/07-datenschutz.md).
- `aapt`-Ausgabe der Release-APK, im Protokoll festgehalten.
- Nachweis, dass `adb backup` keine App-Daten liefert.
- Abgleich: jede Anforderung aus `docs/` ist entweder umgesetzt oder ausdrücklich als
  verschoben vermerkt. Ergebnis als Tabelle im Protokoll.
- Reproduzierbarer Release-Build, F-Droid-Metadaten vollständig, Lizenz, signierte APK.
- ADRs auf Aktualität prüfen; was sich in der Umsetzung anders entschieden hat, bekommt
  einen Nachtrag oder einen ersetzenden ADR.

## Tests

Der gesamte Plan ist Prüfung. Zusätzlich:

- Vollständiger CI-Durchlauf auf einer frischen Maschine aus einem frischen Klon.
- Zweimaliger Build derselben Fassung liefert identische Artefakte.

## Erfolgskriterien

- [ ] Alle sechs Erfolgskriterien aus [00-vision-und-scope.md](../requirements/00-vision-und-scope.md)
      sind nachweislich erfüllt, jedes mit Beleg im Protokoll.
- [ ] Das manuelle Protokoll ist einmal vollständig auf dem Zielgerät durchlaufen.
- [ ] Keine Anforderung ist unbearbeitet und unvermerkt.
- [ ] Der Release-Build ist reproduzierbar und die F-Droid-Metadaten sind vollständig.
- [ ] Netzwerkmitschnitt zeigt keine ausgehende Verbindung.

## Offene Punkte

- **[OPEN-02](../requirements/10-architektur-und-stack.md)** — Verhalten bei App-Klonen und
  Arbeitsprofilen. Hier ist zu entscheiden, ob das für die erste Fassung relevant ist. Wenn
  nicht: ausdrücklich als verschoben vermerken, statt es stillschweigend offen zu lassen.
- Signaturstrategie für F-Droid.
- Ob die erste Fassung veröffentlicht oder zunächst nur selbst gebaut genutzt wird.
