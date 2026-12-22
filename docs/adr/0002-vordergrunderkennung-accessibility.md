# ADR-0002 — Vordergrund-Erkennung per AccessibilityService

Status: akzeptiert
Datum: 2026-12-22

## Kontext

Die App muss wissen, welche App gerade im Vordergrund ist, und das zuverlässig und
verzögerungsarm ([ENF-05](../requirements/04-durchsetzung.md)). Android bietet dafür zwei Wege.

## Optionen

1. **`UsageStatsManager` mit Polling** — Berechtigung `PACKAGE_USAGE_STATS`. Erfordert
   Abfragen im Sekundentakt aus einem Vordergrunddienst. Folgen: spürbarer Akkuverbrauch,
   Verzögerung von bis zu einer Sekunde und mehr, auf manchen Geräten verzögerte
   Ereignisse, zusätzlich ein Vordergrunddienst samt dauerhafter Benachrichtigung.
2. **`AccessibilityService` mit `TYPE_WINDOW_STATE_CHANGED`** — ereignisgesteuert, nahezu
   verzögerungsfrei, kein Polling, kein zusätzlicher Dienst. Dafür ein sehr mächtiges
   Privileg, das grundsätzlich Bildschirminhalte lesen könnte.
3. **Beides kombiniert** — Ereignisse plus Kreuzprüfung. Mehr Robustheit, aber zwei
   kritische Berechtigungen und mehr Code.

## Entscheidung

Option 2. Der `AccessibilityService` ist die einzige Erkennungsquelle, konfiguriert mit
`canRetrieveWindowContent = false` und ausschließlich `typeWindowStateChanged`.

## Konsequenzen

- Geringster Akkuverbrauch und beste Latenz; `PACKAGE_USAGE_STATS` und der
  Vordergrunddienst entfallen ([PERM-04](../requirements/06-berechtigungen-und-onboarding.md),
  [PERM-06](../requirements/06-berechtigungen-und-onboarding.md)).
- Das Privileg wirkt für Nutzer bedrohlich. Gegenmaßnahme: ehrliche Erklärung im
  Onboarding ([ONB-03](../requirements/06-berechtigungen-und-onboarding.md)), fehlender
  Netzwerkzugriff ([ADR-0006](0006-kein-netzwerkzugriff.md)), offener Quelltext.
- Die Ereignisfilterung muss sorgfältig sein: Statusleiste, Lautstärkeregler und
  Tastatur dürfen keine Sitzung beenden ([ENF-03](../requirements/04-durchsetzung.md)).
- Offen: Ob der Wechsel *weg* von einer App auf dem Zielgerät zuverlässig gemeldet wird
  ([OPEN-01](../requirements/10-architektur-und-stack.md)). Falls nicht, wird während aktiver Sitzungen
  ein leichter Heartbeat ergänzt — das wäre eine Revision dieses ADR.
- Eine Beschränkung des Dienstes auf die überwachten Paketnamen wurde verworfen: dann
  blieben Wechsel zu nicht überwachten Apps unsichtbar und Sitzungen würden nie enden.
