package com.example.ui

import com.example.data.espresso.GrindTimeLearner
import com.example.data.local.entity.BrewPourStageRecord
import com.example.data.repository.BrewShotHistoryRepository
import com.example.data.repository.CoffeeMatchingUtils
import com.example.util.TempDisplayUnit
import com.example.util.TempUnitHelper
import com.example.util.WaterPpmHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicLong

internal class CoffeeBrewHistoryController(
    private val env: CoffeeVmEnv,
    val brewHistoryRepository: BrewShotHistoryRepository,
    private val ticker: CoffeeStopwatchTicker
) {
    private val brewHistoryMutex = Mutex()
    private val brewHistoryResetGen = AtomicLong(0L)

    fun recordBrewShot() {
        val elapsed = ticker.currentElapsedStopwatchMs()
        if (elapsed <= 0L) return
        val snapshotBeforePause = env.stopwatchState.value
        if (snapshotBeforePause.brewType.isEspresso) return
        if (snapshotBeforePause.isRunning) {
            ticker.toggleStopwatchRunning()
        }
        val st = env.stopwatchState.value
        val isSnap = st.brewType == StopwatchBrewType.SNAP
        val stages = st.preparedPours.mapIndexed { idx, stage ->
            val sec = ((stage.elapsedMs + 500L) / 1000L).toInt().coerceAtLeast(0)
            val waitSec = if (idx < st.preparedPours.lastIndex) stage.waitSec.coerceIn(0, 600) else 0
            BrewPourStageRecord(
                stepNumber = stage.stepNumber,
                label = stage.label,
                waterMl = stage.targetWaterMl.trim(),
                timeSec = sec,
                snaps = if (isSnap && stage.snapCount > 0) stage.snapCount.coerceIn(0, 6) else null,
                waitSec = waitSec
            )
        }
        val dose = st.doseGrams.trim()
        val targetWaterStr = st.targetWaterSumMl.takeIf { it > 0 }?.toString()
            ?: st.targetWaterGrams.trim()
        val actualYield = st.brewActualYieldMl.trim()
        val effectiveYield = actualYield.ifBlank { targetWaterStr }
        val ratio = CoffeeMatchingUtils.formatBrewRatio(dose, effectiveYield).orEmpty()
        val now = System.currentTimeMillis()
        val nextNumber = (st.brewShots.maxOfOrNull { it.brewNumber } ?: 0) + 1
        val ppm = WaterPpmHelper.normalizeForStorage(st.waterPpm)
        val rawTemp = st.waterTemp.trim()
        val normalizedTemp = if (rawTemp.isBlank()) {
            ""
        } else {
            TempUnitHelper.parseNumericCelsius(rawTemp)?.let { TempUnitHelper.formatCelsiusStorage(it) } ?: rawTemp
        }
        val resolvedGrinder = GrindTimeLearner.resolveGrinderName(
            st.activeGrinder,
            env.equipmentState.value.preferredGrinder
        )

        val immediateRecord = BrewShotRecord(
            brewNumber = nextNumber,
            brewMethod = st.brewType.displayName,
            totalMs = elapsed,
            doseGrams = dose,
            targetWaterMl = targetWaterStr,
            actualYieldMl = actualYield,
            grindSize = st.brewGrindSize.trim(),
            ratio = ratio,
            pourCount = st.pourCount,
            pourStages = stages,
            waterTemp = normalizedTemp,
            waterPpm = ppm,
            grinder = resolvedGrinder,
            coffeeKey = st.activeCoffeeKey.trim(),
            coffeeName = st.activeCoffeeName.trim(),
            coffeeOrigin = st.espressoOrigin.trim(),
            coffeeVariety = st.espressoVariety.trim(),
            coffeeProcess = st.espressoProcess.trim(),
            timestamp = now
        )

        env.stopwatchState.update { cur ->
            val max = BrewShotHistoryRepository.MAX_BREW_HISTORY_COUNT
            cur.copy(
                elapsedMs = elapsed,
                brewShots = (listOf(immediateRecord) + cur.brewShots).take(max),
                brewHistory = (listOf(immediateRecord) + cur.brewHistory).take(max)
            )
        }

        val genAtCapture = brewHistoryResetGen.get()
        env.scope.launch(Dispatchers.IO) {
            brewHistoryMutex.withLock {
                if (brewHistoryResetGen.get() != genAtCapture) return@withLock
                val insertedId = brewHistoryRepository.recordBrew(
                    immediateRecord.toHistoryEntity(explicitId = 0L),
                    maxCount = BrewShotHistoryRepository.MAX_BREW_HISTORY_COUNT
                )
                env.stopwatchState.update { cur ->
                    cur.copy(
                        brewShots = cur.brewShots.map { rec ->
                            if (rec.id == 0L && rec.brewNumber == nextNumber && rec.timestamp == now) {
                                rec.copy(id = insertedId)
                            } else rec
                        },
                        brewHistory = cur.brewHistory.map { rec ->
                            if (rec.id == 0L && rec.brewNumber == nextNumber && rec.timestamp == now) {
                                rec.copy(id = insertedId)
                            } else rec
                        }
                    )
                }
            }
        }
    }

    fun deleteBrewShot(brewId: Long, fallbackBrewNumber: Int = -1) {
        val stateSnapshot = env.stopwatchState.value
        fun matches(rec: BrewShotRecord): Boolean =
            (brewId > 0L && rec.id == brewId) || (brewId <= 0L && rec.brewNumber == fallbackBrewNumber)

        val targetBrew = stateSnapshot.brewShots.firstOrNull(::matches)
            ?: stateSnapshot.brewHistory.firstOrNull(::matches)
        val wasInSession = stateSnapshot.brewShots.any(::matches)

        env.stopwatchState.update { cur ->
            cur.copy(
                brewShots = cur.brewShots.filterNot(::matches),
                brewHistory = cur.brewHistory.filterNot(::matches)
            )
        }
        if (targetBrew != null) {
            env.stopwatchFeedback.tryEmit(
                StopwatchSaveFeedback.BrewShotDeleted(brew = targetBrew, restoreToSessionLog = wasInSession)
            )
        }

        val genAtCapture = brewHistoryResetGen.get()
        env.scope.launch(Dispatchers.IO) {
            brewHistoryMutex.withLock {
                if (brewHistoryResetGen.get() != genAtCapture) return@withLock
                brewHistoryRepository.deleteBrew(brewId, fallbackBrewNumber)
            }
        }
    }

    fun undoDeleteBrewShot(brew: BrewShotRecord, restoreToSessionLog: Boolean) {
        if (restoreToSessionLog) {
            env.stopwatchState.update { cur ->
                val exists = cur.brewShots.any {
                    it.brewNumber == brew.brewNumber && it.timestamp == brew.timestamp
                }
                if (exists) cur else {
                    cur.copy(brewShots = (listOf(brew) + cur.brewShots).sortedByDescending { it.timestamp })
                }
            }
        }
        val genAtCapture = brewHistoryResetGen.get()
        env.scope.launch(Dispatchers.IO) {
            brewHistoryMutex.withLock {
                if (brewHistoryResetGen.get() != genAtCapture) return@withLock
                val insertedId = brewHistoryRepository.recordBrew(
                    brew.toHistoryEntity(explicitId = 0L),
                    maxCount = BrewShotHistoryRepository.MAX_BREW_HISTORY_COUNT
                )
                if (restoreToSessionLog) {
                    env.stopwatchState.update { cur ->
                        cur.copy(
                            brewShots = cur.brewShots.map { rec ->
                                if (rec.brewNumber == brew.brewNumber && rec.timestamp == brew.timestamp) {
                                    rec.copy(id = insertedId)
                                } else rec
                            }
                        )
                    }
                }
            }
        }
    }

    fun resetBrewShots() {
        env.stopwatchState.update { it.copy(brewShots = emptyList()) }
    }

    fun clearBrewShotHistory() {
        brewHistoryResetGen.incrementAndGet()
        env.stopwatchState.update { it.copy(brewShots = emptyList(), brewHistory = emptyList()) }
        env.scope.launch(Dispatchers.IO) {
            brewHistoryMutex.withLock {
                brewHistoryRepository.clearHistory()
            }
        }
    }

    fun loadStopwatchFromBrewHistory(brew: BrewShotRecord) {
        val loadedTotalMs = brew.totalMs.coerceAtLeast(0L)
        val resolvedType = StopwatchBrewType.entries.firstOrNull {
            !it.isEspresso && (
                it.displayName.equals(brew.brewMethod, ignoreCase = true) ||
                    it.name.equals(brew.brewMethod, ignoreCase = true)
                )
        } ?: StopwatchBrewType.V60

        val restoredPours = if (brew.pourStages.isNotEmpty()) {
            brew.pourStages.take(5).mapIndexed { idx, stage ->
                PreparedPourStage(
                    stepNumber = if (stage.stepNumber > 0) stage.stepNumber else idx + 1,
                    label = stage.label.ifBlank {
                        if (brew.pourStages.size >= 2 && idx == 0) "Bloom" else "Pour ${idx + 1}"
                    },
                    targetWaterMl = stage.waterMl,
                    elapsedMs = stage.timeSec.coerceAtLeast(0) * 1000L,
                    isCompleted = stage.timeSec > 0,
                    snapCount = (stage.snaps ?: 0).coerceIn(0, 6),
                    waitSec = stage.waitSec.coerceIn(0, 600),
                    waitElapsedMs = 0L
                )
            }
        } else {
            defaultPreparedPourStages(brew.pourCount.coerceIn(1, 5))
        }

        var cumulativeMs = 0L
        val rebuiltSplits = restoredPours.filter { it.isCompleted }.map { stg ->
            cumulativeMs += stg.elapsedMs
            PourOverSplit(
                stepNumber = stg.stepNumber,
                elapsedMs = cumulativeMs,
                stageDurationMs = stg.elapsedMs,
                pourGrams = stg.targetWaterMl.trim().replace(',', '.').toDoubleOrNull()?.toInt()
            )
        }
        val summedWater = restoredPours.sumOf {
            it.targetWaterMl.trim().replace(',', '.').toDoubleOrNull()?.toInt()?.coerceAtLeast(0) ?: 0
        }
        ticker.resetAnchorsForLoadedBrew(restoredPours.firstOrNull()?.elapsedMs ?: 0L)

        env.stopwatchState.update { st ->
            st.copy(
                mode = BrewStopwatchMode.POUR_OVER,
                brewType = resolvedType,
                isRunning = false,
                elapsedMs = loadedTotalMs,
                pourCount = restoredPours.size,
                preparedPours = restoredPours,
                activePourIndex = 0,
                isWaitingBetweenPours = false,
                waitRemainingMs = 0L,
                waitTargetMs = 0L,
                waitFromPourIndex = null,
                waitNextPourIndex = null,
                pourSplits = rebuiltSplits,
                doseGrams = brew.doseGrams.trim().ifBlank { st.doseGrams },
                targetWaterGrams = brew.targetWaterMl.trim().ifBlank { summedWater.toString() },
                brewActualYieldMl = brew.actualYieldMl.trim(),
                brewGrindSize = brew.grindSize.trim().ifBlank { st.brewGrindSize },
                waterTemp = TempUnitHelper.formatEditableValue(brew.waterTemp, TempDisplayUnit.CELSIUS),
                waterPpm = brew.waterPpm.trim(),
                activeGrinder = brew.grinder.ifBlank { st.activeGrinder },
                activeCoffeeKey = brew.coffeeKey.ifBlank { st.activeCoffeeKey },
                activeCoffeeName = brew.coffeeName.ifBlank { st.activeCoffeeName },
                espressoOrigin = brew.coffeeOrigin.trim(),
                espressoVariety = brew.coffeeVariety.trim(),
                espressoProcess = brew.coffeeProcess.trim()
            ).also { updated ->
                StopwatchConfigPrefs.saveAllFromState(env.prefs, updated)
            }
        }
    }
}
