package com.example.data.repository

import com.example.data.lens.ParsedLensResult
import com.example.data.local.dao.AtomicDuplicateMergeResult
import com.example.data.local.dao.AtomicStopwatchSaveResult
import com.example.data.local.dao.CoffeeDao
import com.example.data.local.dao.CoffeeProcessDao
import com.example.data.local.dao.CustomRegionDao
import com.example.data.local.dao.RoasterDao
import com.example.data.local.entity.BrewPourStageRecord
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.CoffeeProcessEntity
import com.example.data.local.entity.CustomRegionEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.extractCountry
import com.example.data.local.entity.extractZone
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.model.PublicRecipe
import com.example.data.origin.CoffeeCountries
import com.example.data.process.CoffeeProcessManager
import com.example.data.seed.SeedData
import com.example.data.variety.CoffeeVarietyManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CoffeeRepository(
    private val coffeeDao: CoffeeDao,
    private val roasterDao: RoasterDao,
    coroutineScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val customRegionDao: CustomRegionDao? = null,
    private val shouldSeedWhenEmpty: () -> Boolean = { true },
    private val coffeeProcessDao: CoffeeProcessDao? = null
) {
    val allCoffees: Flow<List<CoffeeWithRecipes>> = coffeeDao.getAllCoffees()
    val allRoasters: Flow<List<RoasterEntity>> = roasterDao.getAllRoasters()
    val allCustomRegions: Flow<List<CustomRegionEntity>> =
        customRegionDao?.observeAllCustomRegions() ?: flowOf(emptyList())
    val allProcesses: Flow<List<CoffeeProcessEntity>> =
        coffeeProcessDao?.observeAllProcesses() ?: CoffeeProcessManager.processesFlow

    fun searchCoffeesOffline(query: String): Flow<List<CoffeeWithRecipes>> =
        coffeeDao.searchCoffeesOffline(query.trim())

    fun getCoffeesByRoasterOffline(roaster: String): Flow<List<CoffeeWithRecipes>> =
        coffeeDao.getCoffeesByRoasterOffline(roaster)

    private val _normalizationHistory = MutableStateFlow<List<NormalizationSnapshot>>(emptyList())
    val normalizationHistory: StateFlow<List<NormalizationSnapshot>> = _normalizationHistory

    private val initialSeedReady = CompletableDeferred<Unit>()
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
                            customRegionDao.observeAllCustomRegions()
                                .drop(1)
                                .collectLatest { list ->
                                    CoffeeCountries.syncCustomRegions(list)
                                }
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (t: Throwable) {
                            android.util.Log.e("CoffeeRepository", "Custom region observer failed", t)
                        }
                    }
                }
                if (coffeeProcessDao != null) {
                    CoffeeProcessManager.syncProcesses(coffeeProcessDao.getAllProcesses())
                    launch {
                        try {
                            coffeeProcessDao.observeAllProcesses()
                                .drop(1)
                                .collectLatest { list ->
                                    CoffeeProcessManager.syncProcesses(list)
                                }
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (t: Throwable) {
                            android.util.Log.e("CoffeeRepository", "Process observer failed", t)
                        }
                    }
                }
                initSeedIfNeeded()
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                lastInitError = t
                android.util.Log.e("CoffeeRepository", "Initial repository setup failed", t)
            } finally {
                initialSeedReady.complete(Unit)
            }
        }
    }

    suspend fun addCustomRegion(countryName: String, regionName: String): CustomRegionEntity? =
        withContext(Dispatchers.IO) { CoffeeSeedAndRoasterHelper.addCustomRegion(customRegionDao, countryName, regionName) }

    suspend fun deleteCustomRegion(countryName: String, regionName: String): String? =
        withContext(Dispatchers.IO) { CoffeeSeedAndRoasterHelper.deleteCustomRegion(customRegionDao, countryName, regionName) }

    suspend fun mergeCustomRegions(incoming: List<CustomRegionEntity>) =
        withContext(Dispatchers.IO) { CoffeeSeedAndRoasterHelper.mergeCustomRegions(customRegionDao, incoming) }

    suspend fun addProcess(rawName: String): CoffeeProcessEntity? = withContext(Dispatchers.IO) {
        val clean = CoffeeProcessEntity.cleanDisplayName(rawName)
        val key = CoffeeProcessEntity.normalizeKey(clean)
        if (clean.isBlank() || key.isBlank()) return@withContext null
        val isDefault = CoffeeProcessEntity.DEFAULT_NAMES.any { it.equals(clean, ignoreCase = true) }
        val entity = CoffeeProcessEntity(processKey = key, canonicalName = clean, isDefault = isDefault)
        if (coffeeProcessDao != null) {
            coffeeProcessDao.upsertProcess(entity)
            CoffeeProcessManager.syncProcesses(coffeeProcessDao.getAllProcesses())
        } else {
            CoffeeProcessManager.addProcessLocal(clean)
        }
        entity
    }

    suspend fun deleteProcess(processKeyOrName: String) = withContext(Dispatchers.IO) {
        val key = CoffeeProcessEntity.normalizeKey(processKeyOrName)
        if (key.isBlank()) return@withContext
        if (coffeeProcessDao != null) {
            coffeeProcessDao.deleteProcessByKey(key)
            coffeeProcessDao.deleteProcessByName(processKeyOrName.trim())
            CoffeeProcessManager.syncProcesses(coffeeProcessDao.getAllProcesses())
        } else {
            CoffeeProcessManager.deleteProcessLocal(processKeyOrName)
        }
    }

    suspend fun initSeedIfNeeded() = withContext(Dispatchers.IO) {
        val count = coffeeDao.getCoffeeCount()
        val roasterCount = roasterDao.getRoasterCount()
        if (count == 0) {
            if (shouldSeedWhenEmpty()) resetToSeedData()
        } else {
            if (roasterCount == 0) roasterDao.insertRoasters(SeedData.getInitialRoasters())
            syncRoastersWithCoffees()
            scanAndNormalizeExistingDatabaseCoffees()
        }
    }

    suspend fun scanAndNormalizeExistingDatabaseCoffees(): List<NormalizationSnapshot> = withContext(Dispatchers.IO) {
        val newSnapshots = CoffeeLensAndCommunitySyncHelper.scanAndNormalizeExistingDatabaseCoffees(coffeeDao)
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
        _normalizationHistory.value.filter { !it.isReverted }.forEach { coffeeDao.updateCoffee(it.before) }
        _normalizationHistory.value = _normalizationHistory.value.map { it.copy(isReverted = true) }
    }

    suspend fun syncRoastersWithCoffees(): List<RoasterEntity> =
        withContext(Dispatchers.IO) { CoffeeSeedAndRoasterHelper.syncRoastersWithCoffees(coffeeDao, roasterDao) }

    suspend fun resetToSeedData() = withContext(Dispatchers.IO) {
        CoffeeSeedAndRoasterHelper.resetToSeedData(coffeeDao, roasterDao)
        coffeeProcessDao?.let { dao ->
            dao.insertDefaultsIfMissing(CoffeeProcessEntity.defaultEntities())
            CoffeeProcessManager.syncProcesses(dao.getAllProcesses())
        }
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
        CoffeeSeedAndRoasterHelper.addCoffee(
            coffeeDao = coffeeDao,
            roasterDao = roasterDao,
            customRegionDao = customRegionDao,
            roaster = roaster,
            name = name,
            originCountry = originCountry,
            originZone = originZone,
            farm = farm,
            altitude = altitude,
            origin = origin,
            process = process,
            variety = variety,
            notes = notes,
            recipe = recipe,
            digitalPassportUrl = digitalPassportUrl,
            roastLevel = roastLevel
        )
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
    ): String = addCoffee(roaster, name, originCountry, originZone, farm, "", origin, process, variety, notes, recipe)

    suspend fun addCoffee(
        roaster: String,
        name: String,
        origin: String,
        process: String,
        variety: String,
        notes: String,
        recipe: RecipeEntity? = null
    ): String = addCoffee(roaster, name, extractCountry(origin), extractZone(origin), "", "", origin, process, variety, notes, recipe)

    suspend fun updateCoffeeField(coffeeId: String, field: String, value: String) = withContext(Dispatchers.IO) {
        val current = coffeeDao.getCoffeeById(coffeeId)?.coffee ?: return@withContext
        val updated = CoffeeOriginAndFieldHelper.applyCoffeeFieldUpdate(current, field, value)
        if (field == "originZone" && updated.originCountry.isNotBlank() && updated.originZone.isNotBlank()) {
            addCustomRegion(updated.originCountry, updated.originZone)
        }
        coffeeDao.updateCoffee(updated)
    }

    suspend fun updateCoffeeOrigin(coffeeId: String, country: String, zone: String) = withContext(Dispatchers.IO) {
        val current = coffeeDao.getCoffeeById(coffeeId)?.coffee ?: return@withContext
        coffeeDao.updateCoffee(CoffeeOriginAndFieldHelper.applyCoffeeOriginUpdate(current, country, zone))
    }

    suspend fun updateCoffee(coffee: CoffeeEntity) = withContext(Dispatchers.IO) {
        coffeeDao.updateCoffee(
            coffee.copy(
                variety = standardizeVarietyText(coffee.variety),
                origin = standardizeOriginText(coffee.origin),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteCoffee(coffeeId: String) = withContext(Dispatchers.IO) {
        coffeeDao.deleteCoffeeWithRecipesAtomic(coffeeId)
    }

    suspend fun createRecipe(coffeeId: String, recipe: RecipeEntity? = null): RecipeEntity =
        withContext(Dispatchers.IO) { CoffeeRecipeAndStopwatchHelper.createRecipe(coffeeDao, coffeeId, recipe) }

    suspend fun addRecipe(coffeeId: String, recipe: RecipeEntity? = null) {
        createRecipe(coffeeId, recipe)
    }

    suspend fun addBrewRecipe(coffeeId: String, brewMethod: String = "V60"): RecipeEntity =
        withContext(Dispatchers.IO) { CoffeeRecipeAndStopwatchHelper.addBrewRecipe(coffeeDao, coffeeId, brewMethod) }

    suspend fun updateRecipe(recipe: RecipeEntity) =
        withContext(Dispatchers.IO) { CoffeeRecipeAndStopwatchHelper.updateRecipe(coffeeDao, recipe) }

    suspend fun updateRecipeField(coffeeId: String, recipeId: String, field: String, value: String) =
        withContext(Dispatchers.IO) { CoffeeRecipeAndStopwatchHelper.updateRecipeField(coffeeDao, coffeeId, recipeId, field, value) }

    suspend fun updateBrewPourStages(coffeeId: String, recipeId: String, stages: List<BrewPourStageRecord>) =
        withContext(Dispatchers.IO) { CoffeeRecipeAndStopwatchHelper.updateBrewPourStages(coffeeDao, coffeeId, recipeId, stages) }

    suspend fun setRecipePublicStatus(coffeeId: String, recipeId: String, isPublic: Boolean) = withContext(Dispatchers.IO) {
        val targetRecipe = coffeeDao.getRecipeById(recipeId)
            ?: throw IllegalStateException("Recipe '$recipeId' does not exist; cannot update visibility.")
        if (targetRecipe.coffeeId != coffeeId) {
            throw IllegalStateException("Recipe '$recipeId' belongs to '${targetRecipe.coffeeId}', not '$coffeeId'.")
        }
        coffeeDao.updateRecipe(targetRecipe.copy(isPublic = isPublic))
    }

    suspend fun updateCoffeeFromLens(coffeeId: String, result: ParsedLensResult): CoffeeWithRecipes? =
        withContext(Dispatchers.IO) {
            CoffeeLensAndCommunitySyncHelper.updateCoffeeFromLens(
                coffeeDao = coffeeDao,
                roasterDao = roasterDao,
                addRoaster = { addRoaster(it) },
                addCustomRegion = { c, z -> addCustomRegion(c, z) },
                coffeeId = coffeeId,
                result = result
            )
        }

    suspend fun upsertCoffeeFromLens(result: ParsedLensResult): String = withContext(Dispatchers.IO) {
        CoffeeSeedAndRoasterHelper.upsertCoffeeFromLens(
            coffeeDao = coffeeDao,
            roasterDao = roasterDao,
            customRegionDao = customRegionDao,
            result = result,
            updateExisting = { id, res -> updateCoffeeFromLens(id, res) }
        )
    }

    suspend fun importPublicRecipe(publicRecipe: PublicRecipe): String = withContext(Dispatchers.IO) {
        CoffeeLensAndCommunitySyncHelper.importPublicRecipe(coffeeDao, roasterDao, { addRoaster(it) }, publicRecipe)
    }

    suspend fun deleteRecipe(coffeeId: String, recipeId: String) = withContext(Dispatchers.IO) {
        coffeeDao.deleteRecipeById(recipeId)
    }

    suspend fun addRoaster(name: String, bgHex: String? = null, textHex: String? = null, chipHex: String? = null) =
        withContext(Dispatchers.IO) { CoffeeSeedAndRoasterHelper.addRoaster(roasterDao, name, bgHex, textHex, chipHex) }

    suspend fun renameRoaster(oldName: String, newName: String) =
        withContext(Dispatchers.IO) { CoffeeSeedAndRoasterHelper.renameRoaster(coffeeDao, roasterDao, oldName, newName) }

    suspend fun deleteRoaster(name: String) = withContext(Dispatchers.IO) {
        coffeeDao.updateRoasterName(name, "Unlabeled")
        roasterDao.deleteRoasterByName(name)
    }

    fun standardizeVarietyText(text: String): String = CoffeeVarietyManager.standardizeVariety(text)

    fun standardizeOriginText(text: String): String = CoffeeMergeAndCleanupHelper.standardizeOriginText(text)

    fun coffeeDeduplicationKey(roaster: String, origin: String, variety: String, name: String): String =
        CoffeeMatchingUtils.buildCoffeeMatchKey(roaster, standardizeOriginText(origin), name)

    suspend fun saveStopwatchCoffeeOrAddRecipe(
        roaster: String,
        name: String,
        originCountry: String = "",
        originZone: String = "",
        process: String = "",
        variety: String = "",
        recipe: RecipeEntity
    ): AtomicStopwatchSaveResult = withContext(Dispatchers.IO) {
        CoffeeRecipeAndStopwatchHelper.saveStopwatchCoffeeOrAddRecipe(
            coffeeDao, roasterDao, { addRoaster(it) }, { c, z -> addCustomRegion(c, z) },
            roaster, name, originCountry, originZone, process, variety, recipe
        )
    }

    suspend fun saveStopwatchRecipeToExistingCoffee(
        coffeeId: String,
        recipe: RecipeEntity,
        originCountry: String = "",
        originZone: String = "",
        process: String = "",
        variety: String = ""
    ): AtomicStopwatchSaveResult? = withContext(Dispatchers.IO) {
        CoffeeRecipeAndStopwatchHelper.saveStopwatchRecipeToExistingCoffee(
            coffeeDao, coffeeId, recipe, originCountry, originZone, process, variety
        )
    }

    suspend fun revertAddedStopwatchRecipe(addedRecipeId: String, coffeeToRestore: CoffeeEntity?) =
        withContext(Dispatchers.IO) {
            coffeeDao.deleteRecipeById(addedRecipeId)
            if (coffeeToRestore != null) coffeeDao.updateCoffee(coffeeToRestore)
        }

    suspend fun mergeCoffeesAndRecipes(
        incomingCoffees: List<CoffeeWithRecipes>,
        incomingRoasters: List<RoasterEntity> = emptyList(),
        protectedRecipeIds: Set<String> = emptySet()
    ): MergeStats = withContext(Dispatchers.IO) {
        CoffeeMergeAndCleanupHelper.mergeCoffeesAndRecipes(coffeeDao, roasterDao, incomingCoffees, incomingRoasters, protectedRecipeIds)
    }

    suspend fun findDuplicateCoffeeGroups(): List<DuplicateCoffeeGroup> =
        withContext(Dispatchers.IO) { CoffeeMergeAndCleanupHelper.findDuplicateCoffeeGroups(coffeeDao) }

    suspend fun mergeDuplicateCoffeeGroups(groups: List<DuplicateCoffeeGroup>): List<AtomicDuplicateMergeResult> =
        withContext(Dispatchers.IO) { CoffeeMergeAndCleanupHelper.mergeDuplicateCoffeeGroups(coffeeDao, groups) }

    suspend fun findRecipesWithAutoGeneratedShotNotes(): List<AutoNoteCleanupCandidate> =
        withContext(Dispatchers.IO) { CoffeeMergeAndCleanupHelper.findRecipesWithAutoGeneratedShotNotes(coffeeDao) }

    suspend fun cleanAutoGeneratedShotNotes(candidates: List<AutoNoteCleanupCandidate>): Int =
        withContext(Dispatchers.IO) { CoffeeMergeAndCleanupHelper.cleanAutoGeneratedShotNotes(coffeeDao, candidates) }

    suspend fun findDuplicateRecipeGroups(): List<DuplicateRecipeGroup> =
        withContext(Dispatchers.IO) { CoffeeMergeAndCleanupHelper.findDuplicateRecipeGroups(coffeeDao) }

    suspend fun deleteDuplicateRecipesByIds(ids: List<String>) = withContext(Dispatchers.IO) {
        if (ids.isNotEmpty()) coffeeDao.deleteRecipesByIds(ids)
    }

    fun buildShareText(coffee: CoffeeWithRecipes, recipe: RecipeEntity? = null): String =
        CoffeeCryptoAndShareHelper.buildShareText(coffee, recipe)

    suspend fun exportToJSON(coffees: List<CoffeeWithRecipes>, roasters: List<RoasterEntity>): String =
        CoffeeImportExportHelper.exportToJSON(coffees, roasters)

    suspend fun exportToCSV(coffees: List<CoffeeWithRecipes>): String =
        CoffeeImportExportHelper.exportToCSV(coffees)

    suspend fun importData(text: String, mode: ImportMode): Result<Int> =
        withContext(Dispatchers.IO) { CoffeeImportExportHelper.importData(coffeeDao, roasterDao, text, mode) }

    suspend fun generateEncryptedSyncPayload(
        passphrase: String,
        coffees: List<CoffeeWithRecipes>,
        roasters: List<RoasterEntity>
    ): String = CoffeeCryptoAndShareHelper.generateEncryptedSyncPayload(passphrase, coffees, roasters)

    suspend fun importEncryptedSyncPayload(
        encryptedBase64: String,
        passphrase: String,
        mode: ImportMode
    ): Result<Int> = withContext(Dispatchers.Default) {
        try {
            val json = CoffeeCryptoAndShareHelper.decryptSyncPayloadToJson(encryptedBase64, passphrase)
            importData(json, mode)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
