package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.example.data.local.entity.EspressoShotHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EspressoShotHistoryDao {
    @Query("SELECT * FROM espresso_shot_history ORDER BY timestamp DESC, id DESC LIMIT 30")
    fun observeRecentShots(): Flow<List<EspressoShotHistoryEntity>>

    @Query("SELECT * FROM espresso_shot_history ORDER BY timestamp DESC, id DESC LIMIT 30")
    suspend fun getRecentShotsList(): List<EspressoShotHistoryEntity>

    @Insert
    suspend fun insertShot(shot: EspressoShotHistoryEntity): Long

    @Query("DELETE FROM espresso_shot_history WHERE id = :id")
    suspend fun deleteShotById(id: Long)

    @Query("DELETE FROM espresso_shot_history")
    suspend fun clearHistory()

    @Query(
        """
        DELETE FROM espresso_shot_history
        WHERE id NOT IN (
            SELECT id FROM espresso_shot_history
            ORDER BY timestamp DESC, id DESC
            LIMIT :maxCount
        )
        """
    )
    suspend fun trimToLatest(maxCount: Int = 30)

    @Transaction
    suspend fun recordShotKeepingLatest(
        shot: EspressoShotHistoryEntity,
        maxCount: Int = 30
    ): Long {
        val insertedId = insertShot(shot)
        trimToLatest(maxCount)
        return insertedId
    }
}
