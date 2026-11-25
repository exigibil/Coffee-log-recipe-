package com.example.ui.analysis

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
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
        val rawX = padLeft + (((xMetric(pt, axisMode) - xMin) / xSpan) * plotW).toFloat()
        val rawY = padTop + plotH - (((yMetric(pt, axisMode) - yMin) / ySpan) * plotH).toFloat()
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
                selectedPointId = selectedPointId,
                onSelectPoint = onSelectPoint
            )
            Spacer(modifier = Modifier.height(8.dp))
            ScatterColorLegend(axisMode = axisMode)
        }
    }
}

@Composable
private fun ScatterPlotCanvas(
    points: List<BrewAnalysisPoint>,
    axisMode: ScatterAxisMode,
    selectedPointId: String?,
    onSelectPoint: (BrewAnalysisPoint) -> Unit
) {
    val textMeasurer = rememberTextMeasurer()
    val xValues = remember(points, axisMode) { points.map { xMetric(it, axisMode) } }
    val yValues = remember(points, axisMode) { points.map { yMetric(it, axisMode) } }

    val minXRaw = xValues.minOrNull() ?: 0.0
    val maxXRaw = xValues.maxOrNull() ?: 60.0
    val minYRaw = yValues.minOrNull() ?: 0.0
    val maxYRaw = yValues.maxOrNull() ?: 100.0

    val xPad = ((maxXRaw - minXRaw) * 0.14).coerceAtLeast(if (axisMode == ScatterAxisMode.TDS_VS_YIELD) 15.0 else 4.0)
    val yPad = ((maxYRaw - minYRaw) * 0.14).coerceAtLeast(10.0)
    val xMin = (minXRaw - xPad).coerceAtLeast(0.0)
    val xMax = maxXRaw + xPad
    val yMin = (minYRaw - yPad).coerceAtLeast(0.0)
    val yMax = maxYRaw + yPad

    val labelTextStyle = TextStyle(color = CoffeeTextMuted, fontSize = 9.sp, fontWeight = FontWeight.Medium)
    val axisTitleStyle = TextStyle(color = CoffeeTextSecondary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    val dotTagStyle = TextStyle(color = CoffeeText, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
    val gridColor = CoffeeBorder.copy(alpha = 0.5f)
    val selectionRingColor = CoffeeText
    val surfaceColor = CoffeeSurface
    val mutedColor = CoffeeTextMuted
    val successColor = CoffeeSuccess
    val warningColor = CoffeeWarning
    val dangerColor = CoffeeDanger

    val coffeeCounts = remember(points) { points.groupingBy { it.coffeeId }.eachCount() }
    val multipleCoffees = remember(coffeeCounts) { coffeeCounts.size > 1 }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(232.dp)
            .background(CoffeeSurfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(4.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(224.dp)
                .testTag("canvas_brew_analysis_scatter")
                .pointerInput(points, axisMode, xMin, xMax, yMin, yMax) {
                    detectTapGestures { tap ->
                        val padLeft = 44.dp.toPx()
                        val padRight = 16.dp.toPx()
                        val padTop = 14.dp.toPx()
                        val padBottom = 34.dp.toPx()
                        val plotW = (size.width - padLeft - padRight).coerceAtLeast(1f)
                        val plotH = (size.height - padTop - padBottom).coerceAtLeast(1f)
                        val xSpan = (xMax - xMin).coerceAtLeast(1.0)
                        val ySpan = (yMax - yMin).coerceAtLeast(1.0)
                        val dots = computeIndexedPlotDots(
                            points = points,
                            axisMode = axisMode,
                            padLeft = padLeft,
                            padTop = padTop,
                            plotW = plotW,
                            plotH = plotH,
                            xMin = xMin,
                            xSpan = xSpan,
                            yMin = yMin,
                            ySpan = ySpan,
                            collisionThresholdPx = 12.dp.toPx(),
                            spreadRadiusPx = 9.dp.toPx()
                        )

                        var nearest: BrewAnalysisPoint? = null
                        var bestDist = Float.MAX_VALUE
                        val hitRadiusPx = 30.dp.toPx()

                        for (dot in dots) {
                            val dist = hypot(tap.x - dot.cx, tap.y - dot.cy)
                            if (dist < bestDist && dist <= hitRadiusPx) {
                                bestDist = dist
                                nearest = dot.point
                            }
                        }
                        if (nearest != null) {
                            onSelectPoint(nearest)
                        }
                    }
                }
        ) {
            val padLeft = 44.dp.toPx()
            val padRight = 16.dp.toPx()
            val padTop = 14.dp.toPx()
            val padBottom = 34.dp.toPx()
            val plotW = (size.width - padLeft - padRight).coerceAtLeast(1f)
            val plotH = (size.height - padTop - padBottom).coerceAtLeast(1f)
            val xSpan = (xMax - xMin).coerceAtLeast(1.0)
            val ySpan = (yMax - yMin).coerceAtLeast(1.0)

            // SCA TDS ideal band overlay (50-150 ppm) when TDS is on an axis
            if (axisMode == ScatterAxisMode.TDS_VS_YIELD && 50.0 < xMax && 150.0 > xMin) {
                val bandLeft = padLeft + (((50.0.coerceIn(xMin, xMax) - xMin) / xSpan) * plotW).toFloat()
                val bandRight = padLeft + (((150.0.coerceIn(xMin, xMax) - xMin) / xSpan) * plotW).toFloat()
                drawRect(
                    color = successColor.copy(alpha = 0.08f),
                    topLeft = Offset(bandLeft, padTop),
                    size = Size((bandRight - bandLeft).coerceAtLeast(0f), plotH)
                )
            } else if (axisMode == ScatterAxisMode.TIME_VS_TDS && 50.0 < yMax && 150.0 > yMin) {
                val bandTop = padTop + plotH - (((150.0.coerceIn(yMin, yMax) - yMin) / ySpan) * plotH).toFloat()
                val bandBottom = padTop + plotH - (((50.0.coerceIn(yMin, yMax) - yMin) / ySpan) * plotH).toFloat()
                drawRect(
                    color = successColor.copy(alpha = 0.08f),
                    topLeft = Offset(padLeft, bandTop),
                    size = Size(plotW, (bandBottom - bandTop).coerceAtLeast(0f))
                )
            }

            // Grid lines and Y ticks
            val gridSteps = 4
            for (i in 0..gridSteps) {
                val frac = i / gridSteps.toFloat()
                val y = padTop + plotH - frac * plotH
                drawLine(
                    color = gridColor,
                    start = Offset(padLeft, y),
                    end = Offset(padLeft + plotW, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (i == 0) null else PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                )
                val yVal = (yMin + frac * ySpan).roundToInt().toString()
                val measured = textMeasurer.measure(yVal, style = labelTextStyle)
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(
                        (padLeft - measured.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                        (y - measured.size.height / 2f).coerceIn(0f, size.height - measured.size.height)
                    )
                )
            }

            // Vertical grid lines and X ticks
            for (i in 0..gridSteps) {
                val frac = i / gridSteps.toFloat()
                val x = padLeft + frac * plotW
                drawLine(
                    color = gridColor,
                    start = Offset(x, padTop),
                    end = Offset(x, padTop + plotH),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (i == 0) null else PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                )
                val xVal = (xMin + frac * xSpan).roundToInt().toString()
                val measured = textMeasurer.measure(xVal, style = labelTextStyle)
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(
                        (x - measured.size.width / 2f).coerceIn(padLeft, size.width - measured.size.width),
                        padTop + plotH + 4.dp.toPx()
                    )
                )
            }

            // X Axis Title
            val xTitleResult = textMeasurer.measure(axisMode.xLabel, style = axisTitleStyle)
            drawText(
                textLayoutResult = xTitleResult,
                topLeft = Offset(
                    padLeft + (plotW - xTitleResult.size.width) / 2f,
                    (size.height - xTitleResult.size.height - 1.dp.toPx()).coerceAtLeast(padTop + plotH + 16.dp.toPx())
                )
            )

            val dots = computeIndexedPlotDots(
                points = points,
                axisMode = axisMode,
                padLeft = padLeft,
                padTop = padTop,
                plotW = plotW,
                plotH = plotH,
                xMin = xMin,
                xSpan = xSpan,
                yMin = yMin,
                ySpan = ySpan,
                collisionThresholdPx = 12.dp.toPx(),
                spreadRadiusPx = 9.dp.toPx()
            )
            val orderedDots = dots.sortedBy { it.point.recipeId == selectedPointId }

            orderedDots.forEach { dot ->
                val pt = dot.point
                val px = dot.cx
                val py = dot.cy
                val isSelected = pt.recipeId == selectedPointId

                val bucket = classifyPointColorBucket(pt, axisMode)
                val dotColor = when (bucket) {
                    ScatterPointColorBucket.SOFT_BLUE -> TdsSoftBlue
                    ScatterPointColorBucket.IDEAL_GREEN -> successColor
                    ScatterPointColorBucket.MODERATE_YELLOW -> warningColor
                    ScatterPointColorBucket.HARD_RED -> dangerColor
                    ScatterPointColorBucket.MISSING_MUTED -> mutedColor
                }
                val baseRadius = when {
                    axisMode == ScatterAxisMode.TIME_VS_YIELD && pt.waterPpm != null -> {
                        (8.dp + (((pt.waterPpm / 250.0).coerceIn(0.0, 1.0) * 3.0).toFloat()).dp).toPx()
                    }
                    else -> 8.5.dp.toPx()
                }
                val dotRadius = if (isSelected) baseRadius + 1.5.dp.toPx() else baseRadius

                if (isSelected) {
                    drawCircle(
                        color = selectionRingColor.copy(alpha = 0.16f),
                        radius = dotRadius + 5.5.dp.toPx(),
                        center = Offset(px, py)
                    )
                    drawCircle(
                        color = selectionRingColor,
                        radius = dotRadius + 2.8.dp.toPx(),
                        center = Offset(px, py),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }

                if (bucket == ScatterPointColorBucket.MISSING_MUTED) {
                    drawCircle(
                        color = surfaceColor,
                        radius = dotRadius,
                        center = Offset(px, py)
                    )
                    drawCircle(
                        color = mutedColor,
                        radius = dotRadius,
                        center = Offset(px, py),
                        style = Stroke(width = 2.dp.toPx())
                    )
                } else {
                    drawCircle(
                        color = dotColor.copy(alpha = if (isSelected) 1f else 0.9f),
                        radius = dotRadius,
                        center = Offset(px, py)
                    )
                    drawCircle(
                        color = surfaceColor,
                        radius = dotRadius,
                        center = Offset(px, py),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }

                // Draw crisp 1-based recipe index inside each dot so every dot maps directly to its recipe
                val numTextColor = when (bucket) {
                    ScatterPointColorBucket.SOFT_BLUE,
                    ScatterPointColorBucket.MODERATE_YELLOW -> Color(0xFF170D03)
                    ScatterPointColorBucket.MISSING_MUTED -> selectionRingColor
                    ScatterPointColorBucket.IDEAL_GREEN,
                    ScatterPointColorBucket.HARD_RED -> Color.White
                }
                val numMeasured = textMeasurer.measure(
                    dot.number.toString(),
                    style = TextStyle(
                        color = numTextColor,
                        fontSize = if (dot.number >= 10) 7.5.sp else 9.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                )
                drawText(
                    textLayoutResult = numMeasured,
                    topLeft = Offset(
                        px - numMeasured.size.width / 2f,
                        py - numMeasured.size.height / 2f
                    )
                )

                // Show coffee/recipe callout beside selected dot or when <= 6 dots
                if (isSelected || orderedDots.size <= 6) {
                    val shortTag = buildDotShortLabel(
                        number = dot.number,
                        pt = pt,
                        sameCoffeeCount = coffeeCounts[pt.coffeeId] ?: 1,
                        multipleCoffees = multipleCoffees
                    )
                    val tagMeasured = textMeasurer.measure(shortTag, style = dotTagStyle)
                    val fitsRight = px + dotRadius + 6.dp.toPx() + tagMeasured.size.width <= padLeft + plotW
                    val labelX = if (fitsRight) {
                        px + dotRadius + 5.dp.toPx()
                    } else {
                        (px - dotRadius - 5.dp.toPx() - tagMeasured.size.width).coerceAtLeast(padLeft + 2.dp.toPx())
                    }
                    val labelY = (py - tagMeasured.size.height / 2f).coerceIn(padTop, padTop + plotH - tagMeasured.size.height)
                    if (isSelected) {
                        drawRect(
                            color = surfaceColor.copy(alpha = 0.88f),
                            topLeft = Offset(labelX - 3.dp.toPx(), labelY - 1.dp.toPx()),
                            size = Size(tagMeasured.size.width + 6.dp.toPx(), tagMeasured.size.height + 2.dp.toPx())
                        )
                    }
                    drawText(
                        textLayoutResult = tagMeasured,
                        topLeft = Offset(labelX, labelY)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScatterColorLegend(axisMode: ScatterAxisMode) {
    val entries = remember(axisMode) { legendEntriesForMode(axisMode) }
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoffeeSurfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("legend_brew_analysis"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        entries.forEach { entry ->
            val color = if (entry.bucket != null) bucketComposeColor(entry.bucket) else CoffeeText
            LegendDot(
                color = color,
                label = entry.label,
                outlined = entry.outlined
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String, outlined: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .then(
                    if (outlined) Modifier.border(1.5.dp, color, CircleShape)
                    else Modifier.background(color, CircleShape)
                )
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            fontSize = 9.sp,
            color = CoffeeTextSecondary,
            maxLines = 1
        )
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

