package de.stundentakt.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration

/**
 * Schemaversion 1 (ARC-31). Jede Änderung am Schema erhöht die Version, bringt eine
 * [Migration] in [MIGRATIONS] und ein exportiertes Schema unter `app/schemas/`.
 */
@Database(
    entities = [PlanEntity::class, PlanAppEntity::class, ActivePeriodEntity::class, UsageSegmentEntity::class],
    version = AppDatabase.VERSION,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun planDao(): PlanDao
    abstract fun usageSegmentDao(): UsageSegmentDao

    companion object {
        const val VERSION = 1
        const val FILE_NAME = "stundentakt.db"

        /** Bisher leer: es gibt nur Version 1. */
        val MIGRATIONS: Array<Migration> = emptyArray()

        // ARC-31: bewusst KEIN fallbackToDestructiveMigration - ein Datenverlust hieße, alle Pläne wären weg.
        fun open(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, FILE_NAME)
                .addMigrations(*MIGRATIONS)
                .build()
    }
}
