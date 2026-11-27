package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.BrewRecipeCodec
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.isBrewRecipe
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.util.TempDisplayUnit
import com.example.util.TempUnitHelper

data class TableRowItem(
    val coffeeWithRecipes: CoffeeWithRecipes,
    val recipe: RecipeEntity
)

@Composable
fun CoffeeTableView(
    coffees: List<CoffeeWithRecipes>,
    roasters: List<RoasterEntity>,
    onUpdateCoffeeField: (coffeeId: String, field: String, value: String) -> Unit,
    onUpdateRecipeField: (coffeeId: String, recipeId: String, field: String, value: String) -> Unit,
    onAddRecipe: (coffeeId: String) -> Unit,
    onDeleteRecipe: (coffeeId: String, recipeId: String) -> Unit,
    onCopyCoffee: (coffee: CoffeeWithRecipes, recipe: RecipeEntity?) -> Unit,
    modifier: Modifier = Modifier,
    onUpdateCoffeeOrigin: ((coffeeId: String, country: String, region: String) -> Unit)? = null,
    onCustomRegionAdded: ((country: String, region: String) -> Unit)? = null
) {
    val tableRows = coffees.flatMap { cwr ->
        cwr.recipes.map { recipe -> TableRowItem(cwr, recipe) }
    }
    val hScroll = rememberScrollState()

    var recipeToDelete by remember { mutableStateOf<Pair<String, String>?>(null) } // (coffeeId, recipeId)
    var editingOriginCoffee by remember { mutableStateOf<com.example.data.local.entity.CoffeeEntity?>(null) }
    var tableTempUnit by remember { mutableStateOf(TempDisplayUnit.CELSIUS) }

    val infiniteTransition = rememberInfiniteTransition(label = "tableHalo")
    val haloPulse by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tableHaloPulse"
    )
    val haloColor = Color(0xFFFF4D4D)

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .border(width = 1.dp, color = CoffeeBorder, shape = RoundedCornerShape(10.dp))
                .background(color = CoffeeSurface, shape = RoundedCornerShape(10.dp))
                .testTag("coffee_table_view")
        ) {
            Column(
                modifier = Modifier.horizontalScroll(hScroll)
            ) {
                // Table Header Row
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
                                .clickable {
                                    tableTempUnit = if (tableTempUnit == TempDisplayUnit.CELSIUS) {
                                        TempDisplayUnit.KELVIN
                                    } else {
                                        TempDisplayUnit.CELSIUS
                                    }
                                }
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

                // Table Data Rows
                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    items(tableRows, key = { it.recipe.id }) { row ->
                        val c = row.coffeeWithRecipes.coffee
                        val r = row.recipe
                        val roasterObj = roasters.find { it.name == c.roaster }
                        val isMarkedForDeletion = recipeToDelete?.second == r.id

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
                        // Roaster
                        Box(modifier = Modifier.width(140.dp)) {
                            RoasterChip(roasterName = c.roaster, roaster = roasterObj)
                        }
                        // Coffee Name
                        Box(modifier = Modifier.width(150.dp).padding(horizontal = 4.dp)) {
                            EditableTextCell(
                                value = c.name,
                                label = "Coffee Name",
                                onValueChange = { onUpdateCoffeeField(c.id, "name", it) }
                            )
                        }
                        // Origin Country
                        Box(
                            modifier = Modifier
                                .width(110.dp)
                                .padding(horizontal = 4.dp)
                                .clickable { editingOriginCoffee = c }
                        ) {
                            Text(
                                text = c.displayCountry.ifBlank { "Country…" },
                                fontSize = 12.sp,
                                color = if (c.displayCountry.isNotBlank()) CoffeeText else CoffeeTextMuted
                            )
                        }
                        // Region
                        Box(
                            modifier = Modifier
                                .width(130.dp)
                                .padding(horizontal = 4.dp)
                                .clickable { editingOriginCoffee = c }
                        ) {
                            Text(
                                text = c.displayZone.ifBlank { "Region…" },
                                fontSize = 12.sp,
                                color = if (c.displayZone.isNotBlank()) CoffeeText else CoffeeTextMuted
                            )
                        }
                        // Altitude
                        Box(modifier = Modifier.width(100.dp).padding(horizontal = 4.dp)) {
                            EditableTextCell(
                                value = if (c.altitude.isNotBlank()) c.altitude else c.displayAltitude,
                                label = "Altitude",
                                onValueChange = { onUpdateCoffeeField(c.id, "altitude", it) }
                            )
                        }
                        // Farm
                        Box(modifier = Modifier.width(130.dp).padding(horizontal = 4.dp)) {
                            EditableTextCell(
                                value = c.farm,
                                label = "Farm / Estate",
                                onValueChange = { onUpdateCoffeeField(c.id, "farm", it) }
                            )
                        }
                        // Process
                        Box(modifier = Modifier.width(110.dp).padding(horizontal = 4.dp)) {
                            EditableTextCell(
                                value = c.process,
                                label = "Process",
                                onValueChange = { onUpdateCoffeeField(c.id, "process", it) }
                            )
                        }
                        // Variety
                        Box(modifier = Modifier.width(120.dp).padding(horizontal = 4.dp)) {
                            EditableTextCell(
                                value = c.variety,
                                label = "Variety",
                                onValueChange = { onUpdateCoffeeField(c.id, "variety", it) }
                            )
                        }
                        // Roast Level
                        Box(modifier = Modifier.width(100.dp).padding(horizontal = 4.dp)) {
                            EditableTextCell(
                                value = c.roastLevel,
                                label = "Roast Level",
                                onValueChange = { onUpdateCoffeeField(c.id, "roastLevel", it) }
                            )
                        }
                        // Grinder
                        Box(modifier = Modifier.width(140.dp).padding(horizontal = 4.dp)) {
                            EditableTextCell(
                                value = r.grinder,
                                label = "Grinder",
                                onValueChange = { onUpdateRecipeField(c.id, r.id, "grinder", it) }
                            )
                        }
                        // Grinder Type
                        Box(modifier = Modifier.width(90.dp).padding(horizontal = 4.dp)) {
                            Text(
                                text = r.grinderType,
                                fontSize = 12.sp,
                                color = CoffeeTextSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        // Upgrade detail
                        Box(modifier = Modifier.width(120.dp).padding(horizontal = 4.dp)) {
                            EditableTextCell(
                                value = r.grinderUpgrade,
                                label = "Upgrade",
                                onValueChange = { onUpdateRecipeField(c.id, r.id, "grinderUpgrade", it) }
                            )
                        }
                        // Machine or Brew Method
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
                        // Dose
                        Box(modifier = Modifier.width(70.dp).padding(horizontal = 4.dp)) {
                            EditableTextCell(
                                value = r.dose,
                                label = "Dose",
                                onValueChange = { onUpdateRecipeField(c.id, r.id, "dose", it) }
                            )
                        }
                        // Yield / Target Water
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
                        // Time / Pours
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
                        // Grind
                        Box(modifier = Modifier.width(80.dp).padding(horizontal = 4.dp)) {
                            EditableTextCell(
                                value = r.grindSetting,
                                label = "Grind",
                                onValueChange = { onUpdateRecipeField(c.id, r.id, "grindSetting", it) }
                            )
                        }
                        // Roast Profile (5 options)
                        Box(modifier = Modifier.width(105.dp).padding(horizontal = 4.dp)) {
                            RoastProfileSelectorCell(
                                selectedProfile = r.roast,
                                onProfileSelected = { onUpdateRecipeField(c.id, r.id, "roast", it) },
                                testTag = "table_roast_profile_${r.id}"
                            )
                        }
                        // Water Temp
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
                        // Coffee Notes
                        Box(modifier = Modifier.width(160.dp).padding(horizontal = 4.dp)) {
                            EditableTextCell(
                                value = c.notes,
                                label = "Coffee Notes",
                                onValueChange = { onUpdateCoffeeField(c.id, "notes", it) }
                            )
                        }
                        // Personal Memo (formerly Brew Notes) with 200 char limit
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
                        // Visibility (Public/Private Community Toggle)
                        Box(
                            modifier = Modifier
                                .width(85.dp)
                                .padding(horizontal = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(
                                        color = if (r.isPublic) CoffeeSuccess.copy(alpha = 0.2f) else CoffeeSurfaceVariant,
                                        shape = RoundedCornerShape(999.dp)
                                    )
                                    .border(
                                        1.dp,
                                        if (r.isPublic) CoffeeSuccess.copy(alpha = 0.6f) else CoffeeBorder,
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
                                        color = if (r.isPublic) CoffeeSuccess else CoffeeTextSecondary
                                    )
                                }
                            }
                        }
                        // Actions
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
                                onClick = { recipeToDelete = c.id to r.id },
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
            }
        }
    }

    // Confirm Delete Single Recipe Bar (placed DOWN below the table)
    if (recipeToDelete != null) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(color = Color(0xFF3E2323), shape = RoundedCornerShape(8.dp))
                .border(width = 1.dp, color = Color(0xFFFF4D4D).copy(alpha = 0.6f), shape = RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("table_confirm_delete_recipe_bar"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Do you want to delete this recipe?",
                color = Color(0xFFF4D8D8),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = {
                        val (cId, rId) = recipeToDelete!!
                        recipeToDelete = null
                        onDeleteRecipe(cId, rId)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeeDanger),
                    modifier = Modifier.testTag("btn_table_confirm_delete_recipe")
                ) {
                    Text("Delete", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { recipeToDelete = null },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CoffeeTextSecondary),
                    border = ButtonDefaults.outlinedButtonBorder.copy(brush = androidx.compose.ui.graphics.SolidColor(CoffeeBorder)),
                    modifier = Modifier.testTag("btn_table_cancel_delete_recipe")
                ) {
                    Text("Cancel", fontSize = 12.sp)
                }
            }
        }
    }

    if (editingOriginCoffee != null) {
        val target = editingOriginCoffee!!
        CountryRegionEditorDialog(
            initialCountry = target.displayCountry,
            initialRegion = target.displayZone,
            onDismiss = { editingOriginCoffee = null },
            onConfirm = { newCountry, newRegion ->
                editingOriginCoffee = null
                if (onUpdateCoffeeOrigin != null) {
                    onUpdateCoffeeOrigin(target.id, newCountry, newRegion)
                } else {
                    onUpdateCoffeeField(target.id, "originCountry", newCountry)
                    onUpdateCoffeeField(target.id, "originZone", newRegion)
                }
            },
            onCustomRegionAdded = onCustomRegionAdded
        )
    }
}
}

@Composable
fun TableHeaderCell(text: String, width: androidx.compose.ui.unit.Dp) {
    Text(
        text = text,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = CoffeeTextMuted,
        letterSpacing = 0.5.sp,
        modifier = Modifier.width(width)
    )
}
