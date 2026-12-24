# ADR-0005 — Reibung: warten oder begründen

Status: ersetzt durch [ADR-0014](0014-reibung-feste-wartezeit.md)
Datum: 2026-12-22

## Kontext

Ein Limit, das in zwei Sekunden abschaltbar ist, wirkt nicht. Gleichzeitig soll die App den
Nutzer nicht aussperren oder bevormunden — das Gerät gehört ihm.

## Optionen zur Art der Hürde

1. **Nur Wartezeit** — einfach, aber absitzbar und in manchen Situationen schlicht nervig.
2. **Nur Begründungstext** — erfordert bewusste Formulierung, ist aber für jemanden mit
   schneller Tastatur kaum eine Hürde.
3. **Beide, Nutzer wählt** — deckt beide Situationen ab: wer wirklich einen Grund hat,
   schreibt ihn; wer nur dem Impuls folgt, muss warten.
4. **PIN, die jemand anderes kennt** — widerspricht dem Nicht-Ziel „kein Fremdkontroll-Modus".

## Entscheidung

Option 3, beide Wege gleichwertig nebeneinander.

## Zu welchen Aktionen

Reibung gilt bei **jeder** Änderung an einem bestehenden Plan, auch bei verschärfenden
([FRI-01](../requirements/05-reibung.md)). Die Alternative, nur lockernde Änderungen zu bremsen, wurde
verworfen: Bei mehreren gleichzeitig geänderten Feldern ist „lockernd" nicht eindeutig
bestimmbar, und jede Ausnahme wird zur Umgehung. Das Anlegen neuer Pläne bleibt frei, und
das Verschärfen der Reibungseinstellungen selbst ebenfalls
([FRI-03](../requirements/05-reibung.md), [FRI-05](../requirements/05-reibung.md)).

## Parameterwahl

- **90 Sekunden** stammen aus der Vorgabe. Lang genug, dass ein Impuls abklingt, kurz
  genug, dass ein echtes Anliegen nicht scheitert. Einstellbar 30 s bis 10 min.
- **120 Zeichen** sind etwa zwei Sätze — genug, dass Tippen länger dauert als Nachdenken,
  wenig genug, um nicht schikanös zu wirken. Einstellbar 60 bis 500.
- **Countdown wird bei Verlassen zurückgesetzt**, nicht pausiert
  ([FRI-12](../requirements/05-reibung.md)). Sonst ließe sich die Wartezeit in der gesperrten App
  absitzen, womit die Hürde nichts mehr kostet.
- **Freigabefenster von 5 Minuten** ([FRI-30](../requirements/05-reibung.md)), weil sonst jedes
  einzelne geänderte Feld eine eigene Reibung auslösen würde und der Editor unbenutzbar wäre.

## Konsequenzen

- Der Begründungstext wird nie gespeichert ([FRI-21](../requirements/05-reibung.md)). Er ist ein
  Werkzeug zum Innehalten, kein Protokoll. Eine Historie wäre zudem ein Datenschutzrisiko
  und würde zu Selbstbewertung einladen.
- Die App bewertet den Inhalt des Textes nicht. Geprüft werden nur Länge und Wortanzahl
  ([FRI-23](../requirements/05-reibung.md)).
- Die Reibung ist umgehbar, indem man die App deinstalliert. Das ist akzeptiert
  ([ADR-0010](0010-kein-deinstallationsschutz.md)).
