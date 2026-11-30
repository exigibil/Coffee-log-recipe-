package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.isBrewRecipe
import com.example.data.local.entity.originCountry
import com.example.data.local.entity.region
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.repository.CoffeeMatchingUtils
import com.example.ui.BrewStopwatchState
import com.example.ui.components.WaterPpmInputSection
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface

@Composable
internal fun StopwatchSaveSection(
    state: BrewStopwatchState,
    allCoffees: List<CoffeeWithRecipes>,
    isSaving: Boolean,
    onCopyLog: () -> Unit,
    onApplyToRecipe: (coffeeId: String, recipeId: String, totalSec: Int) -> Unit,
    onSaveAsNewRecipe: (
        coffeeId: String,
        grinder: String,
        machine: String,
        waterTemp: String,
        originCountry: String,
        process: String,
        matchedFromExisting: Boolean,
        totalSec: Int
    ) -> Unit,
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
    ) -> Unit,
    onOpenShotHistoryPicker: () -> Unit,
    pendingSyncCoffeeKey: String? = null,
    onPendingSyncHandled: () -> Unit = {},
    preferredGrinder: String = "",
    preferredMachine: String = "",
    rememberedGrinders: List<String> = emptyList(),
    rememberedMachines: List<String> = emptyList(),
    onRemoveRememberedGrinder: (String) -> Unit = {},
    onRemoveRememberedMachine: (String) -> Unit = {},
    onUpdateWaterPpm: (String) -> Unit = {},
    onUpdateShotContext: (grinder: String, coffeeKey: String, coffeeName: String) -> Unit = { _, _, _ -> }
) {
    val isEspressoMode = state.brewType.isEspresso
    val recipeChoices = remember(allCoffees, isEspressoMode) {
        allCoffees.flatMap { cwr ->
            val matching = if (isEspressoMode) {
                cwr.recipes.filter { !it.isBrewRecipe() }
            } else {
                cwr.recipes.filter { it.isBrewRecipe() }
            }
            val coffeeTitle = formatStopwatchCoffeeDisplayName(cwr.coffee.roaster, cwr.coffee.name)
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
                        label = "$coffeeTitle ($detail)",
                        coffeeTitle = coffeeTitle,
                        detailLabel = detail,
                        hasMatchingTypeRecipe = true
                    )
                }
            } else {
                val missingMsg = if (isEspressoMode) "No espresso recipe · Adds new" else "No brew recipe · Adds new"
                listOf(
                    StopwatchUpdateTarget(
                        coffeeId = cwr.coffee.id,
                        recipeId = "",
                        label = "$coffeeTitle ($missingMsg)",
                        coffeeTitle = coffeeTitle,
                        detailLabel = missingMsg,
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

    LaunchedEffect(pendingSyncCoffeeKey, recipeChoices, allCoffees) {
        val syncId = pendingSyncCoffeeKey
        if (!syncId.isNullOrBlank()) {
            recipeChoices.firstOrNull { it.coffeeId == syncId }?.let { matchingChoice ->
                selectedRecipeChoice = matchingChoice
            }
            allCoffees.firstOrNull { it.coffee.id == syncId }?.let { matchingCoffee ->
                selectedCoffee = matchingCoffee
            }
            onPendingSyncHandled()
        }
    }

    val defaultMachineForMode = if (isEspressoMode) preferredMachine else state.brewType.displayName
    var grinderInput by remember { mutableStateOf(preferredGrinder) }
    var machineInput by remember { mutableStateOf(defaultMachineForMode) }
    var grinderTouched by remember { mutableStateOf(false) }
    var machineTouched by remember { mutableStateOf(false) }
    LaunchedEffect(preferredGrinder) {
        if (!grinderTouched && grinderInput.isBlank() && preferredGrinder.isNotBlank()) {
            grinderInput = preferredGrinder
        }
    }
    LaunchedEffect(isEspressoMode) {
        machineTouched = false
        machineInput = if (isEspressoMode) preferredMachine else state.brewType.displayName
    }
    LaunchedEffect(defaultMachineForMode) {
        if (!machineTouched) {
            machineInput = defaultMachineForMode
        }
    }
    var waterTempInput by remember { mutableStateOf("") }

    var newCoffeeName by remember { mutableStateOf("") }
    var newCoffeeRoaster by remember { mutableStateOf("") }
    var newCoffeeOriginCountry by remember { mutableStateOf("") }
    var newCoffeeOriginZone by remember { mutableStateOf("") }
    var newCoffeeProcess by remember { mutableStateOf("") }
    var newCoffeeVariety by remember { mutableStateOf("") }

    val matchedExistingCoffee = remember(allCoffees, newCoffeeRoaster, newCoffeeName, newCoffeeOriginCountry) {
        if (newCoffeeName.isBlank()) {
            null
        } else {
            allCoffees.firstOrNull { cwr ->
                CoffeeMatchingUtils.isSameCoffee(
                    roasterA = cwr.coffee.roaster,
                    nameA = cwr.coffee.name,
                    originA = CoffeeMatchingUtils.effectiveOrigin(cwr.coffee),
                    roasterB = newCoffeeRoaster,
                    nameB = newCoffeeName,
                    originB = newCoffeeOriginCountry,
                    countryA = cwr.coffee.originCountry,
                    zoneA = cwr.coffee.region,
                    countryB = newCoffeeOriginCountry
                )
            }
        }
    }

    var lastAutoSwitchedMatchKey by remember { mutableStateOf<String?>(null) }
    val currentTypedMatchKey = matchedExistingCoffee?.let {
        "${it.coffee.id}|${CoffeeMatchingUtils.normalizeMatchToken(newCoffeeRoaster)}|${CoffeeMatchingUtils.normalizeMatchToken(newCoffeeName)}"
    }
    LaunchedEffect(currentTypedMatchKey) {
        if (currentTypedMatchKey != null && currentTypedMatchKey != lastAutoSwitchedMatchKey) {
            lastAutoSwitchedMatchKey = currentTypedMatchKey
            selectedCoffee = matchedExistingCoffee
            selectedSaveMode = StopwatchSaveMode.ADD_RECIPE_TO_COFFEE
        } else if (currentTypedMatchKey == null) {
            lastAutoSwitchedMatchKey = null
        }
    }

    val contextGrinder: String
    val contextCoffeeKey: String
    val contextCoffeeName: String
    when (selectedSaveMode) {
        StopwatchSaveMode.UPDATE_EXISTING -> {
            val chosenCoffee = selectedRecipeChoice?.let { ch -> allCoffees.find { it.coffee.id == ch.coffeeId } }
            val chosenRecipe = selectedRecipeChoice?.let { ch -> chosenCoffee?.recipes?.find { it.id == ch.recipeId } }
            contextGrinder = chosenRecipe?.grinder?.trim()?.takeIf { it.isNotBlank() } ?: preferredGrinder.trim()
            contextCoffeeKey = chosenCoffee?.coffee?.id.orEmpty()
            contextCoffeeName = chosenCoffee?.coffee?.let {
                formatStopwatchCoffeeDisplayName(it.roaster, it.name)
            }.orEmpty()
        }
        StopwatchSaveMode.ADD_RECIPE_TO_COFFEE -> {
            contextGrinder = grinderInput.trim().ifBlank { preferredGrinder.trim() }
            contextCoffeeKey = selectedCoffee?.coffee?.id.orEmpty()
            contextCoffeeName = selectedCoffee?.coffee?.let {
                formatStopwatchCoffeeDisplayName(it.roaster, it.name)
            }.orEmpty()
        }
        StopwatchSaveMode.ADD_NEW_COFFEE -> {
            contextGrinder = grinderInput.trim().ifBlank { preferredGrinder.trim() }
            val normRoaster = CoffeeMatchingUtils.normalizeMatchToken(newCoffeeRoaster)
            val normName = CoffeeMatchingUtils.normalizeMatchToken(newCoffeeName)
            contextCoffeeKey = matchedExistingCoffee?.coffee?.id
                ?: if (normName.isNotBlank()) "new:$normRoaster|$normName" else ""
            contextCoffeeName = formatStopwatchCoffeeDisplayName(newCoffeeRoaster, newCoffeeName)
        }
    }
    LaunchedEffect(contextGrinder, contextCoffeeKey, contextCoffeeName) {
        onUpdateShotContext(contextGrinder, contextCoffeeKey, contextCoffeeName)
    }

    val totalRoundedSec = ((state.elapsedMs + 500L) / 1000L).toInt().coerceAtLeast(0)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CoffeeBorder)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SAVE BREW TO DATABASE",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeePrimary,
                    letterSpacing = 0.6.sp,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                StopwatchSaveModeDropdown(
                    selectedSaveMode = selectedSaveMode,
                    onSelectMode = { selectedSaveMode = it }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            when (selectedSaveMode) {
                StopwatchSaveMode.UPDATE_EXISTING -> StopwatchUpdateRecipeForm(
                    recipeChoices = recipeChoices,
                    selectedRecipeChoice = selectedRecipeChoice,
                    expanded = recipeDropdownExpanded,
                    isEspressoMode = isEspressoMode,
                    onExpandedChange = { recipeDropdownExpanded = it },
                    onSelectChoice = { selectedRecipeChoice = it }
                )

                StopwatchSaveMode.ADD_RECIPE_TO_COFFEE -> StopwatchExistingCoffeeForm(
                    allCoffees = allCoffees,
                    selectedCoffee = selectedCoffee,
                    matchedExistingCoffee = matchedExistingCoffee,
                    expanded = coffeeDropdownExpanded,
                    isEspressoMode = isEspressoMode,
                    brewDisplayName = state.brewType.displayName,
                    grinderInput = grinderInput,
                    machineInput = machineInput,
                    onExpandedChange = { coffeeDropdownExpanded = it },
                    onSelectCoffee = { selectedCoffee = it },
                    onGrinderChange = {
                        grinderTouched = true
                        grinderInput = it
                    },
                    onMachineChange = {
                        machineTouched = true
                        machineInput = it
                    },
                    rememberedGrinders = rememberedGrinders,
                    rememberedMachines = rememberedMachines,
                    preferredGrinder = preferredGrinder,
                    preferredMachine = preferredMachine,
                    onRemoveRememberedGrinder = onRemoveRememberedGrinder,
                    onRemoveRememberedMachine = onRemoveRememberedMachine
                )

                StopwatchSaveMode.ADD_NEW_COFFEE -> StopwatchNewCoffeeForm(
                    isEspressoMode = isEspressoMode,
                    brewDisplayName = state.brewType.displayName,
                    roaster = newCoffeeRoaster,
                    coffeeName = newCoffeeName,
                    originCountry = newCoffeeOriginCountry,
                    process = newCoffeeProcess,
                    grinder = grinderInput,
                    machine = machineInput,
                    matchedExistingCoffee = matchedExistingCoffee,
                    onRoasterChange = { newCoffeeRoaster = it },
                    onCoffeeNameChange = { newCoffeeName = it },
                    onOriginChange = { newCoffeeOriginCountry = it },
                    onProcessChange = { newCoffeeProcess = it },
                    onGrinderChange = {
                        grinderTouched = true
                        grinderInput = it
                    },
                    onMachineChange = {
                        machineTouched = true
                        machineInput = it
                    },
                    rememberedGrinders = rememberedGrinders,
                    rememberedMachines = rememberedMachines,
                    preferredGrinder = preferredGrinder,
                    preferredMachine = preferredMachine,
                    onRemoveRememberedGrinder = onRemoveRememberedGrinder,
                    onRemoveRememberedMachine = onRemoveRememberedMachine
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (selectedSaveMode == StopwatchSaveMode.UPDATE_EXISTING) {
                WaterPpmInputSection(
                    waterPpm = state.waterPpm,
                    isEspresso = isEspressoMode,
                    onValueChange = onUpdateWaterPpm,
                    fieldTestTag = "input_stopwatch_water_ppm",
                    hintTestTag = "hint_stopwatch_water_ppm",
                    infoTestTag = "info_stopwatch_water_ppm",
                    compact = true
                )
            } else {
                StopwatchTempAndWaterRow(
                    waterTemp = waterTempInput,
                    onWaterTempChange = { waterTempInput = it },
                    waterPpm = state.waterPpm,
                    isEspresso = isEspressoMode,
                    onWaterPpmChange = onUpdateWaterPpm
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            StopwatchSaveActionsArea(
                state = state,
                selectedSaveMode = selectedSaveMode,
                selectedRecipeChoice = selectedRecipeChoice,
                hasSelectedExistingCoffee = selectedCoffee != null,
                newCoffeeNameBlank = newCoffeeName.isBlank(),
                isSaving = isSaving,
                totalRoundedSec = totalRoundedSec,
                onOpenShotHistoryPicker = onOpenShotHistoryPicker,
                onCopyLog = onCopyLog,
                onPrimaryApplyExisting = {
                    selectedRecipeChoice?.let { target ->
                        onApplyToRecipe(target.coffeeId, target.recipeId, totalRoundedSec)
                    }
                },
                onPrimaryAddRecipeOnCoffee = {
                    selectedCoffee?.let { target ->
                        val isMatchedPrompt = matchedExistingCoffee?.coffee?.id == target.coffee.id
                        onSaveAsNewRecipe(
                            target.coffee.id,
                            grinderInput,
                            machineInput,
                            waterTempInput,
                            if (isMatchedPrompt) newCoffeeOriginCountry else "",
                            if (isMatchedPrompt) newCoffeeProcess else "",
                            isMatchedPrompt,
                            totalRoundedSec
                        )
                    }
                },
                onPrimaryAddNewCoffee = {
                    onSaveAsNewCoffeeWithRecipe(
                        newCoffeeRoaster,
                        newCoffeeName,
                        newCoffeeOriginCountry,
                        newCoffeeOriginZone,
                        newCoffeeProcess,
                        newCoffeeVariety,
                        grinderInput,
                        machineInput,
                        waterTempInput,
                        totalRoundedSec
                    )
                }
            )
        }
    }
}
