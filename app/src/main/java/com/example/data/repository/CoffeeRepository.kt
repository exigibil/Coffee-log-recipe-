package com.example.data.repository

import com.example.data.local.dao.AtomicDuplicateMergeResult
import com.example.data.local.dao.AtomicStopwatchSaveResult
import com.example.data.local.dao.CoffeeDao
import com.example.data.local.dao.CustomRegionDao
import com.example.data.local.dao.RoasterDao
import com.example.data.local.entity.BrewPourStageRecord
import com.example.data.local.entity.BrewRecipeCodec
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.CustomRegionEntity
import com.example.data.local.entity.RECIPE_TYPE_BREW
import com.example.data.local.entity.RECIPE_TYPE_ESPRESSO
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.buildCustomRegionId
import com.example.data.local.entity.isBrewRecipe
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.ParsedLensResult
import com.example.data.origin.CoffeeCountries
import com.example.data.seed.SeedData
import com.example.data.variety.CoffeeVarietyManager
import com.example.util.TempDisplayUnit
import com.example.util.TempUnitHelper
import com.example.util.WaterPpmHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import android.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

enum class ImportMode {
    REPLACE,
    MERGE
}

data class MergeStats(
    val coffeesInserted: Int = 0,
    val coffeesMerged: Int = 0,
    val recipesInserted: Int = 0,
    val recipesUpserted: Int = 0,
    val roastersAdded: Int = 0
)

data class NormalizationSnapshot(
    val id: String = java.util.UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val coffeeId: String,
    val coffeeName: String,
    val roaster: String,
    val before: CoffeeEntity,
    val after: CoffeeEntity,
    val changesSummary: String,
    val isReverted: Boolean = false
)

data class DuplicateRecipeGroup(
    val coffeeId: String,
    val coffeeName: String,
    val roaster: String,
    val keeper: RecipeEntity,
    val duplicates: List<RecipeEntity>
)

data class DuplicateCoffeeGroup(
    val keeper: CoffeeWithRecipes,
    val extras: List<CoffeeWithRecipes>
) {
    val totalRecipesToMove: Int
        get() = extras.sumOf { it.recipes.size }
}

data class AutoNoteCleanupCandidate(
    val coffeeId: String,
    val coffeeName: String,
    val roaster: String,
    val recipeId: String,
    val recipeLabel: String,
    val originalNotes: String,
    val cleanedNotes: String
)

class CoffeeRepository(
    private val coffeeDao: CoffeeDao,
    private val roasterDao: RoasterDao,
    coroutineScope: CoroutineScope = CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO),
    private val customRegionDao: CustomRegionDao? = null,
    private val shouldSeedWhenEmpty: () -> Boolean = { true }
) {
    val allCoffees: Flow<List<CoffeeWithRecipes>> = coffeeDao.getAllCoffees()
    val allRoasters: Flow<List<RoasterEntity>> = roasterDao.getAllRoasters()
    val allCustomRegions: Flow<List<CustomRegionEntity>> =
        customRegionDao?.observeAllCustomRegions() ?: flowOf(emptyList())

    fun searchCoffeesOffline(query: String): Flow<List<CoffeeWithRecipes>> =
        coffeeDao.searchCoffeesOffline(query.trim())

    fun getCoffeesByRoasterOffline(roaster: String): Flow<List<CoffeeWithRecipes>> =
        coffeeDao.getCoffeesByRoasterOffline(roaster)

    private val _normalizationHistory = kotlinx.coroutines.flow.MutableStateFlow<List<NormalizationSnapshot>>(emptyList())
    val normalizationHistory: kotlinx.coroutines.flow.StateFlow<List<NormalizationSnapshot>> = _normalizationHistory

    private val initialSeedReady = kotlinx.coroutines.CompletableDeferred<Unit>()
    @Volatile
    var lastInitError: Throwable? = null
        private set

    suspend fun awaitInitialSeed() = initialSeedReady.await()

    init {
        coroutineScope.launch(Dispatchers.IO) {
            try {
                if (customRegionDao != null) {
                    CoffeeCountries.syncCustomRegions(customRegionDao.getAllCustomRegions())
                    launch {
                        try {
                            customRegionDao.observeAllCustomRegions().collectLatest { list ->
                                CoffeeCountries.syncCustomRegions(list)
                            }
                        } catch (ce: kotlinx.coroutines.CancellationException) {
                            throw ce
                        } catch (t: Throwable) {
                            android.util.Log.e("CoffeeRepository", "Custom region observer failed", t)
                        }
                    }
                }
                initSeedIfNeeded()
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (t: Throwable) {
                lastInitError = t
                android.util.Log.e("CoffeeRepository", "Initial repository setup failed", t)
            } finally {
                initialSeedReady.complete(Unit)
            }
        }
    }

    suspend fun addCustomRegion(countryName: String, regionName: String): CustomRegionEntity? = withContext(Dispatchers.IO) {
        val country = CoffeeCountries.findCountry(countryName) ?: return@withContext null
        val cleaned = CoffeeCountries.cleanTitleCasePlace(regionName)
        if (!CoffeeCountries.isValidCustomPlaceName(cleaned)) return@withContext null

        // If already in static Atlas, do not create a custom duplicate
        val staticMatch = country.regions.any { region ->
            region.allNames().any {
                com.example.util.SearchUtils.normalize(it) == com.example.util.SearchUtils.normalize(cleaned)
            }
        }
        if (staticMatch) return@withContext null

        val registered = CoffeeCountries.registerCustomRegion(country.canonicalName, cleaned)
            ?: return@withContext null
        val entity = CustomRegionEntity(
            id = buildCustomRegionId(registered.first, registered.second),
            countryCanonical = registered.first,
            regionCanonical = registered.second,
            isCustom = true
        )
        customRegionDao?.upsertCustomRegion(entity)
        entity
    }

    suspend fun mergeCustomRegions(incoming: List<CustomRegionEntity>) = withContext(Dispatchers.IO) {
        if (incoming.isEmpty()) return@withContext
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

    suspend fun initSeedIfNeeded() = withContext(Dispatchers.IO) {
        val count = coffeeDao.getCoffeeCount()
        val roasterCount = roasterDao.getRoasterCount()
        if (count == 0) {
            if (shouldSeedWhenEmpty()) {
                resetToSeedData()
            }
        } else {
            if (roasterCount == 0) {
                roasterDao.insertRoasters(SeedData.getInitialRoasters())
            }
            syncRoastersWithCoffees()
            scanAndNormalizeExistingDatabaseCoffees()
        }
    }

    suspend fun scanAndNormalizeExistingDatabaseCoffees(): List<NormalizationSnapshot> = withContext(Dispatchers.IO) {
        val existing = coffeeDao.getAllCoffeesList()
        val newSnapshots = mutableListOf<NormalizationSnapshot>()
        existing.forEach { cwr ->
            val scanned = com.example.util.CoffeeDataScanner.scanAndNormalize(cwr.coffee, deriveRegionFallback = false)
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
                val summary = changes.joinToString(" • ")

                val snapshot = NormalizationSnapshot(
                    coffeeId = cwr.coffee.id,
                    coffeeName = cwr.coffee.name,
                    roaster = cwr.coffee.roaster,
                    before = cwr.coffee,
                    after = scanned,
                    changesSummary = summary
                )
                newSnapshots.add(snapshot)
                coffeeDao.updateCoffee(scanned)
            }
        }
        if (newSnapshots.isNotEmpty()) {
            _normalizationHistory.value = (newSnapshots + _normalizationHistory.value).distinctBy { it.coffeeId }
        }
        newSnapshots
    }

    suspend fun revertNormalization(snapshotId: String) = withContext(Dispatchers.IO) {
        val snapshot = _normalizationHistory.value.find { it.id == snapshotId } ?: return@withContext
        coffeeDao.updateCoffee(snapshot.before)
        _normalizationHistory.value = _normalizationHistory.value.map {
            if (it.id == snapshotId) it.copy(isReverted = true) else it
        }
    }

    suspend fun revertAllNormalizations() = withContext(Dispatchers.IO) {
        _normalizationHistory.value.filter { !it.isReverted }.forEach { snapshot ->
            coffeeDao.updateCoffee(snapshot.before)
        }
        _normalizationHistory.value = _normalizationHistory.value.map { it.copy(isReverted = true) }
    }

    suspend fun syncRoastersWithCoffees(): List<RoasterEntity> = withContext(Dispatchers.IO) {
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
        roasterDao.getRoastersList()
    }

    suspend fun resetToSeedData() = withContext(Dispatchers.IO) {
        coffeeDao.deleteAllRecipes()
        coffeeDao.deleteAllCoffees()
        roasterDao.deleteAllRoasters()

        val seedRoasters = SeedData.getInitialRoasters()
        roasterDao.insertRoasters(seedRoasters)

        val seedCoffees = SeedData.getInitialCoffeesWithRecipes()
        val coffees = seedCoffees.map { it.coffee }
        val recipes = seedCoffees.flatMap { it.recipes }

        coffeeDao.insertCoffees(coffees)
        coffeeDao.insertRecipes(recipes)
    }

    suspend fun clearLocalDatabase() = withContext(Dispatchers.IO) {
        coffeeDao.deleteAllRecipes()
        coffeeDao.deleteAllCoffees()
        roasterDao.deleteAllRoasters()
        customRegionDao?.deleteAllCustomRegions()
        CoffeeCountries.syncCustomRegions(emptyList())
        _normalizationHistory.value = emptyList()
    }

    suspend fun addCoffee(
        roaster: String,
        name: String,
        originCountry: String,
        originZone: String,
        farm: String = "",
        altitude: String = "",
        origin: String = "",
        process: String,
        variety: String,
        notes: String,
        recipe: RecipeEntity? = null,
        digitalPassportUrl: String = "",
        roastLevel: String = ""
    ): String = withContext(Dispatchers.IO) {
        val trimmedRoaster = roaster.trim()
        if (trimmedRoaster.isNotEmpty()) {
            val existing = roasterDao.getRoastersList()
            if (!existing.any { it.name.equals(trimmedRoaster, ignoreCase = true) }) {
                addRoaster(trimmedRoaster)
            }
        }

        val coffeeId = "c_${UUID.randomUUID()}"
        val cleanedVariety = standardizeVarietyText(variety)
        val rawCountry = originCountry.ifBlank { com.example.data.local.entity.extractCountry(origin) }.trim()
        val rawZone = originZone.ifBlank { com.example.data.local.entity.extractZone(origin) }.trim()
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
                    addCustomRegion(canonicalCountry, rawZone)?.regionCanonical ?: rawZone
                }
            }
        } else {
            rawZone
        }

        val fullOrigin = when {
            origin.isNotBlank() && canonicalCountry.isBlank() && resolvedZone.isBlank() -> standardizeOriginText(origin)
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
        val coffee = com.example.util.CoffeeDataScanner.scanAndNormalize(rawCoffee, deriveRegionFallback = false)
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
        coffeeId
    }

    suspend fun addCoffee(
        roaster: String,
        name: String,
        originCountry: String,
        originZone: String,
        farm: String = "",
        origin: String = "",
        process: String,
        variety: String,
        notes: String,
        recipe: RecipeEntity? = null
    ): String = addCoffee(
        roaster = roaster,
        name = name,
        originCountry = originCountry,
        originZone = originZone,
        farm = farm,
        altitude = "",
        origin = origin,
        process = process,
        variety = variety,
        notes = notes,
        recipe = recipe
    )

    suspend fun addCoffee(
        roaster: String,
        name: String,
        origin: String,
        process: String,
        variety: String,
        notes: String,
        recipe: RecipeEntity? = null
    ): String = addCoffee(
        roaster = roaster,
        name = name,
        originCountry = com.example.data.local.entity.extractCountry(origin),
        originZone = com.example.data.local.entity.extractZone(origin),
        farm = "",
        altitude = "",
        origin = origin,
        process = process,
        variety = variety,
        notes = notes,
        recipe = recipe
    )

    suspend fun updateCoffeeField(coffeeId: String, field: String, value: String) = withContext(Dispatchers.IO) {
        val current = coffeeDao.getCoffeeById(coffeeId)?.coffee ?: return@withContext
        val updated = when (field) {
            "name" -> current.copy(name = value, updatedAt = System.currentTimeMillis())
            "roaster" -> current.copy(roaster = value, updatedAt = System.currentTimeMillis())
            "originCountry" -> {
                val rawCountry = value.trim()
                val canonicalCountry = CoffeeCountries.findCountry(rawCountry)?.canonicalName ?: rawCountry
                val currentZone = current.displayZone
                val resolvedZone = when {
                    canonicalCountry.isBlank() -> ""
                    currentZone.isBlank() -> ""
                    else -> {
                        val inCountry = CoffeeCountries.resolveCanonicalRegionForCountry(canonicalCountry, currentZone)
                        if (inCountry.isNotBlank()) {
                            inCountry
                        } else {
                            val otherMatch = CoffeeCountries.findCountryAndRegionAcrossAtlas(currentZone)
                            if (otherMatch != null && !otherMatch.first.canonicalName.equals(canonicalCountry, ignoreCase = true)) {
                                ""
                            } else if (!canonicalCountry.equals(current.displayCountry, ignoreCase = true)) {
                                // Switching country clears custom/previous country's region cleanly
                                ""
                            } else {
                                currentZone
                            }
                        }
                    }
                }
                val newOrigin = if (canonicalCountry.isNotBlank() && resolvedZone.isNotBlank()) {
                    "$canonicalCountry · $resolvedZone"
                } else canonicalCountry.ifBlank { resolvedZone }
                current.copy(
                    originCountry = canonicalCountry,
                    originZone = resolvedZone,
                    origin = newOrigin,
                    updatedAt = System.currentTimeMillis()
                )
            }
            "originZone" -> {
                val rawZone = value.trim()
                val currentCountry = current.displayCountry
                var finalCountry = currentCountry
                val finalZone: String = when {
                    rawZone.isBlank() -> ""
                    currentCountry.isNotBlank() -> {
                        val inCountry = CoffeeCountries.resolveCanonicalRegionForCountry(currentCountry, rawZone)
                        if (inCountry.isNotBlank()) {
                            inCountry
                        } else {
                            val otherMatch = CoffeeCountries.findCountryAndRegionAcrossAtlas(rawZone)
                            if (otherMatch != null && !otherMatch.first.canonicalName.equals(currentCountry, ignoreCase = true)) {
                                finalCountry = otherMatch.first.canonicalName
                                otherMatch.second
                            } else {
                                rawZone
                            }
                        }
                    }
                    else -> {
                        val fromAtlas = CoffeeCountries.findCountryAndRegionAcrossAtlas(rawZone)
                        if (fromAtlas != null) {
                            finalCountry = fromAtlas.first.canonicalName
                            fromAtlas.second
                        } else {
                            rawZone
                        }
                    }
                }
                val newOrigin = if (finalCountry.isNotBlank() && finalZone.isNotBlank()) {
                    "$finalCountry · $finalZone"
                } else finalCountry.ifBlank { finalZone }
                current.copy(
                    originCountry = finalCountry,
                    originZone = finalZone,
                    origin = newOrigin,
                    updatedAt = System.currentTimeMillis()
                )
            }
            "origin" -> {
                val std = standardizeOriginText(value)
                val rawCountry = com.example.data.local.entity.extractCountry(std)
                val rawZone = com.example.data.local.entity.extractZone(std)
                val (c, z) = CoffeeCountries.resolveCountryAndRegion(rawCountry, rawZone)
                val finalCountry = c.ifBlank { rawCountry }
                val finalZone = if (c.isNotBlank()) z else rawZone
                val cleanOrigin = when {
                    finalCountry.isNotBlank() && finalZone.isNotBlank() -> "$finalCountry · $finalZone"
                    finalCountry.isNotBlank() -> finalCountry
                    else -> finalZone
                }
                current.copy(
                    origin = cleanOrigin,
                    originCountry = finalCountry,
                    originZone = finalZone,
                    updatedAt = System.currentTimeMillis()
                )
            }
            "farm" -> current.copy(farm = value.trim(), updatedAt = System.currentTimeMillis())
            "altitude" -> current.copy(altitude = value.trim(), updatedAt = System.currentTimeMillis())
            "process" -> current.copy(process = value, updatedAt = System.currentTimeMillis())
            "variety" -> current.copy(variety = standardizeVarietyText(value), updatedAt = System.currentTimeMillis())
            "notes" -> current.copy(notes = value, updatedAt = System.currentTimeMillis())
            "digitalPassportUrl" -> current.copy(
                digitalPassportUrl = CoffeeLensParser.normalizeValidHttpUrl(value),
                updatedAt = System.currentTimeMillis()
            )
            "roastLevel" -> current.copy(roastLevel = value.trim(), updatedAt = System.currentTimeMillis())
            else -> current
        }
        if (field == "originZone" && updated.originCountry.isNotBlank() && updated.originZone.isNotBlank()) {
            addCustomRegion(updated.originCountry, updated.originZone)
        }
        coffeeDao.updateCoffee(updated)
    }

    suspend fun updateCoffeeOrigin(coffeeId: String, country: String, zone: String) = withContext(Dispatchers.IO) {
        val current = coffeeDao.getCoffeeById(coffeeId)?.coffee ?: return@withContext
        val rawCountry = country.trim()
        val canonicalCountry = CoffeeCountries.findCountry(rawCountry)?.canonicalName ?: rawCountry
        val rawZone = zone.trim()
        var finalCountry = canonicalCountry
        val finalZone = when {
            rawZone.isBlank() -> ""
            finalCountry.isNotBlank() -> {
                val inCountry = CoffeeCountries.resolveCanonicalRegionForCountry(finalCountry, rawZone)
                if (inCountry.isNotBlank()) {
                    inCountry
                } else {
                    val otherMatch = CoffeeCountries.findCountryAndRegionAcrossAtlas(rawZone)
                    if (otherMatch != null && !otherMatch.first.canonicalName.equals(finalCountry, ignoreCase = true)) {
                        finalCountry = otherMatch.first.canonicalName
                        otherMatch.second
                    } else {
                        rawZone
                    }
                }
            }
            else -> {
                val fromAtlas = CoffeeCountries.findCountryAndRegionAcrossAtlas(rawZone)
                if (fromAtlas != null) {
                    finalCountry = fromAtlas.first.canonicalName
                    fromAtlas.second
                } else {
                    rawZone
                }
            }
        }
        val newOrigin = when {
            finalCountry.isNotBlank() && finalZone.isNotBlank() -> "$finalCountry · $finalZone"
            finalCountry.isNotBlank() -> finalCountry
            else -> finalZone
        }
        coffeeDao.updateCoffee(
            current.copy(
                originCountry = finalCountry,
                originZone = finalZone,
                origin = newOrigin,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateCoffee(coffee: CoffeeEntity) = withContext(Dispatchers.IO) {
        val cleaned = coffee.copy(
            variety = standardizeVarietyText(coffee.variety),
            origin = standardizeOriginText(coffee.origin),
            updatedAt = System.currentTimeMillis()
        )
        coffeeDao.updateCoffee(cleaned)
    }

    suspend fun deleteCoffee(coffeeId: String) = withContext(Dispatchers.IO) {
        coffeeDao.deleteCoffeeById(coffeeId)
    }

    suspend fun createRecipe(coffeeId: String, recipe: RecipeEntity? = null): RecipeEntity = withContext(Dispatchers.IO) {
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
        newRecipe
    }

    suspend fun addRecipe(coffeeId: String, recipe: RecipeEntity? = null) {
        createRecipe(coffeeId, recipe)
    }

    suspend fun addBrewRecipe(coffeeId: String, brewMethod: String = "V60"): RecipeEntity = withContext(Dispatchers.IO) {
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
        createRecipe(coffeeId, template)
    }

    suspend fun updateRecipe(recipe: RecipeEntity) = withContext(Dispatchers.IO) {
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

    suspend fun updateRecipeField(coffeeId: String, recipeId: String, field: String, value: String) = withContext(Dispatchers.IO) {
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
            else -> targetRecipe
        }
        val rowsUpdated = coffeeDao.updateRecipe(updated)
        if (rowsUpdated != 1) {
            throw IllegalStateException("Expected 1 updated row for recipe '$recipeId', got $rowsUpdated.")
        }
    }

    suspend fun updateBrewPourStages(
        coffeeId: String,
        recipeId: String,
        stages: List<BrewPourStageRecord>
    ) = withContext(Dispatchers.IO) {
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

    suspend fun setRecipePublicStatus(coffeeId: String, recipeId: String, isPublic: Boolean) = withContext(Dispatchers.IO) {
        val targetRecipe = coffeeDao.getRecipeById(recipeId)
            ?: throw IllegalStateException("Recipe '$recipeId' does not exist; cannot update visibility.")
        if (targetRecipe.coffeeId != coffeeId) {
            throw IllegalStateException("Recipe '$recipeId' belongs to '${targetRecipe.coffeeId}', not '$coffeeId'.")
        }
        coffeeDao.updateRecipe(targetRecipe.copy(isPublic = isPublic))
    }

    suspend fun updateCoffeeFromLens(
        coffeeId: String,
        result: ParsedLensResult
    ): CoffeeWithRecipes? = withContext(Dispatchers.IO) {
        val cwr = coffeeDao.getCoffeeById(coffeeId) ?: return@withContext null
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
            standardizeOriginText(result.origin)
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
                standardizeVarietyText(result.variety)
            } else currentCoffee.variety,
            notes = if (result.notes.isNotBlank()) result.notes else currentCoffee.notes,
            digitalPassportUrl = validPassportUrl.ifBlank { currentCoffee.digitalPassportUrl },
            roastLevel = result.roastLevel.ifBlank { currentCoffee.roastLevel },
            updatedAt = System.currentTimeMillis()
        )
        coffeeDao.updateCoffee(updatedCoffee)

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
                scannedTime.isNotBlank() || scannedGrind.isNotBlank()

        if (hasParams) {
            val hasIdenticalRecipe = cwr.recipes.any { existing ->
                val exDose = cleanParam(existing.dose)
                val exYield = cleanParam(existing.yieldMl)
                val exTime = cleanParam(existing.time)
                val exGrind = cleanParam(existing.grindSetting)

                val doseMatch = scannedDose.isBlank() || scannedDose == exDose
                val yieldMatch = scannedYield.isBlank() || scannedYield == exYield
                val timeMatch = scannedTime.isBlank() || scannedTime == exTime
                val grindMatch = scannedGrind.isBlank() || scannedGrind == exGrind

                doseMatch && yieldMatch && timeMatch && grindMatch
            }

            if (!hasIdenticalRecipe) {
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
                    waterTemp = result.waterTemp,
                    roast = result.roast,
                    notes = result.notes,
                    orderIndex = cwr.recipes.size
                )
                coffeeDao.insertRecipe(newRecipe)
            }
        }
        coffeeDao.getCoffeeById(coffeeId)
    }

    /**
     * Item 2: Re-scanning an existing coffee updates its Digital Passport URL and scanned fields
     * on the existing coffee record rather than inserting a duplicate coffee.
     */
    suspend fun upsertCoffeeFromLens(
        result: ParsedLensResult
    ): String = withContext(Dispatchers.IO) {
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
            updateCoffeeFromLens(existingMatch.coffee.id, result)
            existingMatch.coffee.id
        } else {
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
            addCoffee(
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

    suspend fun importPublicRecipe(publicRecipe: com.example.data.model.PublicRecipe): String = withContext(Dispatchers.IO) {
        val existingRoasters = roasterDao.getRoastersList()
        val matchedRoaster = existingRoasters.find { it.name.trim().equals(publicRecipe.roaster.trim(), ignoreCase = true) }
        val canonicalRoaster = if (matchedRoaster != null) {
            matchedRoaster.name
        } else {
            addRoaster(publicRecipe.roaster.trim())
            publicRecipe.roaster.trim()
        }

        val stdOrigin = standardizeOriginText(publicRecipe.origin).trim()
        val stdVariety = standardizeVarietyText(publicRecipe.variety).trim()
        val stdName = publicRecipe.coffeeName.trim()
        val key = coffeeDeduplicationKey(canonicalRoaster, stdOrigin, stdVariety, stdName)

        val existingCoffees = coffeeDao.getAllCoffeesList()
        val existingMatch = existingCoffees.find {
            coffeeDeduplicationKey(it.coffee.roaster, it.coffee.origin, it.coffee.variety, it.coffee.name) == key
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
            targetCoffeeId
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
            newCoffeeId
        }
    }

    suspend fun deleteRecipe(coffeeId: String, recipeId: String) = withContext(Dispatchers.IO) {
        coffeeDao.deleteRecipeById(recipeId)
    }

    // Roasters
    suspend fun addRoaster(name: String, bgHex: String? = null, textHex: String? = null, chipHex: String? = null) = withContext(Dispatchers.IO) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return@withContext
        val existing = roasterDao.getRoastersList()
        if (existing.any { it.name.equals(trimmed, ignoreCase = true) }) return@withContext

        val color = SeedData.colorForRoaster(trimmed, existing.size)
        val entity = RoasterEntity(
            name = trimmed,
            bgHex = bgHex ?: color.first,
            textHex = textHex ?: color.second,
            chipHex = chipHex ?: color.third,
            orderIndex = existing.size
        )
        roasterDao.insertRoaster(entity)
    }

    suspend fun renameRoaster(oldName: String, newName: String) = withContext(Dispatchers.IO) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty() || trimmed == oldName) return@withContext

        val existing = roasterDao.getRoastersList()
        val alreadyExists = existing.any { it.name.equals(trimmed, ignoreCase = true) }

        // Update all coffees with old roaster name
        coffeeDao.updateRoasterName(oldName, trimmed)

        if (alreadyExists) {
            // Merge: delete old roaster entry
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

    suspend fun deleteRoaster(name: String) = withContext(Dispatchers.IO) {
        coffeeDao.updateRoasterName(name, "Unlabeled")
        roasterDao.deleteRoasterByName(name)
    }

    // Text helpers
    fun standardizeVarietyText(text: String): String {
        return CoffeeVarietyManager.standardizeVariety(text)
    }

    fun standardizeOriginText(text: String): String {
        if (text.isBlank()) return text
        return text.replace(Regex("""\bColumbia\b""", RegexOption.IGNORE_CASE), "Colombia")
    }

    fun coffeeDeduplicationKey(roaster: String, origin: String, variety: String, name: String): String {
        return CoffeeMatchingUtils.buildCoffeeMatchKey(
            roaster = roaster,
            origin = standardizeOriginText(origin),
            name = name
        )
    }

    /**
     * Transactional save for Stopwatch "+ New Coffee":
     * - Looks up matching existing coffee by normalized (roaster + name, or name + origin if a roaster is empty).
     * - If found: does NOT create a new coffee, checks for identical recipe, fills ONLY blank coffee fields, and adds the new recipe.
     * - If not found: inserts the new coffee + recipe inside one transaction.
     */
    suspend fun saveStopwatchCoffeeOrAddRecipe(
        roaster: String,
        name: String,
        originCountry: String = "",
        originZone: String = "",
        process: String = "",
        variety: String = "",
        recipe: RecipeEntity
    ): AtomicStopwatchSaveResult = withContext(Dispatchers.IO) {
        val trimmedRoaster = roaster.trim()
        if (trimmedRoaster.isNotEmpty() && !trimmedRoaster.equals("Unlabeled", ignoreCase = true)) {
            val existing = roasterDao.getRoastersList()
            if (existing.none { CoffeeMatchingUtils.normalizeMatchToken(it.name) == CoffeeMatchingUtils.normalizeMatchToken(trimmedRoaster) }) {
                addRoaster(trimmedRoaster)
            }
        }

        val cleanedVariety = standardizeVarietyText(variety)
        val rawCountry = originCountry.trim()
        val rawZone = originZone.trim()
        val canonicalCountry = CoffeeCountries.findCountry(rawCountry)?.canonicalName ?: rawCountry
        val resolvedZone = if (canonicalCountry.isNotBlank() && rawZone.isNotBlank()) {
            val atlasMatch = CoffeeCountries.resolveCanonicalRegionForCountry(canonicalCountry, rawZone)
            if (atlasMatch.isNotBlank()) {
                atlasMatch
            } else {
                addCustomRegion(canonicalCountry, rawZone)?.regionCanonical ?: rawZone
            }
        } else {
            rawZone
        }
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
        val normalizedCandidate = com.example.util.CoffeeDataScanner.scanAndNormalize(
            candidateCoffee,
            deriveRegionFallback = false
        )

        coffeeDao.saveStopwatchBrewAtomic(
            newCoffeeEntity = normalizedCandidate,
            recipeTemplate = recipe.copy(id = "r_${UUID.randomUUID()}")
        )
    }

    /**
     * Transactional save for Stopwatch "+ Recipe on Coffee":
     * - Checks for identical recipe before inserting.
     * - Optionally fills empty fields on the target coffee if provided without overwriting existing values.
     */
    suspend fun saveStopwatchRecipeToExistingCoffee(
        coffeeId: String,
        recipe: RecipeEntity,
        originCountry: String = "",
        originZone: String = "",
        process: String = "",
        variety: String = ""
    ): AtomicStopwatchSaveResult? = withContext(Dispatchers.IO) {
        val fullOrigin = listOf(originCountry.trim(), originZone.trim()).filter { it.isNotBlank() }.joinToString(" · ")
        coffeeDao.saveStopwatchRecipeOnCoffeeAtomic(
            coffeeId = coffeeId,
            recipeTemplate = recipe.copy(id = "r_${UUID.randomUUID()}"),
            originCountry = originCountry.trim(),
            originZone = originZone.trim(),
            origin = fullOrigin,
            process = process.trim(),
            variety = standardizeVarietyText(variety)
        )
    }

    suspend fun revertAddedStopwatchRecipe(
        addedRecipeId: String,
        coffeeToRestore: CoffeeEntity?
    ) = withContext(Dispatchers.IO) {
        coffeeDao.deleteRecipeById(addedRecipeId)
        if (coffeeToRestore != null) {
            coffeeDao.updateCoffee(coffeeToRestore)
        }
    }

    suspend fun mergeCoffeesAndRecipes(
        incomingCoffees: List<CoffeeWithRecipes>,
        incomingRoasters: List<RoasterEntity> = emptyList(),
        protectedRecipeIds: Set<String> = emptySet()
    ): MergeStats = withContext(Dispatchers.IO) {
        var coffeesInserted = 0
        var coffeesMerged = 0
        var recipesInserted = 0
        var recipesUpserted = 0
        var roastersAdded = 0

        val existingRoasters = roasterDao.getRoastersList().toMutableList()

        // 1. Deduplicate & insert new roasters (case, space, accent normalized)
        incomingRoasters.forEach { r ->
            val trimmedName = r.name.trim()
            if (trimmedName.isNotEmpty() && existingRoasters.none {
                    CoffeeMatchingUtils.normalizeMatchToken(it.name) == CoffeeMatchingUtils.normalizeMatchToken(trimmedName)
                }
            ) {
                val entity = RoasterEntity(
                    name = trimmedName,
                    bgHex = r.bgHex,
                    textHex = r.textHex,
                    chipHex = r.chipHex,
                    orderIndex = existingRoasters.size
                )
                roasterDao.insertRoaster(entity)
                existingRoasters.add(entity)
                roastersAdded++
            }
        }

        // 2. Fetch existing coffees with their recipes
        val existingCoffees = coffeeDao.getAllCoffeesList().toMutableList()
        val existingById = existingCoffees.associateBy { it.coffee.id }.toMutableMap()

        // 3. Process each incoming coffee using the exact same-coffee matching rule
        for (incoming in incomingCoffees) {
            val incomingRoaster = incoming.coffee.roaster.trim()
            val matchedRoaster = existingRoasters.find {
                CoffeeMatchingUtils.normalizeMatchToken(it.name) == CoffeeMatchingUtils.normalizeMatchToken(incomingRoaster)
            }
            val canonicalRoaster = when {
                matchedRoaster != null -> matchedRoaster.name
                CoffeeMatchingUtils.normalizeRoasterToken(incomingRoaster).isEmpty() -> incomingRoaster.ifBlank { "Unlabeled" }
                else -> {
                    val color = SeedData.colorForRoaster(incomingRoaster, existingRoasters.size)
                    val newRoaster = RoasterEntity(
                        name = incomingRoaster,
                        bgHex = color.first,
                        textHex = color.second,
                        chipHex = color.third,
                        orderIndex = existingRoasters.size
                    )
                    roasterDao.insertRoaster(newRoaster)
                    existingRoasters.add(newRoaster)
                    roastersAdded++
                    incomingRoaster
                }
            }

            val stdOrigin = standardizeOriginText(incoming.coffee.origin).trim()
            val stdVariety = standardizeVarietyText(incoming.coffee.variety).trim()
            val stdName = incoming.coffee.name.trim()
            val normalizedIncomingCoffee = incoming.coffee.copy(
                roaster = canonicalRoaster,
                origin = stdOrigin,
                variety = stdVariety,
                name = stdName
            )

            val existingMatch = existingById[incoming.coffee.id]
                ?: existingCoffees.firstOrNull { cwr ->
                    CoffeeMatchingUtils.isSameCoffee(cwr.coffee, normalizedIncomingCoffee)
                }

            if (existingMatch != null) {
                val targetCoffeeId = existingMatch.coffee.id
                val incomingPassport = CoffeeLensParser.normalizeValidHttpUrl(incoming.coffee.digitalPassportUrl)
                val updatedCoffee = CoffeeMatchingUtils.fillOnlyEmptyCoffeeFields(
                    existing = existingMatch.coffee,
                    originCountry = incoming.coffee.originCountry,
                    originZone = incoming.coffee.originZone,
                    origin = stdOrigin,
                    process = incoming.coffee.process,
                    variety = stdVariety,
                    farm = incoming.coffee.farm,
                    altitude = incoming.coffee.altitude,
                    notes = incoming.coffee.notes,
                    digitalPassportUrl = incomingPassport,
                    roastLevel = incoming.coffee.roastLevel,
                    roasterIfUnlabeled = canonicalRoaster
                ).let { merged ->
                    if (incoming.coffee.updatedAt > merged.updatedAt) {
                        merged.copy(updatedAt = incoming.coffee.updatedAt)
                    } else merged
                }
                if (updatedCoffee != existingMatch.coffee) {
                    coffeeDao.updateCoffee(updatedCoffee)
                }

                val currentRecipes = existingMatch.recipes.toMutableList()
                for (inRec in incoming.recipes) {
                    val inGrinder = inRec.grinder.trim()
                    val inMachine = inRec.machine.trim()

                    // Match by ID first, then identical recipe params, then (recipeType, grinder, machine/brewMethod)
                    val inIsBrew = inRec.isBrewRecipe()
                    val matchedRecipe = currentRecipes.find { it.id == inRec.id }
                        ?: currentRecipes.find { CoffeeMatchingUtils.isIdenticalRecipeForStopwatchSave(it, inRec) }
                        ?: currentRecipes.find {
                            it.isBrewRecipe() == inIsBrew &&
                                CoffeeMatchingUtils.normalizeMatchToken(it.grinder) == CoffeeMatchingUtils.normalizeMatchToken(inGrinder) &&
                                CoffeeMatchingUtils.normalizeMatchToken(it.machine) == CoffeeMatchingUtils.normalizeMatchToken(inMachine) &&
                                (!inIsBrew || CoffeeMatchingUtils.normalizeMatchToken(it.brewMethod) == CoffeeMatchingUtils.normalizeMatchToken(inRec.brewMethod))
                        }
                        ?: currentRecipes.find {
                            it.isBrewRecipe() == inIsBrew &&
                                inMachine.isBlank() &&
                                CoffeeMatchingUtils.normalizeMatchToken(it.grinder) == CoffeeMatchingUtils.normalizeMatchToken(inGrinder) &&
                                (!inIsBrew || CoffeeMatchingUtils.normalizeMatchToken(it.brewMethod) == CoffeeMatchingUtils.normalizeMatchToken(inRec.brewMethod))
                        }

                    if (matchedRecipe != null) {
                        if (matchedRecipe.id in protectedRecipeIds) {
                            continue
                        }
                        val updatedRecipe = matchedRecipe.copy(
                            grinder = if (inRec.grinder.isNotBlank()) inRec.grinder else matchedRecipe.grinder,
                            grinderType = if (inRec.grinderType.isNotBlank()) inRec.grinderType else matchedRecipe.grinderType,
                            grinderUpgrade = if (inRec.grinderUpgrade.isNotBlank()) inRec.grinderUpgrade else matchedRecipe.grinderUpgrade,
                            machine = if (inRec.machine.isNotBlank()) inRec.machine else matchedRecipe.machine,
                            dose = if (inRec.dose.isNotBlank()) inRec.dose else matchedRecipe.dose,
                            yieldMl = if (inRec.yieldMl.isNotBlank()) inRec.yieldMl else matchedRecipe.yieldMl,
                            time = if (inRec.time.isNotBlank()) inRec.time else matchedRecipe.time,
                            grindSetting = if (inRec.grindSetting.isNotBlank()) inRec.grindSetting else matchedRecipe.grindSetting,
                            waterTemp = if (inRec.waterTemp.isNotBlank()) inRec.waterTemp else matchedRecipe.waterTemp,
                            roast = if (inRec.roast.isNotBlank()) inRec.roast else matchedRecipe.roast,
                            notes = if (inRec.notes.isNotBlank()) inRec.notes else matchedRecipe.notes,
                            isPublic = inRec.isPublic || matchedRecipe.isPublic,
                            recipeType = if (inRec.recipeType.isNotBlank()) inRec.recipeType else matchedRecipe.recipeType,
                            brewMethod = if (inRec.brewMethod.isNotBlank()) inRec.brewMethod else matchedRecipe.brewMethod,
                            targetWaterMl = if (inRec.targetWaterMl.isNotBlank()) inRec.targetWaterMl else matchedRecipe.targetWaterMl,
                            pourStagesJson = if (inRec.pourStagesJson.isNotBlank()) inRec.pourStagesJson else matchedRecipe.pourStagesJson,
                            waterPpm = if (inRec.waterPpm.isNotBlank()) inRec.waterPpm else matchedRecipe.waterPpm
                        )
                        coffeeDao.updateRecipe(updatedRecipe)
                        val idx = currentRecipes.indexOfFirst { it.id == matchedRecipe.id }
                        if (idx != -1) currentRecipes[idx] = updatedRecipe
                        recipesUpserted++
                    } else {
                        val newRecId = if (inRec.id.isNotBlank() && currentRecipes.none { it.id == inRec.id }) inRec.id else ("r" + System.currentTimeMillis() + "-" + (1000..9999).random())
                        val newRecipe = inRec.copy(
                            id = newRecId,
                            coffeeId = targetCoffeeId,
                            orderIndex = currentRecipes.size
                        )
                        coffeeDao.insertRecipe(newRecipe)
                        currentRecipes.add(newRecipe)
                        recipesInserted++
                    }
                }
                val mergedCwr = CoffeeWithRecipes(updatedCoffee, currentRecipes)
                existingById[targetCoffeeId] = mergedCwr
                val existingIdx = existingCoffees.indexOfFirst { it.coffee.id == targetCoffeeId }
                if (existingIdx != -1) existingCoffees[existingIdx] = mergedCwr
                coffeesMerged++
            } else {
                val newCoffeeId = if (incoming.coffee.id.isNotBlank() && existingCoffees.none { it.coffee.id == incoming.coffee.id }) incoming.coffee.id else ("c" + System.currentTimeMillis() + "-" + (1000..9999).random())
                val newCoffee = normalizedIncomingCoffee.copy(
                    id = newCoffeeId,
                    digitalPassportUrl = CoffeeLensParser.normalizeValidHttpUrl(incoming.coffee.digitalPassportUrl)
                )
                coffeeDao.insertCoffee(newCoffee)

                val insertedRecipes = mutableListOf<RecipeEntity>()
                incoming.recipes.forEachIndexed { idx, inRec ->
                    val rId = if (inRec.id.isNotBlank()) inRec.id else ("r" + System.currentTimeMillis() + "-" + idx + "-" + (1000..9999).random())
                    val newRec = inRec.copy(
                        id = rId,
                        coffeeId = newCoffeeId,
                        orderIndex = idx
                    )
                    coffeeDao.insertRecipe(newRec)
                    insertedRecipes.add(newRec)
                    recipesInserted++
                }
                val insertedCwr = CoffeeWithRecipes(newCoffee, insertedRecipes)
                existingById[newCoffeeId] = insertedCwr
                existingCoffees.add(insertedCwr)
                coffeesInserted++
            }
        }

        MergeStats(
            coffeesInserted = coffeesInserted,
            coffeesMerged = coffeesMerged,
            recipesInserted = recipesInserted,
            recipesUpserted = recipesUpserted,
            roastersAdded = roastersAdded
        )
    }

    suspend fun findDuplicateCoffeeGroups(): List<DuplicateCoffeeGroup> = withContext(Dispatchers.IO) {
        val all = coffeeDao.getAllCoffeesList()
        if (all.size <= 1) return@withContext emptyList()

        val visited = BooleanArray(all.size)
        val result = mutableListOf<DuplicateCoffeeGroup>()

        for (i in all.indices) {
            if (visited[i]) continue
            visited[i] = true
            val groupMembers = mutableListOf(all[i])
            val distinctNonEmptyRoasters = mutableSetOf<String>()
            CoffeeMatchingUtils.normalizeRoasterToken(all[i].coffee.roaster)
                .takeIf { it.isNotEmpty() }
                ?.let { distinctNonEmptyRoasters.add(it) }

            for (j in (i + 1) until all.size) {
                if (visited[j]) continue
                val candidate = all[j]
                val candidateRoaster = CoffeeMatchingUtils.normalizeRoasterToken(candidate.coffee.roaster)
                val roasterConflict = candidateRoaster.isNotEmpty() &&
                    distinctNonEmptyRoasters.isNotEmpty() &&
                    candidateRoaster !in distinctNonEmptyRoasters

                if (!roasterConflict && groupMembers.any { member ->
                        CoffeeMatchingUtils.isSameCoffee(member.coffee, candidate.coffee)
                    }
                ) {
                    visited[j] = true
                    groupMembers.add(candidate)
                    if (candidateRoaster.isNotEmpty()) {
                        distinctNonEmptyRoasters.add(candidateRoaster)
                    }
                }
            }

            if (groupMembers.size > 1) {
                val sorted = groupMembers.sortedWith(
                    compareByDescending<CoffeeWithRecipes> {
                        if (CoffeeMatchingUtils.normalizeRoasterToken(it.coffee.roaster).isNotEmpty()) 1 else 0
                    }.thenByDescending { it.recipes.size }
                        .thenByDescending {
                            listOf(
                                it.coffee.originCountry,
                                it.coffee.originZone,
                                it.coffee.process,
                                it.coffee.variety,
                                it.coffee.notes,
                                it.coffee.digitalPassportUrl
                            ).count { f -> f.isNotBlank() }
                        }
                        .thenBy { it.coffee.createdAt }
                )
                result.add(
                    DuplicateCoffeeGroup(
                        keeper = sorted.first(),
                        extras = sorted.drop(1)
                    )
                )
            }
        }
        result
    }

    suspend fun mergeDuplicateCoffeeGroups(
        groups: List<DuplicateCoffeeGroup>
    ): List<AtomicDuplicateMergeResult> = withContext(Dispatchers.IO) {
        groups.map { grp ->
            coffeeDao.mergeDuplicateCoffeeGroupAtomic(
                keeperId = grp.keeper.coffee.id,
                extraIds = grp.extras.map { it.coffee.id }
            )
        }
    }

    suspend fun findRecipesWithAutoGeneratedShotNotes(): List<AutoNoteCleanupCandidate> = withContext(Dispatchers.IO) {
        val all = coffeeDao.getAllCoffeesList()
        val candidates = mutableListOf<AutoNoteCleanupCandidate>()
        for (cwr in all) {
            for (rec in cwr.recipes) {
                if (CoffeeMatchingUtils.containsAutoGeneratedStopwatchNotes(rec.notes)) {
                    val cleaned = CoffeeMatchingUtils.stripAutoGeneratedStopwatchNotes(rec.notes)
                    if (cleaned != rec.notes.trim()) {
                        val label = listOfNotNull(
                            rec.grinder.takeIf { it.isNotBlank() },
                            rec.machine.takeIf { it.isNotBlank() },
                            rec.time.takeIf { it.isNotBlank() }
                        ).joinToString(" · ").ifBlank { if (rec.isBrewRecipe()) "Brew Recipe" else "Espresso Recipe" }
                        candidates.add(
                            AutoNoteCleanupCandidate(
                                coffeeId = cwr.coffee.id,
                                coffeeName = cwr.coffee.name,
                                roaster = cwr.coffee.roaster,
                                recipeId = rec.id,
                                recipeLabel = label,
                                originalNotes = rec.notes,
                                cleanedNotes = cleaned
                            )
                        )
                    }
                }
            }
        }
        candidates
    }

    suspend fun cleanAutoGeneratedShotNotes(
        candidates: List<AutoNoteCleanupCandidate>
    ): Int = withContext(Dispatchers.IO) {
        var cleanedCount = 0
        for (item in candidates) {
            val current = coffeeDao.getRecipeById(item.recipeId) ?: continue
            val stripped = CoffeeMatchingUtils.stripAutoGeneratedStopwatchNotes(current.notes)
            if (stripped != current.notes) {
                coffeeDao.updateRecipe(current.copy(notes = stripped))
                cleanedCount++
            }
        }
        cleanedCount
    }

    suspend fun findDuplicateRecipeGroups(): List<DuplicateRecipeGroup> = withContext(Dispatchers.IO) {
        val coffees = coffeeDao.getAllCoffeesList()
        val result = mutableListOf<DuplicateRecipeGroup>()
        coffees.forEach { cwr ->
            if (cwr.recipes.size <= 1) return@forEach
            val grouped = cwr.recipes
                .sortedBy { it.orderIndex }
                .groupBy { r ->
                    listOf(
                        r.grinder,
                        r.machine,
                        r.dose,
                        r.yieldMl,
                        r.time,
                        r.grindSetting,
                        r.waterTemp,
                        r.roast,
                        r.grinderType,
                        r.grinderUpgrade,
                        r.notes,
                        r.recipeType,
                        r.brewMethod,
                        r.targetWaterMl,
                        r.pourStagesJson,
                        r.waterPpm
                    ).joinToString("|||") { it.trim().lowercase() }
                }
            grouped.values.forEach { recs ->
                if (recs.size > 1) {
                    val sample = recs.first()
                    val hasAnyData = sample.grinder.isNotBlank() ||
                        sample.machine.isNotBlank() ||
                        sample.dose.isNotBlank() ||
                        sample.yieldMl.isNotBlank() ||
                        sample.brewMethod.isNotBlank()
                    if (hasAnyData) {
                        result.add(
                            DuplicateRecipeGroup(
                                coffeeId = cwr.coffee.id,
                                coffeeName = cwr.coffee.name,
                                roaster = cwr.coffee.roaster,
                                keeper = recs.first(),
                                duplicates = recs.drop(1)
                            )
                        )
                    }
                }
            }
        }
        result
    }

    suspend fun deleteDuplicateRecipesByIds(ids: List<String>) = withContext(Dispatchers.IO) {
        if (ids.isNotEmpty()) {
            coffeeDao.deleteRecipesByIds(ids)
        }
    }

    fun buildShareText(coffee: CoffeeWithRecipes, recipe: RecipeEntity? = null): String {
        val lines = mutableListOf<String>()
        lines.add("☕ ${coffee.coffee.name.ifEmpty { "Untitled coffee" }}")
        lines.add("Roaster: ${coffee.coffee.roaster}")
        if (coffee.coffee.origin.isNotBlank()) lines.add("Origin: ${coffee.coffee.origin}")
        val processVariety = listOf(coffee.coffee.process, coffee.coffee.variety).filter { it.isNotBlank() }
        if (processVariety.isNotEmpty()) {
            lines.add(processVariety.joinToString("  ·  Variety: "))
        }

        if (recipe != null) {
            lines.add("———")
            lines.add(buildRecipeBlock(recipe))
        } else {
            coffee.recipes.forEachIndexed { i, r ->
                lines.add("———")
                if (coffee.recipes.size > 1) lines.add("Recipe ${i + 1}:")
                lines.add(buildRecipeBlock(r))
            }
        }

        if (coffee.coffee.notes.isNotBlank()) {
            lines.add("———")
            lines.add("Notes: ${coffee.coffee.notes}")
        }
        return lines.joinToString("\n")
    }

    private fun buildRecipeBlock(recipe: RecipeEntity): String {
        val lines = mutableListOf<String>()
        if (recipe.isBrewRecipe()) {
            lines.add("Brew Method: ${recipe.brewMethod.ifBlank { "Filter Brew" }}")
            if (recipe.grinder.isNotBlank()) {
                val grinderLabel = if (recipe.grinderType == "Upgrade") {
                    if (recipe.grinderUpgrade.isNotBlank()) "${recipe.grinder} (Upgrade: ${recipe.grinderUpgrade})"
                    else "${recipe.grinder} (Upgraded)"
                } else {
                    "${recipe.grinder} (Original)"
                }
                lines.add("Grinder: $grinderLabel")
            }
            val doseStr = recipe.dose.ifEmpty { "?" }
            val targetStr = recipe.targetWaterMl.ifEmpty { "?" }
            val yieldStr = recipe.yieldMl.ifEmpty { targetStr }
            val timeStr = if (recipe.time.isNotBlank()) " (${recipe.time})" else ""
            lines.add("Dose: ${doseStr}g · Target Water: ${targetStr}ml → Yield: ${yieldStr}ml$timeStr")
            val stages = BrewRecipeCodec.decodePourStages(recipe.pourStagesJson)
            if (stages.isNotEmpty()) {
                val isSnap = recipe.brewMethod.equals("Snap", ignoreCase = true)
                lines.add("Pour-overs:")
                stages.forEachIndexed { idx, st ->
                    val snapPart = if (isSnap && (st.snaps ?: 0) > 0) " · Snap ${st.snaps}" else ""
                    lines.add("  #${st.stepNumber} ${st.label}: ${st.waterMl.ifBlank { "0" }}ml · ${st.timeSec}s$snapPart")
                    if (idx < stages.lastIndex && st.waitSec > 0) {
                        lines.add("    ↳ Wait ${st.waitSec}s before ${stages[idx + 1].label}")
                    }
                }
            }
            if (recipe.waterPpm.isNotBlank()) lines.add("Water: ${recipe.waterPpm.trim()} ppm")
            if (recipe.notes.isNotBlank()) lines.add("Personal Memo: ${recipe.notes}")
        } else {
            val grinderLabel = if (recipe.grinderType == "Upgrade") {
                if (recipe.grinderUpgrade.isNotBlank()) "${recipe.grinder} (Upgrade: ${recipe.grinderUpgrade})"
                else "${recipe.grinder} (Upgraded)"
            } else {
                "${recipe.grinder} (Original)"
            }
            lines.add("Grinder: $grinderLabel")
            if (recipe.machine.isNotBlank()) lines.add("Machine: ${recipe.machine}")
            if (recipe.dose.isNotBlank() || recipe.yieldMl.isNotBlank()) {
                val doseStr = recipe.dose.ifEmpty { "?" }
                val yieldStr = recipe.yieldMl.ifEmpty { "?" }
                val timeStr = if (recipe.time.isNotBlank()) " (${recipe.time}s)" else ""
                lines.add("Dose: ${doseStr}g → Yield: ${yieldStr}ml$timeStr")
            }
            if (recipe.grindSetting.isNotBlank()) lines.add("Grind: ${recipe.grindSetting}")
            if (recipe.roast.isNotBlank()) lines.add("Roast: ${recipe.roast}")
            if (recipe.waterPpm.isNotBlank()) lines.add("Water: ${recipe.waterPpm.trim()} ppm")
            if (recipe.notes.isNotBlank()) lines.add("Personal Memo: ${recipe.notes}")
        }
        return lines.joinToString("\n")
    }

    // JSON Export / Import
    suspend fun exportToJSON(coffees: List<CoffeeWithRecipes>, roasters: List<RoasterEntity>): String = withContext(Dispatchers.Default) {
        val root = JSONObject()
        root.put("app", "coffee-log")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())

        val roasterArray = JSONArray()
        val roasterColorsObj = JSONObject()
        roasters.forEach { r ->
            roasterArray.put(r.name)
            val cObj = JSONObject()
            cObj.put("bg", r.bgHex)
            cObj.put("text", r.textHex)
            cObj.put("chip", r.chipHex)
            roasterColorsObj.put(r.name, cObj)
        }
        root.put("roasters", roasterArray)
        root.put("roasterColors", roasterColorsObj)

        val coffeeArray = JSONArray()
        coffees.forEach { cwr ->
            val cObj = JSONObject()
            cObj.put("id", cwr.coffee.id)
            cObj.put("roaster", cwr.coffee.roaster)
            cObj.put("name", cwr.coffee.name)
            cObj.put("originCountry", cwr.coffee.displayCountry)
            cObj.put("originZone", cwr.coffee.displayZone)
            cObj.put("farm", cwr.coffee.farm)
            cObj.put("altitude", cwr.coffee.altitude)
            cObj.put("origin", cwr.coffee.origin)
            cObj.put("process", cwr.coffee.process)
            cObj.put("variety", cwr.coffee.variety)
            cObj.put("notes", cwr.coffee.notes)
            cObj.put("digitalPassportUrl", cwr.coffee.digitalPassportUrl)
            cObj.put("roastLevel", cwr.coffee.roastLevel)

            val recArray = JSONArray()
            cwr.recipes.forEach { rec ->
                val rObj = JSONObject()
                rObj.put("id", rec.id)
                rObj.put("grinder", rec.grinder)
                rObj.put("grinderType", rec.grinderType)
                rObj.put("grinderUpgrade", rec.grinderUpgrade)
                rObj.put("machine", rec.machine)
                rObj.put("dose", rec.dose)
                rObj.put("yieldMl", rec.yieldMl)
                rObj.put("time", rec.time)
                rObj.put("grindSetting", rec.grindSetting)
                rObj.put("waterTemp", rec.waterTemp)
                rObj.put("roast", rec.roast)
                rObj.put("notes", rec.notes)
                rObj.put("isPublic", rec.isPublic)
                rObj.put("recipeType", rec.recipeType)
                rObj.put("brewMethod", rec.brewMethod)
                rObj.put("targetWaterMl", rec.targetWaterMl)
                rObj.put("pourStagesJson", rec.pourStagesJson)
                rObj.put("waterPpm", rec.waterPpm)
                recArray.put(rObj)
            }
            cObj.put("recipes", recArray)
            coffeeArray.put(cObj)
        }
        root.put("coffees", coffeeArray)
        root.toString(2)
    }

    suspend fun exportToCSV(coffees: List<CoffeeWithRecipes>): String = withContext(Dispatchers.Default) {
        val sb = StringBuilder()
        sb.append("roaster,name,country,region,farm,altitude,origin,process,variety,notes,grinder,grinderType,grinderUpgrade,machine,dose,yieldMl,time,grindSetting,waterTemp,roast,brewNotes,digitalPassportUrl,roastLevel,recipeType,brewMethod,targetWaterMl,pourStagesJson,waterPpm\n")
        coffees.forEach { cwr ->
            cwr.recipes.forEach { rec ->
                val row = listOf(
                    cwr.coffee.roaster,
                    cwr.coffee.name,
                    cwr.coffee.displayCountry,
                    cwr.coffee.displayZone,
                    cwr.coffee.farm,
                    cwr.coffee.altitude,
                    cwr.coffee.origin,
                    cwr.coffee.process,
                    cwr.coffee.variety,
                    cwr.coffee.notes,
                    rec.grinder,
                    rec.grinderType,
                    rec.grinderUpgrade,
                    rec.machine,
                    rec.dose,
                    rec.yieldMl,
                    rec.time,
                    rec.grindSetting,
                    rec.waterTemp,
                    rec.roast,
                    rec.notes,
                    cwr.coffee.digitalPassportUrl,
                    cwr.coffee.roastLevel,
                    rec.recipeType,
                    rec.brewMethod,
                    rec.targetWaterMl,
                    rec.pourStagesJson,
                    rec.waterPpm
                ).map { csvEscape(it) }
                sb.append(row.joinToString(",")).append("\n")
            }
        }
        sb.toString()
    }

    private fun csvEscape(value: String): String {
        return if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }
    }

    suspend fun importData(text: String, mode: ImportMode): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val isJSON = text.trimStart().startsWith("{")
            val coffeesToInsert = mutableListOf<CoffeeWithRecipes>()
            val roastersToInsert = mutableListOf<RoasterEntity>()

            if (isJSON) {
                val root = JSONObject(text)
                val cArray = root.optJSONArray("coffees") ?: JSONArray()
                val rColors = root.optJSONObject("roasterColors")

                for (i in 0 until cArray.length()) {
                    val rawObj = cArray.getJSONObject(i)
                    val cObj = rawObj.optJSONObject("coffee") ?: rawObj
                    val rawId = cObj.optString("id", "c" + System.currentTimeMillis() + i)
                    val id = rawId
                    val roaster = cObj.optString("roaster", "Unlabeled")
                    val name = cObj.optString("name", "Untitled")
                    val origin = standardizeOriginText(cObj.optString("origin", ""))
                    val process = cObj.optString("process", "")
                    val rawVariety = cObj.optString("variety", "")
                    val notes = cObj.optString("notes", "")
                    val farm = cObj.optString("farm", "")
                    val altitude = cObj.optString("altitude", "")
                    val country = cObj.optString("originCountry", "")
                    val zone = cObj.optString("originZone", "")
                    val digitalPassportUrl = CoffeeLensParser.normalizeValidHttpUrl(cObj.optString("digitalPassportUrl", ""))
                    val roastLevel = cObj.optString("roastLevel", "")
                    val variety = if (rawVariety.isNotBlank()) {
                        CoffeeVarietyManager.standardizeVariety(rawVariety)
                    } else {
                        val fromNotes = CoffeeVarietyManager.scanAndExtractVarieties(notes)
                        if (fromNotes.isNotEmpty()) {
                            fromNotes.joinToString(", ")
                        } else {
                            val fromName = CoffeeVarietyManager.scanAndExtractVarieties(name)
                            if (fromName.isNotEmpty()) fromName.joinToString(", ") else ""
                        }
                    }

                    val rawCoffeeEntity = CoffeeEntity(
                        id = id,
                        roaster = roaster,
                        name = name,
                        originCountry = country.ifBlank { com.example.data.local.entity.extractCountry(origin) },
                        originZone = zone.ifBlank { com.example.data.local.entity.extractZone(origin) },
                        farm = farm,
                        altitude = altitude,
                        origin = origin,
                        process = process,
                        variety = variety,
                        notes = notes,
                        digitalPassportUrl = digitalPassportUrl,
                        roastLevel = roastLevel
                    )
                    val coffeeEntity = com.example.util.CoffeeDataScanner.scanAndNormalize(rawCoffeeEntity, deriveRegionFallback = false)
                    val recArray = rawObj.optJSONArray("recipes") ?: cObj.optJSONArray("recipes") ?: JSONArray()
                    val recipes = mutableListOf<RecipeEntity>()

                    for (j in 0 until recArray.length()) {
                        val rObj = recArray.getJSONObject(j)
                        val rId = rObj.optString("id", "$id-r$j")
                        recipes.add(
                            RecipeEntity(
                                id = rId,
                                coffeeId = id,
                                grinder = rObj.optString("grinder", ""),
                                grinderType = rObj.optString("grinderType", "Original"),
                                grinderUpgrade = rObj.optString("grinderUpgrade", ""),
                                machine = rObj.optString("machine", ""),
                                dose = rObj.optString("dose", ""),
                                yieldMl = rObj.optString("yieldMl", ""),
                                time = rObj.optString("time", ""),
                                grindSetting = rObj.optString("grindSetting", ""),
                                waterTemp = rObj.optString("waterTemp", ""),
                                roast = rObj.optString("roast", ""),
                                notes = rObj.optString("notes", ""),
                                orderIndex = j,
                                isPublic = rObj.optBoolean("isPublic", false),
                                recipeType = rObj.optString("recipeType", RECIPE_TYPE_ESPRESSO).ifBlank { RECIPE_TYPE_ESPRESSO },
                                brewMethod = rObj.optString("brewMethod", ""),
                                targetWaterMl = rObj.optString("targetWaterMl", ""),
                                pourStagesJson = rObj.optString("pourStagesJson", ""),
                                waterPpm = WaterPpmHelper.normalizeForStorage(rObj.optString("waterPpm", ""))
                            )
                        )
                    }
                    if (recipes.isEmpty()) {
                        recipes.add(
                            RecipeEntity(
                                id = "$id-r0",
                                coffeeId = id,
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
                                notes = ""
                            )
                        )
                    }
                    coffeesToInsert.add(CoffeeWithRecipes(coffeeEntity, recipes))
                }

                if (rColors != null) {
                    val keys = rColors.keys()
                    var idx = 0
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val colorObj = rColors.getJSONObject(k)
                        roastersToInsert.add(
                            RoasterEntity(
                                name = k,
                                bgHex = colorObj.optString("bg", "#3D3D3D"),
                                textHex = colorObj.optString("text", "#E8E8E8"),
                                chipHex = colorObj.optString("chip", "#6B6B6B"),
                                orderIndex = idx++
                            )
                        )
                    }
                }
            } else {
                // CSV parsing
                val lines = text.lines().filter { it.isNotBlank() }
                if (lines.size > 1) {
                    val headerCells = parseCSVLine(lines[0]).map { it.trim().lowercase() }
                    val colMap = headerCells.withIndex().associate { it.value to it.index }
                    val hasNamedHeaders = colMap.containsKey("roaster") && (colMap.containsKey("origin") || colMap.containsKey("country"))

                    val groups = mutableMapOf<String, CoffeeWithRecipes>()
                    for (i in 1 until lines.size) {
                        val cells = parseCSVLine(lines[i])
                        if (cells.size >= 4) {
                            fun getVal(col: String, fallbackIdx: Int): String {
                                val idx = if (hasNamedHeaders) colMap[col] else fallbackIdx
                                return if (idx != null && idx < cells.size) cells[idx] else ""
                            }

                            val roaster = getVal("roaster", 0).ifBlank { "Unlabeled" }
                            val name = getVal("name", 1).ifBlank { "Untitled" }
                            val country = getVal("country", -1)
                            val region = getVal("region", -1)
                            val farm = getVal("farm", -1)
                            val altitude = getVal("altitude", -1)
                            val rawOrigin = if (hasNamedHeaders) {
                                getVal("origin", 2).ifBlank {
                                    if (country.isNotBlank() && region.isNotBlank()) "$country · $region"
                                    else country.ifBlank { region }
                                }
                            } else {
                                cells.getOrNull(2) ?: ""
                            }
                            val origin = standardizeOriginText(rawOrigin)
                            val process = getVal("process", 3)
                            val rawVariety = getVal("variety", 4)
                            val notes = getVal("notes", 5)
                            val variety = if (rawVariety.isNotBlank()) {
                                CoffeeVarietyManager.standardizeVariety(rawVariety)
                            } else {
                                val scanned = CoffeeVarietyManager.scanAndExtractVarieties("$name $notes $origin")
                                if (scanned.isNotEmpty()) scanned.joinToString(", ") else ""
                            }
                            val key = "$roaster|||$name|||$origin"

                            val coffeeId = "c" + System.currentTimeMillis() + i
                            val digitalPassportUrl = CoffeeLensParser.normalizeValidHttpUrl(getVal("digitalpassporturl", -1))
                            val roastLevel = getVal("roastlevel", -1)
                            val rawCoffee = CoffeeEntity(
                                id = coffeeId,
                                roaster = roaster,
                                name = name,
                                originCountry = country.ifBlank { com.example.data.local.entity.extractCountry(origin) },
                                originZone = region.ifBlank { com.example.data.local.entity.extractZone(origin) },
                                farm = farm,
                                altitude = altitude,
                                origin = origin,
                                process = process,
                                variety = variety,
                                notes = notes,
                                digitalPassportUrl = digitalPassportUrl,
                                roastLevel = roastLevel
                            )
                            val normalizedCoffee = com.example.util.CoffeeDataScanner.scanAndNormalize(rawCoffee, deriveRegionFallback = false)

                            val cwr = groups.getOrPut(key) {
                                CoffeeWithRecipes(
                                    normalizedCoffee,
                                    mutableListOf()
                                )
                            }
                            val recId = "r_${UUID.randomUUID()}"
                            val recipe = RecipeEntity(
                                id = recId,
                                coffeeId = cwr.coffee.id,
                                grinder = getVal("grinder", 6),
                                grinderType = getVal("grindertype", 7).ifBlank { "Original" },
                                grinderUpgrade = getVal("grinderupgrade", 8),
                                machine = getVal("machine", 9),
                                dose = getVal("dose", 10),
                                yieldMl = getVal("yieldml", 11),
                                time = getVal("time", 12),
                                grindSetting = getVal("grindsetting", 13),
                                waterTemp = getVal("watertemp", -1),
                                roast = getVal("roast", 14),
                                notes = if (hasNamedHeaders) getVal("brewnotes", -1).ifBlank { getVal("recipe_notes", 15) } else (cells.getOrNull(15) ?: ""),
                                recipeType = if (hasNamedHeaders) getVal("recipetype", -1).ifBlank { RECIPE_TYPE_ESPRESSO } else RECIPE_TYPE_ESPRESSO,
                                brewMethod = if (hasNamedHeaders) getVal("brewmethod", -1) else "",
                                targetWaterMl = if (hasNamedHeaders) getVal("targetwaterml", -1) else "",
                                pourStagesJson = if (hasNamedHeaders) getVal("pourstagesjson", -1) else "",
                                waterPpm = if (hasNamedHeaders) WaterPpmHelper.normalizeForStorage(getVal("waterppm", -1)) else ""
                            )
                            (cwr.recipes as MutableList).add(recipe)
                        }
                    }
                    coffeesToInsert.addAll(groups.values)
                }
            }

            if (mode == ImportMode.REPLACE) {
                coffeeDao.deleteAllRecipes()
                coffeeDao.deleteAllCoffees()
                if (roastersToInsert.isNotEmpty()) {
                    roasterDao.deleteAllRoasters()
                    val uniqueRoasters = mutableListOf<RoasterEntity>()
                    roastersToInsert.forEach { r ->
                        val trimmed = r.name.trim()
                        if (trimmed.isNotEmpty() && uniqueRoasters.none { it.name.trim().equals(trimmed, ignoreCase = true) }) {
                            uniqueRoasters.add(r.copy(name = trimmed))
                        }
                    }
                    roasterDao.insertRoasters(uniqueRoasters)
                }
                coffeeDao.insertCoffees(coffeesToInsert.map { it.coffee })
                coffeeDao.insertRecipes(coffeesToInsert.flatMap { it.recipes })
                Result.success(coffeesToInsert.size)
            } else {
                val stats = mergeCoffeesAndRecipes(coffeesToInsert, roastersToInsert)
                Result.success(stats.coffeesInserted + stats.coffeesMerged)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseCSVLine(line: String): List<String> {
        val result = mutableListOf<String>()
        var cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length && line[i + 1] == '"') {
                        cur.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    cur.append(c)
                }
            } else {
                if (c == '"') {
                    inQuotes = true
                } else if (c == ',') {
                    result.add(cur.toString().trim())
                    cur = StringBuilder()
                } else {
                    cur.append(c)
                }
            }
            i++
        }
        result.add(cur.toString().trim())
        return result
    }

    // Secure Cloud Sync Payload Generation & Import (AES-GCM encrypted, PBKDF2-HMAC-SHA256 v2)
    suspend fun generateEncryptedSyncPayload(passphrase: String, coffees: List<CoffeeWithRecipes>, roasters: List<RoasterEntity>): String = withContext(Dispatchers.Default) {
        val json = exportToJSON(coffees, roasters)
        val salt = ByteArray(SYNC_SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val key = derivePbkdf2Key(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val encrypted = cipher.doFinal(json.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(salt.size + iv.size + encrypted.size)
        System.arraycopy(salt, 0, combined, 0, salt.size)
        System.arraycopy(iv, 0, combined, salt.size, iv.size)
        System.arraycopy(encrypted, 0, combined, salt.size + iv.size, encrypted.size)
        SYNC_V2_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    suspend fun importEncryptedSyncPayload(encryptedBase64: String, passphrase: String, mode: ImportMode): Result<Int> = withContext(Dispatchers.Default) {
        try {
            val trimmed = encryptedBase64.trim()
            val (key, iv, cipherText) = if (trimmed.startsWith(SYNC_V2_PREFIX)) {
                val combined = Base64.decode(trimmed.removePrefix(SYNC_V2_PREFIX), Base64.DEFAULT)
                require(combined.size > SYNC_SALT_BYTES + SYNC_IV_BYTES) { "Invalid encrypted sync payload" }
                val salt = combined.copyOfRange(0, SYNC_SALT_BYTES)
                val parsedIv = combined.copyOfRange(SYNC_SALT_BYTES, SYNC_SALT_BYTES + SYNC_IV_BYTES)
                val body = combined.copyOfRange(SYNC_SALT_BYTES + SYNC_IV_BYTES, combined.size)
                Triple(derivePbkdf2Key(passphrase, salt), parsedIv, body)
            } else {
                val combined = Base64.decode(trimmed, Base64.DEFAULT)
                require(combined.size > SYNC_IV_BYTES) { "Invalid encrypted sync payload" }
                val parsedIv = combined.copyOfRange(0, SYNC_IV_BYTES)
                val body = combined.copyOfRange(SYNC_IV_BYTES, combined.size)
                Triple(deriveLegacySha256Key(passphrase), parsedIv, body)
            }

            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            val decrypted = cipher.doFinal(cipherText)
            val json = String(decrypted, Charsets.UTF_8)
            importData(json, mode)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun derivePbkdf2Key(passphrase: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, SYNC_PBKDF2_ITERATIONS, 256)
        return try {
            SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private fun deriveLegacySha256Key(passphrase: String): SecretKeySpec {
        val md = MessageDigest.getInstance("SHA-256")
        val keyBytes = md.digest(passphrase.toByteArray(Charsets.UTF_8))
        return SecretKeySpec(keyBytes, "AES")
    }

    private companion object {
        const val SYNC_V2_PREFIX = "v2:"
        const val SYNC_SALT_BYTES = 16
        const val SYNC_IV_BYTES = 12
        const val SYNC_PBKDF2_ITERATIONS = 120_000
    }
}
