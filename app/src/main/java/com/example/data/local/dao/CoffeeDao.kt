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
}
