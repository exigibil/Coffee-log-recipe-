package com.example.ui.dialogs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.analysis.BrewAnalysisCalculator
import com.example.ui.analysis.BrewAnalysisFilter
import com.example.ui.analysis.BrewAnalysisScatterPlotCard
import com.example.ui.analysis.BrewAnalysisSummary
import com.example.ui.analysis.ScatterAxisMode
import com.example.ui.analysis.filterPointsForAxis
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

@Composable
fun BrewAnalysisDialog(
    allCoffees: List<CoffeeWithRecipes>,
    onBackToInfo: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    BackHandler { onBackToInfo?.invoke() ?: onDismiss() }

    var filter by remember { mutableStateOf(BrewAnalysisFilter.ALL) }
    var axisMode by remember { mutableStateOf(ScatterAxisMode.TIME_VS_YIELD) }

    val (points, totalMatching) = remember(allCoffees, filter) {
        BrewAnalysisCalculator.extractPoints(allCoffees, filter)
    }
    val plottedPoints = remember(points, axisMode) {
        filterPointsForAxis(points, axisMode)
    }
    val summary = remember(points, totalMatching) {
        BrewAnalysisCalculator.buildSummary(points, totalMatching)
    }

    var selectedPointId by remember { mutableStateOf<String?>(null) }
    var showExportChartDialog by remember { mutableStateOf(false) }
    LaunchedEffect(plottedPoints, points) {
        val activePool = plottedPoints.ifEmpty { points }
        if (selectedPointId == null || activePool.none { it.recipeId == selectedPointId }) {
            selectedPointId = activePool.firstOrNull()?.recipeId
        }
    }
    val selectedPoint = remember(plottedPoints, points, selectedPointId) {
        plottedPoints.firstOrNull { it.recipeId == selectedPointId }
            ?: points.firstOrNull { it.recipeId == selectedPointId }
            ?: plottedPoints.firstOrNull()
            ?: points.firstOrNull()
    }
    val selectedDotNumber = remember(plottedPoints, selectedPoint) {
        selectedPoint?.let { sp ->
            val idx = plottedPoints.indexOfFirst { it.recipeId == sp.recipeId }
            if (idx >= 0) idx + 1 else null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f)
                .testTag("dialog_brew_analysis"),
            shape = RoundedCornerShape(16.dp),
            color = CoffeeBackground,
            border = BorderStroke(1.dp, CoffeeBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {
                BrewAnalysisHeader(
                    onBackToInfo = onBackToInfo,
                    onDismiss = onDismiss
                )
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = CoffeeBorder)
                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BrewAnalysisFilterAndAxisRow(
                        filter = filter,
                        onFilterSelected = { filter = it },
                        axisMode = axisMode,
                        onAxisModeSelected = { axisMode = it }
                    )

                    BrewAnalysisSummaryStrip(summary = summary)

                    BrewAnalysisScatterPlotCard(
                        points = points,
                        axisMode = axisMode,
                        filter = filter,
                        selectedPointId = selectedPoint?.recipeId,
                        onSelectPoint = { selectedPointId = it.recipeId },
                        onExportChart = { showExportChartDialog = true }
                    )

                    if (plottedPoints.isNotEmpty()) {
                        BrewAnalysisPointSelectorStrip(
                            points = plottedPoints,
                            axisMode = axisMode,
                            selectedPointId = selectedPoint?.recipeId,
                            onSelectPoint = { selectedPointId = it.recipeId }
                        )
                    }

                    if (selectedPoint != null) {
                        BrewAnalysisSelectedPointCard(
                            point = selectedPoint,
                            dotNumber = selectedDotNumber,
                            axisMode = axisMode
                        )
                    }

                    BrewAnalysisInsightCard(summary = summary)
                }
            }
        }
    }

    if (showExportChartDialog) {
        BrewAnalysisExportChartDialog(
            plottedPoints = plottedPoints,
            axisMode = axisMode,
            filter = filter,
            selectedPointId = selectedPoint?.recipeId,
            onDismiss = { showExportChartDialog = false }
        )
    }
}

@Composable
private fun BrewAnalysisHeader(
    onBackToInfo: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            if (onBackToInfo != null) {
                IconButton(
                    onClick = onBackToInfo,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("btn_back_to_info")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Info Menu",
                        tint = CoffeeText,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(CoffeePrimary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Analytics,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
            }
            Column {
                Text(
                    text = "Brew Analysis",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText
                )
                Text(
                    text = "Brew Time · Water TDS (ppm) · Yield scatter plot",
                    fontSize = 11.sp,
                    color = CoffeeTextMuted
                )
            }
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .size(48.dp)
                .testTag("btn_close_brew_analysis")
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Close Brew Analysis",
                tint = CoffeeTextSecondary
            )
        }
    }
}

@Composable
private fun BrewAnalysisFilterAndAxisRow(
    filter: BrewAnalysisFilter,
    onFilterSelected: (BrewAnalysisFilter) -> Unit,
    axisMode: ScatterAxisMode,
    onAxisModeSelected: (ScatterAxisMode) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BrewAnalysisFilter.entries.forEach { option ->
                val selected = filter == option
                val tag = when (option) {
                    BrewAnalysisFilter.ALL -> "chip_analysis_filter_all"
                    BrewAnalysisFilter.ESPRESSO -> "chip_analysis_filter_espresso"
                    BrewAnalysisFilter.BREW -> "chip_analysis_filter_brew"
                }
                Box(
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) CoffeePrimary else CoffeeSurface)
                        .border(1.dp, if (selected) CoffeePrimary else CoffeeBorder, RoundedCornerShape(999.dp))
                        .clickable { onFilterSelected(option) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag(tag),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = option.label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) CoffeeOnPrimary else CoffeeText
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CoffeeSurfaceVariant, RoundedCornerShape(10.dp))
                .border(1.dp, CoffeeBorder, RoundedCornerShape(10.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ScatterAxisMode.entries.forEach { mode ->
                val selected = axisMode == mode
                val tag = when (mode) {
                    ScatterAxisMode.TIME_VS_YIELD -> "tab_axis_time_yield"
                    ScatterAxisMode.TDS_VS_YIELD -> "tab_axis_tds_yield"
                    ScatterAxisMode.TIME_VS_TDS -> "tab_axis_time_tds"
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 36.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (selected) CoffeePrimary else CoffeeSurface.copy(alpha = 0.4f))
                        .clickable { onAxisModeSelected(mode) }
                        .padding(horizontal = 6.dp, vertical = 7.dp)
                        .testTag(tag),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.shortLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) CoffeeOnPrimary else CoffeeText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun BrewAnalysisSummaryStrip(summary: BrewAnalysisSummary) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SummaryMetricTile(
            label = "PLOTTED",
            value = "${summary.plottedCount}/${summary.totalRecipes}",
            modifier = Modifier.weight(1f)
        )
        SummaryMetricTile(
            label = "AVG TIME",
            value = summary.avgTimeSec?.let { String.format(Locale.US, "%.1fs", it) } ?: "—",
            modifier = Modifier.weight(1f)
        )
        SummaryMetricTile(
            label = "AVG YIELD",
            value = summary.avgYieldMl?.let { String.format(Locale.US, "%.0fml", it) } ?: "—",
            modifier = Modifier.weight(1f)
        )
        SummaryMetricTile(
            label = "AVG TDS",
            value = summary.avgWaterPpm?.let { "${it.toInt()}ppm" } ?: "—",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SummaryMetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(CoffeeSurface, RoundedCornerShape(10.dp))
            .border(1.dp, CoffeeBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = CoffeeTextMuted)
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = CoffeePrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}



