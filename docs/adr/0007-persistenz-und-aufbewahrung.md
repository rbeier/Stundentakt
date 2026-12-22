# ADR-0007 — Room als Persistenz, Aufbewahrung maximal 24 Stunden

Status: akzeptiert
Datum: 2026-12-22

## Kontext

Zwei Fragen hängen zusammen: womit gespeichert wird, und wie lange. Gleitende Fenster
([ADR-0003](0003-fenstermodi-waehlbar.md)) erzwingen das Speichern einzelner
Nutzungssegmente — und damit genau die Art von Verhaltensdaten, die die App eigentlich
nicht anhäufen will.

## Optionen Technik

1. **Nur DataStore / JSON-Datei** — eine Abhängigkeit weniger. Für Segmente mit
   Zeitbereichsabfragen aber unpassend; es liefe auf eine selbstgebaute Abfrageschicht hinaus.
2. **SQLite direkt** — keine zusätzliche Abhängigkeit, aber viel Standardcode und manuelle
   Migrationen.
3. **Room** — eine Abhängigkeit plus KSP, dafür typsichere Abfragen, geprüfte Migrationen
   und testbare DAOs.

## Optionen Aufbewahrung

- Nichts speichern außer dem Zählerstand — gleitende Fenster wären damit unmöglich.
- Nur heute — reicht für gleitende Fenster bis 24 h und erlaubt eine Tagesanzeige.
- 7 bis 30 Tage Verlauf — legt ein detailliertes Nutzungsprofil an.

## Entscheidung

Room als Persistenz. Nutzungssegmente werden **maximal 24 Stunden** aufbewahrt und danach
gelöscht. Sichtbar ist nur der aktuelle Fensterstand und der heutige Gesamtverbrauch je Plan.

## Konsequenzen

- Gleitende Fenster sind auf 24 h begrenzt ([PLAN-25](../requirements/02-planmodell.md)).
- Es gibt keinen Mehrtagesverlauf, keine Diagramme, keinen Export
  ([PRIV-31](../requirements/07-datenschutz.md)). Das ist ein bewusster Verzicht auf Funktion zugunsten
  der Datensparsamkeit — und kein Zufall, sondern eines der vier Ziele.
- Segmente speichern die Plan-ID statt des Paketnamens ([PRIV-20](../requirements/07-datenschutz.md)),
  damit selbst ein Auslesen der Datenbank keine App-genaue Historie preisgibt.
- Das Aufräumen muss an drei Stellen angestoßen werden — App-Start, Systemstart, stündlich
  ([PRIV-21](../requirements/07-datenschutz.md)) — da ohne Netz und ohne Hintergrunddienst kein
  verlässlicher Scheduler mitläuft.
- KSP im Build. Akzeptiert, weil Room die Alternative „SQLite von Hand" deutlich überwiegt.
