package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "espresso_shot_history")
data class EspressoShotHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val shotNumber: Int = 1,
    val totalMs: Long,
    val firstDripMs: Long? = null,
    val doseGrams: String = "",
    val targetYieldGrams: String = "",
    val actualYieldGrams: String = "",
    val grindSize: String = "",
    val ratio: String = "",
    val targetTimeSec: String = "",
    val waterTemp: String = "",
    val waterPpm: String = "",
    val grinder: String = "",
    val coffeeKey: String = "",
    val coffeeName: String = "",
    val coffeeOrigin: String = "",
    val coffeeVariety: String = "",
    val coffeeProcess: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val excludedFromLearning: Boolean = false
)
