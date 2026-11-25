package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.GrinderLearningEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GrinderLearningDao {
    @Query("SELECT * FROM grinder_learning ORDER BY lastUpdated DESC")
    fun observeAll(): Flow<List<GrinderLearningEntity>>

    @Query("SELECT * FROM grinder_learning ORDER BY lastUpdated DESC")
    suspend fun getAllList(): List<GrinderLearningEntity>

    @Query("SELECT * FROM grinder_learning WHERE grinderKey = :grinderKey LIMIT 1")
    suspend fun getByKey(grinderKey: String): GrinderLearningEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: GrinderLearningEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<GrinderLearningEntity>)

    @Query("DELETE FROM grinder_learning WHERE grinderKey = :grinderKey")
    suspend fun deleteByKey(grinderKey: String)

    @Query("DELETE FROM grinder_learning")
    suspend fun deleteAll()
}
