package com.example.data.local.entity

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Single extraction stage for an Espresso recipe (Pre-infusion or Infusion 1..5).
 * Pressure is strictly constrained to [EspressoExtractionCodec.MIN_BAR]..[EspressoExtractionCodec.MAX_BAR].
 */
data class EspressoExtractionStage(
    val step: Int,
    val label: String,
    val timeSec: Int = 0,
    val bar: Double = EspressoExtractionCodec.DEFAULT_INFUSION_BAR
)

object EspressoExtractionCodec {

    const val KIND_ESPRESSO_PRESSURE = "espresso_pressure"
    const val MIN_BAR = 1.0
    const val MAX_BAR = 9.0
    const val DEFAULT_PREINFUSION_BAR = 2.0
    const val DEFAULT_INFUSION_BAR = 9.0
    const val MAX_INFUSION_STAGES = 5
    const val MAX_STAGE_TIME_SEC = 600

    fun isEspressoStagesJson(json: String): Boolean {
        val trimmed = json.trim()
        if (!trimmed.startsWith("{")) return false
        return runCatching {
            JSONObject(trimmed).optString("kind") == KIND_ESPRESSO_PRESSURE
        }.getOrDefault(false)
    }

    fun normalizeBar(raw: Double): Double {
        val clamped = raw.coerceIn(MIN_BAR, MAX_BAR)
        return (clamped * 10.0).roundToInt() / 10.0
    }

    fun parseBar(raw: String): Double? {
        val cleaned = raw.trim().replace(',', '.')
        if (cleaned.isEmpty()) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        if (!value.isFinite() || value < MIN_BAR || value > MAX_BAR) return null
        return (value * 10.0).roundToInt() / 10.0
    }

    fun parseTimeSec(raw: String): Int? {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return 0
        val value = cleaned.toIntOrNull() ?: return null
        return value.takeIf { it in 0..MAX_STAGE_TIME_SEC }
    }

    fun formatBar(bar: Double): String {
        val safe = normalizeBar(bar)
        val rounded = safe.roundToInt()
        return if (abs(safe - rounded) < 0.001) {
            rounded.toString()
        } else {
            String.format(Locale.US, "%.1f", safe)
        }
    }

    fun stageLabelForStep(step: Int): String =
        if (step <= 0) "Pre-infusion" else "Infusion $step"

    fun defaultStages(): List<EspressoExtractionStage> = listOf(
        EspressoExtractionStage(
            step = 0,
            label = stageLabelForStep(0),
            timeSec = 0,
            bar = DEFAULT_PREINFUSION_BAR
        ),
        EspressoExtractionStage(
            step = 1,
            label = stageLabelForStep(1),
            timeSec = 0,
            bar = DEFAULT_INFUSION_BAR
        )
    )

    fun normalizeStages(stages: List<EspressoExtractionStage>): List<EspressoExtractionStage> {
        if (stages.isEmpty()) return emptyList()
        val preInfusion = stages.firstOrNull { it.step == 0 } ?: EspressoExtractionStage(
            step = 0,
            label = stageLabelForStep(0),
            timeSec = 0,
            bar = DEFAULT_PREINFUSION_BAR
        )
        val infusions = stages
            .filter { it.step > 0 }
            .take(MAX_INFUSION_STAGES)
            .mapIndexed { idx, stage ->
                val stepNum = idx + 1
                stage.copy(
                    step = stepNum,
                    label = stageLabelForStep(stepNum),
                    timeSec = stage.timeSec.coerceIn(0, MAX_STAGE_TIME_SEC),
                    bar = normalizeBar(stage.bar)
                )
            }
        return buildList {
            add(
                preInfusion.copy(
                    step = 0,
                    label = stageLabelForStep(0),
                    timeSec = preInfusion.timeSec.coerceIn(0, MAX_STAGE_TIME_SEC),
                    bar = normalizeBar(preInfusion.bar)
                )
            )
            addAll(infusions)
        }
    }

    fun encodeStages(stages: List<EspressoExtractionStage>): String {
        val normalized = normalizeStages(stages)
        if (normalized.isEmpty()) return ""
        val arr = JSONArray()
        normalized.forEach { stage ->
            arr.put(
                JSONObject().apply {
                    put("step", stage.step)
                    put("label", stage.label)
                    put("timeSec", stage.timeSec)
                    put("bar", stage.bar)
                }
            )
        }
        return JSONObject().apply {
            put("kind", KIND_ESPRESSO_PRESSURE)
            put("stages", arr)
        }.toString()
    }

    fun decodeStages(json: String): List<EspressoExtractionStage> {
        val trimmed = json.trim()
        if (!trimmed.startsWith("{")) return emptyList()
        return try {
            val root = JSONObject(trimmed)
            if (root.optString("kind") != KIND_ESPRESSO_PRESSURE) return emptyList()
            val arr = root.optJSONArray("stages") ?: return emptyList()
            val parsed = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val step = obj.optInt("step", i).coerceIn(0, MAX_INFUSION_STAGES)
                    val label = obj.optString("label", stageLabelForStep(step)).ifBlank { stageLabelForStep(step) }
                    val timeSec = obj.optInt("timeSec", 0).coerceIn(0, MAX_STAGE_TIME_SEC)
                    val bar = normalizeBar(obj.optDouble("bar", if (step == 0) DEFAULT_PREINFUSION_BAR else DEFAULT_INFUSION_BAR))
                    add(EspressoExtractionStage(step = step, label = label, timeSec = timeSec, bar = bar))
                }
            }
            normalizeStages(parsed)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun sumTimeSeconds(stages: List<EspressoExtractionStage>): Int =
        stages.sumOf { it.timeSec.coerceIn(0, MAX_STAGE_TIME_SEC) }

    fun formatShareLines(stages: List<EspressoExtractionStage>): List<String> {
        val visible = normalizeStages(stages).filter { it.timeSec > 0 }
        if (visible.isEmpty()) return emptyList()
        return buildList {
            add("Extraction Stages:")
            visible.forEach { stage ->
                add("  • ${stage.label}: ${stage.timeSec}s · ${formatBar(stage.bar)} bar")
            }
        }
    }
}
