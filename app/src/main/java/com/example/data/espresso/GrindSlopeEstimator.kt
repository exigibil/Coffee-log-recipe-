package com.example.data.espresso

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.math.sign

internal object GrindSlopeEstimator {
    private const val MAX_WEIGHTED_MAD_RATIO = 0.65
    private const val SUBCLUSTER_GRIND_GAP = 1.5

    fun filterSessionShots(shots: List<LearnerShot>): List<LearnerShot> {
        val timeAndGrindValid = shots.filter { shot ->
            if (shot.excludedFromLearning) return@filter false
            val g = shot.grindSetting
            g != null && g.isFinite() &&
                shot.timeSec.isFinite() &&
                shot.timeSec >= GrindTimeLearner.MIN_TIME_SEC &&
                shot.timeSec <= GrindTimeLearner.MAX_TIME_SEC
        }
        if (timeAndGrindValid.size < 2) return timeAndGrindValid

        val doses = timeAndGrindValid.mapNotNull { shot ->
            shot.doseGrams?.takeIf { it.isFinite() && it > 0.0 }
        }
        if (doses.size < 2) return timeAndGrindValid

        val sortedDoses = doses.sorted()
        val medianDose = if (sortedDoses.size % 2 == 1) {
            sortedDoses[sortedDoses.size / 2]
        } else {
            val hi = sortedDoses.size / 2
            (sortedDoses[hi - 1] + sortedDoses[hi]) / 2.0
        }

        return timeAndGrindValid.filter { shot ->
            val d = shot.doseGrams?.takeIf { it.isFinite() && it > 0.0 }
            d == null || abs(d - medianDose) <= GrindTimeLearner.MAX_DOSE_DIFF_GRAMS + 1e-9
        }
    }

    fun detectGrindStep(grindValues: List<Double>): Double {
        val finite = grindValues.filter { it.isFinite() }.sorted()
        if (finite.size < 2) return 0.0

        val distinct = mutableListOf<Double>()
        for (v in finite) {
            if (distinct.isEmpty() || abs(v - distinct.last()) >= 1e-4) {
                distinct.add(v)
            }
        }
        if (distinct.size < 2) return 0.0

        var minDiff = Double.MAX_VALUE
        for (i in 1 until distinct.size) {
            val d = distinct[i] - distinct[i - 1]
            if (d >= 0.01 - 1e-6 && d < minDiff) {
                minDiff = d
            }
        }
        if (minDiff == Double.MAX_VALUE) return 0.0

        val allIntegers = distinct.all { abs(it - it.roundToLong().toDouble()) < 1e-4 }
        if (allIntegers && abs(minDiff - 1.0) < 1e-4) {
            return 1.0
        }
        if (minDiff <= 0.25 + 1e-4) {
            return BigDecimal.valueOf(minDiff).setScale(3, RoundingMode.HALF_UP).toDouble()
        }
        val allQuarterMultiples = distinct.all { isMultipleOf(it, 0.25) }
        val hasQuarterFraction = distinct.any { !isMultipleOf(it, 0.5) }
        if (minDiff <= 1.0 + 1e-4 && allQuarterMultiples && hasQuarterFraction) {
            return 0.25
        }
        return 0.0
    }

    private fun isMultipleOf(value: Double, unit: Double): Boolean {
        val ratio = value / unit
        return abs(ratio - ratio.roundToLong().toDouble()) < 1e-4
    }

    fun computeSessionSlope(
        rawShots: List<LearnerShot>,
        defaultGrinder: String = "",
        targetCoffeeKey: String? = null,
        targetGrinder: String? = null
    ): SessionSlopeEstimate? {
        val nonExcluded = rawShots.filter { !it.excludedFromLearning }
        if (nonExcluded.size < 2) return null

        val effectiveTargetGrinder = targetGrinder?.trim()?.takeIf { it.isNotBlank() }
            ?: nonExcluded.lastOrNull()?.grinder?.trim()?.takeIf { it.isNotBlank() }
            ?: defaultGrinder.trim()
        val resolvedGrinderKey = GrindTimeLearner.resolveGrinderKey(effectiveTargetGrinder, defaultGrinder)

        val grinderShots = nonExcluded.filter { shot ->
            GrindTimeLearner.resolveGrinderKey(shot.grinder, defaultGrinder) == resolvedGrinderKey
        }
        if (grinderShots.size < 2) return null

        val coffeeFilteredShots = if (!targetCoffeeKey.isNullOrBlank()) {
            val targetKey = GrindTimeLearner.normalizeKey(targetCoffeeKey)
            val matchingCoffee = grinderShots.filter {
                GrindTimeLearner.normalizeKey(it.coffeeKey).ifBlank { GrindTimeLearner.normalizeKey(it.coffeeOrigin) } == targetKey
            }
            if (countDistinctValidGrinds(matchingCoffee) >= 2) matchingCoffee else grinderShots
        } else {
            grinderShots
        }

        return computeEqualWeightGrinderSlope(coffeeFilteredShots)
    }

    fun learnFromHistory(
        existingProfile: LearnedGrinderProfile?,
        historyShots: List<LearnerShot>,
        defaultGrinder: String = "",
        targetCoffeeKey: String? = null,
        targetGrinder: String? = null,
        nowMs: Long = System.currentTimeMillis()
    ): LearnedGrinderProfile? {
        val rawGrinderName = targetGrinder?.trim()?.takeIf { it.isNotBlank() }
            ?: historyShots.lastOrNull()?.grinder?.trim()?.takeIf { it.isNotBlank() }
            ?: existingProfile?.grinderName?.trim()?.takeIf { it.isNotBlank() }
            ?: defaultGrinder.trim()
        val resolvedName = GrindTimeLearner.resolveGrinderName(rawGrinderName, defaultGrinder)
        val resolvedKey = GrindTimeLearner.normalizeKey(resolvedName)

        val grinderShots = historyShots.filter { shot ->
            !shot.excludedFromLearning && GrindTimeLearner.resolveGrinderKey(shot.grinder, defaultGrinder) == resolvedKey
        }
        val estimate = computeEqualWeightGrinderSlope(grinderShots) ?: return null

        val coffeeForSession = targetCoffeeKey?.let { GrindTimeLearner.normalizeKey(it) }
            ?: GrindTimeLearner.normalizeKey(grinderShots.lastOrNull()?.coffeeKey.orEmpty())
        val currentSessionKey = "$coffeeForSession|$resolvedKey"
        val historyStep = detectGrindStep(grinderShots.mapNotNull { it.grindSetting })
        val step = if (historyStep > 0.0) historyStep else estimate.observedGrindStep
        val minGrind = existingProfile?.minGrind ?: 0.0

        val latestTimestamp = grinderShots
            .filter { GrindTimeLearner.buildSessionKey(it.coffeeKey, it.grinder, defaultGrinder) == currentSessionKey }
            .maxOfOrNull { it.timestamp } ?: nowMs

        return LearnedGrinderProfile(
            grinderKey = resolvedKey,
            grinderName = resolvedName,
            secondsPerGrindUnit = estimate.slopeSecondsPerUnit,
            sampleCount = estimate.sampleCount,
            lastUpdated = nowMs,
            grindStep = step,
            minGrind = minGrind,
            baseSecondsPerGrindUnit = null,
            baseSampleCount = 0,
            activeSessionKey = currentSessionKey,
            activeSessionLastTimestamp = latestTimestamp
        )
    }

    private fun countDistinctValidGrinds(shots: List<LearnerShot>): Int {
        val valid = filterSessionShots(shots)
        return countDistinctGrinds(valid.mapNotNull { it.grindSetting })
    }

    private fun countDistinctGrinds(grinds: List<Double>): Int {
        val sorted = grinds.filter { it.isFinite() }.sorted()
        var count = 0
        var prev: Double? = null
        for (g in sorted) {
            if (prev == null || abs(g - prev) >= GrindTimeLearner.MIN_PAIR_GRIND_DIFF - 1e-9) {
                count++
                prev = g
            }
        }
        return count
    }

    private fun canonicalSortShots(shots: List<LearnerShot>): List<LearnerShot> {
        return shots.sortedWith(
            compareBy<LearnerShot>(
                { it.grindSetting ?: Double.MAX_VALUE },
                { it.timeSec },
                { it.doseGrams ?: Double.MAX_VALUE },
                { it.yieldGrams ?: Double.MAX_VALUE }
            )
        )
    }

    private fun buildEqualWeightPairs(shots: List<LearnerShot>): List<Pair<LearnerShot, LearnerShot>> {
        val sorted = canonicalSortShots(shots)
        val pairs = mutableListOf<Pair<LearnerShot, LearnerShot>>()
        for (i in sorted.indices) {
            for (j in i + 1 until sorted.size) {
                val si = sorted[i]
                val sj = sorted[j]
                val gi = si.grindSetting ?: continue
                val gj = sj.grindSetting ?: continue
                if (abs(gj - gi) < GrindTimeLearner.MIN_PAIR_GRIND_DIFF - 1e-9) continue

                val di = si.doseGrams?.takeIf { it.isFinite() && it > 0.0 }
                val dj = sj.doseGrams?.takeIf { it.isFinite() && it > 0.0 }
                if (di != null && dj != null && abs(dj - di) > GrindTimeLearner.MAX_DOSE_DIFF_GRAMS + 1e-9) continue

                pairs.add(si to sj)
            }
        }
        return pairs
    }

    private fun evaluatePairList(
        pairs: List<Pair<LearnerShot, LearnerShot>>,
        contributingShots: Set<LearnerShot>,
        observedStep: Double
    ): SessionSlopeEstimate? {
        if (pairs.isEmpty()) return null
        val slopes = pairs.mapNotNull { (si, sj) ->
            val gi = si.grindSetting ?: return@mapNotNull null
            val gj = sj.grindSetting ?: return@mapNotNull null
            val dg = gj - gi
            if (abs(dg) < GrindTimeLearner.MIN_PAIR_GRIND_DIFF - 1e-9) return@mapNotNull null
            val slope = (sj.timeSec - si.timeSec) / dg
            slope.takeIf { it.isFinite() }
        }
        if (slopes.isEmpty()) return null

        val distinctGrinds = countDistinctGrinds(contributingShots.mapNotNull { it.grindSetting })
        if (contributingShots.size < 2 || distinctGrinds < 2) return null

        val medianSlope = median(slopes) ?: return null
        if (abs(medianSlope) < GrindTimeLearner.MIN_ABS_SLOPE || abs(medianSlope) > GrindTimeLearner.MAX_ABS_SLOPE) return null

        val medianSign = sign(medianSlope)
        val sameSignCount = slopes.count { sign(it) == medianSign && abs(it) > 1e-6 }
        val sameSignRatio = sameSignCount.toDouble() / slopes.size.toDouble()

        val mad = median(slopes.map { abs(it - medianSlope) }) ?: return null
        val madRatio = mad / abs(medianSlope)

        val isConsistent = if (slopes.size <= 3) {
            sameSignRatio >= 0.999 && madRatio <= MAX_WEIGHTED_MAD_RATIO
        } else {
            sameSignRatio >= 0.55 && madRatio <= MAX_WEIGHTED_MAD_RATIO
        }
        if (!isConsistent) return null

        return SessionSlopeEstimate(
            slopeSecondsPerUnit = medianSlope,
            sampleCount = contributingShots.size,
            observedGrindStep = observedStep,
            isConsistent = true,
            confidence = GrindTimeLearner.confidenceForCount(contributingShots.size, distinctGrinds),
            distinctGrindCount = distinctGrinds
        )
    }

    private fun splitByGrindClusters(validShots: List<LearnerShot>): List<List<LearnerShot>> {
        val sorted = canonicalSortShots(validShots)
        if (sorted.size < 2) return listOf(sorted)
        val clusters = mutableListOf<MutableList<LearnerShot>>()
        for (shot in sorted) {
            val g = shot.grindSetting ?: continue
            val lastCluster = clusters.lastOrNull()
            val lastG = lastCluster?.lastOrNull()?.grindSetting
            if (lastCluster == null || lastG == null || abs(g - lastG) < SUBCLUSTER_GRIND_GAP - 1e-9) {
                if (lastCluster == null) {
                    clusters.add(mutableListOf(shot))
                } else {
                    lastCluster.add(shot)
                }
            } else {
                clusters.add(mutableListOf(shot))
            }
        }
        return clusters
    }

    private fun computeEqualWeightGrinderSlope(grinderShots: List<LearnerShot>): SessionSlopeEstimate? {
        val nonExcluded = grinderShots.filter { !it.excludedFromLearning }
        if (nonExcluded.size < 2) return null

        val groupedByCoffee = nonExcluded.groupBy { shot ->
            GrindTimeLearner.normalizeKey(shot.coffeeKey).ifBlank { GrindTimeLearner.normalizeKey(shot.coffeeOrigin) }
        }

        val allValidShotsForStep = mutableListOf<Double>()
        val allPairs = mutableListOf<Pair<LearnerShot, LearnerShot>>()
        val contributingShots = linkedSetOf<LearnerShot>()

        for ((_, rawGroup) in groupedByCoffee) {
            val validGroup = filterSessionShots(rawGroup)
            validGroup.mapNotNullTo(allValidShotsForStep) { it.grindSetting }
            if (validGroup.size < 2) continue

            val directPairs = buildEqualWeightPairs(validGroup)
            val directContributing = directPairs.flatMap { listOf(it.first, it.second) }.toSet()
            val groupStep = detectGrindStep(validGroup.mapNotNull { it.grindSetting })
            val directEstimate = evaluatePairList(directPairs, directContributing, groupStep)

            if (directEstimate != null) {
                allPairs.addAll(directPairs)
                contributingShots.addAll(directContributing)
            } else {
                val clusters = splitByGrindClusters(validGroup)
                if (clusters.size > 1) {
                    for (cluster in clusters) {
                        if (cluster.size < 2) continue
                        val cPairs = buildEqualWeightPairs(cluster)
                        val cShots = cPairs.flatMap { listOf(it.first, it.second) }.toSet()
                        if (evaluatePairList(cPairs, cShots, groupStep) != null) {
                            allPairs.addAll(cPairs)
                            contributingShots.addAll(cShots)
                        }
                    }
                }
            }
        }

        if (allPairs.isEmpty()) return null
        val observedStep = detectGrindStep(allValidShotsForStep)
        return evaluatePairList(allPairs, contributingShots, observedStep)
    }

    private fun median(items: List<Double>): Double? {
        if (items.isEmpty()) return null
        val sorted = items.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) {
            sorted[mid]
        } else {
            (sorted[mid - 1] + sorted[mid]) / 2.0
        }
    }
}
