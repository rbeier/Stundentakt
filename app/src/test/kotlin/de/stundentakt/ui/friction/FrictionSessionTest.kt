package de.stundentakt.ui.friction

import de.stundentakt.domain.FakeClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** FRI-10 bis FRI-12: Countdown mit Testuhr, keine echte Wartezeit. */
class FrictionSessionTest {
    private val clock = FakeClock()
    private val session = FrictionSession(clock, waitSeconds = 90, minChars = 120)

    private fun startWaiting() {
        session.setForeground(true)
        session.chooseWait()
    }

    @Test
    fun `Countdown startet bei 90 Sekunden`() {
        startWaiting()
        assertEquals(90, session.remainingSeconds)
        assertEquals(0f, session.progress, 0.001f)
    }

    @Test
    fun `Countdown laeuft im Vordergrund und endet nach der Wartezeit`() {
        startWaiting()
        clock.advanceSeconds(60)
        session.tick()
        assertEquals(30, session.remainingSeconds)
        assertFalse(session.waitCompleted())
        clock.advanceSeconds(30)
        assertTrue(session.waitCompleted())
        assertEquals(0, session.remainingSeconds)
        assertEquals(1f, session.progress, 0.001f)
    }

    @Test
    fun `Wechsel in den Hintergrund und zurueck setzt auf 90 zurueck, nicht auf einen Zwischenwert`() {
        startWaiting()
        clock.advanceSeconds(50)
        session.setForeground(false)
        clock.advanceSeconds(20) // im Hintergrund vergeht keine Wartezeit
        session.setForeground(true)
        assertEquals(90, session.remainingSeconds)
        clock.advanceSeconds(10)
        session.tick()
        assertEquals(80, session.remainingSeconds)
    }

    @Test
    fun `Absitzen im Hintergrund zaehlt nicht`() {
        startWaiting()
        session.setForeground(false)
        clock.advanceSeconds(500)
        session.setForeground(true)
        assertFalse(session.waitCompleted())
        assertEquals(90, session.remainingSeconds)
    }

    @Test
    fun `Bildschirm aus setzt zurueck`() {
        startWaiting()
        clock.advanceSeconds(70)
        session.setScreenOn(false)
        clock.advanceSeconds(5)
        session.setScreenOn(true)
        assertEquals(90, session.remainingSeconds)
    }

    @Test
    fun `Bildschirm aus im Vordergrund haelt den Countdown an, bis er wieder an ist`() {
        startWaiting()
        session.setScreenOn(false)
        assertEquals(90, session.remainingSeconds)
        clock.advanceSeconds(300)
        session.tick()
        assertEquals(90, session.remainingSeconds)
        assertFalse(session.waitCompleted())
    }

    @Test
    fun `nach Ablauf und Unterbrechung ist die Wartezeit wieder offen`() {
        startWaiting()
        clock.advanceSeconds(90)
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
        assertEquals(90, session.remainingSeconds)
    }

    @Test
    fun `Weg Begruenden startet keinen Countdown`() {
        session.setForeground(true)
        session.chooseJustify()
        assertEquals(FrictionSession.Path.JUSTIFY, session.path)
        clock.advanceSeconds(1000)
        assertFalse(session.waitCompleted())
    }

    @Test
    fun `Wahl des Weges Warten im Hintergrund startet erst bei Rueckkehr`() {
        session.chooseWait()
        clock.advanceSeconds(100)
        assertFalse(session.waitCompleted())
        session.setForeground(true)
        clock.advanceSeconds(89)
        session.tick()
        assertFalse(session.waitCompleted())
        clock.advanceSeconds(1)
        assertTrue(session.waitCompleted())
    }

    @Test
    fun `Wartezeit 0 ist sofort durch`() {
        val s = FrictionSession(clock, 0, 120)
        s.setForeground(true)
        s.chooseWait()
        assertTrue(s.waitCompleted())
        assertEquals(1f, s.progress, 0f)
    }

    @Test
    fun `Wartezeit ist einstellbar`() {
        val s = FrictionSession(clock, 30, 120)
        s.setForeground(true)
        s.chooseWait()
        assertEquals(30, s.remainingSeconds)
        clock.advanceSeconds(30)
        assertTrue(s.waitCompleted())
    }
}
