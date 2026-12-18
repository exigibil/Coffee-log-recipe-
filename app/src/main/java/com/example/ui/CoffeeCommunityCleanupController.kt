package com.example.ui

import com.example.data.local.entity.RecipeEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.model.PublicRecipe
import com.example.data.repository.AutoNoteCleanupCandidate
import com.example.data.repository.BrewShotHistoryRepository
import com.example.data.repository.DuplicateCoffeeGroup
import com.example.data.repository.DuplicateRecipeGroup
import com.example.data.repository.EspressoShotHistoryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

internal class CoffeeCommunityCleanupController(
    private val env: CoffeeVmEnv,
    private val shotHistoryRepository: EspressoShotHistoryRepository,
    private val brewHistoryRepository: BrewShotHistoryRepository? = null,
    private val onResetSyncCheckIdle: () -> Unit
) {
    private val _duplicateRecipeGroupsToConfirm = MutableStateFlow<List<DuplicateRecipeGroup>>(emptyList())
    val duplicateRecipeGroupsToConfirm: StateFlow<List<DuplicateRecipeGroup>> = _duplicateRecipeGroupsToConfirm.asStateFlow()

    private val _duplicateCoffeeGroupsToConfirm = MutableStateFlow<List<DuplicateCoffeeGroup>>(emptyList())
    val duplicateCoffeeGroupsToConfirm: StateFlow<List<DuplicateCoffeeGroup>> = _duplicateCoffeeGroupsToConfirm.asStateFlow()

    private val _mergeDuplicatesStatus = MutableStateFlow<String?>(null)
    val mergeDuplicatesStatus: StateFlow<String?> = _mergeDuplicatesStatus.asStateFlow()

    private val _autoNoteCleanupToConfirm = MutableStateFlow<List<AutoNoteCleanupCandidate>>(emptyList())
    val autoNoteCleanupToConfirm: StateFlow<List<AutoNoteCleanupCandidate>> = _autoNoteCleanupToConfirm.asStateFlow()

    fun openCopyModal(coffee: CoffeeWithRecipes, recipe: RecipeEntity? = null) {
        env.copyModalText.value = env.repository.buildShareText(coffee, recipe)
    }

    fun toggleRecipePublicStatus(
        coffeeId: String,
        recipeId: String,
        isPublic: Boolean,
        authorName: String = "Coffee Barista"
    ) {
        env.scope.launch {
            env.saveState.value = "saving…"
            synchronized(env.dirtyRecipeIds) { env.dirtyRecipeIds.add(recipeId) }
            try {
                if (isPublic) {
                    val existing = env.database.coffeeDao().getRecipeById(recipeId)
                    if (existing != null) {
                        val missing = com.example.data.model.PublicRecipeValidator.missingPublishFields(existing)
                        if (missing.isNotEmpty()) {
                            env.stopwatchFeedback.tryEmit(
                                StopwatchSaveFeedback.InfoMessage(
                                    com.example.data.model.PublicRecipeValidator.formatMissingFieldsMessage(missing)
                                )
                            )
                            env.saveState.value = "saved"
                            return@launch
                        }
                    }
                }
                env.repository.setRecipePublicStatus(coffeeId, recipeId, isPublic)
                val targetRecipe = env.database.coffeeDao().getRecipeById(recipeId)
                val coffee = env.database.coffeeDao().getCoffeeById(coffeeId)?.coffee
                if (targetRecipe != null) {
                    env.cachedRemoteRecipes = env.cachedRemoteRecipes?.map { r ->
                        if (r.id == recipeId) targetRecipe else r
                    }
                    env.executeFirebaseSync { uid ->
                        if (coffee != null) {
                            env.firestoreRepo?.saveRecipe(uid, targetRecipe.copy(isPublic = isPublic), coffee, authorName)
                        }
                    }
                }
                env.saveState.value = "saved"
            } finally {
                synchronized(env.dirtyRecipeIds) { env.dirtyRecipeIds.remove(recipeId) }
            }
        }
    }

    fun importCommunityRecipe(publicRecipe: PublicRecipe) {
        env.scope.launch {
            env.saveState.value = "saving…"
            val newCoffeeId = env.repository.importPublicRecipe(publicRecipe)
            env.executeFirebaseSync { uid ->
                env.database.coffeeDao().getCoffeeById(newCoffeeId)?.let { cwr ->
                    env.firestoreRepo?.saveCoffee(uid, cwr.coffee)
                    cwr.recipes.forEach { r ->
                        env.firestoreRepo?.saveRecipe(uid, r, cwr.coffee, deletePublicIfUnpublished = false)
                    }
                }
            }
            env.saveState.value = "saved"
            env.isCommunityRecipesOpen.value = false
        }
    }

    fun toggleStarPublicRecipe(recipe: PublicRecipe) {
        val uid = env.activeUserId ?: return
        val repo = env.firestoreRepo ?: return

        val prevStarred = env.starredPublicRecipeIds.value
        val prevRecipes = env.publicRecipes.value
        val wasStarred = recipe.id in prevStarred

        env.starredPublicRecipeIds.value = if (wasStarred) prevStarred - recipe.id else prevStarred + recipe.id
        env.publicRecipes.value = prevRecipes.map { item ->
            if (item.id == recipe.id) {
                val nextCount = if (wasStarred) (item.starCount - 1).coerceAtLeast(0) else item.starCount + 1
                item.copy(starCount = nextCount)
            } else {
                item
            }
        }

        env.scope.launch {
            try {
                val nowStarred = repo.toggleStarPublicRecipe(recipe.id, uid)
                val currentSet = env.starredPublicRecipeIds.value
                env.starredPublicRecipeIds.value = if (nowStarred) currentSet + recipe.id else currentSet - recipe.id
            } catch (_: Exception) {
                env.starredPublicRecipeIds.value = prevStarred
                env.publicRecipes.value = prevRecipes
            }
        }
    }

    fun deletePublicCommunityRecipe(recipe: PublicRecipe) {
        val uid = env.activeUserId ?: return
        if (recipe.authorId != uid) return
        val repo = env.firestoreRepo ?: return

        val prevRecipes = env.publicRecipes.value
        env.publicRecipes.value = prevRecipes.filterNot { it.id == recipe.id }

        env.scope.launch {
            env.saveState.value = "saving…"
            val deleted = repo.deletePublicRecipe(recipe.id)
            if (deleted) {
                val localRecipe = env.database.coffeeDao().getRecipeById(recipe.id)
                if (localRecipe != null) {
                    env.repository.setRecipePublicStatus(localRecipe.coffeeId, localRecipe.id, false)
                    val coffee = env.database.coffeeDao().getCoffeeById(localRecipe.coffeeId)?.coffee
                    if (coffee != null) {
                        repo.saveRecipe(uid, localRecipe.copy(isPublic = false), coffee, env.currentAuthorName)
                    }
                }
                env.saveState.value = "saved"
            } else {
                env.publicRecipes.value = prevRecipes
                env.saveState.value = "error"
            }
        }
    }

    fun resetToSeedData() {
        env.scope.launch {
            env.saveState.value = "saving…"
            env.prefs.edit().putBoolean(KEY_FRESH_EMPTY_DATABASE, false).commit()
            CoffeeDeleteTombstones.clearAll(env)
            env.repository.resetToSeedData()
            env.selectedRoasterFilter.value = "All"
            env.searchQuery.value = ""
            env.executeFirebaseSync { uid ->
                val currentCoffees = env.allCoffees.first()
                val currentRoasters = env.allRoasters.first()
                env.firestoreRepo?.syncAllLocalToFirebase(
                    userId = uid,
                    coffees = currentCoffees.map { it.coffee },
                    recipes = currentCoffees.flatMap { it.recipes },
                    roasters = currentRoasters
                )
            }
            env.saveState.value = "saved"
        }
    }

    fun clearLocalDatabase() {
        env.scope.launch {
            env.saveState.value = "saving…"
            env.prefs.edit().putBoolean(KEY_FRESH_EMPTY_DATABASE, true).commit()
            CoffeeDeleteTombstones.clearAll(env)
            env.repository.clearLocalDatabase()
            env.database.coffeeBeanDao().deleteAllCoffeeBeans()
            shotHistoryRepository.clearHistory()
            brewHistoryRepository?.clearHistory()
            env.selectedRoasterFilter.value = "All"
            env.searchQuery.value = ""
            onResetSyncCheckIdle()
            _mergeDuplicatesStatus.value = null
            env.saveState.value = "saved"
            env.stopwatchFeedback.tryEmit(
                StopwatchSaveFeedback.InfoMessage("Local database cleared. Ready to start fresh!")
            )
        }
    }

    suspend fun checkForDuplicateRecipesOnce() {
        if (env.prefs.getBoolean("duplicate_recipe_cleanup_prompted_v1", false)) return
        val groups = env.repository.findDuplicateRecipeGroups()
        if (groups.isNotEmpty()) {
            _duplicateRecipeGroupsToConfirm.value = groups
        }
    }

    fun confirmDeleteDuplicateRecipes() {
        val groups = _duplicateRecipeGroupsToConfirm.value
        env.prefs.edit().putBoolean("duplicate_recipe_cleanup_prompted_v1", true).apply()
        _duplicateRecipeGroupsToConfirm.value = emptyList()
        if (groups.isEmpty()) return

        val idsToDelete = groups.flatMap { g -> g.duplicates.map { it.id } }
        env.scope.launch {
            env.repository.deleteDuplicateRecipesByIds(idsToDelete)
            env.executeFirebaseSync { uid ->
                idsToDelete.forEach { recId ->
                    env.firestoreRepo?.deleteRecipe(uid, recId)
                }
            }
        }
    }

    fun dismissDuplicateCleanup() {
        env.prefs.edit().putBoolean("duplicate_recipe_cleanup_prompted_v1", true).apply()
        _duplicateRecipeGroupsToConfirm.value = emptyList()
    }

    fun clearMergeDuplicatesStatus() {
        _mergeDuplicatesStatus.value = null
    }

    fun scanForDuplicateCoffeesPreview(
        onResult: ((groupsCount: Int, extraCopiesCount: Int) -> Unit)? = null,
        onEmpty: () -> Unit = {}
    ) {
        env.scope.launch {
            val groups = env.repository.findDuplicateCoffeeGroups()
            val extraCopies = groups.sumOf { it.extras.size }
            if (groups.isEmpty()) {
                _duplicateCoffeeGroupsToConfirm.value = emptyList()
                _mergeDuplicatesStatus.value = "No duplicate coffees found to merge."
                onEmpty()
            } else {
                _duplicateCoffeeGroupsToConfirm.value = groups
                _mergeDuplicatesStatus.value =
                    "Found ${groups.size} duplicate group(s) ($extraCopies extra copy/ies). Review below to merge."
            }
            onResult?.invoke(groups.size, extraCopies)
        }
    }

    fun confirmMergeDuplicateCoffees() {
        val groups = _duplicateCoffeeGroupsToConfirm.value
        _duplicateCoffeeGroupsToConfirm.value = emptyList()
        if (groups.isEmpty()) return

        env.scope.launch {
            val results = env.repository.mergeDuplicateCoffeeGroups(groups)
            val removedCoffeeIds = results.flatMap { it.deletedCoffeeIds }
            val removedRecipeIds = results.flatMap { it.deletedRecipeIds }
            CoffeeDeleteTombstones.recordDeletedIds(env, removedCoffeeIds, removedRecipeIds)
            env.executeFirebaseSync { uid ->
                results.forEach { res ->
                    res.updatedKeeper?.let { keeper ->
                        env.firestoreRepo?.saveCoffee(uid, keeper)
                        val latest = env.database.coffeeDao().getCoffeeById(keeper.id)
                        latest?.recipes?.forEach { r ->
                            env.firestoreRepo?.saveRecipe(uid, r, keeper, env.currentAuthorName)
                        }
                    }
                    res.deletedCoffeeIds.forEach { cid -> env.firestoreRepo?.deleteCoffee(uid, cid) }
                    res.deletedRecipeIds.forEach { rid -> env.firestoreRepo?.deleteRecipe(uid, rid) }
                }
                CoffeeDeleteTombstones.markRemoteDeleted(env, removedCoffeeIds, removedRecipeIds)
            }
            val mergedCopies = results.sumOf { it.deletedCoffeeIds.size }
            val msg = "Merged $mergedCopies duplicate coffee record(s)."
            _mergeDuplicatesStatus.value = msg
            env.stopwatchFeedback.tryEmit(StopwatchSaveFeedback.InfoMessage(msg))
        }
    }

    fun dismissDuplicateCoffeeCleanup() {
        val hadPending = _duplicateCoffeeGroupsToConfirm.value.isNotEmpty()
        _duplicateCoffeeGroupsToConfirm.value = emptyList()
        if (hadPending) {
            _mergeDuplicatesStatus.value = "Merge canceled. No coffees were changed."
        }
    }

    fun scanForAutoGeneratedShotNotesPreview(onEmpty: () -> Unit = {}) {
        env.scope.launch {
            val candidates = env.repository.findRecipesWithAutoGeneratedShotNotes()
            if (candidates.isEmpty()) {
                _autoNoteCleanupToConfirm.value = emptyList()
                onEmpty()
            } else {
                _autoNoteCleanupToConfirm.value = candidates
            }
        }
    }

    fun confirmCleanAutoGeneratedShotNotes() {
        val candidates = _autoNoteCleanupToConfirm.value
        _autoNoteCleanupToConfirm.value = emptyList()
        if (candidates.isEmpty()) return

        env.scope.launch {
            val updatedCount = env.repository.cleanAutoGeneratedShotNotes(candidates)
            env.executeFirebaseSync { uid ->
                candidates.forEach { item ->
                    val cwr = env.database.coffeeDao().getCoffeeById(item.coffeeId)
                    val rec = cwr?.recipes?.find { it.id == item.recipeId }
                    if (rec != null && cwr != null) {
                        env.firestoreRepo?.saveRecipe(uid, rec, cwr.coffee, env.currentAuthorName)
                    }
                }
            }
            env.stopwatchFeedback.tryEmit(
                StopwatchSaveFeedback.InfoMessage("Removed auto-generated shot text from $updatedCount recipe(s)")
            )
        }
    }

    fun dismissAutoNotesCleanup() {
        _autoNoteCleanupToConfirm.value = emptyList()
    }
}
