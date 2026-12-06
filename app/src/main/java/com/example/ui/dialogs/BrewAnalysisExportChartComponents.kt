package com.example.ui.dialogs

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.analysis.BrewAnalysisPoint
import com.example.ui.analysis.ScatterAxisMode
import com.example.ui.analysis.ScatterPointColorBucket
import com.example.ui.analysis.bucketComposeColor
import com.example.ui.analysis.classifyPointColorBucket
import com.example.ui.components.coffeeTextFieldColors
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun ExportChartPreviewBox(previewBitmap: Bitmap?) {
    if (previewBitmap == null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .background(CoffeeBackground, RoundedCornerShape(10.dp))
                .border(1.dp, CoffeeBorder, RoundedCornerShape(10.dp))
                .padding(16.dp)
                .testTag("empty_export_chart_selection"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Select at least one coffee or recipe below to preview and export the chart.",
                fontSize = 12.sp,
                color = CoffeeTextMuted
            )
        }
    } else {
        val rawRatio = (previewBitmap.width.toFloat() / previewBitmap.height.coerceAtLeast(1).toFloat())
            .coerceAtLeast(0.1f)
        val previewScrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(CoffeeBackground)
                .border(1.dp, CoffeeBorder, RoundedCornerShape(10.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CoffeeSurfaceVariant.copy(alpha = 0.5f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CHART PREVIEW",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeePrimary
                )
                Text(
                    text = if (previewBitmap.height > previewBitmap.width) {
                        "Scroll preview to see grouped legend ↕"
                    } else {
                        "Full export view"
                    },
                    fontSize = 10.sp,
                    color = CoffeeTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("text_export_preview_scroll_hint")
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 185.dp, max = 260.dp)
                    .verticalScroll(previewScrollState)
                    .padding(4.dp)
                    .testTag("scroll_export_chart_preview")
            ) {
                Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = "Exported Brew Analysis Chart Preview",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(rawRatio)
                        .testTag("img_export_brew_chart_preview")
                )
            }
        }
    }
}

@Composable
internal fun ExportCoffeeRecipeSelectorSection(
    coffeeGroups: Map<String, List<BrewAnalysisPoint>>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedRecipeIds: Set<String>,
    dotNumberByRecipeId: Map<String, Int>,
    totalEligibleCount: Int,
    selectedCount: Int,
    axisMode: ScatterAxisMode,
    onSelectAll: () -> Unit,
    onClearAll: () -> Unit,
    onToggleCoffee: (List<BrewAnalysisPoint>) -> Unit,
    onToggleRecipe: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("section_export_coffee_recipe_selector"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "COFFEES & RECIPES ($selectedCount/$totalEligibleCount)",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeePrimary,
                modifier = Modifier
                    .weight(1f)
                    .testTag("text_export_selection_count")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = onSelectAll,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier
                        .heightIn(min = 32.dp)
                        .testTag("btn_export_select_all_recipes")
                ) {
                    Text(
                        text = if (searchQuery.isBlank()) "All" else "Add Shown",
                        fontSize = 11.sp,
                        color = CoffeeText,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                OutlinedButton(
                    onClick = onClearAll,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier
                        .heightIn(min = 32.dp)
                        .testTag("btn_export_clear_all_recipes")
                ) {
                    Text("Clear", fontSize = 11.sp, color = CoffeeTextSecondary, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            singleLine = true,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search coffees or recipes",
                    tint = CoffeeTextMuted,
                    modifier = Modifier.size(16.dp)
                )
            },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("btn_clear_export_chart_search")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear search",
                            tint = CoffeeTextMuted,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            },
            placeholder = {
                Text(
                    text = "Filter coffee, roaster, method, grind…",
                    fontSize = 11.sp,
                    color = CoffeeTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            textStyle = TextStyle(fontSize = 12.sp, color = CoffeeText),
            colors = coffeeTextFieldColors(containerColor = CoffeeBackground),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_export_chart_search")
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(CoffeeBackground.copy(alpha = 0.72f))
                .border(1.dp, CoffeeBorder, RoundedCornerShape(10.dp))
        ) {
            if (coffeeGroups.isEmpty()) {
                Text(
                    text = "No coffees or recipes match \"$searchQuery\".",
                    fontSize = 11.sp,
                    color = CoffeeTextMuted,
                    modifier = Modifier
                        .padding(12.dp)
                        .testTag("empty_export_chart_search")
                )
            } else {
                val entries = coffeeGroups.entries.toList()
                entries.forEachIndexed { idx, (coffeeId, coffeePoints) ->
                    ExportCoffeeGroupCompact(
                        coffeeId = coffeeId,
                        coffeePoints = coffeePoints,
                        selectedRecipeIds = selectedRecipeIds,
                        dotNumberByRecipeId = dotNumberByRecipeId,
                        axisMode = axisMode,
                        onToggleCoffee = { onToggleCoffee(coffeePoints) },
                        onToggleRecipe = onToggleRecipe
                    )
                    if (idx < entries.lastIndex) {
                        HorizontalDivider(color = CoffeeBorder.copy(alpha = 0.55f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ExportCoffeeGroupCompact(
    coffeeId: String,
    coffeePoints: List<BrewAnalysisPoint>,
    selectedRecipeIds: Set<String>,
    dotNumberByRecipeId: Map<String, Int>,
    axisMode: ScatterAxisMode,
    onToggleCoffee: () -> Unit,
    onToggleRecipe: (String) -> Unit
) {
    val first = coffeePoints.first()
    val selectedInCoffee = coffeePoints.count { it.recipeId in selectedRecipeIds }
    val allCoffeeSelected = selectedInCoffee == coffeePoints.size
    val coffeeTitle = listOf(first.coffeeName.trim(), first.roaster.trim())
        .filter { it.isNotBlank() }
        .joinToString(" · ")
        .ifBlank { "Coffee" }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 36.dp)
                .clickable(onClick = onToggleCoffee)
                .padding(horizontal = 8.dp, vertical = 3.dp)
                .testTag("row_export_coffee_$coffeeId"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                Checkbox(
                    checked = allCoffeeSelected,
                    onCheckedChange = { onToggleCoffee() },
                    colors = CheckboxDefaults.colors(
                        checkedColor = CoffeePrimary,
                        checkmarkColor = CoffeeOnPrimary,
                        uncheckedColor = CoffeeTextMuted
                    ),
                    modifier = Modifier
                        .size(28.dp)
                        .scale(0.82f)
                        .testTag("checkbox_export_coffee_$coffeeId")
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = coffeeTitle,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "$selectedInCoffee/${coffeePoints.size}",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (selectedInCoffee > 0) CoffeePrimary else CoffeeTextMuted,
                modifier = Modifier
                    .background(CoffeeSurfaceVariant.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            )
        }

        coffeePoints.forEach { pt ->
            ExportRecipeCompactRow(
                point = pt,
                isSelected = pt.recipeId in selectedRecipeIds,
                dotNumber = dotNumberByRecipeId[pt.recipeId],
                axisMode = axisMode,
                onToggle = { onToggleRecipe(pt.recipeId) }
            )
        }
    }
}

@Composable
private fun ExportRecipeCompactRow(
    point: BrewAnalysisPoint,
    isSelected: Boolean,
    dotNumber: Int?,
    axisMode: ScatterAxisMode,
    onToggle: () -> Unit
) {
    val bucket = classifyPointColorBucket(point, axisMode)
    val dotColor = bucketComposeColor(bucket)
    val badgeInk = when (bucket) {
        ScatterPointColorBucket.SOFT_BLUE,
        ScatterPointColorBucket.MODERATE_YELLOW -> Color(0xFF170D03)
        ScatterPointColorBucket.MISSING_MUTED -> CoffeeText
        ScatterPointColorBucket.IDEAL_GREEN,
        ScatterPointColorBucket.HARD_RED -> Color.White
    }
    val doseStr = point.doseGrams?.let {
        val rounded = it.roundToInt().toDouble()
        val num = if (abs(it - rounded) < 0.05) rounded.roundToInt().toString() else String.format(Locale.US, "%.1f", it)
        "${num}g→"
    } ?: ""
    val grindStr = point.grindSetting.takeIf { it.isNotBlank() }?.let { " · G$it" } ?: ""
    val tdsStr = point.waterPpm?.let { " · ${it.roundToInt()}ppm" } ?: ""
    val compactLine = "${point.brewMethod} · $doseStr${point.yieldMl.roundToInt()}ml · ${point.brewTimeSec.roundToInt()}s$grindStr$tdsStr"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 32.dp)
            .clickable(onClick = onToggle)
            .padding(start = 26.dp, end = 8.dp, top = 2.dp, bottom = 2.dp)
            .testTag("row_export_recipe_${point.recipeId}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = CoffeePrimary,
                    checkmarkColor = CoffeeOnPrimary,
                    uncheckedColor = CoffeeTextMuted
                ),
                modifier = Modifier
                    .size(26.dp)
                    .scale(0.78f)
                    .testTag("checkbox_export_recipe_${point.recipeId}")
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .then(
                    when {
                        !isSelected -> Modifier.border(1.2.dp, CoffeeBorder, CircleShape)
                        bucket == ScatterPointColorBucket.MISSING_MUTED ->
                            Modifier
                                .background(CoffeeSurface, CircleShape)
                                .border(1.2.dp, dotColor, CircleShape)
                        else -> Modifier.background(dotColor, CircleShape)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = dotNumber?.toString() ?: "—",
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isSelected) badgeInk else CoffeeTextMuted
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = compactLine,
            fontSize = 11.sp,
            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
            color = if (isSelected) CoffeeText else CoffeeTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
