package de.stundentakt.data

import de.stundentakt.data.db.PlanWithDetails
import de.stundentakt.domain.ActivePeriod
import de.stundentakt.domain.PackageName
import de.stundentakt.domain.Plan
import de.stundentakt.domain.PlanId
import de.stundentakt.domain.WindowMode
import java.time.DayOfWeek
import org.junit.Assert.assertEquals
import org.junit.Test

class PlanMappingTest {
    private val plan = Plan(
        id = PlanId(7),
        name = "Abends",
        enabled = false,
        apps = setOf(PackageName("a.b"), PackageName("c.d")),
        windowMode = WindowMode.SLIDING,
        windowLengthSeconds = 3600,
        quotaSeconds = 600,
        activePeriods = listOf(
            ActivePeriod(setOf(DayOfWeek.SUNDAY, DayOfWeek.MONDAY), 22 * 60, 6 * 60),
            ActivePeriod(DayOfWeek.entries.toSet(), 0, 0),
        ),
    )

    @Test
    fun roundTripKeepsEverything() {
        val details = PlanWithDetails(plan.toEntity(), plan.appEntities(7), plan.periodEntities(7))
        assertEquals(plan, details.toDomain())
    }

    @Test
    fun periodOrderFollowsPositionNotRowOrder() {
        val details = PlanWithDetails(plan.toEntity(), plan.appEntities(7), plan.periodEntities(7).reversed())
        assertEquals(plan.activePeriods, details.toDomain().activePeriods)
    }

    @Test
    fun dayMaskCoversAllWeekdaysDistinctly() {
        DayOfWeek.entries.forEach { day -> assertEquals(setOf(day), setOf(day).toMask().toDays()) }
        assertEquals(127, DayOfWeek.entries.toSet().toMask())
        assertEquals(emptySet<DayOfWeek>(), 0.toDays())
    }
}
