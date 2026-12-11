package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.CoffeeProcessEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CoffeeProcessDao {
    @Query("SELECT * FROM coffee_processes ORDER BY canonicalName COLLATE NOCASE ASC")
    fun observeAllProcesses(): Flow<List<CoffeeProcessEntity>>

    @Query("SELECT * FROM coffee_processes ORDER BY canonicalName COLLATE NOCASE ASC")
    suspend fun getAllProcesses(): List<CoffeeProcessEntity>

    @Query("SELECT COUNT(*) FROM coffee_processes")
    suspend fun getProcessCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProcess(process: CoffeeProcessEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDefaultsIfMissing(processes: List<CoffeeProcessEntity>)

    @Query("DELETE FROM coffee_processes WHERE processKey = :processKey")
    suspend fun deleteProcessByKey(processKey: String)

    @Query("DELETE FROM coffee_processes WHERE LOWER(canonicalName) = LOWER(:name)")
    suspend fun deleteProcessByName(name: String)

    @Query("DELETE FROM coffee_processes")
    suspend fun deleteAllProcesses()
}
