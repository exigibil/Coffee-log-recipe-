package com.example.ui.analysis

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import com.example.ui.theme.DarkCoffeePalette
import com.example.ui.theme.LightCoffeePalette
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.roundToInt

object BrewAnalysisChartExporter {

    private const val IMAGE_WIDTH = 1200
    private const val BASE_CHART_HEIGHT = 860
    private const val KEY_HEADER_HEIGHT = 52
    private const val KEY_ROW_HEIGHT = 36
    private const val KEY_BOTTOM_PADDING = 28
    private const val MAX_KEY_ITEMS = 24

    fun suggestFileName(axisMode: ScatterAxisMode, filter: BrewAnalysisFilter): String {
        val axisSlug = axisMode.name.lowercase(Locale.US)
        val filterSlug = filter.name.lowercase(Locale.US)
        return "coffee_brew_analysis_${filterSlug}_${axisSlug}.png"
    }

    fun renderChartBitmap(
        points: List<BrewAnalysisPoint>,
        axisMode: ScatterAxisMode,
        filter: BrewAnalysisFilter,
        summary: BrewAnalysisSummary,
        selectedPointId: String?,
        isDarkTheme: Boolean = true
    ): Bitmap {
        val palette = if (isDarkTheme) DarkCoffeePalette else LightCoffeePalette
        val plottedPoints = filterPointsForAxis(points, axisMode)
        val keyItemCount = plottedPoints.size.coerceAtMost(MAX_KEY_ITEMS)
        val hasOverflowNotice = plottedPoints.size > MAX_KEY_ITEMS
        val keySectionHeight = if (keyItemCount == 0) {
            0
        } else {
            KEY_HEADER_HEIGHT + keyItemCount * KEY_ROW_HEIGHT + (if (hasOverflowNotice) 28 else 0) + KEY_BOTTOM_PADDING
        }
        val imageHeight = BASE_CHART_HEIGHT + keySectionHeight

        val bitmap = Bitmap.createBitmap(IMAGE_WIDTH, imageHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgColor = palette.background.toArgb()
        val surfaceColor = palette.surface.toArgb()
        val surfaceVariantColor = palette.surfaceVariant.toArgb()
        val borderColor = palette.border.toArgb()
        val textColor = palette.text.toArgb()
        val secondaryTextColor = palette.textSecondary.toArgb()
        val mutedTextColor = palette.textMuted.toArgb()
        val primaryColor = palette.primary.toArgb()
        val successColor = palette.success.toArgb()
        val warningColor = palette.warning.toArgb()
        val dangerColor = palette.danger.toArgb()
        val softBlueColor = 0xFF38BDF8.toInt()
        val darkInkColor = 0xFF170D03.toInt()
        val whiteInkColor = 0xFFFFFFFF.toInt()

        canvas.drawColor(bgColor)

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = surfaceColor
            style = Paint.Style.FILL
        }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val outerCard = RectF(24f, 24f, IMAGE_WIDTH - 24f, imageHeight - 24f)
        canvas.drawRoundRect(outerCard, 24f, 24f, cardPaint)
        canvas.drawRoundRect(outerCard, 24f, 24f, cardBorderPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedTextColor
            textSize = 20f
        }
        val metricPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryColor
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val distinctCoffees = plottedPoints.map { it.coffeeId }.toSet().size
        canvas.drawText("Brew Analysis — ${axisMode.title}", 52f, 74f, titlePaint)
        val avgTimeStr = summary.avgTimeSec?.let { String.format(Locale.US, "%.1fs", it) } ?: "—"
        val avgYieldStr = summary.avgYieldMl?.let { String.format(Locale.US, "%.0fml", it) } ?: "—"
        val avgTdsStr = summary.avgWaterPpm?.let { "${it.toInt()} ppm" } ?: "—"
        canvas.drawText(
            "Filter: ${filter.label}  ·  Coffees: $distinctCoffees  ·  Dots: ${plottedPoints.size}  ·  Avg Time: $avgTimeStr  ·  Avg Yield: $avgYieldStr  ·  Avg TDS: $avgTdsStr",
            52f,
            108f,
            metricPaint
        )

        val plotBox = RectF(52f, 130f, IMAGE_WIDTH - 52f, BASE_CHART_HEIGHT - 138f)
        val plotBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = surfaceVariantColor
            alpha = 110
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(plotBox, 18f, 18f, plotBgPaint)

        val padLeft = plotBox.left + 84f
        val padRight = plotBox.right - 34f
        val padTop = plotBox.top + 30f
        val padBottom = plotBox.bottom - 66f
        val plotW = (padRight - padLeft).coerceAtLeast(1f)
        val plotH = (padBottom - padTop).coerceAtLeast(1f)

        val xValues = plottedPoints.map { xMetric(it, axisMode) }
        val yValues = plottedPoints.map { yMetric(it, axisMode) }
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
        val xSpan = (xMax - xMin).coerceAtLeast(1.0)
        val ySpan = (yMax - yMin).coerceAtLeast(1.0)

        // Ideal SCA 50-150 ppm band when TDS is an axis
        val bandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = successColor
            alpha = 26
            style = Paint.Style.FILL
        }
        if (axisMode == ScatterAxisMode.TDS_VS_YIELD && 50.0 < xMax && 150.0 > xMin) {
            val left = padLeft + (((50.0.coerceIn(xMin, xMax) - xMin) / xSpan) * plotW).toFloat()
            val right = padLeft + (((150.0.coerceIn(xMin, xMax) - xMin) / xSpan) * plotW).toFloat()
            canvas.drawRect(left, padTop, right, padBottom, bandPaint)
        } else if (axisMode == ScatterAxisMode.TIME_VS_TDS && 50.0 < yMax && 150.0 > yMin) {
            val top = padBottom - (((150.0.coerceIn(yMin, yMax) - yMin) / ySpan) * plotH).toFloat()
            val bottom = padBottom - (((50.0.coerceIn(yMin, yMax) - yMin) / ySpan) * plotH).toFloat()
            canvas.drawRect(padLeft, top, padRight, bottom, bandPaint)
        }

        val solidGridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            strokeWidth = 2f
        }
        val dashedGridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            strokeWidth = 1.6f
            pathEffect = DashPathEffect(floatArrayOf(10f, 10f), 0f)
        }
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedTextColor
            textSize = 20f
        }
        val axisLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryTextColor
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val steps = 4
        for (i in 0..steps) {
            val frac = i / steps.toFloat()
            val y = padBottom - frac * plotH
            canvas.drawLine(padLeft, y, padRight, y, if (i == 0) solidGridPaint else dashedGridPaint)
            val yLabel = (yMin + frac * ySpan).roundToInt().toString()
            tickPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(yLabel, padLeft - 12f, y + 7f, tickPaint)

            val x = padLeft + frac * plotW
            canvas.drawLine(x, padTop, x, padBottom, if (i == 0) solidGridPaint else dashedGridPaint)
            val xLabel = (xMin + frac * xSpan).roundToInt().toString()
            tickPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(xLabel, x, padBottom + 26f, tickPaint)
        }

        canvas.drawText(axisMode.xLabel, padLeft + plotW / 2f, plotBox.bottom - 12f, axisLabelPaint)
        canvas.save()
        canvas.rotate(-90f, plotBox.left + 24f, padTop + plotH / 2f)
        canvas.drawText(axisMode.yLabel, plotBox.left + 24f, padTop + plotH / 2f + 8f, axisLabelPaint)
        canvas.restore()

        val dots = computeIndexedPlotDots(
            points = plottedPoints,
            axisMode = axisMode,
            padLeft = padLeft,
            padTop = padTop,
            plotW = plotW,
            plotH = plotH,
            xMin = xMin,
            xSpan = xSpan,
            yMin = yMin,
            ySpan = ySpan,
            collisionThresholdPx = 24f,
            spreadRadiusPx = 20f
        )
        val paletteColors = ChartExportPaletteColors(
            surfaceColor = surfaceColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor,
            mutedTextColor = mutedTextColor,
            primaryColor = primaryColor,
            successColor = successColor,
            warningColor = warningColor,
            dangerColor = dangerColor,
            softBlueColor = softBlueColor,
            darkInkColor = darkInkColor,
            whiteInkColor = whiteInkColor
        )

        drawChartPlotDots(
            canvas = canvas,
            dots = dots,
            plottedPoints = plottedPoints,
            axisMode = axisMode,
            selectedPointId = selectedPointId,
            padLeft = padLeft,
            padRight = padRight,
            padTop = padTop,
            padBottom = padBottom,
            colors = paletteColors
        )

        drawChartLegendAndKeySection(
            canvas = canvas,
            dots = dots,
            axisMode = axisMode,
            summary = summary,
            baseChartHeight = BASE_CHART_HEIGHT,
            imageWidth = IMAGE_WIDTH,
            maxKeyItems = MAX_KEY_ITEMS,
            keyHeaderHeight = KEY_HEADER_HEIGHT,
            keyRowHeight = KEY_ROW_HEIGHT,
            solidGridPaint = solidGridPaint,
            subtitlePaint = subtitlePaint,
            colors = paletteColors
        )
        return bitmap
    }

    fun exportChartPngToCache(
        context: Context,
        points: List<BrewAnalysisPoint>,
        axisMode: ScatterAxisMode,
        filter: BrewAnalysisFilter,
        summary: BrewAnalysisSummary,
        selectedPointId: String?,
        isDarkTheme: Boolean = true
    ): File {
        val bitmap = renderChartBitmap(
            points = points,
            axisMode = axisMode,
            filter = filter,
            summary = summary,
            selectedPointId = selectedPointId,
            isDarkTheme = isDarkTheme
        )
        val outFile = File(context.cacheDir, suggestFileName(axisMode, filter))
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            fos.flush()
        }
        return outFile
    }

    fun writeChartPngToUri(context: Context, uri: Uri, bitmap: Bitmap): Boolean {
        return try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.flush()
            } ?: return false
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun shareChartPng(context: Context, pngFile: File): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pngFile
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Brew Analysis Chart")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "Export Brew Analysis Chart")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            true
        } catch (_: Throwable) {
            false
        }
    }
}
