package de.stundentakt.ui.format

import android.content.res.Resources
import de.stundentakt.R
import de.stundentakt.domain.ActivePeriod
import de.stundentakt.domain.PlanViolation
import de.stundentakt.domain.WindowMode
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** PLAN-34 / UI-25: Vorlagen für Geltungszeiten. */
enum class ActivePeriodPreset {
    ALWAYS,
    DAILY_7_20,
    WEEKDAYS,
    WEEKEND,
    NIGHTLY,
    CUSTOM,
    ;

    fun toActivePeriods(): List<ActivePeriod> = when (this) {
        ALWAYS -> emptyList()
        DAILY_7_20 -> listOf(ActivePeriod(ALL_DAYS, 7 * 60, 20 * 60))
        WEEKDAYS -> listOf(ActivePeriod(WEEKDAYS_SET, 0, 0))
        WEEKEND -> listOf(ActivePeriod(WEEKEND_SET, 0, 0))
        NIGHTLY -> listOf(ActivePeriod(ALL_DAYS, 22 * 60, 7 * 60))
        CUSTOM -> listOf(ActivePeriod(WEEKDAYS_SET, 8 * 60, 22 * 60))
    }

    companion object {
        val ALL_DAYS: Set<DayOfWeek> = DayOfWeek.entries.toSet()
        val WEEKDAYS_SET: Set<DayOfWeek> = setOf(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY,
        )
        val WEEKEND_SET: Set<DayOfWeek> = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

        fun detect(periods: List<ActivePeriod>): ActivePeriodPreset = when {
            periods.isEmpty() -> ALWAYS
            periods.size == 1 && periods[0] == ActivePeriod(ALL_DAYS, 7 * 60, 20 * 60) -> DAILY_7_20
            periods.size == 1 && periods[0] == ActivePeriod(WEEKDAYS_SET, 0, 0) -> WEEKDAYS
            periods.size == 1 && periods[0] == ActivePeriod(WEEKEND_SET, 0, 0) -> WEEKEND
            periods.size == 1 && periods[0] == ActivePeriod(ALL_DAYS, 22 * 60, 7 * 60) -> NIGHTLY
            else -> CUSTOM
        }
    }
}

/** Strukturierte Teile der Live-Zusammenfassung für typografische Betonung ohne String-Suche. */
data class FormattedPlanSummary(
    val prefix: String,
    val highlightedRule: String,
    val suffix: String,
) {
    val fullText: String get() = prefix + highlightedRule + suffix
}

/** Formatierungshilfen für Zeitangaben, Geltungszeiten und die Klartext-Zusammenfassung. */
object PlanFormatting {
    private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun formatMinuteOfDay(minuteOfDay: Int): String {
        val safe = minuteOfDay.coerceIn(0, 1439)
        return "%02d:%02d".format(safe / 60, safe % 60)
    }

    /** Parst "HH:MM" (00:00..23:59). Liefert null bei ungültiger Eingabe. */
    fun parseMinuteOfDay(text: String): Int? {
        val trimmed = text.trim()
        val match = TIME_REGEX.matchEntire(trimmed) ?: return null
        val hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }

    private val TIME_REGEX = Regex("""^(\d{1,2}):(\d{2})$""")

    fun formatClockTime(wallMillis: Long, zone: ZoneId): String =
        TIME_FMT.format(Instant.ofEpochMilli(wallMillis).atZone(zone))

    fun formatDayShort(resources: Resources, day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> resources.getString(R.string.day_mon)
        DayOfWeek.TUESDAY -> resources.getString(R.string.day_tue)
        DayOfWeek.WEDNESDAY -> resources.getString(R.string.day_wed)
        DayOfWeek.THURSDAY -> resources.getString(R.string.day_thu)
        DayOfWeek.FRIDAY -> resources.getString(R.string.day_fri)
        DayOfWeek.SATURDAY -> resources.getString(R.string.day_sat)
        DayOfWeek.SUNDAY -> resources.getString(R.string.day_sun)
    }

    fun formatApplicableFrom(resources: Resources, wallMillis: Long, zone: ZoneId): String {
        val at = Instant.ofEpochMilli(wallMillis).atZone(zone)
        val day = formatDayShort(resources, at.dayOfWeek)
        val time = TIME_FMT.format(at)
        return resources.getString(R.string.overview_applicable_from, "$day $time")
    }

    fun formatDays(resources: Resources, days: Set<DayOfWeek>): String = when {
        days.size == 7 -> resources.getString(R.string.days_daily)
        days == ActivePeriodPreset.WEEKDAYS_SET -> resources.getString(R.string.days_weekdays)
        days == ActivePeriodPreset.WEEKEND_SET -> resources.getString(R.string.days_weekend)
        else -> DayOfWeek.entries.filter { it in days }.joinToString(", ") { formatDayShort(resources, it) }
    }

    fun formatActivePeriod(resources: Resources, period: ActivePeriod): String {
        val daysText = formatDays(resources, period.days)
        val timePart = when {
            period.startMinuteOfDay == period.endMinuteOfDay -> {
                if (period.startMinuteOfDay == 0) {
                    resources.getString(R.string.editor_period_full_day)
                } else {
                    val t = formatMinuteOfDay(period.startMinuteOfDay)
                    "$t–$t ${resources.getString(R.string.editor_period_full_day)}"
                }
            }
            period.startMinuteOfDay > period.endMinuteOfDay -> {
                val start = formatMinuteOfDay(period.startMinuteOfDay)
                val end = formatMinuteOfDay(period.endMinuteOfDay)
                "$start–$end ${resources.getString(R.string.editor_period_overnight_suffix)}"
            }
            else -> {
                val start = formatMinuteOfDay(period.startMinuteOfDay)
                val end = formatMinuteOfDay(period.endMinuteOfDay)
                "$start–$end"
            }
        }
        return if (daysText.isEmpty()) timePart else "$daysText $timePart"
    }

    fun formatWindowLengthShort(resources: Resources, seconds: Int): String =
        if (seconds < 3600) {
            resources.getString(R.string.duration_min_short, seconds / 60)
        } else {
            resources.getString(R.string.duration_hour_short, seconds / 3600)
        }

    fun formatWindowLengthLong(resources: Resources, seconds: Int): String =
        if (seconds < 3600) {
            val mins = seconds / 60
            resources.getQuantityString(R.plurals.summary_minutes, mins, mins)
        } else {
            val hours = seconds / 3600
            resources.getQuantityString(R.plurals.summary_hours, hours, hours)
        }

    /** Für Restkontingent in der Übersicht: zeigt unter 5 min sekundengenau, sonst mm:ss bzw. h min. */
    fun formatRemainingDuration(resources: Resources, seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        return when {
            safe == 0 -> resources.getString(R.string.duration_min_short, 0)
            safe < 60 -> resources.getString(R.string.duration_seconds_short, safe)
            safe < 3600 -> {
                val mins = safe / 60
                val secs = safe % 60
                if (secs == 0) {
                    resources.getString(R.string.duration_min_short, mins)
                } else {
                    resources.getString(R.string.duration_min_sec_short, mins, secs)
                }
            }
            else -> {
                val hours = safe / 3600
                val mins = (safe % 3600) / 60
                if (mins == 0) {
                    resources.getString(R.string.duration_hour_short, hours)
                } else {
                    resources.getString(R.string.duration_hour_min_short, hours, mins)
                }
            }
        }
    }

    /** Formatiert die Wartezeit beim gleitenden Fenster (MEAS-51). */
    fun formatSlidingNextFree(resources: Resources, seconds: Int): String {
        if (seconds < 60) return resources.getString(R.string.overview_reset_sliding_less_minute)
        val totalMinutes = (seconds + 59) / 60
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours == 0 -> resources.getString(R.string.overview_reset_sliding_minutes, minutes)
            minutes == 0 -> resources.getString(R.string.overview_reset_sliding_hours, hours)
            else -> resources.getString(R.string.overview_reset_sliding_hours_minutes, hours, minutes)
        }
    }

    /** Erklärender Satz passend zu Modus und Fensterlänge (UI-21). */
    fun formatWindowModeHint(
        resources: Resources,
        windowMode: WindowMode,
        windowLengthSeconds: Int,
    ): String = when (windowMode) {
        WindowMode.FIXED -> when (windowLengthSeconds) {
            900 -> resources.getString(R.string.editor_hint_fixed_15m)
            1800 -> resources.getString(R.string.editor_hint_fixed_30m)
            3600 -> resources.getString(R.string.editor_hint_fixed_1h)
            86400 -> resources.getString(R.string.editor_hint_fixed_24h)
            else -> resources.getString(
                R.string.editor_hint_fixed_other,
                formatWindowLengthLong(resources, windowLengthSeconds),
            )
        }
        WindowMode.SLIDING -> when (windowLengthSeconds) {
            3600 -> resources.getString(R.string.editor_hint_sliding_1h)
            else -> resources.getString(
                R.string.editor_hint_sliding_other,
                formatWindowLengthLong(resources, windowLengthSeconds),
            )
        }
    }

    /**
     * UI-23, PLAN-38: Zusammenfassung in Alltagssprache in strukturierten Teilen,
     * damit die zentrale Zeitregel ohne String-Suche typografisch betont werden kann.
     * Nennt die Geltungszeit immer ausdrücklich, auch wenn sie „gilt immer“ lautet.
     */
    fun formatPlanSummaryParts(
        resources: Resources,
        appLabels: List<String>,
        windowMode: WindowMode,
        windowLengthSeconds: Int,
        quotaSeconds: Int,
        activePeriods: List<ActivePeriod>,
    ): FormattedPlanSummary {
        val appsPart = when (appLabels.size) {
            0 -> resources.getString(R.string.summary_no_apps)
            1 -> appLabels[0]
            2 -> resources.getString(R.string.summary_apps_two, appLabels[0], appLabels[1])
            else -> resources.getString(R.string.summary_apps_more, appLabels[0], appLabels[1], appLabels.size - 2)
        }

        val prefix = if (quotaSeconds > 0 && appLabels.size > 1) {
            resources.getString(R.string.summary_prefix_shared, appsPart)
        } else {
            resources.getString(R.string.summary_prefix_single, appsPart)
        }

        val highlightedRule = if (quotaSeconds == 0) {
            resources.getString(R.string.summary_quota_blocked)
        } else {
            val quotaMinutes = quotaSeconds / 60
            val quotaText = resources.getQuantityString(R.plurals.summary_minutes, quotaMinutes, quotaMinutes)
            when (windowMode) {
                WindowMode.FIXED -> when (windowLengthSeconds) {
                    1800 -> resources.getString(R.string.summary_quota_fixed_half_hour, quotaText)
                    3600 -> resources.getString(R.string.summary_quota_fixed_hour, quotaText)
                    86400 -> resources.getString(R.string.summary_quota_fixed_day, quotaText)
                    else -> resources.getString(
                        R.string.summary_quota_fixed_other,
                        quotaText,
                        formatWindowLengthLong(resources, windowLengthSeconds),
                    )
                }
                WindowMode.SLIDING -> when (windowLengthSeconds) {
                    3600 -> resources.getString(R.string.summary_quota_sliding_hour, quotaText)
                    else -> resources.getString(
                        R.string.summary_quota_sliding_other,
                        quotaText,
                        formatWindowLengthLong(resources, windowLengthSeconds),
                    )
                }
            }
        }

        val suffix = if (activePeriods.isEmpty()) {
            resources.getString(R.string.summary_suffix_always)
        } else {
            val joined = activePeriods.joinToString(" · ") { formatActivePeriod(resources, it) }
            resources.getString(R.string.summary_suffix_periods, joined)
        }

        return FormattedPlanSummary(
            prefix = prefix,
            highlightedRule = highlightedRule,
            suffix = suffix,
        )
    }

    /**
     * UI-23, PLAN-38: Zusammenfassung in Alltagssprache über dem Speichern-Knopf.
     * Nennt die Geltungszeit immer ausdrücklich, auch wenn sie „gilt immer“ lautet.
     */
    fun formatPlanSummary(
        resources: Resources,
        appLabels: List<String>,
        windowMode: WindowMode,
        windowLengthSeconds: Int,
        quotaSeconds: Int,
        activePeriods: List<ActivePeriod>,
    ): String = formatPlanSummaryParts(
        resources = resources,
        appLabels = appLabels,
        windowMode = windowMode,
        windowLengthSeconds = windowLengthSeconds,
        quotaSeconds = quotaSeconds,
        activePeriods = activePeriods,
    ).fullText

    fun formatViolation(resources: Resources, violation: PlanViolation): String = when (violation) {
        PlanViolation.NO_APPS -> resources.getString(R.string.validation_no_apps)
        PlanViolation.WINDOW_LENGTH_NOT_ALLOWED -> resources.getString(R.string.validation_window_length_not_allowed)
        PlanViolation.QUOTA_NEGATIVE -> resources.getString(R.string.validation_quota_negative)
        PlanViolation.QUOTA_EXCEEDS_WINDOW -> resources.getString(R.string.validation_quota_exceeds_window)
        PlanViolation.SLIDING_WINDOW_TOO_LONG -> resources.getString(R.string.validation_sliding_too_long)
        PlanViolation.PERIOD_MINUTE_OUT_OF_RANGE -> resources.getString(R.string.validation_period_minute_out_of_range)
        PlanViolation.PERIOD_WITHOUT_DAYS -> resources.getString(R.string.validation_period_without_days)
    }
}
