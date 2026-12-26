package com.example.data.repository

import com.example.data.lens.CoffeeLensParser
import com.example.data.local.dao.AtomicStopwatchSaveResult
import com.example.data.local.dao.CoffeeDao
import com.example.data.local.dao.RoasterDao
import com.example.data.local.entity.BrewPourStageRecord
import com.example.data.local.entity.BrewRecipeCodec
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.EspressoExtractionCodec
import com.example.data.local.entity.RECIPE_TYPE_BREW
import com.example.data.local.entity.RecipeEntity
import com.example.data.origin.CoffeeCountries
import com.example.data.variety.CoffeeVarietyManager
import com.example.util.CoffeeDataScanner
import com.example.util.TempDisplayUnit
import com.example.util.TempUnitHelper
import com.example.util.WaterPpmHelper
import java.util.UUID

internal object CoffeeRecipeAndStopwatchHelper {

    suspend fun createRecipe(
        coffeeDao: CoffeeDao,
        coffeeId: String,
        recipe: RecipeEntity? = null
    ): RecipeEntity {
        val newId = "r_${UUID.randomUUID()}"
        val existingCount = coffeeDao.getRecipesForCoffee(coffeeId).size
        val newRecipe = recipe?.copy(
            id = newId,
            coffeeId = coffeeId,
            orderIndex = existingCount
        ) ?: RecipeEntity(
            id = newId,
            coffeeId = coffeeId,
            grinder = "",
            grinderType = "Original",
            grinderUpgrade = "",
            machine = "",
            dose = "",
            yieldMl = "",
            time = "",
            grindSetting = "",
            waterTemp = "",
            roast = "",
            orderIndex = existingCount
        )
        coffeeDao.insertRecipe(newRecipe)
        return newRecipe
    }

    suspend fun addBrewRecipe(
        coffeeDao: CoffeeDao,
        coffeeId: String,
        brewMethod: String = "V60"
    ): RecipeEntity {
        val starterStages = BrewRecipeCodec.defaultStages(3)
        val starterTargetMl = BrewRecipeCodec.sumPourWaterMl(starterStages).toString()
        val template = RecipeEntity(
            id = "r_${UUID.randomUUID()}",
            coffeeId = coffeeId,
            grinder = "",
            grinderType = "Original",
            grinderUpgrade = "",
            machine = "",
            dose = "15",
            yieldMl = starterTargetMl,
            time = "0s",
            grindSetting = "",
            waterTemp = "",
            roast = "Filter",
            notes = "",
            recipeType = RECIPE_TYPE_BREW,
            brewMethod = brewMethod,
            targetWaterMl = starterTargetMl,
            pourStagesJson = BrewRecipeCodec.encodePourStages(starterStages)
        )
        return createRecipe(coffeeDao, coffeeId, template)
    }

    suspend fun updateRecipe(coffeeDao: CoffeeDao, recipe: RecipeEntity) {
        require(recipe.id.isNotBlank()) { "Cannot update recipe without an id" }
        require(recipe.coffeeId.isNotBlank()) { "Cannot update recipe without a coffeeId" }
        val existing = coffeeDao.getRecipeById(recipe.id)
            ?: throw IllegalStateException("Recipe '${recipe.id}' does not exist; refusing to insert on update.")
        if (existing.coffeeId != recipe.coffeeId) {
            throw IllegalStateException("Recipe '${recipe.id}' belongs to '${existing.coffeeId}', not '${recipe.coffeeId}'.")
        }
        val rowsUpdated = coffeeDao.updateRecipe(recipe)
        if (rowsUpdated != 1) {
            throw IllegalStateException("Expected 1 updated row for recipe '${recipe.id}', got $rowsUpdated.")
        }
    }

    suspend fun updateRecipeField(
        coffeeDao: CoffeeDao,
        coffeeId: String,
        recipeId: String,
        field: String,
        value: String
    ) {
        val targetRecipe = coffeeDao.getRecipeById(recipeId)
            ?: throw IllegalStateException("Recipe '$recipeId' does not exist; cannot update '$field'.")
        if (targetRecipe.coffeeId != coffeeId) {
            throw IllegalStateException("Recipe '$recipeId' belongs to '${targetRecipe.coffeeId}', not '$coffeeId'.")
        }
        val normalizedValue = when (field) {
            "waterTemp" -> TempUnitHelper.parseUserInputToCelsiusStorage(value, TempDisplayUnit.CELSIUS)
            "waterPpm" -> WaterPpmHelper.normalizeForStorage(value)
            else -> value
        }
        val updated = when (field) {
            "grinder" -> targetRecipe.copy(grinder = normalizedValue)
            "grinderType" -> targetRecipe.copy(grinderType = normalizedValue)
            "grinderUpgrade" -> targetRecipe.copy(grinderUpgrade = normalizedValue)
            "machine" -> targetRecipe.copy(machine = normalizedValue)
            "dose" -> targetRecipe.copy(dose = normalizedValue)
            "yieldMl" -> targetRecipe.copy(yieldMl = normalizedValue)
            "time" -> targetRecipe.copy(time = normalizedValue)
            "grindSetting" -> targetRecipe.copy(grindSetting = normalizedValue)
            "waterTemp" -> targetRecipe.copy(waterTemp = normalizedValue)
            "waterPpm" -> targetRecipe.copy(waterPpm = normalizedValue)
            "roast" -> targetRecipe.copy(roast = normalizedValue)
            "notes" -> targetRecipe.copy(notes = normalizedValue)
            "isPublic" -> targetRecipe.copy(isPublic = normalizedValue.toBoolean())
            "recipeType" -> targetRecipe.copy(recipeType = normalizedValue)
            "brewMethod" -> targetRecipe.copy(brewMethod = normalizedValue)
            "targetWaterMl" -> targetRecipe.copy(targetWaterMl = normalizedValue)
            "pourStagesJson" -> {
                if (EspressoExtractionCodec.isEspressoStagesJson(normalizedValue)) {
                    val espressoStages = EspressoExtractionCodec.decodeStages(normalizedValue)
                    val sumSec = EspressoExtractionCodec.sumTimeSeconds(espressoStages)
                    targetRecipe.copy(
                        pourStagesJson = normalizedValue,
                        time = if (sumSec > 0) sumSec.toString() else targetRecipe.time
                    )
                } else if (normalizedValue.isBlank() &&
                    EspressoExtractionCodec.isEspressoStagesJson(targetRecipe.pourStagesJson)
                ) {
                    targetRecipe.copy(pourStagesJson = "")
                } else {
                    val decoded = BrewRecipeCodec.decodePourStages(normalizedValue)
                    if (decoded.isNotEmpty()) {
                        val sumSec = BrewRecipeCodec.sumPourTimeSeconds(decoded)
                        val sumMl = BrewRecipeCodec.sumPourWaterMl(decoded)
                        targetRecipe.copy(
                            pourStagesJson = normalizedValue,
                            time = "${sumSec}s",
                            targetWaterMl = if (sumMl > 0) sumMl.toString() else targetRecipe.targetWaterMl
                        )
                    } else {
                        targetRecipe.copy(pourStagesJson = normalizedValue)
                    }
                }
            }
            else -> targetRecipe
        }
        val rowsUpdated = coffeeDao.updateRecipe(updated)
        if (rowsUpdated != 1) {
            throw IllegalStateException("Expected 1 updated row for recipe '$recipeId', got $rowsUpdated.")
        }
    }

    suspend fun updateBrewPourStages(
        coffeeDao: CoffeeDao,
        coffeeId: String,
        recipeId: String,
        stages: List<BrewPourStageRecord>
    ) {
        val targetRecipe = coffeeDao.getRecipeById(recipeId)
            ?: throw IllegalStateException("Recipe '$recipeId' does not exist; cannot update pour stages.")
        if (targetRecipe.coffeeId != coffeeId) {
            throw IllegalStateException("Recipe '$recipeId' belongs to '${targetRecipe.coffeeId}', not '$coffeeId'.")
        }
        val isSnapRecipe = targetRecipe.brewMethod.equals("Snap", ignoreCase = true)
        val normalized = stages.mapIndexed { index, stage ->
            stage.copy(
                stepNumber = index + 1,
                label = stage.label.ifBlank { if (stages.size >= 2 && index == 0) "Bloom" else "Pour ${index + 1}" },
                timeSec = stage.timeSec.coerceAtLeast(0),
                snaps = if (isSnapRecipe) stage.snaps?.coerceIn(0, 6)?.takeIf { it > 0 } else null,
                waitSec = if (index < stages.lastIndex) stage.waitSec.coerceIn(0, 600) else 0
            )
        }
        val sumSec = BrewRecipeCodec.sumPourTimeSeconds(normalized)
        val sumMl = BrewRecipeCodec.sumPourWaterMl(normalized)
        val updated = targetRecipe.copy(
            recipeType = RECIPE_TYPE_BREW,
            pourStagesJson = BrewRecipeCodec.encodePourStages(normalized),
            time = "${sumSec}s",
            targetWaterMl = if (sumMl > 0) sumMl.toString() else targetRecipe.targetWaterMl
        )
        coffeeDao.updateRecipe(updated)
    }

    suspend fun saveStopwatchCoffeeOrAddRecipe(
        coffeeDao: CoffeeDao,
        roasterDao: RoasterDao,
        addRoaster: suspend (String) -> Unit,
        addCustomRegion: suspend (String, String) -> com.example.data.local.entity.CustomRegionEntity?,
        roaster: String,
        name: String,
        originCountry: String,
        originZone: String,
        process: String,
        variety: String,
        recipe: RecipeEntity
    ): AtomicStopwatchSaveResult {
        val trimmedRoaster = roaster.trim()
        if (trimmedRoaster.isNotEmpty() && !trimmedRoaster.equals("Unlabeled", ignoreCase = true)) {
            val existing = roasterDao.getRoastersList()
            if (existing.none { CoffeeMatchingUtils.normalizeMatchToken(it.name) == CoffeeMatchingUtils.normalizeMatchToken(trimmedRoaster) }) {
                addRoaster(trimmedRoaster)
            }
        }

        val cleanedVariety = CoffeeVarietyManager.standardizeVariety(variety)
        val rawCountry = originCountry.trim()
        val rawZone = originZone.trim()
        val canonicalCountry = CoffeeCountries.findCountry(rawCountry)?.canonicalName ?: rawCountry
        val resolvedZone = if (canonicalCountry.isNotBlank() && rawZone.isNotBlank()) {
            val atlasMatch = CoffeeCountries.resolveCanonicalRegionForCountry(canonicalCountry, rawZone)
            if (atlasMatch.isNotBlank()) atlasMatch else (addCustomRegion(canonicalCountry, rawZone)?.regionCanonical ?: rawZone)
        } else rawZone
        val fullOrigin = when {
            canonicalCountry.isNotBlank() && resolvedZone.isNotBlank() -> "$canonicalCountry · $resolvedZone"
            canonicalCountry.isNotBlank() -> canonicalCountry
            else -> resolvedZone
        }

        val candidateCoffee = CoffeeEntity(
            id = "c_${UUID.randomUUID()}",
            roaster = trimmedRoaster.ifBlank { "Unlabeled" },
            name = name.trim(),
            originCountry = canonicalCountry,
            originZone = resolvedZone,
            origin = fullOrigin,
            process = process.trim(),
            variety = cleanedVariety,
            notes = "",
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        val normalizedCandidate = CoffeeDataScanner.scanAndNormalize(candidateCoffee, deriveRegionFallback = false)

        return coffeeDao.saveStopwatchBrewAtomic(
            newCoffeeEntity = normalizedCandidate,
            recipeTemplate = recipe.copy(id = "r_${UUID.randomUUID()}")
        )
    }

    suspend fun saveStopwatchRecipeToExistingCoffee(
        coffeeDao: CoffeeDao,
        coffeeId: String,
        recipe: RecipeEntity,
        originCountry: String,
        originZone: String,
        process: String,
        variety: String
    ): AtomicStopwatchSaveResult? {
        val fullOrigin = listOf(originCountry.trim(), originZone.trim()).filter { it.isNotBlank() }.joinToString(" · ")
        return coffeeDao.saveStopwatchRecipeOnCoffeeAtomic(
            coffeeId = coffeeId,
            recipeTemplate = recipe.copy(id = "r_${UUID.randomUUID()}"),
            originCountry = originCountry.trim(),
            originZone = originZone.trim(),
            origin = fullOrigin,
            process = process.trim(),
            variety = CoffeeVarietyManager.standardizeVariety(variety)
        )
    }
}
