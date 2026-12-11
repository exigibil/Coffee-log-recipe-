package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.RecipeEntity
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.util.TempDisplayUnit
import com.example.util.TempUnitHelper

private val DeletionHaloColor = Color(0xFFFF4D4D)

@Composable
fun RecipeDeletionHaloBox(
    recipeId: String,
    isMarkedForDeletion: Boolean,
    defaultBorderColor: Color,
    defaultContainerColor: Color = CoffeeBackground,
    accentStripeColor: Color? = null,
    content: @Composable ColumnScope.(haloColor: Color) -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "recipeHalo")
    val haloPulse by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "recipeHaloPulse"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isMarkedForDeletion) {
                    Modifier
                        .drawBehind {
                            drawRoundRect(
                                color = DeletionHaloColor.copy(alpha = 0.35f * haloPulse),
                                size = size,
                                cornerRadius = CornerRadius(10.dp.toPx()),
                                style = Stroke(width = 6.dp.toPx())
                            )
                        }
                        .background(color = Color(0xFF381A1A), shape = RoundedCornerShape(10.dp))
                        .border(
                            width = 2.dp,
                            color = DeletionHaloColor.copy(alpha = haloPulse),
                            shape = RoundedCornerShape(10.dp)
                        )
                } else {
                    Modifier
                        .background(color = defaultContainerColor, shape = RoundedCornerShape(10.dp))
                        .then(
                            if (accentStripeColor != null) {
                                Modifier.drawBehind {
                                    val radiusPx = 10.dp.toPx()
                                    drawRoundRect(
                                        color = accentStripeColor,
                                        size = androidx.compose.ui.geometry.Size(3.5.dp.toPx(), size.height),
                                        cornerRadius = CornerRadius(radiusPx)
                                    )
                                }
                            } else {
                                Modifier
                            }
                        )
                        .border(width = 1.dp, color = defaultBorderColor, shape = RoundedCornerShape(10.dp))
                }
            )
            .padding(
                start = if (accentStripeColor != null && !isMarkedForDeletion) 10.dp else 7.dp,
                end = 7.dp,
                top = 5.dp,
                bottom = 5.dp
            )
            .testTag("recipe_block_$recipeId")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content(DeletionHaloColor)
        }
    }
}

@Composable
fun RecipeHeaderActionsRow(
    coffeeId: String,
    recipe: RecipeEntity,
    isMarkedForDeletion: Boolean,
    haloColor: Color,
    copyContentDescription: String,
    deleteContentDescription: String,
    onOpenWaterPpm: () -> Unit,
    onUpdateRecipeField: (coffeeId: String, recipeId: String, field: String, value: String) -> Unit,
    onCopyRecipe: () -> Unit,
    onDeleteRecipe: () -> Unit
) {
    Row(
        modifier = Modifier.padding(end = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onOpenWaterPpm,
            modifier = Modifier
                .size(22.dp)
                .testTag("btn_edit_water_ppm_${recipe.id}")
        ) {
            Icon(
                imageVector = Icons.Default.WaterDrop,
                contentDescription = "Edit Water TDS",
                tint = if (recipe.waterPpm.isNotBlank()) CoffeePrimary else CoffeeTextSecondary,
                modifier = Modifier.size(13.dp)
            )
        }
        Box(
            modifier = Modifier
                .background(
                    color = if (recipe.isPublic) CoffeeSuccess.copy(alpha = 0.2f) else CoffeeSurfaceVariant,
                    shape = RoundedCornerShape(999.dp)
                )
                .border(
                    0.75.dp,
                    if (recipe.isPublic) CoffeeSuccess.copy(alpha = 0.6f) else CoffeeBorder,
                    RoundedCornerShape(999.dp)
                )
                .clickable {
                    onUpdateRecipeField(coffeeId, recipe.id, "isPublic", (!recipe.isPublic).toString())
                }
                .padding(horizontal = 5.dp, vertical = 2.dp)
                .testTag("toggle_public_${recipe.id}")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (recipe.isPublic) Icons.Default.Public else Icons.Default.Lock,
                    contentDescription = if (recipe.isPublic) "Public Recipe" else "Private Recipe",
                    tint = if (recipe.isPublic) CoffeeSuccess else CoffeeTextMuted,
                    modifier = Modifier.size(9.dp)
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = if (recipe.isPublic) "Public" else "Private",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (recipe.isPublic) CoffeeSuccess else CoffeeTextSecondary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        IconButton(
            onClick = onCopyRecipe,
            modifier = Modifier
                .size(22.dp)
                .testTag("btn_copy_recipe_${recipe.id}")
        ) {
            Icon(
                imageVector = Icons.Default.ContentCopy,
                contentDescription = copyContentDescription,
                tint = CoffeeTextSecondary,
                modifier = Modifier.size(13.dp)
            )
        }
        IconButton(
            onClick = onDeleteRecipe,
            modifier = Modifier
                .size(22.dp)
                .testTag("btn_delete_recipe_${recipe.id}")
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = deleteContentDescription,
                tint = if (isMarkedForDeletion) haloColor else CoffeeDanger.copy(alpha = 0.8f),
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
fun RecipeGrinderTypeAndField(
    coffeeId: String,
    recipe: RecipeEntity,
    rememberedGrinders: List<String>,
    preferredGrinder: String,
    onUpdateRecipeField: (coffeeId: String, recipeId: String, field: String, value: String) -> Unit,
    onRemoveRememberedGrinder: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var grinderTypeMenuExpanded by remember(recipe.id) { mutableStateOf(false) }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "GRINDER",
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            color = CoffeeTextMuted,
            letterSpacing = 0.4.sp,
            maxLines = 1,
            softWrap = false
        )
        Box {
            Row(
                modifier = Modifier
                    .background(color = CoffeeSurfaceVariant, shape = RoundedCornerShape(5.dp))
                    .border(width = 0.75.dp, color = CoffeeBorder, shape = RoundedCornerShape(5.dp))
                    .clickable { grinderTypeMenuExpanded = true }
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .testTag("btn_grinder_type_${recipe.id}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = recipe.grinderType,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (recipe.grinderType == "Upgrade" || recipe.grinderType == "Other") CoffeePrimary else CoffeeTextSecondary,
                    maxLines = 1,
                    softWrap = false
                )
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "Select grinder type",
                    tint = CoffeeTextSecondary,
                    modifier = Modifier.size(12.dp)
                )
            }
            DropdownMenu(
                expanded = grinderTypeMenuExpanded,
                onDismissRequest = { grinderTypeMenuExpanded = false },
                modifier = Modifier.background(CoffeeSurfaceVariant)
            ) {
                DropdownMenuItem(
                    text = { Text("Original", color = CoffeeText) },
                    onClick = {
                        grinderTypeMenuExpanded = false
                        onUpdateRecipeField(coffeeId, recipe.id, "grinderType", "Original")
                    }
                )
                DropdownMenuItem(
                    text = { Text("Upgrade", color = CoffeePrimary) },
                    onClick = {
                        grinderTypeMenuExpanded = false
                        onUpdateRecipeField(coffeeId, recipe.id, "grinderType", "Upgrade")
                    }
                )
                DropdownMenuItem(
                    text = { Text("Other", color = CoffeePrimary) },
                    onClick = {
                        grinderTypeMenuExpanded = false
                        onUpdateRecipeField(coffeeId, recipe.id, "grinderType", "Other")
                    }
                )
            }
        }
        EditableTextCell(
            value = recipe.grinder,
            label = "Grinder",
            placeholder = "Grinder model",
            onValueChange = { onUpdateRecipeField(coffeeId, recipe.id, "grinder", it) },
            modifier = Modifier
                .weight(1f)
                .testTag("recipe_grinder_${recipe.id}"),
            textStyle = TextStyle(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeText,
                lineHeight = 14.sp
            ),
            singleLine = true,
            displayMaxLines = 2,
            dialogExtraContent = { draft, onDraftChange ->
                ModalSavedEquipmentPickerRow(
                    title = "Saved grinders",
                    options = rememberedGrinders,
                    currentValue = draft,
                    preferredValue = preferredGrinder,
                    onSelect = { onDraftChange(it) },
                    onRemove = onRemoveRememberedGrinder,
                    buttonTestTag = "btn_pick_recipe_grinder_${recipe.id}",
                    optionTestTagPrefix = "option_recipe_grinder_${recipe.id}",
                    contentDescription = "Select saved grinder"
                )
            }
        )
    }
}

@Composable
fun RecipeUpgradeDetailSection(
    coffeeId: String,
    recipe: RecipeEntity,
    onUpdateRecipeField: (coffeeId: String, recipeId: String, field: String, value: String) -> Unit
) {
    if (recipe.grinderType.equals("Upgrade", ignoreCase = true) ||
        recipe.grinderType.equals("Other", ignoreCase = true)
    ) {
        Spacer(modifier = Modifier.height(4.dp))
        Column {
            Text(
                text = "UPGRADED WITH",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeTextMuted,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            EditableTextCell(
                value = recipe.grinderUpgrade,
                label = "Upgrade detail",
                onValueChange = { onUpdateRecipeField(coffeeId, recipe.id, "grinderUpgrade", it) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun RecipeWaterTempAndNotesRow(
    coffeeId: String,
    recipe: RecipeEntity,
    isEspresso: Boolean,
    showWaterPpmDialog: Boolean,
    onOpenWaterPpmDialog: () -> Unit,
    onDismissWaterPpmDialog: () -> Unit,
    onUpdateRecipeField: (coffeeId: String, recipeId: String, field: String, value: String) -> Unit
) {
    var tempUnit by remember(recipe.id) { mutableStateOf(TempDisplayUnit.CELSIUS) }
    val displayedWaterTemp = TempUnitHelper.formatForDisplay(recipe.waterTemp, tempUnit)
    val tempMaxWidth = if (tempUnit == TempDisplayUnit.KELVIN) 58.dp else 46.dp

    val tempControls: @Composable () -> Unit = {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TempUnitTogglePill(
                selectedUnit = tempUnit,
                onSelectUnit = { tempUnit = it },
                containerTestTag = "toggle_temp_unit_${recipe.id}",
                unitTestTag = { unitOption -> "temp_unit_${unitOption.name.lowercase()}_${recipe.id}" }
            )
            EditableTextCell(
                value = displayedWaterTemp,
                label = "Water Temp (${tempUnit.label})",
                placeholder = if (tempUnit == TempDisplayUnit.KELVIN) "366 K" else "93°C",
                onValueChange = { rawInput ->
                    val stored = TempUnitHelper.parseUserInputToCelsiusStorage(rawInput, tempUnit)
                    onUpdateRecipeField(coffeeId, recipe.id, "waterTemp", stored)
                },
                textStyle = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, color = CoffeeText),
                modifier = Modifier
                    .widthIn(min = 34.dp, max = tempMaxWidth)
                    .testTag("recipe_water_temp_${recipe.id}")
            )
            WaterPpmCardBadge(
                waterPpm = recipe.waterPpm,
                onClick = onOpenWaterPpmDialog,
                testTag = "badge_water_ppm_${recipe.id}"
            )
        }
    }

    val notesCell: @Composable (Modifier) -> Unit = { cellModifier ->
        EditableTextCell(
            value = recipe.notes,
            label = "Personal Info (max 200 chars)",
            placeholder = "Personal info",
            onValueChange = { input ->
                val clamped = if (input.length > 200) input.take(200) else input
                onUpdateRecipeField(coffeeId, recipe.id, "notes", clamped)
            },
            modifier = cellModifier.testTag("recipe_notes_${recipe.id}"),
            singleLine = false,
            displayMaxLines = 2,
            textStyle = TextStyle(fontSize = 11.5.sp, lineHeight = 14.sp, color = CoffeeText),
            dialogExtraContent = { draft, _ ->
                Text(
                    text = "${draft.length}/200",
                    fontSize = 11.sp,
                    color = if (draft.length >= 200) CoffeePrimary else CoffeeTextMuted
                )
            }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        if (maxWidth < 235.dp) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                tempControls()
                notesCell(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tempControls()
                notesCell(Modifier.weight(1f))
            }
        }
    }

    if (showWaterPpmDialog) {
        WaterPpmEditDialog(
            initialValue = recipe.waterPpm,
            isEspresso = isEspresso,
            onDismiss = onDismissWaterPpmDialog,
            onSave = { saved ->
                onDismissWaterPpmDialog()
                onUpdateRecipeField(coffeeId, recipe.id, "waterPpm", saved)
            }
        )
    }
}
