package de.stundentakt.ui.friction

import de.stundentakt.domain.FakeClock
import de.stundentakt.domain.PlanId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** FRI-30 bis FRI-33 */
class TimedFrictionGateTest {
    private val clock = FakeClock()
    private var windowSeconds = 300
    private val gate = TimedFrictionGate(clock) { windowSeconds }
    private val a = PlanId(1)
    private val b = PlanId(2)

    @Test
    fun `ohne Reibung ist nichts freigegeben`() {
        assertFalse(gate.isUnlocked(a))
        assertFalse(gate.isUnlocked(null))
    }

    @Test
    fun `Fenster gilt fuer den Plan und laeuft nach der eingestellten Dauer ab`() {
        gate.grant(a)
        assertTrue(gate.isUnlocked(a))
        clock.advanceSeconds(299)
        assertTrue(gate.isUnlocked(a))
        clock.advanceSeconds(1)
        assertFalse(gate.isUnlocked(a))
        assertEquals(0, gate.remainingMillis(a))
    }

    @Test
    fun `zwei Aenderungen am selben Plan brauchen nur ein Tor`() {
        gate.grant(a)
        clock.advanceSeconds(10)
        assertTrue(gate.isUnlocked(a))
        clock.advanceSeconds(10)
        assertTrue(gate.isUnlocked(a))
    }

    @Test
    fun `Fenster gilt nicht fuer einen anderen Plan und nicht fuer Einstellungen`() {
        gate.grant(a)
        assertFalse(gate.isUnlocked(b))
        assertFalse(gate.isUnlocked(null))
    }

    @Test
    fun `Einstellungen haben ein eigenes Fenster`() {
        gate.grant(null)
        assertTrue(gate.isUnlocked(null))
        assertFalse(gate.isUnlocked(a))
    }

    @Test
    fun `revokeAll beendet alle Fenster sofort`() {
        gate.grant(a)
        gate.grant(b)
        gate.grant(null)
        gate.revokeAll()
        assertFalse(gate.isUnlocked(a))
        assertFalse(gate.isUnlocked(b))
        assertFalse(gate.isUnlocked(null))
    }

    @Test
    fun `Dauer stammt aus den Einstellungen zum Zeitpunkt der Freigabe`() {
        windowSeconds = 60
        gate.grant(a)
        windowSeconds = 600 // spätere Änderung wirkt nicht rückwirkend
        clock.advanceSeconds(61)
        assertFalse(gate.isUnlocked(a))
        gate.grant(a)
        clock.advanceSeconds(599)
        assertTrue(gate.isUnlocked(a))
    }

    @Test
    fun `Wanduhr verstellen aendert das Fenster nicht`() {
        gate.grant(a)
        clock.jumpWall(-24 * 3_600_000L)
        clock.advanceSeconds(10)
        assertTrue(gate.isUnlocked(a))
        clock.jumpWall(+24 * 3_600_000L)
        assertEquals(290_000L, gate.remainingMillis(a))
        clock.advanceSeconds(290)
        assertFalse(gate.isUnlocked(a))
    }

    @Test
    fun `verbleibende Dauer ist sichtbar (FRI-33)`() {
        gate.grant(a)
        clock.advanceSeconds(100)
        assertEquals(200_000L, gate.remainingMillis(a))
    }

    @Test
    fun `erneute Freigabe verlaengert ab jetzt`() {
        gate.grant(a)
        clock.advanceSeconds(200)
        gate.grant(a)
        clock.advanceSeconds(200)
        assertTrue(gate.isUnlocked(a))
    }

    @Test
    fun `Dauer 0 ergibt kein offenes Fenster`() {
        windowSeconds = 0
        gate.grant(a)
        assertFalse(gate.isUnlocked(a))
    }
}
