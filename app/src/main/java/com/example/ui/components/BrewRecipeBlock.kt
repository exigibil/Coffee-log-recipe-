package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.filled.WaterDrop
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.BrewPourStageRecord
import com.example.data.local.entity.BrewRecipeCodec
import com.example.data.local.entity.RecipeEntity
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeBrewAccent
import com.example.ui.theme.CoffeeBrewBorder
import com.example.ui.theme.CoffeeBrewSurface
import com.example.ui.theme.CoffeeBrewSurfaceVariant
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.util.BrewTimeDisplayUnit
import com.example.util.BrewTimeHelper

val BREW_METHOD_OPTIONS = listOf(
    "V60",
    "Snap",
    "Chemex",
    "Kalita Wave",
    "AeroPress",
    "BREW"
)

@Composable
fun BrewRecipeBlock(
    coffeeId: String,
    recipe: RecipeEntity,
    isMarkedForDeletion: Boolean = false,
    onUpdateRecipeField: (coffeeId: String, recipeId: String, field: String, value: String) -> Unit,
    onUpdateBrewPourStages: (coffeeId: String, recipeId: String, stages: List<BrewPourStageRecord>) -> Unit,
    onCopyRecipe: () -> Unit,
    onDeleteRecipe: () -> Unit,
    rememberedGrinders: List<String> = emptyList(),
    preferredGrinder: String = "",
    onRemoveRememberedGrinder: (String) -> Unit = {}
) {
    var brewMethodExpanded by remember(recipe.id) { mutableStateOf(false) }
    var showWaterPpmDialog by remember(recipe.id) { mutableStateOf(false) }
    var timeUnit by remember(recipe.id) { mutableStateOf(BrewTimeDisplayUnit.SECONDS) }

    val stages = remember(recipe.pourStagesJson) {
        BrewRecipeCodec.decodePourStages(recipe.pourStagesJson)
            .ifEmpty { BrewRecipeCodec.defaultStages(3) }
    }
    val composedTimeSec = remember(stages, recipe.time) {
        val sum = BrewRecipeCodec.sumPourTimeSeconds(stages)
        if (sum > 0) sum else BrewTimeHelper.parseTimeToSeconds(recipe.time) ?: 0
    }
    val formattedTotalTime = remember(composedTimeSec, recipe.time, timeUnit) {
        BrewTimeHelper.formatTotalTime(composedTimeSec, recipe.time, timeUnit)
    }
    val stagesWaterSumMl = remember(stages) {
        BrewRecipeCodec.sumPourWaterMl(stages)
    }

    RecipeDeletionHaloBox(
        recipeId = recipe.id,
        isMarkedForDeletion = isMarkedForDeletion,
        defaultBorderColor = CoffeeBrewBorder,
        defaultContainerColor = CoffeeBrewSurface,
        accentStripeColor = CoffeeBrewAccent
    ) { haloColor ->
            // Header Row: Brew Badge + Brew Method + Grinder + Copy/Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Dedicated BREW Badge
                    Row(
                        modifier = Modifier
                            .background(CoffeeBrewAccent.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                            .border(1.dp, CoffeeBrewBorder, RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                            .testTag("badge_brew_recipe_${recipe.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WaterDrop,
                            contentDescription = "Brew recipe",
                            tint = CoffeeBrewAccent,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "BREW",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeBrewAccent,
                            letterSpacing = 0.5.sp
                        )
                    }

                    // Brew Method Selector (V60, Snap, Chemex, etc.)
                    Box(modifier = Modifier.weight(1f, fill = false)) {
                        Row(
                            modifier = Modifier
                                .background(CoffeeBrewSurfaceVariant, RoundedCornerShape(6.dp))
                                .border(1.dp, CoffeeBrewBorder.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                                .clickable { brewMethodExpanded = true }
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                                .testTag("brew_method_select_${recipe.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = recipe.brewMethod.ifBlank { "Method" },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (recipe.brewMethod.isNotBlank()) CoffeeText else CoffeeTextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Select brew method",
                                tint = CoffeeBrewAccent,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = brewMethodExpanded,
                            onDismissRequest = { brewMethodExpanded = false },
                            modifier = Modifier.background(CoffeeSurfaceVariant)
                        ) {
                            BREW_METHOD_OPTIONS.forEach { method ->
                                val selected = recipe.brewMethod.equals(method, ignoreCase = true)
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = method,
                                            color = if (selected) CoffeeBrewAccent else CoffeeText,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 12.sp
                                        )
                                    },
                                    onClick = {
                                        brewMethodExpanded = false
                                        onUpdateRecipeField(coffeeId, recipe.id, "brewMethod", method)
                                    }
                                )
                            }
                        }
                    }
                }

                RecipeHeaderActionsRow(
                    coffeeId = coffeeId,
                    recipe = recipe,
                    isMarkedForDeletion = isMarkedForDeletion,
                    haloColor = haloColor,
                    copyContentDescription = "Copy Brew Recipe",
                    deleteContentDescription = "Delete Brew Recipe",
                    onOpenWaterPpm = { showWaterPpmDialog = true },
                    onUpdateRecipeField = onUpdateRecipeField,
                    onCopyRecipe = onCopyRecipe,
                    onDeleteRecipe = onDeleteRecipe
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            RecipeGrinderTypeAndField(
                coffeeId = coffeeId,
                recipe = recipe,
                rememberedGrinders = rememberedGrinders,
                preferredGrinder = preferredGrinder,
                onUpdateRecipeField = onUpdateRecipeField,
                onRemoveRememberedGrinder = onRemoveRememberedGrinder,
                modifier = Modifier.fillMaxWidth()
            )

            RecipeUpgradeDetailSection(
                coffeeId = coffeeId,
                recipe = recipe,
                onUpdateRecipeField = onUpdateRecipeField
            )

            Spacer(modifier = Modifier.height(3.dp))

            // Brew KPI Row: Dose, Target, Yield, Grind, and Total Time (with s/m toggle)
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isUltraNarrow = maxWidth < 276.dp
                if (!isUltraNarrow) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        RecipeParamCell(
                            label = "DOSE (G)",
                            displayLabel = "DOSE",
                            value = recipe.dose,
                            onValueChange = { onUpdateRecipeField(coffeeId, recipe.id, "dose", it) },
                            modifier = Modifier.weight(0.74f),
                            cellTestTag = "recipe_brew_dose_${recipe.id}",
                            labelFontSize = 8.sp
                        )
                        RecipeParamCell(
                            label = "TARGET (ML)",
                            displayLabel = "TARGET",
                            value = recipe.targetWaterMl.ifBlank { stagesWaterSumMl.takeIf { it > 0 }?.toString() ?: "" },
                            onValueChange = { onUpdateRecipeField(coffeeId, recipe.id, "targetWaterMl", it) },
                            modifier = Modifier.weight(0.82f),
                            cellTestTag = "recipe_brew_target_${recipe.id}",
                            labelFontSize = 8.sp
                        )
                        RecipeParamCell(
                            label = "YIELD (ML)",
                            displayLabel = "YIELD",
                            value = recipe.yieldMl,
                            onValueChange = { onUpdateRecipeField(coffeeId, recipe.id, "yieldMl", it) },
                            modifier = Modifier.weight(0.78f),
                            cellTestTag = "recipe_brew_yield_${recipe.id}",
                            labelFontSize = 8.sp
                        )
                        RecipeParamCell(
                            label = "GRIND",
                            displayLabel = "GRIND",
                            value = recipe.grindSetting,
                            onValueChange = { onUpdateRecipeField(coffeeId, recipe.id, "grindSetting", it) },
                            modifier = Modifier.weight(0.74f),
                            cellTestTag = "recipe_brew_grind_${recipe.id}",
                            labelFontSize = 8.sp
                        )
                        Column(modifier = Modifier.weight(1.50f)) {
                            Text(
                                text = "TOTAL TIME",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeeTextMuted,
                                letterSpacing = 0.3.sp,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BrewTimeUnitTogglePill(
                                    selectedUnit = timeUnit,
                                    onSelectUnit = { timeUnit = it },
                                    containerTestTag = "toggle_brew_time_unit_${recipe.id}",
                                    unitTestTag = { unitOption -> "brew_time_unit_${unitOption.name.lowercase()}_${recipe.id}" }
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .background(CoffeeBrewAccent.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                                        .border(0.5.dp, CoffeeBrewBorder, RoundedCornerShape(6.dp))
                                        .clickable {
                                            timeUnit = if (timeUnit == BrewTimeDisplayUnit.SECONDS) {
                                                BrewTimeDisplayUnit.MINUTES
                                            } else {
                                                BrewTimeDisplayUnit.SECONDS
                                            }
                                        }
                                        .padding(horizontal = 4.dp, vertical = 3.dp)
                                        .testTag("brew_total_time_${recipe.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = formattedTotalTime,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        color = CoffeeBrewAccent,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            RecipeParamCell(
                                label = "DOSE (G)",
                                displayLabel = "DOSE",
                                value = recipe.dose,
                                onValueChange = { onUpdateRecipeField(coffeeId, recipe.id, "dose", it) },
                                modifier = Modifier.weight(1f),
                                cellTestTag = "recipe_brew_dose_${recipe.id}",
                                labelFontSize = 8.sp
                            )
                            RecipeParamCell(
                                label = "TARGET (ML)",
                                displayLabel = "TARGET",
                                value = recipe.targetWaterMl.ifBlank { stagesWaterSumMl.takeIf { it > 0 }?.toString() ?: "" },
                                onValueChange = { onUpdateRecipeField(coffeeId, recipe.id, "targetWaterMl", it) },
                                modifier = Modifier.weight(1f),
                                cellTestTag = "recipe_brew_target_${recipe.id}",
                                labelFontSize = 8.sp
                            )
                            RecipeParamCell(
                                label = "YIELD (ML)",
                                displayLabel = "YIELD",
                                value = recipe.yieldMl,
                                onValueChange = { onUpdateRecipeField(coffeeId, recipe.id, "yieldMl", it) },
                                modifier = Modifier.weight(1f),
                                cellTestTag = "recipe_brew_yield_${recipe.id}",
                                labelFontSize = 8.sp
                            )
                            RecipeParamCell(
                                label = "GRIND",
                                displayLabel = "GRIND",
                                value = recipe.grindSetting,
                                onValueChange = { onUpdateRecipeField(coffeeId, recipe.id, "grindSetting", it) },
                                modifier = Modifier.weight(1f),
                                cellTestTag = "recipe_brew_grind_${recipe.id}",
                                labelFontSize = 8.sp
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "TOTAL TIME",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeeTextMuted,
                                letterSpacing = 0.3.sp,
                                maxLines = 1
                            )
                            BrewTimeUnitTogglePill(
                                selectedUnit = timeUnit,
                                onSelectUnit = { timeUnit = it },
                                containerTestTag = "toggle_brew_time_unit_${recipe.id}",
                                unitTestTag = { unitOption -> "brew_time_unit_${unitOption.name.lowercase()}_${recipe.id}" }
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(CoffeeBrewAccent.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                                    .border(0.5.dp, CoffeeBrewBorder, RoundedCornerShape(6.dp))
                                    .clickable {
                                        timeUnit = if (timeUnit == BrewTimeDisplayUnit.SECONDS) {
                                            BrewTimeDisplayUnit.MINUTES
                                        } else {
                                            BrewTimeDisplayUnit.SECONDS
                                        }
                                    }
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                                    .testTag("brew_total_time_${recipe.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = formattedTotalTime,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = CoffeeBrewAccent,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            BrewRecipePourStagesSection(
                coffeeId = coffeeId,
                recipe = recipe,
                stages = stages,
                composedTimeSec = composedTimeSec,
                stagesWaterSumMl = stagesWaterSumMl,
                onUpdateBrewPourStages = onUpdateBrewPourStages,
                formattedTotalTime = formattedTotalTime
            )

            Spacer(modifier = Modifier.height(3.dp))

            RecipeWaterTempAndNotesRow(
                coffeeId = coffeeId,
                recipe = recipe,
                isEspresso = false,
                showWaterPpmDialog = showWaterPpmDialog,
                onOpenWaterPpmDialog = { showWaterPpmDialog = true },
                onDismissWaterPpmDialog = { showWaterPpmDialog = false },
                onUpdateRecipeField = onUpdateRecipeField
            )
    }
}
