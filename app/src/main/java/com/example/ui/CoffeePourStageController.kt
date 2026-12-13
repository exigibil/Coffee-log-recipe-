package com.example.ui

import com.example.util.WaterPpmHelper
import kotlinx.coroutines.flow.update

internal class CoffeePourStageController(
    private val env: CoffeeVmEnv,
    private val ticker: CoffeeStopwatchTicker
) {
    fun setStopwatchBrewType(brewType: StopwatchBrewType) {
        val nextMode = if (brewType.isEspresso) BrewStopwatchMode.ESPRESSO else BrewStopwatchMode.POUR_OVER
        val wasRunning = env.stopwatchState.value.isRunning
        if (wasRunning && env.stopwatchState.value.mode != nextMode) {
            ticker.toggleStopwatchRunning()
        }
        StopwatchConfigPrefs.saveBrewType(env.prefs, brewType)
        env.stopwatchState.update { state ->
            if (state.brewType == brewType) state
            else {
                val crossingMode = state.brewType.isEspresso != brewType.isEspresso
                if (crossingMode) {
                    StopwatchConfigPrefs.saveDose(env.prefs, state.brewType.isEspresso, state.doseGrams)
                    StopwatchConfigPrefs.saveWaterTemp(env.prefs, state.brewType.isEspresso, state.waterTemp)
                }
                val nextDose = if (crossingMode) {
                    StopwatchConfigPrefs.loadDoseForMode(env.prefs, brewType.isEspresso)
                } else state.doseGrams
                val nextTemp = if (crossingMode) {
                    StopwatchConfigPrefs.loadTempForMode(env.prefs, brewType.isEspresso)
                } else state.waterTemp
                val hasElapsed = state.elapsedMs > 0L ||
                    state.preparedPours.any { it.elapsedMs > 0L || it.waitElapsedMs > 0L || it.isCompleted }
                val updatedPourCount = if (!brewType.isEspresso && !hasElapsed && state.pourCount == state.brewType.defaultPourCount) {
                    brewType.defaultPourCount
                } else state.pourCount
                val updatedPours = if (updatedPourCount != state.pourCount) {
                    defaultPreparedPourStages(updatedPourCount, state.preparedPours)
                } else state.preparedPours
                val summedWater = updatedPours.sumOf {
                    it.targetWaterMl.trim().replace(',', '.').toDoubleOrNull()?.toInt()?.coerceAtLeast(0) ?: 0
                }
                state.copy(
                    mode = nextMode,
                    brewType = brewType,
                    pourCount = updatedPourCount,
                    preparedPours = updatedPours,
                    activePourIndex = state.activePourIndex.coerceIn(0, (updatedPours.size - 1).coerceAtLeast(0)),
                    doseGrams = nextDose,
                    waterTemp = nextTemp,
                    targetWaterGrams = if (!brewType.isEspresso) summedWater.toString() else state.targetWaterGrams
                )
            }
        }
    }

    fun setStopwatchMode(mode: BrewStopwatchMode) {
        val currentType = env.stopwatchState.value.brewType
        val targetType = when {
            mode == BrewStopwatchMode.ESPRESSO -> StopwatchBrewType.ESPRESSO
            currentType.isEspresso -> StopwatchBrewType.V60
            else -> currentType
        }
        setStopwatchBrewType(targetType)
    }

    fun setPourCount(count: Int) {
        val clamped = count.coerceIn(1, 5)
        env.stopwatchState.update { state ->
            val updatedPours = defaultPreparedPourStages(clamped, state.preparedPours)
            val newIdx = state.activePourIndex.coerceIn(0, updatedPours.size - 1)
            val newSum = updatedPours.sumOf {
                it.targetWaterMl.trim().replace(',', '.').toDoubleOrNull()?.toInt()?.coerceAtLeast(0) ?: 0
            }
            val totalMs = if (!state.brewType.isEspresso) updatedPours.sumOf { it.elapsedMs + it.waitElapsedMs } else state.elapsedMs
            val cancelWait = state.isWaitingBetweenPours && (state.waitNextPourIndex ?: Int.MAX_VALUE) >= updatedPours.size
            if (cancelWait) {
                ticker.waitAccumulatedMs = 0L
                ticker.waitAnchorNano = 0L
            }
            if (!state.isWaitingBetweenPours || cancelWait) {
                ticker.stageAccumulatedMs = updatedPours.getOrNull(newIdx)?.elapsedMs ?: 0L
            }
            state.copy(
                pourCount = clamped,
                preparedPours = updatedPours,
                activePourIndex = newIdx,
                isWaitingBetweenPours = if (cancelWait) false else state.isWaitingBetweenPours,
                waitRemainingMs = if (cancelWait) 0L else state.waitRemainingMs,
                waitTargetMs = if (cancelWait) 0L else state.waitTargetMs,
                waitFromPourIndex = if (cancelWait) null else state.waitFromPourIndex,
                waitNextPourIndex = if (cancelWait) null else state.waitNextPourIndex,
                targetWaterGrams = newSum.toString(),
                elapsedMs = totalMs
            ).also {
                StopwatchConfigPrefs.saveBrewPoursWater(env.prefs, it.preparedPours)
            }
        }
    }

    fun updatePreparedPourSnapCount(stepNumber: Int, snapCount: Int) {
        val clamped = snapCount.coerceIn(0, 6)
        env.stopwatchState.update { state ->
            state.copy(
                preparedPours = state.preparedPours.map { stage ->
                    if (stage.stepNumber == stepNumber) stage.copy(snapCount = clamped) else stage
                }
            )
        }
    }

    fun updatePreparedPourWaitSec(stepNumber: Int, waitSec: Int) {
        val clamped = waitSec.coerceIn(0, 600)
        env.stopwatchState.update { state ->
            state.copy(
                preparedPours = state.preparedPours.map { stage ->
                    if (stage.stepNumber == stepNumber) stage.copy(waitSec = clamped) else stage
                }
            )
        }
    }

    fun updatePreparedPourWaterMl(stepNumber: Int, waterMl: String) {
        env.stopwatchState.update { state ->
            val updatedPours = state.preparedPours.map { stage ->
                if (stage.stepNumber == stepNumber) stage.copy(targetWaterMl = waterMl) else stage
            }
            val newSum = updatedPours.sumOf {
                it.targetWaterMl.trim().replace(',', '.').toDoubleOrNull()?.toInt()?.coerceAtLeast(0) ?: 0
            }
            StopwatchConfigPrefs.saveBrewPoursWater(env.prefs, updatedPours)
            state.copy(preparedPours = updatedPours, targetWaterGrams = newSum.toString())
        }
    }

    fun advancePourStage() {
        val state = env.stopwatchState.value
        if (state.brewType.isEspresso || state.preparedPours.isEmpty()) return

        val nowNano = System.nanoTime()

        if (state.isWaitingBetweenPours) {
            val fromIdx = (state.waitFromPourIndex ?: state.activePourIndex).coerceIn(0, state.preparedPours.size - 1)
            val nextIdx = (state.waitNextPourIndex ?: (fromIdx + 1)).coerceIn(0, state.preparedPours.size - 1)
            val capturedWait = ticker.currentWaitElapsedMs(state, nowNano).coerceAtMost(state.waitTargetMs.coerceAtLeast(0L))
            ticker.waitAccumulatedMs = 0L
            ticker.waitAnchorNano = 0L
            env.stopwatchState.update { st ->
                val updatedPours = st.preparedPours.mapIndexed { i, stage ->
                    if (i == fromIdx) stage.copy(waitElapsedMs = capturedWait) else stage
                }
                ticker.stageAccumulatedMs = updatedPours[nextIdx].elapsedMs
                ticker.stageAnchorNano = nowNano
                st.copy(
                    isRunning = true,
                    preparedPours = updatedPours,
                    activePourIndex = nextIdx,
                    isWaitingBetweenPours = false,
                    waitRemainingMs = 0L,
                    waitTargetMs = 0L,
                    waitFromPourIndex = null,
                    waitNextPourIndex = null,
                    elapsedMs = updatedPours.sumOf { it.elapsedMs + it.waitElapsedMs }
                )
            }
            ticker.launchStopwatchTicker()
            return
        }

        val currentIdx = state.activePourIndex.coerceIn(0, state.preparedPours.size - 1)
        val capturedStageMs = ticker.currentStageStopwatchMs(state)
        val hasNextStage = currentIdx + 1 < state.preparedPours.size
        val configuredWaitSec = if (hasNextStage) state.preparedPours[currentIdx].waitSec.coerceIn(0, 600) else 0

        env.stopwatchState.update { st ->
            val updatedPours = st.preparedPours.mapIndexed { i, stage ->
                if (i == currentIdx) stage.copy(elapsedMs = capturedStageMs, isCompleted = true) else stage
            }
            var cumulativeMs = 0L
            val rebuiltSplits = updatedPours.filter { it.isCompleted }.map { stage ->
                cumulativeMs += stage.elapsedMs
                PourOverSplit(
                    stepNumber = stage.stepNumber,
                    elapsedMs = cumulativeMs,
                    stageDurationMs = stage.elapsedMs,
                    pourGrams = stage.targetWaterMl.trim().replace(',', '.').toDoubleOrNull()?.toInt()
                )
            }
            val totalMs = updatedPours.sumOf { it.elapsedMs + it.waitElapsedMs }

            if (hasNextStage && configuredWaitSec > 0) {
                val nextIdx = currentIdx + 1
                val waitTarget = configuredWaitSec * 1000L
                ticker.stageAccumulatedMs = 0L
                ticker.stageAnchorNano = 0L
                ticker.waitAccumulatedMs = 0L
                ticker.waitAnchorNano = nowNano
                st.copy(
                    isRunning = true,
                    preparedPours = updatedPours,
                    isWaitingBetweenPours = true,
                    waitRemainingMs = waitTarget,
                    waitTargetMs = waitTarget,
                    waitFromPourIndex = currentIdx,
                    waitNextPourIndex = nextIdx,
                    pourSplits = rebuiltSplits,
                    elapsedMs = totalMs
                )
            } else if (hasNextStage) {
                val nextIdx = currentIdx + 1
                ticker.stageAccumulatedMs = updatedPours[nextIdx].elapsedMs
                ticker.stageAnchorNano = nowNano
                ticker.waitAccumulatedMs = 0L
                ticker.waitAnchorNano = 0L
                st.copy(
                    isRunning = true,
                    preparedPours = updatedPours,
                    activePourIndex = nextIdx,
                    isWaitingBetweenPours = false,
                    waitRemainingMs = 0L,
                    waitTargetMs = 0L,
                    waitFromPourIndex = null,
                    waitNextPourIndex = null,
                    pourSplits = rebuiltSplits,
                    elapsedMs = totalMs
                )
            } else {
                ticker.cancelTickerOnly()
                ticker.stageAccumulatedMs = capturedStageMs
                ticker.stageAnchorNano = 0L
                ticker.waitAccumulatedMs = 0L
                ticker.waitAnchorNano = 0L
                st.copy(
                    isRunning = false,
                    preparedPours = updatedPours,
                    activePourIndex = currentIdx,
                    isWaitingBetweenPours = false,
                    waitRemainingMs = 0L,
                    waitTargetMs = 0L,
                    waitFromPourIndex = null,
                    waitNextPourIndex = null,
                    pourSplits = rebuiltSplits,
                    elapsedMs = totalMs
                )
            }
        }

        if (hasNextStage) {
            ticker.launchStopwatchTicker()
        }
    }

    fun selectActivePourStage(index: Int) {
        val state = env.stopwatchState.value
        if (state.brewType.isEspresso || index !in state.preparedPours.indices) return
        if (!state.isWaitingBetweenPours && index == state.activePourIndex) return
        val nowNano = System.nanoTime()
        val capturedStage = ticker.currentStageStopwatchMs(state)
        val capturedWait = ticker.currentWaitElapsedMs(state, nowNano).coerceAtMost(state.waitTargetMs.coerceAtLeast(0L))
        ticker.waitAccumulatedMs = 0L
        ticker.waitAnchorNano = 0L
        env.stopwatchState.update { st ->
            val updatedPours = st.preparedPours.mapIndexed { i, stage ->
                when {
                    st.isWaitingBetweenPours && i == (st.waitFromPourIndex ?: st.activePourIndex) ->
                        stage.copy(waitElapsedMs = capturedWait)
                    !st.isWaitingBetweenPours && i == st.activePourIndex ->
                        stage.copy(elapsedMs = capturedStage)
                    else -> stage
                }
            }
            ticker.stageAccumulatedMs = updatedPours[index].elapsedMs
            ticker.stageAnchorNano = if (st.isRunning) nowNano else 0L
            st.copy(
                preparedPours = updatedPours,
                activePourIndex = index,
                isWaitingBetweenPours = false,
                waitRemainingMs = 0L,
                waitTargetMs = 0L,
                waitFromPourIndex = null,
                waitNextPourIndex = null,
                elapsedMs = updatedPours.sumOf { it.elapsedMs + it.waitElapsedMs }
            )
        }
    }

    fun removePourSplit(stepNumber: Int) {
        env.stopwatchState.update { state ->
            val updatedPours = state.preparedPours.map { stage ->
                if (stage.stepNumber == stepNumber) {
                    stage.copy(elapsedMs = 0L, isCompleted = false, waitElapsedMs = 0L)
                } else stage
            }
            var cumulativeMs = 0L
            val rebuiltSplits = updatedPours.filter { it.isCompleted }.map { stage ->
                cumulativeMs += stage.elapsedMs
                PourOverSplit(
                    stepNumber = stage.stepNumber,
                    elapsedMs = cumulativeMs,
                    stageDurationMs = stage.elapsedMs,
                    pourGrams = stage.targetWaterMl.trim().replace(',', '.').toDoubleOrNull()?.toInt()
                )
            }
            val totalMs = updatedPours.sumOf { it.elapsedMs + it.waitElapsedMs }
            if (state.activePourIndex == stepNumber - 1) {
                ticker.stageAccumulatedMs = 0L
            }
            state.copy(preparedPours = updatedPours, pourSplits = rebuiltSplits, elapsedMs = totalMs)
        }
    }

    fun updateStopwatchEspressoOrigin(value: String) {
        env.stopwatchState.update { it.copy(espressoOrigin = value) }
    }

    fun updateStopwatchEspressoVariety(value: String) {
        env.stopwatchState.update { it.copy(espressoVariety = value) }
    }

    fun updateStopwatchEspressoProcess(value: String) {
        env.stopwatchState.update { it.copy(espressoProcess = value) }
    }

    fun updateStopwatchEspressoCoffeeName(value: String) {
        env.stopwatchState.update { it.copy(activeCoffeeName = value) }
    }

    fun pickCoffeeForShot(coffee: com.example.data.local.entity.CoffeeEntity?) {
        env.stopwatchState.update { st ->
            if (coffee == null) {
                st.copy(
                    activeCoffeeKey = "",
                    activeCoffeeName = "",
                    espressoOrigin = "",
                    espressoVariety = "",
                    espressoProcess = ""
                )
            } else {
                val originText = coffee.displayOrigin
                    .ifBlank { com.example.data.repository.CoffeeMatchingUtils.effectiveOrigin(coffee) }
                    .trim()
                val combinedName = listOf(coffee.roaster.trim(), coffee.name.trim())
                    .filter { it.isNotBlank() }
                    .joinToString(" – ")
                st.copy(
                    activeCoffeeKey = coffee.id.trim(),
                    activeCoffeeName = combinedName.ifBlank { coffee.name.trim() },
                    espressoOrigin = originText,
                    espressoVariety = coffee.variety.trim(),
                    espressoProcess = coffee.process.trim()
                )
            }
        }
    }

    fun updateStopwatchWaterTemp(value: String) {
        env.stopwatchState.update {
            StopwatchConfigPrefs.saveWaterTemp(env.prefs, it.brewType.isEspresso, value)
            it.copy(waterTemp = value)
        }
    }

    fun updateStopwatchWaterPpm(value: String) {
        env.stopwatchState.update { it.copy(waterPpm = WaterPpmHelper.sanitizeInput(value)) }
    }

    fun updateStopwatchDose(value: String) {
        env.stopwatchState.update {
            StopwatchConfigPrefs.saveDose(env.prefs, it.brewType.isEspresso, value)
            it.copy(doseGrams = value)
        }
    }

    fun updateStopwatchBrewActualYieldMl(value: String) {
        StopwatchConfigPrefs.saveBrewYield(env.prefs, value)
        env.stopwatchState.update { it.copy(brewActualYieldMl = value) }
    }

    fun updateStopwatchBrewGrindSize(value: String) {
        env.stopwatchState.update { it.copy(brewGrindSize = value) }
    }

    fun updateStopwatchTargetWater(value: String) {
        env.stopwatchState.update { it.copy(targetWaterGrams = value) }
    }

    fun updateStopwatchNextPourGrams(value: String) {
        env.stopwatchState.update { state ->
            val idx = state.activePourIndex.coerceIn(0, (state.preparedPours.size - 1).coerceAtLeast(0))
            val updatedPours = state.preparedPours.mapIndexed { i, stage ->
                if (i == idx) stage.copy(targetWaterMl = value) else stage
            }
            val sumMl = updatedPours.sumOf {
                it.targetWaterMl.trim().replace(',', '.').toDoubleOrNull()?.toInt()?.coerceAtLeast(0) ?: 0
            }
            StopwatchConfigPrefs.saveBrewPoursWater(env.prefs, updatedPours)
            state.copy(nextPourGrams = value, preparedPours = updatedPours, targetWaterGrams = sumMl.toString())
        }
    }

    fun updateStopwatchYieldGrams(value: String) {
        StopwatchConfigPrefs.saveEspressoYield(env.prefs, value)
        env.stopwatchState.update { it.copy(espressoYieldGrams = value) }
    }

    fun updateStopwatchTargetTimeSec(value: String) {
        env.stopwatchState.update { it.copy(espressoTargetTimeSec = value) }
    }

    fun updateStopwatchGrindSize(value: String) {
        env.stopwatchState.update { it.copy(espressoGrindSize = value) }
    }

    fun updateStopwatchActualYieldGrams(value: String) {
        env.stopwatchState.update { it.copy(espressoActualYieldGrams = value) }
    }
}
