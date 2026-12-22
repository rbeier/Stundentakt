package de.stundentakt.data

import android.content.Context
import androidx.room.Room
import de.stundentakt.data.db.AppDatabase
import de.stundentakt.domain.ActivePeriod
import de.stundentakt.domain.Clock
import de.stundentakt.domain.PackageName
import de.stundentakt.domain.Plan
import de.stundentakt.domain.PlanId
import de.stundentakt.domain.UsageSegment
import de.stundentakt.domain.WindowMode
import java.time.DayOfWeek
import java.time.ZoneId

/** Testuhr (Fake): Wanduhr und monotone Zeit getrennt setzbar. Kein Warten (ADR-0013). */
class TestClock(
    var wall: Long = 0L,
    var mono: Long = 1_000_000L,
    var zone: ZoneId = ZoneId.of("UTC"),
    var boot: String = "boot-1",
) : Clock {
    override fun wallClockMillis() = wall
    override fun monotonicMillis() = mono
    override fun zone() = zone
    override fun bootId() = boot
}

fun inMemoryDatabase(context: Context): AppDatabase =
    Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()

fun newPlan(
    name: String = "Test",
    apps: Set<String> = setOf("com.example.a"),
    periods: List<ActivePeriod> = emptyList(),
    id: Long = 0,
) = Plan(
    id = PlanId(id),
    name = name,
    enabled = true,
    apps = apps.mapTo(LinkedHashSet()) { PackageName(it) },
    windowMode = WindowMode.FIXED,
    windowLengthSeconds = 3600,
    quotaSeconds = 900,
    activePeriods = periods,
)

fun segment(planId: PlanId, startWall: Long, durationMillis: Long, startMono: Long = 5_000, boot: String = "boot-1") =
    UsageSegment(
        planId = planId,
        startWallMillis = startWall,
        endWallMillis = startWall + durationMillis,
        startMonotonicMillis = startMono,
        endMonotonicMillis = startMono + durationMillis,
        bootId = boot,
    )

val weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY)

const val MINUTE = 60_000L
const val HOUR = 60 * MINUTE
