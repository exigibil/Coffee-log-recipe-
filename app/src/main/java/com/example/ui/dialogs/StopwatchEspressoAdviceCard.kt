package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.espresso.GrindDirection
import com.example.data.espresso.GrindSuggestion
import com.example.data.espresso.GrindTimeLearner
import com.example.ui.EspressoAdviceTip
import com.example.ui.EspressoDialInEvaluation
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.ui.theme.CoffeeWarning
import kotlin.math.abs

@Composable
internal fun StopwatchEspressoAdviceCard(
    evaluation: EspressoDialInEvaluation,
    onApplySuggestedGrind: (Double) -> Unit = {}
) {
    val isValidTarget = evaluation.validationWarning == null
    val suggestion = if (isValidTarget) evaluation.grindSuggestion else null
    val isMet = isValidTarget && (evaluation.isOnTarget || suggestion?.targetMet == true)
    val accent = if (isMet) CoffeeSuccess else CoffeePrimary

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_espresso_kpi_advice"),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurfaceVariant),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp)) {
            val rawVerdict = evaluation.verdictLine.ifBlank { evaluation.verdictTitle }
            AdvicePrimaryGrindRow(
                primaryLine = evaluation.primaryGrindLine.ifBlank { evaluation.verdictTitle },
                verdictLine = rawVerdict,
                suggestion = suggestion,
                isTargetMet = isMet,
                onApplySuggestedGrind = onApplySuggestedGrind
            )

            if (!isMet) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = rawVerdict,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CoffeeText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("text_kpi_verdict")
                )
            }

            if (evaluation.metricsTokens.isNotEmpty() || suggestion != null) {
                Spacer(modifier = Modifier.height(4.dp))
                AdviceMetricAndClickChipsRow(
                    tokens = evaluation.metricsTokens,
                    suggestion = suggestion
                )
            }

            if (evaluation.structuredTips.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                AdviceTipsSection(tips = evaluation.structuredTips)
            }

            StopwatchAdviceExtraSections(evaluation = evaluation)

            AdviceLearnedFooter(
                learnedFooterLine = evaluation.learnedFooterLine,
                noLearningHint = evaluation.noLearningHint,
                basisText = evaluation.basisText,
                coffeeInfoHint = evaluation.coffeeInfoHint
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdvicePrimaryGrindRow(
    primaryLine: String,
    verdictLine: String,
    suggestion: GrindSuggestion?,
    isTargetMet: Boolean,
    onApplySuggestedGrind: (Double) -> Unit
) {
    val badgeText = when {
        isTargetMet -> "TARGET MET"
        suggestion == null -> "DIAL-IN"
        suggestion.direction == GrindDirection.FINER -> "GRIND FINER"
        suggestion.direction == GrindDirection.COARSER -> "GRIND COARSER"
        else -> "KEEP GRIND"
    }
    val badgeColor = if (isTargetMet) CoffeeSuccess else CoffeePrimary
    val targetMetSecondsText = if (isTargetMet) {
        verdictLine
            .removePrefix("Target met:")
            .removePrefix("Target met")
            .trim()
            .ifBlank { verdictLine }
    } else ""
    val displayPrimaryLine = if (isTargetMet) {
        primaryLine
            .removePrefix("Target met ✓")
            .removePrefix("Target met")
            .trim()
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    } else {
        primaryLine
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("grind_suggestion_primary"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            FlowRow(
                verticalArrangement = Arrangement.spacedBy(3.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .background(badgeColor.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag(if (isTargetMet) "badge_kpi_target_met" else "badge_kpi_direction")
                ) {
                    if (isTargetMet) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Target met",
                            tint = badgeColor,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                    Text(
                        text = badgeText,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                        letterSpacing = 0.4.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                if (isTargetMet && targetMetSecondsText.isNotBlank()) {
                    Text(
                        text = targetMetSecondsText,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeText,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .testTag("text_kpi_verdict")
                    )
                }
                if (suggestion != null && suggestion.clickStep > 0.0) {
                    Text(
                        text = "1 click = ${GrindTimeLearner.formatCompactDecimal(suggestion.clickStep, 3)}",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CoffeeTextSecondary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .testTag("text_kpi_click_definition")
                    )
                }
            }

            if (displayPrimaryLine.isNotBlank()) {
                Text(
                    text = displayPrimaryLine,
                    fontSize = if (isTargetMet) 12.5.sp else 14.sp,
                    lineHeight = if (isTargetMet) 16.sp else 18.sp,
                    fontWeight = if (isTargetMet) FontWeight.SemiBold else FontWeight.Bold,
                    color = CoffeeText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("text_kpi_grind_suggestion")
                )
            }

            suggestion?.wheelDisplayText?.let { wheelText ->
                Text(
                    text = wheelText,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = CoffeePrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("text_kpi_wheel_reading")
                )
            }
        }

        if (suggestion != null && !suggestion.targetMet && abs(suggestion.deltaGrind) >= 1e-6) {
            Spacer(modifier = Modifier.width(8.dp))
            val grindLabel = GrindTimeLearner.formatCompactDecimal(suggestion.suggestedGrind, 3)
            Button(
                onClick = { onApplySuggestedGrind(suggestion.suggestedGrind) },
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_apply_grind_suggestion")
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Apply suggested grind $grindLabel",
                    tint = CoffeeOnPrimary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Apply $grindLabel",
                    color = CoffeeOnPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdviceMetricAndClickChipsRow(
    tokens: List<String>,
    suggestion: GrindSuggestion?
) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("row_kpi_metrics"),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (suggestion != null && suggestion.stepTimeImpactSec > 0.0) {
            val stepText = GrindTimeLearner.formatCompactDecimal(suggestion.clickStep, 3)
            val secPerClickText = GrindTimeLearner.formatCompactDecimal(suggestion.stepTimeImpactSec, 1)
            val secPerHalfText = GrindTimeLearner.formatCompactDecimal(suggestion.halfStepTimeImpactSec, 1)
            if (!suggestion.targetMet && abs(suggestion.deltaGrind) >= 1e-6) {
                val deltaText = "${if (suggestion.deltaGrind < 0) "\u2212" else "+"}${
                    GrindTimeLearner.formatCompactDecimal(abs(suggestion.deltaGrind), 3)
                }"
                val expectedDeltaText = GrindTimeLearner.formatExpectedTimeChange(suggestion.expectedTimeChangeSec)
                AdviceChip(
                    label = "MOVE ($deltaText)",
                    value = expectedDeltaText,
                    valueColor = CoffeePrimary,
                    tag = "chip_kpi_move_impact"
                )
            }
            AdviceChip(
                label = "TIME / CLICK (±$stepText)",
                value = "1 click ≈ ${secPerClickText}s · ½ click ≈ ${secPerHalfText}s",
                valueColor = CoffeeText,
                tag = "text_kpi_click_seconds_impact"
            )
        }

        tokens.forEach { token ->
            val (label, value) = parseMetricTokenToChip(token)
            AdviceChip(
                label = label,
                value = value,
                valueColor = CoffeeTextSecondary
            )
        }
    }
}

private fun parseMetricTokenToChip(raw: String): Pair<String, String> {
    val clean = raw.replace('\u00A0', ' ').trim()
    return when {
        clean.startsWith("1:") -> "RATIO" to clean
        clean.startsWith("pre ", ignoreCase = true) -> "PRE" to clean.removePrefix("pre ").trim()
        clean.endsWith("ml/s", ignoreCase = true) -> "FLOW" to clean
        clean.endsWith("ml", ignoreCase = true) -> "YIELD" to clean
        else -> "SHOT" to clean
    }
}

@Composable
private fun AdviceChip(
    label: String,
    value: String,
    valueColor: Color,
    tag: String? = null
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .background(CoffeeSurface.copy(alpha = 0.78f), RoundedCornerShape(6.dp))
            .border(0.75.dp, CoffeeBorder.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp)
            .semantics(mergeDescendants = true) {}
            .let { if (tag != null) it.testTag(tag) else it }
    ) {
        Text(
            text = label,
            fontSize = 7.sp,
            lineHeight = 9.sp,
            fontWeight = FontWeight.Bold,
            color = CoffeeTextMuted,
            letterSpacing = 0.3.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = value,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun AdviceTipsSection(tips: List<EspressoAdviceTip>) {
    var expanded by remember(tips) { mutableStateOf(false) }
    val visibleTips = if (expanded) tips else tips.take(2)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoffeeSurface.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .border(0.75.dp, CoffeeBorder.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        visibleTips.forEachIndexed { idx, tip ->
            Text(
                text = "• ${tip.text}",
                fontSize = 11.sp,
                color = if (tip.isDimmed) CoffeeTextMuted.copy(alpha = 0.65f) else CoffeeTextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(vertical = 1.dp)
                    .testTag("text_kpi_tip_$idx")
            )
        }
        if (tips.size > 2) {
            Text(
                text = if (expanded) "Less tips" else "More tips (${tips.size - 2})",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeePrimary,
                modifier = Modifier
                    .clickable { expanded = !expanded }
                    .padding(top = 3.dp)
                    .testTag("btn_toggle_more_tips")
            )
        }
    }
}

@Composable
private fun AdviceLearnedFooter(
    learnedFooterLine: String?,
    noLearningHint: String?,
    basisText: String?,
    coffeeInfoHint: String?
) {
    if (basisText != null) {
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = basisText,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = CoffeeTextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("text_kpi_comparison_basis")
        )
    }
    if (coffeeInfoHint != null) {
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = coffeeInfoHint,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Medium,
            color = CoffeeWarning,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("text_kpi_coffee_info_hint")
        )
    }
    if (learnedFooterLine != null) {
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = learnedFooterLine,
            fontSize = 9.5.sp,
            color = CoffeeTextMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("text_kpi_grind_confidence")
        )
    } else if (noLearningHint != null) {
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = noLearningHint,
            fontSize = 9.5.sp,
            color = CoffeeTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("text_kpi_no_learning_hint")
        )
    }
}
