package com.example.data.lens

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.EnumMap

internal object CustomLabelPrefsStore {
    const val PREFS_NAME = "mlkit_coffee_label_custom_model"
    private const val KEY_EXAMPLES = "trained_examples_v1"
    private const val KEY_ALL_TARGET_WEIGHTS = "all_target_weights_v2"
    private const val KEY_ORIGIN_COUNTRY_WEIGHTS = "origin_country_weights_v1"
    private const val KEY_REGION_WEIGHTS = "region_weights_v1"
    private const val KEY_ELEVATION_WEIGHTS = "elevation_weights_v1"

    fun saveToPrefs(
        prefs: SharedPreferences?,
        examples: List<TrainedLabelExample>,
        deltaWeightsByTarget: EnumMap<CustomLabelTarget, MutableMap<String, Double>>
    ) {
        val editor = prefs?.edit() ?: return
        val exArr = JSONArray()
        examples.forEach { ex ->
            val obj = JSONObject()
            obj.put("target", ex.target.name)
            obj.put("rawLine", ex.rawLine)
            obj.put("neighborHeader", ex.neighborHeader)
            obj.put("correctedValue", ex.correctedValue)
            obj.put("trainedAtMs", ex.trainedAtMs)
            exArr.put(obj)
        }
        val allWeightsObj = JSONObject()
        for ((target, weights) in deltaWeightsByTarget) {
            if (weights.isNotEmpty()) {
                val wObj = JSONObject().apply { weights.forEach { (k, v) -> put(k, v) } }
                allWeightsObj.put(target.name, wObj)
            }
        }

        editor.putString(KEY_EXAMPLES, exArr.toString())
        editor.putString(KEY_ALL_TARGET_WEIGHTS, allWeightsObj.toString())
        editor.putString(KEY_ORIGIN_COUNTRY_WEIGHTS, JSONObject(deltaWeightsByTarget[CustomLabelTarget.ORIGIN_COUNTRY].orEmpty()).toString())
        editor.putString(KEY_REGION_WEIGHTS, JSONObject(deltaWeightsByTarget[CustomLabelTarget.REGION].orEmpty()).toString())
        editor.putString(KEY_ELEVATION_WEIGHTS, JSONObject(deltaWeightsByTarget[CustomLabelTarget.ELEVATION].orEmpty()).toString())
        editor.apply()
    }

    fun loadFromPrefs(
        prefs: SharedPreferences?,
        examples: MutableList<TrainedLabelExample>,
        deltaWeightsByTarget: EnumMap<CustomLabelTarget, MutableMap<String, Double>>
    ) {
        val p = prefs ?: return
        examples.clear()
        deltaWeightsByTarget.values.forEach { it.clear() }

        p.getString(KEY_EXAMPLES, null)?.let { raw ->
            try {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val targetName = obj.optString("target", "")
                    val target = CustomLabelTarget.entries.firstOrNull { it.name == targetName } ?: continue
                    val line = obj.optString("rawLine", "")
                    val hdr = obj.optString("neighborHeader", "")
                    val corr = obj.optString("correctedValue", "")
                    val ts = obj.optLong("trainedAtMs", 0L)
                    if (line.isNotBlank()) {
                        examples.add(TrainedLabelExample(target, line, hdr, corr, ts))
                    }
                }
            } catch (_: Throwable) {}
        }

        val loadedAll = p.getString(KEY_ALL_TARGET_WEIGHTS, null)?.let { raw ->
            try {
                val root = JSONObject(raw)
                root.keys().forEach { targetName ->
                    val target = CustomLabelTarget.entries.firstOrNull { it.name == targetName } ?: return@forEach
                    val wObj = root.optJSONObject(targetName) ?: return@forEach
                    val dest = deltaWeightsByTarget.getOrPut(target) { mutableMapOf() }
                    wObj.keys().forEach { k -> dest[k] = wObj.optDouble(k, 0.0) }
                }
                true
            } catch (_: Throwable) {
                false
            }
        } ?: false

        if (!loadedAll) {
            loadWeightMap(p, KEY_ORIGIN_COUNTRY_WEIGHTS, deltaWeightsByTarget.getOrPut(CustomLabelTarget.ORIGIN_COUNTRY) { mutableMapOf() })
            loadWeightMap(p, KEY_REGION_WEIGHTS, deltaWeightsByTarget.getOrPut(CustomLabelTarget.REGION) { mutableMapOf() })
            loadWeightMap(p, KEY_ELEVATION_WEIGHTS, deltaWeightsByTarget.getOrPut(CustomLabelTarget.ELEVATION) { mutableMapOf() })
        }
    }

    private fun loadWeightMap(p: SharedPreferences, key: String, dest: MutableMap<String, Double>) {
        p.getString(key, null)?.let { raw ->
            try {
                val obj = JSONObject(raw)
                obj.keys().forEach { k -> dest[k] = obj.optDouble(k, 0.0) }
            } catch (_: Throwable) {}
        }
    }
}
