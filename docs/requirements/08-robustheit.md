# Robustheit

Welche Ausfälle und Umgehungen abgefangen werden — und welche bewusst nicht.
Entscheidungen: [ADR-0008](../adr/0008-monotone-zeitbasis.md),
[ADR-0010](../adr/0010-kein-deinstallationsschutz.md).

## Neustart

- **ROB-01** (MUSS) Nach einem Neustart MUSS die Durchsetzung ohne Zutun des Nutzers
  wieder greifen. Android startet aktivierte Bedienungshilfen-Dienste selbst; die App
  verlässt sich nicht allein darauf, sondern stellt ihren Zustand zusätzlich über einen
  `BOOT_COMPLETED`-Empfänger wieder her.
- **ROB-02** (MUSS) Verbrauch bleibt über den Neustart erhalten. Ein Neustart darf kein
  Kontingent zurücksetzen.
- **ROB-03** (MUSS) Eine beim Herunterfahren laufende Sitzung wird mit dem letzten
  persistierten Stand abgeschlossen; höchstens 15 Sekunden gehen verloren
  ([MEAS-05](03-messung-und-abrechnung.md)).
- **ROB-04** (MUSS) Die monotone Uhr beginnt nach einem Neustart wieder bei null. Jedes
  gespeicherte Segment MUSS daher eine **Boot-Kennung** tragen; monotone Werte aus einem
  früheren Boot-Zyklus dürfen nicht mit aktuellen verglichen werden.

## Zeitmanipulation

- **ROB-10** (MUSS) Dauermessung erfolgt über die monotone Uhr und ist durch Verstellen
  der Systemzeit nicht beeinflussbar ([MEAS-10](03-messung-und-abrechnung.md)).
- **ROB-11** (MUSS) Die App lauscht auf `ACTION_TIME_CHANGED` und
  `ACTION_TIMEZONE_CHANGED`.
- **ROB-12** (MUSS) Bei festen Fenstern wird das Fensterende **doppelt** gespeichert: als
  Wanduhrzeit und als monotoner Zeitpunkt. Das Fenster endet beim **späteren** der beiden.
  Die Uhr zurückzustellen verlängert damit die Sperre, statt sie aufzuheben.
- **ROB-13** (MUSS) Ein erkannter Rückwärtssprung der Wanduhrzeit darf niemals Verbrauch
  verringern oder ein Fenster vorzeitig beenden.
- **ROB-14** (SOLL) Nach einem erkannten Zeitsprung von mehr als 5 Minuten zeigt die App
  beim nächsten Öffnen einen neutralen Hinweis, dass die Systemzeit geändert wurde und
  die Kontingente davon unberührt bleiben.
- **ROB-15** (MUSS) Rückwärtssprünge über eine Fenstergrenze hinweg (Uhr von 11:05 auf
  10:05) dürfen den Verbrauch des bereits abgeschlossenen Fensters nicht wiederbeleben.
  Maßgeblich ist stets die monotone Zeitachse seit Fensterbeginn.

## Prozessabbruch und Systemeigenheiten

- **ROB-20** (MUSS) Jeder Zustand, der für die Durchsetzung nötig ist, liegt persistent
  vor. Der Dienst darf nach einem Neustart aus der Datenbank vollständig rekonstruieren,
  wo er war.
- **ROB-21** (SOLL) Herstellerspezifisches Beenden von Hintergrundprozessen wird nicht
  bekämpft, aber adressiert: einmaliger Hinweis zur Akku-Optimierung
  ([ONB-12](06-berechtigungen-und-onboarding.md)).
- **ROB-22** (SOLL) Die Datenbankzugriffe im Durchsetzungspfad MÜSSEN so schlank sein,
  dass sie die 1-Sekunden-Grenze aus [ENF-05](04-durchsetzung.md) auch auf langsamen
  Geräten halten. Der aktuelle Verbrauchsstand wird im Speicher gehalten und nur
  geschrieben, nicht gelesen.

## Bewusst nicht abgesichert

Diese Umgehungen sind bekannt und akzeptiert. Sie aufzulisten ist Teil der Ehrlichkeit
der App gegenüber ihrem Nutzer.

| Umgehung | Warum nicht abgesichert |
|---|---|
| App deinstallieren | Erforderte Device-Admin-Rechte, [ADR-0010](../adr/0010-kein-deinstallationsschutz.md) |
| Bedienungshilfen-Berechtigung entziehen | Nicht verhinderbar; die App zeigt den Ausfall nur sichtbar an |
| Abgesicherter Modus / Zweitprofil / Gastmodus | Systemfunktionen, nicht blockierbar |
| Dieselbe Inhalte im Browser (instagram.com) | Erforderte Browser-Integration oder VPN; beides widerspricht Scope und Datenschutz |
| Zweite Instanz derselben App (App-Klone, Arbeitsprofil) | Anderer Paketname bzw. anderes Profil; könnte später als Option ergänzt werden |
| Inhalte in einer anderen, nicht erfassten App | Grundsätzliche Grenze jeder Blockierlösung |
| Gerät zurücksetzen | Offensichtlich |

- **ROB-30** (SOLL) Diese Liste ist im Datenschutz-/Infobildschirm der App sichtbar, damit
  keine falsche Sicherheit entsteht.

## Abnahmekriterien

- Neustart mitten im Kontingent → verbleibende Zeit ist unverändert.
- Systemzeit um 1 h zurück, während ein Plan gesperrt ist → Sperre bleibt bis zur
  ursprünglichen monotonen Endzeit bestehen.
- Systemzeit um 1 h vor → das feste Fenster wechselt normal, kein doppeltes Kontingent
  innerhalb derselben realen Stunde.
- App-Prozess per `adb shell am force-stop` beenden, blockierte App öffnen → Overlay
  erscheint wieder (Dienst wird vom System neu gebunden).
