package com.example.data.ai

import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.isBrewRecipe
import com.example.data.local.relation.CoffeeWithRecipes
import java.util.Locale
import kotlin.math.abs

data class GrinderCrossPair(
    val coffeeId: String,
    val coffeeLabel: String,
    val grinderName: String,
    val espressoGrind: Double,
    val brewGrind: Double,
    val delta: Double
)

data class SingleRecipeGrindSuggestion(
    val coffeeId: String,
    val coffeeLabel: String,
    val origin: String,
    val variety: String,
    val process: String,
    val roastLevel: String,
    val grinderName: String,
    val existingType: String,
    val existingGrind: Double,
    val missingType: String,
    val suggestedGrind: Double?,
    val grinderOppositeRange: String?,
    val basisNote: String
)

data class GrinderCalibrationStats(
    val grinderName: String,
    val espressoCount: Int,
    val espressoRange: String?,
    val espressoAvg: Double?,
    val brewCount: Int,
    val brewRange: String?,
    val brewAvg: Double?,
    val sameCoffeePairCount: Int,
    val avgPairDelta: Double?
)

data class GrindCrossReferenceReport(
    val grinderStats: List<GrinderCalibrationStats>,
    val sameCoffeePairs: List<GrinderCrossPair>,
    val singleRecipeSuggestions: List<SingleRecipeGrindSuggestion>
) {
    fun formatCompactSummary(maxSuggestions: Int = 8): String {
        if (grinderStats.isEmpty()) {
            return "No recipes with both grinder name and numeric grind setting logged yet."
        }
        return buildString {
            appendLine("GRINDER ESPRESSO <-> BREW CALIBRATION:")
            grinderStats.forEach { st ->
                val espPart = if (st.espressoCount > 0) {
                    "Espresso ${st.espressoRange} (avg ${formatGrind(st.espressoAvg)}, n=${st.espressoCount})"
                } else {
                    "Espresso none"
                }
                val brewPart = if (st.brewCount > 0) {
                    "Brew ${st.brewRange} (avg ${formatGrind(st.brewAvg)}, n=${st.brewCount})"
                } else {
                    "Brew none"
                }
                val deltaPart = st.avgPairDelta?.let { d ->
                    val sign = if (d >= 0) "+" else ""
                    " | Same-bean offset: $sign${formatGrind(d)} (${st.sameCoffeePairCount} pair(s))"
                } ?: ""
                appendLine("• ${st.grinderName}: $espPart | $brewPart$deltaPart")
            }

            if (sameCoffeePairs.isNotEmpty()) {
                appendLine("PAIRED SAME-BEAN / SAME-GRINDER RECIPES:")
                sameCoffeePairs.take(6).forEach { pair ->
                    val sign = if (pair.delta >= 0) "+" else ""
                    appendLine(
                        "• ${pair.coffeeLabel} [${pair.grinderName}]: Espresso ${formatGrind(pair.espressoGrind)} <-> Brew ${formatGrind(pair.brewGrind)} (diff $sign${formatGrind(pair.delta)})"
                    )
                }
            }

            if (singleRecipeSuggestions.isNotEmpty()) {
                appendLine("SINGLE-RECIPE COFFEE SUGGESTIONS (SAME GRINDER):")
                singleRecipeSuggestions.take(maxSuggestions).forEach { s ->
                    val meta = listOf(s.origin, s.variety, s.process, s.roastLevel)
                        .filter { it.isNotBlank() }
                        .joinToString(", ")
                        .let { if (it.isNotBlank()) " ($it)" else "" }
                    val suggestionText = if (s.suggestedGrind != null) {
                        val rangeTxt = s.grinderOppositeRange?.let { " [observed $it]" } ?: ""
                        "Suggest ${s.missingType} ~${formatGrind(s.suggestedGrind)}$rangeTxt (${s.basisNote})"
                    } else {
                        s.basisNote
                    }
                    appendLine(
                        "• ${s.coffeeLabel}$meta on ${s.grinderName}: has ${s.existingType} ${formatGrind(s.existingGrind)} -> $suggestionText"
                    )
                }
            }
        }.trim()
    }

    companion object {
        fun formatGrind(value: Double?): String {
            if (value == null) return "-"
            val rounded = kotlin.math.round(value * 100.0) / 100.0
            return if (abs(rounded - rounded.toLong()) < 0.005) {
                rounded.toLong().toString()
            } else {
                val oneDec = kotlin.math.round(rounded * 10.0) / 10.0
                if (abs(rounded - oneDec) < 0.005) {
                    String.format(Locale.US, "%.1f", oneDec)
                } else {
                    String.format(Locale.US, "%.2f", rounded)
                }
            }
        }
    }
}

object GrindCrossReferenceAnalyzer {

    private val NUMBER_REGEX = Regex("""-?\d+(?:[.,]\d+)?""")

    private data class GrindDataPoint(
        val coffeeId: String,
        val coffeeLabel: String,
        val origin: String,
        val variety: String,
        val process: String,
        val roastLevel: String,
        val grinderKey: String,
        val grinderDisplay: String,
        val isBrew: Boolean,
        val grindValue: Double,
        val recipe: RecipeEntity
    )

    fun normalizeGrinderName(raw: String): String {
        return raw.trim()
            .lowercase(Locale.US)
            .replace(Regex("""\s+"""), " ")
    }

    fun parseGrindNumber(raw: String): Double? {
        val match = NUMBER_REGEX.find(raw.trim()) ?: return null
        return match.value.replace(',', '.').toDoubleOrNull()
    }

    fun analyze(allCoffees: List<CoffeeWithRecipes>): GrindCrossReferenceReport {
        val points = mutableListOf<GrindDataPoint>()

        allCoffees.forEach { cwr ->
            val c = cwr.coffee
            val label = listOf(c.roaster, c.name).filter { it.isNotBlank() }.joinToString(" — ")
                .ifBlank { c.name.ifBlank { "Unnamed Coffee" } }
            val origin = c.displayOrigin.ifBlank { c.origin }
            cwr.recipes.forEach { r ->
                val gKey = normalizeGrinderName(r.grinder)
                val gNum = parseGrindNumber(r.grindSetting)
                if (gKey.isNotBlank() && gNum != null) {
                    points += GrindDataPoint(
                        coffeeId = c.id,
                        coffeeLabel = label,
                        origin = origin,
                        variety = c.variety.trim(),
                        process = c.process.trim(),
                        roastLevel = c.roastLevel.trim(),
                        grinderKey = gKey,
                        grinderDisplay = r.grinder.trim(),
                        isBrew = r.isBrewRecipe(),
                        grindValue = gNum,
                        recipe = r
                    )
                }
            }
        }

        if (points.isEmpty()) {
            return GrindCrossReferenceReport(emptyList(), emptyList(), emptyList())
        }

        val byGrinder = points.groupBy { it.grinderKey }
        val statsList = mutableListOf<GrinderCalibrationStats>()
        val pairsList = mutableListOf<GrinderCrossPair>()
        val suggestionsList = mutableListOf<SingleRecipeGrindSuggestion>()

        val coffeeMap = allCoffees.associateBy { it.coffee.id }

        byGrinder.forEach { (_, gPoints) ->
            val grinderDisplay = gPoints
                .groupingBy { it.grinderDisplay }
                .eachCount()
                .maxByOrNull { it.value }
                ?.key
                ?: gPoints.first().grinderDisplay

            val espPoints = gPoints.filter { !it.isBrew }
            val brewPoints = gPoints.filter { it.isBrew }

            val espRange = formatRange(espPoints.map { it.grindValue })
            val espAvg = espPoints.takeIf { it.isNotEmpty() }?.map { it.grindValue }?.average()
            val brewRange = formatRange(brewPoints.map { it.grindValue })
            val brewAvg = brewPoints.takeIf { it.isNotEmpty() }?.map { it.grindValue }?.average()

            // Find coffees that have BOTH Espresso and Brew logged on THIS SAME grinder
            val grinderPairs = mutableListOf<GrinderCrossPair>()
            gPoints.groupBy { it.coffeeId }.forEach { (coffeeId, cPoints) ->
                val cEsp = cPoints.filter { !it.isBrew }
                val cBrew = cPoints.filter { it.isBrew }
                if (cEsp.isNotEmpty() && cBrew.isNotEmpty()) {
                    val eAvg = cEsp.map { it.grindValue }.average()
                    val bAvg = cBrew.map { it.grindValue }.average()
                    grinderPairs += GrinderCrossPair(
                        coffeeId = coffeeId,
                        coffeeLabel = cPoints.first().coffeeLabel,
                        grinderName = grinderDisplay,
                        espressoGrind = eAvg,
                        brewGrind = bAvg,
                        delta = bAvg - eAvg
                    )
                }
            }
            pairsList += grinderPairs

            val avgDelta = grinderPairs.takeIf { it.isNotEmpty() }?.map { it.delta }?.average()
            statsList += GrinderCalibrationStats(
                grinderName = grinderDisplay,
                espressoCount = espPoints.size,
                espressoRange = espRange,
                espressoAvg = espAvg,
                brewCount = brewPoints.size,
                brewRange = brewRange,
                brewAvg = brewAvg,
                sameCoffeePairCount = grinderPairs.size,
                avgPairDelta = avgDelta
            )

            // Identify single-recipe (or single-type) coffees using this grinder and compute opposite-type suggestion
            gPoints.groupBy { it.coffeeId }.forEach { (coffeeId, cPoints) ->
                val fullCoffee = coffeeMap[coffeeId] ?: return@forEach
                val hasAnyEspressoInCoffee = fullCoffee.recipes.any { !it.isBrewRecipe() }
                val hasAnyBrewInCoffee = fullCoffee.recipes.any { it.isBrewRecipe() }
                val hasSingleTypeOverall = hasAnyEspressoInCoffee xor hasAnyBrewInCoffee
                if (!hasSingleTypeOverall) return@forEach

                val firstPt = cPoints.first()
                if (hasAnyEspressoInCoffee && !hasAnyBrewInCoffee) {
                    val espVal = cPoints.filter { !it.isBrew }.map { it.grindValue }.average()
                    val (suggested, basis) = suggestOppositeGrind(
                        sourceGrind = espVal,
                        sourceRoast = firstPt.roastLevel,
                        sourceOrigin = firstPt.origin,
                        sourceVariety = firstPt.variety,
                        targetPoints = brewPoints,
                        avgPairDelta = avgDelta,
                        isMissingBrew = true,
                        grinderDisplay = grinderDisplay
                    )
                    suggestionsList += SingleRecipeGrindSuggestion(
                        coffeeId = coffeeId,
                        coffeeLabel = firstPt.coffeeLabel,
                        origin = firstPt.origin,
                        variety = firstPt.variety,
                        process = firstPt.process,
                        roastLevel = firstPt.roastLevel,
                        grinderName = grinderDisplay,
                        existingType = "Espresso",
                        existingGrind = espVal,
                        missingType = "Brew",
                        suggestedGrind = suggested,
                        grinderOppositeRange = brewRange,
                        basisNote = basis
                    )
                } else if (hasAnyBrewInCoffee && !hasAnyEspressoInCoffee) {
                    val brewVal = cPoints.filter { it.isBrew }.map { it.grindValue }.average()
                    val (suggested, basis) = suggestOppositeGrind(
                        sourceGrind = brewVal,
                        sourceRoast = firstPt.roastLevel,
                        sourceOrigin = firstPt.origin,
                        sourceVariety = firstPt.variety,
                        targetPoints = espPoints,
                        avgPairDelta = avgDelta,
                        isMissingBrew = false,
                        grinderDisplay = grinderDisplay
                    )
                    suggestionsList += SingleRecipeGrindSuggestion(
                        coffeeId = coffeeId,
                        coffeeLabel = firstPt.coffeeLabel,
                        origin = firstPt.origin,
                        variety = firstPt.variety,
                        process = firstPt.process,
                        roastLevel = firstPt.roastLevel,
                        grinderName = grinderDisplay,
                        existingType = "Brew",
                        existingGrind = brewVal,
                        missingType = "Espresso",
                        suggestedGrind = suggested,
                        grinderOppositeRange = espRange,
                        basisNote = basis
                    )
                }
            }
        }

        return GrindCrossReferenceReport(
            grinderStats = statsList.sortedByDescending { it.espressoCount + it.brewCount },
            sameCoffeePairs = pairsList,
            singleRecipeSuggestions = suggestionsList
        )
    }

    private fun suggestOppositeGrind(
        sourceGrind: Double,
        sourceRoast: String,
        sourceOrigin: String,
        sourceVariety: String,
        targetPoints: List<GrindDataPoint>,
        avgPairDelta: Double?,
        isMissingBrew: Boolean,
        grinderDisplay: String
    ): Pair<Double?, String> {
        val targetName = if (isMissingBrew) "Brew" else "Espresso"
        if (targetPoints.isEmpty()) {
            return null to "No $targetName recipes logged on $grinderDisplay yet to calibrate from"
        }

        // 1. Best accuracy: same-coffee Espresso <-> Brew pair delta on the same grinder
        if (avgPairDelta != null) {
            val rawSuggested = if (isMissingBrew) sourceGrind + avgPairDelta else sourceGrind - avgPairDelta
            val minTarget = targetPoints.minOf { it.grindValue }
            val maxTarget = targetPoints.maxOf { it.grindValue }
            val clamped = if (minTarget >= 0.0 && rawSuggested <= 0.0) {
                targetPoints.map { it.grindValue }.average()
            } else {
                rawSuggested
            }
            val sign = if (avgPairDelta >= 0) "+" else ""
            val basis = "from same-bean $grinderDisplay pair offset ($sign${GrindCrossReferenceReport.formatGrind(avgPairDelta)})"
            // Keep value sensible near observed range if extreme negative offset occurred
            val finalVal = if (clamped < minTarget * 0.5 && minTarget > 0) targetPoints.map { it.grindValue }.average() else clamped
            return finalVal to basis
        }

        // 2. Match target-type recipes on the same grinder sharing origin, variety, or roast level
        val similarPoints = targetPoints.filter { pt ->
            (sourceOrigin.isNotBlank() && pt.origin.equals(sourceOrigin, ignoreCase = true)) ||
                (sourceVariety.isNotBlank() && pt.variety.equals(sourceVariety, ignoreCase = true)) ||
                (sourceRoast.isNotBlank() && pt.roastLevel.equals(sourceRoast, ignoreCase = true))
        }
        if (similarPoints.isNotEmpty()) {
            val avg = similarPoints.map { it.grindValue }.average()
            return avg to "from ${similarPoints.size} similar-bean $targetName recipe(s) on $grinderDisplay"
        }

        // 3. Fallback to overall target-type baseline on the same grinder
        val avg = targetPoints.map { it.grindValue }.average()
        return avg to "from ${targetPoints.size} $targetName recipe(s) on $grinderDisplay"
    }

    private fun formatRange(values: List<Double>): String? {
        if (values.isEmpty()) return null
        val min = values.minOrNull() ?: return null
        val max = values.maxOrNull() ?: return null
        return if (abs(min - max) < 0.01) {
            GrindCrossReferenceReport.formatGrind(min)
        } else {
            "${GrindCrossReferenceReport.formatGrind(min)}–${GrindCrossReferenceReport.formatGrind(max)}"
        }
    }
}
