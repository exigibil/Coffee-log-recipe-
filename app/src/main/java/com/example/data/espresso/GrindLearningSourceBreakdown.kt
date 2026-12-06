package com.example.data.espresso

import com.example.data.local.entity.UserGrinderEntity
import kotlin.math.abs

internal data class GrindLearningSourceAnalysis(
    val activeEstimate: SessionSlopeEstimate?,
    val sessionEstimate: SessionSlopeEstimate?,
    val combinedEstimate: SessionSlopeEstimate?,
    val sessionShotCount: Int,
    val extraCommonHistoryCount: Int,
    val sessionLearningLine: String,
    val combinedLearningLine: String,
    val usedCombinedWithHistory: Boolean
)

internal object GrindLearningSourceBreakdown {
    fun analyze(
        sessionShots: List<LearnerShot>,
        historyShots: List<LearnerShot>,
        defaultGrinder: String,
        targetCoffeeKey: String,
        targetGrinder: String,
        configuredStep: Double,
        targetShot: LearnerShot,
        directionOverride: String = UserGrinderEntity.DIRECTION_AUTO
    ): GrindLearningSourceAnalysis {
        val sessionEstimate = GrindTimeLearner.computeSessionSlope(
            rawShots = sessionShots,
            defaultGrinder = defaultGrinder,
            targetCoffeeKey = targetCoffeeKey,
            targetGrinder = targetGrinder,
            grindStep = configuredStep,
            targetShot = targetShot,
            directionOverride = directionOverride
        )

        val resolvedTargetGrinderKey = GrindTimeLearner.resolveGrinderKey(targetGrinder, defaultGrinder)
        val sessionSignatures = sessionShots.map { shotSignature(it) }.toHashSet()
        val extraCommonHistory = mutableListOf<LearnerShot>()
        val matchedReasons = linkedSetOf<String>()

        for (hist in historyShots) {
            if (hist.excludedFromLearning) continue
            if (hist.grindSetting == null || !hist.grindSetting.isFinite()) continue
            if (!hist.timeSec.isFinite() ||
                hist.timeSec < GrindTimeLearner.MIN_TIME_SEC ||
                hist.timeSec > GrindTimeLearner.MAX_TIME_SEC
            ) {
                continue
            }
            if (shotSignature(hist) in sessionSignatures) continue
            if (GrindTimeLearner.resolveGrinderKey(hist.grinder, defaultGrinder) != resolvedTargetGrinderKey) continue

            val reason = commonPointReason(targetShot, hist) ?: continue
            extraCommonHistory.add(hist)
            matchedReasons.add(reason)
        }

        val combinedShots = if (extraCommonHistory.isNotEmpty()) {
            sessionShots + extraCommonHistory
        } else {
            emptyList()
        }
        val combinedEstimate = if (extraCommonHistory.isNotEmpty()) {
            GrindTimeLearner.computeSessionSlope(
                rawShots = combinedShots,
                defaultGrinder = defaultGrinder,
                targetCoffeeKey = targetCoffeeKey,
                targetGrinder = targetGrinder,
                grindStep = configuredStep,
                targetShot = targetShot,
                directionOverride = directionOverride
            )
        } else {
            null
        }

        val sessionUsable = sessionEstimate != null && !sessionEstimate.isMixedCoffeeFallback
        val combinedUsable = combinedEstimate != null && !combinedEstimate.isMixedCoffeeFallback
        val useCombined = when {
            combinedUsable && !sessionUsable -> true
            combinedUsable && sessionUsable &&
                combinedEstimate!!.sampleCount > sessionEstimate!!.sampleCount -> true
            else -> false
        }
        val activeEstimate = when {
            useCombined -> combinedEstimate
            sessionEstimate != null -> sessionEstimate
            else -> combinedEstimate
        }

        val displayStep = configuredStep.takeIf { it > 0.0 }
            ?: activeEstimate?.observedGrindStep?.takeIf { it > 0.0 }
            ?: UserGrinderEntity.DEFAULT_STEP_SIZE

        val eligibleSessionCount = sessionShots.count { !it.excludedFromLearning && it.grindSetting != null }
        val sessionLearningLine = if (sessionEstimate != null) {
            val sWord = if (sessionEstimate.sampleCount == 1) "shot" else "shots"
            val slopeStr = GrindTimeLearner.formatSlopeDisplay(sessionEstimate.slopeSecondsPerUnit, displayStep)
            "1. Session shots: ${sessionEstimate.sampleCount} $sWord ($slopeStr)"
        } else {
            val sWord = if (eligibleSessionCount == 1) "shot" else "shots"
            "1. Session shots: $eligibleSessionCount $sWord (needs ≥ 2 distinct grinds)"
        }

        val reasonText = matchedReasons.joinToString(", ").ifBlank { "common points" }
        val combinedLearningLine = when {
            extraCommonHistory.isEmpty() ->
                "2. Session + history (common points): no past history shots share common points"
            combinedEstimate != null -> {
                val cWord = if (combinedEstimate.sampleCount == 1) "shot" else "shots"
                val hWord = if (extraCommonHistory.size == 1) "history shot" else "history shots"
                val slopeStr = GrindTimeLearner.formatSlopeDisplay(combinedEstimate.slopeSecondsPerUnit, displayStep)
                "2. Session + history ($reasonText): ${combinedEstimate.sampleCount} $cWord (+${extraCommonHistory.size} $hWord · $slopeStr)"
            }
            else -> {
                val hWord = if (extraCommonHistory.size == 1) "history shot" else "history shots"
                "2. Session + history ($reasonText): +${extraCommonHistory.size} $hWord found (needs consistent slope)"
            }
        }

        return GrindLearningSourceAnalysis(
            activeEstimate = activeEstimate,
            sessionEstimate = sessionEstimate,
            combinedEstimate = combinedEstimate,
            sessionShotCount = eligibleSessionCount,
            extraCommonHistoryCount = extraCommonHistory.size,
            sessionLearningLine = sessionLearningLine,
            combinedLearningLine = combinedLearningLine,
            usedCombinedWithHistory = useCombined
        )
    }

    private fun commonPointReason(target: LearnerShot, candidate: LearnerShot): String? {
        val targetDose = target.doseGrams?.takeIf { it.isFinite() && it > 0.0 }
        val candDose = candidate.doseGrams?.takeIf { it.isFinite() && it > 0.0 }
        val doseCompatible = targetDose == null || candDose == null ||
            abs(targetDose - candDose) <= GrindTimeLearner.MAX_DOSE_DIFF_GRAMS + 1e-9
        if (!doseCompatible) return null

        if (ShotCoffeeIdentityMatcher.hasCoffeeIdentity(target) &&
            ShotCoffeeIdentityMatcher.hasCoffeeIdentity(candidate)
        ) {
            if (ShotCoffeeIdentityMatcher.shotsMatchCoffee(target, candidate)) {
                return "same coffee"
            }
            val tOrigin = ShotCoffeeIdentityMatcher.normalizeToken(target.coffeeOrigin)
            val cOrigin = ShotCoffeeIdentityMatcher.normalizeToken(candidate.coffeeOrigin)
            if (tOrigin.isNotEmpty() && tOrigin == cOrigin) {
                return "same origin"
            }
            val tVariety = ShotCoffeeIdentityMatcher.normalizeToken(target.coffeeVariety)
            val cVariety = ShotCoffeeIdentityMatcher.normalizeToken(candidate.coffeeVariety)
            if (tVariety.isNotEmpty() && tVariety == cVariety) {
                return "same variety"
            }
            val tProcess = ShotCoffeeIdentityMatcher.normalizeToken(target.coffeeProcess)
            val cProcess = ShotCoffeeIdentityMatcher.normalizeToken(candidate.coffeeProcess)
            if (tProcess.isNotEmpty() && tProcess == cProcess) {
                return "same process"
            }
            return null
        }

        if (targetDose != null && candDose != null &&
            abs(targetDose - candDose) <= GrindTimeLearner.MAX_DOSE_DIFF_GRAMS + 1e-9
        ) {
            return "same grinder & dose"
        }
        return null
    }

    private fun shotSignature(shot: LearnerShot): String {
        val g = shot.grindSetting?.let { String.format(java.util.Locale.US, "%.4f", it) }.orEmpty()
        val t = String.format(java.util.Locale.US, "%.2f", shot.timeSec)
        val d = shot.doseGrams?.let { String.format(java.util.Locale.US, "%.2f", it) }.orEmpty()
        return "${shot.timestamp}|$g|$t|$d|${GrindTimeLearner.normalizeKey(shot.grinder)}"
    }
}
