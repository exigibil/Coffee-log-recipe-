package com.example.data.espresso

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
    val excludedFromLearning: Boolean = false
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
    val confidence: ConfidenceLevel,
    val distinctGrindCount: Int = sampleCount
)

data class GrindSuggestion(
    val direction: GrindDirection,
    val deltaGrind: Double,
    val suggestedGrind: Double,
    val currentGrind: Double,
    val expectedTimeChangeSec: Double,
    val expectedTimeSec: Double,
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
