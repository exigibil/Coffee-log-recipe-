package com.example.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.BaristaChatMessage
import com.example.data.ai.BaristaChatUiState
import com.example.data.ai.KnowledgeRoomRepository
import com.example.data.equipment.EquipmentMemoryState
import com.example.data.equipment.EquipmentPrefs
import com.example.data.espresso.LearnedGrinderProfile
import com.example.data.lens.CustomLabelTarget
import com.example.data.lens.CustomModelStats
import com.example.data.lens.GeminiVisionOutcome
import com.example.data.lens.OcrScanPage
import com.example.data.lens.ParsedLensResult
import com.example.data.lens.TrainedLabelExample
import com.example.data.local.CoffeeDatabase
import com.example.data.local.entity.BrewPourStageRecord
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.CoffeeProcessEntity
import com.example.data.local.entity.CustomRegionEntity
import com.example.data.local.entity.GrinderLearningEntity
import com.example.data.local.entity.KnowledgeRoomEntryEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.UserGrinderEntity
import com.example.data.local.entity.UserTokenAccountEntity
import com.example.data.local.entity.toDomain
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.model.PublicRecipe
import com.example.data.repository.AutoNoteCleanupCandidate
import com.example.data.repository.BrewShotHistoryRepository
import com.example.data.repository.CoffeeRepository
import com.example.data.repository.DuplicateCoffeeGroup
import com.example.data.repository.DuplicateRecipeGroup
import com.example.data.repository.EspressoShotHistoryRepository
import com.example.data.repository.NormalizationSnapshot
import com.example.data.variety.CoffeeVarietyManager
import com.example.ui.auth.StorageLocation
import com.example.ui.dialogs.BrewGuidePreset
import com.example.ui.dialogs.LensMode
import com.example.util.ScannedPhotoResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CoffeeViewModel(application: Application) : AndroidViewModel(application) {
    private val database = CoffeeDatabase.getDatabase(application)
    private val prefs = application.getSharedPreferences("coffee_settings_prefs", Context.MODE_PRIVATE)
    val repository = CoffeeRepository(
        coffeeDao = database.coffeeDao(),
        roasterDao = database.roasterDao(),
        coroutineScope = viewModelScope,
        customRegionDao = database.customRegionDao(),
        shouldSeedWhenEmpty = { !prefs.getBoolean(KEY_FRESH_EMPTY_DATABASE, false) },
        coffeeProcessDao = database.coffeeProcessDao()
    )
    val shotHistoryRepository = EspressoShotHistoryRepository(database.espressoShotHistoryDao())
    val brewHistoryRepository = BrewShotHistoryRepository(database.brewShotHistoryDao())
    val knowledgeRoomRepository = KnowledgeRoomRepository(database.knowledgeRoomDao())
    val allCoffees: StateFlow<List<CoffeeWithRecipes>> = repository.allCoffees
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allRoasters: StateFlow<List<RoasterEntity>> = repository.allRoasters
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allCustomRegions: StateFlow<List<CustomRegionEntity>> = repository.allCustomRegions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allProcesses: StateFlow<List<CoffeeProcessEntity>> = repository.allProcesses
        .stateIn(viewModelScope, SharingStarted.Eagerly, CoffeeProcessEntity.defaultEntities())
    val learnedGrinderProfiles: StateFlow<Map<String, LearnedGrinderProfile>> =
        database.grinderLearningDao().observeAll()
            .map { entities -> entities.filter { it.secondsPerGrindUnit != null }.associate { it.grinderKey to it.toDomain() } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    val userGrinders: StateFlow<List<UserGrinderEntity>> =
        database.userGrinderDao().observeAll()
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _startupWarning = MutableStateFlow<String?>(null)
    val startupWarning: StateFlow<String?> = _startupWarning.asStateFlow()
    private val _equipmentState = MutableStateFlow(EquipmentPrefs.loadState(prefs, emptyList()))
    val equipmentState: StateFlow<EquipmentMemoryState> = _equipmentState.asStateFlow()
    private val _isDarkMode = MutableStateFlow(prefs.getBoolean("dark_mode_enabled", true))
    val isDarkMode: StateFlow<Boolean> = _isDarkMode.asStateFlow()
    private val _stopwatchState = MutableStateFlow(
        BrewStopwatchState(isDoseLocked = prefs.getBoolean("espresso_dose_locked", false))
    )
    val stopwatchState: StateFlow<BrewStopwatchState> = _stopwatchState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()
    private val _selectedRoasterFilter = MutableStateFlow("All")
    val selectedRoasterFilter: StateFlow<String> = _selectedRoasterFilter.asStateFlow()
    private val _sortOption = MutableStateFlow(CoffeeSortOption.ROASTER_DEFAULT)
    val sortOption: StateFlow<CoffeeSortOption> = _sortOption.asStateFlow()
    private val _sortAscending = MutableStateFlow(true)
    val sortAscending: StateFlow<Boolean> = _sortAscending.asStateFlow()
    private val _viewMode = MutableStateFlow(ViewMode.CARDS)
    val viewMode: StateFlow<ViewMode> = _viewMode.asStateFlow()
    private val _saveState = MutableStateFlow("saved")
    val saveState: StateFlow<String> = _saveState.asStateFlow()

    var isAddCoffeeOpen = MutableStateFlow(false)
    var isManageRoastersOpen = MutableStateFlow(false)
    var isLensOpen = MutableStateFlow(false)
    var isShareSyncOpen = MutableStateFlow(false)
    var isStorageSettingsOpen = MutableStateFlow(false)
    var isSettingsOpen = MutableStateFlow(false)
    var isCommunityRecipesOpen = MutableStateFlow(false)
    var isExportViewerOpen = MutableStateFlow(false)
    var activeRecipeAddCoffeeId = MutableStateFlow<String?>(null)
    var editingCoffee = MutableStateFlow<CoffeeWithRecipes?>(null)
    var editingRecipe = MutableStateFlow<Pair<String, RecipeEntity>?>(null)
    var copyModalText = MutableStateFlow<String?>(null)

    private val _publicRecipes = MutableStateFlow<List<PublicRecipe>>(emptyList())
    val publicRecipes: StateFlow<List<PublicRecipe>> = _publicRecipes.asStateFlow()
    private val _starredPublicRecipeIds = MutableStateFlow<Set<String>>(emptySet())
    val starredPublicRecipeIds: StateFlow<Set<String>> = _starredPublicRecipeIds.asStateFlow()
    private val _publicRecipeSearchQuery = MutableStateFlow("")
    val publicRecipeSearchQuery: StateFlow<String> = _publicRecipeSearchQuery.asStateFlow()

    private val _isSavingStopwatch = MutableStateFlow(false)
    val isSavingStopwatch: StateFlow<Boolean> = _isSavingStopwatch.asStateFlow()
    private val _stopwatchFeedback = MutableSharedFlow<StopwatchSaveFeedback>(extraBufferCapacity = 8)
    val stopwatchFeedback: SharedFlow<StopwatchSaveFeedback> = _stopwatchFeedback.asSharedFlow()
    private val _openCoffeeRequest = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val openCoffeeRequest: SharedFlow<String> = _openCoffeeRequest.asSharedFlow()

    private val env = CoffeeVmEnv(
        application = application,
        database = database,
        prefs = prefs,
        repository = repository,
        scope = viewModelScope,
        allCoffees = allCoffees,
        allRoasters = allRoasters,
        allCustomRegions = allCustomRegions,
        equipmentState = _equipmentState,
        stopwatchState = _stopwatchState,
        saveState = _saveState,
        startupWarning = _startupWarning,
        searchQuery = _searchQuery,
        selectedRoasterFilter = _selectedRoasterFilter,
        viewMode = _viewMode,
        publicRecipes = _publicRecipes,
        starredPublicRecipeIds = _starredPublicRecipeIds,
        isSavingStopwatch = _isSavingStopwatch,
        stopwatchFeedback = _stopwatchFeedback,
        openCoffeeRequest = _openCoffeeRequest,
        isAddCoffeeOpen = isAddCoffeeOpen,
        isManageRoastersOpen = isManageRoastersOpen,
        isLensOpen = isLensOpen,
        isCommunityRecipesOpen = isCommunityRecipesOpen,
        copyModalText = copyModalText
    )

    private val syncController = CoffeeSyncController(env)
    private val crudController = CoffeeCrudController(env)
    private val lensController = CoffeeLensController(env)
    private val lensActions = CoffeeLensActions(env, lensController)
    private val stopwatchTicker = CoffeeStopwatchTicker(env)
    private val pourStageController = CoffeePourStageController(env, stopwatchTicker)
    private val shotHistoryController = CoffeeShotHistoryController(env, shotHistoryRepository, learnedGrinderProfiles, userGrinders, stopwatchTicker)
    private val brewHistoryController = CoffeeBrewHistoryController(env, brewHistoryRepository, stopwatchTicker)
    private val stopwatchSaveController = CoffeeStopwatchSaveController(env) { stopwatchTicker.currentElapsedStopwatchMs() }
    private val communityCleanupController = CoffeeCommunityCleanupController(env, shotHistoryRepository, brewHistoryRepository) { syncController.setSyncCheckIdle() }
    private val baristaController = CoffeeBaristaController(env, knowledgeRoomRepository, learnedGrinderProfiles)
    internal val scaleController = CoffeeScaleController(env, stopwatchTicker)
    val scaleState: StateFlow<com.example.data.scale.ScaleConnectionState> = scaleController.scaleState
    val scaleAutomationState: StateFlow<com.example.data.scale.ScaleAutomationSettings> = scaleController.automationState

    internal interface FirestoreSyncDelegate {
        suspend fun fetchAllUserData(userId: String): Triple<List<CoffeeEntity>, List<RecipeEntity>, List<RoasterEntity>>
        suspend fun fetchCustomRegions(userId: String): List<CustomRegionEntity>
        suspend fun syncAllLocalToFirebase(userId: String, coffees: List<CoffeeEntity>, recipes: List<RecipeEntity>, roasters: List<RoasterEntity>, authorName: String, customRegions: List<CustomRegionEntity>)
        suspend fun deleteCoffee(userId: String, coffeeId: String)
        suspend fun deleteRecipe(userId: String, recipeId: String)
        suspend fun deleteCustomRegion(userId: String, regionId: String) {}
        suspend fun fetchGrinderProfiles(userId: String): List<GrinderLearningEntity> = emptyList()
        suspend fun syncGrinderProfiles(userId: String, profiles: List<GrinderLearningEntity>) {}
        suspend fun syncEquipmentDefaults(userId: String, preferredGrinder: String, preferredMachine: String) {}
        suspend fun saveRecipe(userId: String, recipe: RecipeEntity, coffee: CoffeeEntity?, authorName: String) {}
    }

    internal var lensPhotoScannerOverride: (suspend (Uri) -> ScannedPhotoResult)?
        get() = lensController.lensPhotoScannerOverride
        set(value) { lensController.lensPhotoScannerOverride = value }
    internal var lensGeminiOverride: (suspend (List<Bitmap>, List<String>) -> GeminiVisionOutcome)?
        get() = lensController.lensGeminiOverride
        set(value) { lensController.lensGeminiOverride = value }
    internal var syncHealthFetcherOverride: (suspend (String) -> Triple<List<CoffeeEntity>, List<RecipeEntity>, List<RoasterEntity>>)?
        get() = syncController.syncHealthFetcherOverride
        set(value) { syncController.syncHealthFetcherOverride = value }
    internal var syncDelegateOverride: FirestoreSyncDelegate?
        get() = syncController.syncDelegateOverride
        set(value) { syncController.syncDelegateOverride = value }

    val lensState: StateFlow<LensQueueState> = lensController.lensState
    val customModelStats: StateFlow<CustomModelStats> = lensController.customModelStats
    val trainedLabelExamples: StateFlow<List<TrainedLabelExample>> = lensController.trainedLabelExamples
    val duplicateRecipeGroupsToConfirm: StateFlow<List<DuplicateRecipeGroup>> = communityCleanupController.duplicateRecipeGroupsToConfirm
    val duplicateCoffeeGroupsToConfirm: StateFlow<List<DuplicateCoffeeGroup>> = communityCleanupController.duplicateCoffeeGroupsToConfirm
    val mergeDuplicatesStatus: StateFlow<String?> = communityCleanupController.mergeDuplicatesStatus
    val autoNoteCleanupToConfirm: StateFlow<List<AutoNoteCleanupCandidate>> = communityCleanupController.autoNoteCleanupToConfirm
    val storageLocation: StateFlow<StorageLocation> = syncController.storageLocation
    val currentUserId: StateFlow<String?> = syncController.currentUserId
    val isAutoSyncEnabled: StateFlow<Boolean> = syncController.isAutoSyncEnabled
    val syncStatus: StateFlow<SyncStatus> = syncController.syncStatus
    val lastSyncTime: StateFlow<Long?> = syncController.lastSyncTime
    val pendingChangesCount: StateFlow<Int> = syncController.pendingChangesCount
    val syncFeedbackMessage: StateFlow<String?> = syncController.syncFeedbackMessage
    val syncCheckState: StateFlow<SyncCheckState> = syncController.syncCheckState
    val allVarieties: StateFlow<List<String>> = CoffeeVarietyManager.allVarietiesFlow
    val normalizationHistory: StateFlow<List<NormalizationSnapshot>> = repository.normalizationHistory
    val activeAgentEmail: StateFlow<String?> = baristaController.activeAgentEmail
    val isScanningKnowledge: StateFlow<Boolean> = baristaController.isScanningKnowledge
    val knowledgeRoomList: StateFlow<List<KnowledgeRoomEntryEntity>> = baristaController.knowledgeRoomList
    val userTokenAccount: StateFlow<UserTokenAccountEntity?> = baristaController.userTokenAccount
    val baristaMessages: StateFlow<List<BaristaChatMessage>> = baristaController.baristaMessages
    val baristaUiState: StateFlow<BaristaChatUiState> = baristaController.baristaUiState
    val baristaFocusedCoffeeId: StateFlow<String?> = baristaController.baristaFocusedCoffeeId
    val baristaUseGoogleSearch: StateFlow<Boolean> = baristaController.baristaUseGoogleSearch

    var currentAuthorName: String
        get() = env.currentAuthorName
        set(value) { env.currentAuthorName = value }

    val filteredPublicRecipes: StateFlow<List<PublicRecipe>> = combine(
        _publicRecipes,
        _publicRecipeSearchQuery
    ) { list, query -> filterPublicRecipesList(list, query) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredCoffees: StateFlow<List<CoffeeWithRecipes>> = combine(
        allCoffees,
        allRoasters,
        _searchQuery,
        _selectedRoasterFilter,
        combine(_sortOption, _sortAscending) { opt, asc -> opt to asc }
    ) { coffees, roasters, query, filter, sortPair ->
        val (sortOpt, ascending) = sortPair
        val q = query.trim().lowercase()
        val filtered = coffees.filter { cwr ->
            (filter == "All" || cwr.coffee.roaster == filter) &&
                (q.isEmpty() || matchesCoffeeQuery(cwr, q))
        }
        sortCoffeesList(filtered, roasters, sortOpt, ascending)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        env.executeFirebaseSync = { syncAction -> syncController.executeFirebaseSyncIfEnabled(syncAction) }
        env.checkDuplicatesOnce = { communityCleanupController.checkForDuplicateRecipesOnce() }
        val startupExceptionHandler = CoroutineExceptionHandler { _, throwable ->
            Log.e("CoffeeViewModel", "Startup initialization failed", throwable)
            _startupWarning.value = "Local storage warning: ${throwable.localizedMessage ?: "Startup error"}"
        }
        viewModelScope.launch {
            try { shotHistoryRepository.observeRecentShots().collect { mapped -> _stopwatchState.update { st -> st.copy(shotHistory = mapped) } } }
            catch (ce: CancellationException) { throw ce } catch (_: Exception) {}
        }
        viewModelScope.launch {
            try { brewHistoryRepository.observeRecentBrews().collect { mapped -> _stopwatchState.update { st -> st.copy(brewHistory = mapped) } } }
            catch (ce: CancellationException) { throw ce } catch (_: Exception) {}
        }
        viewModelScope.launch {
            allCoffees.collect { coffees -> _equipmentState.value = EquipmentPrefs.loadState(prefs, coffees) }
        }
        viewModelScope.launch(Dispatchers.IO + startupExceptionHandler) {
            try {
                CoffeeVarietyManager.init(application)
                lensController.startLensScanWorker()
                repository.awaitInitialSeed()
                crudController.ensureDefaultUserGrinderSeeded()
                repository.lastInitError?.let { err -> _startupWarning.value = "Database startup warning: ${err.localizedMessage ?: "Could not load local data"}" }
                repository.scanAndNormalizeExistingDatabaseCoffees()
                communityCleanupController.checkForDuplicateRecipesOnce()
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Log.e("CoffeeViewModel", "Startup coroutine error", t)
                _startupWarning.value = "Startup warning: ${t.localizedMessage ?: "Please check storage settings"}"
            }
        }
    }
    fun dismissStartupWarning() { _startupWarning.value = null }
    fun revertNormalization(snapshotId: String) { viewModelScope.launch { repository.revertNormalization(snapshotId) } }
    fun revertAllNormalizations() { viewModelScope.launch { repository.revertAllNormalizations() } }
    fun scanAndNormalizeDatabase() { viewModelScope.launch { repository.scanAndNormalizeExistingDatabaseCoffees() } }
    fun addCustomVariety(name: String): String = CoffeeVarietyManager.addCustomVariety(getApplication(), name)
    fun setPreferredGrinder(value: String) = crudController.setPreferredGrinder(value)
    fun setPreferredGrinderWithWheel(
        name: String, stepSize: Double, totalWheelSteps: Int, linesBetweenWholeNumbers: Int = 3, minGrind: Double = 0.0, maxGrind: Double = 30.0,
        directionOverride: String = "", grinderType: String = UserGrinderEntity.GRINDER_TYPE_ORIGINAL, grinderUpgrade: String = "", zeroPointOffset: Double = 0.0
    ) = crudController.setPreferredGrinderWithWheel(name, stepSize, totalWheelSteps, linesBetweenWholeNumbers, minGrind, maxGrind, directionOverride, grinderType, grinderUpgrade, zeroPointOffset)
    fun deleteUserGrinder(grinderKey: String) = crudController.deleteUserGrinder(grinderKey)
    fun setPreferredMachine(value: String) = crudController.setPreferredMachine(value)
    fun removeRememberedGrinder(value: String) = crudController.removeRememberedGrinder(value)
    fun removeRememberedMachine(value: String) = crudController.removeRememberedMachine(value)
    fun setDarkMode(enabled: Boolean) { _isDarkMode.value = enabled; prefs.edit().putBoolean("dark_mode_enabled", enabled).apply() }
    fun sortCoffees(coffees: List<CoffeeWithRecipes>, roasters: List<RoasterEntity>, sortOpt: CoffeeSortOption, ascending: Boolean = true) =
        sortCoffeesList(coffees, roasters, sortOpt, ascending)
    fun setSortOption(option: CoffeeSortOption) {
        if (_sortOption.value == option) _sortAscending.value = !_sortAscending.value
        else { _sortOption.value = option; _sortAscending.value = true }
    }
    fun toggleSortAscending() { _sortAscending.value = !_sortAscending.value }
    fun resetSort() { _sortOption.value = CoffeeSortOption.ROASTER_DEFAULT; _sortAscending.value = true }
    fun setSearchQuery(query: String) { _searchQuery.value = query }
    fun setRoasterFilter(filter: String) { _selectedRoasterFilter.value = filter }
    fun setViewMode(mode: ViewMode) { _viewMode.value = mode }
    fun setStorageLocation(location: StorageLocation, userId: String? = null, databaseId: String? = null, authorName: String? = null) =
        syncController.setStorageLocation(location, userId, databaseId, authorName)
    fun toggleAutoSync(enabled: Boolean) = syncController.toggleAutoSync(enabled)
    fun triggerFullDatabaseSync() = syncController.triggerFullDatabaseSync()
    fun onLocalDatabaseUpdatedExternally() = syncController.onLocalDatabaseUpdatedExternally()
    fun checkSyncHealth() = syncController.checkSyncHealth()

    fun updateCoffeeField(coffeeId: String, field: String, value: String) = crudController.updateCoffeeField(coffeeId, field, value)
    fun addCustomRegion(country: String, region: String) = crudController.addCustomRegion(country, region)
    fun deleteCustomRegion(country: String, region: String) = crudController.deleteCustomRegion(country, region)
    fun addProcess(name: String) = CoffeeOriginCrudHelper.addProcess(env, name)
    fun deleteProcess(processKeyOrName: String) = CoffeeOriginCrudHelper.deleteProcess(env, processKeyOrName)
    fun updateCoffeeOrigin(coffeeId: String, country: String, zone: String) = crudController.updateCoffeeOrigin(coffeeId, country, zone)
    fun updateCoffeeRoaster(coffeeId: String, newRoaster: String) = crudController.updateCoffeeRoaster(coffeeId, newRoaster)
    fun updateRecipeField(coffeeId: String, recipeId: String, field: String, value: String) =
        crudController.updateRecipeField(coffeeId, recipeId, field, value)
    fun addCoffee(
        roaster: String, name: String, originCountry: String, originZone: String, farm: String = "", altitude: String = "", process: String, variety: String, notes: String, roastLevel: String = ""
    ) = crudController.addCoffee(roaster, name, originCountry, originZone, farm, altitude, process, variety, notes, roastLevel)
    fun addCoffee(roaster: String, name: String, originCountry: String, originZone: String, process: String, variety: String, notes: String) =
        addCoffee(roaster, name, originCountry, originZone, "", "", process, variety, notes, "")
    fun addCoffee(roaster: String, name: String, origin: String, process: String, variety: String, notes: String) =
        crudController.addCoffee(roaster, name, origin, process, variety, notes)
    fun deleteCoffee(coffeeId: String) = crudController.deleteCoffee(coffeeId)
    fun createRecipe(coffeeId: String, template: RecipeEntity? = null) = crudController.createRecipe(coffeeId, template)
    fun updateRecipe(recipe: RecipeEntity) = crudController.updateRecipe(recipe)
    fun addRecipe(coffeeId: String) = crudController.createRecipe(coffeeId)
    fun addBrewRecipe(coffeeId: String, brewMethod: String = "V60") = crudController.addBrewRecipe(coffeeId, brewMethod)
    fun createBrewRecipeFromPreset(targetCoffeeId: String?, newCoffeeName: String, newCoffeeRoaster: String, preset: BrewGuidePreset, grinder: String = "") =
        crudController.createBrewRecipeFromPreset(targetCoffeeId, newCoffeeName, newCoffeeRoaster, preset, grinder)
    fun updateBrewPourStages(coffeeId: String, recipeId: String, stages: List<BrewPourStageRecord>) = crudController.updateBrewPourStages(coffeeId, recipeId, stages)
    fun deleteRecipe(coffeeId: String, recipeId: String) = crudController.deleteRecipe(coffeeId, recipeId)
    fun addRoaster(name: String) = crudController.addRoaster(name)
    fun renameRoaster(oldName: String, newName: String) = crudController.renameRoaster(oldName, newName)
    fun deleteRoaster(name: String) = crudController.deleteRoaster(name)
    fun refreshRoasters() = crudController.refreshRoasters()
    fun openManageRoasters() = crudController.openManageRoasters()

    fun parseLensText(text: String): ParsedLensResult = lensController.parseLensText(text)
    fun trainCustomLabelModel(target: CustomLabelTarget, sampleLine: String, neighborHeader: String = "", correctedValue: String = "") =
        lensActions.trainCustomLabelModel(target, sampleLine, neighborHeader, correctedValue)
    fun removeCustomLabelExample(example: TrainedLabelExample) = lensActions.removeCustomLabelExample(example)
    fun resetCustomLabelModel() = lensActions.resetCustomLabelModel()
    fun enqueueLensSidePhoto(side: LensSide, uri: Uri) = lensController.enqueueLensSidePhoto(side, uri)
    fun enqueueLensPhotos(uris: List<Uri>) = lensController.enqueueLensPhotos(uris)
    fun retryLensSide(side: LensSide) = lensController.retryLensSide(side)
    fun rescanLoadedLensPhotos() = lensController.rescanLoadedLensPhotos()
    fun clearLensSide(side: LensSide) = lensController.clearLensSide(side)
    fun clearAllLensState() = lensController.clearAllLensState()
    fun releaseLensCameraOnDismiss() = lensController.releaseLensCameraOnDismiss()
    fun setLensMode(mode: LensMode) = lensActions.setLensMode(mode)
    fun setSelectedLensCoffee(coffeeId: String) = lensActions.setSelectedLensCoffee(coffeeId)
    fun updateLensRawText(rawText: String) = lensActions.updateLensRawText(rawText)
    fun updateLensParsedResult(transform: (ParsedLensResult) -> ParsedLensResult) = lensActions.updateLensParsedResult(transform)
    fun applyLiveCameraPage(page: OcrScanPage) = lensActions.applyLiveCameraPage(page)
    fun swapAmbiguousRecipeOrder() = lensActions.swapAmbiguousRecipeOrder()
    fun addCoffeeFromLens(result: ParsedLensResult) = lensActions.addCoffeeFromLens(result)
    fun updateCoffeeFromLens(coffeeId: String, result: ParsedLensResult) = lensActions.updateCoffeeFromLens(coffeeId, result)

    fun openCopyModal(coffee: CoffeeWithRecipes, recipe: RecipeEntity? = null) = communityCleanupController.openCopyModal(coffee, recipe)
    fun setPublicRecipeSearchQuery(query: String) { _publicRecipeSearchQuery.value = query }
    fun toggleRecipePublicStatus(coffeeId: String, recipeId: String, isPublic: Boolean, authorName: String = "Coffee Barista") =
        communityCleanupController.toggleRecipePublicStatus(coffeeId, recipeId, isPublic, authorName)
    fun importCommunityRecipe(publicRecipe: PublicRecipe) = communityCleanupController.importCommunityRecipe(publicRecipe)
    fun toggleStarPublicRecipe(recipe: PublicRecipe) = communityCleanupController.toggleStarPublicRecipe(recipe)
    fun deletePublicCommunityRecipe(recipe: PublicRecipe) = communityCleanupController.deletePublicCommunityRecipe(recipe)
    fun resetToSeedData() = communityCleanupController.resetToSeedData()
    fun clearLocalDatabase() = communityCleanupController.clearLocalDatabase()
    fun confirmDeleteDuplicateRecipes() = communityCleanupController.confirmDeleteDuplicateRecipes()
    fun dismissDuplicateCleanup() = communityCleanupController.dismissDuplicateCleanup()
    fun clearMergeDuplicatesStatus() = communityCleanupController.clearMergeDuplicatesStatus()
    fun scanForDuplicateCoffeesPreview(onResult: ((Int, Int) -> Unit)? = null, onEmpty: () -> Unit = {}) =
        communityCleanupController.scanForDuplicateCoffeesPreview(onResult, onEmpty)
    fun confirmMergeDuplicateCoffees() = communityCleanupController.confirmMergeDuplicateCoffees()
    fun dismissDuplicateCoffeeCleanup() = communityCleanupController.dismissDuplicateCoffeeCleanup()
    fun scanForAutoGeneratedShotNotesPreview(onEmpty: () -> Unit = {}) =
        communityCleanupController.scanForAutoGeneratedShotNotesPreview(onEmpty)
    fun confirmCleanAutoGeneratedShotNotes() = communityCleanupController.confirmCleanAutoGeneratedShotNotes()
    fun dismissAutoNotesCleanup() = communityCleanupController.dismissAutoNotesCleanup()

    fun setStopwatchBrewType(brewType: StopwatchBrewType) = pourStageController.setStopwatchBrewType(brewType)
    fun setStopwatchMode(mode: BrewStopwatchMode) = pourStageController.setStopwatchMode(mode)
    fun setPourCount(count: Int) = pourStageController.setPourCount(count)
    fun updatePreparedPourSnapCount(stepNumber: Int, snapCount: Int) = pourStageController.updatePreparedPourSnapCount(stepNumber, snapCount)
    fun updatePreparedPourWaitSec(stepNumber: Int, waitSec: Int) = pourStageController.updatePreparedPourWaitSec(stepNumber, waitSec)
    fun updatePreparedPourWaterMl(stepNumber: Int, waterMl: String) = pourStageController.updatePreparedPourWaterMl(stepNumber, waterMl)
    fun toggleStopwatchRunning() { stopwatchTicker.toggleStopwatchRunning(); scaleController.onTimerStateChanged() }
    fun resetStopwatch() { stopwatchTicker.resetStopwatch(); scaleController.onTimerReset() }
    fun advancePourStage() = pourStageController.advancePourStage()
    fun selectActivePourStage(index: Int) = pourStageController.selectActivePourStage(index)
    fun logPourSplit() = pourStageController.advancePourStage()
    fun removePourSplit(stepNumber: Int) = pourStageController.removePourSplit(stepNumber)
    fun markEspressoFirstDrip() = stopwatchTicker.markEspressoFirstDrip()
    fun updateStopwatchEspressoOrigin(value: String) = pourStageController.updateStopwatchEspressoOrigin(value)
    fun updateStopwatchEspressoVariety(value: String) = pourStageController.updateStopwatchEspressoVariety(value)
    fun updateStopwatchEspressoProcess(value: String) = pourStageController.updateStopwatchEspressoProcess(value)
    fun updateStopwatchEspressoCoffeeName(value: String) = pourStageController.updateStopwatchEspressoCoffeeName(value)
    fun pickCoffeeForShot(coffee: CoffeeEntity?) = pourStageController.pickCoffeeForShot(coffee)
    fun updateStopwatchWaterTemp(value: String) = pourStageController.updateStopwatchWaterTemp(value)
    fun updateStopwatchWaterPpm(value: String) = pourStageController.updateStopwatchWaterPpm(value)
    fun updateStopwatchDose(value: String) = pourStageController.updateStopwatchDose(value)
    fun updateStopwatchBrewActualYieldMl(value: String) = pourStageController.updateStopwatchBrewActualYieldMl(value)
    fun updateStopwatchBrewGrindSize(value: String) = pourStageController.updateStopwatchBrewGrindSize(value)
    fun updateStopwatchTargetWater(value: String) = pourStageController.updateStopwatchTargetWater(value)
    fun updateStopwatchNextPourGrams(value: String) = pourStageController.updateStopwatchNextPourGrams(value)
    fun updateStopwatchYieldGrams(value: String) = pourStageController.updateStopwatchYieldGrams(value)
    fun updateStopwatchTargetTimeSec(value: String) = pourStageController.updateStopwatchTargetTimeSec(value)
    fun updateStopwatchGrindSize(value: String) = pourStageController.updateStopwatchGrindSize(value)
    fun updateStopwatchActualYieldGrams(value: String) = pourStageController.updateStopwatchActualYieldGrams(value)
    internal fun setStopwatchElapsedForTest(elapsedMs: Long) = stopwatchTicker.setStopwatchElapsedForTest(elapsedMs)
    internal fun advanceStopwatchTimeForTest(deltaMs: Long) = stopwatchTicker.advanceStopwatchTimeForTest(deltaMs)

    fun resolveActiveGrinderName(state: BrewStopwatchState = _stopwatchState.value): String = shotHistoryController.resolveActiveGrinderName(state)
    fun getActiveLearnedProfile(state: BrewStopwatchState = _stopwatchState.value): LearnedGrinderProfile? = shotHistoryController.getActiveLearnedProfile(state)
    fun updateStopwatchShotContext(grinder: String, coffeeKey: String, coffeeName: String) = shotHistoryController.updateStopwatchShotContext(grinder, coffeeKey, coffeeName)
    fun applySuggestedGrind(suggestedGrind: Double) = shotHistoryController.applySuggestedGrind(suggestedGrind)
    fun resetGrinderLearning(grinderName: String) = shotHistoryController.resetGrinderLearning(grinderName)
    fun toggleStopwatchDoseLocked() = shotHistoryController.toggleStopwatchDoseLocked()
    fun recordEspressoShot() = shotHistoryController.recordEspressoShot()
    fun editEspressoShot(updatedShot: EspressoShotRecord) = shotHistoryController.editEspressoShot(updatedShot)
    fun deleteEspressoShot(shotId: Long, fallbackShotNumber: Int = -1) = shotHistoryController.deleteEspressoShot(shotId, fallbackShotNumber)
    fun undoDeleteEspressoShot(shot: EspressoShotRecord, restoreToSessionLog: Boolean) = shotHistoryController.undoDeleteEspressoShot(shot, restoreToSessionLog)
    fun resetEspressoShots() = shotHistoryController.resetEspressoShots()
    fun deleteEspressoShotFromHistory(shotId: Long, fallbackShotNumber: Int = -1) = shotHistoryController.deleteEspressoShot(shotId, fallbackShotNumber)
    fun clearEspressoShotHistory() = shotHistoryController.clearEspressoShotHistory()
    fun loadStopwatchFromShotHistory(shot: EspressoShotRecord) = shotHistoryController.loadStopwatchFromShotHistory(shot)

    fun recordBrewShot() = brewHistoryController.recordBrewShot()
    fun deleteBrewShot(brewId: Long, fallbackBrewNumber: Int = -1) = brewHistoryController.deleteBrewShot(brewId, fallbackBrewNumber)
    fun undoDeleteBrewShot(brew: BrewShotRecord, restoreToSessionLog: Boolean) = brewHistoryController.undoDeleteBrewShot(brew, restoreToSessionLog)
    fun resetBrewShots() = brewHistoryController.resetBrewShots()
    fun clearBrewShotHistory() = brewHistoryController.clearBrewShotHistory()
    fun loadStopwatchFromBrewHistory(brew: BrewShotRecord) = brewHistoryController.loadStopwatchFromBrewHistory(brew)

    fun applyStopwatchToRecipe(coffeeId: String, recipeId: String, grinder: String? = null, machine: String? = null, waterTemp: String? = null, waterPpm: String? = null) =
        stopwatchSaveController.applyStopwatchToRecipe(coffeeId, recipeId, grinder, machine, waterTemp, waterPpm)
    fun saveStopwatchAsNewRecipe(coffeeId: String, grinder: String = "", machine: String = "", waterTemp: String = "", originCountry: String = "", originZone: String = "", process: String = "", variety: String = "", matchedFromExistingPrompt: Boolean = false) =
        stopwatchSaveController.saveStopwatchAsNewRecipe(coffeeId, grinder, machine, waterTemp, originCountry, originZone, process, variety, matchedFromExistingPrompt)
    fun saveStopwatchAsNewCoffeeWithRecipe(roaster: String, coffeeName: String, originCountry: String = "", originZone: String = "", process: String = "", variety: String = "", grinder: String = "", machine: String = "", waterTemp: String = "") =
        stopwatchSaveController.saveStopwatchAsNewCoffeeWithRecipe(roaster, coffeeName, originCountry, originZone, process, variety, grinder, machine, waterTemp)
    fun undoAddedStopwatchRecipe(addedRecipeId: String, coffeeBefore: CoffeeEntity) = stopwatchSaveController.undoAddedStopwatchRecipe(addedRecipeId, coffeeBefore)
    fun openCoffeeFromSnackbar(coffeeId: String) = stopwatchSaveController.openCoffeeFromSnackbar(coffeeId)

    fun setActiveAgentUser(email: String?, uid: String?, displayName: String?) = baristaController.setActiveAgentUser(email, uid, displayName)
    fun scanAppKnowledgeNow() = baristaController.scanAppKnowledgeNow()
    fun addCustomLearnedNote(title: String, content: String) = baristaController.addCustomLearnedNote(title, content)
    fun deleteKnowledgeEntry(entryId: String) = baristaController.deleteKnowledgeEntry(entryId)
    fun setBaristaFocusedCoffee(coffeeId: String?) = baristaController.setBaristaFocusedCoffee(coffeeId)
    fun setBaristaUseGoogleSearch(enabled: Boolean) = baristaController.setBaristaUseGoogleSearch(enabled)
    fun clearBaristaChat() = baristaController.clearBaristaChat()
    fun sendBaristaMessage(prompt: String, attachedImage: Bitmap? = null) = baristaController.sendBaristaMessage(prompt, attachedImage)
    fun retryLastBaristaMessage() = baristaController.retryLastBaristaMessage()

    fun isScaleBluetoothEnabled(): Boolean = scaleController.isBluetoothEnabled()
    fun startScaleScan() = scaleController.startScan()
    fun stopScaleScan() = scaleController.stopScan()
    fun connectToScale(address: String, name: String) = scaleController.connect(address, name)
    fun reconnectRememberedScale() = scaleController.reconnectRemembered()
    fun tareScale() = scaleController.tare()
    fun toggleScaleAutoStart() = scaleController.toggleAutoStart()
    fun toggleScaleAutoStop() = scaleController.toggleAutoStop()
    fun disconnectScale() = scaleController.disconnect()
    override fun onCleared() {
        super.onCleared()
        stopwatchTicker.cancel()
        baristaController.cancel()
        syncController.cleanup()
        scaleController.cleanup()
        lensController.releaseLensCameraOnDismiss()
        lensController.closeChannel()
    }
}
