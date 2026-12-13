package com.example.ui

import android.content.SharedPreferences

internal object StopwatchConfigPrefs {
    private const val KEY_DOSE_LOCKED = "espresso_dose_locked"
    private const val KEY_LAST_BREW_TYPE = "stopwatch_last_brew_type"
    private const val KEY_ESPRESSO_DOSE = "stopwatch_espresso_dose"
    private const val KEY_ESPRESSO_YIELD = "stopwatch_espresso_yield"
    private const val KEY_ESPRESSO_TEMP = "stopwatch_espresso_temp"
    private const val KEY_BREW_DOSE = "stopwatch_brew_dose"
    private const val KEY_BREW_YIELD = "stopwatch_brew_yield"
    private const val KEY_BREW_TEMP = "stopwatch_brew_temp"
    private const val KEY_BREW_POUR_WATERS = "stopwatch_brew_pour_waters"

    private const val DEFAULT_ESPRESSO_DOSE = "18"
    private const val DEFAULT_ESPRESSO_YIELD = "36"
    private const val DEFAULT_BREW_DOSE = "15"

    fun loadInitialState(prefs: SharedPreferences): BrewStopwatchState {
        val isDoseLocked = prefs.getBoolean(KEY_DOSE_LOCKED, false)
        val savedTypeName = prefs.getString(KEY_LAST_BREW_TYPE, null).orEmpty()
        val brewType = StopwatchBrewType.entries.firstOrNull { it.name == savedTypeName }
            ?: StopwatchBrewType.V60
        val mode = if (brewType.isEspresso) BrewStopwatchMode.ESPRESSO else BrewStopwatchMode.POUR_OVER

        val espressoDose = prefs.getString(KEY_ESPRESSO_DOSE, null) ?: DEFAULT_ESPRESSO_DOSE
        val espressoYield = prefs.getString(KEY_ESPRESSO_YIELD, null) ?: DEFAULT_ESPRESSO_YIELD
        val espressoTemp = prefs.getString(KEY_ESPRESSO_TEMP, null).orEmpty()

        val brewDose = prefs.getString(KEY_BREW_DOSE, null) ?: DEFAULT_BREW_DOSE
        val brewYield = prefs.getString(KEY_BREW_YIELD, null).orEmpty()
        val brewTemp = prefs.getString(KEY_BREW_TEMP, null).orEmpty()

        val savedWaters = prefs.getString(KEY_BREW_POUR_WATERS, null)
            ?.split("|")
            ?.filter { it.isNotEmpty() }
            ?.take(5)
            .orEmpty()
        val pourCount = if (savedWaters.isNotEmpty()) {
            savedWaters.size.coerceIn(1, 5)
        } else {
            brewType.defaultPourCount
        }
        val preparedPours = if (savedWaters.isNotEmpty()) {
            defaultPreparedPourStages(pourCount).mapIndexed { idx, stage ->
                stage.copy(targetWaterMl = savedWaters.getOrNull(idx) ?: stage.targetWaterMl)
            }
        } else {
            defaultPreparedPourStages(pourCount)
        }
        val targetWaterSum = preparedPours.sumOf {
            it.targetWaterMl.trim().replace(',', '.').toDoubleOrNull()?.toInt()?.coerceAtLeast(0) ?: 0
        }.toString()

        return BrewStopwatchState(
            mode = mode,
            brewType = brewType,
            pourCount = pourCount,
            preparedPours = preparedPours,
            doseGrams = if (brewType.isEspresso) espressoDose else brewDose,
            targetWaterGrams = targetWaterSum,
            nextPourGrams = preparedPours.firstOrNull()?.targetWaterMl ?: "50",
            espressoYieldGrams = espressoYield,
            brewActualYieldMl = brewYield,
            waterTemp = if (brewType.isEspresso) espressoTemp else brewTemp,
            isDoseLocked = isDoseLocked
        )
    }

    fun loadDoseForMode(prefs: SharedPreferences, isEspresso: Boolean): String {
        val key = if (isEspresso) KEY_ESPRESSO_DOSE else KEY_BREW_DOSE
        return prefs.getString(key, null) ?: if (isEspresso) DEFAULT_ESPRESSO_DOSE else DEFAULT_BREW_DOSE
    }

    fun loadTempForMode(prefs: SharedPreferences, isEspresso: Boolean): String {
        val key = if (isEspresso) KEY_ESPRESSO_TEMP else KEY_BREW_TEMP
        return prefs.getString(key, null).orEmpty()
    }

    fun saveBrewType(prefs: SharedPreferences, brewType: StopwatchBrewType) {
        prefs.edit().putString(KEY_LAST_BREW_TYPE, brewType.name).apply()
    }

    fun saveDose(prefs: SharedPreferences, isEspresso: Boolean, dose: String) {
        val key = if (isEspresso) KEY_ESPRESSO_DOSE else KEY_BREW_DOSE
        prefs.edit().putString(key, dose).apply()
    }

    fun saveEspressoYield(prefs: SharedPreferences, yieldGrams: String) {
        prefs.edit().putString(KEY_ESPRESSO_YIELD, yieldGrams).apply()
    }

    fun saveBrewYield(prefs: SharedPreferences, yieldMl: String) {
        prefs.edit().putString(KEY_BREW_YIELD, yieldMl).apply()
    }

    fun saveWaterTemp(prefs: SharedPreferences, isEspresso: Boolean, waterTemp: String) {
        val key = if (isEspresso) KEY_ESPRESSO_TEMP else KEY_BREW_TEMP
        prefs.edit().putString(key, waterTemp).apply()
    }

    fun saveBrewPoursWater(prefs: SharedPreferences, pours: List<PreparedPourStage>) {
        val encoded = pours.take(5).joinToString("|") { it.targetWaterMl.trim() }
        prefs.edit().putString(KEY_BREW_POUR_WATERS, encoded).apply()
    }

    fun saveAllFromState(prefs: SharedPreferences, state: BrewStopwatchState) {
        val isEspresso = state.brewType.isEspresso
        prefs.edit().apply {
            putString(KEY_LAST_BREW_TYPE, state.brewType.name)
            putString(if (isEspresso) KEY_ESPRESSO_DOSE else KEY_BREW_DOSE, state.doseGrams)
            putString(if (isEspresso) KEY_ESPRESSO_TEMP else KEY_BREW_TEMP, state.waterTemp)
            if (isEspresso) {
                putString(KEY_ESPRESSO_YIELD, state.espressoYieldGrams)
            } else {
                putString(KEY_BREW_YIELD, state.brewActualYieldMl)
                if (state.preparedPours.isNotEmpty()) {
                    putString(
                        KEY_BREW_POUR_WATERS,
                        state.preparedPours.take(5).joinToString("|") { it.targetWaterMl.trim() }
                    )
                }
            }
        }.apply()
    }
}
