package com.example.ui

import com.example.data.local.entity.CoffeeEntity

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
    val excludedFromLearning: Boolean = false,
    val coffeeVariety: String = "",
    val coffeeProcess: String = "",
    val waterTemp: String = ""
)

data class BrewShotRecord(
    val brewNumber: Int,
    val brewMethod: String = "V60",
    val totalMs: Long,
    val doseGrams: String = "",
    val targetWaterMl: String = "",
    val actualYieldMl: String = "",
    val grindSize: String = "",
    val ratio: String = "",
    val pourCount: Int = 3,
    val pourStages: List<com.example.data.local.entity.BrewPourStageRecord> = emptyList(),
    val waterTemp: String = "",
    val waterPpm: String = "",
    val grinder: String = "",
    val coffeeKey: String = "",
    val coffeeName: String = "",
    val coffeeOrigin: String = "",
    val coffeeVariety: String = "",
    val coffeeProcess: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val id: Long = 0L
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

    data class BrewShotDeleted(
        val brew: BrewShotRecord,
        val restoreToSessionLog: Boolean,
        val message: String = "Deleted Brew #${brew.brewNumber}"
    ) : StopwatchSaveFeedback()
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
    val shotHistory: List<EspressoShotRecord> = emptyList(),
    val brewShots: List<BrewShotRecord> = emptyList(),
    val brewHistory: List<BrewShotRecord> = emptyList(),
    val doseGrams: String = "15",
    val targetWaterGrams: String = "250",
    val nextPourGrams: String = "50",
    val espressoYieldGrams: String = "36",
    val espressoTargetTimeSec: String = "28",
    val espressoGrindSize: String = "2.5",
    val espressoActualYieldGrams: String = "",
    val brewGrindSize: String = "",
    val brewActualYieldMl: String = "",
    val waterTemp: String = "",
    val waterPpm: String = "",
    val activeGrinder: String = "",
    val activeCoffeeKey: String = "",
    val activeCoffeeName: String = "",
    val espressoOrigin: String = "",
    val espressoVariety: String = "",
    val espressoProcess: String = "",
    val isDoseLocked: Boolean = false
) {
    val targetWaterSumMl: Int
        get() = preparedPours.sumOf {
            it.targetWaterMl.trim().replace(',', '.').toDoubleOrNull()?.toInt()?.coerceAtLeast(0) ?: 0
        }

    val currentStageElapsedMs: Long
        get() = preparedPours.getOrNull(activePourIndex)?.elapsedMs ?: 0L
}
