package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.repository.CoffeeMatchingUtils
import com.example.ui.BrewShotRecord
import com.example.ui.BrewStopwatchState
import com.example.ui.StopwatchBrewType
import com.example.ui.components.coffeeTextFieldColors
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import java.util.Locale

@Composable
internal fun StopwatchPourOverSection(
    state: BrewStopwatchState,
    allCoffees: List<CoffeeWithRecipes> = emptyList(),
    onSetPourCount: (Int) -> Unit,
    onUpdateStageSnapCount: (Int, Int) -> Unit,
    onUpdateStageWaitSec: (Int, Int) -> Unit,
    onOpenCustomWait: (stepNumber: Int, nextStageLabel: String, currentWaitSec: Int) -> Unit,
    onUpdateDose: (String) -> Unit,
    onUpdateBrewYieldMl: (String) -> Unit,
    onUpdateBrewGrindSize: (String) -> Unit = {},
    onUpdateStageWaterMl: (Int, String) -> Unit,
    onSelectActiveStage: (Int) -> Unit,
    onRemovePourSplit: (Int) -> Unit,
    onUpdateEspressoOrigin: (String) -> Unit = {},
    onUpdateEspressoVariety: (String) -> Unit = {},
    onUpdateEspressoProcess: (String) -> Unit = {},
    onUpdateEspressoCoffeeName: (String) -> Unit = {},
    onPickCoffeeForShot: (CoffeeEntity?) -> Unit = {},
    onRecordBrewShot: () -> Unit = {},
    onResetBrewShots: () -> Unit = {},
    onDeleteBrewShot: (Long, Int) -> Unit = { _, _ -> },
    onLoadBrewFromHistory: (BrewShotRecord) -> Unit = {}
) {
    var coffeeInfoExpanded by remember { mutableStateOf(false) }
    var showPickCoffeeDialog by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CoffeeBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            val doseVal = state.doseGrams.trim().replace(',', '.').toDoubleOrNull()
            val targetSumMl = state.targetWaterSumMl
            val brewYieldOrTarget = state.brewActualYieldMl.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
                ?: targetSumMl.toDouble()
            val ratioText = CoffeeMatchingUtils.formatBrewRatio(doseVal, brewYieldOrTarget)
                ?.let { "Ratio $it" }
                ?: "Auto-summed target"

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${state.brewType.displayName.uppercase(Locale.US)} POUR PLAN",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeePrimary,
                    letterSpacing = 0.7.sp
                )
                Text(
                    text = ratioText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CoffeeSuccess,
                    modifier = Modifier.testTag("text_pourover_kpi_ratio")
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            CompactStopwatchCoffeeInfoBlock(
                origin = state.espressoOrigin,
                variety = state.espressoVariety,
                process = state.espressoProcess,
                coffeeName = state.activeCoffeeName,
                expanded = coffeeInfoExpanded,
                onToggleExpanded = { coffeeInfoExpanded = !coffeeInfoExpanded },
                onOriginChange = onUpdateEspressoOrigin,
                onVarietyChange = onUpdateEspressoVariety,
                onProcessChange = onUpdateEspressoProcess,
                onCoffeeNameChange = onUpdateEspressoCoffeeName,
                onOpenPickCoffee = { showPickCoffeeDialog = true }
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Number of pour-overs (prepares stages 1..${state.pourCount}):",
                fontSize = 11.sp,
                color = CoffeeTextSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                (1..5).forEach { count ->
                    val chosen = state.pourCount == count
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (chosen) CoffeePrimary else CoffeeSurfaceVariant)
                            .border(
                                1.dp,
                                if (chosen) CoffeePrimary else CoffeeBorder,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { onSetPourCount(count) }
                            .testTag("btn_pour_count_$count"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$count",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (chosen) CoffeeOnPrimary else CoffeeText
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val targetWaterCard: @Composable (Modifier) -> Unit = { cardModifier ->
                Column(
                    modifier = cardModifier
                        .background(CoffeePrimary.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                        .border(1.dp, CoffeePrimary.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "TARGET WATER",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeTextMuted,
                        maxLines = 1
                    )
                    Text(
                        text = "$targetSumMl ml",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary,
                        maxLines = 1,
                        modifier = Modifier.testTag("text_target_water_sum")
                    )
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (maxWidth < 305.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            StopwatchCompactNumberField(
                                value = state.doseGrams,
                                onValueChange = onUpdateDose,
                                label = "Dose (g)",
                                placeholder = "15",
                                modifier = Modifier.weight(1f),
                                fieldTestTag = "input_stopwatch_dose"
                            )
                            StopwatchCompactNumberField(
                                value = state.brewActualYieldMl,
                                onValueChange = onUpdateBrewYieldMl,
                                label = "Yield (ml)",
                                placeholder = targetSumMl.toString(),
                                modifier = Modifier.weight(1f),
                                fieldTestTag = "input_stopwatch_brew_yield"
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            StopwatchCompactNumberField(
                                value = state.brewGrindSize,
                                onValueChange = onUpdateBrewGrindSize,
                                label = "Grind",
                                placeholder = "e.g. 24",
                                modifier = Modifier.weight(1f),
                                fieldTestTag = "input_stopwatch_brew_grind",
                                keyboardType = KeyboardType.Text
                            )
                            targetWaterCard(Modifier.weight(1.1f))
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        StopwatchCompactNumberField(
                            value = state.doseGrams,
                            onValueChange = onUpdateDose,
                            label = "Dose (g)",
                            placeholder = "15",
                            modifier = Modifier.weight(0.8f),
                            fieldTestTag = "input_stopwatch_dose"
                        )

                        StopwatchCompactNumberField(
                            value = state.brewActualYieldMl,
                            onValueChange = onUpdateBrewYieldMl,
                            label = "Yield (ml)",
                            placeholder = targetSumMl.toString(),
                            modifier = Modifier.weight(0.9f),
                            fieldTestTag = "input_stopwatch_brew_yield"
                        )

                        StopwatchCompactNumberField(
                            value = state.brewGrindSize,
                            onValueChange = onUpdateBrewGrindSize,
                            label = "Grind",
                            placeholder = "e.g. 24",
                            modifier = Modifier.weight(0.9f),
                            fieldTestTag = "input_stopwatch_brew_grind",
                            keyboardType = KeyboardType.Text
                        )

                        targetWaterCard(Modifier.weight(1.15f))
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = CoffeeBorder.copy(alpha = 0.6f))
            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "PREPARED POUR STAGES (${state.preparedPours.size})",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeTextMuted,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(4.dp))

            state.preparedPours.forEachIndexed { idx, stage ->
                val nextStage = state.preparedPours.getOrNull(idx + 1)
                val isWaitingAfterThis = state.isWaitingBetweenPours && state.waitFromPourIndex == idx
                PreparedPourStageRow(
                    stage = stage,
                    isActive = !state.isWaitingBetweenPours && idx == state.activePourIndex,
                    isWaitingAfter = isWaitingAfterThis,
                    waitRemainingMs = if (isWaitingAfterThis) state.waitRemainingMs else 0L,
                    showSnapSelector = state.brewType == StopwatchBrewType.SNAP,
                    nextStageLabel = nextStage?.label,
                    onSelectStage = { onSelectActiveStage(idx) },
                    onUpdateSnapCount = { snaps -> onUpdateStageSnapCount(stage.stepNumber, snaps) },
                    onUpdateWaitSec = { sec -> onUpdateStageWaitSec(stage.stepNumber, sec) },
                    onOpenCustomWait = {
                        nextStage?.let { next ->
                            onOpenCustomWait(stage.stepNumber, next.label, stage.waitSec)
                        }
                    },
                    onUpdateWaterMl = { ml -> onUpdateStageWaterMl(stage.stepNumber, ml) },
                    onResetStage = { onRemovePourSplit(stage.stepNumber) }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = onRecordBrewShot,
                enabled = state.elapsedMs > 0L,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .testTag("btn_stopwatch_save_brew"),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, CoffeeBorder)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Log Brew to History",
                    color = CoffeeText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            StopwatchSessionBrewLogSection(
                brews = state.brewShots,
                onResetBrewShots = onResetBrewShots,
                onDeleteBrewShot = onDeleteBrewShot,
                onSelectBrewForLoad = onLoadBrewFromHistory
            )
        }
    }

    if (showPickCoffeeDialog) {
        PickCoffeeForShotDialog(
            coffees = allCoffees,
            onSelectCoffee = { coffee -> onPickCoffeeForShot(coffee) },
            onClearCoffee = { onPickCoffeeForShot(null) },
            onDismiss = { showPickCoffeeDialog = false }
        )
    }
}

@Composable
internal fun CustomWaitSecondsOverlay(
    stepNumber: Int,
    nextStageLabel: String,
    initialWaitSec: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var customInput by remember(stepNumber, initialWaitSec) {
        mutableStateOf(initialWaitSec.takeIf { it > 0 }?.toString() ?: "")
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(0.86f)
                .clickable(enabled = false) {},
            shape = RoundedCornerShape(14.dp),
            color = CoffeeSurface,
            border = BorderStroke(1.dp, CoffeeBorder)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Wait before $nextStageLabel",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText
                )
                OutlinedTextField(
                    value = customInput,
                    onValueChange = { raw -> customInput = raw.filter { it.isDigit() }.take(3) },
                    singleLine = true,
                    label = { Text("Seconds (0–600)", fontSize = 12.sp) },
                    suffix = { Text("s", fontSize = 12.sp, color = CoffeeTextMuted) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = coffeeTextFieldColors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_custom_wait_$stepNumber")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = CoffeeTextSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val parsed = customInput.toIntOrNull()?.coerceIn(0, 600) ?: 0
                            onConfirm(parsed)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                        modifier = Modifier.testTag("btn_confirm_custom_wait_$stepNumber")
                    ) {
                        Text("Set", color = CoffeeOnPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
