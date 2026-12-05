package com.voicetrust.ai.ui.safety

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.voicetrust.ai.components.InAppAlertSeverity
import com.voicetrust.ai.components.SignalAlertDialog
import com.voicetrust.ai.components.SignalCard
import com.voicetrust.ai.components.SignalDivider
import com.voicetrust.ai.components.SignalGhostButton
import com.voicetrust.ai.components.SignalInAppAlertBanner
import com.voicetrust.ai.components.SignalPrimaryButton
import com.voicetrust.ai.components.SignalRiskLabel
import com.voicetrust.ai.components.SignalSecondaryButton
import com.voicetrust.ai.components.SignalSectionHeader
import com.voicetrust.ai.components.SignalStatusIndicator
import com.voicetrust.ai.components.SignalStatusTone
import com.voicetrust.ai.components.SignalTextField
import com.voicetrust.ai.data.local.FamilySafeWordMetadata
import com.voicetrust.ai.data.local.SafetyGuidanceCatalog
import com.voicetrust.ai.data.local.ScamAwarenessScenario
import com.voicetrust.ai.domain.model.RiskAssessmentTier
import com.voicetrust.ai.theme.VoiceTrustThemeTokens
import java.text.DateFormat
import java.util.Date

/**
 * Phase 13 — Human Firewall & Family Safety screen.
 * Designed for elderly and non-technical users: plain language, generous spacing,
 * 48dp+ touch targets, expandable scam scenarios, interactive 5-step checklist,
 * and optional Android Keystore-protected Family Safe Word.
 */
@Composable
fun SafetyScreen(
    safeWordMetadata: FamilySafeWordMetadata,
    revealedSafeWord: String?,
    safeWordFeedback: String?,
    safeWordError: String?,
    onSaveSafeWord: (String) -> Unit,
    onRevealSafeWord: () -> Unit,
    onHideSafeWord: () -> Unit,
    onDisableSafeWord: () -> Unit,
    onClearSafeWordFeedback: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors

    var checkedStepIds by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var expandedScenarioId by rememberSaveable {
        mutableStateOf<String?>(SafetyGuidanceCatalog.scamScenarios.firstOrNull()?.id)
    }
    var isEditingSafeWord by rememberSaveable { mutableStateOf(false) }
    var phraseInput by remember { mutableStateOf("") }
    var showPhraseInput by remember { mutableStateOf(false) }
    var confirmDisableSafeWord by rememberSaveable { mutableStateOf(false) }

    // Ensure revealed safe word is automatically cleared from memory when leaving Safety
    DisposableEffect(Unit) {
        onDispose {
            phraseInput = ""
            onHideSafeWord()
        }
    }

    val checklist = SafetyGuidanceCatalog.emergencyChecklist
    val completedCount = checkedStepIds.size

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = tokens.spacing.md, vertical = tokens.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.lg)
    ) {
        // Header
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
            Text(
                text = "Human Firewall & Family Safety",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )
            Text(
                text = "Simple steps to spot voice-cloning scams, stay calm under pressure, and verify callers with people you trust.",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSecondary
            )
        }

        // Core Safety Disclaimer (always visible near the top)
        SignalInAppAlertBanner(
            title = "AI Is Only One Signal — Verify With People You Trust",
            message = SafetyGuidanceCatalog.CORE_SAFETY_DISCLAIMER,
            severity = InAppAlertSeverity.WARNING
        )

        // 1.4 Interactive 5-Step Emergency Action Checklist
        SignalCard {
            SignalSectionHeader(
                title = "Emergency Action Checklist",
                supportingText = "If a call or voice message feels urgent or unusual, follow these 5 calm steps ($completedCount of ${checklist.size} checked)."
            )
            Spacer(modifier = Modifier.height(tokens.spacing.md))

            Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
                checklist.forEach { step ->
                    val isChecked = checkedStepIds.contains(step.id)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .semantics {
                                contentDescription = "Step ${step.stepNumber}: ${step.title}. ${if (isChecked) "Checked" else "Not checked"}"
                            }
                            .clickable(role = Role.Checkbox) {
                                checkedStepIds = if (isChecked) {
                                    checkedStepIds - step.id
                                } else {
                                    checkedStepIds + step.id
                                }
                            },
                        shape = RoundedCornerShape(tokens.radius.md),
                        color = if (isChecked) colors.safeContainer else colors.surfaceElevated,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isChecked) colors.safe.copy(alpha = 0.5f) else colors.hairlineBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(tokens.spacing.md),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm)
                        ) {
                            Icon(
                                imageVector = if (isChecked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (isChecked) colors.safe else colors.textMuted,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(22.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${step.stepNumber}. ${step.title}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = step.guidance,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            if (completedCount > 0) {
                Spacer(modifier = Modifier.height(tokens.spacing.md))
                SignalGhostButton(
                    text = if (completedCount == checklist.size) {
                        "All 5 Steps Reviewed · Reset Checklist"
                    } else {
                        "Reset Checklist"
                    },
                    onClick = { checkedStepIds = emptyList() },
                    leadingIcon = Icons.Rounded.RestartAlt,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // 1.3 Optional Family Safe-Word Verification
        SignalCard {
            SignalSectionHeader(
                title = "Family Safe Word (Optional)",
                supportingText = "A private word or short phrase agreed with close family to check unexpected urgent calls."
            )
            Spacer(modifier = Modifier.height(tokens.spacing.sm))

            if (safeWordMetadata.isEnabled) {
                SignalStatusIndicator(
                    label = "Safe Word Saved · Masked by Default",
                    tone = SignalStatusTone.SAFE,
                    icon = Icons.Rounded.Key
                )
            } else {
                SignalStatusIndicator(
                    label = "Optional · Not Set Yet",
                    tone = SignalStatusTone.NEUTRAL,
                    icon = Icons.Rounded.Key
                )
            }

            Spacer(modifier = Modifier.height(tokens.spacing.sm))
            Text(
                text = SafetyGuidanceCatalog.SAFE_WORD_SETUP_INSTRUCTIONS,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )

            if (safeWordFeedback != null) {
                Spacer(modifier = Modifier.height(tokens.spacing.sm))
                SignalInAppAlertBanner(
                    title = "Safe Word Updated",
                    message = safeWordFeedback,
                    severity = InAppAlertSeverity.SAFE,
                    onDismiss = onClearSafeWordFeedback
                )
            }

            if (safeWordError != null) {
                Spacer(modifier = Modifier.height(tokens.spacing.sm))
                SignalInAppAlertBanner(
                    title = "Could Not Update Safe Word",
                    message = safeWordError,
                    severity = InAppAlertSeverity.HIGH_RISK,
                    onDismiss = onClearSafeWordFeedback
                )
            }

            if (safeWordMetadata.isEnabled && !isEditingSafeWord) {
                Spacer(modifier = Modifier.height(tokens.spacing.md))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(tokens.radius.md),
                    color = colors.surfaceElevated,
                    border = BorderStroke(1.dp, colors.hairlineBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(tokens.spacing.md),
                        verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)
                    ) {
                        Text(
                            text = if (revealedSafeWord != null) "REVEALED SAFE WORD" else "STORED SAFE WORD (MASKED)",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted
                        )
                        Text(
                            text = revealedSafeWord ?: safeWordMetadata.maskedPreview,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        val updatedLabel = safeWordMetadata.updatedAtEpochMs?.let { epoch ->
                            "Updated ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(epoch))}"
                        } ?: "Stored on this device"
                        Text(
                            text = "${safeWordMetadata.protectionSummary} · $updatedLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(tokens.spacing.md))
                Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
                    if (revealedSafeWord == null) {
                        SignalSecondaryButton(
                            text = "Reveal Safe Word",
                            onClick = onRevealSafeWord,
                            leadingIcon = Icons.Rounded.Visibility,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        SignalSecondaryButton(
                            text = "Hide Safe Word",
                            onClick = onHideSafeWord,
                            leadingIcon = Icons.Rounded.VisibilityOff,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm)
                    ) {
                        SignalGhostButton(
                            text = "Change Phrase",
                            onClick = {
                                onHideSafeWord()
                                phraseInput = ""
                                isEditingSafeWord = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                        SignalGhostButton(
                            text = "Disable",
                            onClick = { confirmDisableSafeWord = true },
                            leadingIcon = Icons.Rounded.DeleteOutline,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else if (!isEditingSafeWord) {
                Spacer(modifier = Modifier.height(tokens.spacing.md))
                SignalPrimaryButton(
                    text = "Set Up Family Safe Word",
                    onClick = {
                        phraseInput = ""
                        isEditingSafeWord = true
                    },
                    leadingIcon = Icons.Rounded.Key,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Spacer(modifier = Modifier.height(tokens.spacing.md))
                SignalTextField(
                    value = phraseInput,
                    onValueChange = { phraseInput = it },
                    label = if (safeWordMetadata.isEnabled) "New Family Safe Word" else "Family Safe Word",
                    placeholder = "Example: Blue teapot Sunday",
                    supportingText = "3 to 64 characters. Encrypted locally with Android Keystore (AES-256-GCM) and never shown in notifications.",
                    visualTransformation = if (showPhraseInput) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        Icon(
                            imageVector = if (showPhraseInput) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (showPhraseInput) "Mask phrase" else "Show phrase while typing",
                            tint = colors.textMuted,
                            modifier = Modifier
                                .size(24.dp)
                                .clickable { showPhraseInput = !showPhraseInput }
                        )
                    }
                )
                Spacer(modifier = Modifier.height(tokens.spacing.sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm)
                ) {
                    SignalGhostButton(
                        text = "Cancel",
                        onClick = {
                            phraseInput = ""
                            showPhraseInput = false
                            isEditingSafeWord = false
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SignalPrimaryButton(
                        text = "Save Phrase",
                        onClick = {
                            val candidate = phraseInput
                            onSaveSafeWord(candidate)
                            if (candidate.trim().length >= 3) {
                                phraseInput = ""
                                showPhraseInput = false
                                isEditingSafeWord = false
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(tokens.spacing.md))
            SignalDivider()
            Spacer(modifier = Modifier.height(tokens.spacing.sm))
            Text(
                text = SafetyGuidanceCatalog.SAFE_WORD_SECURITY_CLARIFICATION,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted
            )
        }

        // 1.2 Practical Scam Awareness — All 6 Required Scenarios
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
            Text(
                text = "Common Voice-Cloning & Phone Scams",
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary
            )
            Text(
                text = "Tap any scenario to read warning signs, safe steps to take, and what never to do.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
            SafetyGuidanceCatalog.scamScenarios.forEach { scenario ->
                val isExpanded = expandedScenarioId == scenario.id
                ScamScenarioCard(
                    scenario = scenario,
                    icon = scenarioIconFor(scenario.id),
                    isExpanded = isExpanded,
                    onToggle = {
                        expandedScenarioId = if (isExpanded) null else scenario.id
                    }
                )
            }
        }

        // Risk Classification Guide (Preserved from DARK SIGNAL)
        SignalCard {
            SignalSectionHeader(
                title = "Risk Classification Guide",
                supportingText = "VoiceTrust AI pairs distinct icons with plain-language labels so results never rely on color alone."
            )
            Spacer(modifier = Modifier.height(tokens.spacing.md))
            Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
                SignalRiskLabel(tier = RiskAssessmentTier.LOW)
                SignalRiskLabel(tier = RiskAssessmentTier.ELEVATED)
                SignalRiskLabel(tier = RiskAssessmentTier.HIGH)
                SignalRiskLabel(tier = RiskAssessmentTier.INCONCLUSIVE)
                SignalRiskLabel(tier = RiskAssessmentTier.UNVERIFIED)
            }
        }
    }

    if (confirmDisableSafeWord) {
        SignalAlertDialog(
            title = "Disable & Erase Family Safe Word?",
            message = "This permanently deletes the encrypted Family Safe Word and removes its Android Keystore encryption key from this device.",
            confirmText = "Erase Safe Word",
            dismissText = "Keep It",
            onConfirm = {
                confirmDisableSafeWord = false
                onHideSafeWord()
                onDisableSafeWord()
            },
            onDismiss = { confirmDisableSafeWord = false },
            icon = Icons.Rounded.DeleteOutline
        )
    }
}

@Composable
private fun ScamScenarioCard(
    scenario: ScamAwarenessScenario,
    icon: ImageVector,
    isExpanded: Boolean,
    onToggle: () -> Unit
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors

    SignalCard(
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clickable(onClick = onToggle),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(tokens.spacing.sm)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.purpleOnContainer,
                modifier = Modifier.size(24.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = scenario.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Text(
                    text = scenario.shortExplanation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
            Icon(
                imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (isExpanded) "Collapse scenario" else "Expand scenario",
                tint = colors.textMuted,
                modifier = Modifier.size(24.dp)
            )
        }

        if (isExpanded) {
            Spacer(modifier = Modifier.height(tokens.spacing.md))
            SignalDivider()
            Spacer(modifier = Modifier.height(tokens.spacing.md))

            ScenarioBulletSection(
                heading = "Warning Signs",
                bullets = scenario.warningSigns,
                accentTone = SignalStatusTone.WARNING
            )
            Spacer(modifier = Modifier.height(tokens.spacing.md))
            ScenarioBulletSection(
                heading = "What To Do",
                bullets = scenario.whatToDo,
                accentTone = SignalStatusTone.SAFE
            )
            Spacer(modifier = Modifier.height(tokens.spacing.md))
            ScenarioBulletSection(
                heading = "What Never To Do",
                bullets = scenario.whatNeverToDo,
                accentTone = SignalStatusTone.CRITICAL
            )
        }
    }
}

@Composable
private fun ScenarioBulletSection(
    heading: String,
    bullets: List<String>,
    accentTone: SignalStatusTone
) {
    val tokens = VoiceTrustThemeTokens.tokens
    val colors = VoiceTrustThemeTokens.colors
    val headingColor = when (accentTone) {
        SignalStatusTone.SAFE -> colors.safe
        SignalStatusTone.WARNING -> colors.warning
        SignalStatusTone.CRITICAL -> colors.crimsonOnContainer
        SignalStatusTone.NEUTRAL -> colors.textPrimary
    }

    Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
        Text(
            text = heading.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = headingColor
        )
        bullets.forEach { bullet ->
            Text(
                text = "•  $bullet",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        }
    }
}

private fun scenarioIconFor(id: String): ImageVector = when (id) {
    "urgent_money_requests" -> Icons.Rounded.Payments
    "family_emergency_scams" -> Icons.Rounded.FamilyRestroom
    "otp_banking_requests" -> Icons.Rounded.AccountBalance
    "secret_transactions" -> Icons.Rounded.GppMaybe
    "suspicious_voice_notes" -> Icons.Rounded.GraphicEq
    "unknown_apps_and_links" -> Icons.Rounded.LinkOff
    else -> Icons.Rounded.Security
}
