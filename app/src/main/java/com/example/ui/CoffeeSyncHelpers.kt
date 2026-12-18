package com.example.ui

import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.CustomRegionEntity
import com.example.data.local.entity.GrinderLearningEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.repository.FirestoreCoffeeRepository
import com.example.ui.auth.StorageLocation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class SyncDelta(
    val coffeesToUpload: List<CoffeeEntity>,
    val recipesToUpload: List<RecipeEntity>,
    val roastersToUpload: List<RoasterEntity>,
    val customRegionsToUpload: List<CustomRegionEntity>,
    val grinderProfilesToUpload: List<GrinderLearningEntity>
) {
    val isEmpty: Boolean
        get() = coffeesToUpload.isEmpty() &&
            recipesToUpload.isEmpty() &&
            roastersToUpload.isEmpty() &&
            customRegionsToUpload.isEmpty() &&
            grinderProfilesToUpload.isEmpty()
}

internal fun computeSyncDelta(
    postCoffees: List<CoffeeEntity>,
    remoteCoffees: List<CoffeeEntity>,
    postRecipes: List<RecipeEntity>,
    remoteRecipes: List<RecipeEntity>,
    postRoasters: List<RoasterEntity>,
    remoteRoasters: List<RoasterEntity>,
    postRegions: List<CustomRegionEntity>,
    remoteRegions: List<CustomRegionEntity>,
    postGrinders: List<GrinderLearningEntity>,
    remoteGrinders: List<GrinderLearningEntity>
): SyncDelta {
    val remoteCoffeesById = remoteCoffees.associateBy { it.id }
    val remoteRecipesById = remoteRecipes.associateBy { it.id }
    val remoteRoastersByName = remoteRoasters.associateBy { it.name }
    val remoteRegionsById = remoteRegions.associateBy { it.id }
    val remoteGrindersByKey = remoteGrinders.associateBy { it.grinderKey }

    return SyncDelta(
        coffeesToUpload = postCoffees.filter { remoteCoffeesById[it.id] != it },
        recipesToUpload = postRecipes.filter { remoteRecipesById[it.id] != it },
        roastersToUpload = postRoasters.filter { remoteRoastersByName[it.name] != it },
        customRegionsToUpload = postRegions.filter { remoteRegionsById[it.id] != it },
        grinderProfilesToUpload = postGrinders.filter { remoteGrindersByKey[it.grinderKey] != it }
    )
}

internal fun FirestoreCoffeeRepository.toSyncDelegate(
    previouslyPublicRecipeIds: Set<String> = emptySet()
): CoffeeViewModel.FirestoreSyncDelegate =
    object : CoffeeViewModel.FirestoreSyncDelegate {
        override suspend fun fetchAllUserData(userId: String) =
            this@toSyncDelegate.fetchAllUserData(userId)

        override suspend fun fetchCustomRegions(userId: String) =
            this@toSyncDelegate.fetchCustomRegions(userId)

        override suspend fun syncAllLocalToFirebase(
            userId: String,
            coffees: List<CoffeeEntity>,
            recipes: List<RecipeEntity>,
            roasters: List<RoasterEntity>,
            authorName: String,
            customRegions: List<CustomRegionEntity>
        ) = this@toSyncDelegate.syncAllLocalToFirebase(
            userId = userId,
            coffees = coffees,
            recipes = recipes,
            roasters = roasters,
            authorName = authorName,
            customRegions = customRegions,
            previouslyPublicRecipeIds = previouslyPublicRecipeIds
        )

        override suspend fun deleteCoffee(userId: String, coffeeId: String) =
            this@toSyncDelegate.deleteCoffee(userId, coffeeId)

        override suspend fun deleteRecipe(userId: String, recipeId: String) =
            this@toSyncDelegate.deleteRecipe(userId, recipeId, wasPublic = recipeId in previouslyPublicRecipeIds)

        override suspend fun deleteCustomRegion(userId: String, regionId: String) =
            this@toSyncDelegate.deleteCustomRegion(userId, regionId)

        override suspend fun fetchGrinderProfiles(userId: String) =
            this@toSyncDelegate.fetchGrinderProfiles(userId)

        override suspend fun syncGrinderProfiles(userId: String, profiles: List<GrinderLearningEntity>) {
            this@toSyncDelegate.syncGrinderProfilesBatch(userId, profiles)
        }

        override suspend fun syncEquipmentDefaults(userId: String, preferredGrinder: String, preferredMachine: String) {
            this@toSyncDelegate.saveEquipmentDefaults(userId, preferredGrinder, preferredMachine)
        }

        override suspend fun saveRecipe(
            userId: String,
            recipe: RecipeEntity,
            coffee: CoffeeEntity?,
            authorName: String
        ) {
            this@toSyncDelegate.saveRecipe(
                userId = userId,
                recipe = recipe,
                coffee = coffee,
                authorName = authorName,
                deletePublicIfUnpublished = recipe.id in previouslyPublicRecipeIds
            )
        }
    }

internal suspend fun mergeRemoteGrinderProfilesIntoDb(
    env: CoffeeVmEnv,
    remoteProfiles: List<GrinderLearningEntity>
) = GrinderProfileSyncHelper.mergeRemoteGrinderProfiles(env, remoteProfiles)

internal suspend fun evaluateCloudSyncHealth(
    env: CoffeeVmEnv,
    storageLocation: StorageLocation,
    pendingChangesCount: Int,
    delegateOverride: CoffeeViewModel.FirestoreSyncDelegate?,
    healthFetcherOverride: (suspend (String) -> Triple<List<CoffeeEntity>, List<RecipeEntity>, List<RoasterEntity>>)?,
    prefetchedRemoteData: Triple<List<CoffeeEntity>, List<RecipeEntity>, List<RoasterEntity>>? = null
): Pair<SyncStatus?, SyncCheckState> {
    val uid = env.activeUserId
    val repo = env.firestoreRepo
    if (storageLocation != StorageLocation.FIREBASE || uid == null ||
        (repo == null && healthFetcherOverride == null && delegateOverride == null)
    ) {
        return SyncStatus.OFFLINE to SyncCheckState.AttentionNeeded(
            summary = "Local storage mode",
            detail = "Cloud sync is off. Switch to Firebase Cloud to back up and sync across devices."
        )
    }

    return try {
        env.repository.awaitInitialSeed()
        val localCoffeesList = withContext(Dispatchers.IO) { env.database.coffeeDao().getAllCoffeesList() }
        val localCoffeeIds = localCoffeesList.map { it.coffee.id }.toSet()
        val localRecipeIds = localCoffeesList.flatMap { it.recipes }.map { it.id }.toSet()
        val (remoteCoffees, remoteRecipes, _) = prefetchedRemoteData
            ?: healthFetcherOverride?.invoke(uid)
            ?: delegateOverride?.fetchAllUserData(uid)
            ?: repo!!.fetchAllUserData(uid)
        val remoteCoffeeIds = remoteCoffees.map { it.id }.toSet()
        val remoteRecipeIds = remoteRecipes.map { it.id }.toSet()

        val missingInCloudCoffees = (localCoffeeIds - remoteCoffeeIds).size
        val missingLocallyCoffees = (remoteCoffeeIds - localCoffeeIds).size
        val missingInCloudRecipes = (localRecipeIds - remoteRecipeIds).size
        val missingLocallyRecipes = (remoteRecipeIds - localRecipeIds).size

        if (pendingChangesCount == 0 && missingInCloudCoffees == 0 && missingLocallyCoffees == 0 &&
            missingInCloudRecipes == 0 && missingLocallyRecipes == 0
        ) {
            SyncStatus.SYNCED to SyncCheckState.Healthy(
                localCoffees = localCoffeeIds.size,
                remoteCoffees = remoteCoffeeIds.size,
                localRecipes = localRecipeIds.size,
                remoteRecipes = remoteRecipeIds.size,
                checkedAt = System.currentTimeMillis()
            )
        } else {
            val details = buildList {
                if (pendingChangesCount > 0) add("$pendingChangesCount pending local edit(s)")
                if (missingInCloudCoffees > 0 || missingInCloudRecipes > 0) {
                    add("$missingInCloudCoffees coffee(s), $missingInCloudRecipes recipe(s) waiting upload")
                }
                if (missingLocallyCoffees > 0 || missingLocallyRecipes > 0) {
                    add("$missingLocallyCoffees coffee(s), $missingLocallyRecipes recipe(s) waiting download")
                }
            }
            SyncStatus.PENDING_CHANGES to SyncCheckState.AttentionNeeded(
                summary = "Sync out of date",
                detail = details.joinToString(" · ")
            )
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        null to SyncCheckState.AttentionNeeded(
            summary = "Sync check failed",
            detail = e.localizedMessage ?: "Unable to reach Firebase"
        )
    }
}
