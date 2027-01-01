# AGENTS.md

Leitplanken für alle, die hier Code oder Dokumente ändern. Details stehen in `docs/`.

## Vor dem Anfangen

Lies den Plan aus `docs/plans/`, die darin verlinkten Anforderungen und
`docs/adr/0013-teststrategie.md`. Die Schnittstellenverträge in `docs/plans/README.md`
sind bindend — nicht „leicht besser" machen.

## Nicht verhandelbar

- **Keine `INTERNET`-Berechtigung**, keine Netzwerk- oder Telemetriebibliothek.
  Fremdbibliotheken sind erlaubt, solange sie dem Manifest keine Berechtigung hinzufügen.
- **Keine neue Berechtigung und keine neue exportierte Komponente**, ohne sie in der
  jeweiligen Positivliste zu ergänzen. Der Build prüft beides.
- **Begründungstexte aus dem Reibungstor werden nie gespeichert.** Nutzungssegmente
  verfallen nach 24 Stunden und speichern Plan-IDs, keine Paketnamen.
- **`domain` enthält keine Android-Typen.** `enforcement` greift nie auf `ui` zu.
- **Zeit nur über die `Clock`-Schnittstelle**, nie `System.currentTimeMillis` direkt.
  Dauern monoton, Wanduhr nur für Fenstergrenzen.

## Tests

Teil der Definition of Done, nicht danach. `domain` braucht ≥ 90 % Zweigabdeckung.
Kein `Thread.sleep`, keine echte Wartezeit — Testuhr setzen. Fakes vor Mocks. Jeder
behobene Fehler bekommt zuerst einen fehlschlagenden Test.

## Arbeitsweise

- **Kein Plan erweitert seinen Scope.** Fällt etwas Fehlendes auf: melden, nicht nebenbei
  einbauen.
- **Kein Plan ändert eine Entscheidung.** Wer einen ADR für falsch hält, schlägt einen
  neuen vor und hält an.
- Widersprüchliches oder Unterbestimmtes wird zurückgemeldet, nicht erfunden. Was ein Plan
  unter „Offene Punkte" führt, entscheidest du selbst und dokumentierst es dort.
- **Plan 00 (Gerätemessung) muss vor Plan 04 abgeschlossen sein.**
- **Debug-Builds laufen parallel zur Produktions-APK (`de.stundentakt`):** `debug` nutzt
  `applicationIdSuffix = ".debug"` („Stundentakt Dev“). Die Produktions-App auf dem Gerät
  nie deinstallieren oder überschreiben, wenn ein Dev-Build installiert wird.

## Konventionen

Requirement-IDs (`PLAN-03`, `ENF-07`) sind stabil und gehören in Commit-Nachrichten.
Dokumente, Oberfläche und Commits auf Deutsch, Bezeichner im Code auf Englisch.
Jede Anforderung ist genau einem Plan zugeordnet — bei Änderungen nachziehen.
