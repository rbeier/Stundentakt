# ADR-0010 — Kein Deinstallationsschutz, kein Device Admin

Status: akzeptiert
Datum: 2026-12-22

## Kontext

Die wirksamste Umgehung ist, Stundentakt zu deinstallieren oder ihm die
Bedienungshilfen-Berechtigung zu entziehen. Beides ließe sich mit einer
Device-Admin-Rolle erschweren.

## Optionen

1. **Device Admin anfordern** und Deinstallation blockieren. Sehr starke Bindung, aber:
   die App bekommt Rechte, die weit über ihren Zweck hinausgehen; das Abschalten wird für
   den Nutzer zum Kampf mit dem eigenen Gerät; im Fehlerfall bleibt eine kaputte App
   unentfernbar zurück; F-Droid und Nutzer sehen solche Rechte zu Recht kritisch.
2. **Nichts tun** und den Ausfall lediglich sichtbar machen.
3. **Selbstüberwachung** — erkennen, dass Dienst oder Berechtigung weg sind, und dauerhaft
   warnen. Mittelweg, aber zusätzlicher Code und eine Dauerbenachrichtigung.

## Entscheidung

Option 2. Kein Device Admin, keine Device-Owner-Rolle, kein Deinstallationsschutz. Eine
aktive Selbstüberwachung mit Dauerbenachrichtigung wird vorerst **nicht** umgesetzt; die
Übersicht zeigt fehlende Berechtigungen jedoch unübersehbar an
([ONB-10](../requirements/06-berechtigungen-und-onboarding.md), [ONB-11](../requirements/06-berechtigungen-und-onboarding.md)).

## Konsequenzen

- Die App ist jederzeit entfernbar. Das ist Haltung, nicht Nachlässigkeit: Stundentakt ist
  ein Werkzeug zur Selbstbindung, kein Kontrollinstrument.
- Wirksamkeit entsteht allein aus Reibung, nicht aus Zwang
  ([ADR-0005](0005-reibung-wartezeit-oder-begruendung.md)).
- Eine Liste der bekannten Umgehungen wird offen dokumentiert und in der App gezeigt
  ([ROB-30](../requirements/08-robustheit.md)), damit keine falsche Sicherheit entsteht.
- Deinstalliert man die App, ist jemand, der sich binden wollte, ungebremst. Dieses Risiko
  wird bewusst getragen; der Gegenentwurf wäre eine App, die man nicht mehr loswird.
