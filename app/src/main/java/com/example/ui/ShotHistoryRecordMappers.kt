package com.example.ui

import com.example.data.espresso.LearnerShot
import com.example.data.local.entity.BrewRecipeCodec
import com.example.data.local.entity.BrewShotHistoryEntity
import com.example.data.local.entity.EspressoShotHistoryEntity

internal fun EspressoShotRecord.toLearnerShot(): LearnerShot = LearnerShot(
    grindSetting = com.example.data.espresso.GrindTimeLearner.parseNumber(grindSize),
    timeSec = totalMs / 1000.0,
    doseGrams = com.example.data.espresso.GrindTimeLearner.parseNumber(doseGrams),
    yieldGrams = com.example.data.espresso.GrindTimeLearner.parseNumber(yieldGrams.ifBlank { targetYieldGrams }),
    targetTimeSec = com.example.data.espresso.GrindTimeLearner.parseNumber(targetTimeSec),
    timestamp = timestamp,
    coffeeKey = coffeeKey,
    grinder = grinder,
    coffeeOrigin = coffeeOrigin,
    excludedFromLearning = excludedFromLearning,
    coffeeName = coffeeName,
    coffeeVariety = coffeeVariety,
    coffeeProcess = coffeeProcess
)

internal fun EspressoShotRecord.toHistoryEntity(explicitId: Long = id.coerceAtLeast(0L)): EspressoShotHistoryEntity =
    EspressoShotHistoryEntity(
        id = explicitId,
        shotNumber = shotNumber,
        totalMs = totalMs,
        firstDripMs = firstDripMs,
        doseGrams = doseGrams,
        targetYieldGrams = targetYieldGrams,
        actualYieldGrams = yieldGrams,
        grindSize = grindSize,
        ratio = ratio,
        targetTimeSec = targetTimeSec,
        waterTemp = waterTemp,
        waterPpm = waterPpm,
        grinder = grinder,
        coffeeKey = coffeeKey,
        coffeeName = coffeeName,
        coffeeOrigin = coffeeOrigin,
        coffeeVariety = coffeeVariety,
        coffeeProcess = coffeeProcess,
        timestamp = timestamp,
        excludedFromLearning = excludedFromLearning
    )

internal fun BrewShotRecord.toHistoryEntity(explicitId: Long = id.coerceAtLeast(0L)): BrewShotHistoryEntity =
    BrewShotHistoryEntity(
        id = explicitId,
        brewNumber = brewNumber,
        brewMethod = brewMethod,
        totalMs = totalMs,
        doseGrams = doseGrams,
        targetWaterMl = targetWaterMl,
        actualYieldMl = actualYieldMl,
        grindSize = grindSize,
        ratio = ratio,
        pourCount = pourCount,
        pourStagesJson = BrewRecipeCodec.encodePourStages(pourStages),
        waterTemp = waterTemp,
        waterPpm = waterPpm,
        grinder = grinder,
        coffeeKey = coffeeKey,
        coffeeName = coffeeName,
        coffeeOrigin = coffeeOrigin,
        coffeeVariety = coffeeVariety,
        coffeeProcess = coffeeProcess,
        timestamp = timestamp
    )
