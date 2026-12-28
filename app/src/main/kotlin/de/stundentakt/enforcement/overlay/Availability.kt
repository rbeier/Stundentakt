package de.stundentakt.enforcement.overlay

/** Wann wieder Zeit verfügbar ist, so wie die Engine es meldet (`ShowBlock`). */
sealed interface Availability {
    /** Festes Fenster: Zeitpunkt der Wanduhr (ENF-12). */
    data class FixedAt(val wallMillis: Long) : Availability

    /** Gleitendes Fenster: Zeitpunkt auf der monotonen Uhr, ab dem wieder Zeit frei wird (ENF-12). */
    data class SlidingAt(val monotonicMillis: Long) : Availability

    /** Die Engine nennt weder Zeitpunkt noch Dauer (z. B. Kontingent 0): es wird nichts versprochen. */
    data object Unknown : Availability

    companion object {
        fun of(resetAtWallMillis: Long?, nextFreeInSeconds: Int?, nowMonotonicMillis: Long): Availability = when {
            resetAtWallMillis != null -> FixedAt(resetAtWallMillis)
            nextFreeInSeconds != null -> SlidingAt(nowMonotonicMillis + nextFreeInSeconds * 1000L)
            else -> Unknown
        }
    }
}

/** Was auf dem Bildschirm steht, ohne Sprache: die Oberfläche setzt daraus den Text zusammen. */
sealed interface AvailabilityText {
    data object InLessThanMinute : AvailabilityText
    data class InMinutes(val minutes: Int) : AvailabilityText
    data class InHours(val hours: Int) : AvailabilityText
    data class InHoursMinutes(val hours: Int, val minutes: Int) : AvailabilityText
    data object Unknown : AvailabilityText

    companion object {
        /**
         * Reine Funktion; die Zeitwerte kommen von außen (`Clock`), hier wird nie die Systemuhr gelesen.
         * Beide Fenstermodi werden relativ angezeigt. Restdauer wird aufgerundet, unter einer Minute
         * heißt es "weniger als eine Minute".
         */
        fun describe(
            availability: Availability,
            nowWallMillis: Long,
            nowMonotonicMillis: Long,
        ): AvailabilityText = when (availability) {
            Availability.Unknown -> Unknown
            is Availability.FixedAt -> describeDurationSeconds((availability.wallMillis - nowWallMillis) / 1000)
            is Availability.SlidingAt -> describeDurationSeconds((availability.monotonicMillis - nowMonotonicMillis) / 1000)
        }

        private fun describeDurationSeconds(seconds: Long): AvailabilityText {
            if (seconds < 60) return InLessThanMinute
            val totalMinutes = ((seconds + 59) / 60).toInt()
            val hours = totalMinutes / 60
            val minutes = totalMinutes % 60
            return when {
                hours == 0 -> InMinutes(minutes)
                minutes == 0 -> InHours(hours)
                else -> InHoursMinutes(hours, minutes)
            }
        }
    }
}
