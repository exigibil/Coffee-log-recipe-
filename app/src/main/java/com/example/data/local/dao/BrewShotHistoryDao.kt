package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entity.BrewShotHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BrewShotHistoryDao {
    @Query("SELECT * FROM brew_shot_history ORDER BY timestamp DESC, id DESC")
    fun observeRecentBrews(): Flow<List<BrewShotHistoryEntity>>

    @Query("SELECT * FROM brew_shot_history ORDER BY timestamp DESC, id DESC")
    suspend fun getRecentBrewsList(): List<BrewShotHistoryEntity>

    @Query("SELECT * FROM brew_shot_history WHERE id = :id LIMIT 1")
    suspend fun getBrewById(id: Long): BrewShotHistoryEntity?

    @Insert
    suspend fun insertBrew(brew: BrewShotHistoryEntity): Long

    @Update
    suspend fun updateBrew(brew: BrewShotHistoryEntity)

    @Query("DELETE FROM brew_shot_history WHERE id = :id")
    suspend fun deleteBrewById(id: Long)

    @Query("DELETE FROM brew_shot_history")
    suspend fun clearHistory()

    @Query(
        """
        DELETE FROM brew_shot_history
        WHERE id NOT IN (
            SELECT id FROM brew_shot_history
            ORDER BY timestamp DESC, id DESC
            LIMIT :maxCount
        )
        """
    )
    suspend fun trimToLatest(maxCount: Int = 200)

    @Transaction
    suspend fun recordBrewKeepingLatest(
        brew: BrewShotHistoryEntity,
        maxCount: Int = 200
    ): Long {
        val insertedId = insertBrew(brew)
        trimToLatest(maxCount)
        return insertedId
    }
}
