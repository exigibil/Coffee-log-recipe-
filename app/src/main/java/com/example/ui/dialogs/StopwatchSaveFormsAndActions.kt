package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.repository.EspressoShotHistoryRepository
import com.example.ui.BrewStopwatchState
import com.example.ui.components.CompactLabeledField
import com.example.ui.components.SavedEquipmentPairRow
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeWarning
import com.example.util.WaterPpmGuide
import com.example.util.WaterPpmHelper
import com.example.util.WaterPpmStatus

@Composable
internal fun StopwatchNewCoffeeForm(
    isEspressoMode: Boolean,
    brewDisplayName: String,
    roaster: String,
    coffeeName: String,
    originCountry: String,
    process: String,
    grinder: String,
    machine: String,
    matchedExistingCoffee: CoffeeWithRecipes?,
    onRoasterChange: (String) -> Unit,
    onCoffeeNameChange: (String) -> Unit,
    onOriginChange: (String) -> Unit,
    onProcessChange: (String) -> Unit,
    onGrinderChange: (String) -> Unit,
    onMachineChange: (String) -> Unit,
    rememberedGrinders: List<String> = emptyList(),
    rememberedMachines: List<String> = emptyList(),
    preferredGrinder: String = "",
    preferredMachine: String = "",
    onRemoveRememberedGrinder: (String) -> Unit = {},
    onRemoveRememberedMachine: (String) -> Unit = {}
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CompactLabeledField(
                value = roaster,
                onValueChange = onRoasterChange,
                label = "Roaster",
                placeholder = "e.g. Dropshot",
                modifier = Modifier.weight(1f),
                fieldTestTag = "input_stopwatch_new_coffee_roaster",
                containerColor = CoffeeSurfaceVariant.copy(alpha = 0.5f),
                labelFontSize = 10.sp,
                minHeight = 36.dp
            )
            CompactLabeledField(
                value = coffeeName,
                onValueChange = onCoffeeNameChange,
                label = "Coffee Name *",
                placeholder = "e.g. Ethiopia Guji",
                modifier = Modifier.weight(1.2f),
                fieldTestTag = "input_stopwatch_new_coffee_name",
                containerColor = CoffeeSurfaceVariant.copy(alpha = 0.5f),
                labelFontSize = 10.sp,
                minHeight = 36.dp
            )
        }
        if (matchedExistingCoffee != null) {
            StopwatchAlreadyInLogHint(coffeeName = matchedExistingCoffee.coffee.name)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CompactLabeledField(
                value = originCountry,
                onValueChange = onOriginChange,
                label = "Origin",
                placeholder = "Ethiopia",
                modifier = Modifier.weight(1f),
                fieldTestTag = "input_stopwatch_new_coffee_origin",
                containerColor = CoffeeSurfaceVariant.copy(alpha = 0.5f),
                labelFontSize = 10.sp,
                minHeight = 36.dp
            )
            CompactLabeledField(
                value = process,
                onValueChange = onProcessChange,
                label = "Process",
                placeholder = "Washed",
                modifier = Modifier.weight(1f),
                fieldTestTag = "input_stopwatch_new_coffee_process",
                containerColor = CoffeeSurfaceVariant.copy(alpha = 0.5f),
                labelFontSize = 10.sp,
                minHeight = 36.dp
            )
        }
        SavedEquipmentPairRow(
            grinder = grinder,
            machine = machine,
            rememberedGrinders = rememberedGrinders,
            rememberedMachines = rememberedMachines,
            preferredGrinder = preferredGrinder,
            preferredMachine = preferredMachine,
            onGrinderChange = onGrinderChange,
            onMachineChange = onMachineChange,
            grinderLabel = "Grinder",
            machineLabel = if (isEspressoMode) "Machine" else "Brewer",
            grinderPlaceholder = "e.g. Comandante",
            machinePlaceholder = if (isEspressoMode) "e.g. Linea Micra" else brewDisplayName,
            grinderFieldTag = "input_stopwatch_new_coffee_grinder",
            machineFieldTag = "input_stopwatch_new_coffee_machine",
            tagPrefix = "stopwatch_new_coffee",
            machineContentDescription = if (isEspressoMode) "Select saved machine or none" else "Select saved brewer or none",
            containerColor = CoffeeSurfaceVariant.copy(alpha = 0.5f),
            labelFontSize = 10.sp,
            minHeight = 36.dp
        )
    }
}

@Composable
internal fun StopwatchTempAndWaterRow(
    waterTemp: String,
    onWaterTempChange: (String) -> Unit,
    waterPpm: String,
    isEspresso: Boolean,
    onWaterPpmChange: (String) -> Unit
) {
    val hint = remember(waterPpm, isEspresso) {
        WaterPpmHelper.evaluateHint(waterPpm, isEspresso = isEspresso)
    }
    val hintColor: Color = when (hint?.status) {
        WaterPpmStatus.SOFT -> CoffeeWarning
        WaterPpmStatus.GOOD -> CoffeeSuccess
        WaterPpmStatus.ACCEPTABLE -> CoffeePrimary
        WaterPpmStatus.HARD -> CoffeeDanger
        null -> CoffeeTextMuted
    }
    var showGuide by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            CompactLabeledField(
                value = waterTemp,
                onValueChange = onWaterTempChange,
                label = "Temp (°C)",
                placeholder = "93",
                modifier = Modifier.weight(0.75f),
                fieldTestTag = "input_stopwatch_recipe_temp",
                containerColor = CoffeeSurfaceVariant.copy(alpha = 0.5f),
                labelFontSize = 10.sp,
                minHeight = 36.dp
            )
            Column(modifier = Modifier.weight(1.25f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.WaterDrop,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = "Water TDS",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CoffeeTextMuted,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Water TDS guide",
                        tint = CoffeeTextMuted,
                        modifier = Modifier
                            .size(13.dp)
                            .clickable { showGuide = !showGuide }
                            .testTag("info_stopwatch_water_ppm")
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 36.dp)
                        .background(CoffeeSurfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (waterPpm.isEmpty()) {
                                Text(
                                    text = if (isEspresso) "e.g. 120" else "e.g. 60",
                                    fontSize = 12.sp,
                                    color = CoffeeTextMuted,
                                    maxLines = 1
                                )
                            }
                            BasicTextField(
                                value = waterPpm,
                                onValueChange = { raw -> onWaterPpmChange(WaterPpmHelper.sanitizeInput(raw)) },
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontSize = 12.sp,
                                    color = CoffeeText,
                                    fontWeight = FontWeight.Medium
                                ),
                                cursorBrush = SolidColor(CoffeePrimary),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("input_stopwatch_water_ppm")
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "ppm",
                            fontSize = 10.sp,
                            color = CoffeeTextMuted,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
        if (hint != null) {
            Text(
                text = hint.label,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = hintColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("hint_stopwatch_water_ppm")
            )
        } else if (showGuide) {
            Text(
                text = WaterPpmGuide.INFO_TEXT,
                fontSize = 10.sp,
                color = CoffeeTextMuted,
                lineHeight = 13.sp,
                modifier = Modifier.testTag("hint_stopwatch_water_ppm")
            )
        }
    }
}

@Composable
internal fun StopwatchSaveActionsArea(
    state: BrewStopwatchState,
    selectedSaveMode: StopwatchSaveMode,
    selectedRecipeChoice: StopwatchUpdateTarget?,
    hasSelectedExistingCoffee: Boolean,
    newCoffeeNameBlank: Boolean,
    isSaving: Boolean,
    totalRoundedSec: Int,
    onOpenShotHistoryPicker: () -> Unit,
    onCopyLog: () -> Unit,
    onPrimaryApplyExisting: () -> Unit,
    onPrimaryAddRecipeOnCoffee: () -> Unit,
    onPrimaryAddNewCoffee: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = onOpenShotHistoryPicker,
                enabled = !isSaving,
                modifier = Modifier
                    .weight(1.1f)
                    .heightIn(min = 44.dp)
                    .testTag("btn_add_from_history"),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                border = BorderStroke(1.dp, CoffeeBorder)
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Add from history",
                    color = CoffeeText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (state.shotHistory.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${state.shotHistory.size}/${EspressoShotHistoryRepository.MAX_SHOT_HISTORY_COUNT}",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary
                    )
                }
            }

            OutlinedButton(
                onClick = onCopyLog,
                enabled = state.elapsedMs > 0L || state.pourSplits.isNotEmpty() || state.espressoShots.isNotEmpty(),
                modifier = Modifier
                    .weight(0.8f)
                    .heightIn(min = 44.dp)
                    .testTag("btn_stopwatch_copy"),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                border = BorderStroke(1.dp, CoffeeBorder)
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Copy Log",
                    color = CoffeeText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }

        val isEspressoMode = state.brewType.isEspresso
        when (selectedSaveMode) {
            StopwatchSaveMode.UPDATE_EXISTING -> {
                if (selectedRecipeChoice != null) {
                    val btnText = if (selectedRecipeChoice.hasMatchingTypeRecipe) {
                        "Apply ${totalRoundedSec}s"
                    } else if (isEspressoMode) {
                        "Add Espresso (${totalRoundedSec}s)"
                    } else {
                        "Add Brew (${totalRoundedSec}s)"
                    }
                    Button(
                        onClick = onPrimaryApplyExisting,
                        enabled = totalRoundedSec > 0 && !isSaving,
                        colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 46.dp)
                            .testTag("btn_stopwatch_apply_recipe")
                    ) {
                        Icon(
                            imageVector = if (selectedRecipeChoice.hasMatchingTypeRecipe) Icons.Default.Check else Icons.Default.Add,
                            contentDescription = null,
                            tint = CoffeeOnPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = btnText,
                            color = CoffeeOnPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            StopwatchSaveMode.ADD_RECIPE_TO_COFFEE -> {
                Button(
                    onClick = onPrimaryAddRecipeOnCoffee,
                    enabled = totalRoundedSec > 0 && hasSelectedExistingCoffee && !isSaving,
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 46.dp)
                        .testTag("btn_stopwatch_save_new_recipe")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = CoffeeOnPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isSaving) "Saving…" else "Add Recipe (${totalRoundedSec}s)",
                        color = CoffeeOnPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            StopwatchSaveMode.ADD_NEW_COFFEE -> {
                Button(
                    onClick = onPrimaryAddNewCoffee,
                    enabled = totalRoundedSec > 0 && !newCoffeeNameBlank && !isSaving,
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 46.dp)
                        .testTag("btn_stopwatch_save_new_coffee")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = CoffeeOnPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isSaving) "Saving…" else "Add Coffee (${totalRoundedSec}s)",
                        color = CoffeeOnPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
