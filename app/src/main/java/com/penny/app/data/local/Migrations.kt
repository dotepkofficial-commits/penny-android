package com.penny.app.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Explicit Room database migrations.
 * Never uses fallbackToDestructiveMigration() in production.
 */
object PennyMigrations {
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // Adds index on detection_events.referenceId for faster cross-channel UTR deduplication
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS index_detection_events_referenceId ON detection_events(referenceId)"
            )
        }
    }
}
