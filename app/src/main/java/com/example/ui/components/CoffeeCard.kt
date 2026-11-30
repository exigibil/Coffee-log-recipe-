package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.lens.CoffeeLensParser
import com.example.data.local.entity.BrewPourStageRecord
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.isBrewRecipe
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.dialogs.VarietySelectorDialog
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

val ROAST_PROFILE_OPTIONS = listOf("Espresso", "Filter", "Moka pot / Ibrik", "Omni")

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
    onOpenKnowledge: ((coffee: CoffeeWithRecipes) -> Unit)? = null,
    onUpdateCoffeeOrigin: ((coffeeId: String, country: String, region: String) -> Unit)? = null,
    modifier: Modifier = Modifier,
    onCustomRegionAdded: ((country: String, region: String) -> Unit)? = null,
    onAddBrewRecipe: (coffeeId: String) -> Unit = {},
    onUpdateBrewPourStages: (coffeeId: String, recipeId: String, stages: List<BrewPourStageRecord>) -> Unit = { _, _, _ -> },
    rememberedGrinders: List<String> = emptyList(),
    rememberedMachines: List<String> = emptyList(),
    preferredGrinder: String = "",
    preferredMachine: String = "",
    onRemoveRememberedGrinder: (String) -> Unit = {},
    onRemoveRememberedMachine: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val coffee = coffeeWithRecipes.coffee
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var recipeToDelete by remember { mutableStateOf<String?>(null) }
    var roasterDropdownExpanded by remember { mutableStateOf(false) }
    var roasterSearchQuery by remember(coffee.id) { mutableStateOf("") }
    var showVarietySelector by remember { mutableStateOf(false) }
    var showOriginEditor by remember { mutableStateOf(false) }
    val validPassportUrl = remember(coffee.digitalPassportUrl) {
        CoffeeLensParser.normalizeValidHttpUrl(coffee.digitalPassportUrl)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(color = CoffeeSurface, shape = RoundedCornerShape(12.dp))
            .border(width = 1.dp, color = CoffeeBorder, shape = RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .testTag("coffee_card_${coffee.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Card Top: Roaster + Coffee Name + Coffee-Bean Info + Copy + Delete on one row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("coffee_card_header_${coffee.id}"),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Roaster Select dropdown (compact + fixed search bar on top)
                Box(modifier = Modifier.widthIn(max = 108.dp)) {
                    Row(
                        modifier = Modifier
                            .clickable {
                                roasterSearchQuery = ""
                                roasterDropdownExpanded = true
                            }
                            .testTag("roaster_select_${coffee.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RoasterChip(
                            roasterName = coffee.roaster,
                            roaster = roasterEntity,
                            modifier = Modifier.weight(1f, fill = false),
                            maxLines = 1,
                            compact = true
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Select Roaster",
                            tint = CoffeeTextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    val filteredRoasters = remember(allRoasters, roasterSearchQuery) {
                        val q = roasterSearchQuery.trim()
                        if (q.isEmpty()) allRoasters
                        else allRoasters.filter { it.name.contains(q, ignoreCase = true) }
                    }
                    SearchableSelectorDropdownMenu(
                        expanded = roasterDropdownExpanded,
                        onDismissRequest = {
                            roasterDropdownExpanded = false
                            roasterSearchQuery = ""
                        },
                        items = filteredRoasters,
                        searchQuery = roasterSearchQuery,
                        onSearchQueryChange = { roasterSearchQuery = it },
                        isItemSelected = { it.name == coffee.roaster },
                        itemTitle = { it.name },
                        onSelectItem = { r ->
                            val isCurrent = r.name == coffee.roaster
                            roasterDropdownExpanded = false
                            roasterSearchQuery = ""
                            if (!isCurrent) {
                                onUpdateCoffeeField(coffee.id, "roaster", r.name)
                            }
                        },
                        emptyText = "No matching roaster",
                        searchPlaceholder = "Search roaster...",
                        searchInputTestTag = "input_roaster_search_${coffee.id}",
                        listTestTag = "roaster_dropdown_list_${coffee.id}",
                        menuModifier = Modifier.width(196.dp),
                        listMaxHeight = 164.dp,
                        showSearchBar = true,
                        searchBarModifier = Modifier.testTag("roaster_search_bar_${coffee.id}"),
                        clearSearchTestTag = "btn_clear_roaster_search_${coffee.id}",
                        itemTestTag = { "roaster_option_${coffee.id}_${it.name}" }
                    )
                }

                // Coffee Name
                EditableTextCell(
                    value = coffee.name,
                    label = "Coffee Name",
                    onValueChange = { onUpdateCoffeeField(coffee.id, "name", it) },
                    modifier = Modifier.weight(1f),
                    textStyle = TextStyle(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeText,
                        lineHeight = 16.sp
                    ),
                    singleLine = true,
                    displayMaxLines = 2
                )

                // Card Actions: Bean Info (between coffee name and copy), Copy all recipes, Delete coffee
                Row(
                    modifier = Modifier.padding(end = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onOpenKnowledge != null) {
                        IconButton(
                            onClick = { onOpenKnowledge(coffeeWithRecipes) },
                            modifier = Modifier
                                .size(28.dp)
                                .testTag("btn_coffee_knowledge_${coffee.id}")
                        ) {
                            CoffeeBeanInfoIcon(
                                contentDescription = "Coffee knowledge for ${coffee.name}",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = { onCopyCoffee(coffeeWithRecipes, null) },
                        modifier = Modifier
                            .size(26.dp)
                            .testTag("btn_copy_all_${coffee.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy all recipes",
                            tint = CoffeeTextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }

                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier
                            .size(26.dp)
                            .testTag("btn_delete_${coffee.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete coffee",
                            tint = CoffeeDanger.copy(alpha = 0.85f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // Confirm Delete Whole Coffee Bar (placed UP near the top delete button)
            if (showDeleteConfirm) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(color = Color(0xFF3E2323), shape = RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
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
                Spacer(modifier = Modifier.height(4.dp))
            }

            Spacer(modifier = Modifier.height(4.dp))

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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(width = 0.5.dp, color = CoffeeBorder.copy(alpha = 0.5f), shape = RoundedCornerShape(6.dp))
                            .background(color = CoffeeBackground.copy(alpha = 0.6f), shape = RoundedCornerShape(6.dp))
                            .clickable { showOriginEditor = true }
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                            .testTag("cell_Country"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = coffee.displayCountry.ifBlank { "Country" },
                            fontSize = 11.sp,
                            fontWeight = if (coffee.displayCountry.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (coffee.displayCountry.isNotBlank()) CoffeeText else CoffeeTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Select country",
                            tint = CoffeeTextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(width = 0.5.dp, color = CoffeeBorder.copy(alpha = 0.5f), shape = RoundedCornerShape(6.dp))
                            .background(color = CoffeeBackground.copy(alpha = 0.6f), shape = RoundedCornerShape(6.dp))
                            .clickable { showOriginEditor = true }
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                            .testTag("cell_Region"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = coffee.displayZone.ifBlank { "Region" },
                            fontSize = 11.sp,
                            color = if (coffee.displayZone.isNotBlank()) CoffeeTextSecondary else CoffeeTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Select region",
                            tint = CoffeeTextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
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

            Spacer(modifier = Modifier.height(3.dp))

            // Process & Variety row (moved up directly below Origin)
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
                                .padding(horizontal = 4.dp, vertical = 1.dp)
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

            // Farm / Estate (left, when present) + Roast Level (right) on the same row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("row_farm_roast_${coffee.id}"),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (coffee.farm.isNotBlank()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "FARM / ESTATE",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeTextMuted,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        EditableTextCell(
                            value = coffee.farm,
                            label = "Farm / Estate",
                            onValueChange = { onUpdateCoffeeField(coffee.id, "farm", it) },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = CoffeePrimary)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ROAST LEVEL",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeTextMuted,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    EditableTextCell(
                        value = coffee.roastLevel,
                        label = "Roast Level",
                        placeholder = "Light / Medium / Dark",
                        onValueChange = { onUpdateCoffeeField(coffee.id, "roastLevel", it) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(modifier = Modifier.height(3.dp))

            // Tasting Notes (label + field on same row)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "NOTES",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeTextMuted,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                    softWrap = false
                )
                EditableTextCell(
                    value = coffee.notes,
                    label = "Notes",
                    onValueChange = { onUpdateCoffeeField(coffee.id, "notes", it) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("coffee_notes_${coffee.id}"),
                    singleLine = false,
                    displayMaxLines = 2
                )
            }

            if (validPassportUrl.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(validPassportUrl))
                            context.startActivity(intent)
                        } catch (_: Exception) {
                            Toast.makeText(context, "Cannot open Digital Passport link", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_digital_passport_${coffee.id}"),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, CoffeePrimary.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CoffeePrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.QrCode2,
                        contentDescription = "Open Digital Passport",
                        tint = CoffeePrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Digital Passport",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary
                    )
                }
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
                key(recipe.id) {
                    if (recipe.isBrewRecipe()) {
                        BrewRecipeBlock(
                            coffeeId = coffee.id,
                            recipe = recipe,
                            isMarkedForDeletion = recipeToDelete == recipe.id,
                            onUpdateRecipeField = onUpdateRecipeField,
                            onUpdateBrewPourStages = onUpdateBrewPourStages,
                            onCopyRecipe = { onCopyCoffee(coffeeWithRecipes, recipe) },
                            onDeleteRecipe = {
                                recipeToDelete = recipe.id
                            },
                            rememberedGrinders = rememberedGrinders,
                            preferredGrinder = preferredGrinder,
                            onRemoveRememberedGrinder = onRemoveRememberedGrinder
                        )
                    } else {
                        RecipeBlock(
                            coffeeId = coffee.id,
                            recipe = recipe,
                            isMarkedForDeletion = recipeToDelete == recipe.id,
                            onUpdateRecipeField = onUpdateRecipeField,
                            onCopyRecipe = { onCopyCoffee(coffeeWithRecipes, recipe) },
                            onDeleteRecipe = {
                                recipeToDelete = recipe.id
                            },
                            rememberedGrinders = rememberedGrinders,
                            rememberedMachines = rememberedMachines,
                            preferredGrinder = preferredGrinder,
                            preferredMachine = preferredMachine,
                            onRemoveRememberedGrinder = onRemoveRememberedGrinder,
                            onRemoveRememberedMachine = onRemoveRememberedMachine
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
            }

            // Add Recipe Buttons: Espresso Recipe | Brew Recipe
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = { onAddRecipe(coffee.id) },
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .testTag("btn_add_recipe_${coffee.id}"),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = CoffeeTextSecondary
                    ),
                    border = ButtonDefaults.outlinedButtonBorder.copy(brush = androidx.compose.ui.graphics.SolidColor(CoffeeBorder))
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "Espresso Recipe",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = { onAddBrewRecipe(coffee.id) },
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .testTag("btn_add_brew_recipe_${coffee.id}"),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = CoffeePrimary
                    ),
                    border = ButtonDefaults.outlinedButtonBorder.copy(
                        brush = androidx.compose.ui.graphics.SolidColor(CoffeePrimary.copy(alpha = 0.6f))
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.WaterDrop,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "Brew Recipe",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Confirm Delete Single Recipe Bar (placed DOWN at the bottom of the card)
            if (recipeToDelete != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(color = Color(0xFF3E2323), shape = RoundedCornerShape(8.dp))
                        .border(width = 1.dp, color = Color(0xFFFF4D4D).copy(alpha = 0.6f), shape = RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("confirm_delete_recipe_bar"),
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
                                val rId = recipeToDelete!!
                                recipeToDelete = null
                                onDeleteRecipe(coffee.id, rId)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeeDanger),
                            modifier = Modifier.testTag("btn_confirm_delete_recipe")
                        ) {
                            Text("Delete", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { recipeToDelete = null },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CoffeeTextSecondary),
                            border = ButtonDefaults.outlinedButtonBorder.copy(brush = androidx.compose.ui.graphics.SolidColor(CoffeeBorder)),
                            modifier = Modifier.testTag("btn_cancel_delete_recipe")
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

    if (showOriginEditor) {
        CountryRegionEditorDialog(
            initialCountry = coffee.displayCountry,
            initialRegion = coffee.displayZone,
            onDismiss = { showOriginEditor = false },
            onConfirm = { newCountry, newRegion ->
                showOriginEditor = false
                if (onUpdateCoffeeOrigin != null) {
                    onUpdateCoffeeOrigin(coffee.id, newCountry, newRegion)
                } else {
                    onUpdateCoffeeField(coffee.id, "originCountry", newCountry)
                    onUpdateCoffeeField(coffee.id, "originZone", newRegion)
                }
            },
            onCustomRegionAdded = onCustomRegionAdded
        )
    }
}

@Composable
fun CoffeeBeanInfoIcon(
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier.semantics {
            this.contentDescription = contentDescription
        }
    ) {
        val w = size.width
        val h = size.height
        val beanLeft = w * 0.14f
        val beanTop = h * 0.06f
        val beanWidth = w * 0.72f
        val beanHeight = h * 0.88f

        rotate(degrees = -14f, pivot = Offset(w * 0.5f, h * 0.5f)) {
            // Roasted amber-gold coffee bean body
            drawOval(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFE7B874), Color(0xFFA96E32)),
                    start = Offset(beanLeft, beanTop),
                    end = Offset(beanLeft + beanWidth, beanTop + beanHeight)
                ),
                topLeft = Offset(beanLeft, beanTop),
                size = Size(beanWidth, beanHeight)
            )

            // Crisp warm inner highlight + subtle roast outline for both dark & light themes
            drawOval(
                color = Color(0xFFF6D9A6).copy(alpha = 0.65f),
                topLeft = Offset(beanLeft + w * 0.03f, beanTop + h * 0.03f),
                size = Size(beanWidth - w * 0.06f, beanHeight - h * 0.06f),
                style = Stroke(width = w * 0.045f)
            )
            drawOval(
                color = Color(0xFF4A2A12).copy(alpha = 0.75f),
                topLeft = Offset(beanLeft, beanTop),
                size = Size(beanWidth, beanHeight),
                style = Stroke(width = w * 0.045f)
            )

            val creaseColor = Color(0xFF1A110C)

            // Dot of the "i" along the upper bean crease
            drawCircle(
                color = creaseColor,
                radius = w * 0.075f,
                center = Offset(w * 0.50f, h * 0.285f)
            )

            // S-curved coffee bean crack forming the stem of the "i"
            val crackStem = Path().apply {
                moveTo(w * 0.495f, h * 0.485f)
                cubicTo(
                    w * 0.445f, h * 0.575f,
                    w * 0.555f, h * 0.665f,
                    w * 0.505f, h * 0.765f
                )
            }
            drawPath(
                path = crackStem,
                color = creaseColor,
                style = Stroke(
                    width = w * 0.115f,
                    cap = StrokeCap.Round
                )
            )
        }
    }
}

