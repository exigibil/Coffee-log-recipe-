package com.example.data.espresso

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.math.sign

enum class ConfidenceLevel(val label: String) {
    LOW("low"),
    MEDIUM("medium"),
    GOOD("good")
}

enum class GrindDirection {
    FINER,
    COARSER,
    KEEP
}

data class LearnerShot(
    val grindSetting: Double?,
    val timeSec: Double,
    val doseGrams: Double? = null,
    val yieldGrams: Double? = null,
    val targetTimeSec: Double? = null,
    val timestamp: Long = 0L,
    val coffeeKey: String = "",
    val grinder: String = ""
)

data class LearnedGrinderProfile(
    val grinderKey: String,
    val grinderName: String,
    val secondsPerGrindUnit: Double?,
    val sampleCount: Int,
    val lastUpdated: Long,
    val grindStep: Double = 0.0,
    val minGrind: Double = 0.0,
    val baseSecondsPerGrindUnit: Double? = null,
    val baseSampleCount: Int = 0,
    val activeSessionKey: String = "",
    val activeSessionLastTimestamp: Long = 0L
)

data class SessionSlopeEstimate(
    val slopeSecondsPerUnit: Double,
    val sampleCount: Int,
    val observedGrindStep: Double,
    val isConsistent: Boolean,
    val confidence: ConfidenceLevel
)

data class GrindSuggestion(
    val direction: GrindDirection,
    val deltaGrind: Double,
    val suggestedGrind: Double,
    val currentGrind: Double,
    val expectedTimeChangeSec: Double,
    val measuredTimeSec: Double,
    val targetTimeSec: Double,
    val secondsPerGrindUnit: Double,
    val sampleCount: Int,
    val confidence: ConfidenceLevel,
    val targetMet: Boolean,
    val summaryText: String,
    val slopeDisplayText: String,
    val confidenceText: String,
    val caveatText: String,
    val copyLogText: String
)

object GrindTimeLearner {
    const val MIN_TIME_SEC = 10.0
    const val MAX_TIME_SEC = 60.0
    const val MAX_DOSE_DIFF_GRAMS = 1.0
    const val MIN_PAIR_GRIND_DIFF = 0.05
    const val DEFAULT_GRIND_STEP = 0.05
    const val MAX_SUGGESTION_STEP = 1.0
    const val DEFAULT_TIME_TOLERANCE_SEC = 2.0
    const val MAX_OLD_WEIGHT_CAP = 6
    const val MIN_ABS_SLOPE = 0.5
    const val MAX_ABS_SLOPE = 250.0
    private const val MAX_WEIGHTED_MAD_RATIO = 0.65

    fun parseNumber(raw: String): Double? {
        val cleaned = raw.trim().replace(',', '.')
        if (cleaned.isEmpty()) return null
        return cleaned.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    fun normalizeKey(raw: String): String {
        return raw.trim().lowercase(Locale.US).replace(Regex("""\s+"""), " ")
    }

    fun resolveGrinderName(shotGrinder: String, defaultGrinder: String): String {
        return shotGrinder.trim().ifBlank { defaultGrinder.trim() }.ifBlank { "Default Grinder" }
    }

    fun resolveGrinderKey(shotGrinder: String, defaultGrinder: String): String {
        return normalizeKey(resolveGrinderName(shotGrinder, defaultGrinder))
    }

    fun buildSessionKey(coffeeKey: String, grinder: String, defaultGrinder: String): String {
        val c = normalizeKey(coffeeKey)
        val g = resolveGrinderKey(grinder, defaultGrinder)
        return "$c|$g"
    }

    fun filterSessionShots(shots: List<LearnerShot>): List<LearnerShot> {
        val timeAndGrindValid = shots.filter { shot ->
            val g = shot.grindSetting
            g != null && g.isFinite() &&
                shot.timeSec.isFinite() &&
                shot.timeSec >= MIN_TIME_SEC &&
                shot.timeSec <= MAX_TIME_SEC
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
            d == null || abs(d - medianDose) <= MAX_DOSE_DIFF_GRAMS + 1e-9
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
        if (minDiff <= 0.20 + 1e-4) {
            return BigDecimal.valueOf(minDiff).setScale(3, RoundingMode.HALF_UP).toDouble()
        }
        return 0.0
    }

    fun effectiveGrindStep(storedStep: Double): Double {
        return if (storedStep > 0.0 && storedStep.isFinite()) storedStep else DEFAULT_GRIND_STEP
    }

    fun roundToStep(value: Double, step: Double): Double {
        val safeStep = effectiveGrindStep(step)
        val steps = (value / safeStep).roundToLong()
        return BigDecimal.valueOf(steps * safeStep)
            .setScale(4, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun computeSessionSlope(
        rawShots: List<LearnerShot>,
        defaultGrinder: String = "",
        targetCoffeeKey: String? = null,
        targetGrinder: String? = null
    ): SessionSlopeEstimate? {
        if (rawShots.size < 2) return null

        val effectiveTargetGrinder = targetGrinder?.trim()?.takeIf { it.isNotBlank() }
            ?: rawShots.lastOrNull()?.grinder?.trim()?.takeIf { it.isNotBlank() }
            ?: defaultGrinder.trim()
        val effectiveTargetCoffee = targetCoffeeKey?.let { normalizeKey(it) }
            ?: normalizeKey(rawShots.lastOrNull()?.coffeeKey.orEmpty())
        val sessionKey = buildSessionKey(effectiveTargetCoffee, effectiveTargetGrinder, defaultGrinder)

        val sessionShots = rawShots.filter { shot ->
            buildSessionKey(shot.coffeeKey, shot.grinder, defaultGrinder) == sessionKey
        }
        val validShots = filterSessionShots(sessionShots)
            .sortedWith(compareBy<LearnerShot> { it.timestamp })
        if (validShots.size < 2) return null

        val recencyWeights = DoubleArray(validShots.size) { idx -> 1.0 + 0.15 * idx }
        val pairSlopes = mutableListOf<WeightedValue>()

        for (i in 0 until validShots.size) {
            for (j in i + 1 until validShots.size) {
                val si = validShots[i]
                val sj = validShots[j]
                val gi = si.grindSetting ?: continue
                val gj = sj.grindSetting ?: continue
                val deltaGrind = gj - gi
                if (abs(deltaGrind) < MIN_PAIR_GRIND_DIFF - 1e-9) continue

                val di = si.doseGrams?.takeIf { it.isFinite() && it > 0.0 }
                val dj = sj.doseGrams?.takeIf { it.isFinite() && it > 0.0 }
                if (di != null && dj != null && abs(dj - di) > MAX_DOSE_DIFF_GRAMS + 1e-9) continue

                val deltaTime = sj.timeSec - si.timeSec
                val slope = deltaTime / deltaGrind
                if (!slope.isFinite()) continue
                pairSlopes.add(WeightedValue(slope, recencyWeights[i] + recencyWeights[j]))
            }
        }

        if (pairSlopes.isEmpty()) return null

        val medianSlope = weightedMedian(pairSlopes) ?: return null
        if (abs(medianSlope) < MIN_ABS_SLOPE || abs(medianSlope) > MAX_ABS_SLOPE) return null

        val medianSign = sign(medianSlope)
        val totalWeight = pairSlopes.sumOf { it.weight }
        if (totalWeight <= 0.0) return null

        val sameSignWeight = pairSlopes
            .filter { sign(it.value) == medianSign && abs(it.value) > 1e-6 }
            .sumOf { it.weight }
        val sameSignRatio = sameSignWeight / totalWeight

        val deviations = pairSlopes.map { WeightedValue(abs(it.value - medianSlope), it.weight) }
        val weightedMad = weightedMedian(deviations) ?: return null
        val madRatio = weightedMad / abs(medianSlope)

        val isConsistent = if (pairSlopes.size <= 3) {
            sameSignRatio >= 0.999 && madRatio <= MAX_WEIGHTED_MAD_RATIO
        } else {
            sameSignRatio >= 0.55 && madRatio <= MAX_WEIGHTED_MAD_RATIO
        }
        if (!isConsistent) return null

        val confidence = confidenceForCount(validShots.size)
        val observedStep = detectGrindStep(validShots.mapNotNull { it.grindSetting })

        return SessionSlopeEstimate(
            slopeSecondsPerUnit = medianSlope,
            sampleCount = validShots.size,
            observedGrindStep = observedStep,
            isConsistent = true,
            confidence = confidence
        )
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
        val resolvedName = resolveGrinderName(rawGrinderName, defaultGrinder)
        val resolvedKey = normalizeKey(resolvedName)

        val coffeeForSession = targetCoffeeKey?.let { normalizeKey(it) }
            ?: normalizeKey(historyShots.lastOrNull()?.coffeeKey.orEmpty())
        val currentSessionKey = "$coffeeForSession|$resolvedKey"

        val baseSlope: Double?
        val baseCount: Int
        if (existingProfile != null && existingProfile.grinderKey == resolvedKey) {
            if (existingProfile.activeSessionKey.isNotBlank() && existingProfile.activeSessionKey != currentSessionKey) {
                baseSlope = existingProfile.secondsPerGrindUnit
                baseCount = existingProfile.sampleCount
            } else if (existingProfile.activeSessionKey.isBlank() && existingProfile.secondsPerGrindUnit != null) {
                // History was cleared earlier; keep stored knowledge as base for future sessions
                baseSlope = existingProfile.secondsPerGrindUnit
                baseCount = existingProfile.sampleCount
            } else {
                baseSlope = existingProfile.baseSecondsPerGrindUnit
                baseCount = existingProfile.baseSampleCount
            }
        } else {
            baseSlope = existingProfile?.secondsPerGrindUnit
            baseCount = existingProfile?.sampleCount ?: 0
        }

        val estimate = computeSessionSlope(
            rawShots = historyShots,
            defaultGrinder = defaultGrinder,
            targetCoffeeKey = coffeeForSession,
            targetGrinder = resolvedName
        )

        val historyStep = detectGrindStep(
            historyShots
                .filter { resolveGrinderKey(it.grinder, defaultGrinder) == resolvedKey }
                .mapNotNull { it.grindSetting }
        )
        val mergedStep = mergePositiveStep(existingProfile?.grindStep ?: 0.0, historyStep)
        val minGrind = existingProfile?.minGrind ?: 0.0

        if (estimate == null) {
            return existingProfile?.copy(
                grinderKey = resolvedKey,
                grinderName = resolvedName,
                grindStep = mergedStep
            )
        }

        val blendedSlope: Double?
        val totalCount: Int
        if (baseSlope != null && baseCount > 0) {
            if (sign(baseSlope) != sign(estimate.slopeSecondsPerUnit)) {
                // Contradictory signs across sessions: do not blend across zero
                return existingProfile?.copy(
                    grinderKey = resolvedKey,
                    grinderName = resolvedName,
                    secondsPerGrindUnit = null,
                    sampleCount = 0,
                    lastUpdated = nowMs,
                    grindStep = mergedStep
                )
            }
            val oldWeight = baseCount.coerceAtMost(MAX_OLD_WEIGHT_CAP).toDouble()
            val newWeight = estimate.sampleCount.toDouble()
            blendedSlope = (baseSlope * oldWeight + estimate.slopeSecondsPerUnit * newWeight) / (oldWeight + newWeight)
            totalCount = baseCount + estimate.sampleCount
        } else {
            blendedSlope = estimate.slopeSecondsPerUnit
            totalCount = estimate.sampleCount
        }

        val latestTimestamp = historyShots
            .filter { buildSessionKey(it.coffeeKey, it.grinder, defaultGrinder) == currentSessionKey }
            .maxOfOrNull { it.timestamp } ?: nowMs

        return LearnedGrinderProfile(
            grinderKey = resolvedKey,
            grinderName = resolvedName,
            secondsPerGrindUnit = blendedSlope,
            sampleCount = totalCount,
            lastUpdated = nowMs,
            grindStep = mergePositiveStep(mergedStep, estimate.observedGrindStep),
            minGrind = minGrind,
            baseSecondsPerGrindUnit = baseSlope,
            baseSampleCount = baseCount,
            activeSessionKey = currentSessionKey,
            activeSessionLastTimestamp = latestTimestamp
        )
    }

    fun promoteBaseOnHistoryCleared(profile: LearnedGrinderProfile): LearnedGrinderProfile {
        return profile.copy(
            baseSecondsPerGrindUnit = profile.secondsPerGrindUnit,
            baseSampleCount = profile.sampleCount,
            activeSessionKey = ""
        )
    }

    fun suggestGrindAdjustment(
        measuredTimeSec: Double,
        targetTimeSec: Double,
        currentGrind: Double,
        profile: LearnedGrinderProfile?,
        toleranceSec: Double = DEFAULT_TIME_TOLERANCE_SEC,
        maxStepChange: Double = MAX_SUGGESTION_STEP
    ): GrindSuggestion? {
        val slope = profile?.secondsPerGrindUnit ?: return null
        if (!slope.isFinite() || abs(slope) < MIN_ABS_SLOPE) return null
        if (!currentGrind.isFinite() || !measuredTimeSec.isFinite() || !targetTimeSec.isFinite()) return null
        if (measuredTimeSec <= 0.0 || targetTimeSec <= 0.0) return null

        val confidence = confidenceForCount(profile.sampleCount)
        val slopePerTenth = abs(slope) / 10.0
        val slopeDisplay = "≈ ${formatSlopePerTenth(slopePerTenth)} s per 0.1"
        val confidenceText = "Confidence: ${confidence.label} (${profile.sampleCount} shot${if (profile.sampleCount == 1) "" else "s"})"
        val caveatText = "Estimate only — coffee freshness and dose also affect time."

        val diffSec = measuredTimeSec - targetTimeSec
        val targetMet = abs(diffSec) <= toleranceSec

        if (targetMet) {
            val grindText = formatCompactDecimal(currentGrind, 2)
            return GrindSuggestion(
                direction = GrindDirection.KEEP,
                deltaGrind = 0.0,
                suggestedGrind = currentGrind,
                currentGrind = currentGrind,
                expectedTimeChangeSec = 0.0,
                measuredTimeSec = measuredTimeSec,
                targetTimeSec = targetTimeSec,
                secondsPerGrindUnit = slope,
                sampleCount = profile.sampleCount,
                confidence = confidence,
                targetMet = true,
                summaryText = "Target met, keep grind at $grindText",
                slopeDisplayText = slopeDisplay,
                confidenceText = confidenceText,
                caveatText = caveatText,
                copyLogText = "Suggestion: target met, keep grind at $grindText ($slopeDisplay)"
            )
        }

        val rawNeededChange = (targetTimeSec - measuredTimeSec) / slope
        val cappedDelta = rawNeededChange.coerceIn(-maxStepChange, maxStepChange)
        val step = effectiveGrindStep(profile.grindStep)
        val clampedTarget = (currentGrind + cappedDelta).coerceAtLeast(profile.minGrind)
        val roundedTarget = roundToStep(clampedTarget, step).coerceAtLeast(profile.minGrind)

        val actualDelta = roundedTarget - currentGrind
        val direction = if (measuredTimeSec < targetTimeSec) GrindDirection.FINER else GrindDirection.COARSER
        val directionWord = if (direction == GrindDirection.FINER) "finer" else "coarser"

        // Display raw capped change magnitude unless clamping to minGrind shrunk the actual movement
        val wasMinClamped = (currentGrind + cappedDelta) < profile.minGrind - 1e-6
        val displayChangeMag = if (wasMinClamped) abs(actualDelta) else abs(cappedDelta)
        val changeMagText = formatAdjustmentAmount(displayChangeMag)
        val newGrindText = formatCompactDecimal(roundedTarget, 2)
        val expectedTimeChange = actualDelta * slope

        val statusPrefix = if (measuredTimeSec < targetTimeSec) {
            "Too fast: ${formatTimeSec(measuredTimeSec)} s vs ${formatTimeSec(targetTimeSec)} s target"
        } else {
            "Too slow: ${formatTimeSec(measuredTimeSec)} s vs ${formatTimeSec(targetTimeSec)} s target"
        }

        val summaryText = if (wasMinClamped && abs(actualDelta) < 1e-6) {
            "$statusPrefix. Already at grinder minimum ($newGrindText) ($slopeDisplay)"
        } else {
            "$statusPrefix. Go $directionWord by about $changeMagText → $newGrindText ($slopeDisplay)"
        }

        val copyLogText = "Suggestion: $directionWord by ~$changeMagText → $newGrindText ($slopeDisplay)"

        return GrindSuggestion(
            direction = direction,
            deltaGrind = actualDelta,
            suggestedGrind = roundedTarget,
            currentGrind = currentGrind,
            expectedTimeChangeSec = expectedTimeChange,
            measuredTimeSec = measuredTimeSec,
            targetTimeSec = targetTimeSec,
            secondsPerGrindUnit = slope,
            sampleCount = profile.sampleCount,
            confidence = confidence,
            targetMet = false,
            summaryText = summaryText,
            slopeDisplayText = slopeDisplay,
            confidenceText = confidenceText,
            caveatText = caveatText,
            copyLogText = copyLogText
        )
    }

    fun formatLearnedSummaryLine(profile: LearnedGrinderProfile): String? {
        val slope = profile.secondsPerGrindUnit ?: return null
        if (!slope.isFinite() || abs(slope) < MIN_ABS_SLOPE || profile.sampleCount <= 0) return null
        val perTenth = formatSlopePerTenth(abs(slope) / 10.0)
        val shotWord = if (profile.sampleCount == 1) "shot" else "shots"
        return "Learned: ≈ $perTenth s per 0.1 (${profile.sampleCount} $shotWord)"
    }

    fun formatExpectedTimeChange(expectedDeltaSec: Double): String {
        val signChar = if (expectedDeltaSec >= 0.0) "+" else "-"
        val mag = formatTimeSec(abs(expectedDeltaSec))
        return "${signChar}${mag} s"
    }

    fun confidenceForCount(sampleCount: Int): ConfidenceLevel {
        return when {
            sampleCount >= 5 -> ConfidenceLevel.GOOD
            sampleCount >= 3 -> ConfidenceLevel.MEDIUM
            else -> ConfidenceLevel.LOW
        }
    }

    private fun mergePositiveStep(existingStep: Double, newStep: Double): Double {
        return when {
            existingStep > 0.0 && newStep > 0.0 -> minOf(existingStep, newStep)
            newStep > 0.0 -> newStep
            existingStep > 0.0 -> existingStep
            else -> 0.0
        }
    }

    fun formatCompactDecimal(value: Double, maxDecimals: Int = 2): String {
        val bd = BigDecimal.valueOf(value).setScale(maxDecimals, RoundingMode.HALF_UP)
        val stripped = bd.stripTrailingZeros()
        return if (stripped.scale() <= 0) {
            stripped.toPlainString()
        } else {
            stripped.toPlainString()
        }
    }

    private fun formatSlopePerTenth(value: Double): String {
        val rounded = BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP)
        return rounded.stripTrailingZeros().toPlainString()
    }

    private fun formatAdjustmentAmount(value: Double): String {
        val decimals = if (value < 0.1) 2 else if (abs(value * 10.0 - (value * 10.0).roundToLong()) < 1e-4) 1 else 2
        val bd = BigDecimal.valueOf(value).setScale(decimals, RoundingMode.HALF_UP)
        return bd.stripTrailingZeros().toPlainString()
    }

    private fun formatTimeSec(value: Double): String {
        val bd = BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP)
        return bd.stripTrailingZeros().toPlainString()
    }

    private data class WeightedValue(val value: Double, val weight: Double)

    private fun weightedMedian(items: List<WeightedValue>): Double? {
        if (items.isEmpty()) return null
        val sorted = items.sortedBy { it.value }
        val totalWeight = sorted.sumOf { it.weight }
        if (totalWeight <= 0.0) return sorted[sorted.size / 2].value
        val half = totalWeight / 2.0
        var cumulative = 0.0
        for (i in sorted.indices) {
            cumulative += sorted[i].weight
            if (cumulative > half + 1e-9) {
                return sorted[i].value
            }
            if (abs(cumulative - half) <= 1e-9 && i + 1 < sorted.size) {
                return (sorted[i].value + sorted[i + 1].value) / 2.0
            }
        }
        return sorted.last().value
    }
}
