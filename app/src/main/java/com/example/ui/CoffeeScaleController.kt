package com.example.ui

import android.content.Context
import com.example.data.scale.BleScaleClient
import com.example.data.scale.ScaleAutomationSettings
import com.example.data.scale.ScaleConnectionState
import com.example.data.scale.ScaleTelemetry
import com.example.data.scale.ScaleTelemetryProcessor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

internal class CoffeeScaleController(
    private val env: CoffeeVmEnv,
    private val stopwatchTicker: CoffeeStopwatchTicker
) {
    private val prefs = env.application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val telemetryProcessor = ScaleTelemetryProcessor()
    private var lastProcessedTelemetry: ScaleTelemetry? = null

    private val bleClient = BleScaleClient(
        context = env.application,
        scope = env.scope,
        onRememberScale = { address, name ->
            prefs.edit()
                .putString(KEY_SCALE_ADDRESS, address)
                .putString(KEY_SCALE_NAME, name)
                .apply()
        }
    ).apply {
        setRememberedScale(
            address = prefs.getString(KEY_SCALE_ADDRESS, null),
            name = prefs.getString(KEY_SCALE_NAME, null)
        )
    }

    private val _scaleState = MutableStateFlow(bleClient.state.value)
    val scaleState: StateFlow<ScaleConnectionState> = _scaleState.asStateFlow()

    private val _automationState = MutableStateFlow(
        ScaleAutomationSettings(
            autoStartOnFlow = prefs.getBoolean(KEY_AUTO_START, false),
            autoStopOnTargetYield = prefs.getBoolean(KEY_AUTO_STOP, false)
        )
    )
    val automationState: StateFlow<ScaleAutomationSettings> = _automationState.asStateFlow()

    init {
        env.scope.launch {
            bleClient.state.collect { rawState ->
                handleBleStateUpdate(rawState)
            }
        }
    }

    private fun handleBleStateUpdate(rawState: ScaleConnectionState) {
        if (rawState !is ScaleConnectionState.Connected) {
            lastProcessedTelemetry = null
            telemetryProcessor.onTimerStateChanged(env.stopwatchState.value.isRunning)
            _scaleState.value = rawState
            return
        }

        if (lastProcessedTelemetry === rawState.telemetry) return
        lastProcessedTelemetry = rawState.telemetry

        val sw = env.stopwatchState.value
        val targetYieldGrams = resolveTargetYieldGrams(sw)
        val result = telemetryProcessor.process(
            raw = rawState.telemetry,
            settings = _automationState.value,
            isTimerRunning = sw.isRunning,
            elapsedMs = sw.elapsedMs,
            targetYieldGrams = targetYieldGrams
        )

        _scaleState.value = rawState.copy(telemetry = result.telemetry)

        if (result.shouldAutoStart && !sw.isRunning && sw.elapsedMs == 0L) {
            stopwatchTicker.toggleStopwatchRunning()
            if (env.stopwatchState.value.brewType.isEspresso) {
                stopwatchTicker.markEspressoFirstDrip()
            }
        } else if (result.shouldAutoStop && sw.isRunning) {
            stopwatchTicker.toggleStopwatchRunning()
        }

        val currentSw = env.stopwatchState.value
        if ((currentSw.isRunning || result.shouldAutoStop) && result.telemetry.weightGrams > 0.0) {
            val formattedYield = formatScaleWeight(result.telemetry.weightGrams)
            env.stopwatchState.update { state ->
                if (!state.isRunning && !result.shouldAutoStop) {
                    state
                } else if (state.brewType.isEspresso) {
                    if (state.espressoActualYieldGrams == formattedYield) state
                    else state.copy(espressoActualYieldGrams = formattedYield)
                } else {
                    if (state.brewActualYieldMl == formattedYield) state
                    else state.copy(brewActualYieldMl = formattedYield)
                }
            }
        }
    }

    private fun resolveTargetYieldGrams(sw: BrewStopwatchState): Double? {
        return if (sw.brewType.isEspresso) {
            sw.espressoYieldGrams.trim().replace(',', '.').toDoubleOrNull()
        } else {
            sw.targetWaterSumMl.takeIf { it > 0 }?.toDouble()
                ?: sw.targetWaterGrams.trim().replace(',', '.').toDoubleOrNull()
        }
    }

    fun isBluetoothEnabled(): Boolean = bleClient.isBluetoothEnabled()

    fun startScan() {
        bleClient.startScan()
    }

    fun stopScan() {
        bleClient.stopScan()
    }

    fun connect(address: String, name: String) {
        bleClient.connect(address, name)
    }

    fun reconnectRemembered() {
        val address = prefs.getString(KEY_SCALE_ADDRESS, null)?.takeIf { it.isNotBlank() } ?: return
        val name = prefs.getString(KEY_SCALE_NAME, null).orEmpty()
        bleClient.connect(address, name)
    }

    fun tare() {
        telemetryProcessor.onTare()
        bleClient.tare()
        _scaleState.update { state ->
            if (state is ScaleConnectionState.Connected) {
                state.copy(telemetry = state.telemetry.copy(flowRateGramsPerSec = 0.0))
            } else state
        }
    }

    fun toggleAutoStart() {
        val next = !_automationState.value.autoStartOnFlow
        prefs.edit().putBoolean(KEY_AUTO_START, next).apply()
        _automationState.update { it.copy(autoStartOnFlow = next) }
    }

    fun toggleAutoStop() {
        val next = !_automationState.value.autoStopOnTargetYield
        prefs.edit().putBoolean(KEY_AUTO_STOP, next).apply()
        _automationState.update { it.copy(autoStopOnTargetYield = next) }
    }

    fun onTimerStateChanged() {
        telemetryProcessor.onTimerStateChanged(env.stopwatchState.value.isRunning)
    }

    fun onTimerReset() {
        telemetryProcessor.onTimerReset()
        _scaleState.update { state ->
            if (state is ScaleConnectionState.Connected) {
                state.copy(telemetry = state.telemetry.copy(flowRateGramsPerSec = 0.0))
            } else state
        }
    }

    fun disconnect() {
        bleClient.disconnect()
    }

    fun cleanup() {
        bleClient.release()
    }

    internal fun setScaleStateForTest(state: ScaleConnectionState) {
        bleClient._state.value = state
        handleBleStateUpdate(state)
    }

    companion object {
        private const val PREFS_NAME = "coffee_scale_prefs"
        private const val KEY_SCALE_ADDRESS = "remembered_scale_address"
        private const val KEY_SCALE_NAME = "remembered_scale_name"
        private const val KEY_AUTO_START = "scale_auto_start_on_flow"
        private const val KEY_AUTO_STOP = "scale_auto_stop_on_target"

        internal fun formatScaleWeight(weightGrams: Double): String {
            return String.format(Locale.US, "%.1f", weightGrams.coerceAtLeast(0.0)).removeSuffix(".0")
        }
    }
}
