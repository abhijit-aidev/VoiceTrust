package com.voicetrust.ai.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AnalysisReportDao {

    @Query("SELECT * FROM analysis_reports ORDER BY analyzedAtEpochMs DESC")
    fun observeAllReports(): Flow<List<AnalysisReportEntity>>

    @Query("SELECT * FROM analysis_reports WHERE id = :reportId LIMIT 1")
    fun observeReportById(reportId: String): Flow<AnalysisReportEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AnalysisReportEntity)

    @Query("DELETE FROM analysis_reports WHERE id = :reportId")
    suspend fun deleteById(reportId: String)

    @Query("DELETE FROM analysis_reports")
    suspend fun deleteAll()
}
