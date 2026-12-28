# Berechtigungen und Onboarding

Stundentakt braucht wenige, aber tiefgreifende Privilegien. Jedes einzelne muss sich
rechtfertigen und dem Nutzer erklärt werden.

## Deklarierte Berechtigungen

| Berechtigung | Zweck | Typ |
|---|---|---|
| `BIND_ACCESSIBILITY_SERVICE` | Vordergrund-App erkennen ([ENF-01](04-durchsetzung.md)); technisch als `android:permission` am `<service>`, nicht als `uses-permission` | Systemeinstellungen |
| `SYSTEM_ALERT_WINDOW` | Blockier-Overlay ([ENF-10](04-durchsetzung.md)) | Spezialzugriff |
| `RECEIVE_BOOT_COMPLETED` | Zustand nach Neustart wiederherstellen ([08-robustheit.md](08-robustheit.md)) | normal |
| `POST_NOTIFICATIONS` | nur falls Statusbenachrichtigung umgesetzt wird (KANN) | Laufzeit |

- **PERM-01** (MUSS) Mehr als diese Berechtigungen werden **nicht** deklariert. Im gemergten
  Manifest stehen als `uses-permission` genau drei Einträge (`SYSTEM_ALERT_WINDOW`,
  `RECEIVE_BOOT_COMPLETED`, `POST_NOTIFICATIONS`); `BIND_ACCESSIBILITY_SERVICE` steht am
  Dienst und kann nur vom System gehalten werden.
- **PERM-02** (MUSS) `INTERNET` wird nicht deklariert und per Manifest-Merger-Regel aktiv
  entfernt, falls eine Abhängigkeit sie einträgt. Siehe [07-datenschutz.md](07-datenschutz.md).
- **PERM-03** (MUSS) `QUERY_ALL_PACKAGES` wird **nicht** verwendet. Die App-Liste wird
  über eine `<queries>`-Deklaration auf Apps mit `CATEGORY_LAUNCHER` beschränkt
  ([PLAN-13](02-planmodell.md)).
- **PERM-04** (MUSS) `PACKAGE_USAGE_STATS` wird nicht benötigt, weil die Erkennung
  ereignisbasiert erfolgt ([ADR-0002](../adr/0002-vordergrunderkennung-accessibility.md)).
- **PERM-05** (MUSS) Keine Device-Admin- oder Device-Owner-Rolle
  ([ADR-0010](../adr/0010-kein-deinstallationsschutz.md)).
- **PERM-06** (MUSS) Kein Vordergrunddienst. Der `AccessibilityService` ist bereits
  dauerhaft gebunden; ein zusätzlicher Dienst würde nur eine weitere Berechtigung und eine
  dauerhafte Benachrichtigung kosten.

## Onboarding

- **ONB-01** (MUSS) Beim ersten Start erklärt ein Bildschirm in höchstens drei Sätzen,
  was die App tut und welche Berechtigungen sie dafür braucht — **bevor** eine
  Berechtigung angefragt wird.
- **ONB-02** (MUSS) Jede Berechtigung wird einzeln erklärt, mit dem konkreten Satz, was
  ohne sie nicht funktioniert.
- **ONB-03** (MUSS) Vor der Einrichtung erklärt das Onboarding, dass Stundentakt kein
  Konto benötigt und ohne Internetzugriff keine Daten senden kann. Die App erkennt,
  welche App geöffnet ist, kann aber keine Bildschirminhalte lesen. Diese Hinweise
  sind ohne Aufklappen der Berechtigungsdetails sichtbar.
- **ONB-04** (MUSS) Berechtigungen, die nur über die Systemeinstellungen erteilbar sind,
  werden per Intent direkt angesteuert; die App erkennt die Rückkehr und aktualisiert
  ihren Status ohne Neustart.
- **ONB-05** (SOLL) Das Onboarding ist überspringbar und jederzeit über die Einstellungen
  erneut aufrufbar.
- **ONB-06** (MUSS) Nach dem Onboarding führt die App direkt zum Anlegen des ersten Plans.

## Laufende Statusanzeige

- **ONB-10** (MUSS) Die Übersicht zeigt dauerhaft, ob die Durchsetzung einsatzbereit ist.
  Fehlt eine Berechtigung, steht ganz oben eine Karte mit Problem und Direktlink in die
  passenden Systemeinstellungen.
- **ONB-11** (MUSS) Fehlt die Bedienungshilfen-Berechtigung, MÜSSEN alle Pläne sichtbar
  als „nicht durchgesetzt" markiert sein — kein stiller Ausfall.
- **ONB-12** (SOLL) Die App weist einmalig auf herstellerspezifische Akku-Optimierung hin,
  wenn das Gerät von einem Hersteller stammt, der Hintergrunddienste aggressiv beendet,
  und verlinkt die passende Systemeinstellung.

## Abnahmekriterien

- Frische Installation → Erklärung erscheint vor jeder Berechtigungsabfrage.
- `aapt dump permissions` auf der Release-APK listet genau die Tabelle oben.
- Bedienungshilfen deaktivieren → Übersicht zeigt innerhalb von 2 Sekunden die Warnkarte.
- App-Auswahlliste enthält keine Apps ohne Launcher-Symbol.
