package com.example.ui.analysis

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.ui.theme.CoffeeWarning
import java.util.Locale
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

internal val TdsSoftBlue = Color(0xFF38BDF8)

enum class ScatterPointColorBucket {
    SOFT_BLUE,
    IDEAL_GREEN,
    MODERATE_YELLOW,
    HARD_RED,
    MISSING_MUTED
}

data class ScatterLegendEntry(
    val bucket: ScatterPointColorBucket?,
    val label: String,
    val outlined: Boolean = false
)

data class IndexedPlotDot(
    val number: Int,
    val point: BrewAnalysisPoint,
    val cx: Float,
    val cy: Float
)

data class ScatterAxisBounds(
    val xMin: Double,
    val xMax: Double,
    val yMin: Double,
    val yMax: Double,
    val xSteps: Int = 4,
    val ySteps: Int = 4
)

internal fun resolveScatterAxisBounds(
    points: List<BrewAnalysisPoint>,
    axisMode: ScatterAxisMode,
    filter: BrewAnalysisFilter
): ScatterAxisBounds {
    val xValues = points.map { xMetric(it, axisMode) }
    val yValues = points.map { yMetric(it, axisMode) }

    fun autoRange(values: List<Double>, fallbackMax: Double, minPad: Double): Pair<Double, Double> {
        val minRaw = values.minOrNull() ?: 0.0
        val maxRaw = values.maxOrNull() ?: fallbackMax
        val pad = ((maxRaw - minRaw) * 0.14).coerceAtLeast(minPad)
        return (minRaw - pad).coerceAtLeast(0.0) to (maxRaw + pad)
    }

    val (xMin, xMax, xSteps) = when {
        filter == BrewAnalysisFilter.ESPRESSO &&
            (axisMode == ScatterAxisMode.TIME_VS_YIELD || axisMode == ScatterAxisMode.TIME_VS_TDS) ->
            Triple(0.0, 45.0, 3)
        filter == BrewAnalysisFilter.BREW &&
            (axisMode == ScatterAxisMode.TIME_VS_YIELD || axisMode == ScatterAxisMode.TIME_VS_TDS) ->
            Triple(0.0, 180.0, 3)
        else -> {
            val minPad = if (axisMode == ScatterAxisMode.TDS_VS_YIELD) 15.0 else 4.0
            val (minV, maxV) = autoRange(xValues, fallbackMax = 60.0, minPad = minPad)
            Triple(minV, maxV, 4)
        }
    }

    val (yMin, yMax, ySteps) = when {
        filter == BrewAnalysisFilter.ESPRESSO &&
            (axisMode == ScatterAxisMode.TIME_VS_YIELD || axisMode == ScatterAxisMode.TDS_VS_YIELD) ->
            Triple(0.0, 60.0, 4)
        filter == BrewAnalysisFilter.BREW &&
            (axisMode == ScatterAxisMode.TIME_VS_YIELD || axisMode == ScatterAxisMode.TDS_VS_YIELD) ->
            Triple(0.0, 300.0, 3)
        else -> {
            val (minV, maxV) = autoRange(yValues, fallbackMax = 100.0, minPad = 10.0)
            Triple(minV, maxV, 4)
        }
    }

    return ScatterAxisBounds(
        xMin = xMin,
        xMax = xMax,
        yMin = yMin,
        yMax = yMax,
        xSteps = xSteps,
        ySteps = ySteps
    )
}

internal fun filterPointsForAxis(
    points: List<BrewAnalysisPoint>,
    axisMode: ScatterAxisMode
): List<BrewAnalysisPoint> = when (axisMode) {
    ScatterAxisMode.TIME_VS_YIELD -> points
    ScatterAxisMode.TDS_VS_YIELD,
    ScatterAxisMode.TIME_VS_TDS -> points.filter { it.waterPpm != null }
}

fun waterPpmColorBucket(waterPpm: Double?): ScatterPointColorBucket {
    val ppm = waterPpm ?: return ScatterPointColorBucket.MISSING_MUTED
    return when {
        ppm < 50.0 -> ScatterPointColorBucket.SOFT_BLUE
        ppm <= 150.0 -> ScatterPointColorBucket.IDEAL_GREEN
        ppm <= 200.0 -> ScatterPointColorBucket.MODERATE_YELLOW
        else -> ScatterPointColorBucket.HARD_RED
    }
}

fun classifyPointColorBucket(
    pt: BrewAnalysisPoint,
    axisMode: ScatterAxisMode
): ScatterPointColorBucket = when (axisMode) {
    ScatterAxisMode.TIME_VS_YIELD -> waterPpmColorBucket(pt.waterPpm)
    ScatterAxisMode.TDS_VS_YIELD -> when {
        pt.brewTimeSec < 22.0 -> ScatterPointColorBucket.SOFT_BLUE
        pt.brewTimeSec <= 38.0 -> ScatterPointColorBucket.IDEAL_GREEN
        pt.brewTimeSec <= 180.0 -> ScatterPointColorBucket.MODERATE_YELLOW
        else -> ScatterPointColorBucket.HARD_RED
    }
    ScatterAxisMode.TIME_VS_TDS -> when {
        pt.yieldMl <= 35.0 -> ScatterPointColorBucket.SOFT_BLUE
        pt.yieldMl <= 60.0 -> ScatterPointColorBucket.IDEAL_GREEN
        pt.yieldMl <= 200.0 -> ScatterPointColorBucket.MODERATE_YELLOW
        else -> ScatterPointColorBucket.HARD_RED
    }
}

@Composable
internal fun bucketComposeColor(bucket: ScatterPointColorBucket): Color = when (bucket) {
    ScatterPointColorBucket.SOFT_BLUE -> TdsSoftBlue
    ScatterPointColorBucket.IDEAL_GREEN -> CoffeeSuccess
    ScatterPointColorBucket.MODERATE_YELLOW -> CoffeeWarning
    ScatterPointColorBucket.HARD_RED -> CoffeeDanger
    ScatterPointColorBucket.MISSING_MUTED -> CoffeeTextMuted
}

internal fun legendEntriesForMode(axisMode: ScatterAxisMode): List<ScatterLegendEntry> = when (axisMode) {
    ScatterAxisMode.TIME_VS_YIELD -> listOf(
        ScatterLegendEntry(ScatterPointColorBucket.SOFT_BLUE, "<50 ppm Soft"),
        ScatterLegendEntry(ScatterPointColorBucket.IDEAL_GREEN, "50–150 Ideal"),
        ScatterLegendEntry(ScatterPointColorBucket.MODERATE_YELLOW, "151–200"),
        ScatterLegendEntry(ScatterPointColorBucket.HARD_RED, ">200 Hard"),
        ScatterLegendEntry(ScatterPointColorBucket.MISSING_MUTED, "No TDS", outlined = true),
        ScatterLegendEntry(null, "Selected", outlined = true)
    )
    ScatterAxisMode.TDS_VS_YIELD -> listOf(
        ScatterLegendEntry(ScatterPointColorBucket.SOFT_BLUE, "<22s Fast"),
        ScatterLegendEntry(ScatterPointColorBucket.IDEAL_GREEN, "22–38s"),
        ScatterLegendEntry(ScatterPointColorBucket.MODERATE_YELLOW, "39–180s"),
        ScatterLegendEntry(ScatterPointColorBucket.HARD_RED, ">180s Brew"),
        ScatterLegendEntry(null, "Selected", outlined = true)
    )
    ScatterAxisMode.TIME_VS_TDS -> listOf(
        ScatterLegendEntry(ScatterPointColorBucket.SOFT_BLUE, "≤35g Ristretto"),
        ScatterLegendEntry(ScatterPointColorBucket.IDEAL_GREEN, "36–60g Espresso"),
        ScatterLegendEntry(ScatterPointColorBucket.MODERATE_YELLOW, "61–200ml"),
        ScatterLegendEntry(ScatterPointColorBucket.HARD_RED, ">200ml Filter"),
        ScatterLegendEntry(null, "Selected", outlined = true)
    )
}

internal fun buildDotShortLabel(
    number: Int,
    pt: BrewAnalysisPoint,
    sameCoffeeCount: Int,
    multipleCoffees: Boolean
): String {
    val coffeeTitle = pt.coffeeName.ifBlank { pt.roaster }.take(13)
    return when {
        !multipleCoffees -> {
            val dosePart = pt.doseGrams?.let { "${formatCompactNumber(it)}g→" } ?: ""
            "#$number ${pt.brewMethod} ${dosePart}${pt.yieldMl.roundToInt()}ml (${pt.brewTimeSec.roundToInt()}s)"
        }
        sameCoffeeCount > 1 -> "#$number $coffeeTitle · ${pt.brewMethod} ${pt.brewTimeSec.roundToInt()}s"
        else -> "#$number $coffeeTitle (${pt.brewMethod})"
    }
}

internal fun buildDotFullDescription(number: Int, pt: BrewAnalysisPoint): String {
    val coffeeLabel = listOf(pt.roaster.trim(), pt.coffeeName.trim())
        .filter { it.isNotBlank() }
        .joinToString(" — ")
        .ifBlank { "Recipe" }
    val doseStr = pt.doseGrams?.let { "${formatCompactNumber(it)}g→" } ?: ""
    val grindStr = pt.grindSetting.takeIf { it.isNotBlank() }?.let { " · Grind $it" } ?: ""
    val tdsStr = pt.waterPpm?.let { " · ${it.roundToInt()}ppm" } ?: ""
    return "#$number $coffeeLabel · ${pt.brewMethod} ($doseStr${pt.yieldMl.roundToInt()}ml · ${pt.brewTimeSec.roundToInt()}s$grindStr$tdsStr)"
}

private fun formatCompactNumber(v: Double): String {
    val rounded = v.roundToInt().toDouble()
    return if (kotlin.math.abs(v - rounded) < 0.05) rounded.roundToInt().toString()
    else String.format(Locale.US, "%.1f", v)
}

internal fun computeIndexedPlotDots(
    points: List<BrewAnalysisPoint>,
    axisMode: ScatterAxisMode,
    padLeft: Float,
    padTop: Float,
    plotW: Float,
    plotH: Float,
    xMin: Double,
    xSpan: Double,
    yMin: Double,
    ySpan: Double,
    collisionThresholdPx: Float,
    spreadRadiusPx: Float
): List<IndexedPlotDot> {
    val placed = mutableListOf<IndexedPlotDot>()
    points.forEachIndexed { idx, pt ->
        val rawX = (padLeft + (((xMetric(pt, axisMode) - xMin) / xSpan) * plotW).toFloat())
            .coerceIn(padLeft, padLeft + plotW)
        val rawY = (padTop + plotH - (((yMetric(pt, axisMode) - yMin) / ySpan) * plotH).toFloat())
            .coerceIn(padTop, padTop + plotH)
        val nearbyCount = placed.count { existing ->
            hypot(existing.cx - rawX, existing.cy - rawY) < collisionThresholdPx
        }
        val (cx, cy) = if (nearbyCount == 0) {
            rawX to rawY
        } else {
            val angle = (nearbyCount * 1.15)
            val dist = spreadRadiusPx * (1f + (nearbyCount - 1) / 6f)
            val shiftedX = (rawX + cos(angle).toFloat() * dist).coerceIn(padLeft, padLeft + plotW)
            val shiftedY = (rawY + sin(angle).toFloat() * dist).coerceIn(padTop, padTop + plotH)
            shiftedX to shiftedY
        }
        placed.add(IndexedPlotDot(number = idx + 1, point = pt, cx = cx, cy = cy))
    }
    return placed
}

@Composable
internal fun BrewAnalysisScatterPlotCard(
    points: List<BrewAnalysisPoint>,
    axisMode: ScatterAxisMode,
    filter: BrewAnalysisFilter = BrewAnalysisFilter.ALL,
    selectedPointId: String?,
    onSelectPoint: (BrewAnalysisPoint) -> Unit,
    onExportChart: (() -> Unit)? = null
) {
    val plottedPoints = remember(points, axisMode) {
        filterPointsForAxis(points, axisMode)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoffeeSurface, RoundedCornerShape(14.dp))
            .border(1.dp, CoffeeBorder, RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = axisMode.title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Tap any numbered dot to inspect coffee, brew time, TDS (ppm) & yield",
                    fontSize = 11.sp,
                    color = CoffeeTextMuted
                )
            }
            if (onExportChart != null) {
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onExportChart,
                    enabled = plottedPoints.isNotEmpty(),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        1.dp,
                        if (plottedPoints.isNotEmpty()) CoffeePrimary.copy(alpha = 0.7f) else CoffeeBorder
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_export_brew_chart")
                ) {
                    Icon(
                        imageVector = Icons.Default.IosShare,
                        contentDescription = "Export Chart",
                        tint = if (plottedPoints.isNotEmpty()) CoffeePrimary else CoffeeTextMuted,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Export",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (plottedPoints.isNotEmpty()) CoffeePrimary else CoffeeTextMuted
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        if (plottedPoints.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .background(CoffeeSurfaceVariant.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .testTag("empty_brew_analysis_chart"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when (axisMode) {
                        ScatterAxisMode.TIME_VS_YIELD -> "No recipes with both Brew Time and Yield in this filter."
                        ScatterAxisMode.TDS_VS_YIELD -> "No recipes with recorded Water TDS (ppm) and Yield."
                        ScatterAxisMode.TIME_VS_TDS -> "No recipes with recorded Brew Time and Water TDS (ppm)."
                    },
                    fontSize = 12.sp,
                    color = CoffeeTextMuted,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            ScatterPlotCanvas(
                points = plottedPoints,
                axisMode = axisMode,
                filter = filter,
                selectedPointId = selectedPointId,
                onSelectPoint = onSelectPoint
            )
            Spacer(modifier = Modifier.height(8.dp))
            ScatterColorLegend(axisMode = axisMode)
        }
    }
}

internal fun xMetric(pt: BrewAnalysisPoint, axisMode: ScatterAxisMode): Double = when (axisMode) {
    ScatterAxisMode.TIME_VS_YIELD -> pt.brewTimeSec
    ScatterAxisMode.TDS_VS_YIELD -> pt.waterPpm ?: 0.0
    ScatterAxisMode.TIME_VS_TDS -> pt.brewTimeSec
}

internal fun yMetric(pt: BrewAnalysisPoint, axisMode: ScatterAxisMode): Double = when (axisMode) {
    ScatterAxisMode.TIME_VS_YIELD -> pt.yieldMl
    ScatterAxisMode.TDS_VS_YIELD -> pt.yieldMl
    ScatterAxisMode.TIME_VS_TDS -> pt.waterPpm ?: 0.0
}

