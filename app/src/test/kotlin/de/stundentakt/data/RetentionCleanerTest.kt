package de.stundentakt.data

import de.stundentakt.domain.FakeClock
import de.stundentakt.domain.PlanId
import de.stundentakt.domain.UsageSegment
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Fake statt Mock (ARC-56): protokolliert nur die Schwellen der Löschaufrufe. */
private class RecordingUsageRepository(var failNext: Boolean = false) : UsageRepository {
    val cutoffs = mutableListOf<Long>()
    override suspend fun segmentsBetween(planId: PlanId, fromWallMillis: Long, toWallMillis: Long) =
        emptyList<UsageSegment>()
    override suspend fun append(segment: UsageSegment) = Unit
    override suspend fun consumedTodaySeconds(planId: PlanId) = 0
    override suspend fun pruneOlderThan(wallMillis: Long): Int {
        if (failNext) {
            failNext = false
            error("Datenbank gesperrt")
        }
        cutoffs += wallMillis
        return 0
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class RetentionCleanerTest {
    private val day = RetentionCleaner.RETENTION_MILLIS

    @Test
    fun runPrunesExactly24HoursBeforeNow() = runTest {
        val clock = FakeClock(wall = 10 * day)
        val repo = RecordingUsageRepository()
        RetentionCleaner(repo, clock).run()
        assertEquals(listOf(9 * day), repo.cutoffs)
    }

    @Test
    fun periodicRunsImmediatelyThenHourly() = runTest {
        val clock = FakeClock(wall = 10 * day)
        val repo = RecordingUsageRepository()
        val cleaner = RetentionCleaner(repo, clock)
        backgroundScope.launch { cleaner.runPeriodically() }

        runCurrent()
        assertEquals("App-Start", 1, repo.cutoffs.size)

        clock.advanceMinutes(59)
        advanceTimeBy(59 * 60_000L)
        assertEquals("nach 59 min noch nichts", 1, repo.cutoffs.size)

        clock.advanceMinutes(1)
        advanceTimeBy(60_000L + 1)
        assertEquals("nach 1 h", 2, repo.cutoffs.size)
        assertEquals(10 * day + 60 * 60_000L - day, repo.cutoffs.last())

        advanceTimeBy(60 * 60_000L)
        assertEquals("nach 2 h", 3, repo.cutoffs.size)
    }

    @Test
    fun failureDoesNotStopTheHourlyLoop() = runTest {
        val repo = RecordingUsageRepository(failNext = true)
        backgroundScope.launch { RetentionCleaner(repo, FakeClock(wall = 10 * day)).runPeriodically() }
        runCurrent()
        assertEquals(0, repo.cutoffs.size)
        advanceTimeBy(60 * 60_000L + 1)
        assertEquals(1, repo.cutoffs.size)
    }
}
