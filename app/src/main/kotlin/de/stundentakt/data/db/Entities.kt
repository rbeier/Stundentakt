package de.stundentakt.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/**
 * Room-Entitäten (ARC-30). Sie sind Persistenzdetail: die Domäne kennt sie nicht, die
 * Abbildung steht in `PlanMapping.kt`.
 *
 * Tabelle `window_state` gibt es bewusst nicht - siehe Plan 03, "Entscheidungen (Umsetzung)".
 */
@Entity(tableName = "plan")
data class PlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val name: String,
    val enabled: Boolean,
    /** `WindowMode.name`; als Text gespeichert, damit Reihenfolge-Änderungen im Enum nichts verschieben. */
    val windowMode: String,
    val windowLengthSeconds: Int,
    val quotaSeconds: Int,
)

/** Paketname je Plan. Kein Fremdschlüssel auf installierte Apps: Deinstalliertes bleibt (PLAN-14). */
@Entity(
    tableName = "plan_app",
    primaryKeys = ["planId", "packageName"],
    foreignKeys = [
        ForeignKey(
            entity = PlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["planId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class PlanAppEntity(
    val planId: Long,
    val packageName: String,
)

@Entity(
    tableName = "active_period",
    foreignKeys = [
        ForeignKey(
            entity = PlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["planId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("planId")],
)
data class ActivePeriodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val planId: Long,
    /** Reihenfolge in `Plan.activePeriods`. */
    val position: Int,
    /** Bit (DayOfWeek.value - 1) gesetzt: Montag = Bit 0 ... Sonntag = Bit 6. */
    val daysMask: Int,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
)

/**
 * PRIV-20: nur `planId`, nie ein Paketname. PRIV-31: keine Spalte für etwas anderes als
 * Zeitpunkte, Plan und Boot-Zyklus.
 */
@Entity(
    tableName = "usage_segment",
    foreignKeys = [
        ForeignKey(
            entity = PlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["planId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("planId", "startWallMillis"), Index("endWallMillis")],
)
data class UsageSegmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val planId: Long,
    val startWallMillis: Long,
    val endWallMillis: Long,
    val startMonotonicMillis: Long,
    val endMonotonicMillis: Long,
    @ColumnInfo(name = "bootId") val bootId: String,
)

/** Leseprojektion (keine Tabelle): Plan samt Kindzeilen. */
data class PlanWithDetails(
    @Embedded val plan: PlanEntity,
    @Relation(parentColumn = "id", entityColumn = "planId") val apps: List<PlanAppEntity>,
    @Relation(parentColumn = "id", entityColumn = "planId") val periods: List<ActivePeriodEntity>,
)
