package com.example.ui

import com.example.data.espresso.GrindLearningSourceBreakdown
import com.example.data.espresso.GrindSuggestion
import com.example.data.espresso.GrindTimeLearner
import com.example.data.espresso.LearnedGrinderProfile
import com.example.data.espresso.LearnerShot
import com.example.data.local.entity.UserGrinderEntity
import com.example.data.repository.CoffeeMatchingUtils
import java.util.Locale
import kotlin.math.abs

data class EspressoAdviceTip(
    val text: String,
    val isDimmed: Boolean = false
)

data class EspressoDialInEvaluation(
    val verdictTitle: String,
    val isOnTarget: Boolean,
    val summaryLine: String,
    val suggestions: List<String>,
    val grindSuggestion: GrindSuggestion? = null,
    val noLearningHint: String? = null,
    val primaryGrindLine: String = "",
    val verdictLine: String = "",
    val metricsTokens: List<String> = emptyList(),
    val structuredTips: List<EspressoAdviceTip> = emptyList(),
    val learnedFooterLine: String? = null,
    val validationWarning: String? = null,
    val basisText: String? = null,
    val coffeeInfoHint: String? = null,
    val isMixedCoffeeFallback: Boolean = false,
    val sessionLearningLine: String? = null,
    val combinedLearningLine: String? = null
)

fun evaluateEspressoDialIn(
    state: BrewStopwatchState,
    learnedProfile: LearnedGrinderProfile? = null,
    grinderSpec: UserGrinderEntity? = null
): EspressoDialInEvaluation? {
    if (!state.brewType.isEspresso || state.isRunning || state.espressoShots.isEmpty()) return null
    val latestShot = state.espressoShots.maxWithOrNull(
        compareBy<EspressoShotRecord>({ it.timestamp }, { it.shotNumber })
    ) ?: return null

    val actualSec = latestShot.totalMs / 1000.0
    if (!actualSec.isFinite() || actualSec <= 0.0) return null

    val targetSec = GrindTimeLearner.parseNumber(latestShot.targetTimeSec)?.takeIf { it > 0.0 } ?: 28.0
    val dose = GrindTimeLearner.parseNumber(latestShot.doseGrams)?.takeIf { it > 0.0 }
    val explicitActualYield = GrindTimeLearner.parseNumber(latestShot.yieldGrams)?.takeIf { it > 0.0 }
    val explicitTargetYield = GrindTimeLearner.parseNumber(latestShot.targetYieldGrams)?.takeIf { it > 0.0 }
    val targetYield = explicitTargetYield ?: explicitActualYield
    val actualYield = explicitActualYield ?: targetYield
    val grind = latestShot.grindSize.trim()
    val firstDripMs = latestShot.firstDripMs

    val metricsTokens = buildList {
        if (actualYield != null && targetYield != null) {
            add("${GrindTimeLearner.formatCompactDecimal(actualYield, 1)}/${GrindTimeLearner.formatCompactDecimal(targetYield, 1)}\u00A0ml")
        } else if (actualYield != null) {
            add("${GrindTimeLearner.formatCompactDecimal(actualYield, 1)}\u00A0ml")
        }
        if (dose != null && actualYield != null && dose > 0.0 && actualYield > 0.0) {
            val ratioRounded = GrindTimeLearner.formatCompactDecimal(actualYield / dose, 1)
            add("1:$ratioRounded")
        }
        if (actualYield != null && actualSec >= 1.0) {
            add(String.format(Locale.US, "%.1f\u00A0ml/s", actualYield / actualSec))
        }
        firstDripMs?.let { preMs ->
            add(String.format(Locale.US, "pre\u00A0%.1f\u00A0s", preMs / 1000.0))
        }
    }

    if (dose != null && explicitTargetYield != null && explicitTargetYield < dose) {
        val targetG = GrindTimeLearner.formatCompactDecimal(explicitTargetYield, 1)
        val doseG = GrindTimeLearner.formatCompactDecimal(dose, 1)
        val warning = "Target yield (${targetG}ml) is lower than dose (${doseG}g). Increase target yield before adjusting grind."
        return EspressoDialInEvaluation(
            verdictTitle = "Invalid Target Yield",
            isOnTarget = false,
            summaryLine = "Target ${targetG}ml < Dose ${doseG}g",
            suggestions = emptyList(),
            grindSuggestion = null,
            noLearningHint = null,
            primaryGrindLine = "Invalid target yield",
            verdictLine = "Target ${targetG}ml < Dose ${doseG}g",
            metricsTokens = metricsTokens,
            structuredTips = emptyList(),
            learnedFooterLine = null,
            validationWarning = warning
        )
    }

    val latestGrinder = GrindTimeLearner.resolveGrinderName(latestShot.grinder, state.activeGrinder)
    val latestCoffeeKey = latestShot.coffeeKey.trim()
    val learnerShots = state.espressoShots.sortedBy { it.shotNumber }.map { s ->
        LearnerShot(
            grindSetting = GrindTimeLearner.parseNumber(s.grindSize),
            timeSec = s.totalMs / 1000.0,
            doseGrams = GrindTimeLearner.parseNumber(s.doseGrams),
            yieldGrams = GrindTimeLearner.parseNumber(s.yieldGrams.ifBlank { s.targetYieldGrams }),
            targetTimeSec = GrindTimeLearner.parseNumber(s.targetTimeSec),
            timestamp = s.timestamp,
            coffeeKey = s.coffeeKey,
            grinder = s.grinder,
            coffeeOrigin = s.coffeeOrigin,
            excludedFromLearning = s.excludedFromLearning,
            coffeeName = s.coffeeName,
            coffeeVariety = s.coffeeVariety,
            coffeeProcess = s.coffeeProcess
        )
    }
    val targetLearnerShot = LearnerShot(
        grindSetting = GrindTimeLearner.parseNumber(latestShot.grindSize),
        timeSec = actualSec,
        doseGrams = dose,
        yieldGrams = actualYield,
        targetTimeSec = targetSec,
        timestamp = latestShot.timestamp,
        coffeeKey = latestShot.coffeeKey,
        grinder = latestShot.grinder,
        coffeeOrigin = latestShot.coffeeOrigin,
        excludedFromLearning = latestShot.excludedFromLearning,
        coffeeName = latestShot.coffeeName,
        coffeeVariety = latestShot.coffeeVariety,
        coffeeProcess = latestShot.coffeeProcess
    )
    val historyLearnerShots = state.shotHistory.sortedBy { it.timestamp }.map { s ->
        LearnerShot(
            grindSetting = GrindTimeLearner.parseNumber(s.grindSize),
            timeSec = s.totalMs / 1000.0,
            doseGrams = GrindTimeLearner.parseNumber(s.doseGrams),
            yieldGrams = GrindTimeLearner.parseNumber(s.yieldGrams.ifBlank { s.targetYieldGrams }),
            targetTimeSec = GrindTimeLearner.parseNumber(s.targetTimeSec),
            timestamp = s.timestamp,
            coffeeKey = s.coffeeKey,
            grinder = s.grinder,
            coffeeOrigin = s.coffeeOrigin,
            excludedFromLearning = s.excludedFromLearning,
            coffeeName = s.coffeeName,
            coffeeVariety = s.coffeeVariety,
            coffeeProcess = s.coffeeProcess
        )
    }
    val configuredStep = grinderSpec?.stepSize?.takeIf { it > 0.0 }
        ?: learnedProfile?.grindStep?.takeIf { it > 0.0 }
        ?: 0.0
    val resolvedDirectionOverride = grinderSpec?.directionOverride?.takeIf { it.isNotBlank() }
        ?: learnedProfile?.directionOverride?.takeIf { it.isNotBlank() }
        ?: UserGrinderEntity.DIRECTION_AUTO
    val sourceAnalysis = GrindLearningSourceBreakdown.analyze(
        sessionShots = learnerShots,
        historyShots = historyLearnerShots,
        defaultGrinder = latestGrinder,
        targetCoffeeKey = latestCoffeeKey,
        targetGrinder = latestGrinder,
        configuredStep = configuredStep,
        targetShot = targetLearnerShot,
        directionOverride = resolvedDirectionOverride
    )
    val sessionEstimate = sourceAnalysis.activeEstimate
    val isMixedFallback = sessionEstimate?.isMixedCoffeeFallback == true
    val sessionProfile = sessionEstimate?.let { est ->
        val resolvedStep = configuredStep.takeIf { it > 0.0 }
            ?: est.observedGrindStep.takeIf { it > 0.0 }
            ?: UserGrinderEntity.DEFAULT_STEP_SIZE
        LearnedGrinderProfile(
            grinderKey = GrindTimeLearner.resolveGrinderKey(latestShot.grinder, latestGrinder),
            grinderName = latestGrinder,
            secondsPerGrindUnit = est.slopeSecondsPerUnit,
            sampleCount = est.sampleCount,
            lastUpdated = latestShot.timestamp,
            grindStep = resolvedStep,
            minGrind = grinderSpec?.minGrind ?: learnedProfile?.minGrind ?: UserGrinderEntity.DEFAULT_MIN_GRIND,
            maxGrind = grinderSpec?.maxGrind ?: learnedProfile?.maxGrind ?: UserGrinderEntity.DEFAULT_MAX_GRIND,
            linesBetweenWholeNumbers = grinderSpec?.linesBetweenWholeNumbers
                ?: learnedProfile?.linesBetweenWholeNumbers
                ?: UserGrinderEntity.roundToSubSteps(resolvedStep),
            numbersPerTurn = grinderSpec?.totalWheelSteps
                ?: learnedProfile?.numbersPerTurn
                ?: UserGrinderEntity.DEFAULT_WHEEL_STEPS,
            directionOverride = grinderSpec?.directionOverride?.takeIf { it.isNotBlank() }
                ?: learnedProfile?.directionOverride
                ?: UserGrinderEntity.DIRECTION_AUTO,
            grinderType = grinderSpec?.grinderType
                ?: learnedProfile?.grinderType
                ?: UserGrinderEntity.GRINDER_TYPE_ORIGINAL,
            grinderUpgrade = grinderSpec?.grinderUpgrade
                ?: learnedProfile?.grinderUpgrade
                ?: "",
            zeroPointOffset = grinderSpec?.zeroPointOffset
                ?: learnedProfile?.zeroPointOffset
                ?: 0.0
        )
    }

    val currentGrindNum = GrindTimeLearner.parseNumber(grind)
    val learnedSuggestion = if (sessionProfile?.secondsPerGrindUnit != null && currentGrindNum != null) {
        GrindTimeLearner.suggestGrindAdjustment(
            measuredTimeSec = actualSec,
            targetTimeSec = targetSec,
            currentGrind = currentGrindNum,
            profile = sessionProfile,
            toleranceSec = GrindTimeLearner.DEFAULT_TIME_TOLERANCE_SEC,
            actualYieldGrams = actualYield,
            targetYieldGrams = targetYield,
            doseGrams = dose,
            isMixedCoffeeFallback = isMixedFallback
        )?.copy(
            sessionLearningLine = sourceAnalysis.sessionLearningLine,
            combinedLearningLine = sourceAnalysis.combinedLearningLine
        )
    } else null

    val hasShotCoffeeInfo = GrindTimeLearner.hasCoffeeIdentity(targetLearnerShot)
    val coffeeInfoHint = if (!hasShotCoffeeInfo) {
        "Add origin or variety so the app compares the right shots"
    } else null
    val basisText = sessionEstimate?.let { est ->
        val shotWord = if (est.sampleCount == 1) "shot" else "shots"
        if (est.isMixedCoffeeFallback) {
            "Mixed coffees on $latestGrinder (${est.sampleCount} $shotWord, low confidence)"
        } else {
            val label = GrindTimeLearner.formatCoffeeBasisLabel(targetLearnerShot)
            if (label.isNotBlank()) "Compared with ${est.sampleCount} $shotWord of $label"
            else "Compared with ${est.sampleCount} session $shotWord on $latestGrinder"
        }
    }

    val noLearningHint = if (sessionEstimate == null) {
        "Log 2 shots with different grind settings"
    } else null

    val effectiveEvalSec = learnedSuggestion?.effectiveTimeSec ?: actualSec
    val diffSec = effectiveEvalSec - targetSec
    val absDiffSec = abs(diffSec)
    val timeStatus = when {
        absDiffSec <= 2.0 -> "On Target"
        diffSec < -2.0 -> "Too Fast"
        else -> "Too Slow"
    }

    val ratioText = CoffeeMatchingUtils.formatBrewRatio(dose, actualYield)
    val flowRateText = if (actualYield != null && actualSec >= 1.0) {
        String.format(Locale.US, "%.1f ml/s", actualYield / actualSec)
    } else null

    val primaryGrindLine = when {
        learnedSuggestion != null -> learnedSuggestion.summaryText
        absDiffSec <= 2.0 -> "Target met ✓"
        diffSec < 0.0 -> "Grind finer"
        else -> "Grind coarser"
    }

    val actualTimeStr = String.format(Locale.US, "%.1f", actualSec)
    val targetTimeStr = GrindTimeLearner.formatTimeRoundedWholeOrDecimal(targetSec)
    val expectedTimeValue = learnedSuggestion?.expectedTimeSec
    val expectedSuffix = if (
        learnedSuggestion != null &&
        expectedTimeValue != null &&
        !learnedSuggestion.targetMet &&
        abs(learnedSuggestion.deltaGrind) >= 1e-6
    ) {
        val expectedText = GrindTimeLearner.formatTimeRoundedWholeOrDecimal(expectedTimeValue)
        " · expected ≈ $expectedText s"
    } else ""
    val verdictLine = when {
        diffSec < -2.0 -> "Too fast: $actualTimeStr s / $targetTimeStr s$expectedSuffix"
        diffSec > 2.0 -> "Too slow: $actualTimeStr s / $targetTimeStr s$expectedSuffix"
        else -> "Target met: $actualTimeStr s / $targetTimeStr s"
    }

    val yieldTip: EspressoAdviceTip? = if (targetYield != null && actualYield != null) {
        val yieldDiff = actualYield - targetYield
        when {
            yieldDiff > 1.5 -> EspressoAdviceTip("Stop pump earlier to avoid yield overshoot.")
            yieldDiff < -1.5 -> EspressoAdviceTip("Pull slightly longer to reach target yield.")
            else -> null
        }
    } else null

    val preInfusionTip: EspressoAdviceTip? = firstDripMs?.let { preMs ->
        val preSec = preMs / 1000.0
        when {
            preSec < 3.5 -> EspressoAdviceTip("Fast first drip shows low puck resistance.")
            preSec > 11.0 -> EspressoAdviceTip("Slow first drip shows an overly dense puck.")
            else -> null
        }
    }

    val distributionTip = when {
        diffSec < -2.0 -> EspressoAdviceTip("Check distribution and tamp evenly.")
        diffSec > 2.0 -> EspressoAdviceTip("Use gentler prep and avoid over-tamping.")
        else -> EspressoAdviceTip("Prep looks balanced; repeat same routine.")
    }

    val doseTip: EspressoAdviceTip? = when {
        diffSec < -2.0 -> if (state.isDoseLocked) {
            EspressoAdviceTip("Increase dose slightly (dose locked)", isDimmed = true)
        } else {
            EspressoAdviceTip("Or increase dose slightly if near finest click.")
        }
        diffSec > 2.0 -> if (state.isDoseLocked) {
            EspressoAdviceTip("Lower dose slightly (dose locked)", isDimmed = true)
        } else {
            EspressoAdviceTip("Or lower dose slightly if still choking.")
        }
        else -> null
    }

    val structuredTips = if (state.isDoseLocked) {
        listOfNotNull(yieldTip, preInfusionTip, distributionTip, doseTip)
    } else {
        listOfNotNull(doseTip, yieldTip, preInfusionTip, distributionTip)
    }
    val suggestions = structuredTips.map { it.text }

    val isBalanced = absDiffSec <= 2.0 && (targetYield == null || actualYield == null || abs(actualYield - targetYield) <= 1.5)
    val verdictTitle = when {
        isBalanced -> "KPI Target Met — Dialed In"
        diffSec < -2.0 -> "$timeStatus (-${String.format(Locale.US, "%.1fs", absDiffSec)}) · Grind Finer"
        diffSec > 2.0 -> "$timeStatus (+${String.format(Locale.US, "%.1fs", absDiffSec)}) · Grind Coarser"
        else -> "Adjust Yield Cutoff"
    }

    val summaryParts = buildList {
        add("Time ${String.format(Locale.US, "%.1fs", actualSec)} / ${String.format(Locale.US, "%.0fs", targetSec)} target")
        if (actualYield != null && targetYield != null) {
            add("Yield ${actualYield.toInt()}ml / ${targetYield.toInt()}ml")
        }
        if (ratioText != null) add("Ratio $ratioText")
        if (flowRateText != null) add(flowRateText)
    }

    return EspressoDialInEvaluation(
        verdictTitle = verdictTitle,
        isOnTarget = isBalanced,
        summaryLine = summaryParts.joinToString(" · "),
        suggestions = suggestions,
        grindSuggestion = learnedSuggestion,
        noLearningHint = noLearningHint,
        primaryGrindLine = primaryGrindLine,
        verdictLine = verdictLine,
        metricsTokens = metricsTokens,
        structuredTips = structuredTips,
        learnedFooterLine = learnedSuggestion?.confidenceText,
        validationWarning = null,
        basisText = basisText,
        coffeeInfoHint = coffeeInfoHint,
        isMixedCoffeeFallback = isMixedFallback,
        sessionLearningLine = sourceAnalysis.sessionLearningLine,
        combinedLearningLine = sourceAnalysis.combinedLearningLine
    )
}
