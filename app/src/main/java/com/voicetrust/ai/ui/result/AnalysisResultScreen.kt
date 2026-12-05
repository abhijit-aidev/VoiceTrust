package com.voicetrust.ai.ui.result

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.voicetrust.ai.components.InAppAlertSeverity
import com.voicetrust.ai.components.SignalAccentCard
import com.voicetrust.ai.components.SignalAlertDialog
import com.voicetrust.ai.components.SignalCard
import com.voicetrust.ai.components.SignalDivider
import com.voicetrust.ai.components.SignalErrorState
import com.voicetrust.ai.components.SignalGhostButton
import com.voicetrust.ai.components.SignalInAppAlertBanner
import com.voicetrust.ai.components.SignalKeyValueRow
import com.voicetrust.ai.components.SignalPrimaryButton
import com.voicetrust.ai.components.SignalSecondaryButton
import com.voicetrust.ai.components.SignalSectionHeader
import com.voicetrust.ai.components.ThreatMeter
import com.voicetrust.ai.domain.RiskAssessmentEngine
import com.voicetrust.ai.domain.model.AnalysisOutcomeStatus
import com.voicetrust.ai.domain.model.RiskAssessmentTier
import com.voicetrust.ai.domain.model.VoiceAnalysisRecord
import com.voicetrust.ai.theme.VoiceTrustThemeTokens
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/**
 * Polished Phase 10 Analysis Result screen connecting real AASIST inference outputs
 * to clear non-technical explanations, Threat Meter, limitations, and practical next steps.
 */
@Composable
fun AnalysisResultScreen(
    record: VoiceAnalysisRecord?,
    onReturnToVoiceLab: () -> Unit,
    onOpenHistory: () -> Unit,
    onDeleteRecord: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors
    var showTechnicalDetails by rememberSaveable { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }

    if (record == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(tokens.spacing.md),
            verticalArrangement = Arrangement.Center
        ) {
            SignalErrorState(
                title = "Analysis Report Not Found",
                supportingText = "This report may have been deleted from local history. Run a new check in Voice Lab or browse saved reports.",
                actionLabel = "Return to Voice Lab",
                onRetry = onReturnToVoiceLab
            )
        }
        return
    }

    val isFailed = record.analysisStatus == AnalysisOutcomeStatus.FAILED
    val formattedDate = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        .format(Date(record.analyzedAtEpochMs))

    val headline = when {
        isFailed -> "Analysis Could Not Complete"
        record.riskTier == RiskAssessmentTier.HIGH -> "High Risk · Synthetic Speech Signals Detected"
        record.riskTier == RiskAssessmentTier.ELEVATED -> "Suspicious · Verify Caller Independently"
        record.riskTier == RiskAssessmentTier.LOW -> "Low Risk · No Strong Synthetic Signal"
        else -> "Inconclusive · Could Not Confidently Classify"
    }

    val statusSubtext = when {
        isFailed -> "No risk category was assigned because analysis stopped before scoring."
        record.riskTier == RiskAssessmentTier.HIGH ->
            "This audio shows acoustic signals associated with synthetic or spoofed speech. It does not prove fraud."
        record.riskTier == RiskAssessmentTier.ELEVATED ->
            "Some acoustic patterns leaned toward synthetic speech. Further verification is recommended before acting."
        record.riskTier == RiskAssessmentTier.LOW ->
            "Low Risk does not prove that a voice is authentic. Always confirm urgent or financial requests independently."
        else ->
            "The model could not separate synthetic and human speech confidently enough to assign a Low, Suspicious, or High category."
    }

    val accentColor = when {
        isFailed -> colors.crimson
        record.riskTier == RiskAssessmentTier.HIGH -> colors.crimson
        record.riskTier == RiskAssessmentTier.ELEVATED -> colors.warning
        record.riskTier == RiskAssessmentTier.LOW -> colors.safe
        else -> colors.purple
    }

    val steps = record.recommendedSteps.ifEmpty {
        RiskAssessmentEngine.recommendedStepsFor(record.riskTier)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = tokens.spacing.md, vertical = tokens.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.lg)
    ) {
        // Contextual calm in-app alert banner for High Risk / Suspicious / Inconclusive
        when {
            isFailed -> {
                SignalInAppAlertBanner(
                    title = "Analysis Interrupted",
                    message = record.failureReason ?: "This clip could not be scored. Treat the recording as unverified.",
                    severity = InAppAlertSeverity.WARNING
                )
            }
            record.riskTier == RiskAssessmentTier.HIGH -> {
                SignalInAppAlertBanner(
                    title = "Pause Before Acting on This Voice",
                    message = "Signals associated with synthetic speech were detected. Verify through a known callback number — never rush transfers.",
                    severity = InAppAlertSeverity.HIGH_RISK
                )
            }
            record.riskTier == RiskAssessmentTier.ELEVATED -> {
                SignalInAppAlertBanner(
                    title = "Verification Recommended",
                    message = "The model flagged moderate synthetic-speech indicators. Confirm the speaker through an independent contact method.",
                    severity = InAppAlertSeverity.WARNING
                )
            }
            record.riskTier == RiskAssessmentTier.INCONCLUSIVE -> {
                SignalInAppAlertBanner(
                    title = "Inconclusive Check",
                    message = "VoiceTrust AI avoided forcing a risk tier because the acoustic signal was ambiguous or too short.",
                    severity = InAppAlertSeverity.INFO
                )
            }
        }

        // 1 & 2. Risk Category, Readable Status Label, and Visual Threat Meter
        SignalAccentCard(accentColor = accentColor) {
            Text(
                text = "${record.sourceLabel} · $formattedDate",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textMuted
            )
            Spacer(modifier = Modifier.height(tokens.spacing.xs))
            Text(
                text = headline,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(tokens.spacing.xs))
            Text(
                text = statusSubtext,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(tokens.spacing.md))
            ThreatMeter(
                tier = record.riskTier,
                confidencePercent = record.syntheticScorePercent
            )
        }

        // 3. Actual Model Score & What It Represents
        SignalCard {
            SignalSectionHeader(
                title = "Model Score & What It Represents",
                supportingText = record.scoreMeaning.ifBlank { RiskAssessmentEngine.MODEL_SCORE_DISCLAIMER }
            )
            Spacer(modifier = Modifier.height(tokens.spacing.sm))
            SignalDivider()
            SignalKeyValueRow(
                label = "Uncalibrated Model Score",
                value = record.syntheticScorePercent?.let { "$it / 100" } ?: "Not produced"
            )
            if (record.peakLogitMargin != null) {
                SignalDivider()
                SignalKeyValueRow(
                    label = "Logit Margin (spoof - human)",
                    value = String.format(Locale.US, "%+.2f", record.peakLogitMargin)
                )
            }
            SignalDivider()
            SignalKeyValueRow(
                label = "Analysis Status",
                value = record.analysisStatus.readableLabel
            )
            SignalDivider()
            SignalKeyValueRow(
                label = "Probability Notice",
                value = "Not a fraud probability"
            )
        }

        // 4. Plain-Language Explanation (Strictly grounded in real model outputs)
        SignalCard {
            SignalSectionHeader(
                title = "Plain-Language Summary",
                supportingText = "Based strictly on the actual model outputs — no unmeasured acoustic claims."
            )
            Spacer(modifier = Modifier.height(tokens.spacing.sm))
            Text(
                text = record.explanationSummary.ifBlank { statusSubtext },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary
            )
        }

        // 5. Recommended Next Steps
        SignalCard {
            SignalSectionHeader(
                title = "Recommended Next Steps",
                supportingText = "Practical steps to stay safe regardless of model score."
            )
            Spacer(modifier = Modifier.height(tokens.spacing.sm))
            Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
                steps.forEachIndexed { index, step ->
                    if (index > 0) SignalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm)
                    ) {
                        Text(
                            text = "0${index + 1}.",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.purpleOnContainer
                        )
                        Text(
                            text = step,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 6. Important Limitations & Uncertainty
        SignalCard {
            SignalSectionHeader(
                title = "Important Limitations & Uncertainty",
                supportingText = "Understand what this check can and cannot prove."
            )
            Spacer(modifier = Modifier.height(tokens.spacing.sm))
            Text(
                text = record.limitationsText.ifBlank { RiskAssessmentEngine.STANDARD_LIMITATIONS },
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )

            Spacer(modifier = Modifier.height(tokens.spacing.md))
            SignalGhostButton(
                text = if (showTechnicalDetails) "Hide Technical Model Details" else "Show Technical Model Details",
                onClick = { showTechnicalDetails = !showTechnicalDetails },
                leadingIcon = if (showTechnicalDetails) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                modifier = Modifier.fillMaxWidth()
            )

            if (showTechnicalDetails) {
                Spacer(modifier = Modifier.height(tokens.spacing.sm))
                SignalDivider()
                SignalKeyValueRow(label = "Model", value = record.modelName)
                SignalDivider()
                SignalKeyValueRow(label = "Model Version", value = record.modelVersion)
                if (record.rawSpoofLogit != null && record.rawBonaFideLogit != null) {
                    SignalDivider()
                    SignalKeyValueRow(
                        label = "Raw Logits [spoof, human]",
                        value = String.format(
                            Locale.US,
                            "[%.2f, %.2f]",
                            record.rawSpoofLogit,
                            record.rawBonaFideLogit
                        )
                    )
                }
                if (record.segmentCount > 0) {
                    SignalDivider()
                    SignalKeyValueRow(label = "Analyzed Segments", value = "${record.segmentCount} x [1, 64600]")
                }
                if (record.inferenceLatencyMs != null) {
                    SignalDivider()
                    SignalKeyValueRow(label = "Inference Time", value = "${record.inferenceLatencyMs} ms")
                }
                SignalDivider()
                SignalKeyValueRow(label = "Audio Stored", value = "Metadata only (no audio saved)")
            }
        }

        // 7. Return to Voice Lab, View History, and Optional Delete
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
            SignalPrimaryButton(
                text = "Return to Voice Lab",
                onClick = onReturnToVoiceLab,
                leadingIcon = Icons.Rounded.AudioFile,
                modifier = Modifier.fillMaxWidth()
            )
            SignalSecondaryButton(
                text = "View History",
                onClick = onOpenHistory,
                leadingIcon = Icons.Rounded.History,
                modifier = Modifier.fillMaxWidth()
            )
            if (onDeleteRecord != null) {
                SignalGhostButton(
                    text = "Delete This Report",
                    onClick = { showDeleteDialog = true },
                    leadingIcon = Icons.Rounded.DeleteOutline,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showDeleteDialog && onDeleteRecord != null) {
        SignalAlertDialog(
            title = "Delete Analysis Report?",
            message = "This removes \"${record.sourceLabel}\" from local history on this device. No audio recordings are stored.",
            confirmText = "Delete Report",
            dismissText = "Cancel",
            isHighRisk = true,
            icon = Icons.Rounded.Shield,
            onConfirm = {
                showDeleteDialog = false
                onDeleteRecord(record.id)
            },
            onDismiss = { showDeleteDialog = false }
        )
    }
}
