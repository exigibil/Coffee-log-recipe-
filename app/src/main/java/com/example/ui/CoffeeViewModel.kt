package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.ParsedLensResult
import com.example.data.local.CoffeeDatabase
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.originCountry
import com.example.data.local.entity.region
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.repository.CoffeeRepository
import com.example.data.repository.FirestoreCoffeeRepository
import com.example.data.repository.ImportMode
import com.example.data.variety.CoffeeVarietyManager
import com.example.ui.auth.StorageLocation
import com.example.util.SearchUtils
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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

enum class CoffeeSortOption(val displayName: String) {
    ROASTER_DEFAULT("Roaster"),
    ORIGIN_COUNTRY("Origin Country"),
    REGION("Region"),
    VARIETY("Variety"),
    PROCESS("Process")
}


class CoffeeViewModel(application: Application) : AndroidViewModel(application) {
    private val database = CoffeeDatabase.getDatabase(application)
    val repository = CoffeeRepository(database.coffeeDao(), database.roasterDao(), viewModelScope)
    private val prefs = application.getSharedPreferences("coffee_settings_prefs", Context.MODE_PRIVATE)

    val allCoffees: StateFlow<List<CoffeeWithRecipes>> = repository.allCoffees
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allRoasters: StateFlow<List<RoasterEntity>> = repository.allRoasters
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        CoffeeVarietyManager.init(application)
        viewModelScope.launch {
            repository.scanAndNormalizeExistingDatabaseCoffees()
            checkForDuplicateRecipesOnce()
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

    // Remote snapshot buffer & local-edit echo guard
    private var cachedRemoteCoffees: List<CoffeeEntity>? = null
    private var cachedRemoteRecipes: List<RecipeEntity>? = null
    private var cachedRemoteRoasters: List<RoasterEntity>? = null
    private val dirtyRecipeIds = mutableSetOf<String>()
    private var publicRecipesJob: Job? = null

    private val _duplicateRecipeGroupsToConfirm = MutableStateFlow<List<com.example.data.repository.DuplicateRecipeGroup>>(emptyList())
    val duplicateRecipeGroupsToConfirm: StateFlow<List<com.example.data.repository.DuplicateRecipeGroup>> = _duplicateRecipeGroupsToConfirm.asStateFlow()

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
        if (SearchUtils.matchesAny(q, c.name, c.roaster, c.origin, c.process, c.variety, c.notes, c.farm, c.altitude, c.displayCountry, c.displayZone)) {
            return true
        }

        return cwr.recipes.any { r ->
            SearchUtils.matchesAny(q, r.grinder, r.machine, r.grindSetting, r.roast, r.grinderUpgrade, r.notes)
        }
    }

    var currentAuthorName: String = "Coffee Barista"

    fun setStorageLocation(location: StorageLocation, userId: String? = null, databaseId: String? = null, authorName: String? = null) {
        _storageLocation.value = location
        activeUserId = userId
        if (!authorName.isNullOrBlank()) {
            currentAuthorName = authorName
        }

        cleanupFirestoreSync?.invoke()
        cleanupFirestoreSync = null
        publicRecipesJob?.cancel()
        publicRecipesJob = null

        if (location == StorageLocation.FIREBASE && userId != null && !databaseId.isNullOrBlank()) {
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
                repo.observePublicRecipes().collect { list ->
                    _publicRecipes.value = list
                    val ids = list.map { it.id }
                    _starredPublicRecipeIds.value = repo.fetchUserStarredRecipeIds(userId, ids)
                }
            }
        } else {
            firestoreRepo = null
            _starredPublicRecipeIds.value = emptySet()
            _syncStatus.value = SyncStatus.OFFLINE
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
            }
        )

        // Perform initial push and fetch
        viewModelScope.launch {
            try {
                val currentCoffees = allCoffees.first()
                val currentRoasters = allRoasters.first()
                if (currentCoffees.isNotEmpty()) {
                    repo.syncAllLocalToFirebase(
                        userId = userId,
                        coffees = currentCoffees.map { it.coffee },
                        recipes = currentCoffees.flatMap { it.recipes },
                        roasters = currentRoasters,
                        authorName = currentAuthorName
                    )
                }
                val (remoteCoffees, remoteRecipes, remoteRoasters) = repo.fetchAllUserData(userId)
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
            if (_storageLocation.value == StorageLocation.FIREBASE && activeUserId != null && firestoreRepo != null) {
                startFirestoreSync(activeUserId!!, firestoreRepo!!)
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
                if (_storageLocation.value == StorageLocation.FIREBASE && activeUserId != null) {
                    val repo = firestoreRepo
                    if (repo == null) {
                        _syncStatus.value = SyncStatus.PENDING_CHANGES
                        _syncFeedbackMessage.value = "Firebase connection unavailable."
                        return@launch
                    }

                    val currentCoffees = allCoffees.first()
                    val currentRoasters = allRoasters.first()

                    // 1. Upload local data to Firebase
                    repo.syncAllLocalToFirebase(
                        userId = activeUserId!!,
                        coffees = currentCoffees.map { it.coffee },
                        recipes = currentCoffees.flatMap { it.recipes },
                        roasters = currentRoasters,
                        authorName = currentAuthorName
                    )

                    // 2. Fetch all remote data from Firebase
                    val (remoteCoffees, remoteRecipes, remoteRoasters) = repo.fetchAllUserData(activeUserId!!)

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
                } else {
                    _syncStatus.value = SyncStatus.OFFLINE
                    _syncFeedbackMessage.value = "Local storage active. Switch to Firebase to sync across devices."
                }
            } catch (e: Exception) {
                _syncStatus.value = SyncStatus.PENDING_CHANGES
                _syncFeedbackMessage.value = "Sync failed: ${e.localizedMessage ?: "Network or connection error"}"
            }
        }
    }

    private fun recordPendingChange() {
        val count = _pendingChangesCount.value + 1
        _pendingChangesCount.value = count
        prefs.edit().putInt("pending_changes_count", count).apply()
        _syncStatus.value = SyncStatus.PENDING_CHANGES
    }

    private fun recordSyncSuccess() {
        _syncStatus.value = SyncStatus.SYNCED
        _pendingChangesCount.value = 0
        prefs.edit().putInt("pending_changes_count", 0).apply()
        val now = System.currentTimeMillis()
        _lastSyncTime.value = now
        prefs.edit().putLong("last_sync_timestamp", now).apply()
    }

    private suspend fun executeFirebaseSyncIfEnabled(syncAction: suspend () -> Unit) {
        if (_storageLocation.value == StorageLocation.FIREBASE && activeUserId != null) {
            if (_isAutoSyncEnabled.value) {
                try {
                    _syncStatus.value = SyncStatus.SYNCING
                    syncAction()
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
            executeFirebaseSyncIfEnabled {
                database.coffeeDao().getCoffeeById(coffeeId)?.coffee?.let { updated ->
                    firestoreRepo?.saveCoffee(activeUserId!!, updated)
                }
            }
            _saveState.value = "saved"
        }
    }

    fun updateCoffeeOrigin(coffeeId: String, country: String, zone: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.updateCoffeeOrigin(coffeeId, country, zone)
            executeFirebaseSyncIfEnabled {
                database.coffeeDao().getCoffeeById(coffeeId)?.coffee?.let { updated ->
                    firestoreRepo?.saveCoffee(activeUserId!!, updated)
                }
            }
            _saveState.value = "saved"
        }
    }

    fun updateCoffeeRoaster(coffeeId: String, newRoaster: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.updateCoffeeField(coffeeId, "roaster", newRoaster)
            executeFirebaseSyncIfEnabled {
                database.coffeeDao().getCoffeeById(coffeeId)?.coffee?.let { updated ->
                    firestoreRepo?.saveCoffee(activeUserId!!, updated)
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
                    executeFirebaseSyncIfEnabled {
                        val coffee = database.coffeeDao().getCoffeeById(coffeeId)?.coffee
                        firestoreRepo?.saveRecipe(activeUserId!!, updated, coffee, currentAuthorName)
                    }
                }
                _saveState.value = "saved"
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
        notes: String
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
                notes = notes
            )
            executeFirebaseSyncIfEnabled {
                database.coffeeDao().getCoffeeById(newCoffeeId)?.let { cwr ->
                    firestoreRepo?.saveCoffee(activeUserId!!, cwr.coffee)
                    cwr.recipes.forEach { r -> firestoreRepo?.saveRecipe(activeUserId!!, r, cwr.coffee, currentAuthorName) }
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
    ) = addCoffee(roaster, name, originCountry, originZone, "", "", process, variety, notes)

    fun addCoffee(roaster: String, name: String, origin: String, process: String, variety: String, notes: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            val newCoffeeId = repository.addCoffee(roaster, name, origin, process, variety, notes)
            executeFirebaseSyncIfEnabled {
                database.coffeeDao().getCoffeeById(newCoffeeId)?.let { cwr ->
                    firestoreRepo?.saveCoffee(activeUserId!!, cwr.coffee)
                    cwr.recipes.forEach { r -> firestoreRepo?.saveRecipe(activeUserId!!, r, cwr.coffee, currentAuthorName) }
                }
            }
            _saveState.value = "saved"
            isAddCoffeeOpen.value = false
        }
    }

    fun deleteCoffee(coffeeId: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.deleteCoffee(coffeeId)
            executeFirebaseSyncIfEnabled {
                firestoreRepo?.deleteCoffee(activeUserId!!, coffeeId)
            }
            _saveState.value = "saved"
        }
    }

    fun addRecipe(coffeeId: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.addRecipe(coffeeId)
            executeFirebaseSyncIfEnabled {
                val cwr = database.coffeeDao().getCoffeeById(coffeeId)
                cwr?.recipes?.forEach { r ->
                    firestoreRepo?.saveRecipe(activeUserId!!, r, cwr.coffee, currentAuthorName)
                }
            }
            _saveState.value = "saved"
        }
    }

    fun deleteRecipe(coffeeId: String, recipeId: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.deleteRecipe(coffeeId, recipeId)
            executeFirebaseSyncIfEnabled {
                firestoreRepo?.deleteRecipe(activeUserId!!, recipeId)
            }
            _saveState.value = "saved"
        }
    }

    fun addRoaster(name: String) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            repository.addRoaster(name)
            executeFirebaseSyncIfEnabled {
                database.roasterDao().getRoastersList().find { it.name.equals(name.trim(), ignoreCase = true) }?.let { roaster ->
                    firestoreRepo?.saveRoaster(activeUserId!!, roaster)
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
            executeFirebaseSyncIfEnabled {
                firestoreRepo?.deleteRoaster(activeUserId!!, oldName)
                database.roasterDao().getRoastersList().find { it.name.equals(newName.trim(), ignoreCase = true) }?.let { roaster ->
                    firestoreRepo?.saveRoaster(activeUserId!!, roaster)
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
            executeFirebaseSyncIfEnabled {
                firestoreRepo?.deleteRoaster(activeUserId!!, name)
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
            executeFirebaseSyncIfEnabled {
                val currentCoffees = allCoffees.first()
                val currentRoasters = allRoasters.first()
                firestoreRepo?.syncAllLocalToFirebase(
                    userId = activeUserId!!,
                    coffees = currentCoffees.map { it.coffee },
                    recipes = currentCoffees.flatMap { it.recipes },
                    roasters = currentRoasters
                )
            }
            _saveState.value = "saved"
        }
    }

    // Lens Smart Scanning feature
    fun parseLensText(text: String): ParsedLensResult {
        return CoffeeLensParser.parse(text)
    }

    fun addCoffeeFromLens(result: ParsedLensResult) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            val targetCoffeeId = repository.upsertCoffeeFromLens(result)
            executeFirebaseSyncIfEnabled {
                database.coffeeDao().getCoffeeById(targetCoffeeId)?.let { cwr ->
                    firestoreRepo?.saveCoffee(activeUserId!!, cwr.coffee)
                    cwr.recipes.forEach { r -> firestoreRepo?.saveRecipe(activeUserId!!, r, cwr.coffee, currentAuthorName) }
                }
            }
            _saveState.value = "saved"
            isLensOpen.value = false
        }
    }

    fun updateCoffeeFromLens(coffeeId: String, result: ParsedLensResult) {
        viewModelScope.launch {
            _saveState.value = "saving…"
            val updatedCwr = repository.updateCoffeeFromLens(coffeeId, result)
            if (updatedCwr == null) {
                _saveState.value = "error"
                return@launch
            }

            executeFirebaseSyncIfEnabled {
                firestoreRepo?.saveCoffee(activeUserId!!, updatedCwr.coffee)
                updatedCwr.recipes.forEach { r ->
                    firestoreRepo?.saveRecipe(activeUserId!!, r, updatedCwr.coffee, currentAuthorName)
                }
            }

            _saveState.value = "saved"
            isLensOpen.value = false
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
                    executeFirebaseSyncIfEnabled {
                        if (coffee != null) {
                            firestoreRepo?.saveRecipe(activeUserId!!, targetRecipe.copy(isPublic = isPublic), coffee, authorName)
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
            executeFirebaseSyncIfEnabled {
                database.coffeeDao().getCoffeeById(newCoffeeId)?.let { cwr ->
                    firestoreRepo?.saveCoffee(activeUserId!!, cwr.coffee)
                    cwr.recipes.forEach { r -> firestoreRepo?.saveRecipe(activeUserId!!, r, cwr.coffee) }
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
            executeFirebaseSyncIfEnabled {
                idsToDelete.forEach { recId ->
                    firestoreRepo?.deleteRecipe(activeUserId!!, recId)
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
    }
}
