package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "brew_shot_history")
data class BrewShotHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val brewNumber: Int = 1,
    val brewMethod: String = "V60",
    val totalMs: Long,
    val doseGrams: String = "",
    val targetWaterMl: String = "",
    val actualYieldMl: String = "",
    val grindSize: String = "",
    val ratio: String = "",
    val pourCount: Int = 3,
    val pourStagesJson: String = "",
    val waterTemp: String = "",
    val waterPpm: String = "",
    val grinder: String = "",
    val coffeeKey: String = "",
    val coffeeName: String = "",
    val coffeeOrigin: String = "",
    val coffeeVariety: String = "",
    val coffeeProcess: String = "",
    val timestamp: Long = System.currentTimeMillis()
)
