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

internal fun FirestoreCoffeeRepository.toSyncDelegate(): CoffeeViewModel.FirestoreSyncDelegate =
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
            userId, coffees, recipes, roasters, authorName, customRegions
        )

        override suspend fun deleteCoffee(userId: String, coffeeId: String) =
            this@toSyncDelegate.deleteCoffee(userId, coffeeId)

        override suspend fun deleteRecipe(userId: String, recipeId: String) =
            this@toSyncDelegate.deleteRecipe(userId, recipeId)

        override suspend fun deleteCustomRegion(userId: String, regionId: String) =
            this@toSyncDelegate.deleteCustomRegion(userId, regionId)

        override suspend fun fetchGrinderProfiles(userId: String) =
            this@toSyncDelegate.fetchGrinderProfiles(userId)

        override suspend fun syncGrinderProfiles(userId: String, profiles: List<GrinderLearningEntity>) {
            profiles.forEach { this@toSyncDelegate.saveGrinderProfile(userId, it) }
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
            this@toSyncDelegate.saveRecipe(userId, recipe, coffee, authorName)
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
    healthFetcherOverride: (suspend (String) -> Triple<List<CoffeeEntity>, List<RecipeEntity>, List<RoasterEntity>>)?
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
        val (remoteCoffees, remoteRecipes, _) = healthFetcherOverride?.invoke(uid)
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
