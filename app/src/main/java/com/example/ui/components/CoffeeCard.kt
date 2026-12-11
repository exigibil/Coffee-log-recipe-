package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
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
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeBrewAccent
import com.example.ui.theme.CoffeeBrewBorder
import com.example.ui.theme.CoffeeBrewSurface
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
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
    onCustomRegionDeleted: ((country: String, region: String) -> Unit)? = null,
    onAddBrewRecipe: (coffeeId: String) -> Unit = {},
    onUpdateBrewPourStages: (coffeeId: String, recipeId: String, stages: List<BrewPourStageRecord>) -> Unit = { _, _, _ -> },
    rememberedGrinders: List<String> = emptyList(),
    rememberedMachines: List<String> = emptyList(),
    preferredGrinder: String = "",
    preferredMachine: String = "",
    onRemoveRememberedGrinder: (String) -> Unit = {},
    onRemoveRememberedMachine: (String) -> Unit = {}
) {
    val coffee = coffeeWithRecipes.coffee
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var recipeToDelete by remember { mutableStateOf<String?>(null) }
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
            CoffeeCardHeaderRow(
                coffeeWithRecipes = coffeeWithRecipes,
                coffee = coffee,
                roasterEntity = roasterEntity,
                allRoasters = allRoasters,
                onUpdateCoffeeField = onUpdateCoffeeField,
                onCopyCoffee = onCopyCoffee,
                onOpenKnowledge = onOpenKnowledge,
                onRequestDelete = { showDeleteConfirm = true }
            )

            if (showDeleteConfirm) {
                DeleteCoffeeConfirmBar(
                    coffeeId = coffee.id,
                    coffeeName = coffee.name,
                    recipeCount = coffeeWithRecipes.recipes.size,
                    onConfirmDelete = {
                        showDeleteConfirm = false
                        recipeToDelete = null
                        onDeleteCoffee(coffee.id)
                    },
                    onCancel = { showDeleteConfirm = false }
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            CoffeeCardMetadataSection(
                coffee = coffee,
                validPassportUrl = validPassportUrl,
                onUpdateCoffeeField = onUpdateCoffeeField,
                onOpenOriginEditor = { showOriginEditor = true },
                onOpenVarietySelector = { showVarietySelector = true }
            )

            Spacer(modifier = Modifier.height(4.dp))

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
                            onDeleteRecipe = { recipeToDelete = recipe.id },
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
                            onDeleteRecipe = { recipeToDelete = recipe.id },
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
                    border = ButtonDefaults.outlinedButtonBorder.copy(brush = SolidColor(CoffeeBorder))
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
                        containerColor = CoffeeBrewSurface.copy(alpha = 0.55f),
                        contentColor = CoffeeBrewAccent
                    ),
                    border = ButtonDefaults.outlinedButtonBorder.copy(
                        brush = SolidColor(CoffeeBrewBorder)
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
                            border = ButtonDefaults.outlinedButtonBorder.copy(brush = SolidColor(CoffeeBorder)),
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
            onCustomRegionAdded = onCustomRegionAdded,
            onCustomRegionDeleted = onCustomRegionDeleted
        )
    }
}
