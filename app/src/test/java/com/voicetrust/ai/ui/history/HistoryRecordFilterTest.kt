package com.voicetrust.ai.ui.history

import com.voicetrust.ai.domain.model.AnalysisOutcomeStatus
import com.voicetrust.ai.domain.model.RiskAssessmentTier
import com.voicetrust.ai.domain.model.VoiceAnalysisRecord
import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryRecordFilterTest {

    private val sampleRecords = listOf(
        VoiceAnalysisRecord(
            id = "1",
            sourceLabel = "family_call.wav",
            analyzedAtEpochMs = 4000L,
            durationSeconds = 5,
            riskTier = RiskAssessmentTier.LOW,
            analysisStatus = AnalysisOutcomeStatus.COMPLETED
        ),
        VoiceAnalysisRecord(
            id = "2",
            sourceLabel = "bank_voicemail.m4a",
            analyzedAtEpochMs = 3000L,
            durationSeconds = 7,
            riskTier = RiskAssessmentTier.ELEVATED,
            analysisStatus = AnalysisOutcomeStatus.COMPLETED
        ),
        VoiceAnalysisRecord(
            id = "3",
            sourceLabel = "urgent_transfer.mp3",
            analyzedAtEpochMs = 2000L,
            durationSeconds = 9,
            riskTier = RiskAssessmentTier.HIGH,
            analysisStatus = AnalysisOutcomeStatus.COMPLETED
        ),
        VoiceAnalysisRecord(
            id = "4",
            sourceLabel = "noisy_clip.wav",
            analyzedAtEpochMs = 1000L,
            durationSeconds = 2,
            riskTier = RiskAssessmentTier.INCONCLUSIVE,
            analysisStatus = AnalysisOutcomeStatus.INCONCLUSIVE
        ),
        VoiceAnalysisRecord(
            id = "5",
            sourceLabel = "corrupt_note.aac",
            analyzedAtEpochMs = 500L,
            durationSeconds = 0,
            riskTier = RiskAssessmentTier.UNVERIFIED,
            analysisStatus = AnalysisOutcomeStatus.FAILED
        )
    )

    @Test
    fun apply_filtersEachRiskCategoryAndInconclusiveOrFailedAccurately() {
        assertEquals(5, HistoryRecordFilter.apply(sampleRecords, HistoryFilterOption.ALL, "").size)
        assertEquals(listOf("1"), HistoryRecordFilter.apply(sampleRecords, HistoryFilterOption.LOW_RISK, "").map { it.id })
        assertEquals(listOf("2"), HistoryRecordFilter.apply(sampleRecords, HistoryFilterOption.SUSPICIOUS, "").map { it.id })
        assertEquals(listOf("3"), HistoryRecordFilter.apply(sampleRecords, HistoryFilterOption.HIGH_RISK, "").map { it.id })
        assertEquals(
            listOf("4", "5"),
            HistoryRecordFilter.apply(sampleRecords, HistoryFilterOption.INCONCLUSIVE_OR_FAILED, "").map { it.id }
        )
    }

    @Test
    fun apply_combinesCaseInsensitiveFilenameSearchWithFilter() {
        val searchOnly = HistoryRecordFilter.apply(sampleRecords, HistoryFilterOption.ALL, "VOICEMAIL")
        assertEquals(listOf("2"), searchOnly.map { it.id })

        val mismatch = HistoryRecordFilter.apply(sampleRecords, HistoryFilterOption.HIGH_RISK, "voicemail")
        assertEquals(emptyList<String>(), mismatch.map { it.id })
    }
}
