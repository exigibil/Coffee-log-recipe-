package com.example.data.espresso

import com.example.data.local.entity.UserGrinderEntity
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.math.sign

internal object GrindSlopeEstimator {
    private const val MAX_WEIGHTED_MAD_RATIO = 0.65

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
        targetGrinder: String? = null,
        grindStep: Double = 0.0,
        targetShot: LearnerShot? = null,
        directionOverride: String = UserGrinderEntity.DIRECTION_AUTO
    ): SessionSlopeEstimate? {
        val nonExcluded = rawShots.filter { !it.excludedFromLearning }
        if (nonExcluded.size < 2) return null

        val minPairDiff = GrindPairSelector.resolveMinPairDiff(grindStep)
        val effectiveTargetGrinder = targetGrinder?.trim()?.takeIf { it.isNotBlank() }
            ?: targetShot?.grinder?.trim()?.takeIf { it.isNotBlank() }
            ?: nonExcluded.lastOrNull()?.grinder?.trim()?.takeIf { it.isNotBlank() }
            ?: defaultGrinder.trim()
        val resolvedGrinderKey = GrindTimeLearner.resolveGrinderKey(effectiveTargetGrinder, defaultGrinder)

        val grinderShots = nonExcluded.filter { shot ->
            GrindTimeLearner.resolveGrinderKey(shot.grinder, defaultGrinder) == resolvedGrinderKey
        }
        if (grinderShots.size < 2) return null

        if (targetShot != null) {
            if (ShotCoffeeIdentityMatcher.hasCoffeeIdentity(targetShot)) {
                val sameCoffeeShots = grinderShots.filter {
                    ShotCoffeeIdentityMatcher.shotsMatchCoffee(targetShot, it)
                }
                if (GrindPairSelector.countDistinctValidGrinds(sameCoffeeShots, minPairDiff) >= 2) {
                    val sameCoffeeEst = evaluateSingleCohort(
                        rawGroup = sameCoffeeShots,
                        minPairDiff = minPairDiff,
                        requireSameCoffeePairs = true,
                        targetShot = targetShot,
                        directionOverride = directionOverride
                    )
                    if (sameCoffeeEst != null) return sameCoffeeEst
                }
                val fallbackEst = computeEqualWeightGrinderSlope(
                    grinderShots = grinderShots,
                    minPairDiff = minPairDiff,
                    directionOverride = directionOverride
                ) ?: evaluateSingleCohort(
                    rawGroup = grinderShots,
                    minPairDiff = minPairDiff,
                    requireSameCoffeePairs = false,
                    targetShot = targetShot,
                    directionOverride = directionOverride
                )
                return fallbackEst?.copy(
                    confidence = ConfidenceLevel.LOW,
                    isMixedCoffeeFallback = true
                )
            } else {
                val noCoffeeSessionShots = grinderShots.filter {
                    !ShotCoffeeIdentityMatcher.hasCoffeeIdentity(it) &&
                        ShotCoffeeIdentityMatcher.sameNoCoffeeSession(targetShot, it)
                }
                return evaluateSingleCohort(
                    rawGroup = noCoffeeSessionShots,
                    minPairDiff = minPairDiff,
                    requireSameCoffeePairs = false,
                    targetShot = targetShot,
                    directionOverride = directionOverride
                )
            }
        }

        if (!targetCoffeeKey.isNullOrBlank()) {
            val targetNorm = ShotCoffeeIdentityMatcher.normalizeToken(targetCoffeeKey)
            val matchingCoffee = grinderShots.filter {
                ShotCoffeeIdentityMatcher.normalizeToken(it.coffeeKey) == targetNorm ||
                    ShotCoffeeIdentityMatcher.normalizeToken(it.coffeeOrigin) == targetNorm
            }
            if (GrindPairSelector.countDistinctValidGrinds(matchingCoffee, minPairDiff) >= 2) {
                val sameEst = evaluateSingleCohort(
                    rawGroup = matchingCoffee,
                    minPairDiff = minPairDiff,
                    requireSameCoffeePairs = true,
                    directionOverride = directionOverride
                )
                if (sameEst != null) return sameEst
            }
            val fallbackEst = computeEqualWeightGrinderSlope(
                grinderShots = grinderShots,
                minPairDiff = minPairDiff,
                directionOverride = directionOverride
            ) ?: evaluateSingleCohort(
                rawGroup = grinderShots,
                minPairDiff = minPairDiff,
                requireSameCoffeePairs = false,
                directionOverride = directionOverride
            )
            return fallbackEst?.copy(
                confidence = ConfidenceLevel.LOW,
                isMixedCoffeeFallback = true
            )
        }

        return computeEqualWeightGrinderSlope(
            grinderShots = grinderShots,
            minPairDiff = minPairDiff,
            directionOverride = directionOverride
        )
    }

    fun learnFromHistory(
        existingProfile: LearnedGrinderProfile?,
        historyShots: List<LearnerShot>,
        defaultGrinder: String = "",
        targetCoffeeKey: String? = null,
        targetGrinder: String? = null,
        nowMs: Long = System.currentTimeMillis(),
        grindStep: Double = 0.0,
        targetShot: LearnerShot? = null
    ): LearnedGrinderProfile? {
        val rawGrinderName = targetGrinder?.trim()?.takeIf { it.isNotBlank() }
            ?: targetShot?.grinder?.trim()?.takeIf { it.isNotBlank() }
            ?: historyShots.lastOrNull()?.grinder?.trim()?.takeIf { it.isNotBlank() }
            ?: existingProfile?.grinderName?.trim()?.takeIf { it.isNotBlank() }
            ?: defaultGrinder.trim()
        val resolvedName = GrindTimeLearner.resolveGrinderName(rawGrinderName, defaultGrinder)
        val resolvedKey = GrindTimeLearner.normalizeKey(resolvedName)

        val configuredStep = grindStep.takeIf { it > 0.0 && it.isFinite() }
            ?: existingProfile?.grindStep?.takeIf { it > 0.0 && it.isFinite() }
            ?: 0.0
        val grinderShots = historyShots.filter { shot ->
            !shot.excludedFromLearning && GrindTimeLearner.resolveGrinderKey(shot.grinder, defaultGrinder) == resolvedKey
        }
        val estimate = computeSessionSlope(
            rawShots = grinderShots,
            defaultGrinder = defaultGrinder,
            targetCoffeeKey = targetCoffeeKey,
            targetGrinder = resolvedName,
            grindStep = configuredStep,
            targetShot = targetShot,
            directionOverride = existingProfile?.directionOverride ?: UserGrinderEntity.DIRECTION_AUTO
        ) ?: return null

        val coffeeForSession = targetCoffeeKey?.let { GrindTimeLearner.normalizeKey(it) }
            ?: GrindTimeLearner.normalizeKey(grinderShots.lastOrNull()?.coffeeKey.orEmpty())
        val currentSessionKey = "$coffeeForSession|$resolvedKey"
        val historyStep = detectGrindStep(grinderShots.mapNotNull { it.grindSetting })
        val step = configuredStep.takeIf { it > 0.0 }
            ?: if (historyStep > 0.0) historyStep else estimate.observedGrindStep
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
            activeSessionLastTimestamp = latestTimestamp,
            maxGrind = existingProfile?.maxGrind ?: com.example.data.local.entity.UserGrinderEntity.DEFAULT_MAX_GRIND,
            linesBetweenWholeNumbers = existingProfile?.linesBetweenWholeNumbers
                ?: com.example.data.local.entity.UserGrinderEntity.roundToSubSteps(step),
            numbersPerTurn = existingProfile?.numbersPerTurn
                ?: com.example.data.local.entity.UserGrinderEntity.DEFAULT_WHEEL_STEPS,
            directionOverride = existingProfile?.directionOverride ?: "",
            grinderType = existingProfile?.grinderType
                ?: com.example.data.local.entity.UserGrinderEntity.GRINDER_TYPE_ORIGINAL,
            grinderUpgrade = existingProfile?.grinderUpgrade ?: "",
            zeroPointOffset = existingProfile?.zeroPointOffset ?: 0.0
        )
    }

    private fun evaluatePairList(
        pairs: List<Pair<LearnerShot, LearnerShot>>,
        contributingShots: Set<LearnerShot>,
        observedStep: Double,
        minPairDiff: Double,
        directionOverride: String = UserGrinderEntity.DIRECTION_AUTO,
        isCrossSession: Boolean = false
    ): SessionSlopeEstimate? {
        if (pairs.isEmpty()) return null
        val slopes = pairs.mapNotNull { (si, sj) ->
            val gi = si.grindSetting ?: return@mapNotNull null
            val gj = sj.grindSetting ?: return@mapNotNull null
            val dg = gj - gi
            if (abs(dg) < minPairDiff - 1e-9) return@mapNotNull null
            val slope = (sj.timeSec - si.timeSec) / dg
            slope.takeIf { it.isFinite() }
        }
        if (slopes.isEmpty()) return null

        val distinctGrinds = GrindPairSelector.countDistinctGrinds(contributingShots.mapNotNull { it.grindSetting }, minPairDiff)
        if (contributingShots.size < 2 || distinctGrinds < 2) return null

        val medianSlope = median(slopes) ?: return null
        if (abs(medianSlope) < GrindTimeLearner.MIN_ABS_SLOPE || abs(medianSlope) > GrindTimeLearner.MAX_ABS_SLOPE) return null

        // Cross-day/cross-session pairs suffer from bean-aging time drift and must never invert
        // a standard grinder into "higher number = finer" unless the user explicitly overrides direction.
        if (isCrossSession && medianSlope > 0.0 && directionOverride != UserGrinderEntity.DIRECTION_HIGHER_FINER) {
            return null
        }

        val medianSign = sign(medianSlope)
        val sameSignCount = slopes.count { sign(it) == medianSign && abs(it) > 1e-6 }
        val sameSignRatio = sameSignCount.toDouble() / slopes.size.toDouble()

        val mad = median(slopes.map { abs(it - medianSlope) }) ?: return null
        val madRatio = mad / abs(medianSlope)

        val allowNoisyPositive = directionOverride == UserGrinderEntity.DIRECTION_HIGHER_FINER
        val isConsistent = when {
            slopes.size <= 3 -> sameSignRatio >= 0.999 && madRatio <= MAX_WEIGHTED_MAD_RATIO
            medianSlope > 0.0 && !allowNoisyPositive -> sameSignRatio >= 0.90 && madRatio <= MAX_WEIGHTED_MAD_RATIO
            else -> sameSignRatio >= 0.65 && madRatio <= MAX_WEIGHTED_MAD_RATIO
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

    private fun evaluateSingleCohort(
        rawGroup: List<LearnerShot>,
        minPairDiff: Double,
        requireSameCoffeePairs: Boolean,
        targetShot: LearnerShot? = null,
        directionOverride: String = UserGrinderEntity.DIRECTION_AUTO
    ): SessionSlopeEstimate? {
        val validGroup = filterSessionShots(rawGroup)
        if (validGroup.size < 2) return null

        val groupStep = detectGrindStep(validGroup.mapNotNull { it.grindSetting })
        val (withinPairs, hasMultipleSessions) = GrindPairSelector.buildWithinSessionPairs(validGroup, minPairDiff, requireSameCoffeePairs)
        if (hasMultipleSessions) {
            if (withinPairs.isNotEmpty()) {
                val withinContributing = withinPairs.flatMap { listOf(it.first, it.second) }.toSet()
                val withinEst = evaluatePairList(
                    pairs = withinPairs,
                    contributingShots = withinContributing,
                    observedStep = groupStep,
                    minPairDiff = minPairDiff,
                    directionOverride = directionOverride,
                    isCrossSession = false
                )
                if (withinEst != null) return withinEst
            }
            if (GrindPairSelector.targetSessionHasMultipleGrinds(validGroup, targetShot, minPairDiff)) {
                // Current session already tested multiple grinds and was inconclusive; do not
                // fabricate a slope by pairing today's shots against older days with baseline drift.
                return null
            }
        }

        val directPairs = GrindPairSelector.buildEqualWeightPairs(validGroup, minPairDiff, requireSameCoffeePairs)
        val directContributing = directPairs.flatMap { listOf(it.first, it.second) }.toSet()
        val directEstimate = evaluatePairList(
            pairs = directPairs,
            contributingShots = directContributing,
            observedStep = groupStep,
            minPairDiff = minPairDiff,
            directionOverride = directionOverride,
            isCrossSession = hasMultipleSessions
        )
        if (directEstimate != null) return directEstimate

        val clusters = GrindPairSelector.splitByGrindClusters(validGroup)
        if (clusters.size > 1) {
            val clusterPairs = mutableListOf<Pair<LearnerShot, LearnerShot>>()
            val clusterShots = linkedSetOf<LearnerShot>()
            for (cluster in clusters) {
                if (cluster.size < 2) continue
                val cPairs = GrindPairSelector.buildEqualWeightPairs(cluster, minPairDiff, requireSameCoffeePairs)
                val cShots = cPairs.flatMap { listOf(it.first, it.second) }.toSet()
                if (evaluatePairList(cPairs, cShots, groupStep, minPairDiff, directionOverride, hasMultipleSessions) != null) {
                    clusterPairs.addAll(cPairs)
                    clusterShots.addAll(cShots)
                }
            }
            if (clusterPairs.isNotEmpty()) {
                return evaluatePairList(clusterPairs, clusterShots, groupStep, minPairDiff, directionOverride, hasMultipleSessions)
            }
        }
        return null
    }

    private fun computeEqualWeightGrinderSlope(
        grinderShots: List<LearnerShot>,
        minPairDiff: Double,
        directionOverride: String = UserGrinderEntity.DIRECTION_AUTO
    ): SessionSlopeEstimate? {
        val nonExcluded = grinderShots.filter { !it.excludedFromLearning }
        if (nonExcluded.size < 2) return null

        val groupedByCoffee = nonExcluded.groupBy { ShotCoffeeIdentityMatcher.strictBucketKey(it) }

        val allValidShotsForStep = mutableListOf<Double>()
        val allPairs = mutableListOf<Pair<LearnerShot, LearnerShot>>()
        val contributingShots = linkedSetOf<LearnerShot>()
        var anyCrossSession = false

        for ((bucketKey, rawGroup) in groupedByCoffee) {
            val validGroup = filterSessionShots(rawGroup)
            validGroup.mapNotNullTo(allValidShotsForStep) { it.grindSetting }
            if (validGroup.size < 2) continue

            val requirePairMatch = bucketKey != "__no_coffee__"
            val groupStep = detectGrindStep(validGroup.mapNotNull { it.grindSetting })
            val (withinPairs, hasMultipleSessions) = GrindPairSelector.buildWithinSessionPairs(validGroup, minPairDiff, requirePairMatch)
            val directPairs = if (hasMultipleSessions && withinPairs.isNotEmpty()) {
                withinPairs
            } else {
                if (hasMultipleSessions) anyCrossSession = true
                GrindPairSelector.buildEqualWeightPairs(validGroup, minPairDiff, requirePairMatch)
            }
            val directContributing = directPairs.flatMap { listOf(it.first, it.second) }.toSet()
            val directEstimate = evaluatePairList(
                pairs = directPairs,
                contributingShots = directContributing,
                observedStep = groupStep,
                minPairDiff = minPairDiff,
                directionOverride = directionOverride,
                isCrossSession = hasMultipleSessions && withinPairs.isEmpty()
            )

            if (directEstimate != null) {
                allPairs.addAll(directPairs)
                contributingShots.addAll(directContributing)
            } else if (!hasMultipleSessions || withinPairs.isEmpty()) {
                val clusters = GrindPairSelector.splitByGrindClusters(validGroup)
                if (clusters.size > 1) {
                    for (cluster in clusters) {
                        if (cluster.size < 2) continue
                        val cPairs = GrindPairSelector.buildEqualWeightPairs(cluster, minPairDiff, requirePairMatch)
                        val cShots = cPairs.flatMap { listOf(it.first, it.second) }.toSet()
                        if (evaluatePairList(cPairs, cShots, groupStep, minPairDiff, directionOverride, hasMultipleSessions) != null) {
                            allPairs.addAll(cPairs)
                            contributingShots.addAll(cShots)
                        }
                    }
                }
            }
        }

        if (allPairs.isEmpty()) return null
        val observedStep = detectGrindStep(allValidShotsForStep)
        return evaluatePairList(
            pairs = allPairs,
            contributingShots = contributingShots,
            observedStep = observedStep,
            minPairDiff = minPairDiff,
            directionOverride = directionOverride,
            isCrossSession = anyCrossSession
        )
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
