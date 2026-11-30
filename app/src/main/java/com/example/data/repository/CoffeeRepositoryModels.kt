package com.example.data.repository

import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.relation.CoffeeWithRecipes
import java.util.UUID

enum class ImportMode {
    REPLACE,
    MERGE
}

data class MergeStats(
    val coffeesInserted: Int = 0,
    val coffeesMerged: Int = 0,
    val recipesInserted: Int = 0,
    val recipesUpserted: Int = 0,
    val roastersAdded: Int = 0
)

data class NormalizationSnapshot(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val coffeeId: String,
    val coffeeName: String,
    val roaster: String,
    val before: CoffeeEntity,
    val after: CoffeeEntity,
    val changesSummary: String,
    val isReverted: Boolean = false
)

data class DuplicateRecipeGroup(
    val coffeeId: String,
    val coffeeName: String,
    val roaster: String,
    val keeper: RecipeEntity,
    val duplicates: List<RecipeEntity>
)

data class DuplicateCoffeeGroup(
    val keeper: CoffeeWithRecipes,
    val extras: List<CoffeeWithRecipes>
) {
    val totalRecipesToMove: Int
        get() = extras.sumOf { it.recipes.size }
}

data class AutoNoteCleanupCandidate(
    val coffeeId: String,
    val coffeeName: String,
    val roaster: String,
    val recipeId: String,
    val recipeLabel: String,
    val originalNotes: String,
    val cleanedNotes: String
)
