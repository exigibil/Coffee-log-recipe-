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
    val grindStep: Double = 0.0,
    val minGrind: Double = 0.0,
    val lastUpdated: Long = System.currentTimeMillis(),
    val baseSecondsPerGrindUnit: Double? = null,
    val baseSampleCount: Int = 0,
    val activeSessionKey: String = "",
    val activeSessionLastTimestamp: Long = 0L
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
    activeSessionLastTimestamp = activeSessionLastTimestamp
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
    activeSessionLastTimestamp = activeSessionLastTimestamp
)
