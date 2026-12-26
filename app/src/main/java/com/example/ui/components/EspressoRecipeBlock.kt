package com.example.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.EspressoExtractionCodec
import com.example.data.local.entity.RecipeEntity
import com.example.ui.dialogs.EspressoExtractionStagesDialog
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
fun RecipeBlock(
    coffeeId: String,
    recipe: RecipeEntity,
    isMarkedForDeletion: Boolean = false,
    onUpdateRecipeField: (coffeeId: String, recipeId: String, field: String, value: String) -> Unit,
    onCopyRecipe: () -> Unit,
    onDeleteRecipe: () -> Unit,
    rememberedGrinders: List<String> = emptyList(),
    rememberedMachines: List<String> = emptyList(),
    preferredGrinder: String = "",
    preferredMachine: String = "",
    onRemoveRememberedGrinder: (String) -> Unit = {},
    onRemoveRememberedMachine: (String) -> Unit = {}
) {
    var showWaterPpmDialog by remember(recipe.id) { mutableStateOf(false) }
    var showExtractionStagesDialog by remember(recipe.id) { mutableStateOf(false) }

    RecipeDeletionHaloBox(
        recipeId = recipe.id,
        isMarkedForDeletion = isMarkedForDeletion,
        defaultBorderColor = CoffeeBorder
    ) { haloColor ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("recipe_header_row_${recipe.id}"),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RecipeGrinderTypeAndField(
                coffeeId = coffeeId,
                recipe = recipe,
                rememberedGrinders = rememberedGrinders,
                preferredGrinder = preferredGrinder,
                onUpdateRecipeField = onUpdateRecipeField,
                onRemoveRememberedGrinder = onRemoveRememberedGrinder,
                modifier = Modifier.weight(1f)
            )
            RecipeHeaderActionsRow(
                coffeeId = coffeeId,
                recipe = recipe,
                isMarkedForDeletion = isMarkedForDeletion,
                haloColor = haloColor,
                copyContentDescription = "Copy Recipe",
                deleteContentDescription = "Delete Recipe",
                onOpenWaterPpm = { showWaterPpmDialog = true },
                onUpdateRecipeField = onUpdateRecipeField,
                onCopyRecipe = onCopyRecipe,
                onDeleteRecipe = onDeleteRecipe
            )
        }

        RecipeUpgradeDetailSection(
            coffeeId = coffeeId,
            recipe = recipe,
            onUpdateRecipeField = onUpdateRecipeField
        )

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(modifier = Modifier.weight(1.2f)) {
                Text(
                    text = "MACHINE",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeTextMuted,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                EditableTextCell(
                    value = recipe.machine,
                    label = "MACHINE",
                    onValueChange = { onUpdateRecipeField(coffeeId, recipe.id, "machine", it) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recipe_machine_${recipe.id}"),
                    dialogExtraContent = { draft, onDraftChange ->
                        ModalSavedEquipmentPickerRow(
                            title = "Saved machines",
                            options = rememberedMachines,
                            currentValue = draft,
                            preferredValue = preferredMachine,
                            onSelect = { onDraftChange(it) },
                            onRemove = onRemoveRememberedMachine,
                            buttonTestTag = "btn_pick_recipe_machine_${recipe.id}",
                            optionTestTagPrefix = "option_recipe_machine_${recipe.id}",
                            contentDescription = "Select saved machine"
                        )
                    }
                )
            }
            RecipeParamCell(
                label = "DOSE (G)",
                value = recipe.dose,
                onValueChange = { onUpdateRecipeField(coffeeId, recipe.id, "dose", it) },
                modifier = Modifier.weight(0.9f)
            )
            RecipeParamCell(
                label = "YIELD (ML)",
                value = recipe.yieldMl,
                onValueChange = { onUpdateRecipeField(coffeeId, recipe.id, "yieldMl", it) },
                modifier = Modifier.weight(0.9f)
            )
        }

        Spacer(modifier = Modifier.height(3.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val hasExtractionStages = remember(recipe.pourStagesJson) {
                EspressoExtractionCodec.isEspressoStagesJson(recipe.pourStagesJson)
            }
            Column(modifier = Modifier.weight(1.05f)) {
                Text(
                    text = "TIME (S)",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeTextMuted,
                    letterSpacing = 0.3.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    EditableTextCell(
                        value = recipe.time,
                        label = "TIME (S)",
                        onValueChange = { onUpdateRecipeField(coffeeId, recipe.id, "time", it) },
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .background(
                                color = if (hasExtractionStages) CoffeePrimary.copy(alpha = 0.16f) else CoffeeSurfaceVariant,
                                shape = RoundedCornerShape(6.dp)
                            )
                            .border(
                                width = 0.75.dp,
                                color = if (hasExtractionStages) CoffeePrimary.copy(alpha = 0.7f) else CoffeeBorder.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(6.dp)
                            )
                            .clickable { showExtractionStagesDialog = true }
                            .padding(horizontal = 5.dp, vertical = 3.dp)
                            .testTag("btn_espresso_stages_${recipe.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Extraction Stages",
                            tint = if (hasExtractionStages) CoffeePrimary else CoffeeTextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
            RecipeParamCell(
                label = "GRIND",
                value = recipe.grindSetting,
                onValueChange = { onUpdateRecipeField(coffeeId, recipe.id, "grindSetting", it) },
                modifier = Modifier.weight(1.0f)
            )
            Column(modifier = Modifier.weight(1.05f)) {
                Text(
                    text = "ROAST",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeTextMuted,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                RoastProfileSelectorCell(
                    selectedProfile = recipe.roast,
                    onProfileSelected = { onUpdateRecipeField(coffeeId, recipe.id, "roast", it) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "roast_profile_select_${recipe.id}"
                )
            }
        }

        Spacer(modifier = Modifier.height(3.dp))

        RecipeWaterTempAndNotesRow(
            coffeeId = coffeeId,
            recipe = recipe,
            isEspresso = true,
            showWaterPpmDialog = showWaterPpmDialog,
            onOpenWaterPpmDialog = { showWaterPpmDialog = true },
            onDismissWaterPpmDialog = { showWaterPpmDialog = false },
            onUpdateRecipeField = onUpdateRecipeField
        )
    }

    if (showExtractionStagesDialog) {
        EspressoExtractionStagesDialog(
            recipe = recipe,
            onSave = { encoded ->
                onUpdateRecipeField(coffeeId, recipe.id, "pourStagesJson", encoded)
                showExtractionStagesDialog = false
            },
            onClear = {
                onUpdateRecipeField(coffeeId, recipe.id, "pourStagesJson", "")
                showExtractionStagesDialog = false
            },
            onDismiss = { showExtractionStagesDialog = false }
        )
    }
}

@Composable
fun RecipeParamCell(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    cellTestTag: String? = null,
    labelFontSize: androidx.compose.ui.unit.TextUnit = 9.sp,
    displayLabel: String = label
) {
    Column(modifier = modifier) {
        Text(
            text = displayLabel,
            fontSize = labelFontSize,
            fontWeight = FontWeight.Bold,
            color = CoffeeTextMuted,
            letterSpacing = 0.3.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        EditableTextCell(
            value = value,
            label = label,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (cellTestTag != null) Modifier.testTag(cellTestTag) else Modifier)
        )
    }
}

@Composable
fun RoastProfileSelectorCell(
    selectedProfile: String,
    onProfileSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "roast_profile_select"
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(width = 0.5.dp, color = CoffeeBorder.copy(alpha = 0.5f), shape = RoundedCornerShape(6.dp))
                .background(color = CoffeeBackground.copy(alpha = 0.6f), shape = RoundedCornerShape(6.dp))
                .clickable { expanded = true }
                .padding(horizontal = 5.dp, vertical = 2.dp)
                .testTag(testTag),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = selectedProfile.ifBlank { "—" },
                fontSize = if (selectedProfile.length > 10) 10.5.sp else 12.sp,
                color = if (selectedProfile.isNotBlank()) CoffeeText else CoffeeTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = "Select roast profile",
                tint = CoffeeTextSecondary,
                modifier = Modifier.size(14.dp)
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(CoffeeSurfaceVariant)
        ) {
            if (selectedProfile.isNotBlank()) {
                DropdownMenuItem(
                    text = { Text("Clear", color = CoffeeTextMuted, fontSize = 12.sp) },
                    onClick = {
                        expanded = false
                        onProfileSelected("")
                    }
                )
            }
            ROAST_PROFILE_OPTIONS.forEach { option ->
                val isSelected = selectedProfile.equals(option, ignoreCase = true) ||
                    (option == "Moka pot / Ibrik" && (
                        selectedProfile.equals("Moka pot", ignoreCase = true) ||
                            selectedProfile.equals("Ibrik", ignoreCase = true)
                        ))
                val sanitizedTag = option.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option,
                            color = if (isSelected) CoffeePrimary else CoffeeText,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 13.sp
                        )
                    },
                    onClick = {
                        expanded = false
                        onProfileSelected(option)
                    },
                    modifier = Modifier.testTag("${testTag}_$sanitizedTag")
                )
            }
        }
    }
}
