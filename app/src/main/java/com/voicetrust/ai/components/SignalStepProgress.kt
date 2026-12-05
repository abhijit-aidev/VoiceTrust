package com.voicetrust.ai.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.voicetrust.ai.theme.VoiceTrustThemeTokens

/**
 * Visible segmented progress indicator for multi-step flows such as onboarding.
 */
@Composable
fun SignalStepProgressBar(
    currentStep: Int,
    totalSteps: Int,
    modifier: Modifier = Modifier
) {
    val colors = VoiceTrustThemeTokens.colors
    val safeTotal = totalSteps.coerceAtLeast(1)
    val safeCurrent = currentStep.coerceIn(1, safeTotal)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Step $safeCurrent of $safeTotal" },
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        for (step in 1..safeTotal) {
            val isCompletedOrCurrent = step <= safeCurrent
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(
                        if (isCompletedOrCurrent) colors.purple else colors.surfaceContainer
                    )
            )
        }
    }
}
