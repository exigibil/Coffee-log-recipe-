package com.example.ui

import android.net.Uri
import com.example.data.espresso.GrindSuggestion
import com.example.data.espresso.GrindTimeLearner
import com.example.data.espresso.LearnedGrinderProfile
import com.example.data.local.entity.CoffeeEntity
import com.example.data.lens.OcrScanPage
import com.example.data.lens.ParsedLensResult
import com.example.data.repository.CoffeeMatchingUtils
import com.example.ui.dialogs.LensMode

enum class ViewMode {
    CARDS,
    TABLE
}

enum class SyncStatus {
    SYNCED,
    PENDING_CHANGES,
    SYNCING,
    OFFLINE
}

sealed class SyncCheckState {
    data object Idle : SyncCheckState()
    data object Checking : SyncCheckState()
    data class Healthy(
        val localCoffees: Int,
        val remoteCoffees: Int,
        val localRecipes: Int,
        val remoteRecipes: Int,
        val checkedAt: Long
    ) : SyncCheckState()
    data class AttentionNeeded(
        val summary: String,
        val detail: String
    ) : SyncCheckState()
}

enum class CoffeeSortOption(val displayName: String) {
    ROASTER_DEFAULT("Roaster"),
    ORIGIN_COUNTRY("Origin Country"),
    REGION("Region"),
    VARIETY("Variety"),
    PROCESS("Process")
}

enum class BrewStopwatchMode {
    POUR_OVER,
    ESPRESSO
}

enum class StopwatchBrewType(
    val displayName: String,
    val isEspresso: Boolean,
    val defaultPourCount: Int
) {
    V60("V60", false, 3),
    SNAP("Snap", false, 3),
    CHEMEX("Chemex", false, 3),
    KALITA("Kalita Wave", false, 3),
    AEROPRESS("AeroPress", false, 2),
    BREW("BREW", false, 2),
    ESPRESSO("Espresso", true, 1)
}

data class PreparedPourStage(
    val stepNumber: Int,
    val label: String,
    val targetWaterMl: String,
    val elapsedMs: Long = 0L,
    val isCompleted: Boolean = false,
    val snapCount: Int = 0,
    val waitSec: Int = 0,
    val waitElapsedMs: Long = 0L
)

fun defaultPreparedPourStages(
    count: Int,
    existing: List<PreparedPourStage> = emptyList()
): List<PreparedPourStage> {
    val safeCount = count.coerceIn(1, 5)
    return (1..safeCount).map { step ->
        val prev = existing.getOrNull(step - 1)
        val defaultMl = when {
            safeCount == 1 -> "250"
            step == 1 -> "50"
            step == 2 -> "100"
            step == 3 -> "100"
            step == 4 -> "75"
            else -> "60"
        }
        PreparedPourStage(
            stepNumber = step,
            label = if (safeCount >= 2 && step == 1) "Bloom" else "Pour $step",
            targetWaterMl = prev?.targetWaterMl ?: defaultMl,
            elapsedMs = prev?.elapsedMs ?: 0L,
            isCompleted = prev?.isCompleted ?: false,
            snapCount = (prev?.snapCount ?: 0).coerceIn(0, 6),
            waitSec = (prev?.waitSec ?: 0).coerceIn(0, 600),
            waitElapsedMs = prev?.waitElapsedMs ?: 0L
        )
    }
}

data class PourOverSplit(
    val stepNumber: Int,
    val elapsedMs: Long,
    val stageDurationMs: Long,
    val pourGrams: Int? = null
)

data class EspressoShotRecord(
    val shotNumber: Int,
    val totalMs: Long,
    val firstDripMs: Long? = null,
    val doseGrams: String = "",
    val yieldGrams: String = "",
    val grindSize: String = "",
    val targetYieldGrams: String = yieldGrams,
    val ratio: String = "",
    val targetTimeSec: String = "",
    val waterPpm: String = "",
    val grinder: String = "",
    val coffeeKey: String = "",
    val coffeeName: String = "",
    val coffeeOrigin: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val id: Long = 0L,
    val excludedFromLearning: Boolean = false
)

sealed class StopwatchSaveFeedback {
    data class AddedRecipeToExistingCoffee(
        val message: String = "Coffee already in your log: added a new recipe",
        val coffeeId: String,
        val addedRecipeId: String,
        val coffeeBefore: CoffeeEntity
    ) : StopwatchSaveFeedback()

    data class InfoMessage(
        val message: String,
        val coffeeId: String? = null
    ) : StopwatchSaveFeedback()

    data class ShotDeleted(
        val shot: EspressoShotRecord,
        val restoreToSessionLog: Boolean,
        val message: String = "Deleted Shot #${shot.shotNumber}"
    ) : StopwatchSaveFeedback()
}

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
    val learnedFooterLine: String? = null
)

fun evaluateEspressoDialIn(
    state: BrewStopwatchState,
    learnedProfile: LearnedGrinderProfile? = null
): EspressoDialInEvaluation? {
    if (!state.brewType.isEspresso || state.isRunning || state.elapsedMs <= 0L) return null
    val actualSec = state.elapsedMs / 1000.0
    val targetSec = state.espressoTargetTimeSec.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 } ?: 28.0
    val dose = state.doseGrams.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
    val targetYield = state.espressoYieldGrams.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
    val actualYield = state.espressoActualYieldGrams.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 } ?: targetYield
    val grind = state.espressoGrindSize.trim()

    val diffSec = actualSec - targetSec
    val absDiffSec = kotlin.math.abs(diffSec)
    val timeStatus = when {
        absDiffSec <= 2.0 -> "On Target"
        diffSec < -2.0 -> "Too Fast"
        else -> "Too Slow"
    }

    val ratioText = CoffeeMatchingUtils.formatBrewRatio(dose, actualYield)
    val flowRateText = if (actualYield != null && actualSec >= 1.0) {
        String.format(java.util.Locale.US, "%.1f g/s", actualYield / actualSec)
    } else null

    val currentGrindNum = GrindTimeLearner.parseNumber(grind)
    val learnedSuggestion = if (learnedProfile?.secondsPerGrindUnit != null && currentGrindNum != null) {
        GrindTimeLearner.suggestGrindAdjustment(
            measuredTimeSec = actualSec,
            targetTimeSec = targetSec,
            currentGrind = currentGrindNum,
            profile = learnedProfile,
            toleranceSec = GrindTimeLearner.DEFAULT_TIME_TOLERANCE_SEC
        )
    } else null
    val noLearningHint = if (learnedSuggestion == null && learnedProfile?.secondsPerGrindUnit == null) {
        "Log 2 shots with different grind settings"
    } else null

    val primaryGrindLine = when {
        learnedSuggestion != null -> learnedSuggestion.summaryText
        absDiffSec <= 2.0 -> {
            if (grind.isNotBlank()) "Target met ✓ keep grind $grind" else "Target met ✓ keep current grind"
        }
        diffSec < 0.0 -> "Grind finer"
        else -> "Grind coarser"
    }

    val actualTimeStr = String.format(java.util.Locale.US, "%.1f", actualSec)
    val targetTimeStr = GrindTimeLearner.formatTimeRoundedWholeOrDecimal(targetSec)
    val expectedSuffix = if (learnedSuggestion != null && !learnedSuggestion.targetMet && kotlin.math.abs(learnedSuggestion.deltaGrind) >= 1e-6) {
        val expectedRounded = kotlin.math.round(learnedSuggestion.expectedTimeSec).toLong()
        " · expected ≈ $expectedRounded s"
    } else ""
    val verdictLine = when {
        diffSec < -2.0 -> "Too fast: $actualTimeStr s / $targetTimeStr s$expectedSuffix"
        diffSec > 2.0 -> "Too slow: $actualTimeStr s / $targetTimeStr s$expectedSuffix"
        else -> "Target met: $actualTimeStr s / $targetTimeStr s"
    }

    val metricsTokens = buildList {
        if (actualYield != null && targetYield != null) {
            add("${GrindTimeLearner.formatCompactDecimal(actualYield, 1)}/${GrindTimeLearner.formatCompactDecimal(targetYield, 1)}\u00A0g")
        } else if (actualYield != null) {
            add("${GrindTimeLearner.formatCompactDecimal(actualYield, 1)}\u00A0g")
        }
        if (dose != null && actualYield != null && dose > 0.0 && actualYield > 0.0) {
            val ratioRounded = GrindTimeLearner.formatCompactDecimal(actualYield / dose, 1)
            add("1:$ratioRounded")
        }
        if (actualYield != null && actualSec >= 1.0) {
            add(String.format(java.util.Locale.US, "%.1f\u00A0g/s", actualYield / actualSec))
        }
        state.espressoFirstDripMs?.let { preMs ->
            add(String.format(java.util.Locale.US, "pre\u00A0%.1f\u00A0s", preMs / 1000.0))
        }
    }

    val yieldTip: EspressoAdviceTip? = if (targetYield != null && actualYield != null) {
        val yieldDiff = actualYield - targetYield
        when {
            yieldDiff > 1.5 -> EspressoAdviceTip("Stop pump earlier to avoid yield overshoot.")
            yieldDiff < -1.5 -> EspressoAdviceTip("Pull slightly longer to reach target yield.")
            else -> null
        }
    } else null

    val preInfusionTip: EspressoAdviceTip? = state.espressoFirstDripMs?.let { preMs ->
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

    val isBalanced = absDiffSec <= 2.0 && (targetYield == null || actualYield == null || kotlin.math.abs(actualYield - targetYield) <= 1.5)
    val verdictTitle = when {
        isBalanced -> "KPI Target Met — Dialed In"
        diffSec < -2.0 -> "$timeStatus (-${String.format(java.util.Locale.US, "%.1fs", absDiffSec)}) · Grind Finer"
        diffSec > 2.0 -> "$timeStatus (+${String.format(java.util.Locale.US, "%.1fs", absDiffSec)}) · Grind Coarser"
        else -> "Adjust Yield Cutoff"
    }

    val summaryParts = buildList {
        add("Time ${String.format(java.util.Locale.US, "%.1fs", actualSec)} / ${String.format(java.util.Locale.US, "%.0fs", targetSec)} target")
        if (actualYield != null && targetYield != null) {
            add("Yield ${actualYield.toInt()}g / ${targetYield.toInt()}g")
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
        learnedFooterLine = learnedSuggestion?.confidenceText
    )
}

data class BrewStopwatchState(
    val mode: BrewStopwatchMode = BrewStopwatchMode.POUR_OVER,
    val brewType: StopwatchBrewType = StopwatchBrewType.V60,
    val isRunning: Boolean = false,
    val elapsedMs: Long = 0L,
    val pourCount: Int = 3,
    val preparedPours: List<PreparedPourStage> = defaultPreparedPourStages(3),
    val activePourIndex: Int = 0,
    val isWaitingBetweenPours: Boolean = false,
    val waitRemainingMs: Long = 0L,
    val waitTargetMs: Long = 0L,
    val waitFromPourIndex: Int? = null,
    val waitNextPourIndex: Int? = null,
    val pourSplits: List<PourOverSplit> = emptyList(),
    val espressoFirstDripMs: Long? = null,
    val espressoShots: List<EspressoShotRecord> = emptyList(),
    val shotHistory: List<EspressoShotRecord> = espressoShots,
    val doseGrams: String = "15",
    val targetWaterGrams: String = "250",
    val nextPourGrams: String = "50",
    val espressoYieldGrams: String = "36",
    val espressoTargetTimeSec: String = "28",
    val espressoGrindSize: String = "2.5",
    val espressoActualYieldGrams: String = "",
    val brewActualYieldMl: String = "",
    val waterPpm: String = "",
    val activeGrinder: String = "",
    val activeCoffeeKey: String = "",
    val activeCoffeeName: String = "",
    val espressoOrigin: String = "",
    val isDoseLocked: Boolean = false
) {
    val targetWaterSumMl: Int
        get() = preparedPours.sumOf {
            it.targetWaterMl.trim().replace(',', '.').toDoubleOrNull()?.toInt()?.coerceAtLeast(0) ?: 0
        }

    val currentStageElapsedMs: Long
        get() = preparedPours.getOrNull(activePourIndex)?.elapsedMs ?: 0L
}

enum class LensSide {
    SIDE_1,
    SIDE_2
}

enum class LensSideStatus {
    IDLE,
    QUEUED,
    ANALYZING,
    DONE,
    FAILED
}

data class LensSideScanState(
    val uri: Uri? = null,
    val status: LensSideStatus = LensSideStatus.IDLE,
    val page: OcrScanPage? = null,
    val errorMessage: String? = null
)

data class LensQueueState(
    val mode: LensMode = LensMode.ADD_NEW,
    val selectedCoffeeId: String? = null,
    val side1: LensSideScanState = LensSideScanState(),
    val side2: LensSideScanState = LensSideScanState(),
    val rawText: String = "",
    val parsedResult: ParsedLensResult = ParsedLensResult(),
    val scanStatusMessage: String? = null,
    val scanErrorDetail: String? = null,
    val isGeminiRunning: Boolean = false
) {
    val hasAnySideLoaded: Boolean
        get() = side1.uri != null || side2.uri != null
    val loadedSidesCount: Int
        get() = listOfNotNull(side1.uri, side2.uri).size
    val isScanningAny: Boolean
        get() = side1.status == LensSideStatus.QUEUED ||
            side1.status == LensSideStatus.ANALYZING ||
            side2.status == LensSideStatus.QUEUED ||
            side2.status == LensSideStatus.ANALYZING ||
            isGeminiRunning
}
