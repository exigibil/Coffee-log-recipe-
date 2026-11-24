package com.example.ui.analysis

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import kotlin.math.hypot
import kotlin.math.roundToInt

private val TdsSoftBlue = Color(0xFF38BDF8)

@Composable
internal fun BrewAnalysisScatterPlotCard(
    points: List<BrewAnalysisPoint>,
    axisMode: ScatterAxisMode,
    selectedPointId: String?,
    onSelectPoint: (BrewAnalysisPoint) -> Unit
) {
    val plottedPoints = remember(points, axisMode) {
        when (axisMode) {
            ScatterAxisMode.TIME_VS_YIELD -> points
            ScatterAxisMode.TDS_VS_YIELD,
            ScatterAxisMode.TIME_VS_TDS -> points.filter { it.waterPpm != null }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoffeeSurface, RoundedCornerShape(14.dp))
            .border(1.dp, CoffeeBorder, RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Text(
            text = axisMode.title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = CoffeeText
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "Tap any dot to inspect coffee, brew time, TDS (ppm) & yield",
            fontSize = 11.sp,
            color = CoffeeTextMuted
        )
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
    val gridColor = CoffeeBorder.copy(alpha = 0.5f)
    val highlightColor = CoffeePrimary
    val surfaceColor = CoffeeSurface
    val mutedColor = CoffeeTextMuted
    val successColor = CoffeeSuccess
    val warningColor = CoffeeWarning
    val dangerColor = CoffeeDanger

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(224.dp)
            .background(CoffeeSurfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(4.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp)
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

                        var nearest: BrewAnalysisPoint? = null
                        var bestDist = Float.MAX_VALUE
                        val hitRadiusPx = 30.dp.toPx()

                        for (pt in points) {
                            val px = padLeft + (((xMetric(pt, axisMode) - xMin) / xSpan) * plotW).toFloat()
                            val py = padTop + plotH - (((yMetric(pt, axisMode) - yMin) / ySpan) * plotH).toFloat()
                            val dist = hypot(tap.x - px, tap.y - py)
                            if (dist < bestDist && dist <= hitRadiusPx) {
                                bestDist = dist
                                nearest = pt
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

            // SCA TDS target band overlay when TDS is an axis (75-250 ppm or 50-150 ppm ideal)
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

            // Scatter Dots
            points.forEach { pt ->
                val px = padLeft + (((xMetric(pt, axisMode) - xMin) / xSpan) * plotW).toFloat()
                val py = padTop + plotH - (((yMetric(pt, axisMode) - yMin) / ySpan) * plotH).toFloat()
                val isSelected = pt.recipeId == selectedPointId

                val dotColor = pointColor(
                    pt = pt,
                    axisMode = axisMode,
                    primaryColor = highlightColor,
                    successColor = successColor,
                    warningColor = warningColor,
                    dangerColor = dangerColor,
                    mutedColor = mutedColor
                )
                val baseRadius = when {
                    axisMode == ScatterAxisMode.TIME_VS_YIELD && pt.waterPpm != null -> {
                        (5.5f + ((pt.waterPpm / 250.0).coerceIn(0.0, 1.0) * 4.5f)).toFloat().dp.toPx()
                    }
                    else -> 6.5.dp.toPx()
                }

                if (isSelected) {
                    drawCircle(
                        color = highlightColor.copy(alpha = 0.25f),
                        radius = baseRadius + 6.dp.toPx(),
                        center = Offset(px, py)
                    )
                    drawCircle(
                        color = highlightColor,
                        radius = baseRadius + 2.5.dp.toPx(),
                        center = Offset(px, py),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }

                if (pt.waterPpm == null && axisMode == ScatterAxisMode.TIME_VS_YIELD) {
                    drawCircle(
                        color = surfaceColor,
                        radius = baseRadius,
                        center = Offset(px, py)
                    )
                    drawCircle(
                        color = mutedColor,
                        radius = baseRadius,
                        center = Offset(px, py),
                        style = Stroke(width = 2.dp.toPx())
                    )
                } else {
                    drawCircle(
                        color = dotColor.copy(alpha = if (isSelected) 1f else 0.85f),
                        radius = baseRadius,
                        center = Offset(px, py)
                    )
                    drawCircle(
                        color = surfaceColor,
                        radius = baseRadius,
                        center = Offset(px, py),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }
        }
    }
}

@Composable
private fun ScatterColorLegend(axisMode: ScatterAxisMode) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoffeeSurfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when (axisMode) {
            ScatterAxisMode.TIME_VS_YIELD -> {
                LegendDot(color = TdsSoftBlue, label = "<50 ppm Soft")
                LegendDot(color = CoffeeSuccess, label = "50–150 Ideal")
                LegendDot(color = CoffeeWarning, label = "151–200")
                LegendDot(color = CoffeeDanger, label = ">200 Hard")
                LegendDot(color = CoffeeTextMuted, label = "No TDS", outlined = true)
            }
            ScatterAxisMode.TDS_VS_YIELD -> {
                LegendDot(color = TdsSoftBlue, label = "<22s Fast")
                LegendDot(color = CoffeeSuccess, label = "22–38s")
                LegendDot(color = CoffeeWarning, label = "39–180s")
                LegendDot(color = CoffeePrimary, label = ">180s Brew")
            }
            ScatterAxisMode.TIME_VS_TDS -> {
                LegendDot(color = TdsSoftBlue, label = "≤35g Ristretto")
                LegendDot(color = CoffeeSuccess, label = "36–60g Espresso")
                LegendDot(color = CoffeeWarning, label = "61–200ml")
                LegendDot(color = CoffeePrimary, label = ">200ml Filter")
            }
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

private fun xMetric(pt: BrewAnalysisPoint, axisMode: ScatterAxisMode): Double = when (axisMode) {
    ScatterAxisMode.TIME_VS_YIELD -> pt.brewTimeSec
    ScatterAxisMode.TDS_VS_YIELD -> pt.waterPpm ?: 0.0
    ScatterAxisMode.TIME_VS_TDS -> pt.brewTimeSec
}

private fun yMetric(pt: BrewAnalysisPoint, axisMode: ScatterAxisMode): Double = when (axisMode) {
    ScatterAxisMode.TIME_VS_YIELD -> pt.yieldMl
    ScatterAxisMode.TDS_VS_YIELD -> pt.yieldMl
    ScatterAxisMode.TIME_VS_TDS -> pt.waterPpm ?: 0.0
}

private fun pointColor(
    pt: BrewAnalysisPoint,
    axisMode: ScatterAxisMode,
    primaryColor: Color,
    successColor: Color,
    warningColor: Color,
    dangerColor: Color,
    mutedColor: Color
): Color {
    return when (axisMode) {
        ScatterAxisMode.TIME_VS_YIELD -> {
            val ppm = pt.waterPpm ?: return mutedColor
            when {
                ppm < 50.0 -> TdsSoftBlue
                ppm <= 150.0 -> successColor
                ppm <= 200.0 -> warningColor
                else -> dangerColor
            }
        }
        ScatterAxisMode.TDS_VS_YIELD -> when {
            pt.brewTimeSec < 22.0 -> TdsSoftBlue
            pt.brewTimeSec <= 38.0 -> successColor
            pt.brewTimeSec <= 180.0 -> warningColor
            else -> primaryColor
        }
        ScatterAxisMode.TIME_VS_TDS -> when {
            pt.yieldMl <= 35.0 -> TdsSoftBlue
            pt.yieldMl <= 60.0 -> successColor
            pt.yieldMl <= 200.0 -> warningColor
            else -> primaryColor
        }
    }
}
