package com.example.ui.analysis

import com.example.data.local.entity.isBrewRecipe
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.util.WaterPpmHelper
import com.example.util.WaterPpmStatus
import kotlin.math.abs
import kotlin.math.sqrt

enum class BrewAnalysisFilter(val label: String) {
    ALL("All"),
    ESPRESSO("Espresso"),
    BREW("Filter / Brew")
}

enum class ScatterAxisMode(
    val shortLabel: String,
    val title: String,
    val xLabel: String,
    val yLabel: String,
    val colorLabel: String
) {
    TIME_VS_YIELD(
        shortLabel = "Time × Yield",
        title = "Brew Time vs Yield (Color = Water TDS)",
        xLabel = "Brew Time (s)",
        yLabel = "Yield (ml / g)",
        colorLabel = "Water TDS (ppm)"
    ),
    TDS_VS_YIELD(
        shortLabel = "TDS × Yield",
        title = "Water TDS vs Yield (Color = Brew Time)",
        xLabel = "Water TDS (ppm)",
        yLabel = "Yield (ml / g)",
        colorLabel = "Brew Time (s)"
    ),
    TIME_VS_TDS(
        shortLabel = "Time × TDS",
        title = "Brew Time vs Water TDS (Color = Yield)",
        xLabel = "Brew Time (s)",
        yLabel = "Water TDS (ppm)",
        colorLabel = "Yield (ml / g)"
    )
}

data class BrewAnalysisPoint(
    val coffeeId: String,
    val recipeId: String,
    val roaster: String,
    val coffeeName: String,
    val recipeType: String,
    val brewMethod: String,
    val isBrew: Boolean,
    val doseGrams: Double?,
    val brewTimeSec: Double,
    val yieldMl: Double,
    val isYieldFromTargetWater: Boolean,
    val waterPpm: Double?,
    val tdsStatus: WaterPpmStatus?,
    val ratioText: String,
    val grindSetting: String,
    val waterTemp: String,
    val notes: String
)

data class BrewAnalysisSummary(
    val totalRecipes: Int,
    val plottedCount: Int,
    val tdsRecordedCount: Int,
    val avgTimeSec: Double?,
    val avgYieldMl: Double?,
    val avgWaterPpm: Double?,
    val timeYieldCorrelation: Double?,
    val tdsTimeCorrelation: Double?,
    val tdsYieldCorrelation: Double?,
    val insightText: String
)

object BrewAnalysisCalculator {

    private val MM_SS_REGEX = Regex("""^\s*(\d{1,2})\s*:\s*(\d{1,2}(?:\.\d+)?)\s*$""")
    private val MIN_SEC_REGEX = Regex("""(?i)^\s*(\d{1,2})\s*m(?:in)?\s*(?:(\d{1,2}(?:\.\d+)?)\s*s?)?\s*$""")
    private val NUMBER_REGEX = Regex("""(\d+(?:\.\d+)?)""")

    fun parseBrewTimeSeconds(raw: String): Double? {
        val cleaned = raw.trim().replace(',', '.')
        if (cleaned.isBlank()) return null

        MM_SS_REGEX.matchEntire(cleaned)?.let { m ->
            val mins = m.groupValues[1].toDoubleOrNull() ?: return null
            val secs = m.groupValues[2].toDoubleOrNull() ?: return null
            val total = mins * 60.0 + secs
            return total.takeIf { it in 1.0..1800.0 }
        }

        MIN_SEC_REGEX.matchEntire(cleaned)?.let { m ->
            val mins = m.groupValues[1].toDoubleOrNull() ?: return null
            val secs = m.groupValues[2].takeIf { it.isNotBlank() }?.toDoubleOrNull() ?: 0.0
            val total = mins * 60.0 + secs
            return total.takeIf { it in 1.0..1800.0 }
        }

        val num = NUMBER_REGEX.find(cleaned)?.groupValues?.get(1)?.toDoubleOrNull() ?: return null
        return num.takeIf { it in 1.0..1800.0 }
    }

    fun parsePositiveNumeric(raw: String): Double? {
        val cleaned = raw.trim().replace(',', '.')
        if (cleaned.isBlank()) return null
        val num = NUMBER_REGEX.find(cleaned)?.groupValues?.get(1)?.toDoubleOrNull() ?: return null
        return num.takeIf { it > 0.0 }
    }

    fun parseWaterTdsPpm(raw: String): Double? {
        val cleaned = raw.trim().replace(',', '.')
        if (cleaned.isBlank()) return null
        val num = NUMBER_REGEX.find(cleaned)?.groupValues?.get(1)?.toDoubleOrNull() ?: return null
        return num.takeIf { it in 0.0..1000.0 }
    }

    fun extractPoints(
        coffees: List<CoffeeWithRecipes>,
        filter: BrewAnalysisFilter
    ): Pair<List<BrewAnalysisPoint>, Int> {
        val points = mutableListOf<BrewAnalysisPoint>()
        var totalMatchingRecipes = 0

        for (cwr in coffees) {
            for (recipe in cwr.recipes) {
                val isBrew = recipe.isBrewRecipe()
                val matchesFilter = when (filter) {
                    BrewAnalysisFilter.ALL -> true
                    BrewAnalysisFilter.ESPRESSO -> !isBrew
                    BrewAnalysisFilter.BREW -> isBrew
                }
                if (!matchesFilter) continue
                totalMatchingRecipes++

                val timeSec = parseBrewTimeSeconds(recipe.time) ?: continue
                val directYield = parsePositiveNumeric(recipe.yieldMl)
                val targetYield = if (directYield == null && isBrew) {
                    parsePositiveNumeric(recipe.targetWaterMl)
                } else {
                    null
                }
                val yieldVal = directYield ?: targetYield ?: continue
                val doseVal = parsePositiveNumeric(recipe.dose)
                val tdsVal = parseWaterTdsPpm(recipe.waterPpm)
                val tdsStatus = tdsVal?.let {
                    WaterPpmHelper.evaluateHint(it.toString(), isEspresso = !isBrew)?.status
                }

                val ratioStr = if (doseVal != null && doseVal > 0.0) {
                    String.format(java.util.Locale.US, "1:%.2f", yieldVal / doseVal)
                } else {
                    ""
                }

                points.add(
                    BrewAnalysisPoint(
                        coffeeId = cwr.coffee.id,
                        recipeId = recipe.id,
                        roaster = cwr.coffee.roaster,
                        coffeeName = cwr.coffee.name,
                        recipeType = recipe.recipeType,
                        brewMethod = recipe.brewMethod.ifBlank { if (isBrew) "Filter" else "Espresso" },
                        isBrew = isBrew,
                        doseGrams = doseVal,
                        brewTimeSec = timeSec,
                        yieldMl = yieldVal,
                        isYieldFromTargetWater = directYield == null && targetYield != null,
                        waterPpm = tdsVal,
                        tdsStatus = tdsStatus,
                        ratioText = ratioStr,
                        grindSetting = recipe.grindSetting,
                        waterTemp = recipe.waterTemp,
                        notes = recipe.notes
                    )
                )
            }
        }
        return points to totalMatchingRecipes
    }

    fun buildSummary(
        points: List<BrewAnalysisPoint>,
        totalMatchingRecipes: Int
    ): BrewAnalysisSummary {
        val tdsPoints = points.filter { it.waterPpm != null }
        val avgTime = if (points.isNotEmpty()) points.map { it.brewTimeSec }.average() else null
        val avgYield = if (points.isNotEmpty()) points.map { it.yieldMl }.average() else null
        val avgPpm = if (tdsPoints.isNotEmpty()) tdsPoints.mapNotNull { it.waterPpm }.average() else null

        val rTimeYield = pearsonCorrelation(
            points.map { it.brewTimeSec },
            points.map { it.yieldMl }
        )
        val rTdsTime = pearsonCorrelation(
            tdsPoints.mapNotNull { it.waterPpm },
            tdsPoints.map { it.brewTimeSec }
        )
        val rTdsYield = pearsonCorrelation(
            tdsPoints.mapNotNull { it.waterPpm },
            tdsPoints.map { it.yieldMl }
        )

        val insight = buildString {
            if (points.isEmpty()) {
                append("Log recipes with Brew Time and Yield (plus optional Water TDS ppm) to visualize extraction trends.")
            } else {
                append("Showing ${points.size} plotted recipe(s)")
                if (tdsPoints.isNotEmpty()) {
                    append(" (${tdsPoints.size} with Water TDS ppm).")
                } else {
                    append(". Add Water TDS ppm to recipes to unlock TDS correlation.")
                }
                rTimeYield?.let { r ->
                    when {
                        r >= 0.45 -> append(" Longer brew times tend to align with higher yields (r=${formatR(r)}).")
                        r <= -0.45 -> append(" Faster shots/brews correspond to higher yields in your logs (r=${formatR(r)}).")
                        else -> append(" Brew time and yield vary independently across recipes (r=${formatR(r)}).")
                    }
                }
                rTdsTime?.let { r ->
                    if (abs(r) >= 0.45) {
                        append(" Water TDS shows a ${if (r > 0) "positive" else "negative"} correlation with brew time (r=${formatR(r)}).")
                    }
                }
            }
        }

        return BrewAnalysisSummary(
            totalRecipes = totalMatchingRecipes,
            plottedCount = points.size,
            tdsRecordedCount = tdsPoints.size,
            avgTimeSec = avgTime,
            avgYieldMl = avgYield,
            avgWaterPpm = avgPpm,
            timeYieldCorrelation = rTimeYield,
            tdsTimeCorrelation = rTdsTime,
            tdsYieldCorrelation = rTdsYield,
            insightText = insight
        )
    }

    fun pearsonCorrelation(xs: List<Double>, ys: List<Double>): Double? {
        if (xs.size != ys.size || xs.size < 3) return null
        val meanX = xs.average()
        val meanY = ys.average()
        var num = 0.0
        var sumSqX = 0.0
        var sumSqY = 0.0
        for (i in xs.indices) {
            val dx = xs[i] - meanX
            val dy = ys[i] - meanY
            num += dx * dy
            sumSqX += dx * dx
            sumSqY += dy * dy
        }
        val denom = sqrt(sumSqX * sumSqY)
        if (denom <= 1e-9) return null
        return (num / denom).coerceIn(-1.0, 1.0)
    }

    private fun formatR(r: Double): String = String.format(java.util.Locale.US, "%.2f", r)
}
