package de.stundentakt.domain

import java.time.DayOfWeek

@JvmInline
value class PlanId(val value: Long)

@JvmInline
value class PackageName(val value: String)

enum class WindowMode { FIXED, SLIDING }

/**
 * startMinute < endMinute: normaler Bereich. startMinute > endMinute: über Mitternacht.
 * days bezieht sich immer auf den Starttag.
 *
 * Festlegung (Plan 02, offen gemeldet): startMinute == endMinute bedeutet 24 Stunden ab dem
 * Start, damit die Funktion total bleibt (z. B. "Mo-Fr 00:00-24:00" als 0/0).
 */
data class ActivePeriod(
    val days: Set<DayOfWeek>,
    val startMinuteOfDay: Int, // 0..1439
    val endMinuteOfDay: Int, // 0..1439
)

data class Plan(
    val id: PlanId,
    val name: String,
    val enabled: Boolean,
    val apps: Set<PackageName>,
    val windowMode: WindowMode,
    val windowLengthSeconds: Int,
    val quotaSeconds: Int, // 0 == gesperrt
    val activePeriods: List<ActivePeriod>, // leer == gilt immer
)
