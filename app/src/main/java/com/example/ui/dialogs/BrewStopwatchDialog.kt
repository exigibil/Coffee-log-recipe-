package com.example.ui.dialogs

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.entity.isBrewRecipe
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.BrewStopwatchMode
import com.example.ui.BrewStopwatchState
import com.example.ui.EspressoDialInEvaluation
import com.example.ui.PreparedPourStage
import com.example.ui.StopwatchBrewType
import com.example.ui.evaluateEspressoDialIn
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.ui.theme.CoffeeWarning
import java.util.Locale

private enum class StopwatchSaveMode(val label: String) {
    UPDATE_EXISTING("Update Recipe"),
    ADD_RECIPE_TO_COFFEE("+ Recipe on Coffee"),
    ADD_NEW_COFFEE("+ New Coffee")
}

@Composable
fun BrewStopwatchDialog(
    state: BrewStopwatchState,
    allCoffees: List<CoffeeWithRecipes>,
    onToggleRunning: () -> Unit,
    onReset: () -> Unit,
    onSelectMode: (BrewStopwatchMode) -> Unit,
    onSelectBrewType: (StopwatchBrewType) -> Unit,
    onSetPourCount: (Int) -> Unit,
    onUpdateStageWaterMl: (stepNumber: Int, waterMl: String) -> Unit,
    onSelectActiveStage: (index: Int) -> Unit,
    onAdvancePourStage: () -> Unit,
    onRemovePourSplit: (Int) -> Unit,
    onMarkFirstDrip: () -> Unit,
    onRecordEspressoShot: () -> Unit,
    onResetEspressoShots: () -> Unit = {},
    onUpdateDose: (String) -> Unit,
    onUpdateBrewYieldMl: (String) -> Unit = {},
    onUpdateTargetWater: (String) -> Unit = {},
    onUpdateNextPourGrams: (String) -> Unit = {},
    onUpdateYieldGrams: (String) -> Unit,
    onUpdateTargetTimeSec: (String) -> Unit,
    onUpdateGrindSize: (String) -> Unit,
    onUpdateActualYieldGrams: (String) -> Unit,
    onApplyToRecipe: (coffeeId: String, recipeId: String) -> Unit,
    onSaveAsNewRecipe: (coffeeId: String, grinder: String, machine: String, waterTemp: String) -> Unit,
    onSaveAsNewCoffeeWithRecipe: (
        roaster: String,
        coffeeName: String,
        originCountry: String,
        originZone: String,
        process: String,
        variety: String,
        grinder: String,
        machine: String,
        waterTemp: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f)
                .testTag("dialog_brew_stopwatch"),
            shape = RoundedCornerShape(16.dp),
            color = CoffeeBackground,
            border = BorderStroke(1.dp, CoffeeBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {
                StopwatchDialogHeader(state = state, onDismiss = onDismiss)

                Spacer(modifier = Modifier.height(10.dp))

                StopwatchModeAndTypeBar(
                    state = state,
                    onSelectMode = onSelectMode,
                    onSelectBrewType = onSelectBrewType
                )

                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(scrollState)
                ) {
                    StopwatchDigitalReadoutCard(
                        state = state,
                        onToggleRunning = onToggleRunning,
                        onAdvancePourStage = onAdvancePourStage,
                        onMarkFirstDrip = onMarkFirstDrip,
                        onReset = onReset
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    if (!state.brewType.isEspresso) {
                        StopwatchPourOverSection(
                            state = state,
                            onSetPourCount = onSetPourCount,
                            onUpdateDose = onUpdateDose,
                            onUpdateBrewYieldMl = onUpdateBrewYieldMl,
                            onUpdateStageWaterMl = onUpdateStageWaterMl,
                            onSelectActiveStage = onSelectActiveStage,
                            onRemovePourSplit = onRemovePourSplit
                        )
                    } else {
                        StopwatchEspressoSection(
                            state = state,
                            onUpdateDose = onUpdateDose,
                            onUpdateYieldGrams = onUpdateYieldGrams,
                            onUpdateTargetTimeSec = onUpdateTargetTimeSec,
                            onUpdateGrindSize = onUpdateGrindSize,
                            onUpdateActualYieldGrams = onUpdateActualYieldGrams,
                            onRecordEspressoShot = onRecordEspressoShot,
                            onResetEspressoShots = onResetEspressoShots
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    StopwatchSaveSection(
                        state = state,
                        allCoffees = allCoffees,
                        onCopyLog = {
                            val summary = buildStopwatchSummaryText(state)
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            clipboard?.setPrimaryClip(ClipData.newPlainText("Brew Stopwatch", summary))
                            Toast.makeText(context, "Brew timing copied", Toast.LENGTH_SHORT).show()
                        },
                        onApplyToRecipe = { cId, rId, sec ->
                            onApplyToRecipe(cId, rId)
                            Toast.makeText(context, "Applied ${sec}s to recipe", Toast.LENGTH_SHORT).show()
                        },
                        onSaveAsNewRecipe = { cId, grinder, machine, temp, sec ->
                            onSaveAsNewRecipe(cId, grinder, machine, temp)
                            Toast.makeText(context, "Added new ${sec}s recipe to coffee", Toast.LENGTH_SHORT).show()
                        },
                        onSaveAsNewCoffeeWithRecipe = { roaster, name, country, zone, process, variety, grinder, machine, temp, sec ->
                            onSaveAsNewCoffeeWithRecipe(roaster, name, country, zone, process, variety, grinder, machine, temp)
                            Toast.makeText(context, "Created $name with ${sec}s recipe", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun StopwatchDialogHeader(
    state: BrewStopwatchState,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CoffeePrimary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "Brew & Extraction Stopwatch",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = CoffeeText
                )
                Text(
                    text = if (!state.brewType.isEspresso)
                        "${state.brewType.displayName} · ${state.pourCount} prepared pour${if (state.pourCount > 1) "s" else ""} · Target ${state.targetWaterSumMl} ml"
                    else
                        "Espresso KPI targets, timer & dial-in guide",
                    fontSize = 11.sp,
                    color = CoffeeTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .size(48.dp)
                .testTag("btn_close_stopwatch")
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Close Stopwatch",
                tint = CoffeeTextSecondary
            )
        }
    }
}

@Composable
private fun StopwatchModeAndTypeBar(
    state: BrewStopwatchState,
    onSelectMode: (BrewStopwatchMode) -> Unit,
    onSelectBrewType: (StopwatchBrewType) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Primary Mode Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CoffeeSurfaceVariant, RoundedCornerShape(10.dp))
                .border(1.dp, CoffeeBorder, RoundedCornerShape(10.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            BrewStopwatchMode.entries.forEach { modeOption ->
                val selected = state.mode == modeOption
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) CoffeePrimary else Color.Transparent)
                        .clickable { onSelectMode(modeOption) }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .testTag(
                            if (modeOption == BrewStopwatchMode.POUR_OVER) "tab_stopwatch_pourover"
                            else "tab_stopwatch_espresso"
                        ),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (modeOption == BrewStopwatchMode.POUR_OVER) Icons.Default.WaterDrop else Icons.Default.LocalCafe,
                        contentDescription = null,
                        tint = if (selected) CoffeeOnPrimary else CoffeeTextSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (modeOption == BrewStopwatchMode.POUR_OVER) "Brew" else "Espresso",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) CoffeeOnPrimary else CoffeeText,
                        maxLines = 1
                    )
                }
            }
        }

        // Specific Brew Type Selector (V60, Snap, Chemex, Kalita, AeroPress, French Press)
        if (state.mode == BrewStopwatchMode.POUR_OVER) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StopwatchBrewType.entries.filter { !it.isEspresso }.forEach { type ->
                    val isSelected = state.brewType == type
                    Box(
                        modifier = Modifier
                            .heightIn(min = 34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) CoffeePrimary.copy(alpha = 0.2f) else CoffeeSurface)
                            .border(
                                1.dp,
                                if (isSelected) CoffeePrimary else CoffeeBorder,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { onSelectBrewType(type) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("chip_brew_type_${type.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = type.displayName,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) CoffeePrimary else CoffeeTextSecondary,
                            softWrap = false,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StopwatchDigitalReadoutCard(
    state: BrewStopwatchState,
    onToggleRunning: () -> Unit,
    onAdvancePourStage: () -> Unit,
    onMarkFirstDrip: () -> Unit,
    onReset: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (state.isRunning) CoffeePrimary else CoffeeBorder)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            IconButton(
                onClick = onReset,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(48.dp)
                    .testTag("btn_stopwatch_reset")
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Reset stopwatch",
                    tint = CoffeeTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!state.brewType.isEspresso) {
                    val activeStage = state.preparedPours.getOrNull(state.activePourIndex)
                    val completedMl = state.preparedPours.filter { it.isCompleted }.sumOf {
                        it.targetWaterMl.trim().replace(',', '.').toDoubleOrNull()?.toInt() ?: 0
                    }
                    Text(
                        text = "TOTAL BREW TIME (SUM OF POURS)",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeTextMuted,
                        letterSpacing = 0.7.sp,
                        modifier = Modifier.padding(horizontal = 40.dp)
                    )
                    Text(
                        text = formatStopwatchTenths(state.elapsedMs),
                        fontSize = 42.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = if (state.isRunning) CoffeePrimary else CoffeeText,
                        modifier = Modifier.testTag("text_stopwatch_time")
                    )
                    if (activeStage != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .background(CoffeePrimary.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                                .border(1.dp, CoffeePrimary.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Active ${activeStage.label} (${activeStage.targetWaterMl.ifBlank { "0" }}ml): ${formatStopwatchTenths(activeStage.elapsedMs)} · Target ${state.targetWaterSumMl}ml (Done ${completedMl}ml)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CoffeePrimary,
                                modifier = Modifier.testTag("text_active_stage_readout")
                            )
                        }
                    }
                } else {
                    Text(
                        text = formatStopwatchTenths(state.elapsedMs),
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = if (state.isRunning) CoffeePrimary else CoffeeText,
                        modifier = Modifier
                            .padding(horizontal = 40.dp)
                            .testTag("text_stopwatch_time")
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val totalSec = (state.elapsedMs / 1000L).toInt()
                    val preMs = state.espressoFirstDripMs
                    val sub = if (preMs != null) {
                        val flowMs = (state.elapsedMs - preMs).coerceAtLeast(0L)
                        "Pre-infusion: ${formatStopwatchSecondsDecimal(preMs)} · Flow: ${formatStopwatchSecondsDecimal(flowMs)}"
                    } else {
                        "Total: ${totalSec}s · Target: ${state.espressoTargetTimeSec.ifBlank { "28" }}s · Tap First Drip on drop #1"
                    }
                    Text(
                        text = sub,
                        fontSize = 11.sp,
                        color = CoffeeTextSecondary
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onToggleRunning,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (state.isRunning) CoffeeDanger else CoffeePrimary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_stopwatch_start_pause")
                    ) {
                        Icon(
                            imageVector = if (state.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = if (state.isRunning) Color.White else CoffeeOnPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (state.isRunning) "Pause" else if (state.elapsedMs > 0L) "Resume" else "Start",
                            color = if (state.isRunning) Color.White else CoffeeOnPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    if (!state.brewType.isEspresso) {
                        val isLastStage = state.activePourIndex >= state.preparedPours.lastIndex
                        val currentLabel = state.preparedPours.getOrNull(state.activePourIndex)?.label ?: "Pour"
                        val nextLabel = state.preparedPours.getOrNull(state.activePourIndex + 1)?.label
                        val btnLabel = if (isLastStage) "Finish $currentLabel" else "Next: $nextLabel"
                        Button(
                            onClick = onAdvancePourStage,
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurfaceVariant),
                            border = BorderStroke(1.dp, CoffeePrimary),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .weight(1.35f)
                                .height(48.dp)
                                .testTag("btn_stopwatch_next_pour")
                        ) {
                            Icon(
                                imageVector = if (isLastStage) Icons.Default.Check else Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = CoffeePrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = btnLabel,
                                color = CoffeePrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Button(
                            onClick = onMarkFirstDrip,
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurfaceVariant),
                            border = BorderStroke(1.dp, CoffeePrimary),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .weight(1.35f)
                                .height(48.dp)
                                .testTag("btn_stopwatch_first_drip")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Flag,
                                contentDescription = null,
                                tint = CoffeePrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (state.espressoFirstDripMs == null) "First Drip" else "Mark Drip",
                                color = CoffeePrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StopwatchPourOverSection(
    state: BrewStopwatchState,
    onSetPourCount: (Int) -> Unit,
    onUpdateDose: (String) -> Unit,
    onUpdateBrewYieldMl: (String) -> Unit,
    onUpdateStageWaterMl: (Int, String) -> Unit,
    onSelectActiveStage: (Int) -> Unit,
    onRemovePourSplit: (Int) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CoffeeBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            val doseVal = state.doseGrams.replace(',', '.').toDoubleOrNull()
            val targetSumMl = state.targetWaterSumMl
            val ratioText = if (doseVal != null && doseVal > 0 && targetSumMl > 0) {
                "Ratio 1 : ${String.format(Locale.US, "%.1f", targetSumMl / doseVal)}"
            } else {
                "Auto-summed target"
            }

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
                    color = CoffeeSuccess
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Number of Pour-Overs Selector (1, 2, 3, 4, 5) + Dose + Summed Target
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
                    modifier = Modifier.weight(0.85f),
                    fieldTestTag = "input_stopwatch_dose"
                )

                StopwatchCompactNumberField(
                    value = state.brewActualYieldMl,
                    onValueChange = onUpdateBrewYieldMl,
                    label = "Yield (ml)",
                    placeholder = targetSumMl.toString(),
                    modifier = Modifier.weight(0.95f),
                    fieldTestTag = "input_stopwatch_brew_yield"
                )

                Column(
                    modifier = Modifier
                        .weight(1.2f)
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
                        modifier = Modifier.testTag("text_target_water_sum")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = CoffeeBorder.copy(alpha = 0.6f))
            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "PREPARED POUR STAGES (${state.preparedPours.size})",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeTextMuted,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(6.dp))

            state.preparedPours.forEachIndexed { idx, stage ->
                PreparedPourStageRow(
                    stage = stage,
                    isActive = idx == state.activePourIndex,
                    onSelectStage = { onSelectActiveStage(idx) },
                    onUpdateWaterMl = { ml -> onUpdateStageWaterMl(stage.stepNumber, ml) },
                    onResetStage = { onRemovePourSplit(stage.stepNumber) }
                )
            }
        }
    }
}

@Composable
private fun PreparedPourStageRow(
    stage: PreparedPourStage,
    isActive: Boolean,
    onSelectStage: () -> Unit,
    onUpdateWaterMl: (String) -> Unit,
    onResetStage: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    isActive -> CoffeePrimary.copy(alpha = 0.14f)
                    stage.isCompleted -> CoffeeSuccess.copy(alpha = 0.10f)
                    else -> CoffeeSurfaceVariant
                }
            )
            .border(
                1.dp,
                when {
                    isActive -> CoffeePrimary
                    stage.isCompleted -> CoffeeSuccess.copy(alpha = 0.5f)
                    else -> CoffeeBorder
                },
                RoundedCornerShape(8.dp)
            )
            .clickable { onSelectStage() }
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("prepared_pour_row_${stage.stepNumber}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1.1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "#${stage.stepNumber} ${stage.label}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText
                )
                if (isActive) {
                    Text(
                        text = "ACTIVE",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary
                    )
                } else if (stage.isCompleted) {
                    Text(
                        text = "DONE",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeSuccess
                    )
                }
            }
            Text(
                text = formatStopwatchWholeSeconds(stage.elapsedMs),
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                color = if (isActive) CoffeePrimary else CoffeeTextSecondary,
                modifier = Modifier.testTag("text_pour_time_${stage.stepNumber}")
            )
        }

        OutlinedTextField(
            value = stage.targetWaterMl,
            onValueChange = onUpdateWaterMl,
            singleLine = true,
            suffix = { Text("ml", fontSize = 10.sp, color = CoffeeTextMuted) },
            textStyle = TextStyle(fontSize = 13.sp, color = CoffeeText, fontWeight = FontWeight.SemiBold),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CoffeePrimary,
                unfocusedBorderColor = CoffeeBorder,
                focusedTextColor = CoffeeText,
                unfocusedTextColor = CoffeeText,
                cursorColor = CoffeePrimary
            ),
            modifier = Modifier
                .width(96.dp)
                .testTag("input_pour_ml_${stage.stepNumber}")
        )

        if (stage.isCompleted || stage.elapsedMs > 0L) {
            IconButton(
                onClick = onResetStage,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Clear stage ${stage.stepNumber} time",
                    tint = CoffeeTextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun StopwatchEspressoSection(
    state: BrewStopwatchState,
    onUpdateDose: (String) -> Unit,
    onUpdateYieldGrams: (String) -> Unit,
    onUpdateTargetTimeSec: (String) -> Unit,
    onUpdateGrindSize: (String) -> Unit,
    onUpdateActualYieldGrams: (String) -> Unit,
    onRecordEspressoShot: () -> Unit,
    onResetEspressoShots: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, CoffeeBorder)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                val doseVal = state.doseGrams.replace(',', '.').toDoubleOrNull()
                val targetYieldVal = state.espressoYieldGrams.replace(',', '.').toDoubleOrNull()
                val actualYieldVal = state.espressoActualYieldGrams.replace(',', '.').toDoubleOrNull() ?: targetYieldVal
                val secs = state.elapsedMs / 1000.0
                val ratioStr = if (doseVal != null && doseVal > 0 && actualYieldVal != null && actualYieldVal > 0) {
                    "1 : ${String.format(Locale.US, "%.1f", actualYieldVal / doseVal)}"
                } else null
                val flowRateStr = if (actualYieldVal != null && actualYieldVal > 0 && secs >= 1.0) {
                    "${String.format(Locale.US, "%.1f", actualYieldVal / secs)} g/s"
                } else null

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ESPRESSO KPI TARGETS",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary,
                        letterSpacing = 0.7.sp
                    )
                    if (ratioStr != null || flowRateStr != null) {
                        Text(
                            text = listOfNotNull(ratioStr, flowRateStr).joinToString(" · "),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CoffeeSuccess
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // All 4 Espresso KPI Targets in ONE single row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("row_espresso_kpi_targets"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    StopwatchCompactNumberField(
                        value = state.doseGrams,
                        onValueChange = onUpdateDose,
                        label = "Dose (g)",
                        placeholder = "18",
                        modifier = Modifier.weight(1f),
                        fieldTestTag = "input_stopwatch_espresso_dose"
                    )
                    StopwatchCompactNumberField(
                        value = state.espressoYieldGrams,
                        onValueChange = onUpdateYieldGrams,
                        label = "Target (g)",
                        placeholder = "36",
                        modifier = Modifier.weight(1f),
                        fieldTestTag = "input_stopwatch_espresso_yield"
                    )
                    StopwatchCompactNumberField(
                        value = state.espressoTargetTimeSec,
                        onValueChange = onUpdateTargetTimeSec,
                        label = "Time (s)",
                        placeholder = "28",
                        modifier = Modifier.weight(1f),
                        fieldTestTag = "input_stopwatch_espresso_target_time"
                    )
                    StopwatchCompactNumberField(
                        value = state.espressoGrindSize,
                        onValueChange = onUpdateGrindSize,
                        label = "Grind",
                        placeholder = "2.5",
                        modifier = Modifier.weight(1f),
                        fieldTestTag = "input_stopwatch_espresso_grind"
                    )
                }

                if (state.elapsedMs > 0L) {
                    Spacer(modifier = Modifier.height(8.dp))
                    StopwatchNumberField(
                        value = state.espressoActualYieldGrams,
                        onValueChange = onUpdateActualYieldGrams,
                        label = "Actual Yield Obtained (g/ml) — complete after stopping",
                        placeholder = state.espressoYieldGrams.ifBlank { "36" },
                        modifier = Modifier.fillMaxWidth(),
                        fieldTestTag = "input_stopwatch_espresso_actual_yield"
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = onRecordEspressoShot,
                    enabled = state.elapsedMs > 0L,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .testTag("btn_stopwatch_save_shot"),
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
                        text = "Log Shot to Session History",
                        color = CoffeeText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (state.espressoShots.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = CoffeeBorder.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SESSION SHOT LOG (${state.espressoShots.size})",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeTextMuted,
                            letterSpacing = 0.5.sp
                        )
                        TextButton(
                            onClick = onResetEspressoShots,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .testTag("btn_stopwatch_reset_shots")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Reset shot history",
                                tint = CoffeeDanger,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Reset",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeeDanger
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    state.espressoShots.forEach { shot ->
                        val preTxt = shot.firstDripMs?.let { " · Pre ${formatStopwatchSecondsDecimal(it)}" } ?: ""
                        val qtyTxt = if (shot.doseGrams.isNotBlank() && shot.yieldGrams.isNotBlank()) {
                            " · ${shot.doseGrams}g→${shot.yieldGrams}g"
                        } else ""
                        val grindTxt = if (shot.grindSize.isNotBlank()) " · G:${shot.grindSize}" else ""
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .background(CoffeeSurfaceVariant, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("espresso_shot_row_${shot.shotNumber}"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Shot #${shot.shotNumber}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeeText
                            )
                            Text(
                                text = "${formatStopwatchSecondsDecimal(shot.totalMs)}$preTxt$qtyTxt$grindTxt",
                                fontSize = 11.sp,
                                color = CoffeePrimary,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }

        // Dial-In Evaluation Card shown whenever Espresso stopwatch stops with elapsed > 0
        val evaluation = evaluateEspressoDialIn(state)
        if (evaluation != null) {
            StopwatchEspressoAdviceCard(evaluation = evaluation)
        }
    }
}

@Composable
private fun StopwatchEspressoAdviceCard(evaluation: EspressoDialInEvaluation) {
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
        }
    }
}

private data class StopwatchUpdateTarget(
    val coffeeId: String,
    val recipeId: String,
    val label: String,
    val hasMatchingTypeRecipe: Boolean
)

@Composable
private fun StopwatchSaveSection(
    state: BrewStopwatchState,
    allCoffees: List<CoffeeWithRecipes>,
    onCopyLog: () -> Unit,
    onApplyToRecipe: (coffeeId: String, recipeId: String, totalSec: Int) -> Unit,
    onSaveAsNewRecipe: (coffeeId: String, grinder: String, machine: String, waterTemp: String, totalSec: Int) -> Unit,
    onSaveAsNewCoffeeWithRecipe: (
        roaster: String,
        coffeeName: String,
        originCountry: String,
        originZone: String,
        process: String,
        variety: String,
        grinder: String,
        machine: String,
        waterTemp: String,
        totalSec: Int
    ) -> Unit
) {
    val isEspressoMode = state.brewType.isEspresso
    val recipeChoices = remember(allCoffees, isEspressoMode) {
        allCoffees.flatMap { cwr ->
            val matching = if (isEspressoMode) {
                cwr.recipes.filter { !it.isBrewRecipe() }
            } else {
                cwr.recipes.filter { it.isBrewRecipe() }
            }
            if (matching.isNotEmpty()) {
                matching.map { rec ->
                    val detail = if (isEspressoMode) {
                        rec.grinder.ifBlank { "Espresso" }
                    } else {
                        "${rec.brewMethod.ifBlank { "Brew" }} · ${rec.grinder.ifBlank { "Recipe" }}"
                    }
                    StopwatchUpdateTarget(
                        coffeeId = cwr.coffee.id,
                        recipeId = rec.id,
                        label = "${cwr.coffee.roaster} – ${cwr.coffee.name} ($detail)",
                        hasMatchingTypeRecipe = true
                    )
                }
            } else {
                val missingMsg = if (isEspressoMode) "No espresso recipe · Adds new" else "No brew recipe · Adds new"
                listOf(
                    StopwatchUpdateTarget(
                        coffeeId = cwr.coffee.id,
                        recipeId = "",
                        label = "${cwr.coffee.roaster} – ${cwr.coffee.name} ($missingMsg)",
                        hasMatchingTypeRecipe = false
                    )
                )
            }
        }
    }
    var selectedSaveMode by remember { mutableStateOf(StopwatchSaveMode.UPDATE_EXISTING) }
    var selectedRecipeChoice by remember(recipeChoices) { mutableStateOf(recipeChoices.firstOrNull()) }
    var recipeDropdownExpanded by remember { mutableStateOf(false) }

    var selectedCoffee by remember(allCoffees) { mutableStateOf(allCoffees.firstOrNull()) }
    var coffeeDropdownExpanded by remember { mutableStateOf(false) }

    var grinderInput by remember { mutableStateOf("") }
    var machineInput by remember { mutableStateOf("") }
    var waterTempInput by remember { mutableStateOf("") }

    var newCoffeeName by remember { mutableStateOf("") }
    var newCoffeeRoaster by remember { mutableStateOf("") }
    var newCoffeeOriginCountry by remember { mutableStateOf("") }
    var newCoffeeOriginZone by remember { mutableStateOf("") }
    var newCoffeeProcess by remember { mutableStateOf("") }
    var newCoffeeVariety by remember { mutableStateOf("") }

    val totalRoundedSec = ((state.elapsedMs + 500L) / 1000L).toInt().coerceAtLeast(0)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CoffeeBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "SAVE BREW TO DATABASE",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeePrimary,
                letterSpacing = 0.7.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Destination Tabs: Update Existing Recipe | + New Recipe on Coffee | + New Coffee with Recipe
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StopwatchSaveMode.entries.forEach { dest ->
                    val chosen = selectedSaveMode == dest
                    val tag = when (dest) {
                        StopwatchSaveMode.UPDATE_EXISTING -> "btn_save_mode_update_recipe"
                        StopwatchSaveMode.ADD_RECIPE_TO_COFFEE -> "btn_save_mode_new_recipe"
                        StopwatchSaveMode.ADD_NEW_COFFEE -> "btn_save_mode_new_coffee"
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (chosen) CoffeePrimary.copy(alpha = 0.18f) else CoffeeSurfaceVariant)
                            .border(1.dp, if (chosen) CoffeePrimary else CoffeeBorder, RoundedCornerShape(8.dp))
                            .clickable { selectedSaveMode = dest }
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .testTag(tag),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = dest.label,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (chosen) CoffeePrimary else CoffeeTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            when (selectedSaveMode) {
                StopwatchSaveMode.UPDATE_EXISTING -> {
                    if (recipeChoices.isEmpty()) {
                        Text(
                            text = "No existing coffees yet. Switch to \"+ New Coffee\" to save this brew!",
                            fontSize = 11.sp,
                            color = CoffeeTextMuted
                        )
                    } else {
                        Box {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(CoffeeSurfaceVariant, RoundedCornerShape(8.dp))
                                    .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                                    .clickable { recipeDropdownExpanded = true }
                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                                    .testTag("dropdown_stopwatch_update_target"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selectedRecipeChoice?.label ?: "Select coffee / recipe…",
                                    fontSize = 12.sp,
                                    color = CoffeeText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = "Choose recipe",
                                    tint = CoffeeTextSecondary
                                )
                            }
                            DropdownMenu(
                                expanded = recipeDropdownExpanded,
                                onDismissRequest = { recipeDropdownExpanded = false },
                                modifier = Modifier.background(CoffeeSurfaceVariant)
                            ) {
                                recipeChoices.take(30).forEach { choice ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = choice.label,
                                                fontSize = 12.sp,
                                                color = CoffeeText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        onClick = {
                                            selectedRecipeChoice = choice
                                            recipeDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                        if (selectedRecipeChoice?.hasMatchingTypeRecipe == false) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (isEspressoMode) {
                                    "No espresso recipe on this coffee yet — applying will add a new Espresso recipe."
                                } else {
                                    "No brew recipe on this coffee yet — applying will add a new Brew recipe."
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = CoffeePrimary,
                                modifier = Modifier.testTag("text_update_fallback_notice")
                            )
                        }
                    }
                }

                StopwatchSaveMode.ADD_RECIPE_TO_COFFEE -> {
                    if (allCoffees.isEmpty()) {
                        Text(
                            text = "No existing coffees found. Use \"+ New Coffee\" instead.",
                            fontSize = 11.sp,
                            color = CoffeeTextMuted
                        )
                    } else {
                        Box {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(CoffeeSurfaceVariant, RoundedCornerShape(8.dp))
                                    .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                                    .clickable { coffeeDropdownExpanded = true }
                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                                    .testTag("dropdown_stopwatch_existing_coffee"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val c = selectedCoffee?.coffee
                                Text(
                                    text = if (c != null) "${c.roaster} – ${c.name}" else "Choose existing coffee…",
                                    fontSize = 12.sp,
                                    color = CoffeeText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = "Select coffee",
                                    tint = CoffeeTextSecondary
                                )
                            }
                            DropdownMenu(
                                expanded = coffeeDropdownExpanded,
                                onDismissRequest = { coffeeDropdownExpanded = false },
                                modifier = Modifier.background(CoffeeSurfaceVariant)
                            ) {
                                allCoffees.take(30).forEach { cwr ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "${cwr.coffee.roaster} – ${cwr.coffee.name}",
                                                fontSize = 12.sp,
                                                color = CoffeeText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        onClick = {
                                            selectedCoffee = cwr
                                            coffeeDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StopwatchTextField(
                                value = grinderInput,
                                onValueChange = { grinderInput = it },
                                label = "Grinder",
                                placeholder = "e.g. Comandante",
                                modifier = Modifier.weight(1f),
                                fieldTestTag = "input_stopwatch_recipe_grinder"
                            )
                            StopwatchTextField(
                                value = waterTempInput,
                                onValueChange = { waterTempInput = it },
                                label = "Temp (°C)",
                                placeholder = "93",
                                modifier = Modifier.weight(0.7f),
                                fieldTestTag = "input_stopwatch_recipe_temp"
                            )
                        }
                    }
                }

                StopwatchSaveMode.ADD_NEW_COFFEE -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StopwatchTextField(
                                value = newCoffeeRoaster,
                                onValueChange = { newCoffeeRoaster = it },
                                label = "Roaster",
                                placeholder = "e.g. Dropshot",
                                modifier = Modifier.weight(1f),
                                fieldTestTag = "input_stopwatch_new_coffee_roaster"
                            )
                            StopwatchTextField(
                                value = newCoffeeName,
                                onValueChange = { newCoffeeName = it },
                                label = "Coffee Name *",
                                placeholder = "e.g. Ethiopia Guji",
                                modifier = Modifier.weight(1.2f),
                                fieldTestTag = "input_stopwatch_new_coffee_name"
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StopwatchTextField(
                                value = newCoffeeOriginCountry,
                                onValueChange = { newCoffeeOriginCountry = it },
                                label = "Origin",
                                placeholder = "Ethiopia",
                                modifier = Modifier.weight(1f),
                                fieldTestTag = "input_stopwatch_new_coffee_origin"
                            )
                            StopwatchTextField(
                                value = newCoffeeProcess,
                                onValueChange = { newCoffeeProcess = it },
                                label = "Process",
                                placeholder = "Washed",
                                modifier = Modifier.weight(1f),
                                fieldTestTag = "input_stopwatch_new_coffee_process"
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StopwatchTextField(
                                value = grinderInput,
                                onValueChange = { grinderInput = it },
                                label = "Grinder",
                                placeholder = "Optional",
                                modifier = Modifier.weight(1f),
                                fieldTestTag = "input_stopwatch_new_coffee_grinder"
                            )
                            StopwatchTextField(
                                value = machineInput,
                                onValueChange = { machineInput = it },
                                label = if (state.brewType.isEspresso) "Machine" else "Brewer / Water",
                                placeholder = state.brewType.displayName,
                                modifier = Modifier.weight(1f),
                                fieldTestTag = "input_stopwatch_new_coffee_machine"
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCopyLog,
                    enabled = state.elapsedMs > 0L || state.pourSplits.isNotEmpty() || state.espressoShots.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_stopwatch_copy"),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, CoffeeBorder)
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy Log", color = CoffeeText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                when (selectedSaveMode) {
                    StopwatchSaveMode.UPDATE_EXISTING -> {
                        val target = selectedRecipeChoice
                        if (target != null) {
                            val btnText = if (target.hasMatchingTypeRecipe) {
                                "Apply ${totalRoundedSec}s"
                            } else if (isEspressoMode) {
                                "Add Espresso (${totalRoundedSec}s)"
                            } else {
                                "Add Brew (${totalRoundedSec}s)"
                            }
                            Button(
                                onClick = {
                                    onApplyToRecipe(target.coffeeId, target.recipeId, totalRoundedSec)
                                },
                                enabled = totalRoundedSec > 0,
                                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1.25f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_stopwatch_apply_recipe")
                            ) {
                                Icon(
                                    imageVector = if (target.hasMatchingTypeRecipe) Icons.Default.Check else Icons.Default.Add,
                                    contentDescription = null,
                                    tint = CoffeeOnPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = btnText,
                                    color = CoffeeOnPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    StopwatchSaveMode.ADD_RECIPE_TO_COFFEE -> {
                        Button(
                            onClick = {
                                selectedCoffee?.let { target ->
                                    onSaveAsNewRecipe(
                                        target.coffee.id,
                                        grinderInput,
                                        machineInput,
                                        waterTempInput,
                                        totalRoundedSec
                                    )
                                }
                            },
                            enabled = totalRoundedSec > 0 && selectedCoffee != null,
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1.25f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_stopwatch_save_new_recipe")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = CoffeeOnPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Add Recipe (${totalRoundedSec}s)",
                                color = CoffeeOnPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    StopwatchSaveMode.ADD_NEW_COFFEE -> {
                        Button(
                            onClick = {
                                onSaveAsNewCoffeeWithRecipe(
                                    newCoffeeRoaster,
                                    newCoffeeName,
                                    newCoffeeOriginCountry,
                                    newCoffeeOriginZone,
                                    newCoffeeProcess,
                                    newCoffeeVariety,
                                    grinderInput,
                                    machineInput.ifBlank { state.brewType.displayName },
                                    waterTempInput,
                                    totalRoundedSec
                                )
                            },
                            enabled = totalRoundedSec > 0 && newCoffeeName.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1.25f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_stopwatch_save_new_coffee")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = CoffeeOnPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Add Coffee (${totalRoundedSec}s)",
                                color = CoffeeOnPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StopwatchCompactNumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    fieldTestTag: String? = null
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = CoffeeTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .background(CoffeeSurfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 9.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 13.sp,
                    color = CoffeeTextMuted,
                    maxLines = 1
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 13.sp,
                    color = CoffeeText,
                    fontWeight = FontWeight.SemiBold
                ),
                cursorBrush = SolidColor(CoffeePrimary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (fieldTestTag != null) Modifier.testTag(fieldTestTag) else Modifier)
            )
        }
    }
}

@Composable
private fun StopwatchNumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    fieldTestTag: String? = null
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = CoffeeTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(3.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            placeholder = { Text(placeholder, fontSize = 12.sp, color = CoffeeTextMuted) },
            textStyle = TextStyle(fontSize = 13.sp, color = CoffeeText, fontWeight = FontWeight.SemiBold),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CoffeePrimary,
                unfocusedBorderColor = CoffeeBorder,
                focusedTextColor = CoffeeText,
                unfocusedTextColor = CoffeeText,
                cursorColor = CoffeePrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (fieldTestTag != null) Modifier.testTag(fieldTestTag) else Modifier)
        )
    }
}

@Composable
private fun StopwatchTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    fieldTestTag: String? = null
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = CoffeeTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(3.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            placeholder = { Text(placeholder, fontSize = 12.sp, color = CoffeeTextMuted) },
            textStyle = TextStyle(fontSize = 12.sp, color = CoffeeText, fontWeight = FontWeight.Medium),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CoffeePrimary,
                unfocusedBorderColor = CoffeeBorder,
                focusedTextColor = CoffeeText,
                unfocusedTextColor = CoffeeText,
                cursorColor = CoffeePrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (fieldTestTag != null) Modifier.testTag(fieldTestTag) else Modifier)
        )
    }
}

fun formatStopwatchTenths(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalTenths = safe / 100L
    val tenths = (totalTenths % 10L).toInt()
    val totalSec = totalTenths / 10L
    val secs = (totalSec % 60L).toInt()
    val mins = (totalSec / 60L).toInt()
    return String.format(Locale.US, "%02d:%02d.%d", mins, secs, tenths)
}

fun formatStopwatchWholeSeconds(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSec = (safe / 1000L).toInt()
    val secs = totalSec % 60
    val mins = totalSec / 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

fun formatStopwatchSecondsDecimal(ms: Long): String {
    val secs = ms.coerceAtLeast(0L) / 1000.0
    return String.format(Locale.US, "%.1fs", secs)
}

fun buildStopwatchSummaryText(state: BrewStopwatchState): String {
    val totalSec = ((state.elapsedMs + 500L) / 1000L).toInt()
    return if (!state.brewType.isEspresso) {
        val header = buildString {
            append("${state.brewType.displayName} Brew — ${formatStopwatchWholeSeconds(state.elapsedMs)} (${totalSec}s)")
            if (state.doseGrams.isNotBlank() || state.targetWaterSumMl > 0) {
                append(" · ${state.doseGrams.ifBlank { "?" }}g : ${state.targetWaterSumMl}ml")
            }
        }
        val stageLines = state.preparedPours.map { stage ->
            "- #${stage.stepNumber} ${stage.label}: ${formatStopwatchWholeSeconds(stage.elapsedMs)} · ${stage.targetWaterMl.ifBlank { "0" }}ml"
        }
        (listOf(header) + stageLines).joinToString("\n")
    } else {
        val pre = state.espressoFirstDripMs?.let { " · First drip ${formatStopwatchSecondsDecimal(it)}" } ?: ""
        val yieldOut = state.espressoActualYieldGrams.trim().ifBlank { state.espressoYieldGrams.trim() }
        val qty = if (state.doseGrams.isNotBlank() || yieldOut.isNotBlank()) {
            " · ${state.doseGrams.ifBlank { "?" }}g → ${yieldOut.ifBlank { "?" }}g"
        } else ""
        val grind = state.espressoGrindSize.trim().takeIf { it.isNotBlank() }?.let { " · Grind $it" } ?: ""
        val header = "Espresso Extraction — ${formatStopwatchSecondsDecimal(state.elapsedMs)} (${totalSec}s)$pre$qty$grind"
        val eval = evaluateEspressoDialIn(state)
        val evalLines = eval?.let { listOf("KPI: ${it.verdictTitle}") + it.suggestions.map { s -> "* $s" } } ?: emptyList()
        val shots = state.espressoShots.map { sh ->
            val sp = sh.firstDripMs?.let { " · Pre ${formatStopwatchSecondsDecimal(it)}" } ?: ""
            "- Shot #${sh.shotNumber}: ${formatStopwatchSecondsDecimal(sh.totalMs)}$sp"
        }
        (listOf(header) + evalLines + shots).joinToString("\n")
    }
}
