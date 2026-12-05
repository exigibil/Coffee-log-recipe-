package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.RoasterEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RoasterDao {
    @Query("SELECT * FROM roasters ORDER BY CASE WHEN LOWER(TRIM(name)) = 'unlabeled' THEN 0 ELSE 1 END, LOWER(TRIM(name)) ASC, name ASC")
    fun getAllRoasters(): Flow<List<RoasterEntity>>

    @Query("SELECT * FROM roasters ORDER BY CASE WHEN LOWER(TRIM(name)) = 'unlabeled' THEN 0 ELSE 1 END, LOWER(TRIM(name)) ASC, name ASC")
    suspend fun getRoastersList(): List<RoasterEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoasters(roasters: List<RoasterEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoaster(roaster: RoasterEntity)

    @Query("DELETE FROM roasters WHERE name = :name")
    suspend fun deleteRoasterByName(name: String)

    @Query("DELETE FROM roasters")
    suspend fun deleteAllRoasters()

    @Query("SELECT COUNT(*) FROM roasters")
    suspend fun getRoasterCount(): Int
}
