package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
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
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.isBrewRecipe
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.components.SavedEquipmentPairRow
import com.example.ui.components.SearchableSelectorDropdownMenu
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.ui.theme.CoffeeWarning

internal data class StopwatchUpdateTarget(
    val coffeeId: String,
    val recipeId: String,
    val label: String,
    val coffeeTitle: String,
    val detailLabel: String,
    val hasMatchingTypeRecipe: Boolean
)

internal fun buildRecipeTargetDetailLabel(rec: RecipeEntity, isEspressoMode: Boolean): String {
    val equip = listOfNotNull(
        rec.grinder.trim().takeIf { it.isNotBlank() },
        rec.machine.trim().takeIf { it.isNotBlank() }
    ).joinToString(" / ")
    val base = if (isEspressoMode) {
        equip.ifBlank { "Espresso" }
    } else {
        val method = rec.brewMethod.ifBlank { "Brew" }
        if (equip.isNotBlank()) "$method · $equip" else method
    }
    return if (rec.time.isNotBlank()) "$base · ${rec.time}" else base
}

@Composable
internal fun StopwatchUpdateRecipeForm(
    allCoffees: List<CoffeeWithRecipes>,
    selectedCoffee: CoffeeWithRecipes?,
    selectedRecipeChoice: StopwatchUpdateTarget?,
    matchingRecipes: List<RecipeEntity>,
    coffeeExpanded: Boolean,
    recipeExpanded: Boolean,
    isEspressoMode: Boolean,
    brewDisplayName: String,
    grinderInput: String,
    machineInput: String,
    onCoffeeExpandedChange: (Boolean) -> Unit,
    onRecipeExpandedChange: (Boolean) -> Unit,
    onSelectCoffee: (CoffeeWithRecipes) -> Unit,
    onSelectChoice: (StopwatchUpdateTarget) -> Unit,
    onGrinderChange: (String) -> Unit,
    onMachineChange: (String) -> Unit,
    rememberedGrinders: List<String> = emptyList(),
    rememberedMachines: List<String> = emptyList(),
    preferredGrinder: String = "",
    preferredMachine: String = ""
) {
    if (allCoffees.isEmpty()) {
        Text(
            text = "No existing coffees yet. Switch to \"+ New Coffee\" to save this brew!",
            fontSize = 11.sp,
            color = CoffeeTextMuted
        )
        return
    }

    var coffeeQuery by remember(coffeeExpanded) { mutableStateOf("") }
    val filteredCoffees = remember(allCoffees, coffeeQuery) {
        val q = coffeeQuery.trim()
        if (q.isBlank()) allCoffees
        else allCoffees.filter {
            it.coffee.roaster.contains(q, ignoreCase = true) ||
                it.coffee.name.contains(q, ignoreCase = true)
        }
    }

    val recipeChoices = remember(selectedCoffee, matchingRecipes, isEspressoMode) {
        val cwr = selectedCoffee ?: return@remember emptyList()
        val coffeeTitle = formatStopwatchCoffeeDisplayName(cwr.coffee.roaster, cwr.coffee.name)
        matchingRecipes.map { rec ->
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
    }
    var recipeQuery by remember(recipeExpanded) { mutableStateOf("") }
    val filteredRecipeChoices = remember(recipeChoices, recipeQuery) {
        val q = recipeQuery.trim()
        if (q.isBlank()) recipeChoices
        else recipeChoices.filter {
            it.detailLabel.contains(q, ignoreCase = true) ||
                it.coffeeTitle.contains(q, ignoreCase = true)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Step 1: Choose the coffee
        Box {
            val c = selectedCoffee?.coffee
            val coffeeTitle = if (c != null) formatStopwatchCoffeeDisplayName(c.roaster, c.name) else "Choose coffee…"
            val matchCount = matchingRecipes.size
            val coffeeSub = if (c == null) null else {
                val typeLabel = if (isEspressoMode) "espresso" else "brew"
                if (matchCount > 0) "$matchCount $typeLabel recipe${if (matchCount == 1) "" else "s"}"
                else "No matching $typeLabel recipe"
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(CoffeeSurfaceVariant)
                    .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                    .clickable { onCoffeeExpandedChange(true) }
                    .padding(horizontal = 10.dp, vertical = 7.dp)
                    .testTag("dropdown_stopwatch_update_coffee"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = coffeeTitle,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CoffeeText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (coffeeSub != null) {
                        Text(
                            text = coffeeSub,
                            fontSize = 10.sp,
                            color = if (matchCount > 0) CoffeePrimary else CoffeeWarning,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "Choose coffee",
                    tint = CoffeeTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            SearchableSelectorDropdownMenu(
                expanded = coffeeExpanded,
                onDismissRequest = { onCoffeeExpandedChange(false) },
                items = filteredCoffees,
                searchQuery = coffeeQuery,
                onSearchQueryChange = { coffeeQuery = it },
                isItemSelected = { cwr -> selectedCoffee?.coffee?.id == cwr.coffee.id },
                itemTitle = { cwr -> formatStopwatchCoffeeDisplayName(cwr.coffee.roaster, cwr.coffee.name) },
                itemSubtitle = { cwr ->
                    val count = if (isEspressoMode) cwr.recipes.count { !it.isBrewRecipe() } else cwr.recipes.count { it.isBrewRecipe() }
                    val label = if (isEspressoMode) "espresso" else "brew"
                    if (count > 0) "$count $label recipe${if (count == 1) "" else "s"}" else "No $label recipe"
                },
                onSelectItem = { cwr ->
                    onSelectCoffee(cwr)
                    onCoffeeExpandedChange(false)
                },
                emptyText = "No matching coffee",
                searchPlaceholder = "Filter coffee…",
                searchInputTestTag = "input_filter_update_coffee",
                listTestTag = "list_stopwatch_update_coffee",
                showSearchBar = allCoffees.size > 4,
                menuModifier = Modifier
                    .widthIn(min = 240.dp, max = 300.dp)
                    .heightIn(max = 215.dp)
                    .testTag("menu_stopwatch_update_coffee")
            )
        }

        // Step 2: Choose exact recipe (grinder / machine) on that coffee
        if (recipeChoices.isNotEmpty()) {
            Box {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(CoffeeSurfaceVariant)
                        .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                        .clickable { onRecipeExpandedChange(true) }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .testTag("dropdown_stopwatch_update_target"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedRecipeChoice?.detailLabel ?: "Select recipe…",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CoffeeText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Exact recipe (${selectedRecipeChoice?.recipeId?.take(8) ?: ""})",
                            fontSize = 9.5.sp,
                            color = CoffeePrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Choose recipe",
                        tint = CoffeeTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                SearchableSelectorDropdownMenu(
                    expanded = recipeExpanded,
                    onDismissRequest = { onRecipeExpandedChange(false) },
                    items = filteredRecipeChoices,
                    searchQuery = recipeQuery,
                    onSearchQueryChange = { recipeQuery = it },
                    isItemSelected = { ch -> selectedRecipeChoice?.recipeId == ch.recipeId },
                    itemTitle = { it.detailLabel },
                    itemSubtitle = { it.coffeeTitle },
                    onSelectItem = { ch ->
                        onSelectChoice(ch)
                        onRecipeExpandedChange(false)
                    },
                    emptyText = "No matching recipe",
                    searchPlaceholder = "Filter grinder or machine…",
                    searchInputTestTag = "input_filter_update_target",
                    listTestTag = "list_stopwatch_update_target",
                    showSearchBar = recipeChoices.size > 4,
                    menuModifier = Modifier
                        .widthIn(min = 240.dp, max = 300.dp)
                        .heightIn(max = 215.dp)
                        .testTag("menu_stopwatch_update_target")
                )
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
                machineLabel = if (isEspressoMode) "Machine" else "Dripper",
                grinderPlaceholder = "e.g. Comandante",
                machinePlaceholder = if (isEspressoMode) "e.g. Linea Micra" else "Dripper (e.g. $brewDisplayName)",
                grinderFieldTag = "input_stopwatch_recipe_grinder",
                machineFieldTag = "input_stopwatch_recipe_machine",
                tagPrefix = "stopwatch_update_recipe",
                machineContentDescription = if (isEspressoMode) "Select saved machine or none" else "Select saved dripper or none",
                containerColor = CoffeeSurfaceVariant.copy(alpha = 0.5f),
                labelFontSize = 10.sp,
                minHeight = 36.dp
            )
        } else {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (isEspressoMode) {
                    "No existing Espresso recipe on this coffee — use \"+ Recipe on Coffee\" to add one."
                } else {
                    "No existing Brew recipe on this coffee — use \"+ Recipe on Coffee\" to add one."
                },
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                color = CoffeeWarning,
                modifier = Modifier.testTag("text_update_fallback_notice")
            )
        }
    }
}
