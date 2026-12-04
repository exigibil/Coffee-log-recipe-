package com.example.data.repository

import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.ParsedLensResult
import com.example.data.local.dao.CoffeeDao
import com.example.data.local.dao.CustomRegionDao
import com.example.data.local.dao.RoasterDao
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.CustomRegionEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.buildCustomRegionId
import com.example.data.local.entity.extractCountry
import com.example.data.local.entity.extractZone
import com.example.data.origin.CoffeeCountries
import com.example.data.seed.SeedData
import com.example.data.variety.CoffeeVarietyManager
import com.example.util.CoffeeDataScanner
import com.example.util.SearchUtils
import java.util.UUID

internal object CoffeeSeedAndRoasterHelper {

    suspend fun addCustomRegion(
        customRegionDao: CustomRegionDao?,
        countryName: String,
        regionName: String
    ): CustomRegionEntity? {
        val country = CoffeeCountries.findCountry(countryName) ?: return null
        val cleaned = CoffeeCountries.cleanTitleCasePlace(regionName)
        if (!CoffeeCountries.isValidCustomPlaceName(cleaned)) return null

        val staticMatch = country.regions.any { region ->
            region.allNames().any {
                SearchUtils.normalize(it) == SearchUtils.normalize(cleaned)
            }
        }
        if (staticMatch) return null

        val entity = CustomRegionEntity(
            id = buildCustomRegionId(country.canonicalName, cleaned),
            countryCanonical = country.canonicalName,
            regionCanonical = cleaned,
            isCustom = true
        )
        customRegionDao?.upsertCustomRegion(entity)
        val registered = CoffeeCountries.registerCustomRegion(country.canonicalName, cleaned)
            ?: return entity
        return entity.copy(
            id = buildCustomRegionId(registered.first, registered.second),
            countryCanonical = registered.first,
            regionCanonical = registered.second
        )
    }

    suspend fun deleteCustomRegion(
        customRegionDao: CustomRegionDao?,
        countryName: String,
        regionName: String
    ): String? {
        val canonicalCountry = CoffeeCountries.findCountry(countryName)?.canonicalName ?: return null
        val cleanRegion = CoffeeCountries.cleanTitleCasePlace(regionName)
        if (cleanRegion.isBlank()) return null
        val id = buildCustomRegionId(canonicalCountry, cleanRegion)
        customRegionDao?.deleteCustomRegionById(id)
        customRegionDao?.deleteCustomRegionByName(canonicalCountry, cleanRegion)
        val removed = CoffeeCountries.unregisterCustomRegion(canonicalCountry, cleanRegion)
        return if (removed != null) buildCustomRegionId(removed.first, removed.second) else id
    }

    suspend fun mergeCustomRegions(
        customRegionDao: CustomRegionDao?,
        incoming: List<CustomRegionEntity>
    ) {
        if (incoming.isEmpty()) return
        val toPersist = mutableListOf<CustomRegionEntity>()
        for (item in incoming) {
            val country = CoffeeCountries.findCountry(item.countryCanonical)?.canonicalName ?: continue
            val cleaned = CoffeeCountries.cleanTitleCasePlace(item.regionCanonical)
            if (!CoffeeCountries.isValidCustomPlaceName(cleaned)) continue
            val registered = CoffeeCountries.registerCustomRegion(country, cleaned) ?: continue
            toPersist.add(
                CustomRegionEntity(
                    id = buildCustomRegionId(registered.first, registered.second),
                    countryCanonical = registered.first,
                    regionCanonical = registered.second,
                    isCustom = true,
                    createdAt = item.createdAt
                )
            )
        }
        if (toPersist.isNotEmpty()) {
            customRegionDao?.upsertCustomRegions(toPersist)
        }
    }

    suspend fun resetToSeedData(coffeeDao: CoffeeDao, roasterDao: RoasterDao) {
        coffeeDao.deleteAllRecipes()
        coffeeDao.deleteAllCoffees()
        roasterDao.deleteAllRoasters()

        val seedRoasters = SeedData.getInitialRoasters()
        roasterDao.insertRoasters(seedRoasters)

        val seedCoffees = SeedData.getInitialCoffeesWithRecipes()
        coffeeDao.insertCoffees(seedCoffees.map { it.coffee })
        coffeeDao.insertRecipes(seedCoffees.flatMap { it.recipes })
    }

    suspend fun syncRoastersWithCoffees(coffeeDao: CoffeeDao, roasterDao: RoasterDao): List<RoasterEntity> {
        val existing = roasterDao.getRoastersList()
        val existingNames = existing.map { it.name.trim().lowercase() }.toSet()
        val coffees = coffeeDao.getAllCoffeesList()
        val coffeeRoasterNames = coffees.map { it.coffee.roaster.trim() }
            .filter { it.isNotBlank() && it.lowercase() !in existingNames }
            .distinct()

        var maxOrder = existing.maxOfOrNull { it.orderIndex } ?: 0
        coffeeRoasterNames.forEach { rName ->
            maxOrder++
            val colors = SeedData.colorForRoaster(rName, existing.size + maxOrder)
            roasterDao.insertRoaster(
                RoasterEntity(
                    name = rName,
                    bgHex = colors.first,
                    textHex = colors.second,
                    chipHex = colors.third,
                    orderIndex = maxOrder
                )
            )
        }
        return roasterDao.getRoastersList()
    }

    suspend fun addRoaster(
        roasterDao: RoasterDao,
        name: String,
        bgHex: String? = null,
        textHex: String? = null,
        chipHex: String? = null
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val existing = roasterDao.getRoastersList()
        if (existing.any { it.name.equals(trimmed, ignoreCase = true) }) return

        val color = SeedData.colorForRoaster(trimmed, existing.size)
        roasterDao.insertRoaster(
            RoasterEntity(
                name = trimmed,
                bgHex = bgHex ?: color.first,
                textHex = textHex ?: color.second,
                chipHex = chipHex ?: color.third,
                orderIndex = existing.size
            )
        )
    }

    suspend fun renameRoaster(
        coffeeDao: CoffeeDao,
        roasterDao: RoasterDao,
        oldName: String,
        newName: String
    ) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty() || trimmed == oldName) return

        val existing = roasterDao.getRoastersList()
        val alreadyExists = existing.any { it.name.equals(trimmed, ignoreCase = true) }

        coffeeDao.updateRoasterName(oldName, trimmed)

        if (alreadyExists) {
            roasterDao.deleteRoasterByName(oldName)
        } else {
            val oldEntity = existing.find { it.name == oldName }
            val newEntity = RoasterEntity(
                name = trimmed,
                bgHex = oldEntity?.bgHex ?: SeedData.COLOR_POOL[0].first,
                textHex = oldEntity?.textHex ?: SeedData.COLOR_POOL[0].second,
                chipHex = oldEntity?.chipHex ?: SeedData.COLOR_POOL[0].third,
                orderIndex = oldEntity?.orderIndex ?: existing.size
            )
            roasterDao.deleteRoasterByName(oldName)
            roasterDao.insertRoaster(newEntity)
        }
    }

    suspend fun addCoffee(
        coffeeDao: CoffeeDao,
        roasterDao: RoasterDao,
        customRegionDao: CustomRegionDao?,
        roaster: String,
        name: String,
        originCountry: String,
        originZone: String,
        farm: String,
        altitude: String,
        origin: String,
        process: String,
        variety: String,
        notes: String,
        recipe: RecipeEntity?,
        digitalPassportUrl: String,
        roastLevel: String
    ): String {
        val trimmedRoaster = roaster.trim()
        if (trimmedRoaster.isNotEmpty()) {
            val existing = roasterDao.getRoastersList()
            if (!existing.any { it.name.equals(trimmedRoaster, ignoreCase = true) }) {
                addRoaster(roasterDao, trimmedRoaster)
            }
        }

        val coffeeId = "c_${UUID.randomUUID()}"
        val cleanedVariety = CoffeeVarietyManager.standardizeVariety(variety)
        val rawCountry = originCountry.ifBlank { extractCountry(origin) }.trim()
        val rawZone = originZone.ifBlank { extractZone(origin) }.trim()
        val canonicalCountry = CoffeeCountries.findCountry(rawCountry)?.canonicalName ?: rawCountry
        val resolvedZone = if (canonicalCountry.isNotBlank() && rawZone.isNotBlank()) {
            val atlasMatch = CoffeeCountries.resolveCanonicalRegionForCountry(canonicalCountry, rawZone)
            if (atlasMatch.isNotBlank()) {
                atlasMatch
            } else {
                val otherCountryMatch = CoffeeCountries.findCountryAndRegionAcrossAtlas(rawZone)
                if (otherCountryMatch != null && !otherCountryMatch.first.canonicalName.equals(canonicalCountry, ignoreCase = true)) {
                    ""
                } else {
                    addCustomRegion(customRegionDao, canonicalCountry, rawZone)?.regionCanonical ?: rawZone
                }
            }
        } else {
            rawZone
        }

        val fullOrigin = when {
            origin.isNotBlank() && canonicalCountry.isBlank() && resolvedZone.isBlank() -> CoffeeMergeAndCleanupHelper.standardizeOriginText(origin)
            canonicalCountry.isNotBlank() && resolvedZone.isNotBlank() -> "$canonicalCountry · $resolvedZone"
            canonicalCountry.isNotBlank() -> canonicalCountry
            else -> resolvedZone
        }
        val validPassportUrl = CoffeeLensParser.normalizeValidHttpUrl(digitalPassportUrl)
        val rawCoffee = CoffeeEntity(
            id = coffeeId,
            roaster = trimmedRoaster.ifBlank { "Unlabeled" },
            name = name,
            originCountry = canonicalCountry,
            originZone = resolvedZone,
            farm = farm,
            altitude = altitude,
            origin = fullOrigin,
            process = process,
            variety = cleanedVariety,
            notes = notes,
            digitalPassportUrl = validPassportUrl,
            roastLevel = roastLevel.trim(),
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        val coffee = CoffeeDataScanner.scanAndNormalize(rawCoffee, deriveRegionFallback = false)
        coffeeDao.insertCoffee(coffee)

        val recipeToAdd = recipe?.copy(id = "r_${UUID.randomUUID()}", coffeeId = coffeeId)
            ?: RecipeEntity(
                id = "r_${UUID.randomUUID()}",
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
                roast = ""
            )
        coffeeDao.insertRecipe(recipeToAdd)
        return coffeeId
    }

    suspend fun upsertCoffeeFromLens(
        coffeeDao: CoffeeDao,
        roasterDao: RoasterDao,
        customRegionDao: CustomRegionDao?,
        result: ParsedLensResult,
        updateExisting: suspend (String, ParsedLensResult) -> Any?
    ): String {
        val scanName = result.name.trim().lowercase()
        val scanRoaster = result.roaster.trim().lowercase()
        val scanCountry = result.originCountry.trim().lowercase()

        val existingCoffees = coffeeDao.getAllCoffeesList()
        val existingMatch = if (scanName.isNotBlank() && scanName != "scanned coffee") {
            existingCoffees.firstOrNull { cwr ->
                val cName = cwr.coffee.name.trim().lowercase()
                val cRoaster = cwr.coffee.roaster.trim().lowercase()
                val cCountry = cwr.coffee.displayCountry.trim().lowercase()
                val nameMatches = cName == scanName
                val roasterCompatible = scanRoaster.isBlank() ||
                    cRoaster == scanRoaster ||
                    cRoaster == "unlabeled"
                val countryCompatible = scanCountry.isBlank() ||
                    cCountry.isBlank() ||
                    cCountry == scanCountry
                nameMatches && roasterCompatible && countryCompatible
            }
        } else null

        if (existingMatch != null) {
            updateExisting(existingMatch.coffee.id, result)
            return existingMatch.coffee.id
        }

        val recipe = RecipeEntity(
            id = "r_${UUID.randomUUID()}",
            coffeeId = "",
            grinder = result.grinder,
            grinderType = result.grinderType,
            grinderUpgrade = result.grinderUpgrade,
            machine = result.machine,
            dose = result.dose,
            yieldMl = result.yieldMl,
            time = result.time,
            grindSetting = result.grindSetting,
            waterTemp = result.waterTemp,
            roast = result.roast,
            notes = result.notes
        )
        return addCoffee(
            coffeeDao = coffeeDao,
            roasterDao = roasterDao,
            customRegionDao = customRegionDao,
            roaster = result.roaster,
            name = result.name.ifBlank { "Scanned Coffee" },
            originCountry = result.originCountry,
            originZone = result.originZone,
            farm = result.farm,
            altitude = result.altitude,
            origin = result.origin,
            process = result.process,
            variety = result.variety,
            notes = result.notes,
            recipe = recipe,
            digitalPassportUrl = CoffeeLensParser.normalizeValidHttpUrl(result.passportUrl),
            roastLevel = result.roastLevel
        )
    }
}
