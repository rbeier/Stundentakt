# ADR-0015 — Blockierte App beim Anzeigen des Overlays minimieren

Status: akzeptiert
Datum: 2026-12-26
Ergänzt: [ADR-0004](0004-blockade-per-overlay.md)

## Kontext

Ein Vollbild-Overlay (`TYPE_APPLICATION_OVERLAY`) aus [ADR-0004](0004-blockade-per-overlay.md)
ist keine Activity. Die darunterliegende App bleibt für Android im Zustand `RESUMED` und erhält
weder `onPause()` noch `onStop()`.

In der Praxis laufen Kurzvideos (z. B. Instagram Reels, TikTok) dadurch häufig hinter dem
Overlay weiter. Ein testweise eingesetzter `AudioFocusRequest` (`AUDIOFOCUS_GAIN`) hielt die
Wiedergabe nicht zuverlässig an — insbesondere bei stumm geschalteten Videos oder Playern, die
Audio-Fokus ignorieren — und konnte zudem parallel laufende Hintergrundmusik ungewollt pausieren.

## Optionen

1. **Nur Audio-Fokus / `KEYCODE_MEDIA_PAUSE` senden** — keine neue Berechtigung, aber nur ein
   unverbindliches Signal; stumme Videos laufen weiter, andere Medien-Apps können mit pausiert
   werden.
2. **Gezielt per Paketname pausieren (`MediaSessionManager.getActiveSessions`)** — erfordert
   einen `NotificationListenerService` (neue mächtige Spezialberechtigung) und verstößt damit
   gegen [PERM-01](../requirements/06-berechtigungen-und-onboarding.md).
3. **Overlay zeigen und die App sofort per `GLOBAL_ACTION_HOME` minimieren** — ohne neue
   Berechtigung, nutzt den bestehenden `AccessibilityService`, löst bei der Fremd-App zuverlässig
   `onPause()`/`onStop()` aus und lässt das erklärende Overlay sichtbar über dem Startbildschirm.
4. **Minimieren plus eigene Block-Activity** — sauber im Aufgabenmodell, aber mit den in
   [ADR-0004](0004-blockade-per-overlay.md) verworfenen Nachteilen (Eintrag im Aufgabenwechsler,
   Übergangsflackern).

## Entscheidung

Option 3 als Ergänzung zu [ADR-0004](0004-blockade-per-overlay.md).

- Sobald das Blockier-Overlay erfolgreich angezeigt wurde, ruft `OverlayBlockPresenter` sofort
  `goHome()` (`GLOBAL_ACTION_HOME`) auf.
- `EnforcementRuntime` unterdrückt das direkt durch diesen Home-Wechsel ausgelöste `HideBlock`
  des Startbildschirms innerhalb eines kurzen Zeitfensters (1,5 s) und merkt sich das
  Startbildschirm-Paket, ohne `<queries>` zu erweitern
  ([PERM-03](../requirements/06-berechtigungen-und-onboarding.md)).
- Sobald der Nutzer danach zu einer anderen App wechselt, der Bildschirm ausgeht oder ein
  eingehender Anruf eintrifft, wird das Overlay weiterhin sofort entfernt.
- Der experimentelle `AudioFocusRequest`-Ansatz wird entfernt.
- Die Grundentscheidung aus [ADR-0004](0004-blockade-per-overlay.md) (Vollbild-Overlay, keine
  „noch 5 Minuten“-Schaltfläche, keine Planänderung im Overlay) bleibt unverändert.

## Konsequenzen

- Blockierte Apps werden zuverlässig pausiert (auch stumm); Hintergrundmusik in anderen Apps
  bleibt unberührt.
- „Zum Startbildschirm“ und die Zurück-Taste schließen das Overlay ohne zweites `goHome()`,
  solange das erste Minimieren erfolgreich war — ein kurzes Aufblitzen der blockierten App
  beim Schließen entfällt.
- Schlägt das erste Minimieren fehl (z. B. Dienst kurz getrennt), verhält sich das Overlay wie
  bisher und ruft `goHome()` beim Schließen bzw. nach Anrufende erneut auf.
- Bei einem eingehenden Anruf während eines bereits minimierten Overlays wird das Overlay
  dauerhaft verworfen, damit es nach Gesprächsende nicht über dem Startbildschirm zurückkehrt.
- Ein erneutes Drücken oder Wischen auf die Home-Geste über dem bereits offenen Startbildschirm
  löst unter Umständen kein weiteres Fenster-Ereignis aus; das Overlay wird dann über
  „Zum Startbildschirm“ oder Zurück geschlossen ([ENF-16](../requirements/04-durchsetzung.md)
  wurde entsprechend angepasst).
- `DefaultEnforcementEngine`, `BlockPresenter` und die Schnittstellenverträge in
  [`docs/plans/README.md`](../plans/README.md) bleiben unverändert.
- Das tatsächliche Verhalten mit Instagram Reels, TikTok, paralleler Musik und eingehenden
  Anrufen wird auf dem echten Gerät geprüft ([Plan 10](../plans/10-abnahme-und-release.md)).
