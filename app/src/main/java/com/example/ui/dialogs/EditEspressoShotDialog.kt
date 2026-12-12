package com.example.ui.dialogs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.repository.CoffeeMatchingUtils
import com.example.ui.EspressoShotRecord
import com.example.ui.components.CoffeeAlertDialog
import com.example.ui.components.ProcessSelectorField
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.util.TempDisplayUnit
import com.example.util.TempUnitHelper
import java.util.Locale
import kotlin.math.roundToLong

@Composable
internal fun EditEspressoShotDialog(
    shot: EspressoShotRecord,
    allCoffees: List<CoffeeWithRecipes> = emptyList(),
    onSave: (EspressoShotRecord) -> Unit,
    onDismiss: () -> Unit
) {
    var coffeeKeyDraft by remember(shot) { mutableStateOf(shot.coffeeKey) }
    var originDraft by remember(shot) { mutableStateOf(shot.coffeeOrigin) }
    var coffeeNameDraft by remember(shot) { mutableStateOf(shot.coffeeName) }
    var varietyDraft by remember(shot) { mutableStateOf(shot.coffeeVariety) }
    var processDraft by remember(shot) { mutableStateOf(shot.coffeeProcess) }
    var showCoffeePicker by remember { mutableStateOf(false) }

    var grindDraft by remember(shot) { mutableStateOf(shot.grindSize) }
    var timeSecDraft by remember(shot) {
        mutableStateOf(String.format(Locale.US, "%.1f", shot.totalMs.coerceAtLeast(0L) / 1000.0))
    }
    var targetTimeDraft by remember(shot) { mutableStateOf(shot.targetTimeSec) }
    var doseDraft by remember(shot) { mutableStateOf(shot.doseGrams) }
    var yieldDraft by remember(shot) { mutableStateOf(shot.yieldGrams.ifBlank { shot.targetYieldGrams }) }
    var tempDraft by remember(shot) {
        mutableStateOf(TempUnitHelper.formatEditableValue(shot.waterTemp, TempDisplayUnit.CELSIUS))
    }
    var preInfusionDraft by remember(shot) {
        mutableStateOf(
            shot.firstDripMs?.let { String.format(Locale.US, "%.1f", it.coerceAtLeast(0L) / 1000.0) }.orEmpty()
        )
    }
    var excludedFromLearning by remember(shot) { mutableStateOf(shot.excludedFromLearning) }

    CoffeeAlertDialog(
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
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "COFFEE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary,
                        letterSpacing = 0.6.sp
                    )
                    Text(
                        text = "Pick from my coffees",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CoffeePrimary,
                        modifier = Modifier
                            .clickable { showCoffeePicker = true }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("btn_edit_shot_pick_coffee")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompactLabeledCoffeeField(
                        value = originDraft,
                        onValueChange = { originDraft = it },
                        label = "Origin",
                        placeholder = "e.g. Ethiopia",
                        fieldTestTag = "input_edit_shot_origin",
                        modifier = Modifier.weight(1f)
                    )
                    CompactLabeledCoffeeField(
                        value = coffeeNameDraft,
                        onValueChange = { coffeeNameDraft = it },
                        label = "Coffee name",
                        placeholder = "Optional",
                        fieldTestTag = "input_edit_shot_coffee_name",
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompactLabeledCoffeeField(
                        value = varietyDraft,
                        onValueChange = { varietyDraft = it },
                        label = "Variety",
                        placeholder = "e.g. Bourbon",
                        fieldTestTag = "input_edit_shot_variety",
                        modifier = Modifier.weight(1f)
                    )
                    ProcessSelectorField(
                        value = processDraft,
                        onValueChange = { processDraft = it },
                        label = "Process",
                        placeholder = "e.g. Washed",
                        fieldTestTag = "input_edit_shot_process",
                        containerColor = CoffeeSurfaceVariant.copy(alpha = 0.5f),
                        labelFontSize = 9.5.sp,
                        minHeight = 36.dp,
                        fontSize = 11.5.sp,
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider(color = CoffeeBorder.copy(alpha = 0.5f))

                Text(
                    text = "SHOT",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeTextMuted,
                    letterSpacing = 0.6.sp
                )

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
                        label = "Yield (ml)",
                        placeholder = "36",
                        modifier = Modifier.weight(1f),
                        fieldTestTag = "input_edit_shot_yield"
                    )
                    StopwatchCompactNumberField(
                        value = tempDraft,
                        onValueChange = { tempDraft = it },
                        label = "Temp (°C)",
                        placeholder = "93",
                        modifier = Modifier.weight(1f),
                        fieldTestTag = "input_edit_shot_temp"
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
                    val trimmedTemp = tempDraft.trim()
                    val normalizedTemp = if (trimmedTemp.isBlank()) {
                        ""
                    } else {
                        TempUnitHelper.parseNumericCelsius(trimmedTemp)
                            ?.let { TempUnitHelper.formatCelsiusStorage(it) }
                            ?: trimmedTemp
                    }
                    onSave(
                        shot.copy(
                            grindSize = grindDraft.trim(),
                            totalMs = parsedTimeMs,
                            targetTimeSec = targetTimeDraft.trim(),
                            doseGrams = doseDraft.trim(),
                            yieldGrams = yieldDraft.trim(),
                            waterTemp = normalizedTemp,
                            firstDripMs = parsedPreMs,
                            excludedFromLearning = excludedFromLearning,
                            coffeeKey = coffeeKeyDraft.trim(),
                            coffeeName = coffeeNameDraft.trim(),
                            coffeeOrigin = originDraft.trim(),
                            coffeeVariety = varietyDraft.trim(),
                            coffeeProcess = processDraft.trim()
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

    if (showCoffeePicker) {
        PickCoffeeForShotDialog(
            coffees = allCoffees,
            onSelectCoffee = { coffee ->
                coffeeKeyDraft = coffee.id.trim()
                coffeeNameDraft = listOf(coffee.roaster.trim(), coffee.name.trim())
                    .filter { it.isNotBlank() }
                    .joinToString(" – ")
                    .ifBlank { coffee.name.trim() }
                originDraft = coffee.displayOrigin
                    .ifBlank { CoffeeMatchingUtils.effectiveOrigin(coffee) }
                    .trim()
                varietyDraft = coffee.variety.trim()
                processDraft = coffee.process.trim()
            },
            onClearCoffee = {
                coffeeKeyDraft = ""
                coffeeNameDraft = ""
                originDraft = ""
                varietyDraft = ""
                processDraft = ""
            },
            onDismiss = { showCoffeePicker = false }
        )
    }
}
