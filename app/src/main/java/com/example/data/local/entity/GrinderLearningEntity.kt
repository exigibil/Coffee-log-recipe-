package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.espresso.LearnedGrinderProfile

@Entity(tableName = "grinder_learning")
data class GrinderLearningEntity(
    @PrimaryKey
    val grinderKey: String,
    val grinderName: String = "",
    val secondsPerGrindUnit: Double? = null,
    val sampleCount: Int = 0,
    val grindStep: Double = UserGrinderEntity.DEFAULT_STEP_SIZE,
    val minGrind: Double = UserGrinderEntity.DEFAULT_MIN_GRIND,
    val lastUpdated: Long = System.currentTimeMillis(),
    val baseSecondsPerGrindUnit: Double? = null,
    val baseSampleCount: Int = 0,
    val activeSessionKey: String = "",
    val activeSessionLastTimestamp: Long = 0L,
    val linesBetweenWholeNumbers: Int = UserGrinderEntity.DEFAULT_LINES_BETWEEN_WHOLE,
    val numbersPerTurn: Int = UserGrinderEntity.DEFAULT_WHEEL_STEPS,
    val maxGrind: Double = UserGrinderEntity.DEFAULT_MAX_GRIND,
    val directionOverride: String = UserGrinderEntity.DIRECTION_AUTO,
    val grinderType: String = UserGrinderEntity.GRINDER_TYPE_ORIGINAL,
    val grinderUpgrade: String = "",
    val zeroPointOffset: Double = 0.0
)

fun GrinderLearningEntity.toDomain(): LearnedGrinderProfile = LearnedGrinderProfile(
    grinderKey = grinderKey,
    grinderName = grinderName,
    secondsPerGrindUnit = secondsPerGrindUnit,
    sampleCount = sampleCount,
    lastUpdated = lastUpdated,
    grindStep = grindStep,
    minGrind = minGrind,
    baseSecondsPerGrindUnit = baseSecondsPerGrindUnit,
    baseSampleCount = baseSampleCount,
    activeSessionKey = activeSessionKey,
    activeSessionLastTimestamp = activeSessionLastTimestamp,
    maxGrind = maxGrind,
    linesBetweenWholeNumbers = linesBetweenWholeNumbers,
    numbersPerTurn = numbersPerTurn,
    directionOverride = directionOverride,
    grinderType = grinderType,
    grinderUpgrade = grinderUpgrade,
    zeroPointOffset = zeroPointOffset
)

fun LearnedGrinderProfile.toEntity(): GrinderLearningEntity = GrinderLearningEntity(
    grinderKey = grinderKey,
    grinderName = grinderName,
    secondsPerGrindUnit = secondsPerGrindUnit,
    sampleCount = sampleCount,
    grindStep = grindStep,
    minGrind = minGrind,
    lastUpdated = lastUpdated,
    baseSecondsPerGrindUnit = baseSecondsPerGrindUnit,
    baseSampleCount = baseSampleCount,
    activeSessionKey = activeSessionKey,
    activeSessionLastTimestamp = activeSessionLastTimestamp,
    linesBetweenWholeNumbers = linesBetweenWholeNumbers,
    numbersPerTurn = numbersPerTurn,
    maxGrind = maxGrind ?: UserGrinderEntity.DEFAULT_MAX_GRIND,
    directionOverride = directionOverride,
    grinderType = grinderType,
    grinderUpgrade = grinderUpgrade,
    zeroPointOffset = zeroPointOffset
)
