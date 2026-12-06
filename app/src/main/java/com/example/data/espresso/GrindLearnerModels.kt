package com.example.data.espresso

import com.example.data.local.entity.UserGrinderEntity
import kotlin.math.abs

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
    val grinder: String = "",
    val coffeeOrigin: String = "",
    val excludedFromLearning: Boolean = false,
    val coffeeName: String = "",
    val coffeeVariety: String = "",
    val coffeeProcess: String = ""
)

data class LearnedGrinderProfile(
    val grinderKey: String,
    val grinderName: String,
    val secondsPerGrindUnit: Double?,
    val sampleCount: Int,
    val lastUpdated: Long,
    val grindStep: Double = UserGrinderEntity.DEFAULT_STEP_SIZE,
    val minGrind: Double = UserGrinderEntity.DEFAULT_MIN_GRIND,
    val baseSecondsPerGrindUnit: Double? = null,
    val baseSampleCount: Int = 0,
    val activeSessionKey: String = "",
    val activeSessionLastTimestamp: Long = 0L,
    val maxGrind: Double? = UserGrinderEntity.DEFAULT_MAX_GRIND,
    val linesBetweenWholeNumbers: Int = UserGrinderEntity.DEFAULT_LINES_BETWEEN_WHOLE,
    val numbersPerTurn: Int = UserGrinderEntity.DEFAULT_WHEEL_STEPS,
    val directionOverride: String = UserGrinderEntity.DIRECTION_AUTO,
    val grinderType: String = UserGrinderEntity.GRINDER_TYPE_ORIGINAL,
    val grinderUpgrade: String = "",
    val zeroPointOffset: Double = 0.0
) {
    val isBurrUpgraded: Boolean
        get() = grinderType.equals(UserGrinderEntity.GRINDER_TYPE_UPGRADE, ignoreCase = true) ||
            grinderType.equals(UserGrinderEntity.GRINDER_TYPE_OTHER, ignoreCase = true)

    val effectiveZeroPointOffset: Double
        get() = if (isBurrUpgraded && zeroPointOffset.isFinite()) zeroPointOffset else 0.0

    val effectiveMinGrind: Double
        get() = if (effectiveZeroPointOffset > minGrind) effectiveZeroPointOffset else minGrind

    fun effectiveSlope(rawSlope: Double): Double = when (directionOverride) {
        UserGrinderEntity.DIRECTION_HIGHER_COARSER -> -abs(rawSlope)
        UserGrinderEntity.DIRECTION_HIGHER_FINER -> abs(rawSlope)
        else -> rawSlope
    }
}

data class SessionSlopeEstimate(
    val slopeSecondsPerUnit: Double,
    val sampleCount: Int,
    val observedGrindStep: Double,
    val isConsistent: Boolean,
    val confidence: ConfidenceLevel,
    val distinctGrindCount: Int = sampleCount,
    val isMixedCoffeeFallback: Boolean = false
)

data class GrindSuggestion(
    val direction: GrindDirection,
    val deltaGrind: Double,
    val suggestedGrind: Double,
    val currentGrind: Double,
    val expectedTimeChangeSec: Double,
    val expectedTimeSec: Double?,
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
    val copyLogText: String,
    val effectiveTimeSec: Double = measuredTimeSec,
    val neededTimeChangeSec: Double = targetTimeSec - effectiveTimeSec,
    val clicks: Int = 0,
    val isCapped: Boolean = false,
    val capNoticeText: String? = null,
    val yieldScalingApplied: Boolean = false,
    val clickStep: Double = UserGrinderEntity.DEFAULT_STEP_SIZE,
    val wheelDisplayText: String? = null,
    val isMixedCoffeeFallback: Boolean = false,
    val clickCount: Double = clicks.toDouble(),
    val clicksDisplayText: String = clicks.toString(),
    val stepTimeImpactSec: Double = abs(secondsPerGrindUnit) * clickStep,
    val halfStepTimeImpactSec: Double = stepTimeImpactSec * 0.5,
    val sessionLearningLine: String? = null,
    val combinedLearningLine: String? = null
)
