package com.voicetrust.ai.ui.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.voicetrust.ai.components.SignalAlertDialog
import com.voicetrust.ai.components.SignalCard
import com.voicetrust.ai.components.SignalDivider
import com.voicetrust.ai.components.SignalEmptyState
import com.voicetrust.ai.components.SignalErrorState
import com.voicetrust.ai.components.SignalGhostButton
import com.voicetrust.ai.components.SignalLoadingState
import com.voicetrust.ai.components.SignalRiskLabel
import com.voicetrust.ai.components.SignalSecondaryButton
import com.voicetrust.ai.components.SignalTextField
import com.voicetrust.ai.domain.model.AnalysisOutcomeStatus
import com.voicetrust.ai.domain.model.RiskAssessmentTier
import com.voicetrust.ai.domain.model.VoiceAnalysisRecord
import com.voicetrust.ai.theme.VoiceTrustThemeTokens
import com.voicetrust.ai.utils.AppResult
import java.text.DateFormat
import java.util.Date

enum class HistoryFilterOption(val label: String) {
    ALL("All"),
    LOW_RISK("Low Risk"),
    SUSPICIOUS("Suspicious"),
    HIGH_RISK("High Risk"),
    INCONCLUSIVE_OR_FAILED("Inconclusive / Failed")
}

object HistoryRecordFilter {
    fun apply(
        records: List<VoiceAnalysisRecord>,
        filter: HistoryFilterOption,
        query: String
    ): List<VoiceAnalysisRecord> {
        val normalizedQuery = query.trim().lowercase()
        return records.filter { record ->
            val matchesFilter = when (filter) {
                HistoryFilterOption.ALL -> true
                HistoryFilterOption.LOW_RISK ->
                    record.analysisStatus == AnalysisOutcomeStatus.COMPLETED &&
                        record.riskTier == RiskAssessmentTier.LOW
                HistoryFilterOption.SUSPICIOUS ->
                    record.analysisStatus == AnalysisOutcomeStatus.COMPLETED &&
                        record.riskTier == RiskAssessmentTier.ELEVATED
                HistoryFilterOption.HIGH_RISK ->
                    record.analysisStatus == AnalysisOutcomeStatus.COMPLETED &&
                        record.riskTier == RiskAssessmentTier.HIGH
                HistoryFilterOption.INCONCLUSIVE_OR_FAILED ->
                    record.analysisStatus == AnalysisOutcomeStatus.INCONCLUSIVE ||
                        record.analysisStatus == AnalysisOutcomeStatus.FAILED ||
                        record.riskTier == RiskAssessmentTier.INCONCLUSIVE ||
                        record.riskTier == RiskAssessmentTier.UNVERIFIED
            }
            val matchesQuery = normalizedQuery.isEmpty() ||
                record.sourceLabel.lowercase().contains(normalizedQuery) ||
                record.modelVersion.lowercase().contains(normalizedQuery)
            matchesFilter && matchesQuery
        }
    }
}

/**
 * Phase 12 Analysis History & Report Management screen.
 * Clean, readable list with category filters, filename/label search, tap-to-open full report,
 * and safe confirmation dialogs for individual and bulk deletion.
 */
@Composable
fun HistoryScreen(
    historyResult: AppResult<List<VoiceAnalysisRecord>>,
    onOpenVoiceLab: () -> Unit,
    onOpenReport: (String) -> Unit,
    onDeleteRecord: (String) -> Unit,
    onClearAllHistory: () -> Unit,
    onRetryLoad: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors

    var selectedFilter by rememberSaveable { mutableStateOf(HistoryFilterOption.ALL) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var pendingDeleteRecordId by rememberSaveable { mutableStateOf<String?>(null) }
    var showClearAllDialog by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = tokens.spacing.md, vertical = tokens.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.md)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
            Text(
                text = "Verification History",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )
            Text(
                text = "Local metadata-only history of your real voice analyses. Raw audio recordings are never saved.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        }

        when (historyResult) {
            is AppResult.Loading -> {
                SignalLoadingState(
                    title = "Loading Verification History",
                    supportingText = "Reading locally saved analysis reports from Room storage."
                )
            }
            is AppResult.Error -> {
                SignalErrorState(
                    title = "History Unavailable",
                    supportingText = historyResult.message,
                    actionLabel = "Try Again",
                    onRetry = onRetryLoad
                )
            }
            is AppResult.Success -> {
                val allRecords = historyResult.data
                if (allRecords.isEmpty()) {
                    SignalEmptyState(
                        title = "No Voice Analyses Yet",
                        supportingText = "Open Voice Lab, choose an audio recording, and run Signal Scan. Completed, inconclusive, and failed checks appear here automatically.",
                        icon = Icons.Rounded.History,
                        actionLabel = "Run First Analysis",
                        onAction = onOpenVoiceLab
                    )
                } else {
                    // Search by filename or privacy-safe label
                    SignalTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = "Search History",
                        placeholder = "Filter by filename or label",
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = colors.textMuted
                            )
                        }
                    )

                    // Easy-to-reach interactive filter controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.xs)
                    ) {
                        HistoryFilterOption.entries.forEach { option ->
                            val isSelected = selectedFilter == option
                            if (isSelected) {
                                SignalSecondaryButton(
                                    text = option.label,
                                    onClick = { selectedFilter = option }
                                )
                            } else {
                                SignalGhostButton(
                                    text = option.label,
                                    onClick = { selectedFilter = option }
                                )
                            }
                        }
                    }

                    val filtered = HistoryRecordFilter.apply(allRecords, selectedFilter, searchQuery)

                    if (filtered.isEmpty()) {
                        SignalEmptyState(
                            title = "No Matching Reports",
                            supportingText = "No saved reports match your current filter or search term.",
                            icon = Icons.Rounded.Search,
                            actionLabel = "Reset Filters",
                            onAction = {
                                selectedFilter = HistoryFilterOption.ALL
                                searchQuery = ""
                            }
                        )
                    } else {
                        SignalCard {
                            filtered.forEachIndexed { index, record ->
                                if (index > 0) {
                                    SignalDivider()
                                }
                                HistoryEntryRow(
                                    record = record,
                                    onOpen = { onOpenReport(record.id) },
                                    onRequestDelete = { pendingDeleteRecordId = record.id }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(tokens.spacing.xs))
                    SignalGhostButton(
                        text = "Clear All History (${allRecords.size})",
                        onClick = { showClearAllDialog = true },
                        leadingIcon = Icons.Rounded.DeleteSweep,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (pendingDeleteRecordId != null) {
        val targetId = pendingDeleteRecordId!!
        SignalAlertDialog(
            title = "Delete Report?",
            message = "This permanently removes this analysis entry from your device history.",
            confirmText = "Delete",
            dismissText = "Cancel",
            isHighRisk = true,
            icon = Icons.Rounded.DeleteOutline,
            onConfirm = {
                pendingDeleteRecordId = null
                onDeleteRecord(targetId)
            },
            onDismiss = { pendingDeleteRecordId = null }
        )
    }

    if (showClearAllDialog) {
        SignalAlertDialog(
            title = "Clear All Analysis History?",
            message = "All locally saved voice analysis reports will be permanently deleted from this device.",
            confirmText = "Clear All",
            dismissText = "Cancel",
            isHighRisk = true,
            icon = Icons.Rounded.DeleteSweep,
            onConfirm = {
                showClearAllDialog = false
                onClearAllHistory()
            },
            onDismiss = { showClearAllDialog = false }
        )
    }
}

@Composable
private fun HistoryEntryRow(
    record: VoiceAnalysisRecord,
    onOpen: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors
    val formattedDate = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        .format(Date(record.analyzedAtEpochMs))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(vertical = tokens.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = record.sourceLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$formattedDate · ${record.analysisStatus.readableLabel} · ${record.modelVersion}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onRequestDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete ${record.sourceLabel}",
                        tint = colors.textMuted
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Open full report",
                    tint = colors.textMuted
                )
            }
        }
        SignalRiskLabel(tier = record.riskTier)
    }
}
