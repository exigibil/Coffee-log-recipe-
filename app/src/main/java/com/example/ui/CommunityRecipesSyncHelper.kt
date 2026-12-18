package com.example.ui

import com.example.data.model.PublicRecipe
import com.example.data.repository.FirestoreCoffeeRepository
import com.example.data.repository.FirestoreErrorHandler
import com.example.data.repository.FirestoreOperationType
import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal fun mergePublicRecipePages(
    existing: List<PublicRecipe>,
    incoming: List<PublicRecipe>
): List<PublicRecipe> {
    if (existing.isEmpty()) return incoming.distinctBy { it.id }
    val incomingIds = incoming.map { it.id }.toSet()
    // Keep newest incoming page order first, followed by previously loaded older pages not duplicated in incoming.
    return incoming.distinctBy { it.id } + existing.filterNot { it.id in incomingIds }
}

/**
 * Manages on-demand observation and cursor-based pagination for Community `public_recipes`.
 * Opens the Firestore listener only while the Community dialog is open to avoid background reads.
 */
internal class CommunityRecipesSyncHelper(
    private val env: CoffeeVmEnv
) {
    private val _hasMore = MutableStateFlow(false)
    val hasMore: StateFlow<Boolean> = _hasMore.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    private var observeJob: Job? = null
    private var loadMoreJob: Job? = null
    private var lastCursor: DocumentSnapshot? = null
    private var loadedExtraPages: List<PublicRecipe> = emptyList()
    private var activeUserId: String? = null
    private val checkedStarredRecipeIds = mutableSetOf<String>()

    fun resetForAccountChange() {
        stopObserving()
        lastCursor = null
        loadedExtraPages = emptyList()
        activeUserId = null
        checkedStarredRecipeIds.clear()
        _hasMore.value = false
        _isLoadingMore.value = false
        env.starredPublicRecipeIds.value = emptySet()
    }

    fun startObserving(userId: String?, repo: FirestoreCoffeeRepository?) {
        if (userId.isNullOrBlank() || repo == null) {
            stopObserving()
            return
        }
        if (activeUserId != userId) {
            resetForAccountChange()
            activeUserId = userId
        }
        if (observeJob?.isActive == true) return

        observeJob = env.scope.launch {
            try {
                repo.observePublicRecipes(FirestoreCoffeeRepository.PUBLIC_RECIPES_PAGE_SIZE)
                    .collect { page ->
                        val merged = mergePublicRecipePages(loadedExtraPages, page.recipes)
                        env.publicRecipes.value = merged
                        if (loadedExtraPages.isEmpty()) {
                            lastCursor = page.lastVisible
                            _hasMore.value = page.hasMore
                        }
                        refreshMissingStarredIds(userId, repo, page.recipes.map { it.id })
                    }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                FirestoreErrorHandler.handle(t, FirestoreOperationType.LIST, "public_recipes", userId)
            }
        }
    }

    fun loadMore(userId: String?, repo: FirestoreCoffeeRepository?) {
        if (userId.isNullOrBlank() || repo == null) return
        val cursor = lastCursor ?: return
        if (!_hasMore.value || _isLoadingMore.value) return

        loadMoreJob?.cancel()
        loadMoreJob = env.scope.launch {
            _isLoadingMore.value = true
            try {
                val nextPage = repo.fetchPublicRecipesPage(
                    pageSize = FirestoreCoffeeRepository.PUBLIC_RECIPES_PAGE_SIZE,
                    startAfterDoc = cursor
                )
                loadedExtraPages = (loadedExtraPages + nextPage.recipes).distinctBy { it.id }
                env.publicRecipes.value = mergePublicRecipePages(env.publicRecipes.value, emptyList())
                    .let { current ->
                        val existingIds = current.map { it.id }.toSet()
                        current + nextPage.recipes.filterNot { it.id in existingIds }
                    }
                lastCursor = nextPage.lastVisible ?: lastCursor
                _hasMore.value = nextPage.hasMore
                refreshMissingStarredIds(userId, repo, nextPage.recipes.map { it.id })
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                FirestoreErrorHandler.handle(t, FirestoreOperationType.LIST, "public_recipes", userId)
            } finally {
                _isLoadingMore.value = false
            }
        }
    }

    private suspend fun refreshMissingStarredIds(
        userId: String,
        repo: FirestoreCoffeeRepository,
        candidateIds: List<String>
    ) {
        val unchecked = candidateIds.distinct().filter { it !in checkedStarredRecipeIds }
        if (unchecked.isEmpty()) return
        val newlyStarred = repo.fetchUserStarredRecipeIds(
            userId = userId,
            recipeIds = unchecked,
            alreadyCheckedIds = checkedStarredRecipeIds
        )
        checkedStarredRecipeIds.addAll(unchecked)
        if (newlyStarred.isNotEmpty()) {
            env.starredPublicRecipeIds.value = env.starredPublicRecipeIds.value + newlyStarred
        }
    }

    fun stopObserving() {
        observeJob?.cancel()
        observeJob = null
        loadMoreJob?.cancel()
        loadMoreJob = null
        _isLoadingMore.value = false
    }
}
