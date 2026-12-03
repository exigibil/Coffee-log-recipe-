package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.espresso.GrindSuggestion
import com.example.data.espresso.GrindTimeLearner
import com.example.ui.EspressoDialInEvaluation
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.ui.theme.CoffeeWarning
import java.util.Locale
import kotlin.math.abs

@Composable
internal fun StopwatchAdviceExtraSections(
    evaluation: EspressoDialInEvaluation
) {
    evaluation.validationWarning?.let { warning ->
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = warning,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = CoffeeWarning,
            lineHeight = 15.sp,
            modifier = Modifier.testTag("text_kpi_validation_warning")
        )
    }

    val suggestion = evaluation.grindSuggestion
    suggestion?.capNoticeText?.let { capMsg ->
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = capMsg,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = CoffeeWarning,
            lineHeight = 15.sp,
            modifier = Modifier.testTag("text_kpi_cap_notice")
        )
    }

    if (evaluation.validationWarning == null &&
        (suggestion != null || evaluation.sessionLearningLine != null || evaluation.combinedLearningLine != null)
    ) {
        Spacer(modifier = Modifier.height(4.dp))
        HowCalculatedExpander(
            suggestion = suggestion,
            sessionLine = suggestion?.sessionLearningLine ?: evaluation.sessionLearningLine,
            combinedLine = suggestion?.combinedLearningLine ?: evaluation.combinedLearningLine
        )
    }
}

@Composable
private fun HowCalculatedExpander(
    suggestion: GrindSuggestion?,
    sessionLine: String?,
    combinedLine: String?
) {
    var expanded by remember(suggestion, sessionLine, combinedLine) { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoffeeSurface.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
            .border(0.75.dp, CoffeeBorder.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "How is this calculated?",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeePrimary
            )
            if (suggestion != null) {
                Text(
                    text = if (expanded) "Hide math" else "Math details",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CoffeePrimary,
                    modifier = Modifier
                        .clickable { expanded = !expanded }
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                        .testTag("btn_toggle_calc_details")
                )
            }
        }

        sessionLine?.let { line1 ->
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = line1,
                fontSize = 9.5.sp,
                color = CoffeeText,
                lineHeight = 12.sp,
                modifier = Modifier.testTag("text_kpi_calc_session_line")
            )
        }
        combinedLine?.let { line2 ->
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = line2,
                fontSize = 9.5.sp,
                color = CoffeeTextSecondary,
                lineHeight = 12.sp,
                modifier = Modifier.testTag("text_kpi_calc_history_line")
            )
        }

        if (expanded && suggestion != null) {
            Spacer(modifier = Modifier.height(5.dp))
            val slopeUnitText = String.format(Locale.US, "%.2f", suggestion.secondsPerGrindUnit)
                .replace("-", "\u2212")
            val effectiveText = String.format(Locale.US, "%.1f s", suggestion.effectiveTimeSec)
            val scalingNote = if (suggestion.yieldScalingApplied) " (yield-scaled)" else ""
            val neededSign = if (suggestion.neededTimeChangeSec >= 0.0) "+" else "\u2212"
            val neededText = "$neededSign${String.format(Locale.US, "%.1f s", abs(suggestion.neededTimeChangeSec))}"
            val clickWord = if (abs(suggestion.clickCount - 1.0) < 1e-6 || abs(suggestion.clickCount - 0.5) < 1e-6) {
                "click"
            } else {
                "clicks"
            }
            val targetText = GrindTimeLearner.formatTimeRoundedWholeOrDecimal(suggestion.targetTimeSec)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CoffeeSurface.copy(alpha = 0.72f), RoundedCornerShape(6.dp))
                    .border(0.75.dp, CoffeeBorder.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                    .padding(7.dp)
                    .testTag("card_kpi_calc_details")
            ) {
                Text(
                    text = "Slope: $slopeUnitText s per 1.0 (${suggestion.slopeDisplayText})",
                    fontSize = 10.sp,
                    color = CoffeeText,
                    lineHeight = 14.sp
                )
                Text(
                    text = "Effective time: $effectiveText$scalingNote · Target: $targetText s",
                    fontSize = 10.sp,
                    color = CoffeeTextSecondary,
                    lineHeight = 14.sp
                )
                val clickStepText = GrindTimeLearner.formatCompactDecimal(suggestion.clickStep, 3)
                Text(
                    text = "Needed change: $neededText → ${suggestion.clicksDisplayText} $clickWord ($clickStepText/click)",
                    fontSize = 10.sp,
                    color = CoffeeTextSecondary,
                    lineHeight = 14.sp
                )
                val expectedSec = suggestion.expectedTimeSec
                Text(
                    text = if (expectedSec != null) {
                        "Expected shot time: ≈ ${String.format(Locale.US, "%.1f", expectedSec)} s"
                    } else {
                        suggestion.capNoticeText ?: "Expected time omitted while capped"
                    },
                    fontSize = 10.sp,
                    color = CoffeeTextMuted,
                    lineHeight = 14.sp
                )
                suggestion.wheelDisplayText?.let { wheelText ->
                    Text(
                        text = "Wheel: $wheelText",
                        fontSize = 10.sp,
                        color = CoffeePrimary,
                        lineHeight = 14.sp
                    )
                }
            }
        }
    }
}
