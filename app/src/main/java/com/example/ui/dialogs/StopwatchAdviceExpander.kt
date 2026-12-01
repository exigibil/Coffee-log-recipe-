package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.ui.theme.CoffeeWarning
import java.util.Locale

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

    if (suggestion != null && evaluation.validationWarning == null) {
        Spacer(modifier = Modifier.height(6.dp))
        HowCalculatedExpander(suggestion = suggestion)
    }
}

@Composable
private fun HowCalculatedExpander(suggestion: GrindSuggestion) {
    var expanded by remember(suggestion) { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = if (expanded) "Hide calculation" else "How is this calculated?",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = CoffeePrimary,
            modifier = Modifier
                .clickable { expanded = !expanded }
                .padding(vertical = 4.dp)
                .testTag("btn_toggle_calc_details")
        )
        if (expanded) {
            Spacer(modifier = Modifier.height(4.dp))
            val slopeUnitText = String.format(Locale.US, "%.2f", suggestion.secondsPerGrindUnit)
                .replace("-", "\u2212")
            val effectiveText = String.format(Locale.US, "%.1f s", suggestion.effectiveTimeSec)
            val scalingNote = if (suggestion.yieldScalingApplied) " (yield-scaled)" else ""
            val neededSign = if (suggestion.neededTimeChangeSec >= 0.0) "+" else "\u2212"
            val neededText = "$neededSign${String.format(Locale.US, "%.1f s", kotlin.math.abs(suggestion.neededTimeChangeSec))}"
            val clickWord = if (suggestion.clicks == 1) "click" else "clicks"
            val targetText = GrindTimeLearner.formatTimeRoundedWholeOrDecimal(suggestion.targetTimeSec)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CoffeeSurfaceVariant.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                    .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                    .padding(8.dp)
                    .testTag("card_kpi_calc_details")
            ) {
                Text(
                    text = "Slope: $slopeUnitText s per 1.0 (${suggestion.slopeDisplayText})",
                    fontSize = 10.5.sp,
                    color = CoffeeText,
                    lineHeight = 14.sp
                )
                Text(
                    text = "Effective time: $effectiveText$scalingNote · Target: ${targetText} s",
                    fontSize = 10.5.sp,
                    color = CoffeeTextSecondary,
                    lineHeight = 14.sp
                )
                val clickStepText = GrindTimeLearner.formatCompactDecimal(suggestion.clickStep, 3)
                Text(
                    text = "Needed change: $neededText → ${suggestion.clicks} $clickWord ($clickStepText/click)",
                    fontSize = 10.5.sp,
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
                    fontSize = 10.5.sp,
                    color = CoffeeTextMuted,
                    lineHeight = 14.sp
                )
                suggestion.wheelDisplayText?.let { wheelText ->
                    Text(
                        text = "Wheel: $wheelText",
                        fontSize = 10.5.sp,
                        color = CoffeePrimary,
                        lineHeight = 14.sp
                    )
                }
            }
        }
    }
}
