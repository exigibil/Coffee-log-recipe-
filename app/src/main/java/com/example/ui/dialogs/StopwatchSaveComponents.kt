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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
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
import com.example.ui.components.EquipmentDropdownBadge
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
import com.example.util.WaterPpmGuide
import com.example.util.WaterPpmHelper
import com.example.util.WaterPpmStatus

internal enum class StopwatchSaveMode(val label: String, val subtitle: String) {
    UPDATE_EXISTING("Update Recipe", "Overwrite timing & grind on a recipe"),
    ADD_RECIPE_TO_COFFEE("+ Recipe on Coffee", "Add a new recipe to an existing coffee"),
    ADD_NEW_COFFEE("+ New Coffee", "Create a new coffee and recipe")
}

internal data class StopwatchUpdateTarget(
    val coffeeId: String,
    val recipeId: String,
    val label: String,
    val coffeeTitle: String,
    val detailLabel: String,
    val hasMatchingTypeRecipe: Boolean
)

@Composable
internal fun StopwatchSaveModeDropdown(
    selectedSaveMode: StopwatchSaveMode,
    onSelectMode: (StopwatchSaveMode) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .heightIn(min = 38.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(CoffeePrimary.copy(alpha = 0.14f))
                .border(1.dp, CoffeePrimary.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                .clickable { expanded = true }
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("dropdown_save_mode"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = selectedSaveMode.label,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeePrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = "Choose save action",
                tint = CoffeePrimary,
                modifier = Modifier.size(16.dp)
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .widthIn(min = 210.dp, max = 260.dp)
                .background(CoffeeSurfaceVariant)
        ) {
            StopwatchSaveMode.entries.forEachIndexed { idx, dest ->
                val chosen = selectedSaveMode == dest
                val tag = when (dest) {
                    StopwatchSaveMode.UPDATE_EXISTING -> "btn_save_mode_update_recipe"
                    StopwatchSaveMode.ADD_RECIPE_TO_COFFEE -> "btn_save_mode_new_recipe"
                    StopwatchSaveMode.ADD_NEW_COFFEE -> "btn_save_mode_new_coffee"
                }
                if (idx > 0) {
                    HorizontalDivider(color = CoffeeBorder.copy(alpha = 0.45f))
                }
                DropdownMenuItem(
                    text = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = dest.label,
                                    fontSize = 12.sp,
                                    fontWeight = if (chosen) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (chosen) CoffeePrimary else CoffeeText,
                                    maxLines = 1
                                )
                                Text(
                                    text = dest.subtitle,
                                    fontSize = 10.sp,
                                    color = CoffeeTextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (chosen) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = CoffeePrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelectMode(dest)
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag(tag)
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
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .testTag("hint_coffee_already_in_log"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Info,
            contentDescription = null,
            tint = CoffeePrimary,
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "Already in your log, saving adds a recipe ($coffeeName)",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = CoffeePrimary
        )
    }
}

@Composable
private fun CompactPickerSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .heightIn(min = 32.dp)
            .background(CoffeeSurface, RoundedCornerShape(6.dp))
            .border(1.dp, CoffeeBorder, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            tint = CoffeeTextMuted,
            modifier = Modifier.size(13.dp)
        )
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 11.sp,
                    color = CoffeeTextMuted,
                    maxLines = 1
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(fontSize = 11.sp, color = CoffeeText),
                cursorBrush = SolidColor(CoffeePrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(testTag)
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Clear filter",
                tint = CoffeeTextMuted,
                modifier = Modifier
                    .size(14.dp)
                    .clickable { onQueryChange("") }
            )
        }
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
    var filterQuery by remember(expanded) { mutableStateOf("") }
    val filteredChoices = remember(recipeChoices, filterQuery) {
        val q = filterQuery.trim()
        if (q.isBlank()) recipeChoices
        else recipeChoices.filter {
            it.coffeeTitle.contains(q, ignoreCase = true) ||
                it.detailLabel.contains(q, ignoreCase = true)
        }
    }

    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(CoffeeSurfaceVariant)
                .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                .clickable { onExpandedChange(true) }
                .padding(horizontal = 10.dp, vertical = 7.dp)
                .testTag("dropdown_stopwatch_update_target"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = selectedRecipeChoice?.coffeeTitle ?: "Select coffee…",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CoffeeText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (selectedRecipeChoice != null) {
                    Text(
                        text = selectedRecipeChoice.detailLabel,
                        fontSize = 10.sp,
                        color = if (selectedRecipeChoice.hasMatchingTypeRecipe) CoffeePrimary else CoffeeTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = "Choose recipe",
                tint = CoffeeTextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
            modifier = Modifier
                .widthIn(min = 240.dp, max = 300.dp)
                .heightIn(max = 215.dp)
                .background(CoffeeSurfaceVariant)
                .testTag("menu_stopwatch_update_target")
        ) {
            if (recipeChoices.size > 5) {
                CompactPickerSearchBar(
                    query = filterQuery,
                    onQueryChange = { filterQuery = it },
                    placeholder = "Filter coffee or grinder…",
                    testTag = "input_filter_update_target"
                )
                HorizontalDivider(color = CoffeeBorder.copy(alpha = 0.5f))
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 165.dp)
                    .verticalScroll(rememberScrollState())
                    .testTag("list_stopwatch_update_target")
            ) {
                if (filteredChoices.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "No matching coffee/recipe",
                            fontSize = 11.sp,
                            color = CoffeeTextMuted
                        )
                    }
                } else {
                    filteredChoices.forEachIndexed { idx, choice ->
                        val isSelected = selectedRecipeChoice?.coffeeId == choice.coffeeId &&
                            selectedRecipeChoice.recipeId == choice.recipeId
                        if (idx > 0) {
                            HorizontalDivider(color = CoffeeBorder.copy(alpha = 0.4f))
                        }
                        DropdownMenuItem(
                            text = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = choice.coffeeTitle,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                            color = if (isSelected) CoffeePrimary else CoffeeText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = choice.detailLabel,
                                            fontSize = 10.sp,
                                            color = if (choice.hasMatchingTypeRecipe) CoffeeTextSecondary else CoffeeTextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (isSelected) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = CoffeePrimary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            },
                            onClick = {
                                onSelectChoice(choice)
                                onExpandedChange(false)
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .background(
                                    if (isSelected) CoffeePrimary.copy(alpha = 0.1f)
                                    else CoffeeSurfaceVariant
                                )
                                .heightIn(min = 40.dp)
                        )
                    }
                }
            }
        }
    }
    if (selectedRecipeChoice?.hasMatchingTypeRecipe == false) {
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (isEspressoMode) {
                "No espresso recipe yet — applying adds a new Espresso recipe."
            } else {
                "No brew recipe yet — applying adds a new Brew recipe."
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
    onExpandedChange: (Boolean) -> Unit,
    onSelectCoffee: (CoffeeWithRecipes) -> Unit,
    onGrinderChange: (String) -> Unit,
    onMachineChange: (String) -> Unit,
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
    var filterQuery by remember(expanded) { mutableStateOf("") }
    val filteredCoffees = remember(allCoffees, filterQuery) {
        val q = filterQuery.trim()
        if (q.isBlank()) allCoffees
        else allCoffees.filter {
            it.coffee.roaster.contains(q, ignoreCase = true) ||
                it.coffee.name.contains(q, ignoreCase = true)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(CoffeeSurfaceVariant)
                    .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                    .clickable { onExpandedChange(true) }
                    .padding(horizontal = 10.dp, vertical = 7.dp)
                    .testTag("dropdown_stopwatch_existing_coffee"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val c = selectedCoffee?.coffee
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (c != null) formatStopwatchCoffeeDisplayName(c.roaster, c.name) else "Choose existing coffee…",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CoffeeText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (c != null) {
                        val sub = listOfNotNull(
                            c.origin.takeIf { it.isNotBlank() },
                            c.process.takeIf { it.isNotBlank() },
                            "${selectedCoffee.recipes.size} recipe${if (selectedCoffee.recipes.size == 1) "" else "s"}"
                        ).joinToString(" · ")
                        Text(
                            text = sub,
                            fontSize = 10.sp,
                            color = CoffeeTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "Select coffee",
                    tint = CoffeeTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { onExpandedChange(false) },
                modifier = Modifier
                    .widthIn(min = 240.dp, max = 300.dp)
                    .heightIn(max = 215.dp)
                    .background(CoffeeSurfaceVariant)
                    .testTag("menu_stopwatch_existing_coffee")
            ) {
                if (allCoffees.size > 5) {
                    CompactPickerSearchBar(
                        query = filterQuery,
                        onQueryChange = { filterQuery = it },
                        placeholder = "Filter coffee…",
                        testTag = "input_filter_existing_coffee"
                    )
                    HorizontalDivider(color = CoffeeBorder.copy(alpha = 0.5f))
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 165.dp)
                        .verticalScroll(rememberScrollState())
                        .testTag("list_stopwatch_existing_coffee")
                ) {
                    if (filteredCoffees.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "No matching coffee",
                                fontSize = 11.sp,
                                color = CoffeeTextMuted
                            )
                        }
                    } else {
                        filteredCoffees.forEachIndexed { idx, cwr ->
                            val isSelected = selectedCoffee?.coffee?.id == cwr.coffee.id
                            if (idx > 0) {
                                HorizontalDivider(color = CoffeeBorder.copy(alpha = 0.4f))
                            }
                            val sub = listOfNotNull(
                                cwr.coffee.origin.takeIf { it.isNotBlank() },
                                cwr.coffee.process.takeIf { it.isNotBlank() },
                                "${cwr.recipes.size} recipe${if (cwr.recipes.size == 1) "" else "s"}"
                            ).joinToString(" · ")
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = formatStopwatchCoffeeDisplayName(cwr.coffee.roaster, cwr.coffee.name),
                                                fontSize = 11.5.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                                color = if (isSelected) CoffeePrimary else CoffeeText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = sub,
                                                fontSize = 10.sp,
                                                color = CoffeeTextMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (isSelected) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = CoffeePrimary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                },
                                onClick = {
                                    onSelectCoffee(cwr)
                                    onExpandedChange(false)
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .background(
                                        if (isSelected) CoffeePrimary.copy(alpha = 0.1f)
                                        else CoffeeSurfaceVariant
                                    )
                                    .heightIn(min = 40.dp)
                            )
                        }
                    }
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
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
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
            horizontalArrangement = Arrangement.spacedBy(6.dp)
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
    @Suppress("UNUSED_PARAMETER") onRemoveGrinder: (String) -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onRemoveMachine: (String) -> Unit = {}
) {
    val grinderOptions = remember(preferredGrinder, rememberedGrinders) {
        buildList {
            val pref = preferredGrinder.trim()
            if (pref.isNotBlank()) add(pref)
            rememberedGrinders.forEach { item ->
                val clean = item.trim()
                if (clean.isNotBlank() && none { it.equals(clean, ignoreCase = true) }) {
                    add(clean)
                }
            }
        }
    }
    val machineOptions = remember(preferredMachine, rememberedMachines) {
        buildList {
            val pref = preferredMachine.trim()
            if (pref.isNotBlank()) add(pref)
            rememberedMachines.forEach { item ->
                val clean = item.trim()
                if (clean.isNotBlank() && none { it.equals(clean, ignoreCase = true) }) {
                    add(clean)
                }
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "Grinder",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            StopwatchCompactInputBox(
                value = grinder,
                onValueChange = onGrinderChange,
                placeholder = "e.g. Comandante",
                fieldTestTag = grinderFieldTag,
                trailingContent = if (grinderOptions.isNotEmpty() || grinder.isNotBlank()) {
                    {
                        EquipmentDropdownBadge(
                            options = grinderOptions,
                            currentValue = grinder,
                            preferredValue = preferredGrinder,
                            onSelect = onGrinderChange,
                            buttonTestTag = "btn_pick_${tagPrefix}_grinder",
                            optionTestTagPrefix = "option_${tagPrefix}_grinder",
                            contentDescription = "Select saved grinder or none",
                            onRemove = null,
                            includeNoneOption = true
                        )
                    }
                } else null
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = if (isEspressoMode) "Machine" else "Brewer",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            StopwatchCompactInputBox(
                value = machine,
                onValueChange = onMachineChange,
                placeholder = if (isEspressoMode) "e.g. Linea Micra" else brewDisplayName,
                fieldTestTag = machineFieldTag,
                trailingContent = if (machineOptions.isNotEmpty() || machine.isNotBlank()) {
                    {
                        EquipmentDropdownBadge(
                            options = machineOptions,
                            currentValue = machine,
                            preferredValue = preferredMachine,
                            onSelect = onMachineChange,
                            buttonTestTag = "btn_pick_${tagPrefix}_machine",
                            optionTestTagPrefix = "option_${tagPrefix}_machine",
                            contentDescription = if (isEspressoMode) "Select saved machine or none" else "Select saved brewer or none",
                            onRemove = null,
                            includeNoneOption = true
                        )
                    }
                } else null
            )
        }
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
            StopwatchCompactTextField(
                value = waterTemp,
                onValueChange = onWaterTempChange,
                label = "Temp (°C)",
                placeholder = "93",
                modifier = Modifier.weight(0.75f),
                fieldTestTag = "input_stopwatch_recipe_temp"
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
        Spacer(modifier = Modifier.height(2.dp))
        StopwatchCompactInputBox(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            fieldTestTag = fieldTestTag
        )
    }
}

@Composable
internal fun StopwatchCompactInputBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    fieldTestTag: String? = null,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 36.dp)
            .background(CoffeeSurfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
            .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 11.5.sp,
                        color = CoffeeTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 12.sp,
                        color = CoffeeText,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(CoffeePrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (fieldTestTag != null) Modifier.testTag(fieldTestTag) else Modifier)
                )
            }
            if (trailingContent != null) {
                trailingContent()
            }
        }
    }
}
