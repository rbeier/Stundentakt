package de.stundentakt.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConflictResolverTest {
    private val clock = FakeClock(wall = utc(21, 10, 0), zone = UTC)
    private val resolver = ConflictResolver(DefaultQuotaCalculator(clock))

    private fun eval(app: PackageName, plans: List<Plan>, segs: List<UsageSegment>) =
        resolver.evaluate(app, plans, segs.groupBy { it.planId })

    @Test
    fun sameAppInTwoPlansIsChargedToBothAndBlockedByTheFirstExhaustedOne() {
        val strict = plan(id = 1, quotaSeconds = 300)
        val loose = plan(id = 2, quotaSeconds = 600)
        // Nutzung wird beiden Plänen angerechnet (je ein Segment pro Plan).
        val start = clock.sample()
        val s1 = segment(clock, 5 * MIN, planId = 1)
        val s2 = s1.copy(planId = PlanId(2))
        clock.advanceMinutes(5)

        val result = eval(PKG_A, listOf(strict, loose), listOf(s1, s2))
        assertEquals(listOf(PlanId(1), PlanId(2)), result.accrualPlanIds)
        assertEquals(2, result.statuses.size)
        assertEquals(PlanId(1), result.blocking!!.plan.id)
        assertFalse(result.statuses[1].exhausted)
        assertEquals(300, result.statuses[1].remainingSeconds)
        assertEquals(start.wallMillis, s1.startWallMillis)
    }

    @Test
    fun nothingBlocksWhileEveryPlanHasRemainder() {
        val r = eval(PKG_A, listOf(plan(id = 1), plan(id = 2)), emptyList())
        assertNull(r.blocking)
        assertEquals(2, r.accrualPlanIds.size)
    }

    @Test
    fun longestRemainingBlockWinsAmongSeveralExhaustedPlans() {
        val hourly = plan(id = 1, quotaSeconds = 300) // sperrt bis 11:00
        val twoHourly = plan(id = 2, windowSeconds = 7200, quotaSeconds = 300) // sperrt bis 12:00
        val s1 = segment(clock, 5 * MIN, 1)
        val s2 = segment(clock, 5 * MIN, 2)
        clock.advanceMinutes(5)
        assertEquals(PlanId(2), eval(PKG_A, listOf(hourly, twoHourly), listOf(s1, s2)).blocking!!.plan.id)
        assertEquals(PlanId(2), eval(PKG_A, listOf(twoHourly, hourly), listOf(s1, s2)).blocking!!.plan.id)
    }

    @Test
    fun aBlockThatNeverEndsOnItsOwnCountsAsLongest() {
        val zero = plan(id = 1, quotaSeconds = 0)
        val hourly = plan(id = 2, quotaSeconds = 300)
        val s = segment(clock, 5 * MIN, 2)
        clock.advanceMinutes(5)
        assertEquals(PlanId(1), eval(PKG_A, listOf(hourly, zero), listOf(s)).blocking!!.plan.id)
    }

    @Test
    fun tieGoesToTheFirstPlanInInputOrder() {
        val a = plan(id = 1, quotaSeconds = 300)
        val b = plan(id = 2, quotaSeconds = 300)
        val sa = segment(clock, 5 * MIN, 1)
        val sb = segment(clock, 5 * MIN, 2)
        clock.advanceMinutes(5)
        assertEquals(PlanId(1), eval(PKG_A, listOf(a, b), listOf(sa, sb)).blocking!!.plan.id)
        assertEquals(PlanId(2), eval(PKG_A, listOf(b, a), listOf(sa, sb)).blocking!!.plan.id)
    }

    @Test
    fun plansOutsideTheirPeriodOrPausedOrWithoutTheAppAreNeitherChargedNorBlocking() {
        val outside = plan(id = 1, quotaSeconds = 0, periods = listOf(ActivePeriod(WEEKDAYS, hm(20), hm(22))))
        val paused = plan(id = 2, quotaSeconds = 0, enabled = false)
        val otherApp = plan(id = 3, quotaSeconds = 0, apps = setOf(PKG_B))
        val active = plan(id = 4)
        val r = eval(PKG_A, listOf(outside, paused, otherApp, active), emptyList())
        assertEquals(listOf(PlanId(4)), r.accrualPlanIds)
        assertNull(r.blocking)
        assertNotNull(eval(PKG_B, listOf(otherApp), emptyList()).blocking)
    }

    @Test
    fun unknownAppHasNoPlans() {
        val r = eval(PackageName("x.y"), listOf(plan()), emptyList())
        assertTrue(r.statuses.isEmpty())
        assertTrue(r.accrualPlanIds.isEmpty())
        assertNull(r.blocking)
    }

    @Test
    fun twoAppsInOnePlanShareOneQuota() {
        val shared = plan(id = 1, quotaSeconds = 300, apps = setOf(PKG_A, PKG_B))
        val s = segment(clock, 5 * MIN, 1) // gleich, ob A oder B genutzt wurde
        clock.advanceMinutes(5)
        assertNotNull(eval(PKG_A, listOf(shared), listOf(s)).blocking)
        assertNotNull(eval(PKG_B, listOf(shared), listOf(s)).blocking)
    }
}
