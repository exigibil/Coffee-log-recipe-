package com.example.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.lens.BrewParamField
import com.example.data.lens.BrewRecipeOrderPrefs
import com.example.data.lens.CoffeeLensGeminiScanner
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.GeminiVisionOutcome
import com.example.data.lens.OcrScanPage
import com.example.data.lens.ParsedLensResult
import com.example.data.local.CoffeeDatabase
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.CustomRegionEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.originCountry
import com.example.data.local.entity.region
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.origin.CoffeeCountries
import com.example.data.repository.CoffeeRepository
import com.example.data.repository.FirestoreCoffeeRepository
import com.example.data.variety.CoffeeVarietyManager
import com.example.ui.auth.StorageLocation
import com.example.ui.dialogs.LensMode
import com.example.util.CameraHelper
import com.example.util.ScannedPhotoResult
import com.example.util.SearchUtils
import com.example.util.TempDisplayUnit
import com.example.util.TempUnitHelper
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ViewMode {
    CARDS,
    TABLE
}

enum class SyncStatus {
    SYNCED,
    PENDING_CHANGES,
    SYNCING,
    OFFLINE
}

sealed class SyncCheckState {
    data object Idle : SyncCheckState()
    data object Checking : SyncCheckState()
    data class Healthy(
        val localCoffees: Int,
        val remoteCoffees: Int,
        val localRecipes: Int,
        val remoteRecipes: Int,
        val checkedAt: Long
    ) : SyncCheckState()
    data class AttentionNeeded(
        val summary: String,
        val detail: String
    ) : SyncCheckState()
}

enum class CoffeeSortOption(val displayName: String) {
    ROASTER_DEFAULT("Roaster"),
    ORIGIN_COUNTRY("Origin Country"),
    REGION("Region"),
    VARIETY("Variety"),
    PROCESS("Process")
}


enum class LensSide {
    SIDE_1,
    SIDE_2
}

enum class LensSideStatus {
    IDLE,
    QUEUED,
    ANALYZING,
    DONE,
    FAILED
}

data class LensSideScanState(
    val uri: Uri? = null,
    val status: LensSideStatus = LensSideStatus.IDLE,
    val page: OcrScanPage? = null,
    val errorMessage: String? = null
)

data class LensQueueState(
    val mode: LensMode = LensMode.ADD_NEW,
    val selectedCoffeeId: String? = null,
    val side1: LensSideScanState = LensSideScanState(),
    val side2: LensSideScanState = LensSideScanState(),
    val rawText: String = "",
    val parsedResult: ParsedLensResult = ParsedLensResult(),
    val scanStatusMessage: String? = null,
    val scanErrorDetail: String? = null,
    val isGeminiRunning: Boolean = false
) {
    val hasAnySideLoaded: Boolean
        get() = side1.uri != null || side2.uri != null
    val loadedSidesCount: Int
        get() = listOfNotNull(side1.uri, side2.uri).size
    val isScanningAny: Boolean
        get() = side1.status == LensSideStatus.QUEUED ||
            side1.status == LensSideStatus.ANALYZING ||
            side2.status == LensSideStatus.QUEUED ||
            side2.status == LensSideStatus.ANALYZING ||
            isGeminiRunning
}

class CoffeeViewModel(application: Application) : AndroidViewModel(application) {
    private val database = CoffeeDatabase.getDatabase(application)
    val repository = CoffeeRepository(
        coffeeDao = database.coffeeDao(),
        roasterDao = database.roasterDao(),
        coroutineScope = viewModelScope,
        customRegionDao = database.customRegionDao()
    )
    private val prefs = application.getSharedPreferences("coffee_settings_prefs", Context.MODE_PRIVATE)
    private var cameraHelperInstance: CameraHelper? = null
    private fun getOrCreateCameraHelper(): CameraHelper {
        val current = cameraHelperInstance
        if (current != null && !current.isClosed) {
            return current
        }
        return CameraHelper(getApplication()).also { cameraHelperInstance = it }
    }

    internal var lensPhotoScannerOverride: (suspend (Uri) -> ScannedPhotoResult)? = null
    internal var lensGeminiOverride: (suspend (List<Bitmap>, List<String>) -> GeminiVisionOutcome)? = null

    private data class ScanQueueTask(
        val side: LensSide,
        val uri: Uri,
        val generation: Long
    )

    private val _lensState = MutableStateFlow(LensQueueState())
    val lensState: StateFlow<LensQueueState> = _lensState.asStateFlow()

    private val lensExceptionHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, throwable ->
        android.util.Log.e("CoffeeViewModel", "Lens coroutine error", throwable)
        _lensState.update {
            it.copy(
                isGeminiRunning = false,
                scanErrorDetail = throwable.localizedMessage ?: throwable.javaClass.simpleName
            )
        }
    }

    private var side1Generation = 0L
    private var side2Generation = 0L
    private var side1Bitmap: Bitmap? = null
    private var side2Bitmap: Bitmap? = null
    private var activeOcrJob: Job? = null
    private var activeGeminiJob: Job? = null
    private val scanQueueChannel = Channel<ScanQueueTask>(Channel.UNLIMITED)
    private val _duplicateRecipeGroupsToConfirm = MutableStateFlow<List<com.example.data.repository.DuplicateRecipeGroup>>(emptyList())
    val duplicateRecipeGroupsToConfirm: StateFlow<List<com.example.data.repository.DuplicateRecipeGroup>> = _duplicateRecipeGroupsToConfirm.asStateFlow()

    val allCoffees: StateFlow<List<CoffeeWithRecipes>> = repository.allCoffees
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allRoasters: StateFlow<List<RoasterEntity>> = repository.allRoasters
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCustomRegions: StateFlow<List<CustomRegionEntity>> = repository.allCustomRegions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _startupWarning = MutableStateFlow<String?>(null)
    val startupWarning: StateFlow<String?> = _startupWarning.asStateFlow()

    fun dismissStartupWarning() {
        _startupWarning.value = null
    }

    init {
        val startupExceptionHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, throwable ->
            android.util.Log.e("CoffeeViewModel", "Startup initialization failed", throwable)
            _startupWarning.value = "Local storage warning: ${throwable.localizedMessage ?: "Startup error"}"
        }
        viewModelScope.launch(Dispatchers.IO + startupExceptionHandler) {
            try {
                CoffeeVarietyManager.init(application)
                startLensScanWorker()
                repository.awaitInitialSeed()
                repository.lastInitError?.let { err ->
                    _startupWarning.value = "Database startup warning: ${err.localizedMessage ?: "Could not load local data"}"
                }
                repository.scanAndNormalizeExistingDatabaseCoffees()
                checkForDuplicateRecipesOnce()
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                android.util.Log.e("CoffeeViewModel", "Startup coroutine error", t)
                _startupWarning.value = "Startup warning: ${t.localizedMessage ?: "Please check storage settings"}"
            }
        }
    }

    val allVarieties: StateFlow<List<String>> = CoffeeVarietyManager.allVarietiesFlow

    val normalizationHistory: StateFlow<List<com.example.data.repository.NormalizationSnapshot>> = repository.normalizationHistory

    fun revertNormalization(snapshotId: String) {
        viewModelScope.launch {
            repository.revertNormalization(snapshotId)
        }
    }

    fun revertAllNormalizations() {
        viewModelScope.launch {
            repository.revertAllNormalizations()
        }
    }

    fun scanAndNormalizeDatabase() {
        viewModelScope.launch {
            repository.scanAndNormalizeExistingDatabaseCoffees()
        }
    }

    fun addCustomVariety(name: String): String {
        return CoffeeVarietyManager.addCustomVariety(getApplication(), name)
    }

    private val _storageLocation = MutableStateFlow(StorageLocation.LOCAL)
    val storageLocation: StateFlow<StorageLocation> = _storageLocation.asStateFlow()

    private var firestoreRepo: FirestoreCoffeeRepository? = null
    private var activeUserId: String? = null
    private val _currentUserId = MutableStateFlow<String?>(null)
    val currentUserId: StateFlow<String?> = _currentUserId.asStateFlow()
    private var cleanupFirestoreSync: (() -> Unit)? = null

    // Sync State Tracking
    private val _isAutoSyncEnabled = MutableStateFlow(prefs.getBoolean("auto_sync_enabled", true))
    val isAutoSyncEnabled: StateFlow<Boolean> = _isAutoSyncEnabled.asStateFlow()

    private val _syncStatus = MutableStateFlow(SyncStatus.OFFLINE)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    private val _lastSyncTime = MutableStateFlow(
        prefs.getLong("last_sync_timestamp", 0L).let { if (it == 0L) null else it }
    )
    val lastSyncTime: StateFlow<Long?> = _lastSyncTime.asStateFlow()

    private val _pendingChangesCount = MutableStateFlow(prefs.getInt("pending_changes_count", 0))
    val pendingChangesCount: StateFlow<Int> = _pendingChangesCount.asStateFlow()

    private val _syncFeedbackMessage = MutableStateFlow<String?>(null)
    val syncFeedbackMessage: StateFlow<String?> = _syncFeedbackMessage.asStateFlow()

    private val _syncCheckState = MutableStateFlow<SyncCheckState>(SyncCheckState.Idle)
    val syncCheckState: StateFlow<SyncCheckState> = _syncCheckState.asStateFlow()

    internal var syncHealthFetcherOverride: (suspend (String) -> Triple<List<CoffeeEntity>, List<RecipeEntity>, List<RoasterEntity>>)? = null

    // Remote snapshot buffer & local-edit echo guard
    private var cachedRemoteCoffees: List<CoffeeEntity>? = null
    private var cachedRemoteRecipes: List<RecipeEntity>? = null
    private var cachedRemoteRoasters: List<RoasterEntity>? = null
    private val dirtyRecipeIds = mutableSetOf<String>()
    private var publicRecipesJob: Job? = null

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

    // Dialog state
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
    var editingRecipe = MutableStateFlow<Pair<String, RecipeEntity>?>(null) // coffeeId to RecipeEntity
    var copyModalText = MutableStateFlow<String?>(null)

    // Community Public Recipes & User Stars
    private val _publicRecipes = MutableStateFlow<List<com.example.data.model.PublicRecipe>>(emptyList())
    val publicRecipes: StateFlow<List<com.example.data.model.PublicRecipe>> = _publicRecipes.asStateFlow()

    private val _starredPublicRecipeIds = MutableStateFlow<Set<String>>(emptySet())
    val starredPublicRecipeIds: StateFlow<Set<String>> = _starredPublicRecipeIds.asStateFlow()

    private val _publicRecipeSearchQuery = MutableStateFlow("")
    val publicRecipeSearchQuery: StateFlow<String> = _publicRecipeSearchQuery.asStateFlow()

    val filteredPublicRecipes: StateFlow<List<com.example.data.model.PublicRecipe>> = combine(
        _publicRecipes,
        _publicRecipeSearchQuery
    ) { list, query ->
        if (query.isBlank()) {
            list
        } else {
            list.filter { recipe ->
                SearchUtils.matchesAny(
                    query,
                    recipe.coffeeName,
                    recipe.roaster,
                    recipe.origin,
                    recipe.tastingNotes,
                    recipe.grinder,
                    recipe.machine,
                    recipe.authorName,
                    recipe.notes
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredCoffees: StateFlow<List<CoffeeWithRecipes>> = combine(
        allCoffees,
        allRoasters,
        _searchQuery,
        _selectedRoasterFilter,
        combine(_sortOption, _sortAscending) { opt, asc -> opt to asc }
    ) { coffees, roasters, query, filter, sortPair ->
        val (sortOpt, ascending) = sortPair
        val q = query.trim().lowercase()
        val roasterOrder = roasters.map { it.name }

        val filtered = coffees.filter { cwr ->
            (filter == "All" || cwr.coffee.roaster == filter) &&
            (q.isEmpty() || matchQuery(cwr, q))
        }

        sortCoffees(filtered, roasters, sortOpt, ascending)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun sortCoffees(
        coffees: List<CoffeeWithRecipes>,
        roasters: List<RoasterEntity>,
        sortOpt: CoffeeSortOption,
        ascending: Boolean = true
    ): List<CoffeeWithRecipes> {
        val roasterOrder = roasters.map { it.name }
        return coffees.sortedWith { a, b ->
            when (sortOpt) {
                CoffeeSortOption.ROASTER_DEFAULT -> {
                    val comp = compareWithBlanksLast(a.coffee.roaster, b.coffee.roaster, ascending)
                    if (comp != 0) {
                        comp
                    } else {
                        if (ascending) {
                            a.coffee.name.compareTo(b.coffee.name, ignoreCase = true)
                        } else {
                            b.coffee.name.compareTo(a.coffee.name, ignoreCase = true)
                        }
                    }
                }
                CoffeeSortOption.ORIGIN_COUNTRY -> {
                    val comp = compareWithBlanksLast(a.coffee.originCountry, b.coffee.originCountry, ascending)
                    if (comp != 0) comp else a.coffee.name.compareTo(b.coffee.name, ignoreCase = true)
                }
                CoffeeSortOption.REGION -> {
                    val comp = compareWithBlanksLast(a.coffee.region, b.coffee.region, ascending)
                    if (comp != 0) comp else a.coffee.name.compareTo(b.coffee.name, ignoreCase = true)
                }
                CoffeeSortOption.VARIETY -> {
                    val comp = compareWithBlanksLast(a.coffee.variety.trim(), b.coffee.variety.trim(), ascending)
                    if (comp != 0) comp else a.coffee.name.compareTo(b.coffee.name, ignoreCase = true)
                }
                CoffeeSortOption.PROCESS -> {
                    val comp = compareWithBlanksLast(a.coffee.process.trim(), b.coffee.process.trim(), ascending)
                    if (comp != 0) comp else a.coffee.name.compareTo(b.coffee.name, ignoreCase = true)
                }
            }
        }
    }

    private fun compareWithBlanksLast(s1: String, s2: String, ascending: Boolean): Int {
        val b1 = s1.isBlank()
        val b2 = s2.isBlank()
        if (b1 && b2) return 0
        if (b1) return 1
        if (b2) return -1
        val result = s1.compareTo(s2, ignoreCase = true)
        return if (ascending) result else -result
    }

    fun setSortOption(option: CoffeeSortOption) {
        if (_sortOption.value == option) {
            _sortAscending.value = !_sortAscending.value
        } else {
            _sortOption.value = option
            _sortAscending.value = true
        }
    }

    fun toggleSortAscending() {
        _sortAscending.value = !_sortAscending.value
    }

    fun resetSort() {
        _sortOption.value = CoffeeSortOption.ROASTER_DEFAULT
        _sortAscending.value = true
    }

    private fun matchQuery(cwr: CoffeeWithRecipes, q: String): Boolean {
        val c = cwr.coffee
        if (SearchUtils.matchesAny(
                q, c.name, c.roaster, c.origin, c.process, c.variety, c.notes,
                c.farm, c.altitude, c.displayCountry, c.displayZone, c.roastLevel
            )
        ) {
            return true
        }

        return cwr.recipes.any { r ->
            SearchUtils.matchesAny(q, r.grinder, r.machine, r.grindSetting, r.roast, r.waterTemp, r.grinderUpgrade, r.notes)
        }
    }

    var currentAuthorName: String = "Coffee Barista"

    fun setStorageLocation(location: StorageLocation, userId: String? = null, databaseId: String? = null, authorName: String? = null) {
        _storageLocation.value = location
        activeUserId = userId
        _currentUserId.value = userId
        if (!authorName.isNullOrBlank()) {
            currentAuthorName = authorName
        }

        cleanupFirestoreSync?.invoke()
        cleanupFirestoreSync = null
        publicRecipesJob?.cancel()
        publicRecipesJob = null

        if (location == StorageLocation.FIREBASE && userId != null && !databaseId.isNullOrBlank()) {
            try {
                val db = FirebaseFirestore.getInstance(databaseId)
                val repo = FirestoreCoffeeRepository(db)
                firestoreRepo = repo

                if (_isAutoSyncEnabled.value) {
                    startFirestoreSync(userId, repo)
                } else {
                    _syncStatus.value = if (_pendingChangesCount.value > 0) SyncStatus.PENDING_CHANGES else SyncStatus.SYNCED
                }

                // Observe Public Community Recipes & per-user starred IDs
                publicRecipesJob = viewModelScope.launch {
                    try {
                        repo.observePublicRecipes().collect { list ->
                            _publicRecipes.value = list
                            val ids = list.map { it.id }
                            _starredPublicRecipeIds.value = repo.fetchUserStarredRecipeIds(userId, ids)
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (t: Throwable) {
                        android.util.Log.w("CoffeeViewModel", "Public recipes observer error", t)
                    }
                }
            } catch (t: Throwable) {
                android.util.Log.e("CoffeeViewModel", "Failed to initialize Firestore sync", t)
                firestoreRepo = null
                _syncStatus.value = SyncStatus.OFFLINE
                _startupWarning.value = "Cloud sync paused: ${t.localizedMessage ?: "Connection unavailable"}"
            }
        } else {
            firestoreRepo = null
            _starredPublicRecipeIds.value = emptySet()
            _syncStatus.value = SyncStatus.OFFLINE
            _syncCheckState.value = SyncCheckState.AttentionNeeded(
                summary = "Local storage mode",
                detail = "Cloud sync is off. Switch to Firebase Cloud to verify backup."
            )
        }
    }

    private fun startFirestoreSync(userId: String, repo: FirestoreCoffeeRepository) {
        cleanupFirestoreSync?.invoke()
        cleanupFirestoreSync = null
        _syncStatus.value = SyncStatus.SYNCING

        cleanupFirestoreSync = repo.listenToUserData(
            userId = userId,
            onCoffeesUpdated = { remoteCoffees ->
                cachedRemoteCoffees = remoteCoffees
                dispatchRemoteMergeIfReady()
            },
            onRecipesUpdated = { remoteRecipes ->
                cachedRemoteRecipes = remoteRecipes
                dispatchRemoteMergeIfReady()
            },
            onRoastersUpdated = { remoteRoasters ->
                cachedRemoteRoasters = remoteRoasters
                dispatchRemoteMergeIfReady()
            },
            onCustomRegionsUpdated = { remoteRegions ->
                viewModelScope.launch {
                    repository.mergeCustomRegions(remoteRegions)
                }
            }
        )

        // Perform initial push and fetch
        viewModelScope.launch {
            try {
                val currentCoffees = allCoffees.first()
                val currentRoasters = allRoasters.first()
                val currentCustomRegions = database.customRegionDao().getAllCustomRegions()
                if (currentCoffees.isNotEmpty() || currentCustomRegions.isNotEmpty()) {
                    repo.syncAllLocalToFirebase(
                        userId = userId,
                        coffees = currentCoffees.map { it.coffee },
                        recipes = currentCoffees.flatMap { it.recipes },
                        roasters = currentRoasters,
                        authorName = currentAuthorName,
                        customRegions = currentCustomRegions
                    )
                }
                val (remoteCoffees, remoteRecipes, remoteRoasters) = repo.fetchAllUserData(userId)
                val remoteCustomRegions = repo.fetchCustomRegions(userId)
                if (remoteCustomRegions.isNotEmpty()) {
                    repository.mergeCustomRegions(remoteCustomRegions)
                }
                if (remoteCoffees.isNotEmpty() || remoteRecipes.isNotEmpty()) {
                    val recipesByCoffee = remoteRecipes.groupBy { it.coffeeId }
                    val remoteCwr = remoteCoffees.map { c ->
                        CoffeeWithRecipes(c, recipesByCoffee[c.id] ?: emptyList())
                    }
                    val protectedIds = synchronized(dirtyRecipeIds) { dirtyRecipeIds.toSet() }
                    repository.mergeCoffeesAndRecipes(remoteCwr, remoteRoasters, protectedIds)
                }
                checkForDuplicateRecipesOnce()
                _syncStatus.value = SyncStatus.SYNCED
                val now = System.currentTimeMillis()
                _lastSyncTime.value = now
                prefs.edit().putLong("last_sync_timestamp", now).apply()
                _pendingChangesCount.value = 0
                prefs.edit().putInt("pending_changes_count", 0).apply()
                checkSyncHealth()
            } catch (e: Exception) {
                _syncStatus.value = if (_pendingChangesCount.value > 0) SyncStatus.PENDING_CHANGES else SyncStatus.SYNCED
            }
        }
    }

    private fun dispatchRemoteMergeIfReady() {
        if (!_isAutoSyncEnabled.value) return
        val coffees = cachedRemoteCoffees ?: return
        val recipes = cachedRemoteRecipes ?: return
        val roasters = cachedRemoteRoasters ?: emptyList()

        viewModelScope.launch {
            val recipesByCoffee = recipes.groupBy { it.coffeeId }
            val cwrList = coffees.map { c ->
                CoffeeWithRecipes(c, recipesByCoffee[c.id] ?: emptyList())
            }
            val protectedIds = synchronized(dirtyRecipeIds) { dirtyRecipeIds.toSet() }
            repository.mergeCoffeesAndRecipes(cwrList, roasters, protectedIds)
            _syncStatus.value = SyncStatus.SYNCED
        }
    }

    fun toggleAutoSync(enabled: Boolean) {
        _isAutoSyncEnabled.value = enabled
        prefs.edit().putBoolean("auto_sync_enabled", enabled).apply()

        if (enabled) {
            val uid = activeUserId
            val repo = firestoreRepo
            if (_storageLocation.value == StorageLocation.FIREBASE && uid != null && repo != null) {
                startFirestoreSync(uid, repo)
            }
        } else {
            cleanupFirestoreSync?.invoke()
            cleanupFirestoreSync = null
            if (_storageLocation.value == StorageLocation.FIREBASE) {
                if (_pendingChangesCount.value > 0) {
                    _syncStatus.value = SyncStatus.PENDING_CHANGES
                }
            }
        }
    }

    fun triggerFullDatabaseSync() {
        viewModelScope.launch {
            _syncStatus.value = SyncStatus.SYNCING
            _syncFeedbackMessage.value = "Starting full database synchronization..."

            try {
                val uid = activeUserId
                if (_storageLocation.value == StorageLocation.FIREBASE && uid != null) {
                    val repo = firestoreRepo
                    if (repo == null) {
                        _syncStatus.value = SyncStatus.PENDING_CHANGES
                        _syncFeedbackMessage.value = "Firebase connection unavailable."
                        return@launch
                    }

                    val currentCoffees = allCoffees.first()
                    val currentRoasters = allRoasters.first()
                    val currentCustomRegions = database.customRegionDao().getAllCustomRegions()

                    // 1. Upload local data to Firebase
                    repo.syncAllLocalToFirebase(
                        userId = uid,
                        coffees = currentCoffees.map { it.coffee },
                        recipes = currentCoffees.flatMap { it.recipes },
                        roasters = currentRoasters,
                        authorName = currentAuthorName,
                        customRegions = currentCustomRegions
                    )

                    // 2. Fetch all remote data from Firebase
                    val (remoteCoffees, remoteRecipes, remoteRoasters) = repo.fetchAllUserData(uid)
                    val remoteCustomRegions = repo.fetchCustomRegions(uid)
                    if (remoteCustomRegions.isNotEmpty()) {
                        repository.mergeCustomRegions(remoteCustomRegions)
                    }

                    // 3. Merge remote into local Room with grinder-level upsert & canonical roaster matching
                    val recipesByCoffee = remoteRecipes.groupBy { it.coffeeId }
                    val remoteCwr = remoteCoffees.map { c ->
                        CoffeeWithRecipes(c, recipesByCoffee[c.id] ?: emptyList())
                    }
                    val stats = repository.mergeCoffeesAndRecipes(remoteCwr, remoteRoasters)

                    val now = System.currentTimeMillis()
                    _lastSyncTime.value = now
                    prefs.edit().putLong("last_sync_timestamp", now).apply()
                    _pendingChangesCount.value = 0
                    prefs.edit().putInt("pending_changes_count", 0).apply()
                    _syncStatus.value = SyncStatus.SYNCED
                    _syncFeedbackMessage.value = "Sync complete! ${stats.coffeesMerged} merged, ${stats.recipesUpserted} recipes updated."
                    checkSyncHealth()
                } else {
                    _syncStatus.value = SyncStatus.OFFLINE
                    _syncFeedbackMessage.value = "Local storage active. Switch to Firebase to sync across devices."
                    _syncCheckState.value = SyncCheckState.AttentionNeeded(
                        summary = "Local storage mode",
                        detail = "Cloud sync is off. Switch to Firebase Cloud to back up and sync across devices."
                    )
                }
            } catch (e: Exception) {
                _syncStatus.value = SyncStatus.PENDING_CHANGES
                _syncFeedbackMessage.value = "Sync failed: ${e.localizedMessage ?: "Network or connection error"}"
                _syncCheckState.value = SyncCheckState.AttentionNeeded(
                    summary = "Sync failed",
                    detail = e.localizedMessage ?: "Network or connection error"
                )
            }
        }
    }

    fun checkSyncHealth() {
        viewModelScope.launch {
            _syncCheckState.value = SyncCheckState.Checking
            val uid = activeUserId
            val repo = firestoreRepo
            val override = syncHealthFetcherOverride
            if (_storageLocation.value != StorageLocation.FIREBASE || uid == null || (repo == null && override == null)) {
                _syncStatus.value = SyncStatus.OFFLINE
                _syncCheckState.value = SyncCheckState.AttentionNeeded(
                    summary = "Local storage mode",
                    detail = "Cloud sync is off. Switch to Firebase Cloud to back up and sync across devices."
                )
                return@launch
            }

            try {
                repository.awaitInitialSeed()
                val localCoffeesList = withContext(Dispatchers.IO) {
                    database.coffeeDao().getAllCoffeesList()
                }
                val localCoffeeIds = localCoffeesList.map { it.coffee.id }.toSet()
                val localRecipeIds = localCoffeesList.flatMap { it.recipes }.map { it.id }.toSet()
                val (remoteCoffees, remoteRecipes, _) = override?.invoke(uid)
                    ?: repo!!.fetchAllUserData(uid)
                val remoteCoffeeIds = remoteCoffees.map { it.id }.toSet()
                val remoteRecipeIds = remoteRecipes.map { it.id }.toSet()

                val missingInCloudCoffees = (localCoffeeIds - remoteCoffeeIds).size
                val missingLocallyCoffees = (remoteCoffeeIds - localCoffeeIds).size
                val missingInCloudRecipes = (localRecipeIds - remoteRecipeIds).size
                val missingLocallyRecipes = (remoteRecipeIds - localRecipeIds).size
                val pending = _pendingChangesCount.value

                if (pending == 0 &&
                    missingInCloudCoffees == 0 &&
                    missingLocallyCoffees == 0 &&
                    missingInCloudRecipes == 0 &&
                    missingLocallyRecipes == 0
                ) {
                    _syncStatus.value = SyncStatus.SYNCED
                    _syncCheckState.value = SyncCheckState.Healthy(
                        localCoffees = localCoffeeIds.size,
                        remoteCoffees = remoteCoffeeIds.size,
                        localRecipes = localRecipeIds.size,
                        remoteRecipes = remoteRecipeIds.size,
                        checkedAt = System.currentTimeMillis()
                    )
                } else {
                    val details = buildList {
                        if (pending > 0) add("$pending pending local edit(s)")
                        if (missingInCloudCoffees > 0 || missingInCloudRecipes > 0) {
                            add("$missingInCloudCoffees coffee(s), $missingInCloudRecipes recipe(s) waiting upload")
                        }
                        if (missingLocallyCoffees > 0 || missingLocallyRecipes > 0) {
                            add("$missingLocallyCoffees coffee(s), $missingLocallyRecipes recipe(s) waiting download")
                        }
                    }
                    _syncStatus.value = SyncStatus.PENDING_CHANGES
                    _syncCheckState.value = SyncCheckState.AttentionNeeded(
                        summary = "Sync out of date",
                        detail = details.joinToString(" · ")
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _syncCheckState.value = SyncCheckState.AttentionNeeded(
                    summary = "Sync check failed",
                    detail = e.localizedMessage ?: "Unable to reach Firebase"
                )
            }
        }
    }

    private fun recordPendingChange() {
        val count = _pendingChangesCount.value + 1
        _pendingChangesCount.value = count
        prefs.edit().putInt("pending_changes_count", count).apply()
        _syncStatus.value = SyncStatus.PENDING_CHANGES
        _syncCheckState.value = SyncCheckState.AttentionNeeded(
            summary = "Pending local changes",
            detail = "$count change(s) saved locally and waiting for cloud sync"
        )
    }

    private fun recordSyncSuccess() {
        _syncStatus.value = SyncStatus.SYNCED
        _pendingChangesCount.value = 0
        prefs.edit().putInt("pending_changes_count", 0).apply()
        val now = System.currentTimeMillis()
        _lastSyncTime.value = now
        prefs.edit().putLong("last_sync_timestamp", now).apply()
    }

    private suspend fun executeFirebaseSyncIfEnabled(syncAction: suspend (String) -> Unit) {
        val uid = activeUserId
        if (_storageLocation.value == StorageLocation.FIREBASE && uid != null) {
            if (_isAutoSyncEnabled.value) {
                try {
                    _syncStatus.value = SyncStatus.SYNCING
                    syncAction(uid)
                    recordSyncSuccess()
                } catch (e: Exception) {
                    recordPendingChange()
                }
            } else {
                recordPendingChange()
            }
        } else {
            _syncStatus.value = SyncStatus.OFFLINE
            recordPendingChange()
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setRoasterFilter(filter: String) {
        _selectedRoasterFilter.value = filter
    }

    fun setViewMode(mode: ViewMode) {
        _viewMode.value = mode
    }

    fun updateCoffeeField(coffeeId: String, field: String, value: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.updateCoffeeField(coffeeId, field, value)
            executeFirebaseSyncIfEnabled { uid ->
                database.coffeeDao().getCoffeeById(coffeeId)?.coffee?.let { updated ->
                    firestoreRepo?.saveCoffee(uid, updated)
                }
            }
            _saveState.value = "saved"
        }
    }

    fun addCustomRegion(country: String, region: String) {
        if (country.isBlank() || region.isBlank()) return
        viewModelScope.launch {
            val saved = repository.addCustomRegion(country, region) ?: return@launch
            executeFirebaseSyncIfEnabled { uid ->
                firestoreRepo?.saveCustomRegion(uid, saved)
            }
        }
    }

    fun updateCoffeeOrigin(coffeeId: String, country: String, zone: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.updateCoffeeOrigin(coffeeId, country, zone)
            val savedCustom = if (country.isNotBlank() && zone.isNotBlank()) {
                repository.addCustomRegion(country, zone)
            } else null
            executeFirebaseSyncIfEnabled { uid ->
                database.coffeeDao().getCoffeeById(coffeeId)?.coffee?.let { updated ->
                    firestoreRepo?.saveCoffee(uid, updated)
                }
                savedCustom?.let { firestoreRepo?.saveCustomRegion(uid, it) }
            }
            _saveState.value = "saved"
        }
    }

    fun updateCoffeeRoaster(coffeeId: String, newRoaster: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.updateCoffeeField(coffeeId, "roaster", newRoaster)
            executeFirebaseSyncIfEnabled { uid ->
                database.coffeeDao().getCoffeeById(coffeeId)?.coffee?.let { updated ->
                    firestoreRepo?.saveCoffee(uid, updated)
                }
            }
            _saveState.value = "saved"
        }
    }

    fun updateRecipeField(coffeeId: String, recipeId: String, field: String, value: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            synchronized(dirtyRecipeIds) { dirtyRecipeIds.add(recipeId) }
            try {
                repository.updateRecipeField(coffeeId, recipeId, field, value)
                val updated = database.coffeeDao().getRecipeById(recipeId)
                if (updated != null) {
                    // Optimistically update snapshot cache so incoming cloud echoes cannot overwrite local changes
                    cachedRemoteRecipes = cachedRemoteRecipes?.map { r ->
                        if (r.id == recipeId) updated else r
                    }
                    executeFirebaseSyncIfEnabled { uid ->
                        val coffee = database.coffeeDao().getCoffeeById(coffeeId)?.coffee
                        firestoreRepo?.saveRecipe(uid, updated, coffee, currentAuthorName)
                    }
                }
                _saveState.value = "saved"
            } catch (_: Exception) {
                _saveState.value = "error"
            } finally {
                synchronized(dirtyRecipeIds) { dirtyRecipeIds.remove(recipeId) }
            }
        }
    }

    fun addCoffee(
        roaster: String,
        name: String,
        originCountry: String,
        originZone: String,
        farm: String = "",
        altitude: String = "",
        process: String,
        variety: String,
        notes: String,
        roastLevel: String = ""
    ) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            val newCoffeeId = repository.addCoffee(
                roaster = roaster,
                name = name,
                originCountry = originCountry,
                originZone = originZone,
                farm = farm,
                altitude = altitude,
                process = process,
                variety = variety,
                notes = notes,
                roastLevel = roastLevel
            )
            executeFirebaseSyncIfEnabled { uid ->
                database.coffeeDao().getCoffeeById(newCoffeeId)?.let { cwr ->
                    firestoreRepo?.saveCoffee(uid, cwr.coffee)
                    cwr.recipes.forEach { r -> firestoreRepo?.saveRecipe(uid, r, cwr.coffee, currentAuthorName) }
                }
                if (originCountry.isNotBlank() && originZone.isNotBlank()) {
                    repository.addCustomRegion(originCountry, originZone)?.let { reg ->
                        firestoreRepo?.saveCustomRegion(uid, reg)
                    }
                }
            }
            _saveState.value = "saved"
            isAddCoffeeOpen.value = false
        }
    }

    fun addCoffee(
        roaster: String,
        name: String,
        originCountry: String,
        originZone: String,
        process: String,
        variety: String,
        notes: String
    ) = addCoffee(roaster, name, originCountry, originZone, "", "", process, variety, notes, "")

    fun addCoffee(roaster: String, name: String, origin: String, process: String, variety: String, notes: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            val newCoffeeId = repository.addCoffee(roaster, name, origin, process, variety, notes)
            executeFirebaseSyncIfEnabled { uid ->
                database.coffeeDao().getCoffeeById(newCoffeeId)?.let { cwr ->
                    firestoreRepo?.saveCoffee(uid, cwr.coffee)
                    cwr.recipes.forEach { r -> firestoreRepo?.saveRecipe(uid, r, cwr.coffee, currentAuthorName) }
                }
            }
            _saveState.value = "saved"
            isAddCoffeeOpen.value = false
        }
    }

    fun deleteCoffee(coffeeId: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            val childRecipeIds = database.coffeeDao().getRecipesForCoffee(coffeeId).map { it.id }
            repository.deleteCoffee(coffeeId)
            executeFirebaseSyncIfEnabled { uid ->
                childRecipeIds.forEach { recipeId ->
                    firestoreRepo?.deleteRecipe(uid, recipeId)
                }
                firestoreRepo?.deleteCoffee(uid, coffeeId)
            }
            _saveState.value = "saved"
        }
    }

    fun createRecipe(coffeeId: String, template: RecipeEntity? = null) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            val created = repository.createRecipe(coffeeId, template)
            executeFirebaseSyncIfEnabled { uid ->
                val cwr = database.coffeeDao().getCoffeeById(coffeeId)
                cwr?.coffee?.let { coffee ->
                    firestoreRepo?.saveRecipe(uid, created, coffee, currentAuthorName)
                }
            }
            _saveState.value = "saved"
        }
    }

    fun updateRecipe(recipe: RecipeEntity) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            synchronized(dirtyRecipeIds) { dirtyRecipeIds.add(recipe.id) }
            try {
                repository.updateRecipe(recipe)
                cachedRemoteRecipes = cachedRemoteRecipes?.map { r ->
                    if (r.id == recipe.id) recipe else r
                }
                executeFirebaseSyncIfEnabled { uid ->
                    val coffee = database.coffeeDao().getCoffeeById(recipe.coffeeId)?.coffee
                    firestoreRepo?.saveRecipe(uid, recipe, coffee, currentAuthorName)
                }
                _saveState.value = "saved"
            } catch (_: Exception) {
                _saveState.value = "error"
            } finally {
                synchronized(dirtyRecipeIds) { dirtyRecipeIds.remove(recipe.id) }
            }
        }
    }

    fun addRecipe(coffeeId: String) {
        createRecipe(coffeeId)
    }

    fun deleteRecipe(coffeeId: String, recipeId: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.deleteRecipe(coffeeId, recipeId)
            executeFirebaseSyncIfEnabled { uid ->
                firestoreRepo?.deleteRecipe(uid, recipeId)
            }
            _saveState.value = "saved"
        }
    }

    fun addRoaster(name: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.addRoaster(name)
            executeFirebaseSyncIfEnabled { uid ->
                database.roasterDao().getRoastersList().find { it.name.equals(name.trim(), ignoreCase = true) }?.let { roaster ->
                    firestoreRepo?.saveRoaster(uid, roaster)
                }
            }
            _saveState.value = "saved"
        }
    }

    fun renameRoaster(oldName: String, newName: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.renameRoaster(oldName, newName)
            if (_selectedRoasterFilter.value == oldName) {
                _selectedRoasterFilter.value = newName.trim()
            }
            executeFirebaseSyncIfEnabled { uid ->
                firestoreRepo?.deleteRoaster(uid, oldName)
                database.roasterDao().getRoastersList().find { it.name.equals(newName.trim(), ignoreCase = true) }?.let { roaster ->
                    firestoreRepo?.saveRoaster(uid, roaster)
                }
            }
            _saveState.value = "saved"
        }
    }

    fun deleteRoaster(name: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.deleteRoaster(name)
            if (_selectedRoasterFilter.value == name) {
                _selectedRoasterFilter.value = "All"
            }
            executeFirebaseSyncIfEnabled { uid ->
                firestoreRepo?.deleteRoaster(uid, name)
            }
            _saveState.value = "saved"
        }
    }

    fun refreshRoasters() {
        viewModelScope.launch {
            repository.syncRoastersWithCoffees()
        }
    }

    fun openManageRoasters() {
        viewModelScope.launch {
            repository.syncRoastersWithCoffees()
        }
        isManageRoastersOpen.value = true
    }

    fun resetToSeedData() {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.resetToSeedData()
            _selectedRoasterFilter.value = "All"
            _searchQuery.value = ""
            executeFirebaseSyncIfEnabled { uid ->
                val currentCoffees = allCoffees.first()
                val currentRoasters = allRoasters.first()
                firestoreRepo?.syncAllLocalToFirebase(
                    userId = uid,
                    coffees = currentCoffees.map { it.coffee },
                    recipes = currentCoffees.flatMap { it.recipes },
                    roasters = currentRoasters
                )
            }
            _saveState.value = "saved"
        }
    }

    // Lens Smart Scanning & Non-Blocking Async FIFO Queue
    fun parseLensText(text: String): ParsedLensResult {
        val knownRoasters = knownRoasterNamesSnapshot()
        val order = BrewRecipeOrderPrefs.loadPreferredOrder(getApplication())
        return CoffeeLensParser.parse(text, knownRoasters, allCoffees.value, order)
    }

    private fun knownRoasterNamesSnapshot(): List<String> {
        val fromCoffees = allCoffees.value.map { it.coffee.roaster }
            .filter { it.isNotBlank() && !it.equals("Unlabeled", ignoreCase = true) }
        val fromEntities = allRoasters.value.map { it.name }
            .filter { it.isNotBlank() && !it.equals("Unlabeled", ignoreCase = true) }
        return (fromCoffees + fromEntities).distinct().sorted()
    }

    private fun updateSideState(side: LensSide, transform: (LensSideScanState) -> LensSideScanState) {
        _lensState.update { cur ->
            if (side == LensSide.SIDE_1) {
                cur.copy(side1 = transform(cur.side1))
            } else {
                cur.copy(side2 = transform(cur.side2))
            }
        }
    }

    private fun startLensScanWorker() {
        viewModelScope.launch(lensExceptionHandler) {
            for (task in scanQueueChannel) {
                try {
                    val expectedGen = when (task.side) {
                        LensSide.SIDE_1 -> side1Generation
                        LensSide.SIDE_2 -> side2Generation
                    }
                    if (task.generation != expectedGen) continue

                    updateSideState(task.side) {
                        it.copy(status = LensSideStatus.ANALYZING, errorMessage = null)
                    }
                    val sideLabel = if (task.side == LensSide.SIDE_1) "Side 1" else "Side 2"
                    _lensState.update {
                        it.copy(
                            scanStatusMessage = "Scanning $sideLabel with OCR & rotation detection…",
                            scanErrorDetail = null
                        )
                    }

                    var scannedPageResult: OcrScanPage? = null
                    var scannedHasContent = false
                    var scannedErrorMsg: String? = null
                    var scannedCompleted = false

                    val ocrJob = launch(Dispatchers.IO + lensExceptionHandler) {
                        try {
                            val override = lensPhotoScannerOverride
                            val scanned = if (override != null) {
                                override.invoke(task.uri)
                            } else {
                                getOrCreateCameraHelper().scanPageAndBitmapFromUriAwait(task.uri)
                            }
                            val latestGen = when (task.side) {
                                LensSide.SIDE_1 -> side1Generation
                                LensSide.SIDE_2 -> side2Generation
                            }
                            if (task.generation != latestGen) {
                                safeRecycleDeferred(scanned.uprightBitmap)
                                return@launch
                            }

                            if (task.side == LensSide.SIDE_1) {
                                replaceSideBitmapSafely(LensSide.SIDE_1, scanned.uprightBitmap)
                            } else {
                                replaceSideBitmapSafely(LensSide.SIDE_2, scanned.uprightBitmap)
                            }

                            val hasContent = scanned.uprightBitmap != null ||
                                scanned.page.text.isNotBlank() ||
                                scanned.page.barcodeUrl.isNotBlank()
                            scannedPageResult = scanned.page
                            scannedHasContent = hasContent && scanned.errorMessage == null
                            scannedErrorMsg = scanned.errorMessage ?: if (hasContent) null else "Unable to read photo"
                            scannedCompleted = true
                        } catch (e: CancellationException) {
                            throw e
                        } catch (t: Throwable) {
                            val latestGen = when (task.side) {
                                LensSide.SIDE_1 -> side1Generation
                                LensSide.SIDE_2 -> side2Generation
                            }
                            if (task.generation == latestGen) {
                                scannedHasContent = false
                                scannedErrorMsg = t.localizedMessage ?: "Scan failed"
                                scannedCompleted = true
                            }
                        }
                    }
                    activeOcrJob = ocrJob
                    ocrJob.join()

                    val curGenAfter = when (task.side) {
                        LensSide.SIDE_1 -> side1Generation
                        LensSide.SIDE_2 -> side2Generation
                    }
                    if (task.generation != curGenAfter) continue

                    if (scannedCompleted) {
                        updateSideState(task.side) {
                            it.copy(
                                status = if (scannedHasContent) LensSideStatus.DONE else LensSideStatus.FAILED,
                                page = scannedPageResult ?: it.page,
                                errorMessage = scannedErrorMsg
                            )
                        }
                    }

                    mergeCurrentOcrPages()

                    val stateAfter = _lensState.value
                    val stillWaitingForOcr = stateAfter.side1.status == LensSideStatus.QUEUED ||
                        stateAfter.side1.status == LensSideStatus.ANALYZING ||
                        stateAfter.side2.status == LensSideStatus.QUEUED ||
                        stateAfter.side2.status == LensSideStatus.ANALYZING

                    if (!stillWaitingForOcr && scanQueueChannel.isEmpty) {
                        runGeminiForLoadedBitmaps()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    android.util.Log.e("CoffeeViewModel", "Lens worker iteration failed", t)
                    updateSideState(task.side) {
                        it.copy(
                            status = LensSideStatus.FAILED,
                            errorMessage = t.localizedMessage ?: "Scan failed"
                        )
                    }
                    _lensState.update {
                        it.copy(
                            isGeminiRunning = false,
                            scanErrorDetail = t.localizedMessage ?: "Scan error"
                        )
                    }
                }
            }
        }
    }

    private fun mergeCurrentOcrPages() {
        val state = _lensState.value
        val pages = listOfNotNull(state.side1.page, state.side2.page)
            .filter { it.text.isNotBlank() || it.barcodeUrl.isNotBlank() }
        val combinedText = pages.map { it.text.trim() }.filter { it.isNotEmpty() }.joinToString("\n\n")
        val barcodeUrl = pages.firstOrNull { it.barcodeUrl.isNotBlank() }?.barcodeUrl.orEmpty()
        val knownRoasters = knownRoasterNamesSnapshot()
        val preferredOrder = BrewRecipeOrderPrefs.loadPreferredOrder(getApplication())

        var parsed = if (pages.isNotEmpty()) {
            CoffeeLensParser.parsePages(
                pages = pages,
                knownRoasters = knownRoasters,
                existingCoffees = allCoffees.value,
                preferredRecipeOrder = preferredOrder
            ).let { res ->
                if (barcodeUrl.isNotBlank() && res.passportUrl.isBlank()) res.copy(passportUrl = barcodeUrl) else res
            }
        } else {
            ParsedLensResult(rawText = combinedText, passportUrl = barcodeUrl)
        }

        if (state.mode == LensMode.UPDATE_EXISTING) {
            val targetId = state.selectedCoffeeId
            val chosen = if (targetId != null) {
                allCoffees.value.find { it.coffee.id == targetId }
            } else null
            if (chosen != null) {
                parsed = applyCoffeeToParsedResult(chosen, parsed, overwriteIdentity = false)
            }
        }

        val failedMsg = state.side1.errorMessage ?: state.side2.errorMessage
        _lensState.update {
            it.copy(
                rawText = combinedText,
                parsedResult = parsed,
                scanStatusMessage = when {
                    it.loadedSidesCount == 0 -> null
                    parsed.hasAnyDetectedData() -> "OCR complete for ${it.loadedSidesCount} side(s)"
                    combinedText.isNotBlank() -> "OCR text captured — fill any missing fields"
                    else -> it.scanStatusMessage
                },
                scanErrorDetail = when {
                    failedMsg != null && !parsed.hasAnyDetectedData() && combinedText.isBlank() -> failedMsg
                    it.loadedSidesCount > 0 &&
                        pages.isEmpty() &&
                        it.side1.status != LensSideStatus.QUEUED &&
                        it.side1.status != LensSideStatus.ANALYZING &&
                        it.side2.status != LensSideStatus.QUEUED &&
                        it.side2.status != LensSideStatus.ANALYZING -> "No readable text found on loaded photo(s)"
                    else -> null
                }
            )
        }
    }

    private suspend fun runGeminiForLoadedBitmaps() {
        val bitmaps = listOfNotNull(side1Bitmap, side2Bitmap)
            .filter { !it.isRecycled && it.width > 0 && it.height > 0 }
        val stateSnapshot = _lensState.value
        val pages = listOfNotNull(stateSnapshot.side1.page, stateSnapshot.side2.page)
            .filter { it.text.isNotBlank() || it.barcodeUrl.isNotBlank() }
        val combinedText = stateSnapshot.rawText
        val barcodeUrl = pages.firstOrNull { it.barcodeUrl.isNotBlank() }?.barcodeUrl.orEmpty()
        val offlineParsed = stateSnapshot.parsedResult
        val knownRoasters = knownRoasterNamesSnapshot()
        val preferredOrder = BrewRecipeOrderPrefs.loadPreferredOrder(getApplication())

        if (bitmaps.isEmpty()) return

        activeGeminiJob?.cancel()
        val gen1AtStart = side1Generation
        val gen2AtStart = side2Generation

        _lensState.update {
            it.copy(
                isGeminiRunning = true,
                scanStatusMessage = "Analyzing handwriting & label with Gemini Vision…",
                scanErrorDetail = null
            )
        }

        val job = viewModelScope.launch(Dispatchers.IO + lensExceptionHandler) {
            try {
                val geminiOverride = lensGeminiOverride
                val outcome = if (geminiOverride != null) {
                    geminiOverride.invoke(bitmaps, knownRoasters)
                } else {
                    CoffeeLensGeminiScanner.extractFromImages(bitmaps, knownRoasters)
                }
                if (gen1AtStart != side1Generation || gen2AtStart != side2Generation) return@launch

                when (outcome) {
                    is GeminiVisionOutcome.Success -> {
                        var merged = CoffeeLensParser.mergeGeminiAndOcr(
                            gemini = outcome.result,
                            ocr = offlineParsed,
                            rawText = combinedText,
                            barcodeUrl = barcodeUrl,
                            preferredRecipeOrder = preferredOrder
                        )
                        if (_lensState.value.mode == LensMode.UPDATE_EXISTING) {
                            val targetId = _lensState.value.selectedCoffeeId
                            val chosen = targetId?.let { id -> allCoffees.value.find { it.coffee.id == id } }
                            if (chosen != null) {
                                merged = applyCoffeeToParsedResult(chosen, merged, overwriteIdentity = false)
                            }
                        }
                        if (merged.originCountry.isNotBlank() && merged.originZone.isNotBlank()) {
                            repository.addCustomRegion(merged.originCountry, merged.originZone)
                        }
                        _lensState.update {
                            it.copy(
                                isGeminiRunning = false,
                                parsedResult = merged,
                                scanStatusMessage = "Scanned ${it.loadedSidesCount} photo(s) with Gemini Vision + OCR ✓",
                                scanErrorDetail = null
                            )
                        }
                    }
                    is GeminiVisionOutcome.Failure -> {
                        _lensState.update {
                            it.copy(
                                isGeminiRunning = false,
                                scanStatusMessage = if (offlineParsed.hasAnyDetectedData() || combinedText.isNotBlank()) {
                                    "Offline OCR applied (${outcome.errorMessage})"
                                } else null,
                                scanErrorDetail = if (!offlineParsed.hasAnyDetectedData() && combinedText.isBlank()) {
                                    "No text detected. ${outcome.errorMessage}"
                                } else null
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                android.util.Log.e("CoffeeViewModel", "Gemini Vision job failed", t)
                if (gen1AtStart == side1Generation && gen2AtStart == side2Generation) {
                    _lensState.update {
                        it.copy(
                            isGeminiRunning = false,
                            scanStatusMessage = if (offlineParsed.hasAnyDetectedData() || combinedText.isNotBlank()) {
                                "Offline OCR applied (${t.localizedMessage ?: "AI unavailable"})"
                            } else null,
                            scanErrorDetail = if (!offlineParsed.hasAnyDetectedData() && combinedText.isBlank()) {
                                "No text detected. ${t.localizedMessage ?: "Scan error"}"
                            } else null
                        )
                    }
                }
            } finally {
                if (gen1AtStart == side1Generation && gen2AtStart == side2Generation) {
                    _lensState.update { it.copy(isGeminiRunning = false) }
                }
            }
        }
        activeGeminiJob = job
        job.join()
    }

    fun enqueueLensSidePhoto(side: LensSide, uri: Uri) {
        activeGeminiJob?.cancel()
        val currentAnalyzingSide = when {
            _lensState.value.side1.status == LensSideStatus.ANALYZING -> LensSide.SIDE_1
            _lensState.value.side2.status == LensSideStatus.ANALYZING -> LensSide.SIDE_2
            else -> null
        }
        if (currentAnalyzingSide == side) {
            activeOcrJob?.cancel()
        }

        val gen = if (side == LensSide.SIDE_1) {
            replaceSideBitmapSafely(LensSide.SIDE_1, null)
            ++side1Generation
        } else {
            replaceSideBitmapSafely(LensSide.SIDE_2, null)
            ++side2Generation
        }

        _lensState.update { cur ->
            val nextSide = LensSideScanState(uri = uri, status = LensSideStatus.QUEUED)
            cur.copy(
                side1 = if (side == LensSide.SIDE_1) nextSide else cur.side1,
                side2 = if (side == LensSide.SIDE_2) nextSide else cur.side2,
                rawText = "",
                parsedResult = ParsedLensResult(),
                isGeminiRunning = false,
                scanStatusMessage = "Queued ${if (side == LensSide.SIDE_1) "Side 1" else "Side 2"} for OCR…",
                scanErrorDetail = null
            )
        }
        scanQueueChannel.trySend(ScanQueueTask(side, uri, gen))
    }

    fun enqueueLensPhotos(uris: List<Uri>) {
        val capped = uris.take(2)
        if (capped.isEmpty()) return
        if (capped.size == 1) {
            enqueueLensSidePhoto(LensSide.SIDE_1, capped[0])
        } else {
            // Queue both sides back-to-back without dropping Side 1 when Side 2 arrives
            activeGeminiJob?.cancel()
            activeOcrJob?.cancel()
            replaceSideBitmapSafely(LensSide.SIDE_1, null)
            replaceSideBitmapSafely(LensSide.SIDE_2, null)
            val g1 = ++side1Generation
            val g2 = ++side2Generation
            _lensState.update { cur ->
                cur.copy(
                    side1 = LensSideScanState(uri = capped[0], status = LensSideStatus.QUEUED),
                    side2 = LensSideScanState(uri = capped[1], status = LensSideStatus.QUEUED),
                    rawText = "",
                    parsedResult = ParsedLensResult(),
                    isGeminiRunning = false,
                    scanStatusMessage = "Queued 2 photos for OCR…",
                    scanErrorDetail = null
                )
            }
            scanQueueChannel.trySend(ScanQueueTask(LensSide.SIDE_1, capped[0], g1))
            scanQueueChannel.trySend(ScanQueueTask(LensSide.SIDE_2, capped[1], g2))
        }
    }

    fun retryLensSide(side: LensSide) {
        val uri = if (side == LensSide.SIDE_1) _lensState.value.side1.uri else _lensState.value.side2.uri
        if (uri != null) enqueueLensSidePhoto(side, uri)
    }

    fun rescanLoadedLensPhotos() {
        val s1 = _lensState.value.side1.uri
        val s2 = _lensState.value.side2.uri
        when {
            s1 != null && s2 != null -> enqueueLensPhotos(listOf(s1, s2))
            s1 != null -> enqueueLensSidePhoto(LensSide.SIDE_1, s1)
            s2 != null -> enqueueLensSidePhoto(LensSide.SIDE_2, s2)
        }
    }

    fun clearLensSide(side: LensSide) {
        activeGeminiJob?.cancel()
        if ((side == LensSide.SIDE_1 && _lensState.value.side1.status == LensSideStatus.ANALYZING) ||
            (side == LensSide.SIDE_2 && _lensState.value.side2.status == LensSideStatus.ANALYZING)
        ) {
            activeOcrJob?.cancel()
        }
        if (side == LensSide.SIDE_1) {
            side1Generation++
            replaceSideBitmapSafely(LensSide.SIDE_1, null)
        } else {
            side2Generation++
            replaceSideBitmapSafely(LensSide.SIDE_2, null)
        }
        _lensState.update { cur ->
            cur.copy(
                side1 = if (side == LensSide.SIDE_1) LensSideScanState() else cur.side1,
                side2 = if (side == LensSide.SIDE_2) LensSideScanState() else cur.side2,
                rawText = "",
                parsedResult = ParsedLensResult(),
                isGeminiRunning = false,
                scanStatusMessage = null,
                scanErrorDetail = null
            )
        }
        if (_lensState.value.hasAnySideLoaded) {
            mergeCurrentOcrPages()
        }
    }

    fun clearAllLensState() {
        activeGeminiJob?.cancel()
        activeOcrJob?.cancel()
        side1Generation++
        side2Generation++
        side1Bitmap = null
        side2Bitmap = null
        _lensState.update { cur ->
            LensQueueState(mode = cur.mode, selectedCoffeeId = cur.selectedCoffeeId)
        }
    }

    fun releaseLensCameraOnDismiss() {
        val old1 = side1Bitmap
        val old2 = side2Bitmap
        val runningGemini = activeGeminiJob
        activeGeminiJob?.cancel()
        activeOcrJob?.cancel()
        side1Generation++
        side2Generation++
        side1Bitmap = null
        side2Bitmap = null
        _lensState.update { cur ->
            LensQueueState(mode = cur.mode, selectedCoffeeId = cur.selectedCoffeeId)
        }
        safeRecycleAfterJob(old1, runningGemini)
        safeRecycleAfterJob(old2, runningGemini)
        cameraHelperInstance?.shutdown()
        cameraHelperInstance = null
    }

    private fun replaceSideBitmapSafely(side: LensSide, nextBitmap: Bitmap?) {
        val old = if (side == LensSide.SIDE_1) {
            side1Bitmap.also { side1Bitmap = nextBitmap }
        } else {
            side2Bitmap.also { side2Bitmap = nextBitmap }
        }
        if (old != null && old !== nextBitmap) {
            val runningGemini = activeGeminiJob
            if (runningGemini == null || !runningGemini.isActive) {
                safeRecycleAfterJob(old, null)
            }
        }
    }

    private fun safeRecycleAfterJob(bitmap: Bitmap?, job: Job?) {
        if (bitmap == null || bitmap.isRecycled) return
        if (job != null && job.isActive) {
            job.invokeOnCompletion {
                try {
                    if (!bitmap.isRecycled) bitmap.recycle()
                } catch (_: Throwable) {}
            }
        } else {
            try {
                if (!bitmap.isRecycled) bitmap.recycle()
            } catch (_: Throwable) {}
        }
    }

    private fun safeRecycleDeferred(bitmap: Bitmap?) {
        safeRecycleAfterJob(bitmap, activeGeminiJob)
    }

    fun setLensMode(mode: LensMode) {
        _lensState.update { cur ->
            var nextResult = cur.parsedResult
            var nextSelectedId = cur.selectedCoffeeId
            if (mode == LensMode.UPDATE_EXISTING) {
                val chosen = (nextSelectedId?.let { id -> allCoffees.value.find { it.coffee.id == id } })
                    ?: allCoffees.value.firstOrNull()
                if (chosen != null) {
                    nextSelectedId = chosen.coffee.id
                    nextResult = applyCoffeeToParsedResult(
                        chosen,
                        cur.parsedResult,
                        overwriteIdentity = cur.parsedResult.name.isBlank() && cur.parsedResult.roaster.isBlank()
                    )
                }
            }
            cur.copy(mode = mode, selectedCoffeeId = nextSelectedId, parsedResult = nextResult)
        }
    }

    fun setSelectedLensCoffee(coffeeId: String) {
        _lensState.update { cur ->
            val chosen = allCoffees.value.find { it.coffee.id == coffeeId }
            val nextResult = if (chosen != null) {
                applyCoffeeToParsedResult(chosen, cur.parsedResult, overwriteIdentity = true)
            } else cur.parsedResult
            cur.copy(selectedCoffeeId = coffeeId, parsedResult = nextResult)
        }
    }

    fun updateLensRawText(rawText: String) {
        val parsed = parseLensText(rawText)
        _lensState.update { cur ->
            cur.copy(rawText = rawText, parsedResult = parsed, scanStatusMessage = null, scanErrorDetail = null)
        }
    }

    fun updateLensParsedResult(transform: (ParsedLensResult) -> ParsedLensResult) {
        _lensState.update { cur ->
            cur.copy(parsedResult = transform(cur.parsedResult))
        }
    }

    fun applyLiveCameraPage(page: OcrScanPage) {
        try {
            val knownRoasters = knownRoasterNamesSnapshot()
            val preferredOrder = BrewRecipeOrderPrefs.loadPreferredOrder(getApplication())
            val parsed = CoffeeLensParser.parsePages(
                pages = listOf(page),
                knownRoasters = knownRoasters,
                existingCoffees = allCoffees.value,
                preferredRecipeOrder = preferredOrder
            )
            _lensState.update { cur ->
                val preservedUrl = parsed.passportUrl.ifBlank {
                    CoffeeLensParser.normalizeValidHttpUrl(page.barcodeUrl)
                        .ifBlank { cur.parsedResult.passportUrl }
                }
                val nextParsed = if (preservedUrl != parsed.passportUrl) {
                    parsed.copy(passportUrl = preservedUrl)
                } else parsed
                cur.copy(rawText = page.text, parsedResult = nextParsed)
            }
        } catch (t: Throwable) {
            android.util.Log.w("CoffeeViewModel", "Live camera OCR page parse error", t)
        }
    }

    fun swapAmbiguousRecipeOrder() {
        _lensState.update { cur ->
            val alts = cur.parsedResult.recipeAlternatives
            if (alts.size <= 1) return@update cur
            val currentIdx = alts.indexOfFirst { it.orderLabel == cur.parsedResult.recipeAppliedOrder }
            val nextIdx = if (currentIdx < 0) 0 else (currentIdx + 1) % alts.size
            val chosen = alts[nextIdx]
            BrewRecipeOrderPrefs.savePreferredOrder(getApplication(), chosen.fieldsOrder)
            cur.copy(
                parsedResult = cur.parsedResult.copy(
                    dose = chosen.dose,
                    grindSetting = chosen.grind,
                    yieldMl = chosen.yieldMl,
                    time = chosen.time,
                    recipeAppliedOrder = chosen.orderLabel,
                    recipeNeedsCheck = true
                )
            )
        }
    }

    private fun applyCoffeeToParsedResult(
        cwr: CoffeeWithRecipes,
        current: ParsedLensResult,
        overwriteIdentity: Boolean
    ): ParsedLensResult {
        val c = cwr.coffee
        val r = cwr.recipes.firstOrNull()
        val country = c.displayCountry
        val zone = c.displayZone
        val alt = if (c.altitude.isNotBlank()) c.altitude else c.displayAltitude
        val fullOrigin = if (country.isNotBlank() && zone.isNotBlank()) {
            "$country · $zone"
        } else {
            country.ifBlank { zone }.ifBlank { c.displayOrigin }
        }
        return current.copy(
            roaster = if (overwriteIdentity) c.roaster.ifBlank { current.roaster } else current.roaster.ifBlank { c.roaster },
            name = if (overwriteIdentity) c.name.ifBlank { current.name } else current.name.ifBlank { c.name },
            originCountry = if (overwriteIdentity) country.ifBlank { current.originCountry } else current.originCountry.ifBlank { country },
            originZone = if (overwriteIdentity) zone.ifBlank { current.originZone } else current.originZone.ifBlank { zone },
            farm = if (overwriteIdentity) c.farm.ifBlank { current.farm } else current.farm.ifBlank { c.farm },
            altitude = if (overwriteIdentity) alt.ifBlank { current.altitude } else current.altitude.ifBlank { alt },
            origin = if (overwriteIdentity) fullOrigin.ifBlank { current.origin } else current.origin.ifBlank { fullOrigin },
            process = if (overwriteIdentity) c.process.ifBlank { current.process } else current.process.ifBlank { c.process },
            variety = if (overwriteIdentity) c.variety.ifBlank { current.variety } else current.variety.ifBlank { c.variety },
            notes = if (overwriteIdentity) c.notes.ifBlank { current.notes } else current.notes.ifBlank { c.notes },
            roastLevel = if (overwriteIdentity) c.roastLevel.ifBlank { current.roastLevel } else current.roastLevel.ifBlank { c.roastLevel },
            dose = current.dose.ifBlank { r?.dose.orEmpty() },
            yieldMl = current.yieldMl.ifBlank { r?.yieldMl.orEmpty() },
            time = current.time.ifBlank { r?.time.orEmpty() },
            grindSetting = current.grindSetting.ifBlank { r?.grindSetting.orEmpty() },
            waterTemp = current.waterTemp.ifBlank { r?.waterTemp.orEmpty() },
            grinder = current.grinder.ifBlank { r?.grinder.orEmpty() },
            grinderType = if (current.grinderType != "Original") current.grinderType else r?.grinderType.orEmpty().ifBlank { "Original" },
            grinderUpgrade = current.grinderUpgrade.ifBlank { r?.grinderUpgrade.orEmpty() },
            machine = current.machine.ifBlank { r?.machine.orEmpty() },
            roast = current.roast.ifBlank { r?.roast.orEmpty() },
            passportUrl = current.passportUrl.ifBlank { c.digitalPassportUrl }
        )
    }

    fun addCoffeeFromLens(result: ParsedLensResult) {
        viewModelScope.launch(lensExceptionHandler) {
            try {
                _saveState.value = "saving…"
                val targetCoffeeId = repository.upsertCoffeeFromLens(result)
                val savedCustom = if (result.originCountry.isNotBlank() && result.originZone.isNotBlank()) {
                    repository.addCustomRegion(result.originCountry, result.originZone)
                } else null
                executeFirebaseSyncIfEnabled { uid ->
                    database.coffeeDao().getCoffeeById(targetCoffeeId)?.let { cwr ->
                        firestoreRepo?.saveCoffee(uid, cwr.coffee)
                        cwr.recipes.forEach { r -> firestoreRepo?.saveRecipe(uid, r, cwr.coffee, currentAuthorName) }
                    }
                    savedCustom?.let { firestoreRepo?.saveCustomRegion(uid, it) }
                }
                releaseLensCameraOnDismiss()
                _saveState.value = "saved"
                isLensOpen.value = false
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                android.util.Log.e("CoffeeViewModel", "Error adding coffee from Lens", t)
                _saveState.value = "error"
            }
        }
    }

    fun updateCoffeeFromLens(coffeeId: String, result: ParsedLensResult) {
        viewModelScope.launch(lensExceptionHandler) {
            try {
                _saveState.value = "saving…"
                val updatedCwr = repository.updateCoffeeFromLens(coffeeId, result)
                if (updatedCwr == null) {
                    _saveState.value = "error"
                    return@launch
                }
                val savedCustom = if (result.originCountry.isNotBlank() && result.originZone.isNotBlank()) {
                    repository.addCustomRegion(result.originCountry, result.originZone)
                } else null

                executeFirebaseSyncIfEnabled { uid ->
                    firestoreRepo?.saveCoffee(uid, updatedCwr.coffee)
                    updatedCwr.recipes.forEach { r ->
                        firestoreRepo?.saveRecipe(uid, r, updatedCwr.coffee, currentAuthorName)
                    }
                    savedCustom?.let { firestoreRepo?.saveCustomRegion(uid, it) }
                }

                releaseLensCameraOnDismiss()
                _saveState.value = "saved"
                isLensOpen.value = false
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                android.util.Log.e("CoffeeViewModel", "Error updating coffee from Lens", t)
                _saveState.value = "error"
            }
        }
    }

    // Copy formatted text
    fun openCopyModal(coffee: CoffeeWithRecipes, recipe: RecipeEntity? = null) {
        copyModalText.value = repository.buildShareText(coffee, recipe)
    }

    fun setPublicRecipeSearchQuery(query: String) {
        _publicRecipeSearchQuery.value = query
    }

    fun toggleRecipePublicStatus(coffeeId: String, recipeId: String, isPublic: Boolean, authorName: String = "Coffee Barista") {
        viewModelScope.launch {
            _saveState.value = "saving…"
            synchronized(dirtyRecipeIds) { dirtyRecipeIds.add(recipeId) }
            try {
                repository.setRecipePublicStatus(coffeeId, recipeId, isPublic)
                val targetRecipe = database.coffeeDao().getRecipeById(recipeId)
                val coffee = database.coffeeDao().getCoffeeById(coffeeId)?.coffee
                if (targetRecipe != null) {
                    cachedRemoteRecipes = cachedRemoteRecipes?.map { r ->
                        if (r.id == recipeId) targetRecipe else r
                    }
                    executeFirebaseSyncIfEnabled { uid ->
                        if (coffee != null) {
                            firestoreRepo?.saveRecipe(uid, targetRecipe.copy(isPublic = isPublic), coffee, authorName)
                        }
                    }
                }
                _saveState.value = "saved"
            } finally {
                synchronized(dirtyRecipeIds) { dirtyRecipeIds.remove(recipeId) }
            }
        }
    }

    fun importCommunityRecipe(publicRecipe: com.example.data.model.PublicRecipe) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            val newCoffeeId = repository.importPublicRecipe(publicRecipe)
            executeFirebaseSyncIfEnabled { uid ->
                database.coffeeDao().getCoffeeById(newCoffeeId)?.let { cwr ->
                    firestoreRepo?.saveCoffee(uid, cwr.coffee)
                    cwr.recipes.forEach { r -> firestoreRepo?.saveRecipe(uid, r, cwr.coffee) }
                }
            }
            _saveState.value = "saved"
            isCommunityRecipesOpen.value = false
        }
    }

    fun toggleStarPublicRecipe(recipe: com.example.data.model.PublicRecipe) {
        val uid = activeUserId ?: return
        val repo = firestoreRepo ?: return

        val prevStarred = _starredPublicRecipeIds.value
        val prevRecipes = _publicRecipes.value
        val wasStarred = recipe.id in prevStarred

        // Optimistic update
        _starredPublicRecipeIds.value = if (wasStarred) prevStarred - recipe.id else prevStarred + recipe.id
        _publicRecipes.value = prevRecipes.map { item ->
            if (item.id == recipe.id) {
                val nextCount = if (wasStarred) (item.starCount - 1).coerceAtLeast(0) else item.starCount + 1
                item.copy(starCount = nextCount)
            } else {
                item
            }
        }

        viewModelScope.launch {
            try {
                val nowStarred = repo.toggleStarPublicRecipe(recipe.id, uid)
                val currentSet = _starredPublicRecipeIds.value
                _starredPublicRecipeIds.value = if (nowStarred) currentSet + recipe.id else currentSet - recipe.id
            } catch (_: Exception) {
                // Revert optimistic change on failure
                _starredPublicRecipeIds.value = prevStarred
                _publicRecipes.value = prevRecipes
            }
        }
    }

    fun deletePublicCommunityRecipe(recipe: com.example.data.model.PublicRecipe) {
        val uid = activeUserId ?: return
        if (recipe.authorId != uid) return
        val repo = firestoreRepo ?: return

        val prevRecipes = _publicRecipes.value
        _publicRecipes.value = prevRecipes.filterNot { it.id == recipe.id }

        viewModelScope.launch {
            _saveState.value = "saving…"
            val deleted = repo.deletePublicRecipe(recipe.id)
            if (deleted) {
                val localRecipe = database.coffeeDao().getRecipeById(recipe.id)
                if (localRecipe != null) {
                    repository.setRecipePublicStatus(localRecipe.coffeeId, localRecipe.id, false)
                    val coffee = database.coffeeDao().getCoffeeById(localRecipe.coffeeId)?.coffee
                    if (coffee != null) {
                        repo.saveRecipe(uid, localRecipe.copy(isPublic = false), coffee, currentAuthorName)
                    }
                }
                _saveState.value = "saved"
            } else {
                _publicRecipes.value = prevRecipes
                _saveState.value = "error"
            }
        }
    }

    private suspend fun checkForDuplicateRecipesOnce() {
        if (prefs.getBoolean("duplicate_recipe_cleanup_prompted_v1", false)) return
        val groups = repository.findDuplicateRecipeGroups()
        if (groups.isNotEmpty()) {
            _duplicateRecipeGroupsToConfirm.value = groups
        }
    }

    fun confirmDeleteDuplicateRecipes() {
        val groups = _duplicateRecipeGroupsToConfirm.value
        prefs.edit().putBoolean("duplicate_recipe_cleanup_prompted_v1", true).apply()
        _duplicateRecipeGroupsToConfirm.value = emptyList()
        if (groups.isEmpty()) return

        val idsToDelete = groups.flatMap { g -> g.duplicates.map { it.id } }
        viewModelScope.launch {
            repository.deleteDuplicateRecipesByIds(idsToDelete)
            executeFirebaseSyncIfEnabled { uid ->
                idsToDelete.forEach { recId ->
                    firestoreRepo?.deleteRecipe(uid, recId)
                }
            }
        }
    }

    fun dismissDuplicateCleanup() {
        prefs.edit().putBoolean("duplicate_recipe_cleanup_prompted_v1", true).apply()
        _duplicateRecipeGroupsToConfirm.value = emptyList()
    }

    override fun onCleared() {
        super.onCleared()
        cleanupFirestoreSync?.invoke()
        publicRecipesJob?.cancel()
        releaseLensCameraOnDismiss()
        scanQueueChannel.close()
    }
}
