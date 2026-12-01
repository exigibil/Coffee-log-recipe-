package com.example.ui.dialogs

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.analysis.BrewAnalysisCalculator
import com.example.ui.analysis.BrewAnalysisChartExporter
import com.example.ui.analysis.BrewAnalysisFilter
import com.example.ui.analysis.BrewAnalysisPoint
import com.example.ui.analysis.ScatterAxisMode
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.ui.theme.LocalIsDarkTheme
import java.util.Locale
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
