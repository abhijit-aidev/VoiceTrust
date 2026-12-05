package com.voicetrust.ai.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.voicetrust.ai.domain.model.AnalysisOutcomeStatus
import com.voicetrust.ai.domain.model.RiskAssessmentTier
import com.voicetrust.ai.domain.model.VoiceAnalysisRecord

/**
 * Privacy-minimal Room entity storing only the metadata required to render Analysis History
 * and reopen full explainable reports. Never stores raw audio recordings or file paths.
 */
@Entity(tableName = "analysis_reports")
data class AnalysisReportEntity(
    @PrimaryKey val id: String,
    val sourceLabel: String,
    val analyzedAtEpochMs: Long,
    val durationSeconds: Int,
    val riskTierName: String,
    val analysisStatusName: String,
    val syntheticScorePercent: Int?,
    val modelName: String,
    val modelVersion: String,
    val rawSpoofLogit: Float?,
    val rawBonaFideLogit: Float?,
    val peakLogitMargin: Float?,
    val meanLogitMargin: Float?,
    val segmentCount: Int,
    val inferenceLatencyMs: Long?,
    val explanationSummary: String,
    val scoreMeaning: String,
    val limitationsText: String,
    val recommendedStepsSerialized: String,
    val calibrationDisclaimer: String,
    val failureReason: String?
) {
    fun toDomain(): VoiceAnalysisRecord {
        val tier = RiskAssessmentTier.entries.firstOrNull { it.name == riskTierName }
            ?: RiskAssessmentTier.UNVERIFIED
        val status = AnalysisOutcomeStatus.entries.firstOrNull { it.name == analysisStatusName }
            ?: AnalysisOutcomeStatus.COMPLETED
        val steps = if (recommendedStepsSerialized.isBlank()) {
            emptyList()
        } else {
            recommendedStepsSerialized.split(STEP_DELIMITER).filter { it.isNotBlank() }
        }
        return VoiceAnalysisRecord(
            id = id,
            sourceLabel = sourceLabel,
            analyzedAtEpochMs = analyzedAtEpochMs,
            durationSeconds = durationSeconds,
            riskTier = tier,
            analysisStatus = status,
            syntheticScorePercent = syntheticScorePercent,
            modelName = modelName,
            modelVersion = modelVersion,
            rawSpoofLogit = rawSpoofLogit,
            rawBonaFideLogit = rawBonaFideLogit,
            peakLogitMargin = peakLogitMargin,
            meanLogitMargin = meanLogitMargin,
            segmentCount = segmentCount,
            inferenceLatencyMs = inferenceLatencyMs,
            explanationSummary = explanationSummary,
            scoreMeaning = scoreMeaning,
            limitationsText = limitationsText,
            recommendedSteps = steps,
            calibrationDisclaimer = calibrationDisclaimer,
            failureReason = failureReason
        )
    }

    companion object {
        private const val STEP_DELIMITER = "\u001F"

        fun fromDomain(record: VoiceAnalysisRecord): AnalysisReportEntity {
            return AnalysisReportEntity(
                id = record.id,
                sourceLabel = record.sourceLabel,
                analyzedAtEpochMs = record.analyzedAtEpochMs,
                durationSeconds = record.durationSeconds,
                riskTierName = record.riskTier.name,
                analysisStatusName = record.analysisStatus.name,
                syntheticScorePercent = record.syntheticScorePercent,
                modelName = record.modelName,
                modelVersion = record.modelVersion,
                rawSpoofLogit = record.rawSpoofLogit,
                rawBonaFideLogit = record.rawBonaFideLogit,
                peakLogitMargin = record.peakLogitMargin,
                meanLogitMargin = record.meanLogitMargin,
                segmentCount = record.segmentCount,
                inferenceLatencyMs = record.inferenceLatencyMs,
                explanationSummary = record.explanationSummary,
                scoreMeaning = record.scoreMeaning,
                limitationsText = record.limitationsText,
                recommendedStepsSerialized = record.recommendedSteps.joinToString(STEP_DELIMITER),
                calibrationDisclaimer = record.calibrationDisclaimer,
                failureReason = record.failureReason
            )
        }
    }
}
