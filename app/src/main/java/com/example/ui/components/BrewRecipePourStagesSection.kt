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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DeleteOutline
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.BrewPourStageRecord
import com.example.data.local.entity.RecipeEntity
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeBrewAccent
import com.example.ui.theme.CoffeeBrewBorder
import com.example.ui.theme.CoffeeBrewSurfaceVariant
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.ui.theme.CoffeeWarning

@Composable
internal fun BrewRecipePourStagesSection(
    coffeeId: String,
    recipe: RecipeEntity,
    stages: List<BrewPourStageRecord>,
    composedTimeSec: Int,
    stagesWaterSumMl: Int,
    onUpdateBrewPourStages: (coffeeId: String, recipeId: String, stages: List<BrewPourStageRecord>) -> Unit,
    formattedTotalTime: String = "${composedTimeSec}s"
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoffeeBrewSurfaceVariant.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
            .border(0.5.dp, CoffeeBrewBorder.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .testTag("brew_pour_stages_${recipe.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "POUR-OVERS (${stages.size}) · $formattedTotalTime · ${stagesWaterSumMl}ml",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeBrewAccent,
                letterSpacing = 0.4.sp
            )
            if (stages.size < 6) {
                Row(
                    modifier = Modifier
                        .background(CoffeeBrewAccent.copy(alpha = 0.14f), RoundedCornerShape(5.dp))
                        .border(0.5.dp, CoffeeBrewBorder, RoundedCornerShape(5.dp))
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
                        tint = CoffeeBrewAccent,
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "Pour",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeBrewAccent
                    )
                }
            }
        }

        val isSnapRecipe = recipe.brewMethod.equals("Snap", ignoreCase = true)
        val showWaitColumn = stages.size > 1

        Spacer(modifier = Modifier.height(3.dp))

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
                        color = CoffeeBrewAccent,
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
