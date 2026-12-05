package com.voicetrust.ai.ui.voicelab

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.voicetrust.ai.ai.InferenceModelMetadata
import com.voicetrust.ai.ai.VoiceInferenceOutput
import com.voicetrust.ai.components.SignalAccentCard
import com.voicetrust.ai.components.SignalCard
import com.voicetrust.ai.components.SignalCore
import com.voicetrust.ai.components.SignalDivider
import com.voicetrust.ai.components.SignalErrorState
import com.voicetrust.ai.components.SignalGhostButton
import com.voicetrust.ai.components.SignalKeyValueRow
import com.voicetrust.ai.components.SignalLoadingState
import com.voicetrust.ai.components.SignalPrimaryButton
import com.voicetrust.ai.components.SignalSecondaryButton
import com.voicetrust.ai.components.SignalSectionHeader
import com.voicetrust.ai.components.SignalStatusIndicator
import com.voicetrust.ai.components.SignalStatusTone
import com.voicetrust.ai.components.SignalStepProgressBar
import com.voicetrust.ai.components.ThreatMeter
import com.voicetrust.ai.components.VoicePulse
import com.voicetrust.ai.components.VoicePulseMode
import com.voicetrust.ai.data.audio.AudioPlaybackState
import com.voicetrust.ai.data.audio.ImportedAudioFile
import com.voicetrust.ai.data.audio.PreprocessedAudioSummary
import com.voicetrust.ai.data.audio.PreprocessingStage
import com.voicetrust.ai.data.audio.SupportedAudioFormat
import com.voicetrust.ai.domain.model.RiskAssessmentTier
import com.voicetrust.ai.domain.model.VoiceAnalysisRecord
import com.voicetrust.ai.theme.VoiceTrustThemeTokens
import java.util.Locale

@Composable
fun VoiceLabScreen(
    uiState: VoiceLabUiState,
    onAudioDocumentPicked: (String?) -> Unit,
    onAudioPickerCancelled: () -> Unit,
    onTogglePlayback: () -> Unit,
    onSeekPlayback: (Long) -> Unit,
    onAnalyzeVoiceClicked: () -> Unit,
    onCancelAnalysisClicked: () -> Unit,
    onClearSelection: () -> Unit,
    onOpenAnalysisResult: (String) -> Unit = {},
    onOpenHistory: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors

    val audioDocumentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onAudioDocumentPicked(uri.toString())
        } else {
            onAudioPickerCancelled()
        }
    }

    val launchAudioPicker: () -> Unit = {
        if (!uiState.isBusy) {
            audioDocumentPicker.launch(SupportedAudioFormat.supportedPickerMimeTypes)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = tokens.spacing.md, vertical = tokens.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.lg)
    ) {
        // Header + 4-step workflow progression
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
            Text(
                text = "Voice Lab",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )
            Text(
                text = "Import a voice message or audio clip to scan for synthetic voice-cloning indicators.",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(tokens.spacing.xs))
            VoiceLabStepIndicator(currentStep = uiState.currentStep)
        }

        // Step 1: Prominent Choose Audio action (SAF import)
        SignalCard {
            SignalSectionHeader(
                title = if (uiState.selectedAudio == null) "Select Audio Clip" else "Audio Source",
                supportingText = "Uses Android's document picker so VoiceTrust AI only accesses the single file you select."
            )
            Spacer(modifier = Modifier.height(tokens.spacing.md))

            if (uiState.selectedAudio == null) {
                SignalPrimaryButton(
                    text = "Choose Audio",
                    onClick = launchAudioPicker,
                    enabled = !uiState.isBusy,
                    isLoading = uiState.stage is VoiceLabStage.Importing,
                    leadingIcon = Icons.Rounded.AudioFile,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                SignalSecondaryButton(
                    text = "Choose Another Audio",
                    onClick = launchAudioPicker,
                    enabled = !uiState.isBusy,
                    isLoading = uiState.stage is VoiceLabStage.Importing,
                    leadingIcon = Icons.Rounded.AudioFile,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (uiState.statusNotice != null) {
                Spacer(modifier = Modifier.height(tokens.spacing.sm))
                Text(
                    text = uiState.statusNotice,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted
                )
            }
        }

        // Validation Error State
        val validationFailure = uiState.validationFailure
        if (validationFailure != null) {
            SignalErrorState(
                title = validationFailure.title,
                supportingText = validationFailure.message,
                actionLabel = "Choose Another File",
                onRetry = launchAudioPicker
            )
        }

        // Step 2: Selected-Audio Preview + Real Playback + Prominent Analyze Voice CTA
        val selectedAudio = uiState.selectedAudio
        if (selectedAudio != null) {
            SelectedAudioPreviewCard(
                audio = selectedAudio,
                playback = uiState.playback,
                stage = uiState.stage,
                isBusy = uiState.isBusy,
                onTogglePlayback = onTogglePlayback,
                onSeekPlayback = onSeekPlayback,
                onAnalyzeVoiceClicked = onAnalyzeVoiceClicked,
                onClearSelection = onClearSelection
            )
        }

        // Step 3 & 4: Signal Scan Progress & Honest Model Outcomes
        when (val stage = uiState.stage) {
            is VoiceLabStage.Importing -> {
                SignalLoadingState(
                    title = "Reading audio",
                    supportingText = "Checking format compatibility, file readability, size, and duration limits."
                )
            }
            is VoiceLabStage.Preprocessing -> {
                SignalScanActiveCard(
                    headline = stage.stage.userLabel,
                    supportingText = stage.stage.detailLabel,
                    stepIndex = stage.stage.ordinal + 1,
                    totalSteps = PreprocessingStage.entries.size + 1,
                    onCancel = onCancelAnalysisClicked
                )
            }
            is VoiceLabStage.RunningInference -> {
                SignalScanActiveCard(
                    headline = "Signal Scan · Running Detection",
                    supportingText = "Evaluating prepared audio tensors on-device with ONNX Runtime Mobile.",
                    stepIndex = PreprocessingStage.entries.size + 1,
                    totalSteps = PreprocessingStage.entries.size + 1,
                    onCancel = onCancelAnalysisClicked
                )
            }
            is VoiceLabStage.Completed -> {
                CompletedAnalysisResultCard(
                    record = stage.record,
                    output = stage.inferenceOutput,
                    summary = stage.summary,
                    onOpenFullReport = { onOpenAnalysisResult(stage.record.id) },
                    onOpenHistory = onOpenHistory,
                    onChooseAnother = launchAudioPicker
                )
            }
            is VoiceLabStage.ModelAssetRequired -> {
                ModelAssetRequiredResultCard(
                    summary = stage.summary,
                    metadata = stage.metadata,
                    explanation = stage.explanation,
                    onChooseAnother = launchAudioPicker
                )
            }
            is VoiceLabStage.Failed -> {
                SignalErrorState(
                    title = stage.title,
                    supportingText = stage.message,
                    actionLabel = "Try Again",
                    onRetry = if (selectedAudio != null) onAnalyzeVoiceClicked else launchAudioPicker
                )
            }
            VoiceLabStage.Idle -> Unit
        }

        // Privacy & Supported Formats card (keeping technical details calm and secondary)
        SignalCard {
            SignalSectionHeader(
                title = "Supported Audio & Privacy",
                supportingText = "On-device processing only — temporary buffers are cleared automatically after each scan."
            )
            Spacer(modifier = Modifier.height(tokens.spacing.sm))
            SignalDivider()
            SignalKeyValueRow(label = "Supported Formats", value = "WAV, MP3, M4A, AAC, FLAC")
            SignalDivider()
            SignalKeyValueRow(label = "File Limits", value = "Up to 25 MB · Max 10 min")
            uiState.modelMetadata?.let { meta ->
                SignalDivider()
                SignalKeyValueRow(label = "Detection Engine", value = meta.modelName)
            }
            Spacer(modifier = Modifier.height(tokens.spacing.sm))
            SignalStatusIndicator(
                label = "On-device Signal Scan · No cloud upload",
                tone = SignalStatusTone.NEUTRAL,
                icon = Icons.Rounded.Lock
            )
        }
    }
}

@Composable
private fun SignalScanActiveCard(
    headline: String,
    supportingText: String,
    stepIndex: Int,
    totalSteps: Int,
    onCancel: () -> Unit
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors

    SignalAccentCard(accentColor = colors.purple) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md)
        ) {
            SignalCore(isHighRisk = false, size = 72.dp)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Text(
                    text = supportingText,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }
        Spacer(modifier = Modifier.height(tokens.spacing.md))
        SignalStepProgressBar(currentStep = stepIndex, totalSteps = totalSteps)
        Spacer(modifier = Modifier.height(tokens.spacing.sm))
        VoicePulse(mode = VoicePulseMode.ANALYZING)
        Spacer(modifier = Modifier.height(tokens.spacing.md))
        SignalGhostButton(
            text = "Cancel Signal Scan",
            onClick = onCancel,
            leadingIcon = Icons.Rounded.Cancel,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun CompletedAnalysisResultCard(
    record: VoiceAnalysisRecord,
    output: VoiceInferenceOutput,
    summary: PreprocessedAudioSummary,
    onOpenFullReport: () -> Unit,
    onOpenHistory: () -> Unit,
    onChooseAnother: () -> Unit
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors
    var showTechnicalDetails by rememberSaveable { mutableStateOf(false) }

    val userHeadline = when (output.riskTier) {
        RiskAssessmentTier.HIGH -> "High Risk · Synthetic Speech Signals Detected"
        RiskAssessmentTier.ELEVATED -> "Suspicious · Further Verification Recommended"
        RiskAssessmentTier.LOW -> "Low Risk · No Strong Synthetic Signal"
        RiskAssessmentTier.INCONCLUSIVE -> "Inconclusive · Could Not Confidently Classify"
        RiskAssessmentTier.UNVERIFIED -> "Unverified Audio"
    }

    val userGuidance = record.explanationSummary.ifBlank {
        when (output.riskTier) {
            RiskAssessmentTier.HIGH ->
                "This audio shows acoustic signals associated with synthetic or spoofed speech. It does not prove fraud — hang up and call back using a trusted saved number."
            RiskAssessmentTier.ELEVATED ->
                "The model leaned toward synthetic speech indicators. Further verification is recommended before taking action."
            RiskAssessmentTier.LOW ->
                "Low Risk does not prove authenticity. Always confirm urgent financial or security requests through a trusted channel."
            RiskAssessmentTier.INCONCLUSIVE ->
                "The model could not confidently separate synthetic and human speech for this clip. Verify the speaker independently."
            RiskAssessmentTier.UNVERIFIED ->
                "No risk category could be assigned for this clip."
        }
    }

    SignalAccentCard(
        accentColor = when (output.riskTier) {
            RiskAssessmentTier.HIGH -> colors.crimson
            RiskAssessmentTier.ELEVATED -> colors.warning
            RiskAssessmentTier.LOW -> colors.safe
            else -> colors.purple
        }
    ) {
        SignalSectionHeader(
            title = userHeadline,
            supportingText = userGuidance
        )
        Spacer(modifier = Modifier.height(tokens.spacing.md))
        ThreatMeter(
            tier = output.riskTier,
            confidencePercent = record.syntheticScorePercent
        )
        Spacer(modifier = Modifier.height(tokens.spacing.sm))
        Text(
            text = output.calibrationDisclaimer,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textMuted
        )

        Spacer(modifier = Modifier.height(tokens.spacing.md))
        SignalPrimaryButton(
            text = "Open Full Analysis Report",
            onClick = onOpenFullReport,
            leadingIcon = Icons.Rounded.Shield,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(tokens.spacing.sm))
        SignalSecondaryButton(
            text = "View History",
            onClick = onOpenHistory,
            leadingIcon = Icons.Rounded.History,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(tokens.spacing.sm))
        SignalGhostButton(
            text = if (showTechnicalDetails) "Hide Technical Model Details" else "Show Technical Model Details",
            onClick = { showTechnicalDetails = !showTechnicalDetails },
            leadingIcon = if (showTechnicalDetails) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            modifier = Modifier.fillMaxWidth()
        )

        if (showTechnicalDetails) {
            Spacer(modifier = Modifier.height(tokens.spacing.sm))
            SignalDivider()
            SignalKeyValueRow(label = "Model", value = output.modelMetadata.modelName)
            SignalDivider()
            SignalKeyValueRow(label = "License", value = output.modelMetadata.license)
            SignalDivider()
            SignalKeyValueRow(label = "Runtime", value = output.modelMetadata.runtimeName)
            SignalDivider()
            SignalKeyValueRow(
                label = "Raw Logits [spoof, bona]",
                value = String.format(
                    Locale.US,
                    "[%.2f, %.2f]",
                    output.rawSpoofLogit,
                    output.rawBonaFideLogit
                )
            )
            SignalDivider()
            SignalKeyValueRow(
                label = "Peak Logit Margin",
                value = String.format(Locale.US, "%+.2f", output.peakLogitMargin)
            )
            SignalDivider()
            SignalKeyValueRow(
                label = "Segments / Tensor",
                value = "${output.segmentOutputs.size}x ${summary.tensorShapeDescription}"
            )
            SignalDivider()
            SignalKeyValueRow(label = "Inference Latency", value = "${output.inferenceLatencyMs} ms")
            SignalDivider()
            SignalKeyValueRow(
                label = "Temporary Buffers",
                value = if (summary.temporaryBuffersReleased) "Zeroed & Released" else "Active"
            )
        }

        Spacer(modifier = Modifier.height(tokens.spacing.sm))
        SignalGhostButton(
            text = "Analyze Another Clip",
            onClick = onChooseAnother,
            leadingIcon = Icons.Rounded.AudioFile,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ModelAssetRequiredResultCard(
    summary: PreprocessedAudioSummary,
    metadata: InferenceModelMetadata,
    explanation: String,
    onChooseAnother: () -> Unit
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors
    var showTechnicalDetails by rememberSaveable { mutableStateOf(false) }

    SignalCard {
        SignalSectionHeader(
            title = "Inference Engine Ready · Model Asset Required",
            supportingText = "Your audio passed preprocessing and tensor checks, but the pretrained AASIST ONNX file is not bundled in this build yet."
        )
        Spacer(modifier = Modifier.height(tokens.spacing.sm))
        SignalStatusIndicator(
            label = "No Fake Score Shown · Awaiting aasist.onnx",
            tone = SignalStatusTone.WARNING,
            icon = Icons.Rounded.WarningAmber
        )
        Spacer(modifier = Modifier.height(tokens.spacing.md))
        ThreatMeter(tier = RiskAssessmentTier.UNVERIFIED)
        Spacer(modifier = Modifier.height(tokens.spacing.sm))
        Text(
            text = explanation,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )

        Spacer(modifier = Modifier.height(tokens.spacing.md))
        SignalGhostButton(
            text = if (showTechnicalDetails) "Hide Technical Pipeline Details" else "Show Technical Pipeline Details",
            onClick = { showTechnicalDetails = !showTechnicalDetails },
            leadingIcon = if (showTechnicalDetails) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            modifier = Modifier.fillMaxWidth()
        )

        if (showTechnicalDetails) {
            Spacer(modifier = Modifier.height(tokens.spacing.sm))
            SignalDivider()
            SignalKeyValueRow(label = "Selected Model", value = metadata.modelName)
            SignalDivider()
            SignalKeyValueRow(label = "Expected Asset", value = metadata.assetPath)
            SignalDivider()
            SignalKeyValueRow(label = "Runtime", value = metadata.runtimeName)
            SignalDivider()
            SignalKeyValueRow(
                label = "Prepared Tensors",
                value = "${summary.segmentCount}x ${summary.tensorShapeDescription}"
            )
            SignalDivider()
            SignalKeyValueRow(
                label = "Resampling",
                value = "${summary.sourceSampleRateHz} Hz -> ${summary.targetSampleRateHz} Hz"
            )
            SignalDivider()
            SignalKeyValueRow(
                label = "Temporary Buffers",
                value = if (summary.temporaryBuffersReleased) "Zeroed & Released" else "Active"
            )
        }

        Spacer(modifier = Modifier.height(tokens.spacing.md))
        SignalSecondaryButton(
            text = "Choose Another Audio",
            onClick = onChooseAnother,
            leadingIcon = Icons.Rounded.Shield,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun VoiceLabStepIndicator(
    currentStep: VoiceLabStep,
    modifier: Modifier = Modifier
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)
    ) {
        SignalStepProgressBar(
            currentStep = currentStep.stepNumber,
            totalSteps = VoiceLabStep.entries.size
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            VoiceLabStep.entries.forEach { step ->
                val isCurrent = step == currentStep
                val isCompleted = step.stepNumber < currentStep.stepNumber
                Text(
                    text = "${step.stepNumber}. ${step.label}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                    color = when {
                        isCurrent -> colors.textPrimary
                        isCompleted -> colors.purpleOnContainer
                        else -> colors.textMuted
                    }
                )
            }
        }
    }
}

@Composable
private fun SelectedAudioPreviewCard(
    audio: ImportedAudioFile,
    playback: AudioPlaybackState,
    stage: VoiceLabStage,
    isBusy: Boolean,
    onTogglePlayback: () -> Unit,
    onSeekPlayback: (Long) -> Unit,
    onAnalyzeVoiceClicked: () -> Unit,
    onClearSelection: () -> Unit
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors

    val pulseMode = when {
        stage is VoiceLabStage.Preprocessing || stage is VoiceLabStage.RunningInference ->
            VoicePulseMode.ANALYZING
        playback.isPlaying ->
            VoicePulseMode.LISTENING
        else ->
            VoicePulseMode.STANDBY
    }

    val effectiveDurationMs = playback.durationMs.takeIf { it > 0L } ?: audio.durationMs ?: 0L
    val clampedPositionMs = playback.positionMs.coerceIn(0L, effectiveDurationMs.coerceAtLeast(1L))

    SignalCard {
        SignalSectionHeader(
            title = "Selected Audio Preview",
            supportingText = "Review the clip details and listen before running Signal Scan."
        )
        Spacer(modifier = Modifier.height(tokens.spacing.sm))

        SignalDivider()
        SignalKeyValueRow(label = "Filename", value = audio.displayName)
        SignalDivider()
        SignalKeyValueRow(
            label = "Format",
            value = audio.format.displayLabel,
            valueColor = colors.purpleOnContainer
        )
        SignalDivider()
        SignalKeyValueRow(label = "Duration", value = formatDurationMs(audio.durationMs))
        SignalDivider()
        SignalKeyValueRow(label = "File Size", value = formatFileSizeBytes(audio.sizeBytes))

        if (audio.hasMissingMetadata) {
            Spacer(modifier = Modifier.height(tokens.spacing.sm))
            SignalStatusIndicator(
                label = "Partial file metadata · Stream verified directly",
                tone = SignalStatusTone.NEUTRAL,
                icon = Icons.Rounded.Info
            )
        }

        Spacer(modifier = Modifier.height(tokens.spacing.md))
        VoicePulse(mode = pulseMode)
        Spacer(modifier = Modifier.height(tokens.spacing.sm))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm)
        ) {
            SignalSecondaryButton(
                text = if (playback.isPlaying) "Pause" else "Play",
                onClick = onTogglePlayback,
                enabled = !isBusy && playback.isReady,
                leadingIcon = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow
            )

            Column(modifier = Modifier.weight(1f)) {
                Slider(
                    value = if (effectiveDurationMs > 0L) {
                        (clampedPositionMs.toFloat() / effectiveDurationMs.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    },
                    onValueChange = { fraction ->
                        if (effectiveDurationMs > 0L) {
                            onSeekPlayback((fraction * effectiveDurationMs).toLong())
                        }
                    },
                    enabled = !isBusy && playback.isReady && effectiveDurationMs > 0L,
                    colors = SliderDefaults.colors(
                        thumbColor = colors.purple,
                        activeTrackColor = colors.purple,
                        inactiveTrackColor = colors.surfaceContainer
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatDurationMs(clampedPositionMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
                    Text(
                        text = formatDurationMs(effectiveDurationMs.takeIf { it > 0L }),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
                }
            }
        }

        if (playback.errorMessage != null) {
            Spacer(modifier = Modifier.height(tokens.spacing.xs))
            Text(
                text = playback.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = colors.crimsonOnContainer
            )
        }

        Spacer(modifier = Modifier.height(tokens.spacing.md))
        SignalDivider()
        Spacer(modifier = Modifier.height(tokens.spacing.md))

        val primaryLabel = when (stage) {
            is VoiceLabStage.Preprocessing -> "${stage.stage.userLabel}..."
            is VoiceLabStage.RunningInference -> "Scanning Audio..."
            else -> "Analyze Voice"
        }

        SignalPrimaryButton(
            text = primaryLabel,
            onClick = onAnalyzeVoiceClicked,
            enabled = !isBusy,
            isLoading = stage is VoiceLabStage.Preprocessing || stage is VoiceLabStage.RunningInference,
            leadingIcon = Icons.Rounded.GraphicEq,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(tokens.spacing.sm))
        SignalGhostButton(
            text = "Clear Selection",
            onClick = onClearSelection,
            enabled = !isBusy,
            leadingIcon = Icons.Rounded.Close,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun formatDurationMs(durationMs: Long?): String {
    if (durationMs == null || durationMs < 0L) return "Unavailable"
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}

private fun formatFileSizeBytes(bytes: Long?): String {
    if (bytes == null || bytes < 0L) return "Unavailable"
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes.toDouble() / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.2f MB", mb)
}
