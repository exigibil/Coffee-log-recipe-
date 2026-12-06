package com.example.ui.analysis

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.roundToInt

internal data class ChartExportPaletteColors(
    val surfaceColor: Int,
    val textColor: Int,
    val secondaryTextColor: Int,
    val mutedTextColor: Int,
    val primaryColor: Int,
    val successColor: Int,
    val warningColor: Int,
    val dangerColor: Int,
    val softBlueColor: Int,
    val darkInkColor: Int,
    val whiteInkColor: Int
)

internal fun drawChartPlotDots(
    canvas: Canvas,
    dots: List<IndexedPlotDot>,
    plottedPoints: List<BrewAnalysisPoint>,
    axisMode: ScatterAxisMode,
    selectedPointId: String?,
    padLeft: Float,
    padRight: Float,
    padTop: Float,
    padBottom: Float,
    colors: ChartExportPaletteColors
) {
    val dotLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colors.textColor
        textSize = 17f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val dotLabelBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colors.surfaceColor
        alpha = 215
        style = Paint.Style.FILL
    }
    val dotNumberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 17f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val coffeeCounts = plottedPoints.groupingBy { it.coffeeId }.eachCount()
    val multipleCoffees = coffeeCounts.size > 1
    val ordered = dots.sortedBy { it.point.recipeId == selectedPointId }

    ordered.forEach { dot ->
        val pt = dot.point
        val cx = dot.cx
        val cy = dot.cy
        val isSelected = pt.recipeId == selectedPointId
        val bucket = classifyPointColorBucket(pt, axisMode)
        val fillColor = resolveBucketPaintColor(bucket, colors)
        val radius = when {
            axisMode == ScatterAxisMode.TIME_VS_YIELD && pt.waterPpm != null -> {
                (16f + ((pt.waterPpm / 250.0).coerceIn(0.0, 1.0) * 6.0).toFloat())
            }
            else -> 17f
        }

        if (isSelected) {
            val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colors.textColor
                alpha = 42
                style = Paint.Style.FILL
            }
            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colors.textColor
                style = Paint.Style.STROKE
                strokeWidth = 4f
            }
            canvas.drawCircle(cx, cy, radius + 10f, haloPaint)
            canvas.drawCircle(cx, cy, radius + 4.5f, ringPaint)
        }

        if (bucket == ScatterPointColorBucket.MISSING_MUTED) {
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colors.surfaceColor
                style = Paint.Style.FILL
            }
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colors.mutedTextColor
                style = Paint.Style.STROKE
                strokeWidth = 3.5f
            }
            canvas.drawCircle(cx, cy, radius, fillPaint)
            canvas.drawCircle(cx, cy, radius, strokePaint)
        } else {
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fillColor
                alpha = if (isSelected) 255 else 235
                style = Paint.Style.FILL
            }
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colors.surfaceColor
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
            canvas.drawCircle(cx, cy, radius, fillPaint)
            canvas.drawCircle(cx, cy, radius, strokePaint)
        }

        dotNumberPaint.color = resolveBucketInkColor(bucket, colors)
        dotNumberPaint.textSize = if (dot.number >= 10) 14f else 17f
        val numBaseline = cy - (dotNumberPaint.ascent() + dotNumberPaint.descent()) / 2f
        canvas.drawText(dot.number.toString(), cx, numBaseline, dotNumberPaint)

        if (isSelected || plottedPoints.size <= 12) {
            val shortLabel = buildDotShortLabel(
                number = dot.number,
                pt = pt,
                sameCoffeeCount = coffeeCounts[pt.coffeeId] ?: 1,
                multipleCoffees = multipleCoffees
            )
            val textW = dotLabelPaint.measureText(shortLabel)
            val placeRight = cx + radius + 12f + textW <= padRight
            val textLeft = if (placeRight) {
                cx + radius + 10f
            } else {
                (cx - radius - 10f - textW).coerceAtLeast(padLeft + 4f)
            }
            val baseline = (cy + 5f).coerceIn(padTop + 22f, padBottom - 10f)
            val pillRect = RectF(textLeft - 5f, baseline - 17f, textLeft + textW + 5f, baseline + 6f)
            canvas.drawRoundRect(pillRect, 6f, 6f, dotLabelBgPaint)
            dotLabelPaint.textAlign = Paint.Align.LEFT
            canvas.drawText(shortLabel, textLeft, baseline, dotLabelPaint)
        }
    }
}

internal fun computeGroupedKeySectionHeight(
    points: List<BrewAnalysisPoint>,
    maxKeyItems: Int,
    keyHeaderHeight: Int,
    coffeeHeaderHeight: Int,
    keyRowHeight: Int,
    groupGap: Int,
    bottomPadding: Int
): Int {
    val shown = points.take(maxKeyItems)
    if (shown.isEmpty()) return 0
    val groups = shown.groupBy { it.coffeeId }
    val groupsHeight = groups.values.sumOf { groupPoints ->
        val rowCount = (groupPoints.size + 1) / 2
        coffeeHeaderHeight + rowCount * keyRowHeight + groupGap
    }
    val overflowHeight = if (points.size > maxKeyItems) 28 else 0
    return keyHeaderHeight + groupsHeight + overflowHeight + bottomPadding
}

internal fun buildGroupedDotRecipeSummary(pt: BrewAnalysisPoint): String {
    val doseStr = pt.doseGrams?.let { d ->
        val rounded = d.roundToInt().toDouble()
        val num = if (kotlin.math.abs(d - rounded) < 0.05) {
            rounded.roundToInt().toString()
        } else {
            String.format(java.util.Locale.US, "%.1f", d)
        }
        "${num}g→"
    } ?: ""
    val grindStr = pt.grindSetting.takeIf { it.isNotBlank() }?.let { " · G$it" } ?: ""
    val tdsStr = pt.waterPpm?.let { " · ${it.roundToInt()}ppm" } ?: ""
    return "${pt.brewMethod} · $doseStr${pt.yieldMl.roundToInt()}ml · ${pt.brewTimeSec.roundToInt()}s$grindStr$tdsStr"
}

private fun fitTextWithEllipsis(text: String, paint: Paint, maxWidthPx: Float): String {
    if (paint.measureText(text) <= maxWidthPx) return text
    val ellipsis = "…"
    val available = (maxWidthPx - paint.measureText(ellipsis)).coerceAtLeast(10f)
    val count = paint.breakText(text, true, available, null)
    return if (count <= 0) ellipsis else text.substring(0, count).trimEnd() + ellipsis
}

internal fun drawChartLegendAndKeySection(
    canvas: Canvas,
    dots: List<IndexedPlotDot>,
    axisMode: ScatterAxisMode,
    summary: BrewAnalysisSummary,
    baseChartHeight: Int,
    imageWidth: Int,
    maxKeyItems: Int,
    keyHeaderHeight: Int,
    coffeeHeaderHeight: Int,
    keyRowHeight: Int,
    groupGap: Int,
    solidGridPaint: Paint,
    subtitlePaint: Paint,
    colors: ChartExportPaletteColors
) {
    val legendItems = legendEntriesForMode(axisMode)
    var lx = 56f
    val ly = baseChartHeight - 86f
    val legendTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colors.secondaryTextColor
        textSize = 18f
    }
    legendItems.forEach { entry ->
        val dotColor = entry.bucket?.let { resolveBucketPaintColor(it, colors) } ?: colors.textColor
        if (entry.outlined) {
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = dotColor
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
            canvas.drawCircle(lx + 8f, ly - 6f, 7f, strokePaint)
        } else {
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = dotColor
                style = Paint.Style.FILL
            }
            canvas.drawCircle(lx + 8f, ly - 6f, 7.5f, dotPaint)
        }
        canvas.drawText(entry.label, lx + 22f, ly, legendTextPaint)
        lx += 22f + legendTextPaint.measureText(entry.label) + 22f
    }

    canvas.drawText(summary.insightText.take(105), 52f, baseChartHeight - 44f, subtitlePaint)

    val shownDots = dots.take(maxKeyItems)
    val hasOverflowNotice = dots.size > maxKeyItems
    if (shownDots.isNotEmpty()) {
        val dividerY = baseChartHeight - 16f
        canvas.drawLine(52f, dividerY, imageWidth - 52f, dividerY, solidGridPaint)

        val coffeeGroups = shownDots.groupBy { it.point.coffeeId }
        val keyHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.primaryColor
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(
            "DOTS / RECIPES BY COFFEE (${coffeeGroups.size} coffees · ${dots.size} dots)",
            52f,
            dividerY + 34f,
            keyHeaderPaint
        )

        val coffeeTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.textColor
            textSize = 19f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val coffeeCountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.primaryColor
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val groupAccentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.primaryColor
            style = Paint.Style.FILL
        }
        val keyRowTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.secondaryTextColor
            textSize = 17.5f
        }
        val keyBulletNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        var cursorY = dividerY + keyHeaderHeight
        val leftBulletX = 76f
        val rightBulletX = 612f
        val colTwoTextMaxW = (imageWidth - 56f) - (rightBulletX + 22f)
        val colOneTextMaxW = (rightBulletX - 24f) - (leftBulletX + 22f)
        val singleItemTextMaxW = (imageWidth - 56f) - (leftBulletX + 22f)

        coffeeGroups.values.forEach { groupDots ->
            val firstPt = groupDots.first().point
            val groupName = listOf(firstPt.roaster.trim(), firstPt.coffeeName.trim())
                .filter { it.isNotBlank() }
                .joinToString(" — ")
                .ifBlank { "Coffee" }
            val headerCenterY = cursorY + coffeeHeaderHeight / 2f
            canvas.drawRoundRect(
                RectF(52f, headerCenterY - 9f, 58f, headerCenterY + 9f),
                3f,
                3f,
                groupAccentPaint
            )
            val fittedGroupName = fitTextWithEllipsis(groupName, coffeeTitlePaint, imageWidth - 190f)
            val titleBaseline = headerCenterY - (coffeeTitlePaint.ascent() + coffeeTitlePaint.descent()) / 2f
            canvas.drawText(fittedGroupName, 68f, titleBaseline, coffeeTitlePaint)

            val countLabel = "${groupDots.size} recipe${if (groupDots.size == 1) "" else "s"}"
            val countW = coffeeCountPaint.measureText(countLabel)
            canvas.drawText(countLabel, imageWidth - 56f - countW, titleBaseline, coffeeCountPaint)

            cursorY += coffeeHeaderHeight
            val isSingleItemGroup = groupDots.size == 1

            groupDots.chunked(2).forEach { rowPair ->
                val rowCenterY = cursorY + keyRowHeight / 2f
                rowPair.forEachIndexed { colIdx, dot ->
                    val bulletX = if (colIdx == 0) leftBulletX else rightBulletX
                    val maxTextW = when {
                        isSingleItemGroup -> singleItemTextMaxW
                        colIdx == 0 -> colOneTextMaxW
                        else -> colTwoTextMaxW
                    }
                    val bucket = classifyPointColorBucket(dot.point, axisMode)
                    val dotColor = resolveBucketPaintColor(bucket, colors)
                    if (bucket == ScatterPointColorBucket.MISSING_MUTED) {
                        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = colors.surfaceColor
                            style = Paint.Style.FILL
                        }
                        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = colors.mutedTextColor
                            style = Paint.Style.STROKE
                            strokeWidth = 2.5f
                        }
                        canvas.drawCircle(bulletX, rowCenterY, 11.5f, fillPaint)
                        canvas.drawCircle(bulletX, rowCenterY, 11.5f, strokePaint)
                    } else {
                        val bulletPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = dotColor
                            style = Paint.Style.FILL
                        }
                        canvas.drawCircle(bulletX, rowCenterY, 11.5f, bulletPaint)
                    }
                    keyBulletNumPaint.color = resolveBucketInkColor(bucket, colors)
                    val bulletBaseline = rowCenterY - (keyBulletNumPaint.ascent() + keyBulletNumPaint.descent()) / 2f
                    canvas.drawText(dot.number.toString(), bulletX, bulletBaseline, keyBulletNumPaint)

                    val recipeSummary = fitTextWithEllipsis(
                        buildGroupedDotRecipeSummary(dot.point),
                        keyRowTextPaint,
                        maxTextW
                    )
                    val textBaseline = rowCenterY - (keyRowTextPaint.ascent() + keyRowTextPaint.descent()) / 2f
                    canvas.drawText(recipeSummary, bulletX + 22f, textBaseline, keyRowTextPaint)
                }
                cursorY += keyRowHeight
            }
            cursorY += groupGap
        }

        if (hasOverflowNotice) {
            canvas.drawText(
                "+ ${dots.size - maxKeyItems} more recipe(s) plotted above.",
                60f,
                cursorY + 14f,
                subtitlePaint
            )
        }
    }
}

private fun resolveBucketPaintColor(
    bucket: ScatterPointColorBucket,
    colors: ChartExportPaletteColors
): Int = when (bucket) {
    ScatterPointColorBucket.SOFT_BLUE -> colors.softBlueColor
    ScatterPointColorBucket.IDEAL_GREEN -> colors.successColor
    ScatterPointColorBucket.MODERATE_YELLOW -> colors.warningColor
    ScatterPointColorBucket.HARD_RED -> colors.dangerColor
    ScatterPointColorBucket.MISSING_MUTED -> colors.mutedTextColor
}

private fun resolveBucketInkColor(
    bucket: ScatterPointColorBucket,
    colors: ChartExportPaletteColors
): Int = when (bucket) {
    ScatterPointColorBucket.SOFT_BLUE,
    ScatterPointColorBucket.MODERATE_YELLOW -> colors.darkInkColor
    ScatterPointColorBucket.MISSING_MUTED -> colors.textColor
    ScatterPointColorBucket.IDEAL_GREEN,
    ScatterPointColorBucket.HARD_RED -> colors.whiteInkColor
}
