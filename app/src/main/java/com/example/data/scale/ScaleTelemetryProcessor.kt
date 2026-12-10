package com.example.data.scale

import kotlin.math.abs

internal data class TelemetryProcessingResult(
    val telemetry: ScaleTelemetry,
    val shouldAutoStart: Boolean = false,
    val shouldAutoStop: Boolean = false
)

internal class ScaleTelemetryProcessor {

    private data class WeightSample(
        val timestampMs: Long,
        val weightGrams: Double
    )

    private val flowSamples = ArrayDeque<WeightSample>()
    private var smoothedFlowGramsPerSec: Double = 0.0
    private var lastSampleTimestampMs: Long = Long.MIN_VALUE
    private var lastSampleWeightGrams: Double? = null

    private var idleBaselineGrams: Double? = null
    private var consecutiveRiseCount: Int = 0

    private var targetReachedSinceMs: Long? = null
    private var hasAutoStoppedThisRun: Boolean = false

    fun onTare() {
        flowSamples.clear()
        smoothedFlowGramsPerSec = 0.0
        lastSampleWeightGrams = null
        idleBaselineGrams = null
        consecutiveRiseCount = 0
        targetReachedSinceMs = null
    }

    fun onTimerReset() {
        flowSamples.clear()
        smoothedFlowGramsPerSec = 0.0
        lastSampleWeightGrams = null
        idleBaselineGrams = null
        consecutiveRiseCount = 0
        targetReachedSinceMs = null
        hasAutoStoppedThisRun = false
    }

    fun onTimerStateChanged(isRunning: Boolean) {
        targetReachedSinceMs = null
        if (!isRunning) {
            consecutiveRiseCount = 0
        }
    }

    fun process(
        raw: ScaleTelemetry,
        settings: ScaleAutomationSettings,
        isTimerRunning: Boolean,
        elapsedMs: Long,
        targetYieldGrams: Double?
    ): TelemetryProcessingResult {
        val nowMs = raw.timestampMs
        val weight = raw.weightGrams

        val flowRate = updateSmoothedFlowRate(nowMs, weight)

        var shouldAutoStart = false
        var shouldAutoStop = false

        if (settings.autoStartOnFlow && !isTimerRunning && elapsedMs == 0L) {
            shouldAutoStart = evaluateAutoStart(weight)
            if (shouldAutoStart) {
                consecutiveRiseCount = 0
            }
        } else {
            idleBaselineGrams = null
            consecutiveRiseCount = 0
        }

        if (settings.autoStopOnTargetYield &&
            isTimerRunning &&
            !hasAutoStoppedThisRun &&
            !shouldAutoStart &&
            elapsedMs >= MIN_AUTO_STOP_ELAPSED_MS &&
            targetYieldGrams != null &&
            targetYieldGrams > 0.0
        ) {
            shouldAutoStop = evaluateAutoStop(nowMs, weight, flowRate, raw.isStable, targetYieldGrams)
            if (shouldAutoStop) {
                hasAutoStoppedThisRun = true
                targetReachedSinceMs = null
            }
        } else if (!isTimerRunning) {
            targetReachedSinceMs = null
        }

        lastSampleTimestampMs = nowMs
        lastSampleWeightGrams = weight

        return TelemetryProcessingResult(
            telemetry = raw.copy(flowRateGramsPerSec = flowRate),
            shouldAutoStart = shouldAutoStart,
            shouldAutoStop = shouldAutoStop
        )
    }

    private fun updateSmoothedFlowRate(nowMs: Long, weight: Double): Double {
        if (lastSampleTimestampMs != Long.MIN_VALUE &&
            (nowMs < lastSampleTimestampMs || nowMs - lastSampleTimestampMs > STALE_GAP_MS)
        ) {
            flowSamples.clear()
            smoothedFlowGramsPerSec = 0.0
        }

        flowSamples.addLast(WeightSample(nowMs, weight))
        while (flowSamples.size > 2 && nowMs - flowSamples.first().timestampMs > FLOW_WINDOW_MS) {
            flowSamples.removeFirst()
        }
        while (flowSamples.size > MAX_SAMPLES) {
            flowSamples.removeFirst()
        }

        val oldestUsable = flowSamples.firstOrNull { nowMs - it.timestampMs >= MIN_FLOW_SPAN_MS }
        if (oldestUsable != null) {
            val dtSec = (nowMs - oldestUsable.timestampMs) / 1000.0
            val deltaW = weight - oldestUsable.weightGrams
            val rawRate = deltaW / dtSec
            val clampedRate = when {
                deltaW < -2.0 -> 0.0
                rawRate < FLOW_DEADBAND_GPS -> 0.0
                else -> rawRate.coerceIn(0.0, MAX_PLAUSIBLE_FLOW_GPS)
            }
            smoothedFlowGramsPerSec = if (smoothedFlowGramsPerSec == 0.0 && clampedRate > 0.0) {
                clampedRate
            } else {
                smoothedFlowGramsPerSec + EMA_ALPHA * (clampedRate - smoothedFlowGramsPerSec)
            }
        } else {
            val prevW = lastSampleWeightGrams
            if (prevW != null && weight <= prevW + 0.02) {
                smoothedFlowGramsPerSec *= 0.5
            }
        }

        if (abs(smoothedFlowGramsPerSec) < 0.05) {
            smoothedFlowGramsPerSec = 0.0
        }
        return smoothedFlowGramsPerSec
    }

    private fun evaluateAutoStart(weight: Double): Boolean {
        val currentBaseline = idleBaselineGrams
        if (currentBaseline == null || weight < currentBaseline - 0.1) {
            idleBaselineGrams = weight
            consecutiveRiseCount = 0
            return false
        }

        val prevWeight = lastSampleWeightGrams ?: currentBaseline
        val singleStepJump = weight - prevWeight
        // Large sudden step (> 45 g) reflects setting a cup/carafe on the scale, not liquid flow
        if (singleStepJump > CUP_PLACEMENT_JUMP_GRAMS) {
            idleBaselineGrams = weight
            consecutiveRiseCount = 0
            return false
        }

        val netGain = weight - currentBaseline
        if (weight >= AUTO_START_MIN_ABSOLUTE_GRAMS &&
            netGain >= AUTO_START_THRESHOLD_GRAMS &&
            singleStepJump >= -0.05
        ) {
            consecutiveRiseCount++
        } else if (netGain < 0.3) {
            consecutiveRiseCount = 0
        }

        return consecutiveRiseCount >= REQUIRED_CONSECUTIVE_SAMPLES
    }

    private fun evaluateAutoStop(
        nowMs: Long,
        weight: Double,
        flowRate: Double,
        isStable: Boolean,
        targetYieldGrams: Double
    ): Boolean {
        val nearTarget = weight >= (targetYieldGrams - AUTO_STOP_TOLERANCE_GRAMS)
        val settled = isStable || flowRate <= AUTO_STOP_SETTLE_FLOW_GPS
        return if (nearTarget && settled) {
            val startMs = targetReachedSinceMs ?: nowMs.also { targetReachedSinceMs = it }
            nowMs - startMs >= AUTO_STOP_HOLD_MS
        } else {
            if (weight < targetYieldGrams - 1.0) {
                targetReachedSinceMs = null
            }
            false
        }
    }

    companion object {
        private const val FLOW_WINDOW_MS = 1000L
        private const val MIN_FLOW_SPAN_MS = 220L
        private const val STALE_GAP_MS = 2500L
        private const val MAX_SAMPLES = 32
        private const val EMA_ALPHA = 0.35
        private const val FLOW_DEADBAND_GPS = 0.08
        private const val MAX_PLAUSIBLE_FLOW_GPS = 45.0

        private const val AUTO_START_THRESHOLD_GRAMS = 0.5
        private const val AUTO_START_MIN_ABSOLUTE_GRAMS = 0.45
        private const val CUP_PLACEMENT_JUMP_GRAMS = 45.0
        private const val REQUIRED_CONSECUTIVE_SAMPLES = 2

        private const val MIN_AUTO_STOP_ELAPSED_MS = 5_000L
        private const val AUTO_STOP_TOLERANCE_GRAMS = 0.3
        private const val AUTO_STOP_SETTLE_FLOW_GPS = 0.45
        private const val AUTO_STOP_HOLD_MS = 1_000L
    }
}
