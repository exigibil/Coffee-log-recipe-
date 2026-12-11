package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.equipment.EquipmentMemoryState
import com.example.data.local.entity.BrewPourStageRecord
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.originCountry
import com.example.data.local.entity.region
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.components.CoffeeCard
import com.example.ui.components.CoffeeTableView
import com.example.ui.components.FastScroller
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary

@Composable
internal fun CoffeeEmptyState(
    isDatabaseEmpty: Boolean,
    onAddCoffee: () -> Unit,
    onClearFilters: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isDatabaseEmpty) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .testTag("empty_database_state")
            ) {
                Text(
                    text = "Your local database is empty.",
                    color = CoffeeText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Add a coffee, scan a bag label, or import a backup from Settings.",
                    color = CoffeeTextMuted,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onAddCoffee,
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                    modifier = Modifier.testTag("btn_empty_add_coffee")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoffeeOnPrimary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Coffee", color = CoffeeOnPrimary, fontWeight = FontWeight.Bold)
                }
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(max = 460.dp)
            ) {
                Text(
                    text = "No coffees match that search.",
                    color = CoffeeTextMuted,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onClearFilters,
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurfaceVariant)
                ) {
                    Text("Clear filter & search", color = CoffeePrimary)
                }
            }
        }
    }
}

@Composable
internal fun CoffeeCardsListContent(
    listState: LazyListState,
    groupedList: List<CardListItem>,
    roasters: List<RoasterEntity>,
    sortOption: CoffeeSortOption,
    sortAscending: Boolean,
    filterRoaster: String,
    isDarkMode: Boolean,
    navBarPadding: Dp,
    equipmentState: EquipmentMemoryState,
    onUpdateCoffeeField: (String, String, String) -> Unit,
    onUpdateRecipeField: (String, String, String, String) -> Unit,
    onAddRecipe: (String) -> Unit,
    onDeleteRecipe: (String, String) -> Unit,
    onDeleteCoffee: (String) -> Unit,
    onCopyCoffee: (CoffeeWithRecipes, RecipeEntity?) -> Unit,
    onOpenKnowledge: (CoffeeWithRecipes) -> Unit,
    onUpdateCoffeeOrigin: (String, String, String) -> Unit,
    onCustomRegionAdded: (String, String) -> Unit,
    onCustomRegionDeleted: (String, String) -> Unit = { _, _ -> },
    onAddBrewRecipe: (String) -> Unit,
    onUpdateBrewPourStages: (String, String, List<BrewPourStageRecord>) -> Unit,
    onRemoveRememberedGrinder: (String) -> Unit,
    onRemoveRememberedMachine: (String) -> Unit
) {
    LaunchedEffect(sortOption, sortAscending, filterRoaster) {
        listState.scrollToItem(0)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(start = 16.dp, end = 22.dp, bottom = navBarPadding + 80.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(
                count = groupedList.size,
                key = { index ->
                    when (val item = groupedList[index]) {
                        is CardListItem.Header -> "header_${index}_${item.title}"
                        is CardListItem.Item -> "coffee_${item.coffeeWithRecipes.coffee.id}"
                    }
                }
            ) { index ->
                when (val listItem = groupedList[index]) {
                    is CardListItem.Header -> {
                        val roasterObj = listItem.roaster?.let { rName -> roasters.find { it.name == rName } }
                        val sortTheme = getSortOptionTheme(sortOption, roasterObj, isDarkMode = isDarkMode)

                        Box(
                            modifier = Modifier
                                .widthIn(max = 720.dp)
                                .fillMaxWidth()
                                .background(sortTheme.backgroundColor, shape = RoundedCornerShape(8.dp))
                                .border(1.dp, sortTheme.borderColor, shape = RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (sortOption == CoffeeSortOption.ROASTER_DEFAULT) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_roaster_oven),
                                        contentDescription = "Roaster",
                                        tint = sortTheme.textColor,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                } else {
                                    Icon(
                                        sortCriterionIcon(sortOption),
                                        contentDescription = null,
                                        tint = sortTheme.textColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(
                                    text = listItem.title.uppercase(),
                                    color = sortTheme.textColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    is CardListItem.Item -> {
                        val cwr = listItem.coffeeWithRecipes
                        val roasterObj = roasters.find { it.name == cwr.coffee.roaster }
                        CoffeeCard(
                            coffeeWithRecipes = cwr,
                            roasterEntity = roasterObj,
                            allRoasters = roasters,
                            modifier = Modifier.widthIn(max = 720.dp),
                            onUpdateCoffeeField = onUpdateCoffeeField,
                            onUpdateRecipeField = onUpdateRecipeField,
                            onAddRecipe = onAddRecipe,
                            onDeleteRecipe = onDeleteRecipe,
                            onDeleteCoffee = onDeleteCoffee,
                            onCopyCoffee = onCopyCoffee,
                            onOpenKnowledge = onOpenKnowledge,
                            onUpdateCoffeeOrigin = onUpdateCoffeeOrigin,
                            onCustomRegionAdded = onCustomRegionAdded,
                            onCustomRegionDeleted = onCustomRegionDeleted,
                            onAddBrewRecipe = onAddBrewRecipe,
                            onUpdateBrewPourStages = onUpdateBrewPourStages,
                            rememberedGrinders = equipmentState.rememberedGrinders,
                            rememberedMachines = equipmentState.rememberedMachines,
                            preferredGrinder = equipmentState.preferredGrinder,
                            preferredMachine = equipmentState.preferredMachine,
                            onRemoveRememberedGrinder = onRemoveRememberedGrinder,
                            onRemoveRememberedMachine = onRemoveRememberedMachine
                        )
                    }
                }
            }
        }

        FastScroller(
            state = listState,
            itemCount = groupedList.size,
            getSectionTitle = { index ->
                if (index in groupedList.indices) {
                    when (val listItem = groupedList[index]) {
                        is CardListItem.Header -> listItem.title
                        is CardListItem.Item -> when (sortOption) {
                            CoffeeSortOption.ROASTER_DEFAULT -> listItem.coffeeWithRecipes.coffee.roaster
                            CoffeeSortOption.ORIGIN_COUNTRY -> listItem.coffeeWithRecipes.coffee.originCountry.ifBlank { "Unknown Origin" }
                            CoffeeSortOption.REGION -> listItem.coffeeWithRecipes.coffee.region.ifBlank { "Unknown Region" }
                            CoffeeSortOption.VARIETY -> listItem.coffeeWithRecipes.coffee.variety.ifBlank { "Unknown Variety" }
                            CoffeeSortOption.PROCESS -> listItem.coffeeWithRecipes.coffee.process.ifBlank { "Unknown Process" }
                        }
                    }
                } else ""
            },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .fillMaxHeight()
                .padding(bottom = navBarPadding + 80.dp)
        )
    }
}

@Composable
internal fun CoffeeTableListContent(
    coffees: List<CoffeeWithRecipes>,
    roasters: List<RoasterEntity>,
    navBarPadding: Dp,
    onUpdateCoffeeField: (String, String, String) -> Unit,
    onUpdateRecipeField: (String, String, String, String) -> Unit,
    onAddRecipe: (String) -> Unit,
    onDeleteRecipe: (String, String) -> Unit,
    onCopyCoffee: (CoffeeWithRecipes, RecipeEntity?) -> Unit,
    onUpdateCoffeeOrigin: (String, String, String) -> Unit,
    onCustomRegionAdded: (String, String) -> Unit,
    onCustomRegionDeleted: (String, String) -> Unit = { _, _ -> },
    onOpenCsvExport: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 960.dp)
                .fillMaxSize()
                .padding(start = 16.dp, end = 16.dp, bottom = navBarPadding + 80.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                CoffeeTableView(
                    coffees = coffees,
                    roasters = roasters,
                    onUpdateCoffeeField = onUpdateCoffeeField,
                    onUpdateRecipeField = onUpdateRecipeField,
                    onAddRecipe = onAddRecipe,
                    onDeleteRecipe = onDeleteRecipe,
                    onCopyCoffee = onCopyCoffee,
                    onUpdateCoffeeOrigin = onUpdateCoffeeOrigin,
                    onCustomRegionAdded = onCustomRegionAdded,
                    onCustomRegionDeleted = onCustomRegionDeleted
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onOpenCsvExport,
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("btn_export_excel_csv")
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        tint = CoffeeOnPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Export Excel / CSV",
                        color = CoffeeOnPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
internal fun CoffeeStartupWarningBanner(
    warning: String,
    onDismiss: () -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .background(CoffeeDanger.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                .border(1.dp, CoffeeDanger.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("startup_warning_banner"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = warning,
                color = CoffeeText,
                fontSize = 11.sp,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Dismiss warning",
                    tint = CoffeeTextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
