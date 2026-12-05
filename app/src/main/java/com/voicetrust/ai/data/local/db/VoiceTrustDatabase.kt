package com.voicetrust.ai.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration

/**
 * Local Room persistence for VoiceTrust AI analysis history metadata.
 *
 * Migration policy:
 * - Never calls fallbackToDestructiveMigration() so stored user history is never silently wiped.
 * - Future schema updates must append an explicit Migration to [VoiceTrustDatabaseMigrations.ALL].
 */
@Database(
    entities = [AnalysisReportEntity::class],
    version = 1,
    exportSchema = false
)
abstract class VoiceTrustDatabase : RoomDatabase() {
    abstract fun analysisReportDao(): AnalysisReportDao

    companion object {
        const val DATABASE_NAME = "voicetrust_history.db"

        fun create(context: Context): VoiceTrustDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                VoiceTrustDatabase::class.java,
                DATABASE_NAME
            )
                .addMigrations(*VoiceTrustDatabaseMigrations.ALL)
                .build()
        }
    }
}

/**
 * Registry of explicit, tested Room schema migrations for future database versions.
 */
object VoiceTrustDatabaseMigrations {
    val ALL: Array<Migration> = emptyArray()
}
