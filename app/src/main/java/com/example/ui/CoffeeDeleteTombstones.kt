package com.example.ui

import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.CustomRegionEntity
import com.example.data.local.entity.RecipeEntity

internal object CoffeeDeleteTombstones {
    private const val KEY_DELETED_COFFEE_IDS = "pending_deleted_coffee_ids"
    private const val KEY_DELETED_RECIPE_IDS = "pending_deleted_recipe_ids"
    private const val KEY_DELETED_CUSTOM_REGION_IDS = "pending_deleted_custom_region_ids"

    fun recordDeletedCoffee(env: CoffeeVmEnv, coffeeId: String, recipeIds: Collection<String>) {
        val remoteChildIds = env.cachedRemoteRecipes
            ?.filter { it.coffeeId == coffeeId }
            ?.map { it.id }
            .orEmpty()
        val allRecipeIds = (recipeIds + remoteChildIds).filter { it.isNotBlank() }.toSet()

        synchronized(env.dirtyRecipeIds) {
            if (coffeeId.isNotBlank()) env.pendingDeletedCoffeeIds.add(coffeeId)
            env.pendingDeletedRecipeIds.addAll(allRecipeIds)
            persistLocked(env)
        }

        env.cachedRemoteCoffees = env.cachedRemoteCoffees?.filterNot { it.id == coffeeId }
        env.cachedRemoteRecipes = env.cachedRemoteRecipes?.filterNot {
            it.coffeeId == coffeeId || it.id in allRecipeIds
        }
    }

    fun recordDeletedRecipe(env: CoffeeVmEnv, recipeId: String) {
        if (recipeId.isBlank()) return
        synchronized(env.dirtyRecipeIds) {
            env.pendingDeletedRecipeIds.add(recipeId)
            persistLocked(env)
        }
        env.cachedRemoteRecipes = env.cachedRemoteRecipes?.filterNot { it.id == recipeId }
    }

    fun recordDeletedIds(env: CoffeeVmEnv, coffeeIds: Collection<String>, recipeIds: Collection<String>) {
        val cleanCoffees = coffeeIds.filter { it.isNotBlank() }.toSet()
        val cleanRecipes = recipeIds.filter { it.isNotBlank() }.toSet()
        if (cleanCoffees.isEmpty() && cleanRecipes.isEmpty()) return
        synchronized(env.dirtyRecipeIds) {
            env.pendingDeletedCoffeeIds.addAll(cleanCoffees)
            env.pendingDeletedRecipeIds.addAll(cleanRecipes)
            persistLocked(env)
        }
        if (cleanCoffees.isNotEmpty()) {
            env.cachedRemoteCoffees = env.cachedRemoteCoffees?.filterNot { it.id in cleanCoffees }
        }
        if (cleanCoffees.isNotEmpty() || cleanRecipes.isNotEmpty()) {
            env.cachedRemoteRecipes = env.cachedRemoteRecipes?.filterNot {
                it.coffeeId in cleanCoffees || it.id in cleanRecipes
            }
        }
    }

    fun markRemoteDeleted(env: CoffeeVmEnv, coffeeIds: Collection<String>, recipeIds: Collection<String>) {
        if (coffeeIds.isEmpty() && recipeIds.isEmpty()) return
        synchronized(env.dirtyRecipeIds) {
            val changedCoffees = env.pendingDeletedCoffeeIds.removeAll(coffeeIds.toSet())
            val changedRecipes = env.pendingDeletedRecipeIds.removeAll(recipeIds.toSet())
            if (changedCoffees || changedRecipes) {
                persistLocked(env)
            }
        }
    }

    fun clearAll(env: CoffeeVmEnv) {
        synchronized(env.dirtyRecipeIds) {
            env.pendingDeletedCoffeeIds.clear()
            env.pendingDeletedRecipeIds.clear()
            env.pendingDeletedCustomRegionIds.clear()
            persistLocked(env)
        }
    }

    fun recordDeletedCustomRegion(env: CoffeeVmEnv, regionId: String) {
        if (regionId.isBlank()) return
        synchronized(env.dirtyRecipeIds) {
            env.pendingDeletedCustomRegionIds.add(regionId)
            persistLocked(env)
        }
    }

    fun clearCustomRegionTombstone(env: CoffeeVmEnv, regionId: String) {
        if (regionId.isBlank()) return
        synchronized(env.dirtyRecipeIds) {
            if (env.pendingDeletedCustomRegionIds.remove(regionId)) {
                persistLocked(env)
            }
        }
    }

    fun filterRemoteCustomRegions(
        env: CoffeeVmEnv,
        regions: List<CustomRegionEntity>
    ): List<CustomRegionEntity> {
        val deleted = synchronized(env.dirtyRecipeIds) { env.pendingDeletedCustomRegionIds.toSet() }
        if (deleted.isEmpty()) return regions
        return regions.filterNot { it.id in deleted }
    }

    suspend fun sweepTombstonedRemoteCustomRegions(
        env: CoffeeVmEnv,
        userId: String,
        delegate: CoffeeViewModel.FirestoreSyncDelegate,
        remoteRegions: List<CustomRegionEntity>
    ) {
        val tombstones = synchronized(env.dirtyRecipeIds) { env.pendingDeletedCustomRegionIds.toSet() }
        if (tombstones.isEmpty()) return
        val remoteIds = remoteRegions.map { it.id }.toSet()
        val deleted = mutableListOf<String>()
        tombstones.forEach { regionId ->
            if (regionId in remoteIds) {
                try {
                    delegate.deleteCustomRegion(userId, regionId)
                    deleted.add(regionId)
                } catch (_: Exception) {
                }
            } else {
                deleted.add(regionId)
            }
        }
        if (deleted.isNotEmpty()) {
            synchronized(env.dirtyRecipeIds) {
                if (env.pendingDeletedCustomRegionIds.removeAll(deleted.toSet())) {
                    persistLocked(env)
                }
            }
        }
    }

    suspend fun deleteRemoteCustomRegion(
        env: CoffeeVmEnv,
        userId: String,
        regionId: String
    ) {
        if (regionId.isBlank()) return
        val delegate = env.syncDelegateOverride
        if (delegate != null) {
            delegate.deleteCustomRegion(userId, regionId)
        } else {
            env.firestoreRepo?.deleteCustomRegion(userId, regionId)
        }
        clearCustomRegionTombstone(env, regionId)
    }

    fun snapshotCoffees(env: CoffeeVmEnv): Set<String> =
        synchronized(env.dirtyRecipeIds) { env.pendingDeletedCoffeeIds.toSet() }

    fun snapshotRecipes(env: CoffeeVmEnv): Set<String> =
        synchronized(env.dirtyRecipeIds) { env.pendingDeletedRecipeIds.toSet() }

    fun filterRemoteForMerge(
        env: CoffeeVmEnv,
        coffees: List<CoffeeEntity>,
        recipes: List<RecipeEntity>
    ): Pair<List<CoffeeEntity>, List<RecipeEntity>> {
        val (deletedCoffees, deletedRecipes) = synchronized(env.dirtyRecipeIds) {
            env.pendingDeletedCoffeeIds.toSet() to env.pendingDeletedRecipeIds.toSet()
        }
        if (deletedCoffees.isEmpty() && deletedRecipes.isEmpty()) {
            return coffees to recipes
        }
        val filteredCoffees = coffees.filterNot { it.id in deletedCoffees }
        val filteredRecipes = recipes.filterNot {
            it.id in deletedRecipes || it.coffeeId in deletedCoffees
        }
        return filteredCoffees to filteredRecipes
    }

    suspend fun deleteRemoteCoffeeAndRecipes(
        env: CoffeeVmEnv,
        userId: String,
        coffeeId: String,
        recipeIds: List<String>
    ) {
        val delegate = env.syncDelegateOverride
        if (delegate != null) {
            delegate.deleteCoffee(userId, coffeeId)
            recipeIds.forEach { recipeId -> delegate.deleteRecipe(userId, recipeId) }
        } else {
            env.firestoreRepo?.deleteCoffee(userId, coffeeId)
            recipeIds.forEach { recipeId -> env.firestoreRepo?.deleteRecipe(userId, recipeId) }
        }
        markRemoteDeleted(env, listOf(coffeeId), recipeIds)
    }

    suspend fun deleteRemoteRecipe(
        env: CoffeeVmEnv,
        userId: String,
        recipeId: String
    ) {
        val delegate = env.syncDelegateOverride
        if (delegate != null) {
            delegate.deleteRecipe(userId, recipeId)
        } else {
            env.firestoreRepo?.deleteRecipe(userId, recipeId)
        }
        markRemoteDeleted(env, emptyList(), listOf(recipeId))
    }

    private fun persistLocked(env: CoffeeVmEnv) {
        env.prefs.edit()
            .putStringSet(KEY_DELETED_COFFEE_IDS, HashSet(env.pendingDeletedCoffeeIds))
            .putStringSet(KEY_DELETED_RECIPE_IDS, HashSet(env.pendingDeletedRecipeIds))
            .putStringSet(KEY_DELETED_CUSTOM_REGION_IDS, HashSet(env.pendingDeletedCustomRegionIds))
            .apply()
    }
}
