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
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.repository.CoffeeMatchingUtils
import com.example.ui.BrewStopwatchState
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.util.TempDisplayUnit
import com.example.util.TempUnitHelper

@Composable
internal fun StopwatchSaveSection(
    state: BrewStopwatchState,
    allCoffees: List<CoffeeWithRecipes>,
    isSaving: Boolean,
    onCopyLog: () -> Unit,
    onApplyToRecipe: (
        coffeeId: String,
        recipeId: String,
        grinder: String,
        machine: String,
        waterTemp: String,
        waterPpm: String,
        totalSec: Int
    ) -> Unit,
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
    onUpdateWaterTemp: (String) -> Unit = {},
    onUpdateWaterPpm: (String) -> Unit = {},
    onUpdateShotContext: (grinder: String, coffeeKey: String, coffeeName: String) -> Unit = { _, _, _ -> }
) {
    val isEspressoMode = state.brewType.isEspresso
    var selectedSaveMode by remember { mutableStateOf(StopwatchSaveMode.ADD_NEW_COFFEE) }

    var selectedUpdateCoffeeId by remember { mutableStateOf<String?>(null) }
    val selectedUpdateCoffee = remember(allCoffees, selectedUpdateCoffeeId, isEspressoMode) {
        selectedUpdateCoffeeId?.let { id -> allCoffees.firstOrNull { it.coffee.id == id } }
            ?: allCoffees.firstOrNull { cwr ->
                if (isEspressoMode) cwr.recipes.any { !it.isBrewRecipe() }
                else cwr.recipes.any { it.isBrewRecipe() }
            }
            ?: allCoffees.firstOrNull()
    }
    val matchingUpdateRecipes = remember(selectedUpdateCoffee, isEspressoMode) {
        val cwr = selectedUpdateCoffee ?: return@remember emptyList()
        if (isEspressoMode) cwr.recipes.filter { !it.isBrewRecipe() }
        else cwr.recipes.filter { it.isBrewRecipe() }
    }
    var selectedUpdateRecipeId by remember(selectedUpdateCoffee?.coffee?.id, isEspressoMode) {
        mutableStateOf<String?>(null)
    }
    val selectedUpdateRecipe = remember(matchingUpdateRecipes, selectedUpdateRecipeId) {
        selectedUpdateRecipeId?.let { id -> matchingUpdateRecipes.firstOrNull { it.id == id } }
            ?: matchingUpdateRecipes.firstOrNull()
    }
    val selectedRecipeChoice = remember(selectedUpdateCoffee, selectedUpdateRecipe, isEspressoMode) {
        val cwr = selectedUpdateCoffee ?: return@remember null
        val rec = selectedUpdateRecipe ?: return@remember null
        val coffeeTitle = formatStopwatchCoffeeDisplayName(cwr.coffee.roaster, cwr.coffee.name)
        val detail = buildRecipeTargetDetailLabel(rec, isEspressoMode)
        StopwatchUpdateTarget(
            coffeeId = cwr.coffee.id,
            recipeId = rec.id,
            label = "$coffeeTitle ($detail)",
            coffeeTitle = coffeeTitle,
            detailLabel = detail,
            hasMatchingTypeRecipe = true
        )
    }

    var updateCoffeeDropdownExpanded by remember { mutableStateOf(false) }
    var recipeDropdownExpanded by remember { mutableStateOf(false) }

    var selectedCoffeeId by remember { mutableStateOf<String?>(null) }
    val selectedCoffee = remember(allCoffees, selectedCoffeeId) {
        selectedCoffeeId?.let { id -> allCoffees.firstOrNull { it.coffee.id == id } }
            ?: allCoffees.firstOrNull()
    }
    var coffeeDropdownExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(pendingSyncCoffeeKey, allCoffees) {
        val syncId = pendingSyncCoffeeKey
        if (!syncId.isNullOrBlank()) {
            if (allCoffees.any { it.coffee.id == syncId }) {
                selectedUpdateCoffeeId = syncId
                selectedCoffeeId = syncId
                selectedUpdateRecipeId = null
            }
            onPendingSyncHandled()
        }
    }

    val defaultMachineForMode = if (isEspressoMode) preferredMachine else state.brewType.displayName
    var grinderInput by remember { mutableStateOf(preferredGrinder) }
    var machineInput by remember { mutableStateOf(defaultMachineForMode) }
    var grinderTouched by remember { mutableStateOf(false) }
    var machineTouched by remember { mutableStateOf(false) }
    var waterTempInput by remember { mutableStateOf(state.waterTemp) }
    LaunchedEffect(state.waterTemp) {
        if (state.waterTemp != waterTempInput) {
            waterTempInput = state.waterTemp
        }
    }
    var saveValidationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(preferredGrinder) {
        if (!grinderTouched && grinderInput.isBlank() && preferredGrinder.isNotBlank() &&
            selectedSaveMode != StopwatchSaveMode.UPDATE_EXISTING
        ) {
            grinderInput = preferredGrinder
        }
    }
    LaunchedEffect(isEspressoMode) {
        machineTouched = false
        if (selectedSaveMode != StopwatchSaveMode.UPDATE_EXISTING) {
            machineInput = if (isEspressoMode) preferredMachine else state.brewType.displayName
        }
    }
    LaunchedEffect(defaultMachineForMode) {
        if (!machineTouched && selectedSaveMode != StopwatchSaveMode.UPDATE_EXISTING) {
            machineInput = defaultMachineForMode
        }
    }

    var lastPrefilledRecipeId by remember { mutableStateOf<String?>(null) }
    val activeUpdatePrefillId = if (selectedSaveMode == StopwatchSaveMode.UPDATE_EXISTING) {
        selectedUpdateRecipe?.id
    } else null
    LaunchedEffect(activeUpdatePrefillId) {
        val rec = if (activeUpdatePrefillId != null) selectedUpdateRecipe else null
        if (rec != null && rec.id != lastPrefilledRecipeId) {
            lastPrefilledRecipeId = rec.id
            grinderInput = rec.grinder
            machineInput = rec.machine
            val prefilledTemp = TempUnitHelper.formatEditableValue(rec.waterTemp, TempDisplayUnit.CELSIUS)
            waterTempInput = prefilledTemp
            onUpdateWaterTemp(prefilledTemp)
            if (rec.waterPpm.isNotBlank() && state.waterPpm.isBlank()) {
                onUpdateWaterPpm(rec.waterPpm)
            }
        } else if (activeUpdatePrefillId == null && lastPrefilledRecipeId != null) {
            lastPrefilledRecipeId = null
            if (!grinderTouched) grinderInput = preferredGrinder
            if (!machineTouched) machineInput = defaultMachineForMode
        }
    }

    LaunchedEffect(waterTempInput, state.waterPpm, selectedSaveMode, selectedUpdateCoffeeId, selectedUpdateRecipeId) {
        saveValidationError = null
    }

    var newCoffeeName by remember { mutableStateOf("") }
    var newCoffeeRoaster by remember { mutableStateOf("") }
    var newCoffeeOriginCountry by remember { mutableStateOf("") }
    var newCoffeeOriginZone by remember { mutableStateOf("") }
    var newCoffeeProcess by remember { mutableStateOf("") }
    var newCoffeeVariety by remember { mutableStateOf("") }

    var lastSyncedOrigin by remember { mutableStateOf("") }
    var lastSyncedProcess by remember { mutableStateOf("") }
    var lastSyncedVariety by remember { mutableStateOf("") }
    var lastSyncedName by remember { mutableStateOf("") }
    var lastSyncedRoaster by remember { mutableStateOf("") }

    val pickedKpiCoffee = remember(allCoffees, state.activeCoffeeKey) {
        state.activeCoffeeKey.takeIf { it.isNotBlank() }?.let { key ->
            allCoffees.firstOrNull { it.coffee.id == key }?.coffee
        }
    }
    LaunchedEffect(state.espressoOrigin, state.espressoProcess, state.espressoVariety, state.activeCoffeeName, pickedKpiCoffee?.id) {
        val rawOrigin = state.espressoOrigin.trim()
        if (rawOrigin != lastSyncedOrigin) {
            val (prevC, prevZ) = splitKpiOriginToCountryAndZone(lastSyncedOrigin)
            val (nextC, nextZ) = splitKpiOriginToCountryAndZone(rawOrigin)
            if (newCoffeeOriginCountry.isBlank() || newCoffeeOriginCountry == prevC) newCoffeeOriginCountry = nextC
            if (newCoffeeOriginZone.isBlank() || newCoffeeOriginZone == prevZ) newCoffeeOriginZone = nextZ
            lastSyncedOrigin = rawOrigin
        }
        val rawProcess = state.espressoProcess.trim()
        if (rawProcess != lastSyncedProcess) {
            if (newCoffeeProcess.isBlank() || newCoffeeProcess == lastSyncedProcess) newCoffeeProcess = rawProcess
            lastSyncedProcess = rawProcess
        }
        val rawVariety = state.espressoVariety.trim()
        if (rawVariety != lastSyncedVariety) {
            if (newCoffeeVariety.isBlank() || newCoffeeVariety == lastSyncedVariety) newCoffeeVariety = rawVariety
            lastSyncedVariety = rawVariety
        }
        val (nextRoaster, nextName) = resolveKpiSyncedCoffeeIdentity(state.activeCoffeeName, pickedKpiCoffee)
        if (nextName != lastSyncedName || nextRoaster != lastSyncedRoaster) {
            if (newCoffeeName.isBlank() || newCoffeeName == lastSyncedName) newCoffeeName = nextName
            if (newCoffeeRoaster.isBlank() || newCoffeeRoaster == lastSyncedRoaster) newCoffeeRoaster = nextRoaster
            lastSyncedName = nextName
            lastSyncedRoaster = nextRoaster
        }
    }

    val matchedExistingCoffee = remember(allCoffees, newCoffeeRoaster, newCoffeeName, newCoffeeOriginCountry) {
        findMatchedStopwatchCoffee(allCoffees, newCoffeeRoaster, newCoffeeName, newCoffeeOriginCountry)
    }

    var lastAutoSwitchedMatchKey by remember { mutableStateOf<String?>(null) }
    val currentTypedMatchKey = matchedExistingCoffee?.let {
        "${it.coffee.id}|${CoffeeMatchingUtils.normalizeMatchToken(newCoffeeRoaster)}|${CoffeeMatchingUtils.normalizeMatchToken(newCoffeeName)}"
    }
    LaunchedEffect(currentTypedMatchKey) {
        if (currentTypedMatchKey != null && currentTypedMatchKey != lastAutoSwitchedMatchKey) {
            lastAutoSwitchedMatchKey = currentTypedMatchKey
            selectedCoffeeId = matchedExistingCoffee.coffee.id
            selectedSaveMode = StopwatchSaveMode.ADD_RECIPE_TO_COFFEE
        } else if (currentTypedMatchKey == null) {
            lastAutoSwitchedMatchKey = null
        }
    }

    val contextGrinder = when (selectedSaveMode) {
        StopwatchSaveMode.UPDATE_EXISTING -> grinderInput.trim()
            .ifBlank { selectedUpdateRecipe?.grinder?.trim().orEmpty() }
            .ifBlank { preferredGrinder.trim() }
        else -> grinderInput.trim().ifBlank { preferredGrinder.trim() }
    }
    LaunchedEffect(contextGrinder, state.activeCoffeeKey, state.activeCoffeeName) {
        if (state.activeGrinder != contextGrinder) {
            onUpdateShotContext(contextGrinder, state.activeCoffeeKey, state.activeCoffeeName)
        }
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
                    allCoffees = allCoffees,
                    selectedCoffee = selectedUpdateCoffee,
                    selectedRecipeChoice = selectedRecipeChoice,
                    matchingRecipes = matchingUpdateRecipes,
                    coffeeExpanded = updateCoffeeDropdownExpanded,
                    recipeExpanded = recipeDropdownExpanded,
                    isEspressoMode = isEspressoMode,
                    brewDisplayName = state.brewType.displayName,
                    grinderInput = grinderInput,
                    machineInput = machineInput,
                    onCoffeeExpandedChange = { updateCoffeeDropdownExpanded = it },
                    onRecipeExpandedChange = { recipeDropdownExpanded = it },
                    onSelectCoffee = { cwr ->
                        selectedUpdateCoffeeId = cwr.coffee.id
                        selectedUpdateRecipeId = null
                    },
                    onSelectChoice = { choice ->
                        selectedUpdateCoffeeId = choice.coffeeId
                        selectedUpdateRecipeId = choice.recipeId
                    },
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
                    preferredMachine = preferredMachine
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
                    onSelectCoffee = { selectedCoffeeId = it.coffee.id },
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

            StopwatchTempAndWaterRow(
                waterTemp = waterTempInput,
                onWaterTempChange = {
                    waterTempInput = it
                    onUpdateWaterTemp(it)
                },
                waterPpm = state.waterPpm,
                isEspresso = isEspressoMode,
                onWaterPpmChange = onUpdateWaterPpm
            )

            Spacer(modifier = Modifier.height(8.dp))

            StopwatchSaveActionsArea(
                state = state,
                selectedSaveMode = selectedSaveMode,
                selectedRecipeChoice = selectedRecipeChoice,
                hasSelectedExistingCoffee = selectedCoffee != null,
                newCoffeeNameBlank = newCoffeeName.isBlank(),
                isSaving = isSaving,
                totalRoundedSec = totalRoundedSec,
                validationError = saveValidationError,
                onOpenShotHistoryPicker = onOpenShotHistoryPicker,
                onCopyLog = onCopyLog,
                onPrimaryApplyExisting = {
                    val target = selectedRecipeChoice
                    if (target == null || !target.hasMatchingTypeRecipe || target.recipeId.isBlank()) {
                        saveValidationError = "Select an existing coffee and recipe to update."
                        return@StopwatchSaveActionsArea
                    }
                    val err = validateBrewTempAndPpm(waterTempInput, state.waterPpm)
                    if (err != null) {
                        saveValidationError = err
                        return@StopwatchSaveActionsArea
                    }
                    onApplyToRecipe(
                        target.coffeeId,
                        target.recipeId,
                        grinderInput,
                        machineInput,
                        waterTempInput,
                        state.waterPpm,
                        totalRoundedSec
                    )
                },
                onPrimaryAddRecipeOnCoffee = {
                    val target = selectedCoffee ?: return@StopwatchSaveActionsArea
                    val err = validateBrewTempAndPpm(waterTempInput, state.waterPpm)
                    if (err != null) {
                        saveValidationError = err
                        return@StopwatchSaveActionsArea
                    }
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
                },
                onPrimaryAddNewCoffee = {
                    val err = validateBrewTempAndPpm(waterTempInput, state.waterPpm)
                    if (err != null) {
                        saveValidationError = err
                        return@StopwatchSaveActionsArea
                    }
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
