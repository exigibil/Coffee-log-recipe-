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
    const val DEFAULT_GRIND_STEP = 0.25
    const val MAX_SUGGESTION_CLICKS = 10
    const val MAX_LOW_CONFIDENCE_CLICKS = 2
    const val DEFAULT_TIME_TOLERANCE_SEC = 2.0
    const val MIN_ABS_SLOPE = 0.5
    const val MAX_ABS_SLOPE = 250.0
    const val YIELD_SCALING_MIN_RATIO = 0.8
    const val YIELD_SCALING_MAX_RATIO = 1.25

    fun parseNumber(raw: String): Double? {
        val cleaned = raw.trim().replace(',', '.')
        if (cleaned.isEmpty()) return null
        return cleaned.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    fun parseSignedNumber(raw: String): Double? = GrindZeroOffsetHelper.parseSignedNumber(raw)

    fun computeFromZeroSetting(dialValue: Double, zeroPointOffset: Double): Double =
        GrindZeroOffsetHelper.computeFromZeroSetting(dialValue, zeroPointOffset)

    fun formatSignedOffset(zeroPointOffset: Double): String =
        GrindZeroOffsetHelper.formatSignedOffset(zeroPointOffset)

    fun formatZeroOffsetBadge(zeroPointOffset: Double): String =
        GrindZeroOffsetHelper.formatZeroOffsetBadge(zeroPointOffset)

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

    fun clampAndSnap(value: Double, step: Double, minGrind: Double, maxGrind: Double? = null): Double {
        val safeStep = effectiveGrindStep(step)
        val snapped = roundToStep(value, safeStep)
        val snappedMin = BigDecimal.valueOf(ceil(minGrind / safeStep - 1e-9) * safeStep)
            .setScale(4, RoundingMode.HALF_UP)
            .toDouble()
        val upper = maxGrind?.takeIf { it.isFinite() && it >= minGrind }
        val snappedMax = upper?.let {
            BigDecimal.valueOf(floor(it / safeStep + 1e-9) * safeStep)
                .setScale(4, RoundingMode.HALF_UP)
                .toDouble()
        }
        return when {
            snapped < minGrind - 1e-6 -> if (upper != null && snappedMin > upper + 1e-6) minGrind else snappedMin
            upper != null && snappedMax != null && snapped > upper + 1e-6 ->
                if (snappedMax < minGrind - 1e-6) upper else snappedMax
            else -> snapped
        }
    }

    fun normalizeCoffeeToken(raw: String): String =
        ShotCoffeeIdentityMatcher.normalizeToken(raw)

    fun shotsMatchCoffee(a: LearnerShot, b: LearnerShot): Boolean =
        ShotCoffeeIdentityMatcher.shotsMatchCoffee(a, b)

    fun hasCoffeeIdentity(shot: LearnerShot): Boolean =
        ShotCoffeeIdentityMatcher.hasCoffeeIdentity(shot)

    fun formatCoffeeBasisLabel(shot: LearnerShot): String =
        ShotCoffeeIdentityMatcher.formatCoffeeBasisLabel(shot)

    fun computeSessionSlope(
        rawShots: List<LearnerShot>,
        defaultGrinder: String = "",
        targetCoffeeKey: String? = null,
        targetGrinder: String? = null,
        grindStep: Double = 0.0,
        targetShot: LearnerShot? = null,
        directionOverride: String = com.example.data.local.entity.UserGrinderEntity.DIRECTION_AUTO
    ): SessionSlopeEstimate? = GrindSlopeEstimator.computeSessionSlope(
        rawShots = rawShots,
        defaultGrinder = defaultGrinder,
        targetCoffeeKey = targetCoffeeKey,
        targetGrinder = targetGrinder,
        grindStep = grindStep,
        targetShot = targetShot,
        directionOverride = directionOverride
    )

    fun learnFromHistory(
        existingProfile: LearnedGrinderProfile?,
        historyShots: List<LearnerShot>,
        defaultGrinder: String = "",
        targetCoffeeKey: String? = null,
        targetGrinder: String? = null,
        nowMs: Long = System.currentTimeMillis(),
        grindStep: Double = 0.0,
        targetShot: LearnerShot? = null
    ): LearnedGrinderProfile? = GrindSlopeEstimator.learnFromHistory(
        existingProfile = existingProfile,
        historyShots = historyShots,
        defaultGrinder = defaultGrinder,
        targetCoffeeKey = targetCoffeeKey,
        targetGrinder = targetGrinder,
        nowMs = nowMs,
        grindStep = grindStep,
        targetShot = targetShot
    )

    fun formatWheelReading(
        value: Double,
        numbersPerTurn: Int = 20,
        zeroPointOffset: Double = 0.0
    ): String? = GrindZeroOffsetHelper.formatWheelReading(value, numbersPerTurn, zeroPointOffset)

    fun nearestValidGrind(
        value: Double,
        step: Double,
        minGrind: Double = 0.0,
        maxGrind: Double? = null
    ): Double = clampAndSnap(value, step, minGrind, maxGrind)

    fun isValidGrindInput(
        value: Double,
        step: Double,
        minGrind: Double = 0.0,
        maxGrind: Double? = null
    ): Boolean {
        if (!value.isFinite()) return false
        val nearest = nearestValidGrind(value, step, minGrind, maxGrind)
        return abs(value - nearest) < 1e-4
    }

    fun isHalfClickGrindInput(
        value: Double,
        step: Double,
        minGrind: Double = 0.0,
        maxGrind: Double? = null
    ): Boolean {
        if (!value.isFinite()) return false
        if (isValidGrindInput(value, step, minGrind, maxGrind)) return false
        val halfStep = effectiveGrindStep(step) * 0.5
        val nearestHalf = nearestValidGrind(value, halfStep, minGrind, maxGrind)
        return abs(value - nearestHalf) < 1e-4
    }

    fun formatDirectionLabel(
        slopeSecondsPerUnit: Double?,
        directionOverride: String = ""
    ): String = when (directionOverride) {
        com.example.data.local.entity.UserGrinderEntity.DIRECTION_HIGHER_COARSER -> "Higher number = coarser (override)"
        com.example.data.local.entity.UserGrinderEntity.DIRECTION_HIGHER_FINER -> "Higher number = finer (override)"
        else -> when {
            slopeSecondsPerUnit == null || !slopeSecondsPerUnit.isFinite() || abs(slopeSecondsPerUnit) < MIN_ABS_SLOPE ->
                "Higher number = coarser (default)"
            slopeSecondsPerUnit < 0.0 -> "Higher number = coarser"
            else -> "Higher number = finer"
        }
    }

    fun suggestGrindAdjustment(
        measuredTimeSec: Double,
        targetTimeSec: Double,
        currentGrind: Double,
        profile: LearnedGrinderProfile?,
        toleranceSec: Double = DEFAULT_TIME_TOLERANCE_SEC,
        maxClicks: Int = MAX_SUGGESTION_CLICKS,
        actualYieldGrams: Double? = null,
        targetYieldGrams: Double? = null,
        doseGrams: Double? = null,
        isMixedCoffeeFallback: Boolean = false
    ): GrindSuggestion? {
        val rawSlope = profile?.secondsPerGrindUnit ?: return null
        val slope = profile.effectiveSlope(rawSlope)
        if (!slope.isFinite() || abs(slope) < MIN_ABS_SLOPE) return null
        if (!currentGrind.isFinite() || !measuredTimeSec.isFinite() || !targetTimeSec.isFinite()) return null
        if (measuredTimeSec <= 0.0 || targetTimeSec <= 0.0) return null

        val clickStep = effectiveGrindStep(profile.grindStep)
        val validYieldPair = actualYieldGrams != null && targetYieldGrams != null &&
            actualYieldGrams.isFinite() && targetYieldGrams.isFinite() &&
            actualYieldGrams > 0.0 && targetYieldGrams > 0.0
        val targetAtLeastDose = doseGrams == null || !doseGrams.isFinite() || targetYieldGrams == null || targetYieldGrams >= doseGrams
        val yieldRatio = if (validYieldPair) targetYieldGrams!! / actualYieldGrams!! else null
        val yieldScalingApplied = validYieldPair && targetAtLeastDose && yieldRatio != null &&
            yieldRatio >= YIELD_SCALING_MIN_RATIO && yieldRatio <= YIELD_SCALING_MAX_RATIO
        val effectiveTimeSec = if (yieldScalingApplied) measuredTimeSec * yieldRatio!! else measuredTimeSec
        val neededTimeChange = targetTimeSec - effectiveTimeSec

        val confidence = if (isMixedCoffeeFallback) ConfidenceLevel.LOW else confidenceForCount(profile.sampleCount)
        val slopeDisplay = formatSlopeDisplay(slope, clickStep)
        val shotWord = if (profile.sampleCount == 1) "shot" else "shots"
        val confidenceSuffix = if (isMixedCoffeeFallback) {
            "mixed coffees, low confidence"
        } else {
            "${confidence.label} confidence"
        }
        val confidenceText = "Learned from ${profile.sampleCount} $shotWord · $slopeDisplay · $confidenceSuffix"
        val caveatText = "Estimate only"

        val diffSec = effectiveTimeSec - targetTimeSec
        val targetMet = abs(diffSec) <= toleranceSec
        val currentGrindText = formatCompactDecimal(currentGrind, 3)

        if (targetMet) {
            return GrindSuggestion(
                direction = GrindDirection.KEEP,
                deltaGrind = 0.0,
                suggestedGrind = currentGrind,
                currentGrind = currentGrind,
                expectedTimeChangeSec = 0.0,
                expectedTimeSec = effectiveTimeSec,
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
                copyLogText = "Suggestion: target met, keep grind $currentGrindText ($slopeDisplay)",
                effectiveTimeSec = effectiveTimeSec,
                neededTimeChangeSec = neededTimeChange,
                clicks = 0,
                isCapped = false,
                capNoticeText = null,
                yieldScalingApplied = yieldScalingApplied,
                clickStep = clickStep,
                wheelDisplayText = formatWheelReading(currentGrind, profile.numbersPerTurn, profile.effectiveZeroPointOffset),
                isMixedCoffeeFallback = isMixedCoffeeFallback,
                stepTimeImpactSec = abs(slope * clickStep),
                halfStepTimeImpactSec = abs(slope * clickStep * 0.5)
            )
        }

        val halfStep = clickStep * 0.5
        val direction = if (neededTimeChange > 0.0) GrindDirection.FINER else GrindDirection.COARSER
        val rawNeededChange = neededTimeChange / slope
        val expectedMoveSign = sign(rawNeededChange)
        if (expectedMoveSign == 0.0) return null

        val rawClicksExact = neededTimeChange / (slope * clickStep)
        var rawHalfClicksSigned = (rawClicksExact * 2.0).roundToLong().toInt()
        if (rawHalfClicksSigned == 0) {
            rawHalfClicksSigned = if (expectedMoveSign < 0.0) -1 else 1
        }
        val requestedMaxClicks = maxClicks.coerceAtLeast(1)
        val isFlatOrSmallSample = profile.sampleCount <= 2 ||
            (abs(slope) < 3.0 && clickStep >= 0.2 && profile.sampleCount < 5)
        val safeMaxClicks = if (isFlatOrSmallSample) {
            minOf(requestedMaxClicks, MAX_LOW_CONFIDENCE_CLICKS)
        } else {
            requestedMaxClicks
        }
        val safeMaxHalfClicks = safeMaxClicks * 2
        val isCapped = abs(rawHalfClicksSigned) > safeMaxHalfClicks
        val appliedHalfClicksSigned = rawHalfClicksSigned.coerceIn(-safeMaxHalfClicks, safeMaxHalfClicks)

        val effectiveMin = profile.effectiveMinGrind
        val snappedRaw = roundToStep(currentGrind + appliedHalfClicksSigned * halfStep, halfStep)
        val roundedTarget = clampAndSnap(snappedRaw, halfStep, effectiveMin, profile.maxGrind)
        val actualDelta = BigDecimal.valueOf(roundedTarget - currentGrind)
            .setScale(4, RoundingMode.HALF_UP)
            .toDouble()

        val isDirectionValid = if (expectedMoveSign < 0.0) {
            actualDelta < -1e-6
        } else {
            actualDelta > 1e-6
        }
        if (!isDirectionValid) {
            val wasMinClamped = snappedRaw < effectiveMin - 1e-6 ||
                (expectedMoveSign < 0.0 && currentGrind <= effectiveMin + 1e-6)
            val upper = profile.maxGrind?.takeIf { it.isFinite() }
            val wasMaxClamped = upper != null && (snappedRaw > upper + 1e-6 ||
                (expectedMoveSign > 0.0 && currentGrind >= upper - 1e-6))
            if (wasMinClamped || wasMaxClamped) {
                val boundValue = if (wasMinClamped) effectiveMin else upper!!
                val boundLabel = if (wasMinClamped) "min" else "max"
                val boundText = formatCompactDecimal(boundValue, 3)
                return GrindSuggestion(
                    direction = direction,
                    deltaGrind = 0.0,
                    suggestedGrind = boundValue,
                    currentGrind = currentGrind,
                    expectedTimeChangeSec = 0.0,
                    expectedTimeSec = effectiveTimeSec,
                    measuredTimeSec = measuredTimeSec,
                    targetTimeSec = targetTimeSec,
                    secondsPerGrindUnit = slope,
                    sampleCount = profile.sampleCount,
                    confidence = confidence,
                    targetMet = false,
                    summaryText = "At grinder $boundLabel ($boundText)",
                    slopeDisplayText = slopeDisplay,
                    confidenceText = confidenceText,
                    caveatText = caveatText,
                    copyLogText = "Suggestion: already at grinder $boundLabel ($boundText) ($slopeDisplay)",
                    effectiveTimeSec = effectiveTimeSec,
                    neededTimeChangeSec = neededTimeChange,
                    clicks = 0,
                    isCapped = false,
                    capNoticeText = null,
                    yieldScalingApplied = yieldScalingApplied,
                    clickStep = clickStep,
                    wheelDisplayText = formatWheelReading(boundValue, profile.numbersPerTurn, profile.effectiveZeroPointOffset),
                    isMixedCoffeeFallback = isMixedCoffeeFallback
                )
            }
            return null
        }

        val expectedTimeChange = actualDelta * slope
        if (expectedTimeChange * neededTimeChange <= 0.0) {
            return null
        }

        val halfClickUnits = ((abs(actualDelta / clickStep) * 2.0).roundToLong().toInt()).coerceAtLeast(1)
        val clickCount = halfClickUnits / 2.0
        val actualClicksInt = clickCount.roundToLong().toInt().coerceAtLeast(1)
        val clicksDisplayText = formatCompactDecimal(clickCount, 1)
        val capNoticeText = if (isCapped) "Capped at $safeMaxClicks clicks, repeat after the next shot" else null
        val expectedTimeSec = if (isCapped) null else (effectiveTimeSec + expectedTimeChange).coerceAtLeast(1.0)
        val directionWord = if (direction == GrindDirection.FINER) "finer" else "coarser"
        val clickWord = if (abs(clickCount - 1.0) < 1e-6 || abs(clickCount - 0.5) < 1e-6) "click" else "clicks"
        val deltaSign = if (actualDelta < 0.0) "\u2212" else "+"
        val deltaMagText = formatCompactDecimal(abs(actualDelta), 3)
        val newGrindText = formatCompactDecimal(roundedTarget, 3)
        val wheelDisplay = formatWheelReading(roundedTarget, profile.numbersPerTurn, profile.effectiveZeroPointOffset)
        val summaryText = "Grind $directionWord $clicksDisplayText $clickWord ($deltaSign$deltaMagText) → $newGrindText"
        val copyLogText = buildString {
            append("Suggestion: $directionWord $clicksDisplayText $clickWord ($deltaSign$deltaMagText) → $newGrindText")
            if (wheelDisplay != null) append(" [$wheelDisplay]")
            if (capNoticeText != null) append(" · $capNoticeText")
            append(" ($slopeDisplay)")
        }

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
            copyLogText = copyLogText,
            effectiveTimeSec = effectiveTimeSec,
            neededTimeChangeSec = neededTimeChange,
            clicks = actualClicksInt,
            isCapped = isCapped,
            capNoticeText = capNoticeText,
            yieldScalingApplied = yieldScalingApplied,
            clickStep = clickStep,
            wheelDisplayText = wheelDisplay,
            isMixedCoffeeFallback = isMixedCoffeeFallback,
            clickCount = clickCount,
            clicksDisplayText = clicksDisplayText,
            stepTimeImpactSec = abs(slope * clickStep),
            halfStepTimeImpactSec = abs(slope * halfStep)
        )
    }

    fun formatSlopeDisplay(slopeSecPerUnit: Double, clickStep: Double): String {
        val perClick = formatOneDecimalCompact(abs(slopeSecPerUnit) * effectiveGrindStep(clickStep))
        val perTenth = formatOneDecimalCompact(abs(slopeSecPerUnit) / 10.0)
        return "≈ $perClick s per click (≈ $perTenth s per 0.1)"
    }

    fun formatLearnedSummaryLine(profile: LearnedGrinderProfile): String? {
        val slope = profile.secondsPerGrindUnit ?: return null
        if (!slope.isFinite() || abs(slope) < MIN_ABS_SLOPE || profile.sampleCount <= 0) return null
        val slopeDisplay = formatSlopeDisplay(slope, profile.grindStep)
        val shotWord = if (profile.sampleCount == 1) "shot" else "shots"
        return "Learned: $slopeDisplay (${profile.sampleCount} $shotWord)"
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

    fun formatCompactDecimal(value: Double, maxDecimals: Int = 3): String {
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

    private fun formatOneDecimalCompact(value: Double): String {
        val rounded = BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP)
        return rounded.stripTrailingZeros().toPlainString()
    }

    private fun formatTimeSec(value: Double): String {
        val bd = BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP)
        return bd.stripTrailingZeros().toPlainString()
    }
}
