package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.relation.CoffeeWithRecipes
import kotlinx.coroutines.flow.Flow

@Dao
interface CoffeeDao {
    @Transaction
    @Query("SELECT * FROM coffees ORDER BY roaster ASC, name ASC")
    fun getAllCoffees(): Flow<List<CoffeeWithRecipes>>

    @Transaction
    @Query("SELECT * FROM coffees ORDER BY roaster ASC, name ASC")
    suspend fun getAllCoffeesList(): List<CoffeeWithRecipes>

    @Transaction
    @Query("SELECT * FROM coffees WHERE id = :id")
    suspend fun getCoffeeById(id: String): CoffeeWithRecipes?

    @Query("SELECT * FROM recipes WHERE coffeeId = :coffeeId")
    suspend fun getRecipesForCoffee(coffeeId: String): List<RecipeEntity>

    @Query("SELECT * FROM recipes WHERE coffeeId = :coffeeId AND LOWER(TRIM(grinder)) = LOWER(TRIM(:grinder)) LIMIT 1")
    suspend fun findRecipeByGrinder(coffeeId: String, grinder: String): RecipeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCoffee(coffee: CoffeeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCoffees(coffees: List<CoffeeEntity>)

    @Update
    suspend fun updateCoffee(coffee: CoffeeEntity): Int

    @Delete
    suspend fun deleteCoffee(coffee: CoffeeEntity)

    @Query("DELETE FROM coffees WHERE id = :id")
    suspend fun deleteCoffeeById(id: String)

    @Query("DELETE FROM recipes WHERE coffeeId = :coffeeId")
    suspend fun deleteRecipesForCoffeeId(coffeeId: String)

    @Transaction
    suspend fun deleteCoffeeWithRecipesAtomic(coffeeId: String) {
        deleteRecipesForCoffeeId(coffeeId)
        deleteCoffeeById(coffeeId)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipe(recipe: RecipeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipes(recipes: List<RecipeEntity>)

    @Update
    suspend fun updateRecipe(recipe: RecipeEntity): Int

    @Delete
    suspend fun deleteRecipe(recipe: RecipeEntity)

    @Query("SELECT * FROM recipes WHERE id = :id LIMIT 1")
    suspend fun getRecipeById(id: String): RecipeEntity?

    @Query("DELETE FROM recipes WHERE id = :id")
    suspend fun deleteRecipeById(id: String)

    @Query("DELETE FROM recipes WHERE id IN (:ids)")
    suspend fun deleteRecipesByIds(ids: List<String>)

    @Query("DELETE FROM coffees")
    suspend fun deleteAllCoffees()

    @Query("DELETE FROM recipes")
    suspend fun deleteAllRecipes()

    @Query("UPDATE coffees SET roaster = :newRoaster WHERE roaster = :oldRoaster")
    suspend fun updateRoasterName(oldRoaster: String, newRoaster: String)

    @Query("SELECT COUNT(*) FROM coffees")
    suspend fun getCoffeeCount(): Int

    @Transaction
    @Query(
        """
        SELECT * FROM coffees
        WHERE (:query = '' OR
            roaster LIKE '%' || :query || '%' OR
            name LIKE '%' || :query || '%' OR
            originCountry LIKE '%' || :query || '%' OR
            originZone LIKE '%' || :query || '%' OR
            origin LIKE '%' || :query || '%' OR
            process LIKE '%' || :query || '%' OR
            variety LIKE '%' || :query || '%' OR
            notes LIKE '%' || :query || '%')
        ORDER BY roaster ASC, name ASC
        """
    )
    fun searchCoffeesOffline(query: String): Flow<List<CoffeeWithRecipes>>

    @Transaction
    @Query("SELECT * FROM coffees WHERE LOWER(TRIM(roaster)) = LOWER(TRIM(:roaster)) ORDER BY name ASC")
    fun getCoffeesByRoasterOffline(roaster: String): Flow<List<CoffeeWithRecipes>>

    @Transaction
    suspend fun upsertCoffeeWithRecipes(coffee: CoffeeEntity, recipes: List<RecipeEntity>) {
        insertCoffee(coffee)
        if (recipes.isNotEmpty()) {
            insertRecipes(recipes)
        }
    }

    @Transaction
    suspend fun saveStopwatchBrewAtomic(
        newCoffeeEntity: CoffeeEntity,
        recipeTemplate: RecipeEntity
    ): AtomicStopwatchSaveResult {
        val allCoffees = getAllCoffeesList()
        val existingMatch = allCoffees.firstOrNull { cwr ->
            com.example.data.repository.CoffeeMatchingUtils.isSameCoffee(cwr.coffee, newCoffeeEntity)
        }

        if (existingMatch != null) {
            val isDuplicateRecipe = existingMatch.recipes.any { existingRec ->
                com.example.data.repository.CoffeeMatchingUtils.isIdenticalRecipeForStopwatchSave(
                    existing = existingRec,
                    candidate = recipeTemplate
                )
            }
            if (isDuplicateRecipe) {
                return AtomicStopwatchSaveResult.DuplicateRecipeSkipped(coffee = existingMatch.coffee)
            }

            val enrichedCoffee = com.example.data.repository.CoffeeMatchingUtils.fillOnlyEmptyCoffeeFields(
                existing = existingMatch.coffee,
                originCountry = newCoffeeEntity.originCountry,
                originZone = newCoffeeEntity.originZone,
                origin = newCoffeeEntity.origin,
                process = newCoffeeEntity.process,
                variety = newCoffeeEntity.variety,
                farm = newCoffeeEntity.farm,
                altitude = newCoffeeEntity.altitude,
                notes = newCoffeeEntity.notes,
                digitalPassportUrl = newCoffeeEntity.digitalPassportUrl,
                roastLevel = newCoffeeEntity.roastLevel,
                roasterIfUnlabeled = newCoffeeEntity.roaster
            )
            if (enrichedCoffee != existingMatch.coffee) {
                updateCoffee(enrichedCoffee)
            }

            val nextOrder = (existingMatch.recipes.maxOfOrNull { it.orderIndex } ?: -1) + 1
            val insertedRecipe = recipeTemplate.copy(
                id = if (recipeTemplate.id.isNotBlank()) recipeTemplate.id else "r_${java.util.UUID.randomUUID()}",
                coffeeId = existingMatch.coffee.id,
                orderIndex = nextOrder
            )
            insertRecipe(insertedRecipe)
            return AtomicStopwatchSaveResult.AddedRecipeToExistingCoffee(
                coffeeBefore = existingMatch.coffee,
                coffeeAfter = enrichedCoffee,
                addedRecipe = insertedRecipe
            )
        } else {
            insertCoffee(newCoffeeEntity)
            val insertedRecipe = recipeTemplate.copy(
                id = if (recipeTemplate.id.isNotBlank()) recipeTemplate.id else "r_${java.util.UUID.randomUUID()}",
                coffeeId = newCoffeeEntity.id,
                orderIndex = 0
            )
            insertRecipe(insertedRecipe)
            return AtomicStopwatchSaveResult.CreatedNewCoffee(
                coffee = newCoffeeEntity,
                addedRecipe = insertedRecipe
            )
        }
    }

    @Transaction
    suspend fun saveStopwatchRecipeOnCoffeeAtomic(
        coffeeId: String,
        recipeTemplate: RecipeEntity,
        originCountry: String = "",
        originZone: String = "",
        origin: String = "",
        process: String = "",
        variety: String = ""
    ): AtomicStopwatchSaveResult? {
        val existingMatch = getCoffeeById(coffeeId) ?: return null
        val isDuplicateRecipe = existingMatch.recipes.any { existingRec ->
            com.example.data.repository.CoffeeMatchingUtils.isIdenticalRecipeForStopwatchSave(
                existing = existingRec,
                candidate = recipeTemplate
            )
        }
        if (isDuplicateRecipe) {
            return AtomicStopwatchSaveResult.DuplicateRecipeSkipped(coffee = existingMatch.coffee)
        }

        val enrichedCoffee = com.example.data.repository.CoffeeMatchingUtils.fillOnlyEmptyCoffeeFields(
            existing = existingMatch.coffee,
            originCountry = originCountry,
            originZone = originZone,
            origin = origin,
            process = process,
            variety = variety
        )
        if (enrichedCoffee != existingMatch.coffee) {
            updateCoffee(enrichedCoffee)
        }

        val nextOrder = (existingMatch.recipes.maxOfOrNull { it.orderIndex } ?: -1) + 1
        val insertedRecipe = recipeTemplate.copy(
            id = if (recipeTemplate.id.isNotBlank()) recipeTemplate.id else "r_${java.util.UUID.randomUUID()}",
            coffeeId = existingMatch.coffee.id,
            orderIndex = nextOrder
        )
        insertRecipe(insertedRecipe)
        return AtomicStopwatchSaveResult.AddedRecipeToExistingCoffee(
            coffeeBefore = existingMatch.coffee,
            coffeeAfter = enrichedCoffee,
            addedRecipe = insertedRecipe
        )
    }

    @Transaction
    suspend fun mergeDuplicateCoffeeGroupAtomic(
        keeperId: String,
        extraIds: List<String>
    ): AtomicDuplicateMergeResult {
        val keeperCwr = getCoffeeById(keeperId) ?: return AtomicDuplicateMergeResult()
        var currentKeeper = keeperCwr.coffee
        val keeperRecipes = keeperCwr.recipes.toMutableList()
        val movedOrUpdatedRecipeIds = mutableListOf<String>()
        val deletedRecipeIds = mutableListOf<String>()
        val deletedCoffeeIds = mutableListOf<String>()

        for (extraId in extraIds) {
            if (extraId == keeperId) continue
            val extraCwr = getCoffeeById(extraId) ?: continue
            val extraCoffee = extraCwr.coffee

            currentKeeper = com.example.data.repository.CoffeeMatchingUtils.fillOnlyEmptyCoffeeFields(
                existing = currentKeeper,
                originCountry = extraCoffee.originCountry,
                originZone = extraCoffee.originZone,
                origin = extraCoffee.origin,
                process = extraCoffee.process,
                variety = extraCoffee.variety,
                farm = extraCoffee.farm,
                altitude = extraCoffee.altitude,
                notes = extraCoffee.notes,
                digitalPassportUrl = extraCoffee.digitalPassportUrl,
                roastLevel = extraCoffee.roastLevel,
                roasterIfUnlabeled = extraCoffee.roaster
            )

            for (rec in extraCwr.recipes) {
                val duplicateIdx = keeperRecipes.indexOfFirst { kRec ->
                    com.example.data.repository.CoffeeMatchingUtils.isIdenticalRecipeForStopwatchSave(kRec, rec)
                }
                if (duplicateIdx >= 0) {
                    val existingKeeperRec = keeperRecipes[duplicateIdx]
                    if (existingKeeperRec.notes.isBlank() && rec.notes.isNotBlank()) {
                        val enrichedRec = existingKeeperRec.copy(notes = rec.notes)
                        insertRecipe(enrichedRec)
                        keeperRecipes[duplicateIdx] = enrichedRec
                        movedOrUpdatedRecipeIds.add(enrichedRec.id)
                    }
                    deleteRecipeById(rec.id)
                    deletedRecipeIds.add(rec.id)
                } else {
                    val nextOrder = (keeperRecipes.maxOfOrNull { it.orderIndex } ?: -1) + 1
                    val moved = rec.copy(coffeeId = currentKeeper.id, orderIndex = nextOrder)
                    insertRecipe(moved)
                    keeperRecipes.add(moved)
                    movedOrUpdatedRecipeIds.add(moved.id)
                }
            }

            deleteCoffeeById(extraId)
            deletedCoffeeIds.add(extraId)
        }

        if (currentKeeper != keeperCwr.coffee) {
            updateCoffee(currentKeeper)
        }

        return AtomicDuplicateMergeResult(
            updatedKeeper = currentKeeper,
            movedRecipeIds = movedOrUpdatedRecipeIds,
            deletedRecipeIds = deletedRecipeIds,
            deletedCoffeeIds = deletedCoffeeIds
        )
    }
}

sealed class AtomicStopwatchSaveResult {
    data class CreatedNewCoffee(
        val coffee: CoffeeEntity,
        val addedRecipe: RecipeEntity
    ) : AtomicStopwatchSaveResult()

    data class AddedRecipeToExistingCoffee(
        val coffeeBefore: CoffeeEntity,
        val coffeeAfter: CoffeeEntity,
        val addedRecipe: RecipeEntity
    ) : AtomicStopwatchSaveResult()

    data class DuplicateRecipeSkipped(
        val coffee: CoffeeEntity
    ) : AtomicStopwatchSaveResult()
}

data class AtomicDuplicateMergeResult(
    val updatedKeeper: CoffeeEntity? = null,
    val movedRecipeIds: List<String> = emptyList(),
    val deletedRecipeIds: List<String> = emptyList(),
    val deletedCoffeeIds: List<String> = emptyList()
)
