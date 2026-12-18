package com.example.ui

import com.example.data.local.entity.RecipeEntity
import com.example.data.model.PublicRecipeValidator

/**
 * Coordinates Community publish validation between Room persistence, Firestore sync,
 * and user-facing snackbar feedback.
 */
internal object RecipePublishGuard {

    suspend fun canPublishFieldToggle(
        env: CoffeeVmEnv,
        recipeId: String,
        field: String,
        value: String
    ): Boolean {
        if (field != "isPublic" || !value.toBoolean()) return true
        val existing = env.database.coffeeDao().getRecipeById(recipeId) ?: return true
        val missing = PublicRecipeValidator.missingPublishFields(existing)
        if (missing.isEmpty()) return true
        env.stopwatchFeedback.tryEmit(
            StopwatchSaveFeedback.InfoMessage(
                PublicRecipeValidator.formatMissingFieldsMessage(missing)
            )
        )
        return false
    }

    suspend fun ensureUpdatedRecipeStaysValidForCommunity(
        env: CoffeeVmEnv,
        recipe: RecipeEntity
    ): RecipeEntity {
        val (sanitized, feedbackMessage) = PublicRecipeValidator.enforceCommunityRequirements(
            recipe = recipe,
            explicitPublishAttempt = false
        )
        if (sanitized.isPublic != recipe.isPublic) {
            env.repository.setRecipePublicStatus(recipe.coffeeId, recipe.id, false)
        }
        if (feedbackMessage != null) {
            env.stopwatchFeedback.tryEmit(StopwatchSaveFeedback.InfoMessage(feedbackMessage))
        }
        return sanitized
    }

    fun sanitizeRecipeBeforeSave(
        env: CoffeeVmEnv,
        recipe: RecipeEntity
    ): RecipeEntity {
        val (sanitized, feedbackMessage) = PublicRecipeValidator.enforceCommunityRequirements(
            recipe = recipe,
            explicitPublishAttempt = false
        )
        if (feedbackMessage != null) {
            env.stopwatchFeedback.tryEmit(StopwatchSaveFeedback.InfoMessage(feedbackMessage))
        }
        return sanitized
    }
}
