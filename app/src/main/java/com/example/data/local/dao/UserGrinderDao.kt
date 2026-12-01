package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.UserGrinderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserGrinderDao {
    @Query("SELECT * FROM user_grinders ORDER BY name ASC")
    fun observeAll(): Flow<List<UserGrinderEntity>>

    @Query("SELECT * FROM user_grinders ORDER BY name ASC")
    suspend fun getAllList(): List<UserGrinderEntity>

    @Query("SELECT * FROM user_grinders WHERE grinderKey = :grinderKey LIMIT 1")
    suspend fun getByKey(grinderKey: String): UserGrinderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(grinder: UserGrinderEntity)

    @Query("DELETE FROM user_grinders WHERE grinderKey = :grinderKey")
    suspend fun deleteByKey(grinderKey: String)
}
