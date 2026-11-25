package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.espresso.GrindSuggestion
import com.example.data.espresso.GrindTimeLearner
import com.example.ui.EspressoDialInEvaluation
import com.example.ui.theme.CoffeeBorder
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
    val accent = if (evaluation.isOnTarget) CoffeeSuccess else CoffeeWarning
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_espresso_kpi_advice"),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.10f)),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = evaluation.verdictTitle,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = evaluation.summaryLine,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeText
            )
            Spacer(modifier = Modifier.height(6.dp))
            evaluation.suggestions.forEach { tip ->
                Text(
                    text = "• $tip",
                    fontSize = 11.sp,
                    color = CoffeeTextSecondary,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(vertical = 1.dp)
                )
            }

            if (evaluation.grindSuggestion != null) {
                LearnedGrindSuggestionBlock(
                    suggestion = evaluation.grindSuggestion,
                    onApplySuggestedGrind = onApplySuggestedGrind
                )
            } else if (evaluation.noLearningHint != null) {
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = CoffeeBorder.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = evaluation.noLearningHint,
                    fontSize = 11.sp,
                    color = CoffeeTextSecondary,
                    lineHeight = 15.sp,
                    modifier = Modifier.testTag("text_kpi_no_learning_hint")
                )
            }
        }
    }
}

@Composable
private fun LearnedGrindSuggestionBlock(
    suggestion: GrindSuggestion,
    onApplySuggestedGrind: (Double) -> Unit
) {
    Spacer(modifier = Modifier.height(8.dp))
    HorizontalDivider(color = CoffeeBorder.copy(alpha = 0.5f))
    Spacer(modifier = Modifier.height(8.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = suggestion.summaryText,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (suggestion.targetMet) CoffeeSuccess else CoffeePrimary,
                lineHeight = 16.sp,
                modifier = Modifier.testTag("text_kpi_grind_suggestion")
            )
            if (suggestion.targetMet) {
                Text(
                    text = suggestion.slopeDisplayText,
                    fontSize = 10.5.sp,
                    color = CoffeeTextSecondary
                )
            } else if (abs(suggestion.expectedTimeChangeSec) >= 0.05) {
                Text(
                    text = "Expected time change: ${GrindTimeLearner.formatExpectedTimeChange(suggestion.expectedTimeChangeSec)}",
                    fontSize = 10.5.sp,
                    color = CoffeeTextSecondary
                )
            }
        }

        if (!suggestion.targetMet && abs(suggestion.deltaGrind) >= 1e-6) {
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = { onApplySuggestedGrind(suggestion.suggestedGrind) },
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_apply_grind_suggestion")
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Apply suggested grind",
                    tint = CoffeeOnPrimary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Apply",
                    color = CoffeeOnPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = "${suggestion.confidenceText} · ${suggestion.caveatText}",
        fontSize = 10.sp,
        color = CoffeeTextMuted,
        lineHeight = 14.sp,
        modifier = Modifier.testTag("text_kpi_grind_confidence")
    )
}
