package de.stundentakt.domain

import java.time.ZoneId

/**
 * Testuhr: Wanduhr und monotone Zeit lassen sich unabhängig voneinander verstellen.
 * [advance] lässt beide gleich viel vergehen (echte Zeit); [setWall] verstellt nur die Wanduhr.
 */
class FakeClock(
    var wall: Long = 0L,
    var mono: Long = 1_000_000L,
    var zone: ZoneId = ZoneId.of("UTC"),
    var boot: String = "boot-1",
) : Clock {
    override fun wallClockMillis() = wall
    override fun monotonicMillis() = mono
    override fun zone() = zone
    override fun bootId() = boot

    fun advanceMillis(millis: Long) {
        wall += millis
        mono += millis
    }

    fun advanceSeconds(seconds: Long) = advanceMillis(seconds * 1000)
    fun advanceMinutes(minutes: Long) = advanceMillis(minutes * 60_000)

    /** Nutzer stellt nur die Wanduhr (Delta in Millisekunden, negativ = zurück). */
    fun jumpWall(deltaMillis: Long) {
        wall += deltaMillis
    }

    /** Neustart: monotone Uhr beginnt bei 0, neue Boot-Kennung, Wanduhr läuft weiter. */
    fun reboot(newBootId: String, wallDowntimeMillis: Long = 60_000) {
        wall += wallDowntimeMillis
        mono = 0L
        boot = newBootId
    }
}
