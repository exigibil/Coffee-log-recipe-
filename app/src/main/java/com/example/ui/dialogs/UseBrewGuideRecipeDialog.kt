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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.components.CoffeeAlertDialog
import com.example.ui.components.CompactLabeledField
import com.example.ui.components.SearchableSelectorDropdownMenu
import com.example.ui.components.WaterPpmInputSection
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextSecondary
import com.example.util.SearchUtils
import com.example.util.WaterPpmHelper

@Composable
fun UseBrewGuideRecipeDialog(
    preset: BrewGuidePreset,
    allCoffees: List<CoffeeWithRecipes>,
    initialCoffeeId: String? = null,
    preferredGrinder: String = "",
    onDismiss: () -> Unit,
    onConfirmSave: (
        targetCoffeeId: String?,
        newCoffeeName: String,
        newCoffeeRoaster: String,
        filledPreset: BrewGuidePreset,
        grinder: String
    ) -> Unit
) {
    var selectedCoffee by remember(allCoffees, initialCoffeeId) {
        mutableStateOf(
            allCoffees.find { it.coffee.id == initialCoffeeId } ?: allCoffees.firstOrNull()
        )
    }
    var useNewCoffee by remember(allCoffees) { mutableStateOf(allCoffees.isEmpty()) }
    var coffeeMenuExpanded by remember { mutableStateOf(false) }
    var coffeeSearchQuery by remember { mutableStateOf("") }

    var newCoffeeName by remember { mutableStateOf("") }
    var newCoffeeRoaster by remember { mutableStateOf("") }
    var grinder by remember(preferredGrinder) { mutableStateOf(preferredGrinder) }
    var dose by remember(preset) { mutableStateOf(preset.dose) }
    var targetWaterMl by remember(preset) { mutableStateOf(preset.targetWaterMl) }
    var yieldMl by remember(preset) { mutableStateOf(preset.yieldMl) }
    var grindSetting by remember(preset) { mutableStateOf(preset.grindSetting) }
    var waterTemp by remember(preset) { mutableStateOf(preset.waterTemp) }
    var waterPpm by remember(preset) { mutableStateOf(preset.waterPpm) }
    var notes by remember(preset) { mutableStateOf(preset.notes) }

    val canSave = if (useNewCoffee) newCoffeeName.isNotBlank() else selectedCoffee != null

    CoffeeAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        modifier = Modifier.testTag("dialog_use_brew_guide_recipe"),
        title = {
            Text(
                text = "New ${preset.brewMethod} Brew Recipe",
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
                if (allCoffees.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GuideTargetToggleChip(
                            label = "Existing Coffee",
                            selected = !useNewCoffee,
                            onClick = { useNewCoffee = false },
                            modifier = Modifier.weight(1f)
                        )
                        GuideTargetToggleChip(
                            label = "New Coffee",
                            selected = useNewCoffee,
                            onClick = { useNewCoffee = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (!useNewCoffee && allCoffees.isNotEmpty()) {
                    val filteredCoffees = remember(allCoffees, coffeeSearchQuery) {
                        if (coffeeSearchQuery.isBlank()) allCoffees
                        else allCoffees.filter { cwr ->
                            SearchUtils.matchesAny(
                                coffeeSearchQuery,
                                cwr.coffee.roaster,
                                cwr.coffee.name,
                                cwr.coffee.displayOrigin
                            )
                        }
                    }
                    Box {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CoffeeSurfaceVariant, RoundedCornerShape(8.dp))
                                .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                                .clickable { coffeeMenuExpanded = true }
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                                .testTag("dropdown_brew_guide_coffee"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedCoffee?.let { "${it.coffee.roaster} – ${it.coffee.name}" }
                                    ?: "Choose coffee…",
                                fontSize = 12.sp,
                                color = CoffeeText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = CoffeeTextSecondary)
                        }
                        SearchableSelectorDropdownMenu(
                            expanded = coffeeMenuExpanded,
                            onDismissRequest = { coffeeMenuExpanded = false },
                            items = filteredCoffees,
                            searchQuery = coffeeSearchQuery,
                            onSearchQueryChange = { coffeeSearchQuery = it },
                            isItemSelected = { it.coffee.id == selectedCoffee?.coffee?.id },
                            itemTitle = { cwr ->
                                val roaster = cwr.coffee.roaster.trim()
                                if (roaster.isNotBlank()) "$roaster – ${cwr.coffee.name}" else cwr.coffee.name
                            },
                            onSelectItem = { cwr ->
                                selectedCoffee = cwr
                                coffeeMenuExpanded = false
                                coffeeSearchQuery = ""
                            },
                            emptyText = "No matching coffee",
                            searchPlaceholder = "Search coffee or roaster…",
                            searchInputTestTag = "input_brew_guide_coffee_search",
                            listTestTag = "list_brew_guide_coffees",
                            listMaxHeight = 200.dp
                        )
                    }
                } else {
                    GuideFormField("Coffee Name *", newCoffeeName, { newCoffeeName = it }, "input_guide_new_coffee_name")
                    GuideFormField("Roaster", newCoffeeRoaster, { newCoffeeRoaster = it }, "input_guide_new_coffee_roaster")
                }

                GuideFormField("Grinder", grinder, { grinder = it }, "input_guide_grinder")

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GuideFormField("Dose (g)", dose, { dose = it }, "input_guide_dose", Modifier.weight(1f))
                    GuideFormField("Water (ml)", targetWaterMl, { targetWaterMl = it }, "input_guide_water", Modifier.weight(1f))
                    GuideFormField("Yield (ml)", yieldMl, { yieldMl = it }, "input_guide_yield", Modifier.weight(1f))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GuideFormField("Grind", grindSetting, { grindSetting = it }, "input_guide_grind", Modifier.weight(1f))
                    GuideFormField("Temp (°C)", waterTemp, { waterTemp = it }, "input_guide_temp", Modifier.weight(1f))
                }

                WaterPpmInputSection(
                    waterPpm = waterPpm,
                    isEspresso = false,
                    onValueChange = { waterPpm = it },
                    fieldTestTag = "input_guide_water_ppm",
                    hintTestTag = "hint_guide_water_ppm",
                    infoTestTag = "info_guide_water_ppm"
                )

                GuideFormField("Notes", notes, { notes = it }, "input_guide_notes")
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val updatedPreset = preset.copy(
                        dose = dose.trim(),
                        targetWaterMl = targetWaterMl.trim(),
                        yieldMl = yieldMl.trim(),
                        grindSetting = grindSetting.trim(),
                        waterTemp = waterTemp.trim(),
                        waterPpm = WaterPpmHelper.normalizeForStorage(waterPpm),
                        notes = notes.trim().take(200)
                    )
                    onConfirmSave(
                        if (useNewCoffee) null else selectedCoffee?.coffee?.id,
                        newCoffeeName.trim(),
                        newCoffeeRoaster.trim(),
                        updatedPreset,
                        grinder.trim()
                    )
                },
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_confirm_use_brew_guide")
            ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = CoffeeOnPrimary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Save Recipe", color = CoffeeOnPrimary, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = CoffeeTextSecondary)
            }
        }
    )
}

@Composable
private fun GuideTargetToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 38.dp)
            .background(
                color = if (selected) CoffeePrimary.copy(alpha = 0.18f) else CoffeeSurfaceVariant,
                shape = RoundedCornerShape(8.dp)
            )
            .border(1.dp, if (selected) CoffeePrimary else CoffeeBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) CoffeePrimary else CoffeeTextSecondary
        )
    }
}

@Composable
private fun GuideFormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    CompactLabeledField(
        label = label,
        value = value,
        onValueChange = onValueChange,
        placeholder = "",
        fieldTestTag = tag,
        containerColor = Color.Transparent,
        labelFontSize = 10.sp,
        fontSize = 12.sp,
        minHeight = 38.dp,
        verticalPadding = 8.dp,
        modifier = modifier
    )
}
