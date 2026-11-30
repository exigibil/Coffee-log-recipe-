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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.components.SavedEquipmentPairRow
import com.example.ui.components.SearchableSelectorDropdownMenu
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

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
        SearchableSelectorDropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
            items = filteredChoices,
            searchQuery = filterQuery,
            onSearchQueryChange = { filterQuery = it },
            isItemSelected = { choice ->
                selectedRecipeChoice?.coffeeId == choice.coffeeId &&
                    selectedRecipeChoice.recipeId == choice.recipeId
            },
            itemTitle = { it.coffeeTitle },
            itemSubtitle = { it.detailLabel },
            onSelectItem = { choice ->
                onSelectChoice(choice)
                onExpandedChange(false)
            },
            emptyText = "No matching coffee/recipe",
            searchPlaceholder = "Filter coffee or grinder…",
            searchInputTestTag = "input_filter_update_target",
            listTestTag = "list_stopwatch_update_target",
            showSearchBar = recipeChoices.size > 5,
            menuModifier = Modifier
                .widthIn(min = 240.dp, max = 300.dp)
                .heightIn(max = 215.dp)
                .testTag("menu_stopwatch_update_target")
        )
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
            SearchableSelectorDropdownMenu(
                expanded = expanded,
                onDismissRequest = { onExpandedChange(false) },
                items = filteredCoffees,
                searchQuery = filterQuery,
                onSearchQueryChange = { filterQuery = it },
                isItemSelected = { cwr -> selectedCoffee?.coffee?.id == cwr.coffee.id },
                itemTitle = { cwr -> formatStopwatchCoffeeDisplayName(cwr.coffee.roaster, cwr.coffee.name) },
                itemSubtitle = { cwr ->
                    listOfNotNull(
                        cwr.coffee.origin.takeIf { it.isNotBlank() },
                        cwr.coffee.process.takeIf { it.isNotBlank() },
                        "${cwr.recipes.size} recipe${if (cwr.recipes.size == 1) "" else "s"}"
                    ).joinToString(" · ")
                },
                onSelectItem = { cwr ->
                    onSelectCoffee(cwr)
                    onExpandedChange(false)
                },
                emptyText = "No matching coffee",
                searchPlaceholder = "Filter coffee…",
                searchInputTestTag = "input_filter_existing_coffee",
                listTestTag = "list_stopwatch_existing_coffee",
                showSearchBar = allCoffees.size > 5,
                menuModifier = Modifier
                    .widthIn(min = 240.dp, max = 300.dp)
                    .heightIn(max = 215.dp)
                    .testTag("menu_stopwatch_existing_coffee")
            )
        }

        if (matchedExistingCoffee != null && matchedExistingCoffee.coffee.id == selectedCoffee?.coffee?.id) {
            StopwatchAlreadyInLogHint(coffeeName = matchedExistingCoffee.coffee.name)
        }

        SavedEquipmentPairRow(
            grinder = grinderInput,
            machine = machineInput,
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
            grinderFieldTag = "input_stopwatch_recipe_grinder",
            machineFieldTag = "input_stopwatch_recipe_machine",
            tagPrefix = "stopwatch_recipe",
            machineContentDescription = if (isEspressoMode) "Select saved machine or none" else "Select saved brewer or none",
            containerColor = CoffeeSurfaceVariant.copy(alpha = 0.5f),
            labelFontSize = 10.sp,
            minHeight = 36.dp
        )
    }
}
