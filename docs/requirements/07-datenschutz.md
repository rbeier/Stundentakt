# Datenschutz

Die App erhält mit Bedienungshilfen- und Overlay-Zugriff zwei der mächtigsten Privilegien,
die Android kennt. Das Gegengewicht ist, dass ein Datenabfluss nicht durch Absicht,
sondern durch **Bauart** ausgeschlossen sein soll.

Entscheidungen: [ADR-0006](../adr/0006-kein-netzwerkzugriff.md),
[ADR-0007](../adr/0007-persistenz-und-aufbewahrung.md),
[ADR-0001](../adr/0001-vertrieb-ueber-f-droid.md).

## Grundsatz

- **PRIV-01** (MUSS) Die App MUSS ohne jeden Netzwerkzugriff lauffähig sein und ihn
  technisch nicht herstellen können.
- **PRIV-02** (MUSS) Es werden keine Daten an Dritte übertragen — auch nicht an den
  Entwickler, auch nicht aggregiert, auch nicht bei Abstürzen.
- **PRIV-03** (MUSS) Es gibt keine Konten, keine Geräte-IDs, keine Kennungen, die über
  die Installation hinaus Bestand haben.

## Technische Absicherung

- **PRIV-10** (MUSS) `INTERNET` und `ACCESS_NETWORK_STATE` werden nicht deklariert. Im
  Manifest steht zusätzlich `tools:node="remove"` für beide, damit eine Abhängigkeit sie
  nicht per Manifest-Merger einschleust.
- **PRIV-11** (MUSS) Der Build bricht ab, wenn das zusammengeführte Manifest eine
  Berechtigung enthält, die nicht auf der Positivliste steht — Netzwerkberechtigungen sind
  davon der wichtigste, aber nicht der einzige Fall. Damit ist auch abgedeckt, dass eine
  Fremdbibliothek unbemerkt Berechtigungen nachträgt
  ([ARC-10](10-architektur-und-stack.md), [ARC-14](10-architektur-und-stack.md)).
- **PRIV-12** (MUSS) `android:allowBackup="false"` und `android:dataExtractionRules`, die
  Cloud- und Geräte-zu-Gerät-Übertragung ausschließen. Ohne das landen Pläne und Verbrauch
  im Google-Konto-Backup — ein Datenabfluss durch Voreinstellung.
- **PRIV-13** (MUSS) Keine Analytics-, Crash-Reporting- oder Werbebibliotheken. Keine
  Google Play Services, keine Firebase ([ADR-0001](../adr/0001-vertrieb-ueber-f-droid.md)).
- **PRIV-14** (MUSS) Im Release-Build werden Log-Aufrufe durch die Verschleierungsregeln
  entfernt, damit Paketnamen nicht im Systemlog landen.
- **PRIV-15** (MUSS) Der `AccessibilityService` wird mit `canRetrieveWindowContent="false"`
  registriert und abonniert ausschließlich `typeWindowStateChanged`. Fensterinhalte,
  Texte und Eingaben werden damit vom System gar nicht erst geliefert.
- **PRIV-16** (MUSS) Keine exportierten Komponenten außer der Launcher-Activity und dem
  Boot-Receiver. Kein `ContentProvider`, kein exportierter Broadcast-Empfänger, der
  Zustand verändern kann.
- **PRIV-17** (SOLL) Keine Zwischenablage-, Kamera-, Mikrofon-, Standort- oder
  Kontaktzugriffe — weder deklariert noch im Code vorhanden.

## Welche Daten die App überhaupt speichert

| Daten | Zweck | Aufbewahrung |
|---|---|---|
| Pläne (Name, Apps, Kontingent, Fenster, Geltungszeiten) | Kernfunktion | bis zum Löschen durch den Nutzer |
| Verbrauch je Plan im aktuellen Fenster | Abrechnung | bis zum Fensterwechsel |
| Nutzungssegmente (Plan-ID, Start, Ende) | gleitende Fenster, Tagesanzeige | **maximal 24 Stunden**, dann gelöscht |
| Einstellungen (Wartezeit, Mindestzeichen, Theme) | Konfiguration | bis zur Änderung |

- **PRIV-20** (MUSS) Segmente speichern die **Plan-ID**, nicht den Paketnamen. Wer die
  Datenbank liest, sieht keine Historie „welche App wann", sondern nur „welcher Plan wie lange".
- **PRIV-21** (MUSS) Segmente älter als 24 Stunden werden gelöscht — beim App-Start, beim
  Systemstart und mindestens einmal pro Stunde während des Betriebs.
- **PRIV-22** (MUSS) Begründungstexte aus dem Reibungstor werden **nie** persistiert
  ([FRI-21](05-reibung.md)).
- **PRIV-23** (MUSS) Es wird nicht gezählt oder gespeichert, wie oft die Reibung
  durchlaufen oder abgebrochen wurde.
- **PRIV-24** (SOLL) Die Einstellungen bieten „Alle Daten löschen", das Datenbank und
  Einstellungen in einem Schritt zurücksetzt — und zwar ohne Reibung, weil der Nutzer
  damit auch alle Pläne verliert und sich nichts erschleicht.

## Keine Langzeitstatistik

- **PRIV-30** (MUSS) Sichtbar ist nur der Verbrauch des aktuellen Fensters und die Summe
  des heutigen Tages je Plan.
- **PRIV-31** (MUSS) Es gibt keinen Verlauf über mehrere Tage, keine Diagramme, keinen
  Export. Begründung: Ein Nutzungsprofil auf dem Gerät ist ein Datenschutzrisiko ohne
  Gegenwert für das Ziel der App.

## Transparenz

- **PRIV-40** (SOLL) Ein Bildschirm „Datenschutz" in den Einstellungen listet in
  Alltagssprache: welche Berechtigungen bestehen, was damit möglich wäre, was die App
  tatsächlich tut, und was sie technisch nicht kann.
- **PRIV-41** (SOLL) Der Quelltext ist öffentlich und der Build reproduzierbar, damit die
  Behauptungen überprüfbar sind und nicht geglaubt werden müssen.

## Abnahmekriterien

- `aapt dump badging` auf der Release-APK: keine Netzwerkberechtigung.
- Gerät im Flugmodus: volle Funktionalität.
- Netzwerkmitschnitt über 24 h Betrieb: keine ausgehende Verbindung.
- 25 Stunden nach einer Nutzung: kein Segment dieser Nutzung mehr in der Datenbank.
- `adb backup` liefert keine App-Daten.
