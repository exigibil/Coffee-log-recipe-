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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.BrewStopwatchState
import com.example.ui.components.EquipmentDropdownBadge
import com.example.ui.components.EquipmentQuickChipsRow
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

internal enum class StopwatchSaveMode(val label: String) {
    UPDATE_EXISTING("Update Recipe"),
    ADD_RECIPE_TO_COFFEE("+ Recipe on Coffee"),
    ADD_NEW_COFFEE("+ New Coffee")
}

internal data class StopwatchUpdateTarget(
    val coffeeId: String,
    val recipeId: String,
    val label: String,
    val hasMatchingTypeRecipe: Boolean
)

@Composable
internal fun StopwatchDestinationModeRow(
    selectedSaveMode: StopwatchSaveMode,
    onSelectMode: (StopwatchSaveMode) -> Unit
) {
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
                    .clickable { onSelectMode(dest) }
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
}

@Composable
internal fun StopwatchAlreadyInLogHint(
    coffeeName: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(CoffeePrimary.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
            .border(1.dp, CoffeePrimary.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .testTag("hint_coffee_already_in_log"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Info,
            contentDescription = null,
            tint = CoffeePrimary,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "Already in your log, saving adds a recipe ($coffeeName)",
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = CoffeePrimary
        )
    }
}

@Composable
internal fun StopwatchUpdateRecipeForm(
    recipeChoices: List<StopwatchUpdateTarget>,
    selectedRecipeChoice: StopwatchUpdateTarget?,
    expanded: Boolean,
    isEspressoMode: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelectChoice: (StopwatchUpdateTarget) -> Unit
) {
    if (recipeChoices.isEmpty()) {
        Text(
            text = "No existing coffees yet. Switch to \"+ New Coffee\" to save this brew!",
            fontSize = 11.sp,
            color = CoffeeTextMuted
        )
        return
    }
    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CoffeeSurfaceVariant, RoundedCornerShape(8.dp))
                .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                .clickable { onExpandedChange(true) }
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
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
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
                        onSelectChoice(choice)
                        onExpandedChange(false)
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

@Composable
internal fun StopwatchExistingCoffeeForm(
    allCoffees: List<CoffeeWithRecipes>,
    selectedCoffee: CoffeeWithRecipes?,
    matchedExistingCoffee: CoffeeWithRecipes?,
    expanded: Boolean,
    isEspressoMode: Boolean,
    brewDisplayName: String,
    grinderInput: String,
    machineInput: String,
    waterTempInput: String,
    onExpandedChange: (Boolean) -> Unit,
    onSelectCoffee: (CoffeeWithRecipes) -> Unit,
    onGrinderChange: (String) -> Unit,
    onMachineChange: (String) -> Unit,
    onWaterTempChange: (String) -> Unit,
    rememberedGrinders: List<String> = emptyList(),
    rememberedMachines: List<String> = emptyList(),
    preferredGrinder: String = "",
    preferredMachine: String = "",
    onRemoveRememberedGrinder: (String) -> Unit = {},
    onRemoveRememberedMachine: (String) -> Unit = {}
) {
    if (allCoffees.isEmpty()) {
        Text(
            text = "No existing coffees found. Use \"+ New Coffee\" instead.",
            fontSize = 11.sp,
            color = CoffeeTextMuted
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CoffeeSurfaceVariant, RoundedCornerShape(8.dp))
                    .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                    .clickable { onExpandedChange(true) }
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
                expanded = expanded,
                onDismissRequest = { onExpandedChange(false) },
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
                            onSelectCoffee(cwr)
                            onExpandedChange(false)
                        }
                    )
                }
            }
        }

        if (matchedExistingCoffee != null && matchedExistingCoffee.coffee.id == selectedCoffee?.coffee?.id) {
            StopwatchAlreadyInLogHint(coffeeName = matchedExistingCoffee.coffee.name)
        }

        StopwatchEquipmentPairRow(
            isEspressoMode = isEspressoMode,
            brewDisplayName = brewDisplayName,
            grinder = grinderInput,
            machine = machineInput,
            rememberedGrinders = rememberedGrinders,
            rememberedMachines = rememberedMachines,
            preferredGrinder = preferredGrinder,
            preferredMachine = preferredMachine,
            onGrinderChange = onGrinderChange,
            onMachineChange = onMachineChange,
            onRemoveGrinder = onRemoveRememberedGrinder,
            onRemoveMachine = onRemoveRememberedMachine,
            grinderFieldTag = "input_stopwatch_recipe_grinder",
            machineFieldTag = "input_stopwatch_recipe_machine",
            tagPrefix = "stopwatch_recipe"
        )

        StopwatchCompactTextField(
            value = waterTempInput,
            onValueChange = onWaterTempChange,
            label = "Temp (°C)",
            placeholder = "93",
            modifier = Modifier.fillMaxWidth(0.5f),
            fieldTestTag = "input_stopwatch_recipe_temp"
        )
    }
}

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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StopwatchCompactTextField(
                value = roaster,
                onValueChange = onRoasterChange,
                label = "Roaster",
                placeholder = "e.g. Dropshot",
                modifier = Modifier.weight(1f),
                fieldTestTag = "input_stopwatch_new_coffee_roaster"
            )
            StopwatchCompactTextField(
                value = coffeeName,
                onValueChange = onCoffeeNameChange,
                label = "Coffee Name *",
                placeholder = "e.g. Ethiopia Guji",
                modifier = Modifier.weight(1.2f),
                fieldTestTag = "input_stopwatch_new_coffee_name"
            )
        }
        if (matchedExistingCoffee != null) {
            StopwatchAlreadyInLogHint(coffeeName = matchedExistingCoffee.coffee.name)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StopwatchCompactTextField(
                value = originCountry,
                onValueChange = onOriginChange,
                label = "Origin",
                placeholder = "Ethiopia",
                modifier = Modifier.weight(1f),
                fieldTestTag = "input_stopwatch_new_coffee_origin"
            )
            StopwatchCompactTextField(
                value = process,
                onValueChange = onProcessChange,
                label = "Process",
                placeholder = "Washed",
                modifier = Modifier.weight(1f),
                fieldTestTag = "input_stopwatch_new_coffee_process"
            )
        }
        StopwatchEquipmentPairRow(
            isEspressoMode = isEspressoMode,
            brewDisplayName = brewDisplayName,
            grinder = grinder,
            machine = machine,
            rememberedGrinders = rememberedGrinders,
            rememberedMachines = rememberedMachines,
            preferredGrinder = preferredGrinder,
            preferredMachine = preferredMachine,
            onGrinderChange = onGrinderChange,
            onMachineChange = onMachineChange,
            onRemoveGrinder = onRemoveRememberedGrinder,
            onRemoveMachine = onRemoveRememberedMachine,
            grinderFieldTag = "input_stopwatch_new_coffee_grinder",
            machineFieldTag = "input_stopwatch_new_coffee_machine",
            tagPrefix = "stopwatch_new_coffee"
        )
    }
}

@Composable
private fun StopwatchEquipmentPairRow(
    isEspressoMode: Boolean,
    brewDisplayName: String,
    grinder: String,
    machine: String,
    rememberedGrinders: List<String>,
    rememberedMachines: List<String>,
    preferredGrinder: String,
    preferredMachine: String,
    onGrinderChange: (String) -> Unit,
    onMachineChange: (String) -> Unit,
    grinderFieldTag: String,
    machineFieldTag: String,
    tagPrefix: String,
    onRemoveGrinder: (String) -> Unit = {},
    onRemoveMachine: (String) -> Unit = {}
) {
    val handleRemoveGrinder: (String) -> Unit = { removed ->
        if (grinder.trim().equals(removed, ignoreCase = true)) {
            onGrinderChange("")
        }
        onRemoveGrinder(removed)
    }
    val handleRemoveMachine: (String) -> Unit = { removed ->
        if (machine.trim().equals(removed, ignoreCase = true)) {
            onMachineChange("")
        }
        onRemoveMachine(removed)
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Grinder",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CoffeeTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    EquipmentDropdownBadge(
                        options = rememberedGrinders,
                        currentValue = grinder,
                        preferredValue = preferredGrinder,
                        onSelect = onGrinderChange,
                        onRemove = handleRemoveGrinder,
                        buttonTestTag = "btn_pick_${tagPrefix}_grinder",
                        optionTestTagPrefix = "option_${tagPrefix}_grinder",
                        contentDescription = "Select saved grinder"
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                OutlinedTextField(
                    value = grinder,
                    onValueChange = onGrinderChange,
                    singleLine = true,
                    placeholder = { Text("e.g. Comandante", fontSize = 12.sp, color = CoffeeTextMuted) },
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
                        .testTag(grinderFieldTag)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isEspressoMode) "Machine" else "Brewer / Water",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CoffeeTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    EquipmentDropdownBadge(
                        options = rememberedMachines,
                        currentValue = machine,
                        preferredValue = preferredMachine,
                        onSelect = onMachineChange,
                        onRemove = handleRemoveMachine,
                        buttonTestTag = "btn_pick_${tagPrefix}_machine",
                        optionTestTagPrefix = "option_${tagPrefix}_machine",
                        contentDescription = "Select saved machine"
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                OutlinedTextField(
                    value = machine,
                    onValueChange = onMachineChange,
                    singleLine = true,
                    placeholder = { Text(brewDisplayName, fontSize = 12.sp, color = CoffeeTextMuted) },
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
                        .testTag(machineFieldTag)
                )
            }
        }
        EquipmentQuickChipsRow(
            options = rememberedGrinders.take(4),
            selectedValue = grinder,
            onSelect = onGrinderChange,
            onRemove = handleRemoveGrinder,
            chipTagPrefix = "chip_${tagPrefix}_grinder",
            label = if (rememberedGrinders.isNotEmpty()) "Quick pick grinder" else null
        )
        EquipmentQuickChipsRow(
            options = rememberedMachines.take(4),
            selectedValue = machine,
            onSelect = onMachineChange,
            onRemove = handleRemoveMachine,
            chipTagPrefix = "chip_${tagPrefix}_machine",
            label = if (rememberedMachines.isNotEmpty()) "Quick pick machine" else null
        )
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onOpenShotHistoryPicker,
                enabled = !isSaving,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("btn_add_from_history"),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                border = BorderStroke(1.dp, CoffeeBorder)
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "Add from history",
                    color = CoffeeText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedButton(
                onClick = onCopyLog,
                enabled = state.elapsedMs > 0L || state.pourSplits.isNotEmpty() || state.espressoShots.isNotEmpty(),
                modifier = Modifier
                    .weight(0.85f)
                    .heightIn(min = 48.dp)
                    .testTag("btn_stopwatch_copy"),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                border = BorderStroke(1.dp, CoffeeBorder)
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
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
                            .heightIn(min = 48.dp)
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
                        .heightIn(min = 48.dp)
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
                        .heightIn(min = 48.dp)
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

@Composable
internal fun StopwatchCompactTextField(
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
