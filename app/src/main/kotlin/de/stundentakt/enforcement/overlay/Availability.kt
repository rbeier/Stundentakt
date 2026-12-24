package de.stundentakt.enforcement.overlay

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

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
    data class Today(val time: String) : AvailabilityText
    data class Tomorrow(val time: String) : AvailabilityText
    data class OnDate(val date: String, val time: String) : AvailabilityText
    data object InLessThanMinute : AvailabilityText
    data class InMinutes(val minutes: Int) : AvailabilityText
    data class InHours(val hours: Int) : AvailabilityText
    data class InHoursMinutes(val hours: Int, val minutes: Int) : AvailabilityText
    data object Unknown : AvailabilityText

    companion object {
        /**
         * Reine Funktion; die Zeitwerte kommen von außen (`Clock`), hier wird nie die Systemuhr gelesen.
         * Restdauer wird aufgerundet, unter einer Minute heißt es "weniger als eine Minute".
         */
        fun describe(
            availability: Availability,
            nowWallMillis: Long,
            nowMonotonicMillis: Long,
            zone: ZoneId,
            locale: Locale = Locale.getDefault(),
        ): AvailabilityText = when (availability) {
            Availability.Unknown -> Unknown
            is Availability.FixedAt -> {
                val at = Instant.ofEpochMilli(availability.wallMillis).atZone(zone)
                val today = Instant.ofEpochMilli(nowWallMillis).atZone(zone).toLocalDate()
                val day: LocalDate = at.toLocalDate()
                val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(at)
                when (day) {
                    today -> Today(time)
                    today.plusDays(1) -> Tomorrow(time)
                    else -> OnDate(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(at), time)
                }
            }
            is Availability.SlidingAt -> {
                val seconds = (availability.monotonicMillis - nowMonotonicMillis) / 1000
                if (seconds < 60) {
                    InLessThanMinute
                } else {
                    val totalMinutes = ((seconds + 59) / 60).toInt()
                    val hours = totalMinutes / 60
                    val minutes = totalMinutes % 60
                    when {
                        hours == 0 -> InMinutes(minutes)
                        minutes == 0 -> InHours(hours)
                        else -> InHoursMinutes(hours, minutes)
                    }
                }
            }
        }
    }
}
