package com.example.ui.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.espresso.GrindTimeLearner
import com.example.ui.EspressoShotRecord
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import java.util.Locale
import kotlin.math.roundToLong

@Composable
internal fun EditEspressoShotDialog(
    shot: EspressoShotRecord,
    onSave: (EspressoShotRecord) -> Unit,
    onDismiss: () -> Unit
) {
    var grindDraft by remember(shot) { mutableStateOf(shot.grindSize) }
    var timeSecDraft by remember(shot) {
        mutableStateOf(String.format(Locale.US, "%.1f", shot.totalMs.coerceAtLeast(0L) / 1000.0))
    }
    var targetTimeDraft by remember(shot) { mutableStateOf(shot.targetTimeSec) }
    var doseDraft by remember(shot) { mutableStateOf(shot.doseGrams) }
    var yieldDraft by remember(shot) { mutableStateOf(shot.yieldGrams.ifBlank { shot.targetYieldGrams }) }
    var preInfusionDraft by remember(shot) {
        mutableStateOf(
            shot.firstDripMs?.let { String.format(Locale.US, "%.1f", it.coerceAtLeast(0L) / 1000.0) }.orEmpty()
        )
    }
    var excludedFromLearning by remember(shot) { mutableStateOf(shot.excludedFromLearning) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        modifier = Modifier.testTag("dialog_edit_espresso_shot"),
        title = {
            Text(
                text = "Edit Shot #${shot.shotNumber}",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeText
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StopwatchCompactNumberField(
                        value = grindDraft,
                        onValueChange = { grindDraft = it },
                        label = "Grind",
                        placeholder = "4.0",
                        modifier = Modifier.weight(1f),
                        fieldTestTag = "input_edit_shot_grind"
                    )
                    StopwatchCompactNumberField(
                        value = timeSecDraft,
                        onValueChange = { timeSecDraft = it },
                        label = "Time (s)",
                        placeholder = "28.0",
                        modifier = Modifier.weight(1f),
                        fieldTestTag = "input_edit_shot_time"
                    )
                    StopwatchCompactNumberField(
                        value = targetTimeDraft,
                        onValueChange = { targetTimeDraft = it },
                        label = "Target (s)",
                        placeholder = "28",
                        modifier = Modifier.weight(1f),
                        fieldTestTag = "input_edit_shot_target_time"
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StopwatchCompactNumberField(
                        value = doseDraft,
                        onValueChange = { doseDraft = it },
                        label = "Dose (g)",
                        placeholder = "18",
                        modifier = Modifier.weight(1f),
                        fieldTestTag = "input_edit_shot_dose"
                    )
                    StopwatchCompactNumberField(
                        value = yieldDraft,
                        onValueChange = { yieldDraft = it },
                        label = "Yield (g)",
                        placeholder = "36",
                        modifier = Modifier.weight(1f),
                        fieldTestTag = "input_edit_shot_yield"
                    )
                    StopwatchCompactNumberField(
                        value = preInfusionDraft,
                        onValueChange = { preInfusionDraft = it },
                        label = "Pre (s)",
                        placeholder = "3.0",
                        modifier = Modifier.weight(1f),
                        fieldTestTag = "input_edit_shot_pre_infusion"
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Exclude from learning",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CoffeeText
                        )
                        Text(
                            text = "Keep in log without affecting grinder math",
                            fontSize = 11.sp,
                            color = CoffeeTextMuted
                        )
                    }
                    Switch(
                        checked = excludedFromLearning,
                        onCheckedChange = { excludedFromLearning = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CoffeeOnPrimary,
                            checkedTrackColor = CoffeePrimary,
                            uncheckedThumbColor = CoffeeTextSecondary,
                            uncheckedTrackColor = CoffeeSurfaceVariant,
                            uncheckedBorderColor = CoffeeBorder
                        ),
                        modifier = Modifier.testTag("switch_edit_shot_exclude")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedTimeMs = GrindTimeLearner.parseNumber(timeSecDraft)
                        ?.takeIf { it > 0.0 }
                        ?.let { (it * 1000.0).roundToLong() }
                        ?: shot.totalMs
                    val parsedPreMs = if (preInfusionDraft.isBlank()) {
                        null
                    } else {
                        GrindTimeLearner.parseNumber(preInfusionDraft)
                            ?.takeIf { it >= 0.0 }
                            ?.let { (it * 1000.0).roundToLong() }
                            ?: shot.firstDripMs
                    }
                    onSave(
                        shot.copy(
                            grindSize = grindDraft.trim(),
                            totalMs = parsedTimeMs,
                            targetTimeSec = targetTimeDraft.trim(),
                            doseGrams = doseDraft.trim(),
                            yieldGrams = yieldDraft.trim(),
                            firstDripMs = parsedPreMs,
                            excludedFromLearning = excludedFromLearning
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_edit_shot_save")
            ) {
                Text("Save", color = CoffeeOnPrimary, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_edit_shot_cancel")
            ) {
                Text("Cancel", color = CoffeeTextSecondary)
            }
        }
    )
}
