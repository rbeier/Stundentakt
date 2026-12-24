# Bildsprache: das Stundenstück

<img src="icon.svg" width="144" height="144" alt="Cremefarbener Ring mit herausgerücktem lindgrünem Stück auf dunklem Petrol">

Der offene Ring steht für eine Stunde. Das leicht nach rechts oben versetzte
Stück ist die Zeit, die ich mir davon nehme. Es zeigt kein festes Minutenlimit.
Für weitere Motive gilt derselbe Blickwinkel: **verfügbare Zeit zeigen, nicht die
Sperre**. Ein Zeitfenster passt zu Stundentakt, ein Vorhängeschloss erzählt eine
andere Geschichte.

## Farbe und Form

| Farbe | Wert | Aufgabe |
|---|---|---|
| Dunkles Petrol | `#163F3B` | Ruhiger Grund; bleibt auch in den Zwischenräumen sichtbar. |
| Warmes Creme | `#F4F0D8` | Hauptform, etwa der Stundenring oder eine Zeitleiste. |
| Lindgrün | `#AEE773` | Hebt das eine Stück hervor, um das es geht. Keine zweite Akzentfarbe. |

Mit wenigen geschlossenen, einfarbigen Flächen arbeiten. Beim Icon reichen ein
kräftiger Kreisbogen und ein Kreisausschnitt. Der Akzent unterscheidet sich
auch durch seine Position vom Rest. Freiraum trennt die Formen; Konturlinien,
Schatten, Verläufe und Texturen sind dafür nicht nötig.

## Auf weitere Grafiken übertragen

Für eine Grafik zum gleitenden Zeitfenster genügt zum Beispiel ein cremefarbener
Zeitstreifen auf Petrol. Ein einzelner lindgrüner, leicht versetzter Abschnitt
zeigt, welches Intervall gerade zählt. Erklärungen stehen neben dem Motiv, nicht
als Kleingedrucktes darin. Die Palette gilt für Projektgrafiken, nicht als
eigenes Farbschema für die [Material-You-Oberfläche](requirements/09-ui.md).

Das [SVG](icon.svg) ist die Vorlage für das App-Icon. Bei Änderungen auch die
[Android-Ebenen](../app/src/main/res/drawable/) mitziehen: Der Hintergrund füllt
die Launcher-Maske, Ring und Stück bleiben mittig frei vom Rand. In der
einfarbigen Variante ist das Stück etwas schmaler, damit es sich auch ohne
Farbunterschied absetzt. Zum Schluss bei **48 Pixeln** rund, abgerundet
quadratisch und einfarbig ansehen: Sind Ring und Stück noch getrennt erkennbar?
