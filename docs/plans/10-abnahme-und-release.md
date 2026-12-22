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
      *(E4 und E5 sind belegt; E1 ist UI-seitig grün, die Stoppuhr-Messung am Gerät sowie
      E2, E3 und E6 benötigen das Zielgerät bzw. einen 24-h-Lauf — siehe
      [pruefprotokoll.md](../pruefprotokoll.md).)*
- [ ] Das manuelle Protokoll ist einmal vollständig auf dem Zielgerät durchlaufen.
      *(Offen, Zielgerät erforderlich: 21 nummerierte Prüfschritte M01–M21 sind in
      [pruefprotokoll.md](../pruefprotokoll.md) vorbereitet.)*
- [x] Keine Anforderung ist unbearbeitet und unvermerkt.
      *(Alle 227 eindeutigen IDs aus `docs/requirements/00..10*.md` sind in
      [pruefprotokoll.md](../pruefprotokoll.md) Abschnitt 4 zugeordnet; offene,
      verschobene und bewusste Abweichungen sind als Befunde B01–B14 dokumentiert.)*
- [ ] Der Release-Build ist reproduzierbar und die F-Droid-Metadaten sind vollständig.
      *(Reproduzierbarer Build bewiesen: zwei aufeinanderfolgende
      `./gradlew clean assembleRelease`-Läufe liefern identisches SHA-256
      `3c21a4e0c73e4ae94a584caa1827b79f10e53741658879f1c39ee06e6238c7a9`. `metadata/de-DE/*`,
      `metadata/en-US/*`, `LICENSE` und Repository-URLs sind vollständig. **Offen:**
      `commit: TODO` in `metadata/de.stundentakt.yml` bis zum Release-Tag `v0.1.0`
      sowie Befund B05 (fehlendes App-Icon) und B06 (`version-control-info.textproto`).)*
- [ ] Netzwerkmitschnitt zeigt keine ausgehende Verbindung.
      *(Offen, Zielgerät erforderlich: 24-h-Mitschnitt M13 in
      [pruefprotokoll.md](../pruefprotokoll.md); technisch ist `INTERNET` im
      Release-Manifest per `tools:node="remove"` ausgeschlossen und durch `aapt` belegt.)*

## Offene Punkte

- **[OPEN-02](../requirements/10-architektur-und-stack.md)** — Verhalten bei App-Klonen und
  Arbeitsprofilen. Hier ist zu entscheiden, ob das für die erste Fassung relevant ist. Wenn
  nicht: ausdrücklich als verschoben vermerken, statt es stillschweigend offen zu lassen.
- Signaturstrategie für F-Droid.
- Ob die erste Fassung veröffentlicht oder zunächst nur selbst gebaut genutzt wird.

### Entscheidungen (Umsetzung)

- **`OPEN-02` (App-Klone und Arbeitsprofile).** Für v1.0 ausdrücklich auf **nach v1.0
  verschoben**; als bekannte Umgehung bereits im Datenschutz-Bildschirm (`PrivacyScreen`,
  ROB-30) aufgeführt.
- **Signaturstrategie für F-Droid.** F-Droid baut aus den Quellen und signiert eigene
  Builds selbst; im Repository liegt der unsignierte, bit-für-bit reproduzierbare
  Release-Build (`app-release-unsigned.apk`, ARC-40). Für Direktinstallation/Sideloading
  wird ein separater Signaturschlüssel **außerhalb** des Repositories verwendet.
- **Erstnutzung / Veröffentlichung.** Fassung `0.1.0` wird zunächst selbst gebaut und auf
  dem Zielgerät vollständig nach [pruefprotokoll.md](../pruefprotokoll.md) (M01–M21)
  abgenommen; Veröffentlichung über F-Droid (inkl. Tag `v0.1.0`, Befüllen von `commit:`
  in `metadata/de.stundentakt.yml` und Behebung von Befund B05 App-Icon) erfolgt erst
  nach abgeschlossenem Protokolldurchlauf.
