package com.example.ui

import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class CoffeeStopwatchTicker(
    private val env: CoffeeVmEnv
) {
    private var stopwatchTickerJob: Job? = null
    private var stopwatchAnchorNano: Long = 0L
    private var stopwatchAccumulatedMs: Long = 0L
    internal var stageAnchorNano: Long = 0L
    internal var stageAccumulatedMs: Long = 0L
    internal var waitAnchorNano: Long = 0L
    internal var waitAccumulatedMs: Long = 0L

    fun currentStageStopwatchMs(state: BrewStopwatchState = env.stopwatchState.value): Long {
        return if (state.isRunning && !state.isWaitingBetweenPours && stageAnchorNano > 0L) {
            stageAccumulatedMs + ((System.nanoTime() - stageAnchorNano) / 1_000_000L).coerceAtLeast(0L)
        } else {
            val idx = state.activePourIndex.coerceIn(0, (state.preparedPours.size - 1).coerceAtLeast(0))
            stageAccumulatedMs.coerceAtLeast(state.preparedPours.getOrNull(idx)?.elapsedMs ?: 0L)
        }
    }

    fun currentWaitElapsedMs(
        state: BrewStopwatchState = env.stopwatchState.value,
        nowNano: Long = System.nanoTime()
    ): Long {
        if (!state.isWaitingBetweenPours) return 0L
        return if (state.isRunning && waitAnchorNano > 0L) {
            waitAccumulatedMs + ((nowNano - waitAnchorNano) / 1_000_000L).coerceAtLeast(0L)
        } else {
            waitAccumulatedMs
        }
    }

    fun currentElapsedStopwatchMs(): Long {
        val current = env.stopwatchState.value
        val nowNano = System.nanoTime()
        return if (!current.brewType.isEspresso) {
            if (current.isWaitingBetweenPours) {
                val fromIdx = (current.waitFromPourIndex ?: current.activePourIndex)
                    .coerceIn(0, (current.preparedPours.size - 1).coerceAtLeast(0))
                val waitMs = currentWaitElapsedMs(current, nowNano)
                    .coerceAtMost(current.waitTargetMs.coerceAtLeast(0L))
                current.preparedPours.mapIndexed { i, stage ->
                    val w = if (i == fromIdx) waitMs else stage.waitElapsedMs
                    stage.elapsedMs + w
                }.sum()
            } else {
                val idx = current.activePourIndex.coerceIn(0, (current.preparedPours.size - 1).coerceAtLeast(0))
                val stageMs = currentStageStopwatchMs(current)
                current.preparedPours.mapIndexed { i, stage ->
                    val p = if (i == idx) stageMs else stage.elapsedMs
                    p + stage.waitElapsedMs
                }.sum()
            }
        } else if (current.isRunning && stopwatchAnchorNano > 0L) {
            stopwatchAccumulatedMs + ((nowNano - stopwatchAnchorNano) / 1_000_000L).coerceAtLeast(0L)
        } else {
            stopwatchAccumulatedMs.coerceAtLeast(current.elapsedMs)
        }
    }

    fun stepStopwatchTick(nowNano: Long) {
        env.stopwatchState.update { st ->
            if (!st.isRunning) return@update st
            if (!st.brewType.isEspresso) {
                if (st.isWaitingBetweenPours) {
                    val waitElapsed = waitAccumulatedMs + ((nowNano - waitAnchorNano) / 1_000_000L).coerceAtLeast(0L)
                    val fromIdx = (st.waitFromPourIndex ?: st.activePourIndex)
                        .coerceIn(0, (st.preparedPours.size - 1).coerceAtLeast(0))
                    val nextIdx = (st.waitNextPourIndex ?: (fromIdx + 1))
                        .coerceIn(0, (st.preparedPours.size - 1).coerceAtLeast(0))
                    val targetMs = st.waitTargetMs.coerceAtLeast(0L)
                    if (waitElapsed < targetMs) {
                        val remaining = (targetMs - waitElapsed).coerceAtLeast(0L)
                        val updatedPours = st.preparedPours.mapIndexed { i, stage ->
                            if (i == fromIdx) stage.copy(waitElapsedMs = waitElapsed) else stage
                        }
                        val totalMs = updatedPours.sumOf { it.elapsedMs + it.waitElapsedMs }
                        st.copy(
                            preparedPours = updatedPours,
                            waitRemainingMs = remaining,
                            elapsedMs = totalMs
                        )
                    } else {
                        val overshoot = (waitElapsed - targetMs).coerceAtLeast(0L)
                        val baseNextMs = st.preparedPours.getOrNull(nextIdx)?.elapsedMs ?: 0L
                        stageAccumulatedMs = baseNextMs + overshoot
                        stageAnchorNano = nowNano
                        waitAccumulatedMs = 0L
                        waitAnchorNano = 0L
                        val updatedPours = st.preparedPours.mapIndexed { i, stage ->
                            when (i) {
                                fromIdx -> stage.copy(waitElapsedMs = targetMs)
                                nextIdx -> stage.copy(elapsedMs = stageAccumulatedMs)
                                else -> stage
                            }
                        }
                        val totalMs = updatedPours.sumOf { it.elapsedMs + it.waitElapsedMs }
                        st.copy(
                            preparedPours = updatedPours,
                            activePourIndex = nextIdx,
                            isWaitingBetweenPours = false,
                            waitRemainingMs = 0L,
                            waitTargetMs = 0L,
                            waitFromPourIndex = null,
                            waitNextPourIndex = null,
                            elapsedMs = totalMs
                        )
                    }
                } else {
                    val idx = st.activePourIndex.coerceIn(0, (st.preparedPours.size - 1).coerceAtLeast(0))
                    val stageMs = stageAccumulatedMs + ((nowNano - stageAnchorNano) / 1_000_000L).coerceAtLeast(0L)
                    val updatedPours = st.preparedPours.mapIndexed { i, stage ->
                        if (i == idx) stage.copy(elapsedMs = stageMs) else stage
                    }
                    val totalMs = updatedPours.sumOf { it.elapsedMs + it.waitElapsedMs }
                    st.copy(preparedPours = updatedPours, elapsedMs = totalMs)
                }
            } else {
                val live = stopwatchAccumulatedMs + ((nowNano - stopwatchAnchorNano) / 1_000_000L).coerceAtLeast(0L)
                st.copy(elapsedMs = live)
            }
        }
    }

    fun launchStopwatchTicker() {
        stopwatchTickerJob?.cancel()
        stopwatchTickerJob = env.scope.launch {
            while (true) {
                val nowNano = System.nanoTime()
                if (!env.stopwatchState.value.isRunning) return@launch
                stepStopwatchTick(nowNano)
                delay(50L)
            }
        }
    }

    fun cancelTickerOnly() {
        stopwatchTickerJob?.cancel()
        stopwatchTickerJob = null
    }

    fun setEspressoAccumulatedMs(ms: Long) {
        stopwatchAccumulatedMs = ms
    }

    fun resetAnchorsForLoadedShot(loadedTotalMs: Long) {
        stopwatchTickerJob?.cancel()
        stopwatchTickerJob = null
        stopwatchAccumulatedMs = loadedTotalMs
        stopwatchAnchorNano = 0L
    }

    fun resetAnchorsForLoadedBrew(activeStageElapsedMs: Long) {
        stopwatchTickerJob?.cancel()
        stopwatchTickerJob = null
        stageAccumulatedMs = activeStageElapsedMs.coerceAtLeast(0L)
        stageAnchorNano = 0L
        waitAccumulatedMs = 0L
        waitAnchorNano = 0L
    }

    fun toggleStopwatchRunning() {
        val state = env.stopwatchState.value
        val now = System.nanoTime()
        if (state.isRunning) {
            stopwatchTickerJob?.cancel()
            stopwatchTickerJob = null
            if (!state.brewType.isEspresso) {
                if (state.isWaitingBetweenPours) {
                    val capturedWait = currentWaitElapsedMs(state, now).coerceAtMost(state.waitTargetMs.coerceAtLeast(0L))
                    waitAccumulatedMs = capturedWait
                    waitAnchorNano = 0L
                    env.stopwatchState.update { st ->
                        val fromIdx = (st.waitFromPourIndex ?: st.activePourIndex)
                            .coerceIn(0, (st.preparedPours.size - 1).coerceAtLeast(0))
                        val updatedPours = st.preparedPours.mapIndexed { i, stage ->
                            if (i == fromIdx) stage.copy(waitElapsedMs = capturedWait) else stage
                        }
                        val remaining = (st.waitTargetMs - capturedWait).coerceAtLeast(0L)
                        val total = updatedPours.sumOf { it.elapsedMs + it.waitElapsedMs }
                        st.copy(
                            isRunning = false,
                            preparedPours = updatedPours,
                            waitRemainingMs = remaining,
                            elapsedMs = total
                        )
                    }
                } else {
                    val capturedStage = currentStageStopwatchMs(state)
                    stageAccumulatedMs = capturedStage
                    stageAnchorNano = 0L
                    env.stopwatchState.update { st ->
                        val idx = st.activePourIndex.coerceIn(0, (st.preparedPours.size - 1).coerceAtLeast(0))
                        val updatedPours = st.preparedPours.mapIndexed { i, stage ->
                            if (i == idx) stage.copy(elapsedMs = capturedStage) else stage
                        }
                        val total = updatedPours.sumOf { it.elapsedMs + it.waitElapsedMs }
                        st.copy(isRunning = false, preparedPours = updatedPours, elapsedMs = total)
                    }
                }
            } else {
                val captured = currentElapsedStopwatchMs()
                stopwatchAccumulatedMs = captured
                stopwatchAnchorNano = 0L
                env.stopwatchState.update { it.copy(isRunning = false, elapsedMs = captured) }
            }
        } else {
            if (!state.brewType.isEspresso) {
                if (state.isWaitingBetweenPours) {
                    waitAnchorNano = now
                } else {
                    val idx = state.activePourIndex.coerceIn(0, (state.preparedPours.size - 1).coerceAtLeast(0))
                    stageAccumulatedMs = state.preparedPours.getOrNull(idx)?.elapsedMs ?: 0L
                    stageAnchorNano = now
                }
            } else {
                stopwatchAccumulatedMs = state.elapsedMs.coerceAtLeast(stopwatchAccumulatedMs)
                stopwatchAnchorNano = now
            }
            env.stopwatchState.update { it.copy(isRunning = true) }
            launchStopwatchTicker()
        }
    }

    fun resetStopwatch() {
        stopwatchTickerJob?.cancel()
        stopwatchTickerJob = null
        stopwatchAccumulatedMs = 0L
        stopwatchAnchorNano = 0L
        stageAccumulatedMs = 0L
        stageAnchorNano = 0L
        waitAccumulatedMs = 0L
        waitAnchorNano = 0L
        env.stopwatchState.update { state ->
            val clearedPours = state.preparedPours.map {
                it.copy(elapsedMs = 0L, isCompleted = false, waitElapsedMs = 0L)
            }
            state.copy(
                isRunning = false,
                elapsedMs = 0L,
                preparedPours = clearedPours,
                activePourIndex = 0,
                isWaitingBetweenPours = false,
                waitRemainingMs = 0L,
                waitTargetMs = 0L,
                waitFromPourIndex = null,
                waitNextPourIndex = null,
                pourSplits = emptyList(),
                espressoFirstDripMs = null,
                espressoActualYieldGrams = "",
                brewActualYieldMl = ""
            )
        }
    }

    fun markEspressoFirstDrip() {
        val elapsed = currentElapsedStopwatchMs()
        env.stopwatchState.update { it.copy(elapsedMs = elapsed, espressoFirstDripMs = elapsed) }
    }

    fun setStopwatchElapsedForTest(elapsedMs: Long) {
        val safe = elapsedMs.coerceAtLeast(0L)
        val current = env.stopwatchState.value
        if (!current.brewType.isEspresso) {
            val idx = current.activePourIndex.coerceIn(0, (current.preparedPours.size - 1).coerceAtLeast(0))
            stageAccumulatedMs = safe
            stageAnchorNano = System.nanoTime()
            env.stopwatchState.update { st ->
                val updatedPours = st.preparedPours.mapIndexed { i, stage ->
                    if (i == idx) stage.copy(elapsedMs = safe) else stage
                }
                st.copy(
                    preparedPours = updatedPours,
                    elapsedMs = updatedPours.sumOf { it.elapsedMs + it.waitElapsedMs }
                )
            }
        } else {
            stopwatchAccumulatedMs = safe
            stopwatchAnchorNano = System.nanoTime()
            env.stopwatchState.update { it.copy(elapsedMs = safe) }
        }
    }

    fun advanceStopwatchTimeForTest(deltaMs: Long) {
        val safeDelta = deltaMs.coerceAtLeast(0L)
        val nowNano = System.nanoTime()
        val st = env.stopwatchState.value
        if (!st.isRunning) return
        if (!st.brewType.isEspresso && st.isWaitingBetweenPours) {
            waitAccumulatedMs += safeDelta
            waitAnchorNano = nowNano
        } else if (!st.brewType.isEspresso) {
            stageAccumulatedMs += safeDelta
            stageAnchorNano = nowNano
        } else {
            stopwatchAccumulatedMs += safeDelta
            stopwatchAnchorNano = nowNano
        }
        stepStopwatchTick(nowNano)
    }

    fun cancel() {
        stopwatchTickerJob?.cancel()
    }
}
