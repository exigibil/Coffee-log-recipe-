package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.CustomRegionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomRegionDao {
    @Query("SELECT * FROM custom_regions ORDER BY countryCanonical ASC, regionCanonical ASC")
    fun observeAllCustomRegions(): Flow<List<CustomRegionEntity>>

    @Query("SELECT * FROM custom_regions ORDER BY countryCanonical ASC, regionCanonical ASC")
    suspend fun getAllCustomRegions(): List<CustomRegionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomRegion(region: CustomRegionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomRegions(regions: List<CustomRegionEntity>)

    @Query("DELETE FROM custom_regions WHERE id = :id")
    suspend fun deleteCustomRegionById(id: String)

    @Query("DELETE FROM custom_regions WHERE LOWER(countryCanonical) = LOWER(:countryCanonical) AND LOWER(regionCanonical) = LOWER(:regionCanonical)")
    suspend fun deleteCustomRegionByName(countryCanonical: String, regionCanonical: String)

    @Query("DELETE FROM custom_regions")
    suspend fun deleteAllCustomRegions()
}
