package de.stundentakt.ui.friction

import de.stundentakt.domain.FakeClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** FRI-10 bis FRI-12: Countdown mit fester Wartezeit von 60 s und Testuhr, keine echte Wartezeit. */
class FrictionSessionTest {
    private val clock = FakeClock()
    private val session = FrictionSession(clock)

    private fun startWaiting() {
        session.setForeground(true)
    }

    @Test
    fun `Standardwartezeit ist fest 60 Sekunden`() {
        assertEquals(60, FrictionSession.FIXED_WAIT_SECONDS)
        assertEquals(60, session.waitSeconds)
    }

    @Test
    fun `Countdown startet bei 60 Sekunden`() {
        startWaiting()
        assertEquals(60, session.remainingSeconds)
        assertEquals(0f, session.progress, 0.001f)
    }

    @Test
    fun `Countdown laeuft im Vordergrund und endet nach 60 Sekunden`() {
        startWaiting()
        clock.advanceSeconds(40)
        session.tick()
        assertEquals(20, session.remainingSeconds)
        assertFalse(session.waitCompleted())
        clock.advanceSeconds(20)
        assertTrue(session.waitCompleted())
        assertEquals(0, session.remainingSeconds)
        assertEquals(1f, session.progress, 0.001f)
    }

    @Test
    fun `Wechsel in den Hintergrund und zurueck setzt auf 60 zurueck, nicht auf einen Zwischenwert`() {
        startWaiting()
        clock.advanceSeconds(35)
        session.setForeground(false)
        clock.advanceSeconds(20) // im Hintergrund vergeht keine Wartezeit
        session.setForeground(true)
        assertEquals(60, session.remainingSeconds)
        clock.advanceSeconds(10)
        session.tick()
        assertEquals(50, session.remainingSeconds)
    }

    @Test
    fun `Absitzen im Hintergrund zaehlt nicht`() {
        startWaiting()
        session.setForeground(false)
        clock.advanceSeconds(500)
        session.setForeground(true)
        assertFalse(session.waitCompleted())
        assertEquals(60, session.remainingSeconds)
    }

    @Test
    fun `Bildschirm aus setzt zurueck`() {
        startWaiting()
        clock.advanceSeconds(45)
        session.setScreenOn(false)
        clock.advanceSeconds(5)
        session.setScreenOn(true)
        assertEquals(60, session.remainingSeconds)
    }

    @Test
    fun `Bildschirm aus im Vordergrund haelt den Countdown an, bis er wieder an ist`() {
        startWaiting()
        session.setScreenOn(false)
        assertEquals(60, session.remainingSeconds)
        clock.advanceSeconds(300)
        session.tick()
        assertEquals(60, session.remainingSeconds)
        assertFalse(session.waitCompleted())
    }

    @Test
    fun `nach Ablauf und Unterbrechung ist die Wartezeit wieder offen`() {
        startWaiting()
        clock.advanceSeconds(60)
        assertTrue(session.waitCompleted())
        session.setForeground(false)
        session.setForeground(true)
        assertFalse(session.waitCompleted())
    }

    @Test
    fun `Wanduhr verstellen beschleunigt den Countdown nicht`() {
        startWaiting()
        clock.jumpWall(3_600_000L)
        session.tick()
        assertEquals(60, session.remainingSeconds)
    }

    @Test
    fun `Countdown startet erst im Vordergrund`() {
        clock.advanceSeconds(100)
        assertFalse(session.waitCompleted())
        session.setForeground(true)
        clock.advanceSeconds(59)
        session.tick()
        assertFalse(session.waitCompleted())
        clock.advanceSeconds(1)
        assertTrue(session.waitCompleted())
    }

    @Test
    fun `Wartezeit 0 ist sofort durch`() {
        val s = FrictionSession(clock, 0)
        s.setForeground(true)
        assertTrue(s.waitCompleted())
        assertEquals(1f, s.progress, 0f)
    }
}
