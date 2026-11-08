package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.CoffeeKnowledgeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CoffeeKnowledgeDao {

    @Query("SELECT * FROM coffee_knowledge ORDER BY title ASC")
    fun getAllKnowledgeFlow(): Flow<List<CoffeeKnowledgeEntity>>

    @Query("SELECT * FROM coffee_knowledge WHERE category = :category ORDER BY title ASC")
    fun getByCategoryFlow(category: String): Flow<List<CoffeeKnowledgeEntity>>

    @Query("SELECT * FROM coffee_knowledge WHERE isFavorite = 1 ORDER BY title ASC")
    fun getFavoritesFlow(): Flow<List<CoffeeKnowledgeEntity>>

    @Query("""
        SELECT * FROM coffee_knowledge 
        WHERE (title LIKE '%' || :query || '%' 
           OR subtitle LIKE '%' || :query || '%' 
           OR details LIKE '%' || :query || '%' 
           OR country LIKE '%' || :query || '%' 
           OR region LIKE '%' || :query || '%' 
           OR cupProfile LIKE '%' || :query || '%')
          AND (:onlyFavorites = 0 OR isFavorite = 1)
          AND (:category = '' OR category = :category)
        ORDER BY title ASC
    """)
    fun searchKnowledgeFlow(query: String, category: String = "", onlyFavorites: Boolean = false): Flow<List<CoffeeKnowledgeEntity>>

    @Query("SELECT * FROM coffee_knowledge WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CoffeeKnowledgeEntity?

    @Query("SELECT * FROM coffee_knowledge WHERE LOWER(title) = LOWER(:title) LIMIT 1")
    suspend fun getByExactTitle(title: String): CoffeeKnowledgeEntity?

    @Query("SELECT * FROM coffee_knowledge WHERE category = 'ORIGIN' AND (LOWER(title) = LOWER(:country) OR LOWER(country) = LOWER(:country)) LIMIT 1")
    suspend fun getOriginByCountry(country: String): CoffeeKnowledgeEntity?

    @Query("SELECT * FROM coffee_knowledge WHERE category = 'VARIETY' AND (LOWER(title) LIKE '%' || LOWER(:variety) || '%' OR LOWER(:variety) LIKE '%' || LOWER(title) || '%') LIMIT 1")
    suspend fun findMatchingVariety(variety: String): CoffeeKnowledgeEntity?

    @Query("SELECT * FROM coffee_knowledge WHERE category = 'ORIGIN' AND (LOWER(region) LIKE '%' || LOWER(:region) || '%' OR LOWER(title) LIKE '%' || LOWER(:region) || '%') LIMIT 1")
    suspend fun findMatchingRegion(region: String): CoffeeKnowledgeEntity?

    @Query("UPDATE coffee_knowledge SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun updateFavorite(id: String, isFavorite: Boolean)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<CoffeeKnowledgeEntity>)

    @Query("SELECT COUNT(*) FROM coffee_knowledge")
    suspend fun getCount(): Int
}
