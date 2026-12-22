package de.stundentakt.domain

import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId

val UTC: ZoneId = ZoneId.of("UTC")
val BERLIN: ZoneId = ZoneId.of("Europe/Berlin")

fun wall(zone: ZoneId, year: Int, month: Int, day: Int, hour: Int = 0, minute: Int = 0, second: Int = 0): Long =
    LocalDateTime.of(year, month, day, hour, minute, second).atZone(zone).toInstant().toEpochMilli()

/** 2026-12-21 ist ein Montag. */
fun utc(day: Int, hour: Int = 0, minute: Int = 0, second: Int = 0) = wall(UTC, 2026, 12, day, hour, minute, second)

const val MIN = 60_000L
const val HOUR = 3_600_000L

val PKG_A = PackageName("com.example.a")
val PKG_B = PackageName("com.example.b")

fun plan(
    id: Long = 1,
    mode: WindowMode = WindowMode.FIXED,
    windowSeconds: Int = 3600,
    quotaSeconds: Int = 300,
    apps: Set<PackageName> = setOf(PKG_A),
    periods: List<ActivePeriod> = emptyList(),
    enabled: Boolean = true,
) = Plan(PlanId(id), "Plan $id", enabled, apps, mode, windowSeconds, quotaSeconds, periods)

/** Segment, das so lief, wie die Uhren es zeigten (kein Zeitsprung). */
fun segment(
    clockAtStart: FakeClock,
    durationMillis: Long,
    planId: Long = 1,
) = UsageSegment(
    PlanId(planId),
    clockAtStart.wall,
    clockAtStart.wall + durationMillis,
    clockAtStart.mono,
    clockAtStart.mono + durationMillis,
    clockAtStart.boot,
)

/** Lässt eine Sitzung laufen und liefert das abgeschlossene Segment. */
fun FakeClock.use(durationMillis: Long, planId: Long = 1): UsageSegment {
    val s = segment(this, durationMillis, planId)
    advanceMillis(durationMillis)
    return s
}

val WEEKDAYS = setOf(
    DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY,
)

fun hm(hour: Int, minute: Int = 0) = hour * 60 + minute
