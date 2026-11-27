package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import org.json.JSONArray
import org.json.JSONObject

const val RECIPE_TYPE_ESPRESSO = "ESPRESSO"
const val RECIPE_TYPE_BREW = "BREW"

data class BrewPourStageRecord(
    val stepNumber: Int,
    val label: String,
    val waterMl: String = "",
    val timeSec: Int = 0,
    val snaps: Int? = null,
    val waitSec: Int = 0
)

object BrewRecipeCodec {
    fun encodePourStages(stages: List<BrewPourStageRecord>): String {
        if (stages.isEmpty()) return ""
        val arr = JSONArray()
        stages.forEachIndexed { idx, s ->
            val obj = JSONObject()
            obj.put("step", if (s.stepNumber > 0) s.stepNumber else idx + 1)
            obj.put("label", s.label.ifBlank { if (stages.size >= 2 && idx == 0) "Bloom" else "Pour ${idx + 1}" })
            obj.put("waterMl", s.waterMl.trim())
            obj.put("timeSec", s.timeSec.coerceAtLeast(0))
            if (s.snaps != null && s.snaps in 1..6) {
                obj.put("snaps", s.snaps)
            }
            val safeWait = s.waitSec.coerceIn(0, 600)
            if (safeWait > 0) {
                obj.put("waitSec", safeWait)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decodePourStages(json: String): List<BrewPourStageRecord> {
        val trimmed = json.trim()
        if (trimmed.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(trimmed)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val step = obj.optInt("step", i + 1).coerceAtLeast(1)
                    val label = obj.optString("label", "Pour $step").ifBlank { "Pour $step" }
                    val waterMl = obj.optString("waterMl", "")
                    val timeSec = obj.optInt("timeSec", 0).coerceAtLeast(0)
                    val snaps = if (obj.has("snaps")) obj.optInt("snaps", 0).coerceIn(0, 6).takeIf { it > 0 } else null
                    val waitSec = obj.optInt("waitSec", 0).coerceIn(0, 600)
                    add(
                        BrewPourStageRecord(
                            stepNumber = step,
                            label = label,
                            waterMl = waterMl,
                            timeSec = timeSec,
                            snaps = snaps,
                            waitSec = waitSec
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun sumPourTimeSeconds(stages: List<BrewPourStageRecord>): Int =
        stages.mapIndexed { idx, stage ->
            val pourTime = stage.timeSec.coerceAtLeast(0)
            val betweenWait = if (idx < stages.lastIndex) stage.waitSec.coerceIn(0, 600) else 0
            pourTime + betweenWait
        }.sum()

    fun sumPourWaterMl(stages: List<BrewPourStageRecord>): Int =
        stages.sumOf {
            it.waterMl.trim().replace(',', '.').toDoubleOrNull()?.toInt()?.coerceAtLeast(0) ?: 0
        }

    fun defaultStages(count: Int = 3): List<BrewPourStageRecord> {
        val safeCount = count.coerceIn(1, 5)
        return (1..safeCount).map { step ->
            val defaultMl = when {
                safeCount == 1 -> "250"
                step == 1 -> "50"
                step == 2 -> "100"
                step == 3 -> "100"
                step == 4 -> "75"
                else -> "60"
            }
            BrewPourStageRecord(
                stepNumber = step,
                label = if (safeCount >= 2 && step == 1) "Bloom" else "Pour $step",
                waterMl = defaultMl,
                timeSec = 0
            )
        }
    }
}

@Entity(
    tableName = "recipes",
    foreignKeys = [
        ForeignKey(
            entity = CoffeeEntity::class,
            parentColumns = ["id"],
            childColumns = ["coffeeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["coffeeId"])]
)
data class RecipeEntity(
    @PrimaryKey val id: String,
    val coffeeId: String,
    val grinder: String,
    val grinderType: String = "Original", // "Original" | "Upgrade"
    val grinderUpgrade: String = "",
    val machine: String = "",
    val dose: String = "",
    val yieldMl: String = "",
    val time: String = "",
    val grindSetting: String = "",
    val waterTemp: String = "",
    val roast: String = "",
    val notes: String = "",
    val isPublic: Boolean = false,
    val orderIndex: Int = 0,
    val recipeType: String = RECIPE_TYPE_ESPRESSO, // "ESPRESSO" | "BREW"
    val brewMethod: String = "", // e.g. "V60", "Snap", "Chemex"
    val targetWaterMl: String = "", // total target water ml for brew recipes
    val pourStagesJson: String = "", // JSON array of BrewPourStageRecord
    val waterPpm: String = "" // Water TDS in ppm (mg/L)
)

fun RecipeEntity.isBrewRecipe(): Boolean =
    recipeType.equals(RECIPE_TYPE_BREW, ignoreCase = true)

