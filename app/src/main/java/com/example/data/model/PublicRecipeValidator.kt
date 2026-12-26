package com.example.data.model

import com.example.data.local.entity.EspressoExtractionCodec
import com.example.data.local.entity.RECIPE_TYPE_BREW
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.isBrewRecipe

/**
 * Single source of truth for whether a recipe has the minimum required fields
 * to be published to or displayed in Community Recipes.
 */
object PublicRecipeValidator {

    private val PLACEHOLDER_VALUES = setOf("-", "--", "—", "n/a", "na", "none", "null", "?")
    private val TIME_MM_SS_REGEX = Regex("^(\\d+)\\s*:\\s*(\\d{1,2})$")
    private val NUMBER_REGEX = Regex("\\d+(?:[.,]\\d+)?")

    fun hasMeaningfulGrinder(raw: String): Boolean {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return false
        return cleaned.lowercase() !in PLACEHOLDER_VALUES
    }

    fun hasPositiveMeasure(raw: String): Boolean {
        val cleaned = raw.trim()
        if (cleaned.isEmpty() || cleaned.lowercase() in PLACEHOLDER_VALUES) return false
        val match = NUMBER_REGEX.find(cleaned) ?: return false
        val value = match.value.replace(',', '.').toDoubleOrNull() ?: return false
        return value > 0.0
    }

    fun hasPositiveTime(raw: String): Boolean {
        val cleaned = raw.trim().lowercase()
        if (cleaned.isEmpty() || cleaned in PLACEHOLDER_VALUES) return false
        val mmSs = TIME_MM_SS_REGEX.matchEntire(cleaned)
        if (mmSs != null) {
            val mins = mmSs.groupValues[1].toIntOrNull() ?: 0
            val secs = mmSs.groupValues[2].toIntOrNull() ?: 0
            return (mins * 60 + secs) > 0
        }
        val match = NUMBER_REGEX.find(cleaned) ?: return false
        val value = match.value.replace(',', '.').toDoubleOrNull() ?: return false
        return value > 0.0
    }

    fun hasYieldValue(isBrew: Boolean, yieldMl: String, targetWaterMl: String): Boolean {
        return if (isBrew) {
            hasPositiveMeasure(yieldMl) || hasPositiveMeasure(targetWaterMl)
        } else {
            hasPositiveMeasure(yieldMl)
        }
    }

    fun missingPublishFields(
        isBrew: Boolean,
        dose: String,
        yieldMl: String,
        targetWaterMl: String,
        time: String,
        grinder: String
    ): List<String> = buildList {
        if (!hasPositiveMeasure(dose)) add("Dose")
        if (!hasYieldValue(isBrew, yieldMl, targetWaterMl)) add("Yield")
        if (!hasPositiveTime(time)) add("Time")
        if (!hasMeaningfulGrinder(grinder)) add("Grinder")
    }

    fun missingPublishFields(recipe: RecipeEntity): List<String> = missingPublishFields(
        isBrew = recipe.isBrewRecipe(),
        dose = recipe.dose,
        yieldMl = recipe.yieldMl,
        targetWaterMl = recipe.targetWaterMl,
        time = recipe.time,
        grinder = recipe.grinder
    )

    fun missingPublishFields(recipe: PublicRecipe): List<String> {
        val hasStages = recipe.pourStagesJson.isNotBlank() &&
            recipe.pourStagesJson.trim() != "[]" &&
            !EspressoExtractionCodec.isEspressoStagesJson(recipe.pourStagesJson)
        val isBrew = recipe.recipeType.equals(RECIPE_TYPE_BREW, ignoreCase = true) ||
            recipe.brewMethod.isNotBlank() ||
            hasStages
        return missingPublishFields(
            isBrew = isBrew,
            dose = recipe.dose,
            yieldMl = recipe.yieldMl,
            targetWaterMl = recipe.targetWaterMl,
            time = recipe.time,
            grinder = recipe.grinder
        )
    }

    fun isCompleteForCommunity(recipe: RecipeEntity): Boolean =
        missingPublishFields(recipe).isEmpty()

    fun isCompleteForCommunity(recipe: PublicRecipe): Boolean =
        missingPublishFields(recipe).isEmpty()

    fun formatMissingFieldsMessage(missing: List<String>, autoUnpublished: Boolean = false): String {
        val listText = missing.joinToString(", ")
        return if (autoUnpublished) {
            "Recipe set to Private: missing $listText required for Community."
        } else {
            "Complete $listText before making this recipe public."
        }
    }

    /**
     * Checks a recipe being saved or toggled. If it has [RecipeEntity.isPublic] == true
     * while missing required community fields, returns a copy with `isPublic = false`
     * plus a user-facing explanation message.
     */
    fun enforceCommunityRequirements(
        recipe: RecipeEntity,
        explicitPublishAttempt: Boolean = false
    ): Pair<RecipeEntity, String?> {
        if (!recipe.isPublic) return recipe to null
        val missing = missingPublishFields(recipe)
        if (missing.isEmpty()) return recipe to null
        val msg = formatMissingFieldsMessage(missing, autoUnpublished = !explicitPublishAttempt)
        return recipe.copy(isPublic = false) to msg
    }

    fun formatTimeForDisplay(rawTime: String): String {
        val cleaned = rawTime.trim()
        if (cleaned.isEmpty()) return ""
        return if (
            cleaned.endsWith("s", ignoreCase = true) ||
            cleaned.contains(":") ||
            cleaned.contains("m", ignoreCase = true)
        ) {
            cleaned
        } else {
            "${cleaned}s"
        }
    }

    fun formatYieldForDisplay(isBrew: Boolean, yieldMl: String, targetWaterMl: String): String {
        val rawYield = yieldMl.trim()
        val rawTarget = targetWaterMl.trim()
        return if (isBrew) {
            when {
                hasPositiveMeasure(rawYield) -> "${rawYield}ml"
                hasPositiveMeasure(rawTarget) -> "${rawTarget}ml"
                else -> ""
            }
        } else {
            if (hasPositiveMeasure(rawYield)) "${rawYield}g" else ""
        }
    }

    fun formatRatio(doseRaw: String, outputRaw: String): String? {
        val dose = NUMBER_REGEX.find(doseRaw.trim())?.value?.replace(',', '.')?.toDoubleOrNull() ?: return null
        val output = NUMBER_REGEX.find(outputRaw.trim())?.value?.replace(',', '.')?.toDoubleOrNull() ?: return null
        if (dose <= 0.0 || output <= 0.0) return null
        val ratio = output / dose
        val formatted = if (ratio >= 10.0) {
            String.format(java.util.Locale.US, "%.1f", ratio)
        } else {
            String.format(java.util.Locale.US, "%.2f", ratio).trimEnd('0').trimEnd('.')
        }
        return "1:$formatted"
    }
}
