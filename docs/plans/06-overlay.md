# Plan 06 — Blockier-Overlay und Vorwarnung

## Ziel

Das sichtbare Ergebnis der ganzen App: ein ruhiges, deckendes Vollbild über der
blockierten App, das sich korrekt verhält, wenn das System etwas Wichtigeres zu tun hat.

## Abgrenzung

Keine Entscheidung darüber, *ob* blockiert wird. Keine Planbearbeitung — das Overlay
ändert nie etwas ([ADR-0012](../adr/0012-plaene-nur-in-der-app-bearbeitbar.md)).

## Voraussetzungen

Plan 04, Plan 05.

## Abgedeckte Anforderungen

[ENF-10](../requirements/04-durchsetzung.md) bis [ENF-22](../requirements/04-durchsetzung.md),
[UI-50](../requirements/09-ui.md) bis [UI-53](../requirements/09-ui.md),
[UI-07](../requirements/09-ui.md), [PLAN-06](../requirements/02-planmodell.md) (Einhaltung),
[ARC-22](../requirements/10-architektur-und-stack.md),
[PERM-02](../requirements/06-berechtigungen-und-onboarding.md) (Overlay-Berechtigung).

## Zu erstellende Artefakte

- `BlockPresenter`, der die Schnittstelle aus Plan 05 implementiert.
- Overlay-Fenster über `WindowManager` mit `TYPE_APPLICATION_OVERLAY`, Inhalt als
  `ComposeView` mit eigenem Lifecycle-, ViewModelStore- und SavedState-Besitzer.
- Darstellung: Planname, Zeitpunkt bzw. Restdauer, Schaltfläche „Zum Startbildschirm",
  optional „In Stundentakt öffnen" ([ENF-14](../requirements/04-durchsetzung.md)).
- Zurück-Taste abfangen: Overlay schließen **und** zum Startbildschirm wechseln.
- Automatisches Entfernen bei Vordergrundwechsel, bei wieder vorhandenem Kontingent, bei
  aktivem Telefongespräch und bei Vollbild-Intent-Benachrichtigungen.
- Statusleiste bleibt frei; Berührungen werden nicht durchgereicht.
- Vorwarnungs-Banner: oben, nicht interaktiv, verschwindet nach 4 s, fängt keine
  Berührungen ab.
- Rückfallebene ohne Overlay-Berechtigung: Wechsel zum Startbildschirm
  ([ENF-18](../requirements/04-durchsetzung.md)).
- Live-Aktualisierung der Restdauer, solange das Overlay sichtbar ist.

## Schnittstellen

Implementiert die von Plan 05 definierte Presenter-Schnittstelle. Erweitert die
Berechtigungs-Positivliste um `SYSTEM_ALERT_WINDOW`.

## Tests

- Compose-UI-Tests des Overlay-Inhalts: beide Textvarianten (feste Uhrzeit und Restdauer),
  Schaltflächen vorhanden, **keine** Bedienelemente, die einen Plan ändern.
- Test, der sicherstellt, dass der Overlay-Inhalt keinerlei Schreibpfad zu einem
  Repository hat — am einfachsten dadurch, dass dem Presenter nur lesende Abhängigkeiten
  übergeben werden und das als Test über die Konstruktorsignatur geprüft wird.
- Robolectric: Hinzufügen und Entfernen des Fensters am `WindowManager`, kein Leck bei
  mehrfachem `showBlock`.
- Robolectric: ohne erteilte Overlay-Berechtigung wird kein Fenster erzeugt, sondern der
  Rückfall ausgelöst.
- Zurück-Taste führt zu genau einem Startbildschirm-Wechsel, nicht zu zweien.
- Vorwarnung: erscheint, verschwindet nach 4 s, fängt keine Berührung ab.
- Manuell (Protokoll Plan 10): Overlay über einer echten Fremd-App, eingehender Anruf,
  Notruf, geteilter Bildschirm, Dunkelmodus, Schriftgröße 200 %.

## Erfolgskriterien

- [ ] Das Overlay erscheint auf dem Zielgerät in unter 1 s und verdeckt die App vollständig.
      *Offen:* braucht ein echtes Gerät mit Fremd-App (Plan 10). Gemessen ist nur das Anlegen des
      Fensters auf dem Emulator (Gerätetest, 21 ms bis Fenster angehängt und Compose-Inhalt
      aufgebaut); das sagt nichts über die Erkennungslatenz des Dienstes (ENF-05) und nichts über
      das Verdecken einer echten App.
- [ ] Ein eingehender Anruf ist jederzeit annehmbar. *Offen:* braucht einen echten Anruf (Plan 10).
      Verifiziert ist nur die Logik: wechselt der Audiomodus auf Klingeln/Gespräch, wird das
      Fenster entfernt und danach wieder angezeigt, falls es noch gewollt ist (Robolectric,
      Fake-Anrufquelle). Vollbild-Intent-Benachrichtigungen sind nur über den
      Vordergrundwechsel abgedeckt (siehe Entscheidungen) und ebenfalls ungeprüft.
- [x] Mehrfaches Öffnen und Schließen hinterlässt kein Fenster am `WindowManager` — über
      einen Zähler im Test geprüft. (`OverlayBlockPresenterTest` mit zählendem `WindowHost`:
      50 Zyklen, Hinzufügen = Entfernen; `RealWindowManagerTest` am Robolectric-`WindowManager`;
      `OverlayWindowDeviceTest`: 30 Zyklen am echten `WindowManager`, danach zeigt
      `dumpsys window` kein Overlay-Fenster mehr.)
- [x] Das Overlay enthält kein Bedienelement, das einen Plan verändert. (`BlockScreenTest`:
      genau ein klickbares Element, keine Eingabefelder, keine Schalter;
      `OverlayPresenterContractTest`: kein Konstruktorparameter aus `de.stundentakt.data`.)
- [x] `enforcement` greift nirgends auf `ui` zu ([ARC-22](../requirements/10-architektur-und-stack.md));
      der Overlay-Inhalt liegt in `enforcement` und bringt seine Compose-Bestandteile selbst mit.
      (`enforcementNeverReferencesUi` durchsucht die Quellen; eigenes `OverlayTheme`.)
- [x] Ohne Overlay-Berechtigung funktioniert die Rückfallebene. (Robolectric und Gerätetest:
      Berechtigung per `appops` entzogen, kein Fenster, genau ein Startbildschirm-Wechsel.)
      *Nicht Teil davon:* der Hinweis in der Übersicht (Plan 09).

## Offene Punkte

- Genaue Fenster-Flags. Sie sind der heikelste Teil dieses Plans: zu restriktiv blockiert
  das Overlay Systemfunktionen, zu lax lässt es Berührungen durch. Die gewählte
  Kombination ist hier zu dokumentieren.
- Ob die Schaltfläche „In Stundentakt öffnen" in der ersten Fassung mitkommt. Sie ist als
  KANN markiert; im Zweifel weglassen und später ergänzen.

### Entscheidungen (Umsetzung)

**Paket und Aufbau.** Alles liegt in `de.stundentakt.enforcement.overlay` (ARC-22: das Overlay ist Teil
von `enforcement`). `OverlayBlockPresenter` implementiert `de.stundentakt.system.BlockPresenter` aus
Plan 05; `enforcement.overlay` hängt damit von diesem einen Interface in `system` ab (umgekehrt
nutzt `system` schon `enforcement`: ein Paketzyklus auf Schnittstellenebene, den der Vertrag aus Plan 05
vorgibt, `BlockPresenter` liegt dort). Ressourcen: `res/values/strings_overlay.xml`, Präfix `overlay_`.
`AppContainer.createBlockPresenter()` liefert jetzt `OverlayBlockPresenter.create(...)`
(statt `NoopBlockPresenter`, der unverändert bleibt).

**Was ein „Overlay" in Android ist (für Einsteiger).** Eine App kann über den `WindowManager` ein eigenes
Fenster direkt auf den Bildschirm legen, ohne Activity, über allen anderen Apps. Das braucht die
Berechtigung `SYSTEM_ALERT_WINDOW` (steht schon im Manifest und in der Positivliste; hier kommt nichts
hinzu). Der Inhalt ist ein `ComposeView`. Compose erwartet eigentlich eine Activity, die Lebenszyklus,
Zustandsspeicher und ViewModel-Speicher stellt; ohne sie stürzt es beim Anhängen ab. Deshalb hängt an der
Wurzel jedes Overlay-Fensters ein eigener `OverlayLifecycleOwner`, der beim Anzeigen auf „resumed" geht
und beim Entfernen zerstört wird (Komposition wird vorher abgebaut, damit nichts hängen bleibt).

**Fenster-Flags (offener Punkt).**

| Fenster | Typ | Flags / Format | Wirkung |
|---|---|---|---|
| Blockade | `TYPE_APPLICATION_OVERLAY`, `MATCH_PARENT` × `MATCH_PARENT` | `FLAG_HARDWARE_ACCELERATED | FLAG_LAYOUT_IN_SCREEN`; `PixelFormat.OPAQUE`; `fitInsetsTypes = 0`; `layoutInDisplayCutoutMode = ALWAYS` | berührbar, fokussierbar, randlos hinter Systemleisten |
| Vorwarnung | `TYPE_APPLICATION_OVERLAY`, `MATCH_PARENT` × `WRAP_CONTENT`, `Gravity.TOP` | `NOT_FOCUSABLE | NOT_TOUCHABLE | NOT_TOUCH_MODAL | HARDWARE_ACCELERATED`; `TRANSLUCENT`; gleiche Insets | fängt nichts ab |

Begründung Blockade: *kein* `FLAG_NOT_TOUCHABLE` (sonst gingen Berührungen zur App durch, ENF-11);
*kein* `FLAG_NOT_FOCUSABLE` (sonst bekäme das Fenster die Zurück-Taste nicht, ENF-15);
`FLAG_LAYOUT_IN_SCREEN`, `fitInsetsTypes = 0` und `LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS`, damit
die Hintergrundfläche randlos hinter Status-, Navigationsleiste und Display-Cutout liegt (UI-04) —
der Inhalt selbst hält über `safeDrawingPadding()` Abstand. *Kein* `FLAG_LAYOUT_NO_LIMITS`.
Android zeichnet Systemleisten bei `TYPE_APPLICATION_OVERLAY` weiterhin darüber, sodass Status-
und Navigationsleiste bedienbar bleiben (ENF-17). `OPAQUE`, weil nichts durchscheinen darf (ENF-11,
Abnahme „Inhalt nicht lesbar"). Die Flags sind als Unit-Test festgehalten (`OverlayPresenterContractTest`).
**Ungeprüft:** das tatsächliche Verhalten der Insets auf einem Gerät mit Statusleiste. Das ATD-Emulator-Image
hat keine (Inset 0); der Gerätetest prüft die Position nur, wenn eine Statusleiste gemeldet wird.
Das gehört ins Protokoll von Plan 10, ebenso Verhalten bei Gesten-Navigation, Splitscreen und
Hersteller-ROMs.

**Name des Overlay-Fensters (ENF-16).** Wurzelansicht `OverlayRootView`, Fenstertitel
„Stundentakt-Blockade"/„Stundentakt-Vorwarnung"; keiner endet auf `Activity`. Ein Test schickt alle Klassen
des Pakets und die Titel durch den echten `ForegroundEventFilter`: Ergebnis immer `Ignore`. Was das
Android-System als Klassenname ins Ereignis schreibt, ist dadurch nicht bewiesen (Plan 10, Messprotokoll).

**Zurück-Taste und Schaltfläche (ENF-15).** Sobald das Blockier-Overlay erscheint, schickt
`OverlayBlockPresenter` die blockierte App direkt per `systemActions.goHome()` in den Hintergrund,
damit Medien-Apps (z. B. Instagram Reels, TikTok) zuverlässig per `onPause()`/`onStop()` pausieren.
`EnforcementRuntime` unterdrückt den direkt darauf folgenden `HideBlock`-Aufruf des Startbildschirms
(innerhalb eines kurzen Zeitfensters von 1,5 s), schließt das Overlay aber weiterhin sofort bei
`ScreenOff` oder beim Wechsel zu jeder anderen App. Die Schaltfläche „Zum Startbildschirm“ und die
Zurück-Taste schließen das Overlay (und rufen `goHome()` nur erneut auf, falls das erste Minimieren
fehlgeschlagen ist). Bei eingehendem Anruf während eines bereits minimierten Overlays wird das Overlay
dauerhaft verworfen, damit es nach dem Gespräch nicht über dem Startbildschirm zurückkehrt.
Der experimentelle `AudioFocusRequest`-Ansatz (`MediaAudioFocus`) wurde dadurch abgelöst und entfernt.
Die Taste wird als Tastenereignis
(beim Loslassen, nicht bei abgebrochenem) *und*, ab Android 13, als Rückruf am `OnBackInvokedDispatcher`
angenommen, weil die Zurück-Geste je nach App-Einstellung nur noch dort ankommt. Ob die Geste bei
dieser Konstellation wirklich beim Fenster ankommt, ist ungeprüft (Gerät). Schlägt `goHome()` fehl (Dienst
getrennt), wird das Overlay trotzdem entfernt, sonst bliebe es ohne Dienst für immer stehen.

**Anrufe und Vollbild-Intents (ENF-17).** Ohne `READ_PHONE_STATE` (nicht erlaubt) nutzt das Overlay den
Audiomodus (`AudioManager.OnModeChangedListener`, ab API 31, keine Berechtigung): Klingeln,
Gespräch und Anrufprüfung entfernen das Fenster; endet der Anruf und das Overlay ist noch gewollt,
erscheint es wieder. Während eines Anrufs wird kein neues Overlay gezeigt. `MODE_IN_COMMUNICATION`
(Internet-Telefonie, Sprachchat) zählt **nicht**, sonst ließe sich die Sperre mit einem Sprachchat
umgehen. Der Listener läuft nur, solange ein Overlay gewollt ist. Vollbild-Intent-Benachrichtigungen
(Wecker, Messenger-Anruf) lassen sich ohne Benachrichtigungszugriff nicht beobachten; sie starten eine
Activity, und das ist ein Vordergrundwechsel, auf den die Engine mit `HideBlock` antwortet. Das ist
eine Annahme und ungemessen. Folge für Nutzer: während eines laufenden Anrufs sind gesperrte Apps
nutzbar.

**„In Stundentakt öffnen" (offener Punkt, ENF-14, KANN).** Weggelassen. Der Editor (Plan 08) und das
Reibungstor (Plan 07) existieren zum Zeitpunkt dieses Plans noch nicht, und die Schaltfläche liefe ohne
sie ins Leere. Nachrüsten ist klein: `BlockScreen` um einen optionalen zweiten Rückruf erweitern und im
Presenter ein `openEditor(planId)` einhängen, das die `MainActivity` mit der Plan-ID startet. Das
Overlay selbst ändert dadurch nie einen Plan. Keine Abhängigkeit zu `FrictionGate`.

**Inhalt.** Kleiner Absender „Stundentakt" mit statischem zweifarbigen Stundenstück-Ring, darunter
linksbündig „Plan: …", Verfügbarkeit und eine volle pillenförmige Schaltfläche „Zum Startbildschirm".
Ohne Informationskarte, Trenner oder Limit-Hinweis. Einleitung und hervorgehobene Zeit beziehungsweise
Restdauer stehen in getrennten typografischen Zeilen und bilden für TalkBack eine Einheit. Die Fläche
und beide Ringfarben verwenden Material-Systemfarben; die Spalte scrollt bei wenig Platz.
Texte: sowohl feste als auch gleitende Fenster zeigen eine relative Restdauer: „Wieder verfügbar in“
mit „N Minuten“ (aufgerundet), „weniger als einer Minute“, „N Stunden“ bzw. ab 60 Minuten
„H Std. M Min.“. Liefert die Engine weder Zeit noch Dauer (z. B. Kontingent 0), steht „Dieser
Plan lässt gerade keine Nutzung zu." **Das ist ein Text, den die Anforderungen nicht vorgeben**; bitte
bestätigen oder ändern. Die Texte der Vorwarnung nennen keinen Plannamen, weil `ShowWarning` ihn nicht
trägt (Vertrag, nicht verändert); ein Namensverweis bräuchte eine lesende Plan-Abhängigkeit im Presenter.
Der Text lautet „Noch N Minute(n)/Sekunde(n) Zeit".

**Live-Aktualisierung (UI-53).** Sowohl bei festem als auch bei gleitendem Fenster rechnet die
Oberfläche jede Sekunde aus der `Clock` neu (Wanduhr für feste, monotone Zeit für gleitende Fenster).
`delay` taktet nur die Anzeige; der Test steuert sie über die Compose-Testuhr.

**Vorwarnung (ENF-20, ENF-21).** Ein zweites Fenster, 4 s sichtbar (`delay` im Hauptthread-Scope, im Test
mit virtueller Zeit). Eine weitere Warnung währenddessen aktualisiert den Text und startet die Frist
neu, ohne neues Fenster. Hinter einem sichtbaren Overlay wird keine Vorwarnung gezeigt. Ob die
Warnung eingeschaltet ist, filtert die Laufzeit (Plan 05), nicht der Presenter.

**Thema.** `OverlayTheme` mit Material-3-Farben des Systems (dynamisch, ab Android 12; sonst
Standardfarben), Hell/Dunkel nach Systemeinstellung. `enforcement` darf das App-Theme aus Plan 08
nicht nutzen (ARC-22). Wenn Plan 08 eine eigene Farbwelt festlegt, muss `OverlayTheme` angeglichen
werden (UI-50 verlangt „aus dem Material-Schema").

**Keine Animation (UI-07, ENF-19).** Weder Compose noch das Fenster animieren etwas; damit ist ENF-19
(kein Flackern bei Wiederöffnen) ohne Sonderregel erfüllt. Die System-Standardanimation des Fensters
bleibt unverändert und ist nicht abschaltbar; auf dem Gerät zu beobachten.

**Sonstiges.** Der Kontext der Fenster ist der Application-Kontext (Hell/Dunkel und Schriftgröße folgen
dem System); ein eigener Fensterkontext wäre für Mehrbildschirmgeräte genauer, ist hier nicht nötig.

### Grenzen / nicht ausgeführt

- Messungen am Zielgerät: Latenz bis Overlay, Verdecken einer echten Fremd-App, eingehender Anruf,
  Notruf, geteilter Bildschirm, Gesten-Navigation, Dunkelmodus, Schriftgröße 200 % am echten Gerät
  (Plan 10). Compose-seitig ist 200 % Schrift in einem Test geprüft (Schaltfläche erreichbar), Dunkelmodus nicht.
- Statusleisten-Insets (siehe oben): Emulator-Image ohne Statusleiste.

### Nach dem Zusammenführen zu verdrahten

- Plan 09: `container.statusMonitor.refresh()` bei `onResume` und der Hinweis „Overlay-Berechtigung fehlt"
  (ENF-18, zweiter Halbsatz). Der Presenter selbst zeigt nichts in der App an.
- Plan 07/08: Falls „In Stundentakt öffnen" nachgerüstet wird, braucht der Editor einen Einstieg per
  Plan-ID, der das Reibungstor sofort startet (FRI-07). Bis dahin ist keine Verdrahtung nötig.
- Plan 08: Farbwelt von `OverlayTheme` abgleichen.
