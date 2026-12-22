package de.stundentakt.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.stundentakt.data.db.AppDatabase
import de.stundentakt.domain.PlanId
import de.stundentakt.domain.UsageSegment
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UsageRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var plans: RoomPlanRepository
    private lateinit var usage: RoomUsageRepository
    private val clock = TestClock()
    private var planId = PlanId(0)

    @Before
    fun setUp() = runBlocking {
        db = inMemoryDatabase(ApplicationProvider.getApplicationContext())
        plans = RoomPlanRepository(db.planDao())
        usage = RoomUsageRepository(db.usageSegmentDao(), clock)
        planId = plans.upsert(newPlan())
    }

    @After
    fun tearDown() = db.close()

    private fun starts(list: List<UsageSegment>) = list.map { it.startWallMillis }

    // --- segmentsBetween ------------------------------------------------------------------

    @Test
    fun segmentsBetweenIncludesContainedAndOnlyIntersectingSegments() = runBlocking {
        usage.append(segment(planId, startWall = 100, durationMillis = 100))   // 100..200 davor
        usage.append(segment(planId, startWall = 450, durationMillis = 100))   // schneidet den Anfang
        usage.append(segment(planId, startWall = 600, durationMillis = 100))   // enthalten
        usage.append(segment(planId, startWall = 950, durationMillis = 100))   // schneidet das Ende
        usage.append(segment(planId, startWall = 1200, durationMillis = 100))  // danach
        usage.append(segment(planId, startWall = 300, durationMillis = 1000))  // umschließt das Intervall

        assertEquals(listOf(300L, 450L, 600L, 950L), starts(usage.segmentsBetween(planId, 500, 1000)))
    }

    @Test
    fun segmentsBetweenTreatsIntervalAsHalfOpen() = runBlocking {
        usage.append(segment(planId, startWall = 400, durationMillis = 100)) // endet genau bei from
        usage.append(segment(planId, startWall = 1000, durationMillis = 100)) // beginnt genau bei to
        assertEquals(emptyList<Long>(), starts(usage.segmentsBetween(planId, 500, 1000)))
        // Schon eine Millisekunde Überlappung zählt.
        assertEquals(listOf(400L, 1000L), starts(usage.segmentsBetween(planId, 499, 1001)))
    }

    @Test
    fun segmentsBetweenOnlyReturnsSegmentsOfThatPlan() = runBlocking {
        val other = plans.upsert(newPlan(name = "andere"))
        usage.append(segment(planId, 500, 100))
        usage.append(segment(other, 500, 100))
        assertEquals(listOf(planId), usage.segmentsBetween(planId, 0, 10_000).map { it.planId })
    }

    @Test
    fun segmentsBetweenKeepsSegmentWhoseWallEndWasSetBackDuringIt() = runBlocking {
        // Wanduhr wurde mitten im Segment zurückgestellt: endWall < startWall, monotone Dauer 200.
        val s = UsageSegment(planId, 600, 550, 5_000, 5_200, "boot-1")
        usage.append(s)
        assertEquals(listOf(s), usage.segmentsBetween(planId, 700, 1000))
    }

    @Test
    fun segmentRoundTripsUnchanged() = runBlocking {
        val s = UsageSegment(planId, 1_700_000_000_000, 1_700_000_090_000, 123_456, 213_456, "42")
        usage.append(s)
        assertEquals(listOf(s), usage.segmentsBetween(planId, 0, Long.MAX_VALUE))
    }

    // --- pruneOlderThan -------------------------------------------------------------------

    @Test
    fun pruneKeepsSegmentOf23h59AndDeletesOneOf24h01() = runBlocking {
        val now = 100 * HOUR
        val cutoff = now - 24 * HOUR
        // "Alter" = Zeit seit dem Ende des Segments.
        val young = segment(planId, startWall = now - 23 * HOUR - 59 * MINUTE - MINUTE, durationMillis = MINUTE)
        val old = segment(planId, startWall = now - 24 * HOUR - MINUTE - MINUTE, durationMillis = MINUTE)
        assertEquals(now - 23 * HOUR - 59 * MINUTE, young.endWallMillis)
        assertEquals(now - 24 * HOUR - MINUTE, old.endWallMillis)
        usage.append(young)
        usage.append(old)

        assertEquals(1, usage.pruneOlderThan(cutoff))
        assertEquals(listOf(young), usage.segmentsBetween(planId, 0, Long.MAX_VALUE))
    }

    @Test
    fun pruneKeepsSegmentThatEndsExactlyAtCutoffAndSegmentStillRunningAcrossIt() = runBlocking {
        val cutoff = 50 * HOUR
        usage.append(segment(planId, cutoff - MINUTE, MINUTE))       // endet genau am Cutoff
        usage.append(segment(planId, cutoff - HOUR, 2 * HOUR))        // reicht darüber hinaus
        assertEquals(0, usage.pruneOlderThan(cutoff))
        assertEquals(2, usage.segmentsBetween(planId, 0, Long.MAX_VALUE).size)
    }

    @Test
    fun pruneReturnsNumberOfDeletedSegmentsAcrossPlans() = runBlocking {
        val other = plans.upsert(newPlan(name = "andere"))
        usage.append(segment(planId, 10, 10))
        usage.append(segment(other, 10, 10))
        assertEquals(2, usage.pruneOlderThan(1_000))
        assertEquals(0, usage.pruneOlderThan(1_000))
    }

    @Test
    fun retentionCleanerDeletesOldSegmentsViaClock() = runBlocking {
        clock.wall = 100 * HOUR
        usage.append(segment(planId, clock.wall - 25 * HOUR, MINUTE))
        usage.append(segment(planId, clock.wall - 23 * HOUR, MINUTE))
        assertEquals(1, RetentionCleaner(usage, clock).run())
        assertEquals(1, usage.segmentsBetween(planId, 0, Long.MAX_VALUE).size)
    }

    // --- consumedTodaySeconds -------------------------------------------------------------

    private fun at(zone: String, y: Int, m: Int, d: Int, h: Int, min: Int = 0) =
        ZonedDateTime.of(y, m, d, h, min, 0, 0, ZoneId.of(zone)).toInstant().toEpochMilli()

    @Test
    fun consumedTodayUsesLocalMidnightNotUtc() = runBlocking {
        val berlin = "Europe/Berlin"
        clock.zone = ZoneId.of(berlin)
        clock.wall = at(berlin, 2027, 1, 15, 10)
        // 00:30 Ortszeit = 23:30 UTC des Vortags: gehört in den heutigen Tag.
        usage.append(segment(planId, at(berlin, 2027, 1, 15, 0, 30), 10 * MINUTE))
        // 23:30 Ortszeit gestern = 22:30 UTC: gehört nicht dazu.
        usage.append(segment(planId, at(berlin, 2027, 1, 14, 23, 30), 10 * MINUTE))
        // Zehn Uhr UTC-Vortag-Mitternacht-Falle: 01:30 Ortszeit heute = 00:30 UTC heute.
        usage.append(segment(planId, at(berlin, 2027, 1, 15, 1, 30), 5 * MINUTE))
        assertEquals(15 * 60, usage.consumedTodaySeconds(planId))
    }

    @Test
    fun consumedTodayInUtcMinus8ExcludesSegmentThatIsAlreadyTomorrowInUtc() = runBlocking {
        val la = "America/Los_Angeles"
        clock.zone = ZoneId.of(la)
        clock.wall = at(la, 2027, 1, 15, 20)
        // 17:00 Ortszeit = 01:00 UTC am 16.: lokal heute.
        usage.append(segment(planId, at(la, 2027, 1, 15, 17), 20 * MINUTE))
        // 22:00 Ortszeit des Vortags = 06:00 UTC heute: UTC-heute, lokal gestern.
        usage.append(segment(planId, at(la, 2027, 1, 14, 22), 20 * MINUTE))
        assertEquals(20 * 60, usage.consumedTodaySeconds(planId))
    }

    @Test
    fun consumedTodayClipsSegmentAcrossMidnight() = runBlocking {
        val berlin = "Europe/Berlin"
        clock.zone = ZoneId.of(berlin)
        clock.wall = at(berlin, 2027, 1, 15, 9)
        // 23:50 .. 00:10: nur die 10 Minuten nach Mitternacht zählen.
        usage.append(segment(planId, at(berlin, 2027, 1, 14, 23, 50), 20 * MINUTE))
        assertEquals(10 * 60, usage.consumedTodaySeconds(planId))
    }

    @Test
    fun consumedTodayRoundsUpAndIsPerPlan() = runBlocking {
        val other = plans.upsert(newPlan(name = "andere"))
        clock.wall = 10 * HOUR
        usage.append(segment(planId, 9 * HOUR, 1_500))
        usage.append(segment(planId, 9 * HOUR + MINUTE, 1_000))
        usage.append(segment(other, 9 * HOUR, HOUR))
        assertEquals(3, usage.consumedTodaySeconds(planId)) // 2.5 s -> 3
        assertEquals(0, usage.consumedTodaySeconds(PlanId(12345)))
    }

    @Test
    fun consumedTodayOnDstDayUsesActualDayLength() = runBlocking {
        val berlin = "Europe/Berlin"
        clock.zone = ZoneId.of(berlin)
        // 2027-03-28: Sommerzeit beginnt (23-h-Tag). Segment 00:30..01:30 Ortszeit (vor der Umstellung).
        clock.wall = at(berlin, 2027, 3, 28, 12)
        usage.append(segment(planId, at(berlin, 2027, 3, 28, 0, 30), 30 * MINUTE))
        usage.append(segment(planId, at(berlin, 2027, 3, 27, 23, 0), 30 * MINUTE)) // Vortag
        assertEquals(30 * 60, usage.consumedTodaySeconds(planId))
    }

    // --- PRIV-20 / PRIV-31 ----------------------------------------------------------------

    @Test
    fun noPackageNameAppearsInUsageSegmentTable() = runBlocking {
        val packageName = "com.very.secret.app"
        val id = plans.upsert(newPlan(apps = setOf(packageName)))
        usage.append(segment(id, 1_000, 5_000))
        usage.append(segment(id, 9_000, 5_000))

        val columns = mutableListOf<String>()
        val rows = mutableListOf<List<String>>()
        db.openHelper.readableDatabase.query("SELECT * FROM usage_segment").use { c ->
            columns += c.columnNames
            while (c.moveToNext()) rows += (0 until c.columnCount).map { c.getString(it) ?: "" }
        }
        assertEquals(2, rows.size)
        assertEquals(
            listOf(
                "id", "planId", "startWallMillis", "endWallMillis",
                "startMonotonicMillis", "endMonotonicMillis", "bootId",
            ),
            columns,
        )
        assertFalse(rows.flatten().any { it.contains(packageName) || it.contains("com.") })
        // Und auch nicht als Rohbytes irgendwo in der Datenbankdatei der Segmenttabelle ableitbar:
        // die Tabelle hat keine Textspalte außer der Boot-Kennung.
        assertEquals(listOf("boot-1", "boot-1"), rows.map { it.last() })
    }
}
