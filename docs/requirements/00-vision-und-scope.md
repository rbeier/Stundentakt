# Vision und Scope

## Problem

Androids eingebaute App-Timer (Digital Wellbeing) rechnen **pro Tag** ab. Ein Tageslimit
von 30 Minuten Instagram lässt sich in einer einzigen Sitzung verbrauchen — genau das
Nutzungsmuster, das vermieden werden soll. Problematisch ist nicht die Gesamtdauer,
sondern die **ununterbrochene Sitzung** und der reflexhafte Griff zum Gerät.

Dazu kommt: Ein Tageslimit ist mit zwei Taps abgeschaltet. Es gibt keinen Widerstand
in dem Moment, in dem der Widerstand gebraucht wird.

## Lösung in einem Satz

Stundentakt begrenzt ausgewählte Apps auf ein kleines Kontingent pro Stunde
(z. B. 5 Minuten) und macht das Abschalten dieser Regel bewusst unbequem.

## Ziele

- **Z1 — Stundenbasierte Kontingente.** Nutzungsbudgets auf Fenstern deutlich unter
  einem Tag, wahlweise an der Uhr ausgerichtet oder gleitend.
- **Z2 — Wirksame Reibung.** Das Lockern oder Abschalten einer Regel kostet
  spürbar Zeit oder Aufwand, ist aber nie unmöglich.
- **Z3 — Nachweisbare Datensparsamkeit.** Die App kann technisch keine Daten abfließen
  lassen, nicht nur „tut es nicht". Siehe [07-datenschutz.md](07-datenschutz.md).
- **Z4 — Minimalismus.** Wenige Bildschirme, wenige Konzepte. Jede Funktion muss sich
  gegen ihr Weglassen rechtfertigen. Bei Fremdbibliotheken zählt nicht die Anzahl, sondern
  ob sie den Berechtigungsabdruck vergrößern ([ADR-0009](../adr/0009-technologie-stack.md)).

## Nicht-Ziele

Bewusst ausgeschlossen, damit der Scope stabil bleibt:

- **Kein Konto, keine Cloud, kein Sync** zwischen Geräten.
- **Kein Website-Blocking.** Instagram im Browser wird nicht erfasst. Siehe
  [08-robustheit.md](08-robustheit.md) → bekannte Lücken.
- **Kein Fremdkontroll-Modus** (Eltern, Partner, Arbeitgeber). Stundentakt ist ein
  Werkzeug zur Selbstbindung; ein zweiter Nutzer als Schlüsselhalter ist nicht vorgesehen.
- **Kein Deinstallationsschutz / kein Device Admin.** Siehe [ADR-0010](../adr/0010-kein-deinstallationsschutz.md).
- **Keine Gamification**, keine Streaks, keine Punkte, keine Belohnungen.
- **Keine Langzeitstatistik.** Nur der heutige Verbrauch ist sichtbar, siehe [ADR-0007](../adr/0007-persistenz-und-aufbewahrung.md).
- **Keine Benachrichtigungsfilterung.** Stundentakt blockiert Nutzung, nicht Push-Nachrichten.
- **Kein iOS, kein Tablet-spezifisches Layout, kein Wear OS.**

## Zielnutzer

Eine einzelne, technisch versierte Person auf ihrem eigenen Gerät. Die App wird nicht
für einen anonymen Massenmarkt gebaut; Verständlichkeit für absolute Laien ist kein
primäres Qualitätsziel, Robustheit und Datensparsamkeit schon.

## Erfolgskriterien

Die erste Version gilt als erfolgreich, wenn:

- **E1** — Ein Plan „Social Media: 5 Min je Stunde, Instagram + TikTok" lässt sich in
  unter 60 Sekunden anlegen.
- **E2** — Nach Verbrauch des Kontingents erscheint die Sperre innerhalb von **1 Sekunde**
  nach dem Öffnen der App, in mindestens 99 von 100 Versuchen.
- **E3** — Ein Gerät-Neustart setzt weder Kontingente zurück noch deaktiviert die Durchsetzung.
- **E4** — Das Abschalten eines aktiven Plans dauert mindestens 90 Sekunden oder erfordert
  einen selbst getippten Begründungstext.
- **E5** — Die installierte APK deklariert **keine** `INTERNET`-Berechtigung. Automatisiert geprüft.
- **E6** — Der Akkuverbrauch der App liegt im Tagesmittel unter 1 % (Messung: Akku-Statistik
  des Systems über 24 h normaler Nutzung).

## Abgrenzung zu bestehenden Apps

Zweck dieser Notiz ist nicht Wettbewerbsanalyse, sondern die Erinnerung daran, welche
Eigenschaft Stundentakt überhaupt rechtfertigt: Apps wie *Digital Wellbeing*, *StayFree*
oder *ActionDash* bieten Tageslimits und ausführliche Statistiken. Stundentakt tauscht die
Statistik gegen das kurze Abrechnungsfenster und die Datensparsamkeit ein. Fällt eine
dieser beiden Eigenschaften weg, verliert das Projekt seine Daseinsberechtigung.
