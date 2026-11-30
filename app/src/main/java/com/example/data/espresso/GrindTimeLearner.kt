package com.example.data.espresso

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToLong
import kotlin.math.sign

object GrindTimeLearner {
    const val MIN_TIME_SEC = 10.0
    const val MAX_TIME_SEC = 60.0
    const val MAX_DOSE_DIFF_GRAMS = 1.0
    const val MIN_PAIR_GRIND_DIFF = 0.05
    const val DEFAULT_GRIND_STEP = 0.05
    const val MAX_SUGGESTION_STEP = 1.0
    const val DEFAULT_TIME_TOLERANCE_SEC = 2.0
    const val MIN_ABS_SLOPE = 0.5
    const val MAX_ABS_SLOPE = 250.0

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

    fun filterSessionShots(shots: List<LearnerShot>): List<LearnerShot> =
        GrindSlopeEstimator.filterSessionShots(shots)

    fun detectGrindStep(grindValues: List<Double>): Double =
        GrindSlopeEstimator.detectGrindStep(grindValues)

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
    ): SessionSlopeEstimate? = GrindSlopeEstimator.computeSessionSlope(
        rawShots = rawShots,
        defaultGrinder = defaultGrinder,
        targetCoffeeKey = targetCoffeeKey,
        targetGrinder = targetGrinder
    )

    fun learnFromHistory(
        existingProfile: LearnedGrinderProfile?,
        historyShots: List<LearnerShot>,
        defaultGrinder: String = "",
        targetCoffeeKey: String? = null,
        targetGrinder: String? = null,
        nowMs: Long = System.currentTimeMillis()
    ): LearnedGrinderProfile? = GrindSlopeEstimator.learnFromHistory(
        existingProfile = existingProfile,
        historyShots = historyShots,
        defaultGrinder = defaultGrinder,
        targetCoffeeKey = targetCoffeeKey,
        targetGrinder = targetGrinder,
        nowMs = nowMs
    )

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
        val shotWord = if (profile.sampleCount == 1) "shot" else "shots"
        val confidenceText = "Learned $slopeDisplay · ${profile.sampleCount} $shotWord · ${confidence.label} confidence"
        val caveatText = "Estimate only"

        val diffSec = measuredTimeSec - targetTimeSec
        val targetMet = abs(diffSec) <= toleranceSec
        val currentGrindText = formatCompactDecimal(currentGrind, 2)

        if (targetMet) {
            return GrindSuggestion(
                direction = GrindDirection.KEEP,
                deltaGrind = 0.0,
                suggestedGrind = currentGrind,
                currentGrind = currentGrind,
                expectedTimeChangeSec = 0.0,
                expectedTimeSec = measuredTimeSec,
                measuredTimeSec = measuredTimeSec,
                targetTimeSec = targetTimeSec,
                secondsPerGrindUnit = slope,
                sampleCount = profile.sampleCount,
                confidence = confidence,
                targetMet = true,
                summaryText = "Target met ✓ keep grind $currentGrindText",
                slopeDisplayText = slopeDisplay,
                confidenceText = confidenceText,
                caveatText = caveatText,
                copyLogText = "Suggestion: target met, keep grind $currentGrindText ($slopeDisplay)"
            )
        }

        val desiredTimeDelta = targetTimeSec - measuredTimeSec
        val direction = if (desiredTimeDelta > 0.0) GrindDirection.FINER else GrindDirection.COARSER
        val rawNeededChange = desiredTimeDelta / slope
        val expectedMoveSign = sign(rawNeededChange)
        if (expectedMoveSign == 0.0) return null

        val step = effectiveGrindStep(profile.grindStep)
        val cappedDelta = rawNeededChange.coerceIn(-maxStepChange, maxStepChange)
        var roundedTarget = roundToStep(currentGrind + cappedDelta, step)

        val wrongSideOrZero = if (expectedMoveSign < 0.0) {
            roundedTarget >= currentGrind - 1e-6
        } else {
            roundedTarget <= currentGrind + 1e-6
        }
        if (wrongSideOrZero) {
            roundedTarget = stepOneStrictGrid(currentGrind, step, expectedMoveSign)
        }

        roundedTarget = roundedTarget.coerceAtLeast(profile.minGrind)
        val actualDelta = roundedTarget - currentGrind

        val isDirectionValid = if (expectedMoveSign < 0.0) {
            actualDelta < -1e-6
        } else {
            actualDelta > 1e-6
        }
        if (!isDirectionValid) {
            val wasMinClamped = (currentGrind + cappedDelta) < profile.minGrind - 1e-6 ||
                (expectedMoveSign < 0.0 && abs(currentGrind - profile.minGrind) < 1e-6)
            if (wasMinClamped && expectedMoveSign < 0.0) {
                val minText = formatCompactDecimal(profile.minGrind, 2)
                return GrindSuggestion(
                    direction = direction,
                    deltaGrind = 0.0,
                    suggestedGrind = profile.minGrind,
                    currentGrind = currentGrind,
                    expectedTimeChangeSec = 0.0,
                    expectedTimeSec = measuredTimeSec,
                    measuredTimeSec = measuredTimeSec,
                    targetTimeSec = targetTimeSec,
                    secondsPerGrindUnit = slope,
                    sampleCount = profile.sampleCount,
                    confidence = confidence,
                    targetMet = false,
                    summaryText = "At grinder min ($minText)",
                    slopeDisplayText = slopeDisplay,
                    confidenceText = confidenceText,
                    caveatText = caveatText,
                    copyLogText = "Suggestion: already at grinder minimum ($minText) ($slopeDisplay)"
                )
            }
            return null
        }

        val expectedTimeChange = actualDelta * slope
        if (expectedTimeChange * desiredTimeDelta <= 0.0) {
            return null
        }

        val expectedTimeSec = (measuredTimeSec + expectedTimeChange).coerceAtLeast(1.0)
        val directionWord = if (direction == GrindDirection.FINER) "finer" else "coarser"
        val newGrindText = formatCompactDecimal(roundedTarget, 2)
        val changeMagText = formatAdjustmentAmount(abs(actualDelta))
        val summaryText = "Grind $directionWord → $newGrindText"
        val copyLogText = "Suggestion: $directionWord by ~$changeMagText → $newGrindText ($slopeDisplay)"

        return GrindSuggestion(
            direction = direction,
            deltaGrind = actualDelta,
            suggestedGrind = roundedTarget,
            currentGrind = currentGrind,
            expectedTimeChangeSec = expectedTimeChange,
            expectedTimeSec = expectedTimeSec,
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

    private fun stepOneStrictGrid(currentGrind: Double, step: Double, moveSign: Double): Double {
        val rawIdx = currentGrind / step
        val nextIdx = if (moveSign < 0.0) {
            ceil(rawIdx - 1e-6).toLong() - 1L
        } else {
            floor(rawIdx + 1e-6).toLong() + 1L
        }
        return BigDecimal.valueOf(nextIdx * step)
            .setScale(4, RoundingMode.HALF_UP)
            .toDouble()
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

    fun confidenceForCount(sampleCount: Int, distinctGrindCount: Int = sampleCount): ConfidenceLevel {
        val effective = minOf(sampleCount, distinctGrindCount)
        return when {
            effective >= 5 -> ConfidenceLevel.GOOD
            effective >= 3 -> ConfidenceLevel.MEDIUM
            else -> ConfidenceLevel.LOW
        }
    }

    fun formatCompactDecimal(value: Double, maxDecimals: Int = 2): String {
        val bd = BigDecimal.valueOf(value).setScale(maxDecimals, RoundingMode.HALF_UP)
        return bd.stripTrailingZeros().toPlainString()
    }

    fun formatTimeRoundedWholeOrDecimal(value: Double): String {
        val roundedInt = value.roundToLong().toDouble()
        return if (abs(value - roundedInt) < 0.05) {
            roundedInt.roundToLong().toString()
        } else {
            formatTimeSec(value)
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
}
