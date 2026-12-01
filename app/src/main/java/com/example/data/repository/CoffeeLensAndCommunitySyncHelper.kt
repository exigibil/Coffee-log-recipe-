package com.example.data.repository

import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.ParsedLensResult
import com.example.data.local.dao.CoffeeDao
import com.example.data.local.dao.RoasterDao
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RECIPE_TYPE_ESPRESSO
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.model.PublicRecipe
import com.example.data.origin.CoffeeCountries
import com.example.data.variety.CoffeeVarietyManager
import com.example.util.CoffeeDataScanner
import com.example.util.TempDisplayUnit
import com.example.util.TempUnitHelper
import com.example.util.WaterPpmHelper
import java.util.UUID

internal object CoffeeLensAndCommunitySyncHelper {

    suspend fun scanAndNormalizeExistingDatabaseCoffees(
        coffeeDao: CoffeeDao
    ): List<NormalizationSnapshot> {
        val existing = coffeeDao.getAllCoffeesList()
        val newSnapshots = mutableListOf<NormalizationSnapshot>()
        existing.forEach { cwr ->
            val scanned = CoffeeDataScanner.scanAndNormalize(cwr.coffee, deriveRegionFallback = false)
            if (scanned != cwr.coffee) {
                val changes = mutableListOf<String>()
                if (scanned.altitude != cwr.coffee.altitude) {
                    changes.add("Altitude: '${cwr.coffee.altitude.ifBlank { "None" }}' → '${scanned.altitude}'")
                }
                if (scanned.farm != cwr.coffee.farm) {
                    changes.add("Farm: '${cwr.coffee.farm.ifBlank { "None" }}' → '${scanned.farm}'")
                }
                if (scanned.originZone != cwr.coffee.originZone) {
                    changes.add("Region: '${cwr.coffee.originZone.ifBlank { "None" }}' → '${scanned.originZone}'")
                }
                if (scanned.name != cwr.coffee.name) {
                    changes.add("Name: '${cwr.coffee.name}' → '${scanned.name}'")
                }
                val snapshot = NormalizationSnapshot(
                    coffeeId = cwr.coffee.id,
                    coffeeName = cwr.coffee.name,
                    roaster = cwr.coffee.roaster,
                    before = cwr.coffee,
                    after = scanned,
                    changesSummary = changes.joinToString(" • ")
                )
                newSnapshots.add(snapshot)
                coffeeDao.updateCoffee(scanned)
            }
        }
        return newSnapshots
    }

    suspend fun updateCoffeeFromLens(
        coffeeDao: CoffeeDao,
        roasterDao: RoasterDao,
        addRoaster: suspend (String) -> Unit,
        addCustomRegion: suspend (String, String) -> Unit,
        coffeeId: String,
        result: ParsedLensResult
    ): CoffeeWithRecipes? {
        val cwr = coffeeDao.getCoffeeById(coffeeId) ?: return null
        val currentCoffee = cwr.coffee

        val rawCountry = result.originCountry.ifBlank { currentCoffee.displayCountry }
        val rawZone = result.originZone.ifBlank { currentCoffee.displayZone }
        val canonicalCountry = CoffeeCountries.findCountry(rawCountry)?.canonicalName ?: rawCountry
        val resolvedZone = if (result.originZone.isNotBlank()) {
            CoffeeCountries.resolveCanonicalRegionForCountry(canonicalCountry, rawZone)
                .ifBlank {
                    val otherMatch = CoffeeCountries.findCountryAndRegionAcrossAtlas(rawZone)
                    if (otherMatch != null && !otherMatch.first.canonicalName.equals(canonicalCountry, ignoreCase = true)) {
                        ""
                    } else {
                        rawZone
                    }
                }
        } else {
            rawZone
        }
        val newOrigin = if (canonicalCountry.isNotBlank() && resolvedZone.isNotBlank()) {
            "$canonicalCountry · $resolvedZone"
        } else if (result.origin.isNotBlank() && canonicalCountry.isBlank() && resolvedZone.isBlank()) {
            CoffeeMergeAndCleanupHelper.standardizeOriginText(result.origin)
        } else {
            canonicalCountry.ifBlank { resolvedZone }.ifBlank { currentCoffee.origin }
        }

        val trimmedRoaster = result.roaster.trim()
        if (trimmedRoaster.isNotEmpty()) {
            val existing = roasterDao.getRoastersList()
            if (!existing.any { it.name.equals(trimmedRoaster, ignoreCase = true) }) {
                addRoaster(trimmedRoaster)
            }
        }

        if (canonicalCountry.isNotBlank() && resolvedZone.isNotBlank()) {
            addCustomRegion(canonicalCountry, resolvedZone)
        }

        val validPassportUrl = CoffeeLensParser.normalizeValidHttpUrl(result.passportUrl)
        val updatedCoffee = currentCoffee.copy(
            roaster = if (trimmedRoaster.isNotEmpty()) trimmedRoaster else currentCoffee.roaster,
            name = result.name.ifBlank { currentCoffee.name },
            originCountry = canonicalCountry,
            originZone = resolvedZone,
            farm = if (result.farm.isNotBlank()) result.farm else currentCoffee.farm,
            altitude = if (result.altitude.isNotBlank()) result.altitude else currentCoffee.altitude,
            origin = newOrigin,
            process = result.process.ifBlank { currentCoffee.process },
            variety = if (result.variety.isNotBlank()) {
                CoffeeVarietyManager.standardizeVariety(result.variety)
            } else currentCoffee.variety,
            notes = if (result.notes.isNotBlank()) result.notes else currentCoffee.notes,
            digitalPassportUrl = validPassportUrl.ifBlank { currentCoffee.digitalPassportUrl },
            roastLevel = result.roastLevel.ifBlank { currentCoffee.roastLevel },
            updatedAt = System.currentTimeMillis()
        )
        coffeeDao.updateCoffee(updatedCoffee)

        val normalizedTemp = if (result.waterTemp.isNotBlank()) {
            val (parsedTemp, tempErr) = TempUnitHelper.parseValidatedBrewTempToCelsiusStorage(result.waterTemp, TempDisplayUnit.CELSIUS)
            if (tempErr != null) {
                throw java.lang.IllegalArgumentException(tempErr)
            }
            parsedTemp
        } else {
            cwr.recipes.firstOrNull()?.waterTemp.orEmpty()
        }

        fun cleanParam(v: String): String = v.lowercase()
            .replace("g", "")
            .replace("ml", "")
            .replace("sec", "")
            .replace("s", "")
            .trim()

        val scannedDose = cleanParam(result.dose)
        val scannedYield = cleanParam(result.yieldMl)
        val scannedTime = cleanParam(result.time)
        val scannedGrind = cleanParam(result.grindSetting)

        val hasParams = scannedDose.isNotBlank() || scannedYield.isNotBlank() ||
            scannedTime.isNotBlank() || scannedGrind.isNotBlank() || result.waterTemp.isNotBlank()

        if (hasParams) {
            val existingRecipe = cwr.recipes.firstOrNull()
            if (existingRecipe != null) {
                val updatedRecipe = existingRecipe.copy(
                    dose = result.dose.ifBlank { existingRecipe.dose },
                    yieldMl = result.yieldMl.ifBlank { existingRecipe.yieldMl },
                    time = result.time.ifBlank { existingRecipe.time },
                    grindSetting = result.grindSetting.ifBlank { existingRecipe.grindSetting },
                    waterTemp = normalizedTemp.ifBlank { existingRecipe.waterTemp },
                    grinder = result.grinder.ifBlank { existingRecipe.grinder },
                    machine = result.machine.ifBlank { existingRecipe.machine },
                    roast = result.roast.ifBlank { existingRecipe.roast },
                    notes = result.notes.ifBlank { existingRecipe.notes }
                )
                coffeeDao.updateRecipe(updatedRecipe)
            } else {
                val newRecipe = RecipeEntity(
                    id = "r_${UUID.randomUUID()}",
                    coffeeId = coffeeId,
                    grinder = result.grinder,
                    grinderType = result.grinderType.ifBlank { "Original" },
                    grinderUpgrade = result.grinderUpgrade,
                    machine = result.machine,
                    dose = result.dose,
                    yieldMl = result.yieldMl,
                    time = result.time,
                    grindSetting = result.grindSetting,
                    waterTemp = normalizedTemp,
                    roast = result.roast,
                    notes = result.notes,
                    orderIndex = 0
                )
                coffeeDao.insertRecipe(newRecipe)
            }
        }
        return coffeeDao.getCoffeeById(coffeeId)
    }

    suspend fun importPublicRecipe(
        coffeeDao: CoffeeDao,
        roasterDao: RoasterDao,
        addRoaster: suspend (String) -> Unit,
        publicRecipe: PublicRecipe
    ): String {
        val existingRoasters = roasterDao.getRoastersList()
        val matchedRoaster = existingRoasters.find { it.name.trim().equals(publicRecipe.roaster.trim(), ignoreCase = true) }
        val canonicalRoaster = if (matchedRoaster != null) {
            matchedRoaster.name
        } else {
            addRoaster(publicRecipe.roaster.trim())
            publicRecipe.roaster.trim()
        }

        val stdOrigin = CoffeeMergeAndCleanupHelper.standardizeOriginText(publicRecipe.origin).trim()
        val stdVariety = CoffeeVarietyManager.standardizeVariety(publicRecipe.variety).trim()
        val stdName = publicRecipe.coffeeName.trim()
        val key = CoffeeMatchingUtils.buildCoffeeMatchKey(
            roaster = canonicalRoaster,
            origin = stdOrigin,
            name = stdName
        )

        val existingCoffees = coffeeDao.getAllCoffeesList()
        val existingMatch = existingCoffees.find {
            CoffeeMatchingUtils.buildCoffeeMatchKey(
                roaster = it.coffee.roaster,
                origin = CoffeeMergeAndCleanupHelper.standardizeOriginText(it.coffee.origin),
                name = it.coffee.name
            ) == key
        }

        val sharedNotes = if (publicRecipe.notes.isNotBlank()) "${publicRecipe.notes} (Shared by ${publicRecipe.authorName})" else "Shared by ${publicRecipe.authorName}"

        if (existingMatch != null) {
            val targetCoffeeId = existingMatch.coffee.id
            val existingRecipe = existingMatch.recipes.find {
                it.grinder.trim().equals(publicRecipe.grinder.trim(), ignoreCase = true) &&
                    it.recipeType.equals(publicRecipe.recipeType, ignoreCase = true) &&
                    it.brewMethod.equals(publicRecipe.brewMethod, ignoreCase = true)
            }
            if (existingRecipe != null) {
                val updated = existingRecipe.copy(
                    grinderType = publicRecipe.grinderType,
                    grinderUpgrade = publicRecipe.grinderUpgrade,
                    machine = publicRecipe.machine,
                    dose = publicRecipe.dose,
                    yieldMl = publicRecipe.yieldMl,
                    time = publicRecipe.time,
                    grindSetting = publicRecipe.grindSetting,
                    roast = publicRecipe.roast,
                    notes = sharedNotes,
                    recipeType = publicRecipe.recipeType.ifBlank { RECIPE_TYPE_ESPRESSO },
                    brewMethod = publicRecipe.brewMethod,
                    targetWaterMl = publicRecipe.targetWaterMl,
                    pourStagesJson = publicRecipe.pourStagesJson,
                    waterPpm = WaterPpmHelper.normalizeForStorage(publicRecipe.waterPpm).ifBlank { existingRecipe.waterPpm }
                )
                coffeeDao.updateRecipe(updated)
            } else {
                val newRecipeId = "r" + System.currentTimeMillis() + "-" + (100..999).random()
                val newRecipe = RecipeEntity(
                    id = newRecipeId,
                    coffeeId = targetCoffeeId,
                    grinder = publicRecipe.grinder,
                    grinderType = publicRecipe.grinderType,
                    grinderUpgrade = publicRecipe.grinderUpgrade,
                    machine = publicRecipe.machine,
                    dose = publicRecipe.dose,
                    yieldMl = publicRecipe.yieldMl,
                    time = publicRecipe.time,
                    grindSetting = publicRecipe.grindSetting,
                    roast = publicRecipe.roast,
                    notes = sharedNotes,
                    isPublic = false,
                    orderIndex = existingMatch.recipes.size,
                    recipeType = publicRecipe.recipeType.ifBlank { RECIPE_TYPE_ESPRESSO },
                    brewMethod = publicRecipe.brewMethod,
                    targetWaterMl = publicRecipe.targetWaterMl,
                    pourStagesJson = publicRecipe.pourStagesJson,
                    waterPpm = WaterPpmHelper.normalizeForStorage(publicRecipe.waterPpm)
                )
                coffeeDao.insertRecipe(newRecipe)
            }
            return targetCoffeeId
        } else {
            val newCoffeeId = "c" + System.currentTimeMillis()
            val coffee = CoffeeEntity(
                id = newCoffeeId,
                roaster = canonicalRoaster,
                name = stdName,
                origin = stdOrigin,
                process = publicRecipe.process,
                variety = stdVariety,
                notes = publicRecipe.tastingNotes,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            coffeeDao.insertCoffee(coffee)

            val newRecipeId = "r" + System.currentTimeMillis() + "-" + (100..999).random()
            val newRecipe = RecipeEntity(
                id = newRecipeId,
                coffeeId = newCoffeeId,
                grinder = publicRecipe.grinder,
                grinderType = publicRecipe.grinderType,
                grinderUpgrade = publicRecipe.grinderUpgrade,
                machine = publicRecipe.machine,
                dose = publicRecipe.dose,
                yieldMl = publicRecipe.yieldMl,
                time = publicRecipe.time,
                grindSetting = publicRecipe.grindSetting,
                roast = publicRecipe.roast,
                notes = sharedNotes,
                isPublic = false,
                orderIndex = 0,
                recipeType = publicRecipe.recipeType.ifBlank { RECIPE_TYPE_ESPRESSO },
                brewMethod = publicRecipe.brewMethod,
                targetWaterMl = publicRecipe.targetWaterMl,
                pourStagesJson = publicRecipe.pourStagesJson,
                waterPpm = WaterPpmHelper.normalizeForStorage(publicRecipe.waterPpm)
            )
            coffeeDao.insertRecipe(newRecipe)
            return newCoffeeId
        }
    }
}
