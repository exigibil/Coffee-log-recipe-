package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeTextSecondary
import com.example.util.TempDisplayUnit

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
    onCustomRegionAdded: ((country: String, region: String) -> Unit)? = null,
    onCustomRegionDeleted: ((country: String, region: String) -> Unit)? = null
) {
    val tableRows = coffees.flatMap { cwr ->
        cwr.recipes.map { recipe -> TableRowItem(cwr, recipe) }
    }
    val hScroll = rememberScrollState()

    var recipeToDelete by remember { mutableStateOf<Pair<String, String>?>(null) } // (coffeeId, recipeId)
    var editingOriginCoffee by remember { mutableStateOf<CoffeeEntity?>(null) }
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
                CoffeeTableHeaderRow(
                    tableTempUnit = tableTempUnit,
                    onToggleTempUnit = {
                        tableTempUnit = if (tableTempUnit == TempDisplayUnit.CELSIUS) {
                            TempDisplayUnit.KELVIN
                        } else {
                            TempDisplayUnit.CELSIUS
                        }
                    }
                )

                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    items(tableRows, key = { it.recipe.id }) { row ->
                        val c = row.coffeeWithRecipes.coffee
                        val r = row.recipe
                        val roasterObj = roasters.find { it.name == c.roaster }
                        val isMarkedForDeletion = recipeToDelete?.second == r.id

                        CoffeeTableDataRow(
                            row = row,
                            roasterObj = roasterObj,
                            isMarkedForDeletion = isMarkedForDeletion,
                            haloPulse = haloPulse,
                            haloColor = haloColor,
                            tableTempUnit = tableTempUnit,
                            onEditOrigin = { editingOriginCoffee = it },
                            onUpdateCoffeeField = onUpdateCoffeeField,
                            onUpdateRecipeField = onUpdateRecipeField,
                            onCopyCoffee = onCopyCoffee,
                            onAddRecipe = onAddRecipe,
                            onRequestDeleteRecipe = { coffeeId, recipeId ->
                                recipeToDelete = coffeeId to recipeId
                            }
                        )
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
            onCustomRegionAdded = onCustomRegionAdded,
            onCustomRegionDeleted = onCustomRegionDeleted
        )
    }
}
}
