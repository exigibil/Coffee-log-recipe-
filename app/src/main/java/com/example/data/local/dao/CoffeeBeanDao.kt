package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.CoffeeBean
import kotlinx.coroutines.flow.Flow

@Dao
interface CoffeeBeanDao {
    @Query("SELECT * FROM coffee_beans ORDER BY updatedAt DESC, name ASC")
    fun getAllCoffeeBeans(): Flow<List<CoffeeBean>>

    @Query("SELECT * FROM coffee_beans ORDER BY updatedAt DESC, name ASC")
    suspend fun getAllCoffeeBeansList(): List<CoffeeBean>

    @Query("SELECT * FROM coffee_beans WHERE id = :id LIMIT 1")
    suspend fun getCoffeeBeanById(id: Long): CoffeeBean?

    @Query("SELECT * FROM coffee_beans WHERE coffeeId = :coffeeId LIMIT 1")
    suspend fun findCoffeeBeanByCoffeeId(coffeeId: String): CoffeeBean?

    @Query(
        """
        SELECT * FROM coffee_beans
        WHERE (:query = '' OR
            name LIKE '%' || :query || '%' OR
            roaster LIKE '%' || :query || '%' OR
            roastLevel LIKE '%' || :query || '%' OR
            origin LIKE '%' || :query || '%' OR
            processingMethod LIKE '%' || :query || '%' OR
            variety LIKE '%' || :query || '%' OR
            notes LIKE '%' || :query || '%')
        ORDER BY updatedAt DESC, name ASC
        """
    )
    fun searchCoffeeBeans(query: String): Flow<List<CoffeeBean>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCoffeeBean(bean: CoffeeBean): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCoffeeBeans(beans: List<CoffeeBean>): List<Long>

    @Update
    suspend fun updateCoffeeBean(bean: CoffeeBean): Int

    @Delete
    suspend fun deleteCoffeeBean(bean: CoffeeBean)

    @Query("DELETE FROM coffee_beans WHERE id = :id")
    suspend fun deleteCoffeeBeanById(id: Long)

    @Query("DELETE FROM coffee_beans")
    suspend fun deleteAllCoffeeBeans()
}
