package de.stundentakt.domain

import java.time.ZoneId

/** Einzige Zeitquelle der Domäne. Niemand ruft System.currentTimeMillis direkt auf. */
interface Clock {
    fun wallClockMillis(): Long

    /** SystemClock.elapsedRealtime */
    fun monotonicMillis(): Long

    fun zone(): ZoneId

    fun bootId(): String
}

/** Ein zusammengehöriger Messpunkt beider Zeitachsen samt Boot-Zyklus. */
data class TimeSample(
    val wallMillis: Long,
    val monotonicMillis: Long,
    val bootId: String,
)

/** Liest beide Zeitachsen unmittelbar nacheinander. */
fun Clock.sample(): TimeSample = TimeSample(wallClockMillis(), monotonicMillis(), bootId())
