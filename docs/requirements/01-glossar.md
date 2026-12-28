# Glossar

Diese Begriffe werden in allen Dokumenten und später im Code einheitlich verwendet.
Der englische Begriff in Klammern ist der im Code zu verwendende Bezeichner.

| Begriff | Bedeutung |
|---|---|
| **Plan** (`Plan`) | Eine Regel: eine Menge überwachter Apps + ein Kontingent + ein Abrechnungsfenster + optionale Geltungszeiten. Die zentrale Entität. |
| **Überwachte App** (`WatchedApp`) | Ein Android-Paketname, der zu einem Plan gehört. Eine App kann zu mehreren Plänen gehören. |
| **Kontingent** (`quota`) | Erlaubte Nutzungsdauer pro Fenster, in Sekunden. `0` bedeutet vollständige Sperre. |
| **Abrechnungsfenster** (`window`) | Zeitraum, auf den sich das Kontingent bezieht. Zwei Arten: fest oder gleitend. |
| **Festes Fenster** (`FixedWindow`) | An der Wanduhr ausgerichteter Block, z. B. 10:00–10:59. Beim Übergang startet der Verbrauch bei null. |
| **Gleitendes Fenster** (`SlidingWindow`) | „Höchstens X Minuten innerhalb der letzten Y Minuten", kontinuierlich mitlaufend. |
| **Verbrauch** (`consumption`) | Bereits genutzte Sekunden im aktuellen Fenster. |
| **Restkontingent** (`remaining`) | Kontingent minus Verbrauch, nie negativ. |
| **Erschöpft** (`exhausted`) | Zustand eines Plans, dessen Restkontingent 0 ist. |
| **Geltungszeit** (`activePeriod`) | Optionale Einschränkung, wann ein Plan überhaupt gilt, z. B. Mo–Fr 08:00–18:00. Außerhalb ist der Plan wirkungslos. |
| **Sitzung** (`session`) | Zusammenhängender Zeitraum, in dem eine überwachte App im Vordergrund und der Bildschirm entsperrt ist. |
| **Segment** (`UsageSegment`) | Persistierter Teil einer Sitzung mit Start- und Endzeit. Grundlage der Abrechnung gleitender Fenster. |
| **Durchsetzung** (`enforcement`) | Erkennen des Vordergrunds, Zählen des Verbrauchs und Blockieren bei Erschöpfung. |
| **Sperre / Overlay** (`BlockOverlay`) | Das Vollbildfenster, das über einer blockierten App liegt. |
| **Vorwarnung** (`warning`) | Kurzer Hinweis kurz vor Erschöpfung des Kontingents. |
| **Reibung** (`friction`) | Die absichtliche Hürde vor Planänderungen: feste Wartezeit von 90 Sekunden. |
| **Reibungstor** (`FrictionGate`) | Der UI-Ablauf, der die Reibung umsetzt. |
| **Freigabefenster** (`unlockWindow`) | Kurzer Zeitraum nach bestandener Reibung, in dem weitere Änderungen am selben Plan ohne erneute Reibung möglich sind. |
| **Geschützte App** (`protectedPackage`) | App, die nicht in einen Plan aufgenommen werden darf (Telefon, Einstellungen, Launcher, Stundentakt selbst). |
| **Monotone Zeit** (`elapsedRealtime`) | Seit Systemstart vergangene Zeit; durch Verstellen der Uhr nicht beeinflussbar. Basis jeder Dauermessung. |
| **Wanduhrzeit** (`wallClock`) | Die vom Nutzer sichtbare und veränderbare Systemzeit. Nur für Fenstergrenzen und Anzeige. |
