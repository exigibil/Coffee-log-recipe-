package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.sortedUnlabeledFirst
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextSecondary

@Composable
internal fun CoffeeCardHeaderRow(
    coffeeWithRecipes: CoffeeWithRecipes,
    coffee: CoffeeEntity,
    roasterEntity: RoasterEntity?,
    allRoasters: List<RoasterEntity>,
    onUpdateCoffeeField: (coffeeId: String, field: String, value: String) -> Unit,
    onCopyCoffee: (coffee: CoffeeWithRecipes, recipe: RecipeEntity?) -> Unit,
    onOpenKnowledge: ((coffee: CoffeeWithRecipes) -> Unit)?,
    onRequestDelete: () -> Unit
) {
    var roasterDropdownExpanded by remember { mutableStateOf(false) }
    var roasterSearchQuery by remember(coffee.id) { mutableStateOf("") }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("coffee_card_header_${coffee.id}")
    ) {
        val roasterMaxWidth = (maxWidth * 0.34f).coerceIn(76.dp, 128.dp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.widthIn(max = roasterMaxWidth)) {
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
                    val sorted = allRoasters.sortedUnlabeledFirst()
                    val q = roasterSearchQuery.trim()
                    if (q.isEmpty()) sorted
                    else sorted.filter { it.name.contains(q, ignoreCase = true) }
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

            Row(
                modifier = Modifier.padding(end = 2.dp),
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
                    onClick = onRequestDelete,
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
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DeleteCoffeeConfirmBar(
    coffeeId: String,
    coffeeName: String,
    recipeCount: Int = 0,
    onConfirmDelete: () -> Unit,
    onCancel: () -> Unit
) {
    Spacer(modifier = Modifier.height(6.dp))
    val confirmMessage = if (recipeCount > 0) {
        val plural = if (recipeCount == 1) "" else "s"
        "Delete \"$coffeeName\" and $recipeCount recipe$plural?"
    } else {
        "Delete \"$coffeeName\"?"
    }
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .background(color = Color(0xFF3E2323), shape = RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("confirm_delete_coffee_bar_$coffeeId"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = confirmMessage,
            color = Color(0xFFF4D8D8),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.CenterVertically)
                .widthIn(min = 160.dp, max = 380.dp)
        )
        Row(
            modifier = Modifier.align(Alignment.CenterVertically),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Button(
                onClick = onConfirmDelete,
                colors = ButtonDefaults.buttonColors(containerColor = CoffeeDanger),
                modifier = Modifier.testTag("btn_confirm_delete_coffee_$coffeeId")
            ) {
                Text("Delete", color = Color.White, fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = onCancel,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CoffeeTextSecondary),
                border = ButtonDefaults.outlinedButtonBorder.copy(brush = SolidColor(CoffeeBorder)),
                modifier = Modifier.testTag("btn_cancel_delete_coffee_$coffeeId")
            ) {
                Text("Cancel", fontSize = 12.sp)
            }
        }
    }
    Spacer(modifier = Modifier.height(4.dp))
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
            drawOval(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFE7B874), Color(0xFFA96E32)),
                    start = Offset(beanLeft, beanTop),
                    end = Offset(beanLeft + beanWidth, beanTop + beanHeight)
                ),
                topLeft = Offset(beanLeft, beanTop),
                size = Size(beanWidth, beanHeight)
            )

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

            drawCircle(
                color = creaseColor,
                radius = w * 0.075f,
                center = Offset(w * 0.50f, h * 0.285f)
            )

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
