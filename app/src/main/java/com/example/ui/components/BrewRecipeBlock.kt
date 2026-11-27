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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Timer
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.BrewPourStageRecord
import com.example.data.local.entity.BrewRecipeCodec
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
import com.example.ui.theme.CoffeeWarning
import com.example.util.TempDisplayUnit
import com.example.util.TempUnitHelper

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
    var grinderTypeMenuExpanded by remember(recipe.id) { mutableStateOf(false) }
    var tempUnit by remember(recipe.id) { mutableStateOf(TempDisplayUnit.CELSIUS) }
    var showWaterPpmDialog by remember(recipe.id) { mutableStateOf(false) }

    val stages = remember(recipe.pourStagesJson) {
        BrewRecipeCodec.decodePourStages(recipe.pourStagesJson)
            .ifEmpty { BrewRecipeCodec.defaultStages(3) }
    }
    val composedTimeSec = remember(stages, recipe.time) {
        val sum = BrewRecipeCodec.sumPourTimeSeconds(stages)
        if (sum > 0) sum else recipe.time.filter { it.isDigit() }.toIntOrNull() ?: 0
    }
    val stagesWaterSumMl = remember(stages) {
        BrewRecipeCodec.sumPourWaterMl(stages)
    }

    val infiniteTransition = rememberInfiniteTransition(label = "brewHalo")
    val haloPulse by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "brewHaloPulse"
    )
    val haloColor = Color(0xFFFF4D4D)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isMarkedForDeletion) {
                    Modifier
                        .drawBehind {
                            drawRoundRect(
                                color = haloColor.copy(alpha = 0.35f * haloPulse),
                                size = size,
                                cornerRadius = CornerRadius(10.dp.toPx()),
                                style = Stroke(width = 6.dp.toPx())
                            )
                        }
                        .background(color = Color(0xFF381A1A), shape = RoundedCornerShape(10.dp))
                        .border(
                            width = 2.dp,
                            color = haloColor.copy(alpha = haloPulse),
                            shape = RoundedCornerShape(10.dp)
                        )
                } else {
                    Modifier
                        .background(color = CoffeeBackground, shape = RoundedCornerShape(10.dp))
                        .border(width = 1.dp, color = CoffeePrimary.copy(alpha = 0.45f), shape = RoundedCornerShape(10.dp))
                }
            )
            .padding(horizontal = 7.dp, vertical = 5.dp)
            .testTag("recipe_block_${recipe.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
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
                            .background(CoffeePrimary.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                            .border(1.dp, CoffeePrimary.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                            .testTag("badge_brew_recipe_${recipe.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WaterDrop,
                            contentDescription = "Brew recipe",
                            tint = CoffeePrimary,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "BREW",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeePrimary,
                            letterSpacing = 0.5.sp
                        )
                    }

                    // Brew Method Selector (V60, Snap, Chemex, etc.)
                    Box {
                        Row(
                            modifier = Modifier
                                .background(CoffeeSurfaceVariant, RoundedCornerShape(6.dp))
                                .border(1.dp, CoffeeBorder, RoundedCornerShape(6.dp))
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
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Select brew method",
                                tint = CoffeeTextSecondary,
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
                                            color = if (selected) CoffeePrimary else CoffeeText,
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

                Row(
                    modifier = Modifier.padding(end = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { showWaterPpmDialog = true },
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
                            contentDescription = "Copy Brew Recipe",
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
                            contentDescription = "Delete Brew Recipe",
                            tint = if (isMarkedForDeletion) haloColor else CoffeeDanger.copy(alpha = 0.8f),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Grinder row: GRINDER label + compact Original/Upgrade button + Grinder field on same row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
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
                            color = if (recipe.grinderType == "Upgrade") CoffeePrimary else CoffeeTextSecondary,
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

            if (recipe.grinderType == "Upgrade") {
                Spacer(modifier = Modifier.height(5.dp))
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

            Spacer(modifier = Modifier.height(3.dp))

            // Brew KPI Row: Dose, Target Water (ml), Yield (ml), Total Time (composed sum of pours)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                RecipeParamCell(
                    label = "DOSE (G)",
                    value = recipe.dose,
                    onValueChange = { onUpdateRecipeField(coffeeId, recipe.id, "dose", it) },
                    modifier = Modifier.weight(0.9f)
                )
                RecipeParamCell(
                    label = "TARGET (ML)",
                    value = recipe.targetWaterMl.ifBlank { stagesWaterSumMl.takeIf { it > 0 }?.toString() ?: "" },
                    onValueChange = { onUpdateRecipeField(coffeeId, recipe.id, "targetWaterMl", it) },
                    modifier = Modifier.weight(1f)
                )
                RecipeParamCell(
                    label = "YIELD (ML)",
                    value = recipe.yieldMl,
                    onValueChange = { onUpdateRecipeField(coffeeId, recipe.id, "yieldMl", it) },
                    modifier = Modifier.weight(1f)
                )
                Column(modifier = Modifier.weight(0.9f)) {
                    Text(
                        text = "TOTAL TIME",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeTextMuted,
                        letterSpacing = 0.5.sp,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CoffeePrimary.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                            .border(0.5.dp, CoffeePrimary.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                            .testTag("brew_total_time_${recipe.id}")
                    ) {
                        Text(
                            text = if (composedTimeSec > 0) "${composedTimeSec}s" else recipe.time.ifBlank { "0s" },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = CoffeePrimary,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Compact Table-Aligned Pour-Overs Section (1 row per pour: Stage | Snap | ML | Time | Wait)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CoffeeSurfaceVariant.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                    .border(0.5.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .testTag("brew_pour_stages_${recipe.id}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "POUR-OVERS (${stages.size}) · ${composedTimeSec}s · ${stagesWaterSumMl}ml",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary,
                        letterSpacing = 0.4.sp
                    )
                    if (stages.size < 6) {
                        Row(
                            modifier = Modifier
                                .background(CoffeePrimary.copy(alpha = 0.14f), RoundedCornerShape(5.dp))
                                .border(0.5.dp, CoffeePrimary.copy(alpha = 0.5f), RoundedCornerShape(5.dp))
                                .clickable {
                                    val nextStep = stages.size + 1
                                    val updated = stages + BrewPourStageRecord(
                                        stepNumber = nextStep,
                                        label = if (nextStep == 1) "Bloom" else "Pour $nextStep",
                                        waterMl = "50",
                                        timeSec = 30
                                    )
                                    onUpdateBrewPourStages(coffeeId, recipe.id, updated)
                                }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .testTag("btn_add_brew_pour_${recipe.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add pour stage",
                                tint = CoffeePrimary,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = "Pour",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeePrimary
                            )
                        }
                    }
                }

                val isSnapRecipe = recipe.brewMethod.equals("Snap", ignoreCase = true)
                val showWaitColumn = stages.size > 1

                Spacer(modifier = Modifier.height(3.dp))

                // Compact column header strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "STAGE",
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeTextMuted,
                        letterSpacing = 0.3.sp,
                        maxLines = 1,
                        modifier = Modifier.weight(if (isSnapRecipe) 1.35f else 1.55f)
                    )
                    if (isSnapRecipe) {
                        Text(
                            text = "SNAP",
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeTextMuted,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.weight(0.62f)
                        )
                    }
                    Text(
                        text = "ML",
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeTextMuted,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.weight(0.76f)
                    )
                    Text(
                        text = "TIME(S)",
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeTextMuted,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.weight(0.68f)
                    )
                    if (showWaitColumn) {
                        Text(
                            text = "WAIT(S)",
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeWarning.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.weight(0.70f)
                        )
                        Spacer(modifier = Modifier.width(20.dp))
                    }
                }

                Spacer(modifier = Modifier.height(1.dp))

                stages.forEachIndexed { idx, stage ->
                    val nextLabel = stages.getOrNull(idx + 1)?.label
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 1.dp)
                            .testTag("brew_pour_stage_${recipe.id}_${stage.stepNumber}"),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "#${stage.stepNumber} ${stage.label}",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CoffeeText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(if (isSnapRecipe) 1.35f else 1.55f)
                        )
                        if (isSnapRecipe) {
                            RecipeStageSnapDropdown(
                                recipeId = recipe.id,
                                stepNumber = stage.stepNumber,
                                snapCount = (stage.snaps ?: 0).coerceIn(0, 6),
                                modifier = Modifier.weight(0.62f),
                                onSelectSnapCount = { newSnaps ->
                                    val updated = stages.mapIndexed { i, item ->
                                        if (i == idx) item.copy(snaps = newSnaps.takeIf { it > 0 }) else item
                                    }
                                    onUpdateBrewPourStages(coffeeId, recipe.id, updated)
                                }
                            )
                        }
                        EditableTextCell(
                            value = stage.waterMl,
                            label = "Pour ${stage.stepNumber} Water (ml)",
                            placeholder = "0",
                            onValueChange = { newMl ->
                                val updated = stages.mapIndexed { i, item ->
                                    if (i == idx) item.copy(waterMl = newMl.trim()) else item
                                }
                                onUpdateBrewPourStages(coffeeId, recipe.id, updated)
                            },
                            modifier = Modifier.weight(0.76f),
                            textStyle = TextStyle(
                                fontSize = 10.5.sp,
                                color = CoffeeText,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center
                            )
                        )
                        EditableTextCell(
                            value = stage.timeSec.toString(),
                            label = "Pour ${stage.stepNumber} Time (s)",
                            placeholder = "0",
                            onValueChange = { rawSec ->
                                val parsedSec = rawSec.filter { it.isDigit() }.toIntOrNull()?.coerceAtLeast(0) ?: 0
                                val updated = stages.mapIndexed { i, item ->
                                    if (i == idx) item.copy(timeSec = parsedSec) else item
                                }
                                onUpdateBrewPourStages(coffeeId, recipe.id, updated)
                            },
                            modifier = Modifier.weight(0.68f),
                            textStyle = TextStyle(
                                fontSize = 10.5.sp,
                                color = CoffeePrimary,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                textAlign = TextAlign.Center
                            )
                        )
                        if (showWaitColumn) {
                            if (nextLabel != null) {
                                EditableTextCell(
                                    value = stage.waitSec.toString(),
                                    label = "Wait Before $nextLabel (s)",
                                    placeholder = "0",
                                    onValueChange = { rawWait ->
                                        val parsedWait = rawWait.filter { it.isDigit() }.toIntOrNull()?.coerceIn(0, 600) ?: 0
                                        val updated = stages.mapIndexed { i, item ->
                                            if (i == idx) item.copy(waitSec = parsedWait) else item
                                        }
                                        onUpdateBrewPourStages(coffeeId, recipe.id, updated)
                                    },
                                    modifier = Modifier
                                        .weight(0.70f)
                                        .testTag("brew_pour_wait_${recipe.id}_${stage.stepNumber}"),
                                    textStyle = TextStyle(
                                        fontSize = 10.5.sp,
                                        color = if (stage.waitSec > 0) CoffeeWarning else CoffeeTextMuted,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        textAlign = TextAlign.Center
                                    ),
                                    dialogExtraContent = { draft, onDraftChange ->
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = "Quick presets (seconds)",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = CoffeeTextMuted
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                listOf(0, 10, 15, 20, 30, 45).forEach { presetSec ->
                                                    val chosen = draft.trim() == presetSec.toString()
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .background(
                                                                if (chosen) CoffeePrimary.copy(alpha = 0.2f) else CoffeeSurfaceVariant,
                                                                RoundedCornerShape(6.dp)
                                                            )
                                                            .border(
                                                                0.75.dp,
                                                                if (chosen) CoffeePrimary else CoffeeBorder,
                                                                RoundedCornerShape(6.dp)
                                                            )
                                                            .clickable { onDraftChange(presetSec.toString()) }
                                                            .padding(vertical = 5.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = "${presetSec}s",
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (chosen) CoffeePrimary else CoffeeText
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                )
                            } else {
                                Box(
                                    modifier = Modifier.weight(0.70f),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("—", fontSize = 10.sp, color = CoffeeTextMuted)
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .background(Color.Transparent, RoundedCornerShape(4.dp))
                                    .clickable {
                                        val remaining = stages.filterIndexed { i, _ -> i != idx }.mapIndexed { newIdx, item ->
                                            val step = newIdx + 1
                                            val label = if (stages.size - 1 >= 2 && step == 1) "Bloom"
                                            else if (item.label.startsWith("Pour ")) "Pour $step"
                                            else item.label
                                            item.copy(stepNumber = step, label = label)
                                        }
                                        onUpdateBrewPourStages(coffeeId, recipe.id, remaining)
                                    }
                                    .testTag("btn_remove_brew_pour_${recipe.id}_${stage.stepNumber}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Remove pour ${stage.stepNumber}",
                                    tint = CoffeeTextMuted,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(3.dp))

            // Water Temp Row ([°C | K] toggle)
            val displayedWaterTemp = TempUnitHelper.formatForDisplay(recipe.waterTemp, tempUnit)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .background(CoffeeSurfaceVariant, RoundedCornerShape(6.dp))
                        .border(0.5.dp, CoffeeBorder, RoundedCornerShape(6.dp))
                        .padding(2.dp)
                        .testTag("toggle_temp_unit_${recipe.id}"),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TempDisplayUnit.entries.forEach { unitOption ->
                        val isActive = tempUnit == unitOption
                        Box(
                            modifier = Modifier
                                .size(width = 24.dp, height = 22.dp)
                                .background(
                                    color = if (isActive) CoffeePrimary else Color.Transparent,
                                    shape = RoundedCornerShape(4.dp)
                                )
                                .clickable { tempUnit = unitOption }
                                .testTag("temp_unit_${unitOption.name.lowercase()}_${recipe.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = unitOption.label,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isActive) CoffeeBackground else CoffeeTextMuted,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                Text(
                    text = "WATER TEMP",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeTextMuted,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                    softWrap = false
                )
                EditableTextCell(
                    value = displayedWaterTemp,
                    label = "Water Temp (${tempUnit.label})",
                    placeholder = if (tempUnit == TempDisplayUnit.KELVIN) "e.g. 366.15 K" else "e.g. 93°C",
                    onValueChange = { rawInput ->
                        val stored = TempUnitHelper.parseUserInputToCelsiusStorage(rawInput, tempUnit)
                        onUpdateRecipeField(coffeeId, recipe.id, "waterTemp", stored)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("recipe_water_temp_${recipe.id}")
                )
                WaterPpmCardBadge(
                    waterPpm = recipe.waterPpm,
                    onClick = { showWaterPpmDialog = true },
                    testTag = "badge_water_ppm_${recipe.id}"
                )
            }

            Spacer(modifier = Modifier.height(3.dp))

            // Personal Memo (strictly user personal notes — never auto-populated with brew recipe breakdown)
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PERSONAL MEMO",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeTextMuted,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = "${recipe.notes.length}/200",
                        fontSize = 9.sp,
                        color = if (recipe.notes.length >= 200) CoffeePrimary else CoffeeTextMuted
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                EditableTextCell(
                    value = recipe.notes,
                    label = "Personal Memo (max 200 chars)",
                    onValueChange = { input ->
                        val clamped = if (input.length > 200) input.take(200) else input
                        onUpdateRecipeField(coffeeId, recipe.id, "notes", clamped)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recipe_notes_${recipe.id}"),
                    singleLine = false,
                    textStyle = TextStyle(fontSize = 12.sp, color = CoffeeText)
                )
            }
        }
    }

    if (showWaterPpmDialog) {
        WaterPpmEditDialog(
            initialValue = recipe.waterPpm,
            isEspresso = false,
            onDismiss = { showWaterPpmDialog = false },
            onSave = { saved ->
                showWaterPpmDialog = false
                onUpdateRecipeField(coffeeId, recipe.id, "waterPpm", saved)
            }
        )
    }
}

@Composable
private fun RecipeStageSnapDropdown(
    recipeId: String,
    stepNumber: Int,
    snapCount: Int,
    modifier: Modifier = Modifier,
    onSelectSnapCount: (Int) -> Unit
) {
    var expanded by remember(recipeId, stepNumber) { mutableStateOf(false) }
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CoffeeBackground, RoundedCornerShape(5.dp))
                .border(
                    width = 0.75.dp,
                    color = if (snapCount > 0) CoffeePrimary else CoffeeBorder,
                    shape = RoundedCornerShape(5.dp)
                )
                .clickable { expanded = true }
                .padding(horizontal = 4.dp, vertical = 2.dp)
                .testTag("dropdown_recipe_pour_snap_${recipeId}_$stepNumber"),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$snapCount",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (snapCount > 0) CoffeePrimary else CoffeeText,
                maxLines = 1,
                softWrap = false
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = "Select Snap count for pour $stepNumber",
                tint = CoffeeTextSecondary,
                modifier = Modifier.size(12.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(CoffeeSurfaceVariant)
        ) {
            (0..6).forEach { count ->
                val isSelected = snapCount == count
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "$count",
                            color = if (isSelected) CoffeePrimary else CoffeeText,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 12.sp
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelectSnapCount(count)
                    },
                    modifier = Modifier.testTag("option_recipe_pour_snap_${recipeId}_${stepNumber}_$count")
                )
            }
        }
    }
}
