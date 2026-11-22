package com.example.data.equipment

import android.content.SharedPreferences
import com.example.data.local.relation.CoffeeWithRecipes
import org.json.JSONArray

data class EquipmentMemoryState(
    val preferredGrinder: String = "",
    val preferredMachine: String = "",
    val rememberedGrinders: List<String> = emptyList(),
    val rememberedMachines: List<String> = emptyList()
)

object EquipmentPrefs {
    private const val KEY_PREFERRED_GRINDER = "equipment_preferred_grinder"
    private const val KEY_PREFERRED_MACHINE = "equipment_preferred_machine"
    private const val KEY_RECENT_GRINDERS = "equipment_recent_grinders"
    private const val KEY_RECENT_MACHINES = "equipment_recent_machines"
    private const val KEY_HIDDEN_GRINDERS = "equipment_hidden_grinders"
    private const val KEY_HIDDEN_MACHINES = "equipment_hidden_machines"
    private const val MAX_RECENT_ITEMS = 12

    fun normalizeEquipmentName(raw: String): String {
        return raw.trim().replace(Regex("""\s+"""), " ")
    }

    fun loadState(
        prefs: SharedPreferences,
        allCoffees: List<CoffeeWithRecipes> = emptyList()
    ): EquipmentMemoryState {
        val hiddenGrinderKeys = readJsonList(prefs.getString(KEY_HIDDEN_GRINDERS, null))
            .map { it.lowercase() }
            .toSet()
        val hiddenMachineKeys = readJsonList(prefs.getString(KEY_HIDDEN_MACHINES, null))
            .map { it.lowercase() }
            .toSet()

        val prefGrinder = normalizeEquipmentName(prefs.getString(KEY_PREFERRED_GRINDER, "").orEmpty())
            .takeIf { it.isNotBlank() && it.lowercase() !in hiddenGrinderKeys }
            .orEmpty()
        val prefMachine = normalizeEquipmentName(prefs.getString(KEY_PREFERRED_MACHINE, "").orEmpty())
            .takeIf { it.isNotBlank() && it.lowercase() !in hiddenMachineKeys }
            .orEmpty()

        val storedGrinders = readJsonList(prefs.getString(KEY_RECENT_GRINDERS, null))
            .filterNot { it.lowercase() in hiddenGrinderKeys }
        val storedMachines = readJsonList(prefs.getString(KEY_RECENT_MACHINES, null))
            .filterNot { it.lowercase() in hiddenMachineKeys }

        val dbGrinders = allCoffees
            .flatMap { it.recipes }
            .map { normalizeEquipmentName(it.grinder) }
            .filter { it.isNotBlank() && it.lowercase() !in hiddenGrinderKeys }
        val dbMachines = allCoffees
            .flatMap { it.recipes }
            .map { normalizeEquipmentName(it.machine) }
            .filter { it.isNotBlank() && it.lowercase() !in hiddenMachineKeys }

        val mergedGrinders = mergeUniqueCaseInsensitive(
            primary = listOfNotNull(prefGrinder.takeIf { it.isNotBlank() }) + storedGrinders,
            secondary = dbGrinders
        )
        val mergedMachines = mergeUniqueCaseInsensitive(
            primary = listOfNotNull(prefMachine.takeIf { it.isNotBlank() }) + storedMachines,
            secondary = dbMachines
        )

        return EquipmentMemoryState(
            preferredGrinder = prefGrinder.ifBlank { mergedGrinders.firstOrNull().orEmpty() },
            preferredMachine = prefMachine.ifBlank { mergedMachines.firstOrNull().orEmpty() },
            rememberedGrinders = mergedGrinders,
            rememberedMachines = mergedMachines
        )
    }

    fun rememberGrinder(prefs: SharedPreferences, rawValue: String) {
        val clean = normalizeEquipmentName(rawValue)
        if (clean.isBlank()) return
        val existing = readJsonList(prefs.getString(KEY_RECENT_GRINDERS, null))
        val updated = mergeUniqueCaseInsensitive(listOf(clean), existing).take(MAX_RECENT_ITEMS)
        val hidden = readJsonList(prefs.getString(KEY_HIDDEN_GRINDERS, null))
            .filterNot { it.equals(clean, ignoreCase = true) }
        prefs.edit()
            .putString(KEY_PREFERRED_GRINDER, clean)
            .putString(KEY_RECENT_GRINDERS, writeJsonList(updated))
            .putString(KEY_HIDDEN_GRINDERS, writeJsonList(hidden))
            .apply()
    }

    fun rememberMachine(prefs: SharedPreferences, rawValue: String) {
        val clean = normalizeEquipmentName(rawValue)
        if (clean.isBlank()) return
        val existing = readJsonList(prefs.getString(KEY_RECENT_MACHINES, null))
        val updated = mergeUniqueCaseInsensitive(listOf(clean), existing).take(MAX_RECENT_ITEMS)
        val hidden = readJsonList(prefs.getString(KEY_HIDDEN_MACHINES, null))
            .filterNot { it.equals(clean, ignoreCase = true) }
        prefs.edit()
            .putString(KEY_PREFERRED_MACHINE, clean)
            .putString(KEY_RECENT_MACHINES, writeJsonList(updated))
            .putString(KEY_HIDDEN_MACHINES, writeJsonList(hidden))
            .apply()
    }

    fun setPreferredGrinder(prefs: SharedPreferences, rawValue: String) {
        val clean = normalizeEquipmentName(rawValue)
        if (clean.isBlank()) {
            prefs.edit().putString(KEY_PREFERRED_GRINDER, "").apply()
        } else {
            rememberGrinder(prefs, clean)
        }
    }

    fun setPreferredMachine(prefs: SharedPreferences, rawValue: String) {
        val clean = normalizeEquipmentName(rawValue)
        if (clean.isBlank()) {
            prefs.edit().putString(KEY_PREFERRED_MACHINE, "").apply()
        } else {
            rememberMachine(prefs, clean)
        }
    }

    fun removeGrinder(prefs: SharedPreferences, rawValue: String) {
        val clean = normalizeEquipmentName(rawValue)
        if (clean.isBlank()) return
        val existing = readJsonList(prefs.getString(KEY_RECENT_GRINDERS, null))
            .filterNot { it.equals(clean, ignoreCase = true) }
        val hidden = mergeUniqueCaseInsensitive(
            primary = readJsonList(prefs.getString(KEY_HIDDEN_GRINDERS, null)),
            secondary = listOf(clean)
        )
        val currentPref = normalizeEquipmentName(prefs.getString(KEY_PREFERRED_GRINDER, "").orEmpty())
        val nextPref = if (currentPref.equals(clean, ignoreCase = true)) {
            existing.firstOrNull().orEmpty()
        } else {
            currentPref
        }
        prefs.edit()
            .putString(KEY_PREFERRED_GRINDER, nextPref)
            .putString(KEY_RECENT_GRINDERS, writeJsonList(existing))
            .putString(KEY_HIDDEN_GRINDERS, writeJsonList(hidden))
            .apply()
    }

    fun removeMachine(prefs: SharedPreferences, rawValue: String) {
        val clean = normalizeEquipmentName(rawValue)
        if (clean.isBlank()) return
        val existing = readJsonList(prefs.getString(KEY_RECENT_MACHINES, null))
            .filterNot { it.equals(clean, ignoreCase = true) }
        val hidden = mergeUniqueCaseInsensitive(
            primary = readJsonList(prefs.getString(KEY_HIDDEN_MACHINES, null)),
            secondary = listOf(clean)
        )
        val currentPref = normalizeEquipmentName(prefs.getString(KEY_PREFERRED_MACHINE, "").orEmpty())
        val nextPref = if (currentPref.equals(clean, ignoreCase = true)) {
            existing.firstOrNull().orEmpty()
        } else {
            currentPref
        }
        prefs.edit()
            .putString(KEY_PREFERRED_MACHINE, nextPref)
            .putString(KEY_RECENT_MACHINES, writeJsonList(existing))
            .putString(KEY_HIDDEN_MACHINES, writeJsonList(hidden))
            .apply()
    }

    private fun mergeUniqueCaseInsensitive(
        primary: List<String>,
        secondary: List<String>
    ): List<String> {
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<String>()
        for (raw in primary + secondary) {
            val clean = normalizeEquipmentName(raw)
            if (clean.isBlank()) continue
            val key = clean.lowercase()
            if (seen.add(key)) {
                result.add(clean)
            }
        }
        return result
    }

    private fun readJsonList(rawJson: String?): List<String> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val item = normalizeEquipmentName(arr.optString(i, ""))
                    if (item.isNotBlank()) add(item)
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun writeJsonList(items: List<String>): String {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        return arr.toString()
    }
}
