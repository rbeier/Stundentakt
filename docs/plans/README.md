# Implementierungspläne

Zehn Arbeitspakete, die sich einzeln an einen Subagenten übergeben lassen. Jeder Plan ist
so geschnitten, dass er eine klare Grenze hat, gegen feste Schnittstellen arbeitet und am
Ende überprüfbar fertig ist.

Grundlage sind die Anforderungen in [`docs/`](../README.md) und die Entscheidungen in
[`docs/adr/`](../adr/README.md). **Die Pläne wiederholen keine Begründungen** — sie
verweisen auf Requirement-IDs. Wer einen Plan umsetzt, liest die verlinkten Anforderungen
mit.

## Reihenfolge und Abhängigkeiten

```
00 Spike (Messung, zeitlich begrenzt)
      │   Ergebnis fließt in 04 und 05
      ▼
01 Projektgerüst
      │
      ├──► 02 Domänenkern ──┬──► 03 Persistenz ──┐
      │                     │                    │
      │                     └────────────────────┼──► 04 Durchsetzungs-Engine
      │                                          │          │
      │                                          │          ├──► 05 Systemanbindung
      │                                          │          │         │
      │                                          │          │         └──► 06 Overlay
      │                                          │          │
      │                                          ├──► 07 Reibungstor
      │                                          │          │
      │                                          └──► 08 Planverwaltung-UI ◄──┘
      │                                                     │
      │                                                     └──► 09 Onboarding & Einstellungen
      │
      └───────────────────────────────────────────────────────────► 10 Abnahme & Release
```

| Nr. | Plan | Hängt ab von | Parallel möglich mit |
|---|---|---|---|
| [00](00-spike-vordergrunderkennung.md) | Spike: Verhalten der Vordergrund-Erkennung messen | — | 01 |
| [01](01-projektgeruest.md) | Projektgerüst, Build-Wächter, Teststack | — | 00 |
| [02](02-domaenenkern.md) | Domänenkern: Zeit, Fenster, Kontingente | 01 | 03 (Schema), 07 |
| [03](03-persistenz.md) | Room, DataStore, Repositories, Aufbewahrung | 01, 02 (Modelle) | 07 |
| [04](04-durchsetzungs-engine.md) | Ereignisgetriebene Engine, ohne Android | 02, 03, **Befund aus 00** | 07, 08 |
| [05](05-systemanbindung.md) | AccessibilityService, Receiver, Sitzungen | 04, **Befund aus 00** | 07, 08 |
| [06](06-overlay.md) | Blockier-Overlay und Vorwarnung | 04, 05 | 08 |
| [07](07-reibungstor.md) | Reibungstor samt Freigabefenster | 01, 03 | 02, 04, 05 |
| [08](08-planverwaltung-ui.md) | Theme, Übersicht, Editor, App-Auswahl | 02, 03, 07 | 05, 06 |
| [09](09-onboarding-und-einstellungen.md) | Onboarding, Berechtigungsstatus, Einstellungen | 08 | 06 |
| [10](10-abnahme-und-release.md) | Manuelles Protokoll, F-Droid, Doku-Abgleich | alle | — |

**Der kritische Pfad ist 01 → 02 → 03 → 04 → 05 → 06.** Plan 07 und der Großteil von 08
lassen sich daneben herziehen, sobald 03 steht.

[Plan 00](00-spike-vordergrunderkennung.md) steht außerhalb dieser Kette: ein zeitlich
begrenzter Wegwerf-Spike, der eine Annahme misst, auf der Plan 04 und 05 aufbauen. Er
kostet wenig und spart eine Umbaurunde, falls die Annahme nicht trägt — deshalb läuft er
am besten gleich zu Beginn, parallel zu Plan 01. **Plan 04 wird nicht begonnen, bevor sein
Befund vorliegt.**

## Schnittstellenverträge

Damit Pläne parallel laufen können, ohne sich gegenseitig zu blockieren, sind die
Schnittstellen zwischen ihnen **hier** festgelegt und nicht verhandelbar. Wer eine davon
ändern will, ändert zuerst dieses Dokument und benachrichtigt die abhängigen Pläne.

### Domäne (liefert Plan 02)

```kotlin
package de.stundentakt.domain

@JvmInline value class PlanId(val value: Long)
@JvmInline value class PackageName(val value: String)

enum class WindowMode { FIXED, SLIDING }

/** startMinute < endMinute: normaler Bereich. startMinute > endMinute: über Mitternacht.
 *  days bezieht sich immer auf den Starttag. */
data class ActivePeriod(
    val days: Set<java.time.DayOfWeek>,
    val startMinuteOfDay: Int,   // 0..1439
    val endMinuteOfDay: Int,     // 0..1439
)

data class Plan(
    val id: PlanId,
    val name: String,
    val enabled: Boolean,
    val apps: Set<PackageName>,
    val windowMode: WindowMode,
    val windowLengthSeconds: Int,
    val quotaSeconds: Int,          // 0 == gesperrt
    val activePeriods: List<ActivePeriod>,   // leer == gilt immer
)

/** Einzige Zeitquelle der Domäne. Niemand ruft System.currentTimeMillis direkt auf. */
interface Clock {
    fun wallClockMillis(): Long
    fun monotonicMillis(): Long      // SystemClock.elapsedRealtime
    fun zone(): java.time.ZoneId
    fun bootId(): String
}

data class UsageSegment(
    val planId: PlanId,
    val startWallMillis: Long,
    val endWallMillis: Long,
    val startMonotonicMillis: Long,
    val endMonotonicMillis: Long,
    val bootId: String,
)

data class PlanStatus(
    val planId: PlanId,
    val applicable: Boolean,            // enabled && innerhalb Geltungszeit
    val consumedSeconds: Int,
    val remainingSeconds: Int,
    val exhausted: Boolean,
    val resetAtWallMillis: Long?,       // nur FIXED
    val nextFreeInSeconds: Int?,        // nur SLIDING
)

interface QuotaCalculator {
    fun status(plan: Plan, segments: List<UsageSegment>): PlanStatus
    fun isApplicableNow(plan: Plan): Boolean
    /** Nächster Zeitpunkt (monoton), zu dem sich der Status ohne weitere Nutzung ändert. */
    fun nextStatusChangeMonotonic(plan: Plan, segments: List<UsageSegment>): Long?
}
```

### Persistenz (liefert Plan 03)

```kotlin
package de.stundentakt.data

interface PlanRepository {
    fun observePlans(): Flow<List<Plan>>
    suspend fun plan(id: PlanId): Plan?
    suspend fun upsert(plan: Plan): PlanId
    suspend fun delete(id: PlanId)
}

interface UsageRepository {
    /** Segmente, die das Intervall schneiden. Nur für die Abrechnung, nie für Statistik. */
    suspend fun segmentsBetween(planId: PlanId, fromWallMillis: Long, toWallMillis: Long): List<UsageSegment>
    suspend fun append(segment: UsageSegment)
    suspend fun pruneOlderThan(wallMillis: Long): Int
    suspend fun consumedTodaySeconds(planId: PlanId): Int
}

data class Settings(
    val frictionWaitSeconds: Int = 90,
    val minJustificationChars: Int = 120,
    val unlockWindowSeconds: Int = 300,
    val warningsEnabled: Boolean = true,
)

interface SettingsRepository {
    fun observe(): Flow<Settings>
    suspend fun update(transform: (Settings) -> Settings)
}
```

### Durchsetzung (liefert Plan 04, konsumiert Plan 05 und 06)

```kotlin
package de.stundentakt.enforcement

sealed interface EnforcementEvent {
    data class ForegroundChanged(val pkg: PackageName?) : EnforcementEvent
    data object ScreenOff : EnforcementEvent
    data object ScreenUnlocked : EnforcementEvent
    data class PlansChanged(val plans: List<Plan>) : EnforcementEvent
    data class Tick(val monotonicMillis: Long) : EnforcementEvent
    data object TimeChanged : EnforcementEvent
}

sealed interface EnforcementAction {
    data class ShowBlock(
        val planId: PlanId,
        val planName: String,
        val resetAtWallMillis: Long?,
        val nextFreeInSeconds: Int?,
    ) : EnforcementAction
    data object HideBlock : EnforcementAction
    data class ShowWarning(val planId: PlanId, val secondsLeft: Int) : EnforcementAction
    data class PersistSegment(val segment: UsageSegment) : EnforcementAction
    data class ScheduleTick(val atMonotonicMillis: Long) : EnforcementAction
}

/** Rein funktional gedacht: Ereignis rein, Aktionen raus. Kein Android, keine Nebenwirkung. */
interface EnforcementEngine {
    fun onEvent(event: EnforcementEvent): List<EnforcementAction>
}
```

### Reibung (liefert Plan 07, konsumiert Plan 08 und 09)

```kotlin
package de.stundentakt.ui.friction

interface FrictionGate {
    /** true, solange das Freigabefenster für diesen Plan offen ist. */
    fun isUnlocked(planId: PlanId?): Boolean
    /** Nach bestandener Reibung aufzurufen. planId == null für Einstellungen. */
    fun grant(planId: PlanId?)
    /** Bei Hintergrund oder Bildschirm aus aufzurufen. */
    fun revokeAll()
}
```

## Aufbau eines Plans

Jeder Plan folgt derselben Gliederung:

1. **Ziel** — in zwei Sätzen
2. **Abgrenzung** — was ausdrücklich *nicht* dazugehört
3. **Voraussetzungen** — welche Pläne fertig sein müssen
4. **Abgedeckte Anforderungen** — Liste der Requirement-IDs
5. **Zu erstellende Artefakte** — Dateien, Klassen, Ressourcen
6. **Schnittstellen** — was der Plan nach außen garantiert
7. **Tests** — konkrete Fälle, nicht „Tests schreiben"
8. **Erfolgskriterien** — abhakbare Liste
9. **Offene Punkte** — was der Plan entscheiden darf und was nicht

## Briefing für einen Subagenten

Eine Beauftragung sollte enthalten:

> Setze `docs/plans/NN-….md` um. Lies vorher: den Plan selbst, die darin verlinkten
> Requirement-Abschnitte und [ADR-0013](../adr/0013-teststrategie.md). Halte dich exakt an
> die Schnittstellenverträge in `docs/plans/README.md` — weiche nicht davon ab, auch nicht
> „nur leicht besser". Was der Plan unter „Offene Punkte" aufführt, entscheidest du selbst
> und dokumentierst die Entscheidung im Plan. Alles andere, was dir widersprüchlich oder
> unterbestimmt vorkommt, meldest du zurück, statt es zu erfinden. Fertig ist der Plan,
> wenn alle Erfolgskriterien abgehakt und alle genannten Tests grün sind.

Zwei Regeln, die sich in diesem Projekt besonders lohnen:

- **Kein Plan erweitert seinen Scope.** Fällt unterwegs etwas Fehlendes auf, wird es
  gemeldet und landet in einem Plan, nicht nebenbei im Code.
- **Kein Plan ändert eine Entscheidung.** Wer einen ADR für falsch hält, schreibt einen
  neuen ADR-Vorschlag und hält an.
