package com.example.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.CoffeeKnowledgeEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.local.CoffeeDatabase
import com.example.ui.dialogs.CoffeeKnowledgeDetailDialog
import com.example.ui.dialogs.VarietySelectorDialog
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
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

@Composable
fun CoffeeCard(
    coffeeWithRecipes: CoffeeWithRecipes,
    roasterEntity: RoasterEntity?,
    allRoasters: List<RoasterEntity>,
    onUpdateCoffeeField: (coffeeId: String, field: String, value: String) -> Unit,
    onUpdateRecipeField: (coffeeId: String, recipeId: String, field: String, value: String) -> Unit,
    onAddRecipe: (coffeeId: String) -> Unit,
    onDeleteRecipe: (coffeeId: String, recipeId: String) -> Unit,
    onDeleteCoffee: (coffeeId: String) -> Unit,
    onCopyCoffee: (coffee: CoffeeWithRecipes, recipe: RecipeEntity?) -> Unit,
    modifier: Modifier = Modifier
) {
    val coffee = coffeeWithRecipes.coffee
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var recipeToDelete by remember { mutableStateOf<String?>(null) }
    var roasterDropdownExpanded by remember { mutableStateOf(false) }
    var showVarietySelector by remember { mutableStateOf(false) }
    var activeKnowledgeDetail by remember { mutableStateOf<CoffeeKnowledgeEntity?>(null) }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(color = CoffeeSurface, shape = RoundedCornerShape(12.dp))
            .border(width = 1.dp, color = CoffeeBorder, shape = RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .testTag("coffee_card_${coffee.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Card Top: Roaster selector + action icons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Roaster Select dropdown
                Box {
                    Row(
                        modifier = Modifier
                            .clickable { roasterDropdownExpanded = true }
                            .testTag("roaster_select_${coffee.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RoasterChip(
                            roasterName = coffee.roaster,
                            roaster = roasterEntity
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Select Roaster",
                            tint = CoffeeTextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = roasterDropdownExpanded,
                        onDismissRequest = { roasterDropdownExpanded = false },
                        modifier = Modifier.background(CoffeeSurfaceVariant)
                    ) {
                        allRoasters.forEach { r ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = r.name,
                                        color = if (r.name == coffee.roaster) CoffeePrimary else CoffeeText,
                                        fontWeight = if (r.name == coffee.roaster) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    roasterDropdownExpanded = false
                                    if (r.name != coffee.roaster) {
                                        onUpdateCoffeeField(coffee.id, "roaster", r.name)
                                    }
                                },
                                colors = MenuDefaults.itemColors(
                                    textColor = CoffeeText
                                )
                            )
                        }
                    }
                }

                // Card Actions: Copy all recipes, Delete coffee
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { onCopyCoffee(coffeeWithRecipes, null) },
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("btn_copy_all_${coffee.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy all recipes",
                            tint = CoffeeTextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("btn_delete_${coffee.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete coffee",
                            tint = CoffeeDanger.copy(alpha = 0.85f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(3.dp))

            // Coffee Name + Info Button Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                EditableTextCell(
                    value = coffee.name,
                    label = "Coffee Name",
                    onValueChange = { onUpdateCoffeeField(coffee.id, "name", it) },
                    modifier = Modifier.weight(1f),
                    textStyle = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = CoffeeText)
                )

                Spacer(modifier = Modifier.width(6.dp))

                // Info Button in the coffee name row
                Surface(
                    onClick = {
                        coroutineScope.launch {
                            val dao = CoffeeDatabase.getDatabase(context).coffeeKnowledgeDao()
                            val matchVariety = if (coffee.variety.isNotBlank()) dao.findMatchingVariety(coffee.variety) else null
                            val matchRegion = if (coffee.displayZone.isNotBlank()) dao.findMatchingRegion(coffee.displayZone) else null
                            val matchCountry = if (coffee.displayCountry.isNotBlank()) dao.getOriginByCountry(coffee.displayCountry) else null
                            val matchOrigin = matchRegion ?: matchCountry

                            val fullDetails = buildString {
                                if (matchOrigin != null) {
                                    append("ORIGIN & TERROIR (${coffee.displayCountry} · ${coffee.displayZone}):\n")
                                    append(matchOrigin.details)
                                    append("\n\n")
                                }
                                if (matchVariety != null) {
                                    append("VARIETY & BOTANY (${coffee.variety}):\n")
                                    append(matchVariety.details)
                                }
                                if (matchOrigin == null && matchVariety == null) {
                                    append("Coffee: ${coffee.name}\nRoaster: ${coffee.roaster}\nOrigin: ${coffee.displayOrigin}\nVariety: ${coffee.variety}\nProcess: ${coffee.process}\nAltitude: ${coffee.altitude}")
                                }
                            }

                            val combinedProfile = if (coffee.notes.isNotBlank()) {
                                coffee.notes + (if (matchOrigin?.cupProfile?.isNotBlank() == true) " | Terroir: ${matchOrigin.cupProfile}" else "")
                            } else {
                                matchOrigin?.cupProfile ?: matchVariety?.cupProfile ?: ""
                            }

                            activeKnowledgeDetail = CoffeeKnowledgeEntity(
                                id = "info_card_${coffee.id}",
                                category = if (matchVariety != null) "VARIETY" else "ORIGIN",
                                title = coffee.name,
                                subtitle = "${coffee.displayCountry.ifBlank { "Coffee" }} · ${coffee.displayZone.ifBlank { coffee.process }} (${coffee.variety.ifBlank { "Specialty" }})",
                                details = fullDetails.trim(),
                                cupProfile = combinedProfile.trim(),
                                country = coffee.displayCountry,
                                region = coffee.displayZone,
                                altitude = if (coffee.altitude.isNotBlank()) coffee.altitude else (matchOrigin?.altitude ?: ""),
                                harvestSeason = matchOrigin?.harvestSeason ?: "",
                                lineage = matchVariety?.lineage ?: "",
                                isFavorite = matchVariety?.isFavorite ?: matchOrigin?.isFavorite ?: false
                            )
                        }
                    },
                    shape = RoundedCornerShape(6.dp),
                    color = CoffeeSurfaceVariant,
                    border = BorderStroke(1.dp, CoffeeBorder),
                    modifier = Modifier.testTag("btn_coffee_info_${coffee.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Coffee Info",
                            tint = CoffeePrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Info",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeePrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(3.dp))

            // Origin: Country and Zone/County
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "COUNTRY",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeTextMuted,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    EditableTextCell(
                        value = coffee.displayCountry,
                        label = "Country",
                        placeholder = "Country",
                        onValueChange = { onUpdateCoffeeField(coffee.id, "originCountry", it) },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = CoffeeText)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "REGION",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeTextMuted,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    EditableTextCell(
                        value = coffee.displayZone,
                        label = "Region",
                        placeholder = "Region",
                        onValueChange = { onUpdateCoffeeField(coffee.id, "originZone", it) },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = TextStyle(fontSize = 11.sp, color = CoffeeTextSecondary)
                    )
                }

                Column(modifier = Modifier.weight(0.9f)) {
                    Text(
                        text = "ALTITUDE",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeTextMuted,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    EditableTextCell(
                        value = if (coffee.altitude.isNotBlank()) coffee.altitude else coffee.displayAltitude,
                        label = "Altitude",
                        placeholder = "e.g. 1800m",
                        onValueChange = { onUpdateCoffeeField(coffee.id, "altitude", it) },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = TextStyle(fontSize = 11.sp, color = CoffeeTextSecondary)
                    )
                }
            }

            // Farm / Estate (shown only when complete, hidden otherwise)
            if (coffee.farm.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "FARM / ESTATE",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeTextMuted,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    EditableTextCell(
                        value = coffee.farm,
                        label = "Farm / Estate",
                        onValueChange = { onUpdateCoffeeField(coffee.id, "farm", it) },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = CoffeePrimary)
                    )
                }
            }

            Spacer(modifier = Modifier.height(3.dp))

            // Process & Variety row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PROCESS",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeTextMuted,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    EditableTextCell(
                        value = coffee.process,
                        label = "Process",
                        onValueChange = { onUpdateCoffeeField(coffee.id, "process", it) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "VARIETY",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeTextMuted,
                            letterSpacing = 0.5.sp
                        )
                        Text(
                            text = "Select",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CoffeePrimary,
                            modifier = Modifier
                                .clickable { showVarietySelector = true }
                                .padding(horizontal = 2.dp, vertical = 1.dp)
                                .testTag("select_variety_btn_${coffee.id}")
                        )
                    }
                    Spacer(modifier = Modifier.height(1.dp))
                    EditableTextCell(
                        value = coffee.variety,
                        label = "Variety",
                        onValueChange = { onUpdateCoffeeField(coffee.id, "variety", it) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(modifier = Modifier.height(3.dp))

            // Tasting Notes
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "NOTES",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeTextMuted,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.height(1.dp))
                EditableTextCell(
                    value = coffee.notes,
                    label = "Notes",
                    onValueChange = { onUpdateCoffeeField(coffee.id, "notes", it) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = false
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Recipes Section
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(CoffeeBorder)
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = "RECIPES BY GRINDER",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeTextMuted,
                letterSpacing = 0.5.sp
            )

            Spacer(modifier = Modifier.height(3.dp))

            coffeeWithRecipes.recipes.forEach { recipe ->
                RecipeBlock(
                    coffeeId = coffee.id,
                    recipe = recipe,
                    onUpdateRecipeField = onUpdateRecipeField,
                    onCopyRecipe = { onCopyCoffee(coffeeWithRecipes, recipe) },
                    onDeleteRecipe = {
                        if (coffeeWithRecipes.recipes.size <= 1) {
                            showDeleteConfirm = true
                        } else {
                            recipeToDelete = recipe.id
                        }
                    }
                )
                Spacer(modifier = Modifier.height(3.dp))
            }

            // Add Recipe Button
            OutlinedButton(
                onClick = { onAddRecipe(coffee.id) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp)
                    .testTag("btn_add_recipe_${coffee.id}"),
                contentPadding = PaddingValues(vertical = 0.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = CoffeeTextSecondary
                ),
                border = ButtonDefaults.outlinedButtonBorder.copy(brush = androidx.compose.ui.graphics.SolidColor(CoffeeBorder))
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Recipe for another grinder",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Confirm Delete Whole Coffee Bar
            if (showDeleteConfirm) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(color = Color(0xFF3E2323), shape = RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Delete \"${coffee.name}\"?",
                        color = Color(0xFFF4D8D8),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                showDeleteConfirm = false
                                onDeleteCoffee(coffee.id)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeeDanger)
                        ) {
                            Text("Delete", color = Color.White, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { showDeleteConfirm = false },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CoffeeTextSecondary),
                            border = ButtonDefaults.outlinedButtonBorder.copy(brush = androidx.compose.ui.graphics.SolidColor(CoffeeBorder))
                        ) {
                            Text("Cancel", fontSize = 12.sp)
                        }
                    }
                }
            }

            // Confirm Delete Single Recipe Bar
            if (recipeToDelete != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(color = Color(0xFF3E2323), shape = RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Remove this grinder's recipe?",
                        color = Color(0xFFF4D8D8),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                val rId = recipeToDelete!!
                                recipeToDelete = null
                                onDeleteRecipe(coffee.id, rId)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeeDanger)
                        ) {
                            Text("Remove", color = Color.White, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { recipeToDelete = null },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CoffeeTextSecondary),
                            border = ButtonDefaults.outlinedButtonBorder.copy(brush = androidx.compose.ui.graphics.SolidColor(CoffeeBorder))
                        ) {
                            Text("Cancel", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }

    if (showVarietySelector) {
        VarietySelectorDialog(
            initialVariety = coffee.variety,
            onDismiss = { showVarietySelector = false },
            onConfirm = { selected ->
                onUpdateCoffeeField(coffee.id, "variety", selected)
                showVarietySelector = false
            }
        )
    }

    if (activeKnowledgeDetail != null) {
        CoffeeKnowledgeDetailDialog(
            knowledge = activeKnowledgeDetail!!,
            onToggleFavorite = { id, fav ->
                coroutineScope.launch {
                    CoffeeDatabase.getDatabase(context).coffeeKnowledgeDao().updateFavorite(id, !fav)
                    activeKnowledgeDetail = activeKnowledgeDetail!!.copy(isFavorite = !fav)
                }
            },
            onDismiss = { activeKnowledgeDetail = null }
        )
    }
}

@Composable
fun RecipeBlock(
    coffeeId: String,
    recipe: RecipeEntity,
    onUpdateRecipeField: (coffeeId: String, recipeId: String, field: String, value: String) -> Unit,
    onCopyRecipe: () -> Unit,
    onDeleteRecipe: () -> Unit
) {
    var grinderTypeMenuExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(color = CoffeeBackground, shape = RoundedCornerShape(10.dp))
            .border(width = 1.dp, color = CoffeeBorder, shape = RoundedCornerShape(10.dp))
            .padding(horizontal = 7.dp, vertical = 5.dp)
            .testTag("recipe_block_${recipe.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Recipe Header: Grinder Name + Type toggle + copy/delete buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Grinder Name (Editable)
                Box(modifier = Modifier.weight(1f)) {
                    EditableTextCell(
                        value = recipe.grinder,
                        label = "Grinder",
                        onValueChange = { onUpdateRecipeField(coffeeId, recipe.id, "grinder", it) },
                        textStyle = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CoffeeText)
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Grinder Type Dropdown (Original / Upgrade)
                Box {
                    Box(
                        modifier = Modifier
                            .background(color = CoffeeSurfaceVariant, shape = RoundedCornerShape(6.dp))
                            .border(width = 1.dp, color = CoffeeBorder, shape = RoundedCornerShape(6.dp))
                            .clickable { grinderTypeMenuExpanded = true }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = recipe.grinderType,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (recipe.grinderType == "Upgrade") CoffeePrimary else CoffeeTextSecondary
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

                // Public/Private Community Toggle + Copy/Delete
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .background(
                                color = if (recipe.isPublic) CoffeeSuccess.copy(alpha = 0.2f) else CoffeeSurfaceVariant,
                                shape = RoundedCornerShape(999.dp)
                            )
                            .border(
                                1.dp,
                                if (recipe.isPublic) CoffeeSuccess.copy(alpha = 0.6f) else CoffeeBorder,
                                RoundedCornerShape(999.dp)
                            )
                            .clickable {
                                onUpdateRecipeField(coffeeId, recipe.id, "isPublic", (!recipe.isPublic).toString())
                            }
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                            .testTag("toggle_public_${recipe.id}")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (recipe.isPublic) Icons.Default.Public else Icons.Default.Lock,
                                contentDescription = if (recipe.isPublic) "Public Recipe" else "Private Recipe",
                                tint = if (recipe.isPublic) CoffeeSuccess else CoffeeTextMuted,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = if (recipe.isPublic) "Public" else "Private",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (recipe.isPublic) CoffeeSuccess else CoffeeTextSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    IconButton(
                        onClick = onCopyRecipe,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy Recipe",
                            tint = CoffeeTextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    IconButton(
                        onClick = onDeleteRecipe,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Delete Recipe",
                            tint = CoffeeDanger.copy(alpha = 0.8f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            // If Upgraded, show "Upgraded with" field
            if (recipe.grinderType == "Upgrade") {
                Spacer(modifier = Modifier.height(6.dp))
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

            // Recipe Grid: Machine, Dose, Yield, Time, Grind, Roast
            // Responsive 2-column or 3-column rows that fit on any phone width
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RecipeParamCell(
                    label = "MACHINE",
                    value = recipe.machine,
                    onValueChange = { onUpdateRecipeField(coffeeId, recipe.id, "machine", it) },
                    modifier = Modifier.weight(1.2f)
                )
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
                RecipeParamCell(
                    label = "TIME (S)",
                    value = recipe.time,
                    onValueChange = { onUpdateRecipeField(coffeeId, recipe.id, "time", it) },
                    modifier = Modifier.weight(0.9f)
                )
                RecipeParamCell(
                    label = "GRIND",
                    value = recipe.grindSetting,
                    onValueChange = { onUpdateRecipeField(coffeeId, recipe.id, "grindSetting", it) },
                    modifier = Modifier.weight(1.2f)
                )
                RecipeParamCell(
                    label = "ROAST",
                    value = recipe.roast,
                    onValueChange = { onUpdateRecipeField(coffeeId, recipe.id, "roast", it) },
                    modifier = Modifier.weight(1f)
                )
            }

            if (recipe.waterTemp.isNotBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RecipeParamCell(
                        label = "WATER TEMP",
                        value = recipe.waterTemp,
                        onValueChange = { onUpdateRecipeField(coffeeId, recipe.id, "waterTemp", it) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(3.dp))

            // Personal Memo (Recipe Notes) Field with 200 character limit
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
}

@Composable
fun RecipeParamCell(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = CoffeeTextMuted,
            letterSpacing = 0.5.sp
        )
        Spacer(modifier = Modifier.height(2.dp))
        EditableTextCell(
            value = value,
            label = label,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
