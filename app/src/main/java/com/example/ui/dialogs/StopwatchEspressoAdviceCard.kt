package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.espresso.GrindSuggestion
import com.example.data.espresso.GrindTimeLearner
import com.example.ui.EspressoAdviceTip
import com.example.ui.EspressoDialInEvaluation
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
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
    val isMet = isValidTarget && (evaluation.isOnTarget || evaluation.grindSuggestion?.targetMet == true)
    val accent = if (isMet) CoffeeSuccess else CoffeeWarning
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_espresso_kpi_advice"),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.10f)),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            AdvicePrimaryGrindRow(
                primaryLine = evaluation.primaryGrindLine.ifBlank { evaluation.verdictTitle },
                suggestion = if (isValidTarget) evaluation.grindSuggestion else null,
                isTargetMet = isMet,
                onApplySuggestedGrind = onApplySuggestedGrind
            )

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = evaluation.verdictLine.ifBlank { evaluation.verdictTitle },
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("text_kpi_verdict")
            )

            if (evaluation.metricsTokens.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                AdviceMetricsRow(tokens = evaluation.metricsTokens)
            }

            if (evaluation.structuredTips.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                AdviceTipsSection(tips = evaluation.structuredTips)
            }

            StopwatchAdviceExtraSections(evaluation = evaluation)

            AdviceLearnedFooter(
                learnedFooterLine = evaluation.learnedFooterLine,
                noLearningHint = evaluation.noLearningHint,
                basisText = evaluation.basisText,
                coffeeInfoHint = evaluation.coffeeInfoHint,
                clickStep = if (isValidTarget) evaluation.grindSuggestion?.clickStep else null
            )
        }
    }
}

@Composable
private fun AdvicePrimaryGrindRow(
    primaryLine: String,
    suggestion: GrindSuggestion?,
    isTargetMet: Boolean,
    onApplySuggestedGrind: (Double) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("grind_suggestion_primary"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = primaryLine,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = if (isTargetMet) CoffeeSuccess else CoffeePrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("text_kpi_grind_suggestion")
            )
            suggestion?.wheelDisplayText?.let { wheelText ->
                Text(
                    text = wheelText,
                    fontSize = 11.sp,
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
            val grindLabel = GrindTimeLearner.formatCompactDecimal(suggestion.suggestedGrind, 2)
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
private fun AdviceMetricsRow(tokens: List<String>) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("row_kpi_metrics"),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        tokens.forEachIndexed { idx, token ->
            if (idx > 0) {
                Text(
                    text = "·",
                    fontSize = 11.sp,
                    color = CoffeeTextMuted,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Text(
                text = token,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = CoffeeTextSecondary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun AdviceTipsSection(tips: List<EspressoAdviceTip>) {
    var expanded by remember(tips) { mutableStateOf(false) }
    val visibleTips = if (expanded) tips else tips.take(2)
    Column(modifier = Modifier.fillMaxWidth()) {
        visibleTips.forEachIndexed { idx, tip ->
            Text(
                text = "• ${tip.text}",
                fontSize = 11.sp,
                color = if (tip.isDimmed) CoffeeTextMuted.copy(alpha = 0.65f) else CoffeeTextSecondary,
                maxLines = 1,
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
                    .padding(vertical = 4.dp)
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
    coffeeInfoHint: String?,
    clickStep: Double? = null
) {
    if (basisText != null) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = basisText,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = CoffeeTextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("text_kpi_comparison_basis")
        )
    }
    if (coffeeInfoHint != null) {
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = coffeeInfoHint,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = CoffeeWarning,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("text_kpi_coffee_info_hint")
        )
    }
    if (clickStep != null && clickStep > 0.0) {
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = "1 click = ${GrindTimeLearner.formatCompactDecimal(clickStep, 3)}",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = CoffeePrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("text_kpi_click_definition")
        )
    }
    if (learnedFooterLine != null) {
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = learnedFooterLine,
            fontSize = 10.sp,
            color = CoffeeTextMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("text_kpi_grind_confidence")
        )
    } else if (noLearningHint != null) {
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = noLearningHint,
            fontSize = 10.sp,
            color = CoffeeTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("text_kpi_no_learning_hint")
        )
    }
}
