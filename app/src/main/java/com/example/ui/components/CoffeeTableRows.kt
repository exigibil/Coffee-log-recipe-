package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.BrewRecipeCodec
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.isBrewRecipe
import com.example.data.local.relation.CoffeeWithRecipes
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

@Composable
internal fun CoffeeTableHeaderRow(
    tableTempUnit: TempDisplayUnit,
    onToggleTempUnit: () -> Unit
) {
    Row(
        modifier = Modifier
            .background(CoffeeSurfaceVariant)
            .border(width = 1.dp, color = CoffeeBorder)
            .padding(vertical = 10.dp, horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TableHeaderCell("ROASTER", 140.dp)
        TableHeaderCell("COFFEE", 150.dp)
        TableHeaderCell("COUNTRY", 110.dp)
        TableHeaderCell("REGION", 130.dp)
        TableHeaderCell("ALTITUDE", 100.dp)
        TableHeaderCell("FARM", 130.dp)
        TableHeaderCell("PROCESS", 110.dp)
        TableHeaderCell("VARIETY", 120.dp)
        TableHeaderCell("ROAST LEVEL", 100.dp)
        TableHeaderCell("GRINDER", 140.dp)
        TableHeaderCell("TYPE", 90.dp)
        TableHeaderCell("UPGRADE", 120.dp)
        TableHeaderCell("MACHINE / METHOD", 130.dp)
        TableHeaderCell("DOSE", 70.dp)
        TableHeaderCell("YIELD / TARGET", 110.dp)
        TableHeaderCell("TIME / POURS", 130.dp)
        TableHeaderCell("GRIND", 80.dp)
        TableHeaderCell("ROAST", 105.dp)
        Row(
            modifier = Modifier.width(105.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "TEMP",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeTextMuted,
                letterSpacing = 0.5.sp
            )
            Box(
                modifier = Modifier
                    .background(CoffeePrimary.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                    .border(0.5.dp, CoffeePrimary.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                    .clickable(onClick = onToggleTempUnit)
                    .padding(horizontal = 5.dp, vertical = 1.dp)
                    .testTag("table_toggle_temp_unit")
            ) {
                Text(
                    text = tableTempUnit.label,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeePrimary
                )
            }
        }
        TableHeaderCell("COFFEE NOTES", 160.dp)
        TableHeaderCell("PERSONAL MEMO", 180.dp)
        TableHeaderCell("VISIBILITY", 85.dp)
        TableHeaderCell("ACTIONS", 110.dp)
    }
}

@Composable
internal fun CoffeeTableDataRow(
    row: TableRowItem,
    roasterObj: RoasterEntity?,
    isMarkedForDeletion: Boolean,
    haloPulse: Float,
    haloColor: Color,
    tableTempUnit: TempDisplayUnit,
    onEditOrigin: (CoffeeEntity) -> Unit,
    onUpdateCoffeeField: (coffeeId: String, field: String, value: String) -> Unit,
    onUpdateRecipeField: (coffeeId: String, recipeId: String, field: String, value: String) -> Unit,
    onCopyCoffee: (coffee: CoffeeWithRecipes, recipe: RecipeEntity?) -> Unit,
    onAddRecipe: (coffeeId: String) -> Unit,
    onRequestDeleteRecipe: (coffeeId: String, recipeId: String) -> Unit
) {
    val c = row.coffeeWithRecipes.coffee
    val r = row.recipe

    Row(
        modifier = Modifier
            .then(
                if (isMarkedForDeletion) {
                    Modifier
                        .drawBehind {
                            drawRoundRect(
                                color = haloColor.copy(alpha = 0.35f * haloPulse),
                                size = size,
                                cornerRadius = CornerRadius(4.dp.toPx()),
                                style = Stroke(width = 4.dp.toPx())
                            )
                        }
                        .background(Color(0xFF381A1A))
                        .border(width = 1.5.dp, color = haloColor.copy(alpha = haloPulse))
                } else {
                    Modifier
                        .border(width = 0.5.dp, color = CoffeeBorder.copy(alpha = 0.5f))
                        .background(CoffeeBackground)
                }
            )
            .padding(vertical = 6.dp, horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.width(140.dp)) {
            RoasterChip(roasterName = c.roaster, roaster = roasterObj)
        }
        Box(modifier = Modifier.width(150.dp).padding(horizontal = 4.dp)) {
            EditableTextCell(
                value = c.name,
                label = "Coffee Name",
                onValueChange = { onUpdateCoffeeField(c.id, "name", it) }
            )
        }
        Box(
            modifier = Modifier
                .width(110.dp)
                .padding(horizontal = 4.dp)
                .clickable { onEditOrigin(c) }
        ) {
            Text(
                text = c.displayCountry.ifBlank { "Country…" },
                fontSize = 12.sp,
                color = if (c.displayCountry.isNotBlank()) CoffeeText else CoffeeTextMuted
            )
        }
        Box(
            modifier = Modifier
                .width(130.dp)
                .padding(horizontal = 4.dp)
                .clickable { onEditOrigin(c) }
        ) {
            Text(
                text = c.displayZone.ifBlank { "Region…" },
                fontSize = 12.sp,
                color = if (c.displayZone.isNotBlank()) CoffeeText else CoffeeTextMuted
            )
        }
        Box(modifier = Modifier.width(100.dp).padding(horizontal = 4.dp)) {
            EditableTextCell(
                value = if (c.altitude.isNotBlank()) c.altitude else c.displayAltitude,
                label = "Altitude",
                onValueChange = { onUpdateCoffeeField(c.id, "altitude", it) }
            )
        }
        Box(modifier = Modifier.width(130.dp).padding(horizontal = 4.dp)) {
            EditableTextCell(
                value = c.farm,
                label = "Farm / Estate",
                onValueChange = { onUpdateCoffeeField(c.id, "farm", it) }
            )
        }
        Box(modifier = Modifier.width(110.dp).padding(horizontal = 4.dp)) {
            EditableTextCell(
                value = c.process,
                label = "Process",
                onValueChange = { onUpdateCoffeeField(c.id, "process", it) }
            )
        }
        Box(modifier = Modifier.width(120.dp).padding(horizontal = 4.dp)) {
            EditableTextCell(
                value = c.variety,
                label = "Variety",
                onValueChange = { onUpdateCoffeeField(c.id, "variety", it) }
            )
        }
        Box(modifier = Modifier.width(100.dp).padding(horizontal = 4.dp)) {
            EditableTextCell(
                value = c.roastLevel,
                label = "Roast Level",
                onValueChange = { onUpdateCoffeeField(c.id, "roastLevel", it) }
            )
        }
        Box(modifier = Modifier.width(140.dp).padding(horizontal = 4.dp)) {
            EditableTextCell(
                value = r.grinder,
                label = "Grinder",
                onValueChange = { onUpdateRecipeField(c.id, r.id, "grinder", it) }
            )
        }
        Box(modifier = Modifier.width(90.dp).padding(horizontal = 4.dp)) {
            Text(
                text = r.grinderType,
                fontSize = 12.sp,
                color = CoffeeTextSecondary,
                fontWeight = FontWeight.SemiBold
            )
        }
        Box(modifier = Modifier.width(120.dp).padding(horizontal = 4.dp)) {
            EditableTextCell(
                value = r.grinderUpgrade,
                label = "Upgrade",
                onValueChange = { onUpdateRecipeField(c.id, r.id, "grinderUpgrade", it) }
            )
        }
        Box(modifier = Modifier.width(130.dp).padding(horizontal = 4.dp)) {
            if (r.isBrewRecipe()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "BREW",
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary,
                        modifier = Modifier
                            .background(CoffeePrimary.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                    EditableTextCell(
                        value = r.brewMethod,
                        label = "Brew Method",
                        placeholder = "V60 / Snap",
                        onValueChange = { onUpdateRecipeField(c.id, r.id, "brewMethod", it) },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                EditableTextCell(
                    value = r.machine,
                    label = "Machine",
                    onValueChange = { onUpdateRecipeField(c.id, r.id, "machine", it) }
                )
            }
        }
        Box(modifier = Modifier.width(70.dp).padding(horizontal = 4.dp)) {
            EditableTextCell(
                value = r.dose,
                label = "Dose",
                onValueChange = { onUpdateRecipeField(c.id, r.id, "dose", it) }
            )
        }
        Box(modifier = Modifier.width(110.dp).padding(horizontal = 4.dp)) {
            if (r.isBrewRecipe()) {
                Column {
                    EditableTextCell(
                        value = r.yieldMl,
                        label = "Yield (ml)",
                        onValueChange = { onUpdateRecipeField(c.id, r.id, "yieldMl", it) }
                    )
                    if (r.targetWaterMl.isNotBlank()) {
                        Text(
                            text = "Target ${r.targetWaterMl}ml",
                            fontSize = 9.sp,
                            color = CoffeePrimary
                        )
                    }
                }
            } else {
                EditableTextCell(
                    value = r.yieldMl,
                    label = "Yield",
                    onValueChange = { onUpdateRecipeField(c.id, r.id, "yieldMl", it) }
                )
            }
        }
        Box(modifier = Modifier.width(130.dp).padding(horizontal = 4.dp)) {
            if (r.isBrewRecipe()) {
                val stages = remember(r.pourStagesJson) { BrewRecipeCodec.decodePourStages(r.pourStagesJson) }
                val composedSec = BrewRecipeCodec.sumPourTimeSeconds(stages)
                val displayTime = if (composedSec > 0) "${composedSec}s" else r.time
                Column {
                    Text(
                        text = displayTime.ifBlank { "0s" },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary
                    )
                    if (stages.isNotEmpty()) {
                        Text(
                            text = stages.mapIndexed { sIdx, st ->
                                val base = "${st.waterMl.ifBlank { "0" }}ml/${st.timeSec}s"
                                if (sIdx < stages.lastIndex && st.waitSec > 0) "$base+${st.waitSec}sw" else base
                            }.joinToString(" · "),
                            fontSize = 9.sp,
                            color = CoffeeTextMuted,
                            maxLines = 1
                        )
                    }
                }
            } else {
                EditableTextCell(
                    value = r.time,
                    label = "Time",
                    onValueChange = { onUpdateRecipeField(c.id, r.id, "time", it) }
                )
            }
        }
        Box(modifier = Modifier.width(80.dp).padding(horizontal = 4.dp)) {
            EditableTextCell(
                value = r.grindSetting,
                label = "Grind",
                onValueChange = { onUpdateRecipeField(c.id, r.id, "grindSetting", it) }
            )
        }
        Box(modifier = Modifier.width(105.dp).padding(horizontal = 4.dp)) {
            RoastProfileSelectorCell(
                selectedProfile = r.roast,
                onProfileSelected = { onUpdateRecipeField(c.id, r.id, "roast", it) },
                testTag = "table_roast_profile_${r.id}"
            )
        }
        Box(modifier = Modifier.width(105.dp).padding(horizontal = 4.dp)) {
            val displayedTemp = TempUnitHelper.formatForDisplay(r.waterTemp, tableTempUnit)
            EditableTextCell(
                value = displayedTemp,
                label = "Water Temp (${tableTempUnit.label})",
                placeholder = if (tableTempUnit == TempDisplayUnit.KELVIN) "366.15 K" else "93°C",
                onValueChange = { rawInput ->
                    val stored = TempUnitHelper.parseUserInputToCelsiusStorage(rawInput, tableTempUnit)
                    onUpdateRecipeField(c.id, r.id, "waterTemp", stored)
                }
            )
        }
        Box(modifier = Modifier.width(160.dp).padding(horizontal = 4.dp)) {
            EditableTextCell(
                value = c.notes,
                label = "Coffee Notes",
                onValueChange = { onUpdateCoffeeField(c.id, "notes", it) }
            )
        }
        Box(modifier = Modifier.width(180.dp).padding(horizontal = 4.dp)) {
            EditableTextCell(
                value = r.notes,
                label = "Personal Memo",
                onValueChange = { input ->
                    val clamped = if (input.length > 200) input.take(200) else input
                    onUpdateRecipeField(c.id, r.id, "notes", clamped)
                }
            )
        }
        Box(
            modifier = Modifier
                .width(85.dp)
                .padding(horizontal = 4.dp)
        ) {
            val missingPublic = com.example.data.model.PublicRecipeValidator.missingPublishFields(r)
            val canPublish = r.isPublic || missingPublic.isEmpty()
            Box(
                modifier = Modifier
                    .background(
                        color = if (r.isPublic) CoffeeSuccess.copy(alpha = 0.2f) else CoffeeSurfaceVariant,
                        shape = RoundedCornerShape(999.dp)
                    )
                    .border(
                        1.dp,
                        if (r.isPublic) CoffeeSuccess.copy(alpha = 0.6f)
                        else if (canPublish) CoffeeBorder
                        else CoffeeBorder.copy(alpha = 0.55f),
                        RoundedCornerShape(999.dp)
                    )
                    .clickable {
                        onUpdateRecipeField(c.id, r.id, "isPublic", (!r.isPublic).toString())
                    }
                    .padding(horizontal = 6.dp, vertical = 3.dp)
                    .testTag("table_toggle_public_${r.id}")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (r.isPublic) Icons.Default.Public else Icons.Default.Lock,
                        contentDescription = null,
                        tint = if (r.isPublic) CoffeeSuccess else CoffeeTextMuted,
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = if (r.isPublic) "Public" else "Private",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            r.isPublic -> CoffeeSuccess
                            canPublish -> CoffeeTextSecondary
                            else -> CoffeeTextMuted
                        }
                    )
                }
            }
        }
        Row(
            modifier = Modifier.width(110.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onCopyCoffee(row.coffeeWithRecipes, r) },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Copy Recipe",
                    tint = CoffeeTextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(
                onClick = { onAddRecipe(c.id) },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add Recipe",
                    tint = CoffeeTextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(
                onClick = { onRequestDeleteRecipe(c.id, r.id) },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Delete Recipe",
                    tint = if (isMarkedForDeletion) haloColor else CoffeeDanger.copy(alpha = 0.85f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun TableHeaderCell(text: String, width: Dp) {
    Text(
        text = text,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = CoffeeTextMuted,
        letterSpacing = 0.5.sp,
        modifier = Modifier.width(width)
    )
}
