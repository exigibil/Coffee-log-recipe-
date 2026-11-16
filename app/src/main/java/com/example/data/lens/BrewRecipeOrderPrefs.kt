package com.example.data.lens

import android.content.Context

enum class BrewParamField(val shortLabel: String) {
    DOSE("Dose"),
    GRIND("Grind"),
    YIELD("Yield"),
    TIME("Time")
}

object BrewRecipeOrderPrefs {
    private const val PREFS_NAME = "brew_recipe_order_prefs"
    private const val KEY_LAST_ORDER = "last_confirmed_order"

    val DEFAULT_ORDER: List<BrewParamField> = listOf(
        BrewParamField.DOSE,
        BrewParamField.GRIND,
        BrewParamField.YIELD,
        BrewParamField.TIME
    )

    fun loadPreferredOrder(context: Context?): List<BrewParamField> {
        if (context == null) return DEFAULT_ORDER
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_ORDER, null)
            ?: return DEFAULT_ORDER
        val parsed = raw.split(",")
            .mapNotNull { token -> BrewParamField.entries.find { it.name == token.trim() } }
        return if (parsed.size == 4 && parsed.toSet().size == 4) parsed else DEFAULT_ORDER
    }

    fun savePreferredOrder(context: Context?, order: List<BrewParamField>) {
        if (context == null) return
        if (order.size != 4 || order.toSet().size != 4) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_ORDER, order.joinToString(",") { it.name })
            .apply()
    }
}
