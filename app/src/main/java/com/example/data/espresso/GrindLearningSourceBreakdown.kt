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

        val displayStep = configuredStep.takeIf { it > 0.0 }
            ?: sessionEstimate?.observedGrindStep?.takeIf { it > 0.0 }
            ?: combinedEstimate?.observedGrindStep?.takeIf { it > 0.0 }
            ?: UserGrinderEntity.DEFAULT_STEP_SIZE

        val sessionUsable = sessionEstimate != null && !sessionEstimate.isMixedCoffeeFallback
        val combinedUsable = combinedEstimate != null && !combinedEstimate.isMixedCoffeeFallback
        val historyConfirmedTrend = sessionUsable &&
            combinedUsable &&
            combinedEstimate!!.sampleCount > sessionEstimate!!.sampleCount &&
            "same coffee" in matchedReasons &&
            doesHistoryConfirmSessionTrend(
                sessionShots = sessionShots,
                extraHistory = extraCommonHistory,
                sessionEstimate = sessionEstimate,
                combinedEstimate = combinedEstimate,
                defaultGrinder = defaultGrinder,
                targetCoffeeKey = targetCoffeeKey,
                targetGrinder = targetGrinder,
                configuredStep = configuredStep,
                targetShot = targetShot,
                displayStep = displayStep,
                directionOverride = directionOverride
            )
        val useCombined = when {
            combinedUsable && !sessionUsable -> true
            historyConfirmedTrend -> true
            else -> false
        }
        val activeEstimate = when {
            useCombined -> combinedEstimate
            sessionEstimate != null -> sessionEstimate
            else -> combinedEstimate
        }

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
            sessionUsable && !historyConfirmedTrend -> {
                val hWord = if (extraCommonHistory.size == 1) "history shot" else "history shots"
                "2. Session + history ($reasonText): differs from active shots (+${extraCommonHistory.size} $hWord — using active shots)"
            }
            combinedEstimate != null -> {
                val cWord = if (combinedEstimate.sampleCount == 1) "shot" else "shots"
                val hWord = if (extraCommonHistory.size == 1) "history shot" else "history shots"
                val slopeStr = GrindTimeLearner.formatSlopeDisplay(combinedEstimate.slopeSecondsPerUnit, displayStep)
                val trendSuffix = if (historyConfirmedTrend) ", trend match" else ""
                "2. Session + history ($reasonText$trendSuffix): ${combinedEstimate.sampleCount} $cWord (+${extraCommonHistory.size} $hWord · $slopeStr)"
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

    private fun doesHistoryConfirmSessionTrend(
        sessionShots: List<LearnerShot>,
        extraHistory: List<LearnerShot>,
        sessionEstimate: SessionSlopeEstimate,
        combinedEstimate: SessionSlopeEstimate,
        defaultGrinder: String,
        targetCoffeeKey: String,
        targetGrinder: String,
        configuredStep: Double,
        targetShot: LearnerShot,
        displayStep: Double,
        directionOverride: String
    ): Boolean {
        val sessionSlope = sessionEstimate.slopeSecondsPerUnit
        val combinedSlope = combinedEstimate.slopeSecondsPerUnit
        if (!sessionSlope.isFinite() || !combinedSlope.isFinite() || abs(sessionSlope) < 1e-6) return false
        if ((sessionSlope > 0.0) != (combinedSlope > 0.0)) return false

        val combinedRatio = abs(combinedSlope) / abs(sessionSlope)
        if (combinedRatio < 0.65 || combinedRatio > 1.55) return false

        val sameCoffeeHistory = if (ShotCoffeeIdentityMatcher.hasCoffeeIdentity(targetShot)) {
            extraHistory.filter { ShotCoffeeIdentityMatcher.shotsMatchCoffee(targetShot, it) }
        } else {
            extraHistory
        }
        if (sameCoffeeHistory.isEmpty()) return false

        val historyOnlyEstimate = GrindTimeLearner.computeSessionSlope(
            rawShots = sameCoffeeHistory,
            defaultGrinder = defaultGrinder,
            targetCoffeeKey = targetCoffeeKey,
            targetGrinder = targetGrinder,
            grindStep = configuredStep,
            targetShot = null,
            directionOverride = directionOverride
        )
        if (historyOnlyEstimate != null && !historyOnlyEstimate.isMixedCoffeeFallback) {
            val histSlope = historyOnlyEstimate.slopeSecondsPerUnit
            if ((histSlope > 0.0) != (sessionSlope > 0.0)) return false
            val histRatio = abs(histSlope) / abs(sessionSlope)
            if (histRatio < 0.55 || histRatio > 1.80) return false
        }

        val validSessionShots = GrindTimeLearner.filterSessionShots(
            if (ShotCoffeeIdentityMatcher.hasCoffeeIdentity(targetShot)) {
                sessionShots.filter { ShotCoffeeIdentityMatcher.shotsMatchCoffee(targetShot, it) }
            } else {
                sessionShots
            }
        ).filter { it.grindSetting != null }
        val anchor = validSessionShots.maxByOrNull { it.timestamp } ?: return false
        val anchorGrind = anchor.grindSetting ?: return false
        val anchorTime = anchor.timeSec

        val nearbyWindow = maxOf(1.0, displayStep * 4.0)
        val residuals = sameCoffeeHistory.mapNotNull { h ->
            val hg = h.grindSetting ?: return@mapNotNull null
            val closeToSession = validSessionShots.any { s ->
                val sg = s.grindSetting ?: return@any false
                abs(hg - sg) <= nearbyWindow + 1e-6
            }
            if (!closeToSession) return@mapNotNull null
            val predictedTime = anchorTime + sessionSlope * (hg - anchorGrind)
            abs(h.timeSec - predictedTime)
        }.sorted()

        if (residuals.isNotEmpty()) {
            val mid = residuals.size / 2
            val medianResidual = if (residuals.size % 2 == 1) residuals[mid] else (residuals[mid - 1] + residuals[mid]) / 2.0
            if (medianResidual > 3.5) return false
        }

        return true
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
