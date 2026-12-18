package com.example.ui

import android.util.Log
import com.example.data.equipment.EquipmentPrefs
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.repository.FirestoreCoffeeRepository
import com.example.data.repository.MergeStats
import com.example.ui.auth.StorageLocation
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class CoffeeSyncController(
    private val env: CoffeeVmEnv
) {
    private val _storageLocation = MutableStateFlow(StorageLocation.LOCAL)
    val storageLocation: StateFlow<StorageLocation> = _storageLocation.asStateFlow()

    private val _currentUserId = MutableStateFlow<String?>(null)
    val currentUserId: StateFlow<String?> = _currentUserId.asStateFlow()

    private val _isAutoSyncEnabled = MutableStateFlow(env.prefs.getBoolean("auto_sync_enabled", true))
    val isAutoSyncEnabled: StateFlow<Boolean> = _isAutoSyncEnabled.asStateFlow()

    private val _syncStatus = MutableStateFlow(SyncStatus.OFFLINE)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    private val _lastSyncTime = MutableStateFlow(
        env.prefs.getLong("last_sync_timestamp", 0L).let { if (it == 0L) null else it }
    )
    val lastSyncTime: StateFlow<Long?> = _lastSyncTime.asStateFlow()

    private val _pendingChangesCount = MutableStateFlow(env.prefs.getInt("pending_changes_count", 0))
    val pendingChangesCount: StateFlow<Int> = _pendingChangesCount.asStateFlow()

    private val _syncFeedbackMessage = MutableStateFlow<String?>(null)
    val syncFeedbackMessage: StateFlow<String?> = _syncFeedbackMessage.asStateFlow()

    private val _syncCheckState = MutableStateFlow<SyncCheckState>(SyncCheckState.Idle)
    val syncCheckState: StateFlow<SyncCheckState> = _syncCheckState.asStateFlow()

    val communitySync = CommunityRecipesSyncHelper(env)
    val hasMorePublicRecipes: StateFlow<Boolean> = communitySync.hasMore
    val isLoadingMorePublicRecipes: StateFlow<Boolean> = communitySync.isLoadingMore

    var syncHealthFetcherOverride: (suspend (String) -> Triple<List<CoffeeEntity>, List<RecipeEntity>, List<RoasterEntity>>)? = null
    var syncDelegateOverride: CoffeeViewModel.FirestoreSyncDelegate?
        get() = env.syncDelegateOverride
        set(value) { env.syncDelegateOverride = value }

    @Volatile
    private var isSyncReconciling: Boolean = false
    private var cleanupFirestoreSync: (() -> Unit)? = null
    private var communityVisibilityJob: Job? = null

    fun loadMorePublicRecipes() {
        communitySync.loadMore(env.activeUserId, env.firestoreRepo)
    }

    fun setStorageLocation(
        location: StorageLocation,
        userId: String? = null,
        databaseId: String? = null,
        authorName: String? = null
    ) {
        val accountChanged = env.activeUserId != userId
        _storageLocation.value = location
        env.activeUserId = userId
        _currentUserId.value = userId
        if (!authorName.isNullOrBlank()) {
            env.currentAuthorName = authorName
        }

        cleanupFirestoreSync?.invoke()
        cleanupFirestoreSync = null
        communityVisibilityJob?.cancel()
        communityVisibilityJob = null
        if (accountChanged) {
            communitySync.resetForAccountChange()
        } else {
            communitySync.stopObserving()
        }

        if (location == StorageLocation.FIREBASE && userId != null && !databaseId.isNullOrBlank()) {
            try {
                val db = FirebaseFirestore.getInstance(databaseId)
                val repo = FirestoreCoffeeRepository(db)
                env.firestoreRepo = repo

                if (_isAutoSyncEnabled.value) {
                    startFirestoreSync(userId, repo)
                } else {
                    _syncStatus.value = if (_pendingChangesCount.value > 0) SyncStatus.PENDING_CHANGES else SyncStatus.SYNCED
                }

                // Attach public_recipes listener only while the Community dialog is open.
                communityVisibilityJob = env.scope.launch {
                    env.isCommunityRecipesOpen.collectLatest { isOpen ->
                        if (isOpen) {
                            communitySync.startObserving(userId, repo)
                        } else {
                            communitySync.stopObserving()
                        }
                    }
                }
            } catch (t: Throwable) {
                Log.e("CoffeeViewModel", "Failed to initialize Firestore sync", t)
                env.firestoreRepo = null
                _syncStatus.value = SyncStatus.OFFLINE
                env.startupWarning.value = "Cloud sync paused: ${t.localizedMessage ?: "Connection unavailable"}"
            }
        } else {
            env.firestoreRepo = null
            communitySync.resetForAccountChange()
            _syncStatus.value = SyncStatus.OFFLINE
            _syncCheckState.value = SyncCheckState.AttentionNeeded(
                summary = "Local storage mode",
                detail = "Cloud sync is off. Switch to Firebase Cloud to verify backup."
            )
        }
    }

    private suspend fun reconcileAndSyncWithFirestore(
        userId: String,
        delegate: CoffeeViewModel.FirestoreSyncDelegate,
        protectedRecipeIds: Set<String>
    ): Pair<MergeStats, Triple<List<CoffeeEntity>, List<RecipeEntity>, List<RoasterEntity>>> {
        isSyncReconciling = true
        try {
            env.repository.awaitInitialSeed()

            val (rawRemoteCoffees, rawRemoteRecipes, remoteRoasters) = delegate.fetchAllUserData(userId)
            val (remoteCoffees, remoteRecipes) = CoffeeDeleteTombstones.filterRemoteForMerge(
                env, rawRemoteCoffees, rawRemoteRecipes
            )
            val rawRemoteCustomRegions = delegate.fetchCustomRegions(userId)
            val remoteCustomRegions = CoffeeDeleteTombstones.filterRemoteCustomRegions(env, rawRemoteCustomRegions)
            if (remoteCustomRegions.isNotEmpty()) {
                env.repository.mergeCustomRegions(remoteCustomRegions)
            }
            val remoteGrinderProfiles = try {
                delegate.fetchGrinderProfiles(userId)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                emptyList()
            }
            mergeRemoteGrinderProfilesIntoDb(env, remoteGrinderProfiles)

            var stats = MergeStats(0, 0, 0, 0, 0)
            if (remoteCoffees.isNotEmpty() || remoteRecipes.isNotEmpty() || remoteRoasters.isNotEmpty()) {
                val recipesByCoffee = remoteRecipes.groupBy { it.coffeeId }
                val remoteCwr = remoteCoffees.map { c ->
                    CoffeeWithRecipes(c, recipesByCoffee[c.id] ?: emptyList())
                }
                stats = env.repository.mergeCoffeesAndRecipes(remoteCwr, remoteRoasters, protectedRecipeIds)
            }

            val postMergeCoffees = withContext(Dispatchers.IO) { env.database.coffeeDao().getAllCoffeesList() }
            val postMergeRoasters = withContext(Dispatchers.IO) { env.database.roasterDao().getRoastersList() }
            val postMergeCustomRegions = withContext(Dispatchers.IO) { env.database.customRegionDao().getAllCustomRegions() }
            val postMergeGrinderProfiles = withContext(Dispatchers.IO) { GrinderProfileSyncHelper.collectProfilesForCloudSync(env.database) }

            val postMergeCoffeeEntities = postMergeCoffees.map { it.coffee }
            val postMergeRecipeEntities = postMergeCoffees.flatMap { it.recipes }
            val postMergeCoffeeIds = postMergeCoffeeEntities.map { it.id }.toSet()
            val postMergeRecipeIds = postMergeRecipeEntities.map { it.id }.toSet()

            // Only upload documents that actually differ from the remote snapshot.
            val delta = computeSyncDelta(
                postCoffees = postMergeCoffeeEntities,
                remoteCoffees = rawRemoteCoffees,
                postRecipes = postMergeRecipeEntities,
                remoteRecipes = rawRemoteRecipes,
                postRoasters = postMergeRoasters,
                remoteRoasters = remoteRoasters,
                postRegions = postMergeCustomRegions,
                remoteRegions = rawRemoteCustomRegions,
                postGrinders = postMergeGrinderProfiles,
                remoteGrinders = remoteGrinderProfiles
            )

            val remotePublicIds = rawRemoteRecipes.filter { it.isPublic }.map { it.id }.toSet()
            val effectiveDelegate = syncDelegateOverride
                ?: env.firestoreRepo?.toSyncDelegate(remotePublicIds)
                ?: delegate

            if (delta.coffeesToUpload.isNotEmpty() || delta.recipesToUpload.isNotEmpty() ||
                delta.roastersToUpload.isNotEmpty() || delta.customRegionsToUpload.isNotEmpty()
            ) {
                val coffeeContextForRecipes = delta.recipesToUpload
                    .mapNotNull { rec -> postMergeCoffeeEntities.firstOrNull { it.id == rec.coffeeId } }
                val coffeesForUpload = (delta.coffeesToUpload + coffeeContextForRecipes).distinctBy { it.id }
                effectiveDelegate.syncAllLocalToFirebase(
                    userId = userId,
                    coffees = coffeesForUpload,
                    recipes = delta.recipesToUpload,
                    roasters = delta.roastersToUpload,
                    authorName = env.currentAuthorName,
                    customRegions = delta.customRegionsToUpload
                )
            }
            if (delta.grinderProfilesToUpload.isNotEmpty()) {
                effectiveDelegate.syncGrinderProfiles(userId, delta.grinderProfilesToUpload)
            }
            val eqState = env.equipmentState.value
            if (eqState.preferredGrinder.isNotBlank() || eqState.preferredMachine.isNotBlank()) {
                effectiveDelegate.syncEquipmentDefaults(userId, eqState.preferredGrinder, eqState.preferredMachine)
            }

            val obsoleteRemoteCoffeeIds = (rawRemoteCoffees.map { it.id }.toSet() + CoffeeDeleteTombstones.snapshotCoffees(env)) - postMergeCoffeeIds
            val obsoleteRemoteRecipeIds = (rawRemoteRecipes.map { it.id }.toSet() + CoffeeDeleteTombstones.snapshotRecipes(env)) - postMergeRecipeIds

            val deletedRemoteCoffeeIds = mutableListOf<String>()
            val deletedRemoteRecipeIds = mutableListOf<String>()
            obsoleteRemoteCoffeeIds.forEach { oldCoffeeId ->
                try {
                    effectiveDelegate.deleteCoffee(userId, oldCoffeeId)
                    deletedRemoteCoffeeIds.add(oldCoffeeId)
                } catch (ce: CancellationException) { throw ce } catch (_: Exception) {}
            }
            obsoleteRemoteRecipeIds.forEach { oldRecipeId ->
                try {
                    effectiveDelegate.deleteRecipe(userId, oldRecipeId)
                    deletedRemoteRecipeIds.add(oldRecipeId)
                } catch (ce: CancellationException) { throw ce } catch (_: Exception) {}
            }
            CoffeeDeleteTombstones.markRemoteDeleted(env, deletedRemoteCoffeeIds, deletedRemoteRecipeIds)
            CoffeeDeleteTombstones.sweepTombstonedRemoteCustomRegions(env, userId, effectiveDelegate, rawRemoteCustomRegions)

            env.cachedRemoteCoffees = postMergeCoffeeEntities
            env.cachedRemoteRecipes = postMergeRecipeEntities
            env.cachedRemoteRoasters = postMergeRoasters
            synchronized(env.dirtyRecipeIds) {
                env.dirtyRecipeIds.removeAll(postMergeRecipeIds)
            }

            return stats to Triple(postMergeCoffeeEntities, postMergeRecipeEntities, postMergeRoasters)
        } finally {
            isSyncReconciling = false
        }
    }

    private fun startFirestoreSync(userId: String, repo: FirestoreCoffeeRepository) {
        cleanupFirestoreSync?.invoke()
        cleanupFirestoreSync = null
        _syncStatus.value = SyncStatus.SYNCING

        cleanupFirestoreSync = repo.listenToUserData(
            userId = userId,
            onCoffeesUpdated = { remoteCoffees ->
                env.cachedRemoteCoffees = remoteCoffees
                dispatchRemoteMergeIfReady()
            },
            onRecipesUpdated = { remoteRecipes ->
                env.cachedRemoteRecipes = remoteRecipes
                dispatchRemoteMergeIfReady()
            },
            onRoastersUpdated = { remoteRoasters ->
                env.cachedRemoteRoasters = remoteRoasters
                dispatchRemoteMergeIfReady()
            },
            onCustomRegionsUpdated = { remoteRegions ->
                val filtered = CoffeeDeleteTombstones.filterRemoteCustomRegions(env, remoteRegions)
                env.scope.launch { env.repository.mergeCustomRegions(filtered) }
            },
            onGrinderProfilesUpdated = { remoteProfiles ->
                env.scope.launch { mergeRemoteGrinderProfilesIntoDb(env, remoteProfiles) }
            },
            onEquipmentDefaultsUpdated = { remoteGrinder, remoteMachine ->
                var changed = false
                if (env.equipmentState.value.preferredGrinder.isBlank() && remoteGrinder.isNotBlank()) {
                    EquipmentPrefs.setPreferredGrinder(env.prefs, remoteGrinder)
                    changed = true
                }
                if (env.equipmentState.value.preferredMachine.isBlank() && remoteMachine.isNotBlank()) {
                    EquipmentPrefs.setPreferredMachine(env.prefs, remoteMachine)
                    changed = true
                }
                if (changed) {
                    env.equipmentState.value = EquipmentPrefs.loadState(env.prefs, env.allCoffees.value)
                }
            }
        )

        env.scope.launch {
            try {
                val protectedIds = synchronized(env.dirtyRecipeIds) { env.dirtyRecipeIds.toSet() }
                val (_, syncedSnapshot) = reconcileAndSyncWithFirestore(
                    userId = userId,
                    delegate = syncDelegateOverride ?: repo.toSyncDelegate(),
                    protectedRecipeIds = protectedIds
                )
                env.checkDuplicatesOnce()
                _syncStatus.value = SyncStatus.SYNCED
                recordSyncSuccess()
                performSyncHealthCheck(prefetchedRemoteData = syncedSnapshot)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                _syncStatus.value = if (_pendingChangesCount.value > 0) SyncStatus.PENDING_CHANGES else SyncStatus.SYNCED
            }
        }
    }

    private fun dispatchRemoteMergeIfReady() {
        if (!_isAutoSyncEnabled.value || isSyncReconciling) return
        val rawCoffees = env.cachedRemoteCoffees ?: return
        val rawRecipes = env.cachedRemoteRecipes ?: return
        val roasters = env.cachedRemoteRoasters ?: emptyList()

        env.scope.launch {
            if (isSyncReconciling) return@launch
            val (coffees, recipes) = CoffeeDeleteTombstones.filterRemoteForMerge(env, rawCoffees, rawRecipes)
            val recipesByCoffee = recipes.groupBy { it.coffeeId }
            val cwrList = coffees.map { c -> CoffeeWithRecipes(c, recipesByCoffee[c.id] ?: emptyList()) }
            val protectedIds = synchronized(env.dirtyRecipeIds) { env.dirtyRecipeIds.toSet() }
            env.repository.mergeCoffeesAndRecipes(cwrList, roasters, protectedIds)
            _syncStatus.value = if (_pendingChangesCount.value > 0) SyncStatus.PENDING_CHANGES else SyncStatus.SYNCED
        }
    }

    fun toggleAutoSync(enabled: Boolean) {
        _isAutoSyncEnabled.value = enabled
        env.prefs.edit().putBoolean("auto_sync_enabled", enabled).apply()
        if (enabled) {
            val uid = env.activeUserId
            val repo = env.firestoreRepo
            if (_storageLocation.value == StorageLocation.FIREBASE && uid != null && repo != null) {
                startFirestoreSync(uid, repo)
            }
        } else {
            cleanupFirestoreSync?.invoke()
            cleanupFirestoreSync = null
            if (_storageLocation.value == StorageLocation.FIREBASE && _pendingChangesCount.value > 0) {
                _syncStatus.value = SyncStatus.PENDING_CHANGES
            }
        }
    }

    fun triggerFullDatabaseSync() {
        env.scope.launch {
            _syncStatus.value = SyncStatus.SYNCING
            _syncFeedbackMessage.value = "Starting full database synchronization..."
            try {
                val uid = env.activeUserId
                val delegate = syncDelegateOverride ?: env.firestoreRepo?.toSyncDelegate()
                if (_storageLocation.value == StorageLocation.FIREBASE && uid != null) {
                    if (delegate == null) {
                        _syncStatus.value = SyncStatus.PENDING_CHANGES
                        _syncFeedbackMessage.value = "Firebase connection unavailable."
                        return@launch
                    }
                    val protectedIds = synchronized(env.dirtyRecipeIds) { env.dirtyRecipeIds.toSet() }
                    val (stats, syncedSnapshot) = reconcileAndSyncWithFirestore(uid, delegate, protectedIds)
                    recordSyncSuccess()
                    _syncFeedbackMessage.value = "Sync complete! ${stats.coffeesMerged} merged, ${stats.recipesUpserted} recipes updated."
                    performSyncHealthCheck(prefetchedRemoteData = syncedSnapshot)
                } else {
                    _syncStatus.value = SyncStatus.OFFLINE
                    _syncFeedbackMessage.value = "Local storage active. Switch to Firebase to sync across devices."
                    _syncCheckState.value = SyncCheckState.AttentionNeeded(
                        summary = "Local storage mode",
                        detail = "Cloud sync is off. Switch to Firebase Cloud to back up and sync across devices."
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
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

    fun onLocalDatabaseUpdatedExternally() {
        env.scope.launch {
            val uid = env.activeUserId
            val delegate = syncDelegateOverride ?: env.firestoreRepo?.toSyncDelegate()
            if (_storageLocation.value == StorageLocation.FIREBASE && uid != null && delegate != null) {
                if (_isAutoSyncEnabled.value) triggerFullDatabaseSync() else recordPendingChange()
            }
        }
    }

    fun checkSyncHealth() {
        env.scope.launch { performSyncHealthCheck() }
    }

    fun setSyncCheckIdle() {
        _syncCheckState.value = SyncCheckState.Idle
    }

    private suspend fun performSyncHealthCheck(
        prefetchedRemoteData: Triple<List<CoffeeEntity>, List<RecipeEntity>, List<RoasterEntity>>? = null
    ) {
        _syncCheckState.value = SyncCheckState.Checking
        val (nextStatus, nextCheck) = evaluateCloudSyncHealth(
            env = env,
            storageLocation = _storageLocation.value,
            pendingChangesCount = _pendingChangesCount.value,
            delegateOverride = syncDelegateOverride,
            healthFetcherOverride = syncHealthFetcherOverride,
            prefetchedRemoteData = prefetchedRemoteData
        )
        if (nextStatus != null) _syncStatus.value = nextStatus
        _syncCheckState.value = nextCheck
    }

    private fun recordPendingChange() {
        val count = _pendingChangesCount.value + 1
        _pendingChangesCount.value = count
        env.prefs.edit().putInt("pending_changes_count", count).apply()
        _syncStatus.value = SyncStatus.PENDING_CHANGES
        _syncCheckState.value = SyncCheckState.AttentionNeeded(
            summary = "Pending local changes",
            detail = "$count change(s) saved locally and waiting for cloud sync"
        )
    }

    private fun recordSyncSuccess() {
        _syncStatus.value = SyncStatus.SYNCED
        _pendingChangesCount.value = 0
        env.prefs.edit().putInt("pending_changes_count", 0).apply()
        val now = System.currentTimeMillis()
        _lastSyncTime.value = now
        env.prefs.edit().putLong("last_sync_timestamp", now).apply()
    }

    suspend fun executeFirebaseSyncIfEnabled(syncAction: suspend (String) -> Unit) {
        val uid = env.activeUserId
        if (_storageLocation.value == StorageLocation.FIREBASE && uid != null) {
            if (_isAutoSyncEnabled.value) {
                try {
                    _syncStatus.value = SyncStatus.SYNCING
                    syncAction(uid)
                    recordSyncSuccess()
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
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

    fun cleanup() {
        cleanupFirestoreSync?.invoke()
        cleanupFirestoreSync = null
        communityVisibilityJob?.cancel()
        communityVisibilityJob = null
        communitySync.stopObserving()
    }
}
