package com.voicetrust.ai.data.local

import com.voicetrust.ai.data.local.db.AnalysisReportDao
import com.voicetrust.ai.data.local.db.AnalysisReportEntity
import com.voicetrust.ai.domain.model.VoiceAnalysisRecord
import com.voicetrust.ai.utils.AppResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/**
 * Local metadata-only persistence contract for real voice analysis reports.
 * Starts empty — never pre-populates synthetic demo records or stores raw audio files.
 */
interface AnalysisHistoryStore {
    val records: Flow<AppResult<List<VoiceAnalysisRecord>>>
    fun observeRecordById(recordId: String): Flow<VoiceAnalysisRecord?>
    suspend fun saveRecord(record: VoiceAnalysisRecord): AppResult<Unit>
    suspend fun deleteRecord(recordId: String): AppResult<Unit>
    suspend fun clearAll(): AppResult<Unit>
}

/**
 * Room-backed local persistence ensuring analysis history survives app restarts,
 * supports individual and bulk deletion, and isolates storage errors cleanly.
 */
class RoomAnalysisHistoryStore(
    private val dao: AnalysisReportDao
) : AnalysisHistoryStore {

    override val records: Flow<AppResult<List<VoiceAnalysisRecord>>> =
        dao.observeAllReports()
            .map<List<AnalysisReportEntity>, AppResult<List<VoiceAnalysisRecord>>> { entities ->
                AppResult.Success(entities.map { it.toDomain() })
            }
            .catch { error ->
                emit(AppResult.Error("Unable to load saved voice analysis history.", error))
            }

    override fun observeRecordById(recordId: String): Flow<VoiceAnalysisRecord?> =
        dao.observeReportById(recordId)
            .map { entity -> entity?.toDomain() }
            .catch { emit(null) }

    override suspend fun saveRecord(record: VoiceAnalysisRecord): AppResult<Unit> {
        return try {
            dao.upsert(AnalysisReportEntity.fromDomain(record))
            AppResult.Success(Unit)
        } catch (error: Exception) {
            AppResult.Error("Unable to save analysis report to local storage.", error)
        }
    }

    override suspend fun deleteRecord(recordId: String): AppResult<Unit> {
        return try {
            dao.deleteById(recordId)
            AppResult.Success(Unit)
        } catch (error: Exception) {
            AppResult.Error("Unable to delete this analysis report. Please retry.", error)
        }
    }

    override suspend fun clearAll(): AppResult<Unit> {
        return try {
            dao.deleteAll()
            AppResult.Success(Unit)
        } catch (error: Exception) {
            AppResult.Error("Unable to clear local analysis history. Please retry.", error)
        }
    }
}
