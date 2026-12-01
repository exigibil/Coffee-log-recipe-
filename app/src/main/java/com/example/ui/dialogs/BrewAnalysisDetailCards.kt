package com.example.ui.dialogs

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.analysis.BrewAnalysisPoint
import com.example.ui.analysis.BrewAnalysisSummary
import com.example.ui.analysis.ScatterAxisMode
import com.example.ui.analysis.ScatterPointColorBucket
import com.example.ui.analysis.bucketComposeColor
import com.example.ui.analysis.buildDotShortLabel
import com.example.ui.analysis.classifyPointColorBucket
import com.example.ui.analysis.waterPpmColorBucket
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import java.util.Locale

@Composable
internal fun BrewAnalysisPointSelectorStrip(
    points: List<BrewAnalysisPoint>,
    axisMode: ScatterAxisMode,
    selectedPointId: String?,
    onSelectPoint: (BrewAnalysisPoint) -> Unit
) {
    val coffeeCounts = remember(points) { points.groupingBy { it.coffeeId }.eachCount() }
    val multipleCoffees = coffeeCounts.size > 1
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "DOTS & RECIPES IN PLOT (${points.size})",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = CoffeeTextMuted
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            points.forEachIndexed { idx, pt ->
                val selected = pt.recipeId == selectedPointId
                val bucket = classifyPointColorBucket(pt, axisMode)
                val dotColor = bucketComposeColor(bucket)
                val dotTextColor = when (bucket) {
                    ScatterPointColorBucket.SOFT_BLUE,
                    ScatterPointColorBucket.MODERATE_YELLOW -> Color(0xFF170D03)
                    ScatterPointColorBucket.MISSING_MUTED -> CoffeeText
                    ScatterPointColorBucket.IDEAL_GREEN,
                    ScatterPointColorBucket.HARD_RED -> Color.White
                }
                val tdsSuffix = pt.waterPpm?.let { " · ${it.toInt()}ppm" } ?: ""
                val dotTag = buildDotShortLabel(
                    number = idx + 1,
                    pt = pt,
                    sameCoffeeCount = coffeeCounts[pt.coffeeId] ?: 1,
                    multipleCoffees = multipleCoffees
                )
                Box(
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) CoffeeSurfaceVariant else CoffeeSurface)
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) CoffeeText else CoffeeBorder,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable { onSelectPoint(pt) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("chip_analysis_point_$idx"),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .then(
                                    if (bucket == ScatterPointColorBucket.MISSING_MUTED) {
                                        Modifier.border(1.5.dp, dotColor, CircleShape)
                                    } else {
                                        Modifier.background(dotColor, CircleShape)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${idx + 1}",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = dotTextColor
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "$dotTag$tdsSuffix",
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) CoffeeText else CoffeeTextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun BrewAnalysisSelectedPointCard(
    point: BrewAnalysisPoint,
    dotNumber: Int? = null,
    axisMode: ScatterAxisMode = ScatterAxisMode.TIME_VS_YIELD
) {
    val tdsBucket = waterPpmColorBucket(point.waterPpm)
    val tdsBadgeColor = bucketComposeColor(tdsBucket)
    val plotBucket = classifyPointColorBucket(point, axisMode)
    val plotDotColor = bucketComposeColor(plotBucket)
    val plotDotInk = when (plotBucket) {
        ScatterPointColorBucket.SOFT_BLUE,
        ScatterPointColorBucket.MODERATE_YELLOW -> Color(0xFF170D03)
        ScatterPointColorBucket.MISSING_MUTED -> CoffeeText
        ScatterPointColorBucket.IDEAL_GREEN,
        ScatterPointColorBucket.HARD_RED -> Color.White
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .testTag("card_analysis_selected_point"),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CoffeeBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (dotNumber != null) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .then(
                                    if (plotBucket == ScatterPointColorBucket.MISSING_MUTED) {
                                        Modifier.border(1.5.dp, plotDotColor, CircleShape)
                                    } else {
                                        Modifier.background(plotDotColor, CircleShape)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$dotNumber",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = plotDotInk
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${point.roaster} — ${point.coffeeName}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = point.brewMethod + if (point.ratioText.isNotBlank()) " · Ratio ${point.ratioText}" else "",
                            fontSize = 11.sp,
                            color = CoffeePrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                if (point.waterPpm != null) {
                    Row(
                        modifier = Modifier
                            .background(tdsBadgeColor.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.WaterDrop,
                            contentDescription = null,
                            tint = tdsBadgeColor,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "${point.waterPpm.toInt()} ppm",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = tdsBadgeColor
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DetailBadge("Time", String.format(Locale.US, "%.1fs", point.brewTimeSec), Modifier.weight(1f))
                DetailBadge(
                    if (point.isYieldFromTargetWater) "Yield (~Target)" else "Yield",
                    "${point.yieldMl.toInt()} ml/g",
                    Modifier.weight(1f)
                )
                DetailBadge(
                    "Water TDS",
                    point.waterPpm?.let { "${it.toInt()} ppm" } ?: "Not set",
                    Modifier.weight(1f)
                )
            }

            val secondary = listOfNotNull(
                point.doseGrams?.let { "Dose ${it}g" },
                point.grindSetting.takeIf { it.isNotBlank() }?.let { "Grind $it" },
                point.waterTemp.takeIf { it.isNotBlank() }?.let { "Temp $it" }
            ).joinToString(" · ")
            if (secondary.isNotBlank()) {
                Text(text = secondary, fontSize = 11.sp, color = CoffeeTextSecondary)
            }
            if (point.notes.isNotBlank()) {
                Text(
                    text = point.notes,
                    fontSize = 11.sp,
                    color = CoffeeTextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DetailBadge(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(CoffeeSurfaceVariant, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(text = label, fontSize = 9.sp, color = CoffeeTextMuted, fontWeight = FontWeight.SemiBold)
        Text(text = value, fontSize = 12.sp, color = CoffeeText, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun BrewAnalysisInsightCard(summary: BrewAnalysisSummary) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_analysis_insight"),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurfaceVariant.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CoffeeBorder)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Default.Insights,
                contentDescription = null,
                tint = CoffeePrimary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = summary.insightText,
                fontSize = 12.sp,
                color = CoffeeTextSecondary,
                lineHeight = 17.sp
            )
        }
    }
}
