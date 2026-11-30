package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entity.EspressoShotHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EspressoShotHistoryDao {
    @Query("SELECT * FROM espresso_shot_history ORDER BY timestamp DESC, id DESC")
    fun observeRecentShots(): Flow<List<EspressoShotHistoryEntity>>

    @Query("SELECT * FROM espresso_shot_history ORDER BY timestamp DESC, id DESC")
    suspend fun getRecentShotsList(): List<EspressoShotHistoryEntity>

    @Query("SELECT * FROM espresso_shot_history WHERE id = :id LIMIT 1")
    suspend fun getShotById(id: Long): EspressoShotHistoryEntity?

    @Insert
    suspend fun insertShot(shot: EspressoShotHistoryEntity): Long

    @Update
    suspend fun updateShot(shot: EspressoShotHistoryEntity)

    @Query("DELETE FROM espresso_shot_history WHERE id = :id")
    suspend fun deleteShotById(id: Long)

    @Query("DELETE FROM espresso_shot_history")
    suspend fun clearHistory()

    @Query(
        """
        DELETE FROM espresso_shot_history
        WHERE LOWER(TRIM(grinder)) = LOWER(TRIM(:grinder))
          AND id NOT IN (
            SELECT id FROM espresso_shot_history
            WHERE LOWER(TRIM(grinder)) = LOWER(TRIM(:grinder))
            ORDER BY timestamp DESC, id DESC
            LIMIT :maxCount
        )
        """
    )
    suspend fun trimToLatestPerGrinder(grinder: String, maxCount: Int = 200)

    @Transaction
    suspend fun recordShotKeepingLatest(
        shot: EspressoShotHistoryEntity,
        maxCount: Int = 200
    ): Long {
        val insertedId = insertShot(shot)
        trimToLatestPerGrinder(shot.grinder, maxCount)
        return insertedId
    }
}
