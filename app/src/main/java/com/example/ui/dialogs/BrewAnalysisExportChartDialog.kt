package com.example.ui.dialogs

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.analysis.BrewAnalysisCalculator
import com.example.ui.analysis.BrewAnalysisChartExporter
import com.example.ui.analysis.BrewAnalysisFilter
import com.example.ui.analysis.BrewAnalysisPoint
import com.example.ui.analysis.ScatterAxisMode
import com.example.ui.analysis.ScatterPointColorBucket
import com.example.ui.analysis.bucketComposeColor
import com.example.ui.analysis.classifyPointColorBucket
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.ui.theme.LocalIsDarkTheme
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun BrewAnalysisExportChartDialog(
    plottedPoints: List<BrewAnalysisPoint>,
    axisMode: ScatterAxisMode,
    filter: BrewAnalysisFilter,
    selectedPointId: String?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current

    var searchQuery by remember { mutableStateOf("") }
    var selectedRecipeIds by remember(plottedPoints) {
        mutableStateOf(plottedPoints.map { it.recipeId }.toSet())
    }
    val selectedExportPoints = remember(plottedPoints, selectedRecipeIds) {
        plottedPoints.filter { it.recipeId in selectedRecipeIds }
    }
    val exportSummary = remember(selectedExportPoints) {
        BrewAnalysisCalculator.buildSummary(selectedExportPoints, selectedExportPoints.size)
    }
    val dotNumberByRecipeId = remember(selectedExportPoints) {
        selectedExportPoints.mapIndexed { idx, pt -> pt.recipeId to (idx + 1) }.toMap()
    }
    val filteredGroups = remember(plottedPoints, searchQuery) {
        filterExportCoffeeGroups(plottedPoints, searchQuery)
    }
    val visibleRecipeIds = remember(filteredGroups) {
        filteredGroups.values.flatten().map { it.recipeId }.toSet()
    }
    val previewBitmap = remember(selectedExportPoints, axisMode, filter, exportSummary, selectedPointId, isDarkTheme) {
        if (selectedExportPoints.isEmpty()) {
            null
        } else {
            BrewAnalysisChartExporter.renderChartBitmap(
                points = selectedExportPoints,
                axisMode = axisMode,
                filter = filter,
                summary = exportSummary,
                selectedPointId = selectedPointId,
                isDarkTheme = isDarkTheme
            )
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        val bmp = previewBitmap ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            val saved = BrewAnalysisChartExporter.writeChartPngToUri(context, uri, bmp)
            Toast.makeText(
                context,
                if (saved) "Chart exported as PNG" else "Could not save chart PNG",
                Toast.LENGTH_SHORT
            ).show()
            if (saved) onDismiss()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.90f)
                .testTag("dialog_export_brew_chart"),
            shape = RoundedCornerShape(16.dp),
            color = CoffeeSurface,
            border = BorderStroke(1.dp, CoffeeBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {
                ExportChartDialogHeader(
                    axisMode = axisMode,
                    filter = filter,
                    onDismiss = onDismiss
                )
                Spacer(modifier = Modifier.height(6.dp))
                HorizontalDivider(color = CoffeeBorder)
                Spacer(modifier = Modifier.height(8.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ExportChartPreviewBox(previewBitmap = previewBitmap)

                    ExportCoffeeRecipeSelectorSection(
                        coffeeGroups = filteredGroups,
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        selectedRecipeIds = selectedRecipeIds,
                        dotNumberByRecipeId = dotNumberByRecipeId,
                        totalEligibleCount = plottedPoints.size,
                        selectedCount = selectedExportPoints.size,
                        axisMode = axisMode,
                        onSelectAll = {
                            selectedRecipeIds = if (searchQuery.isBlank()) {
                                plottedPoints.map { it.recipeId }.toSet()
                            } else {
                                selectedRecipeIds + visibleRecipeIds
                            }
                        },
                        onClearAll = {
                            selectedRecipeIds = if (searchQuery.isBlank()) {
                                emptySet()
                            } else {
                                selectedRecipeIds - visibleRecipeIds
                            }
                        },
                        onToggleCoffee = { coffeePoints ->
                            val coffeeIds = coffeePoints.map { it.recipeId }.toSet()
                            val allSelected = coffeeIds.all { it in selectedRecipeIds }
                            selectedRecipeIds = if (allSelected) {
                                selectedRecipeIds - coffeeIds
                            } else {
                                selectedRecipeIds + coffeeIds
                            }
                        },
                        onToggleRecipe = { recipeId ->
                            selectedRecipeIds = if (recipeId in selectedRecipeIds) {
                                selectedRecipeIds - recipeId
                            } else {
                                selectedRecipeIds + recipeId
                            }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = CoffeeBorder)
                Spacer(modifier = Modifier.height(8.dp))

                ExportChartDialogFooter(
                    canExport = selectedExportPoints.isNotEmpty(),
                    onDismiss = onDismiss,
                    onSavePng = {
                        saveLauncher.launch(BrewAnalysisChartExporter.suggestFileName(axisMode, filter))
                    },
                    onSharePng = {
                        val file = BrewAnalysisChartExporter.exportChartPngToCache(
                            context = context,
                            points = selectedExportPoints,
                            axisMode = axisMode,
                            filter = filter,
                            summary = exportSummary,
                            selectedPointId = selectedPointId,
                            isDarkTheme = isDarkTheme
                        )
                        val shared = BrewAnalysisChartExporter.shareChartPng(context, file)
                        if (!shared) {
                            Toast.makeText(
                                context,
                                "Saved chart image to cache: ${file.name}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                )
            }
        }
    }
}

internal fun filterExportCoffeeGroups(
    plottedPoints: List<BrewAnalysisPoint>,
    query: String
): Map<String, List<BrewAnalysisPoint>> {
    val grouped = plottedPoints.groupBy { it.coffeeId }
    val trimmed = query.trim().lowercase(Locale.US)
    if (trimmed.isEmpty()) return grouped

    val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
    fun matchesToken(haystack: String, token: String): Boolean {
        return if (token.all { it.isDigit() }) {
            Regex("(?<![0-9])${Regex.escape(token)}(?![0-9])").containsMatchIn(haystack)
        } else {
            haystack.contains(token)
        }
    }

    val result = linkedMapOf<String, List<BrewAnalysisPoint>>()
    grouped.forEach { (coffeeId, coffeePoints) ->
        val first = coffeePoints.first()
        val coffeeText = "${first.roaster} ${first.coffeeName}".lowercase(Locale.US)
        val coffeeMatchesAllTokens = tokens.all { matchesToken(coffeeText, it) }
        if (coffeeMatchesAllTokens) {
            result[coffeeId] = coffeePoints
        } else {
            val matchingRecipes = coffeePoints.filter { pt ->
                val recipeHaystack = listOfNotNull(
                    pt.roaster,
                    pt.coffeeName,
                    pt.brewMethod,
                    pt.recipeType,
                    pt.grindSetting,
                    pt.waterTemp,
                    pt.doseGrams?.toString(),
                    pt.yieldMl.roundToInt().toString(),
                    pt.brewTimeSec.roundToInt().toString(),
                    pt.waterPpm?.roundToInt()?.toString(),
                    pt.notes
                ).joinToString(" ").lowercase(Locale.US)
                tokens.all { matchesToken(recipeHaystack, it) }
            }
            if (matchingRecipes.isNotEmpty()) {
                result[coffeeId] = matchingRecipes
            }
        }
    }
    return result
}

@Composable
private fun ExportChartDialogHeader(
    axisMode: ScatterAxisMode,
    filter: BrewAnalysisFilter,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Export Brew Analysis Chart",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeText
            )
            Text(
                text = "${axisMode.title} (${filter.label})",
                fontSize = 11.sp,
                color = CoffeeTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .size(48.dp)
                .testTag("btn_close_export_brew_chart_icon")
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Close Export Chart",
                tint = CoffeeTextSecondary
            )
        }
    }
}

@Composable
private fun ExportChartPreviewBox(previewBitmap: android.graphics.Bitmap?) {
    if (previewBitmap == null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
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
        val ratio = (previewBitmap.width.toFloat() / previewBitmap.height.coerceAtLeast(1).toFloat())
            .coerceIn(0.4f, 2.0f)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(CoffeeBackground)
                .border(1.dp, CoffeeBorder, RoundedCornerShape(10.dp))
                .padding(4.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = previewBitmap.asImageBitmap(),
                contentDescription = "Exported Brew Analysis Chart Preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 240.dp)
                    .aspectRatio(ratio)
                    .testTag("img_export_brew_chart_preview")
            )
        }
    }
}

@Composable
private fun ExportCoffeeRecipeSelectorSection(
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
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = CoffeeText),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CoffeePrimary,
                unfocusedBorderColor = CoffeeBorder,
                focusedContainerColor = CoffeeBackground,
                unfocusedContainerColor = CoffeeBackground
            ),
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

@Composable
private fun ExportChartDialogFooter(
    canExport: Boolean,
    onDismiss: () -> Unit,
    onSavePng: () -> Unit,
    onSharePng: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(
            onClick = onDismiss,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("btn_close_export_brew_chart")
        ) {
            Text("Close", color = CoffeeTextSecondary)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onSavePng,
                enabled = canExport,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_save_brew_chart_png")
            ) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = null,
                    tint = if (canExport) CoffeeText else CoffeeTextMuted,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "Save PNG",
                    color = if (canExport) CoffeeText else CoffeeTextMuted,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Button(
                onClick = onSharePng,
                enabled = canExport,
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_share_brew_chart_png")
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = null,
                    tint = CoffeeOnPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text("Share PNG", color = CoffeeOnPrimary, fontWeight = FontWeight.Bold)
            }
        }
    }
}
