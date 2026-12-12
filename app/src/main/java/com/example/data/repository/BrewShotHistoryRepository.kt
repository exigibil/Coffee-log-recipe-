package com.example.data.repository

import com.example.data.local.dao.BrewShotHistoryDao
import com.example.data.local.entity.BrewRecipeCodec
import com.example.data.local.entity.BrewShotHistoryEntity
import com.example.ui.BrewShotRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class BrewShotHistoryRepository(
    private val dao: BrewShotHistoryDao
) {
    companion object {
        const val MAX_BREW_HISTORY_COUNT = 200
    }

    fun observeRecentBrews(): Flow<List<BrewShotRecord>> {
        return dao.observeRecentBrews().map { entities ->
            entities.map { it.toRecord() }
        }
    }

    suspend fun getRecentBrews(): List<BrewShotRecord> {
        return dao.getRecentBrewsList().map { it.toRecord() }
    }

    suspend fun getBrewById(id: Long): BrewShotRecord? {
        return dao.getBrewById(id)?.toRecord()
    }

    suspend fun recordBrew(
        entity: BrewShotHistoryEntity,
        maxCount: Int = MAX_BREW_HISTORY_COUNT
    ): Long {
        return dao.recordBrewKeepingLatest(entity, maxCount = maxCount)
    }

    suspend fun deleteBrew(brewId: Long, fallbackBrewNumber: Int = -1): BrewShotRecord? {
        if (brewId > 0L) {
            val existing = dao.getBrewById(brewId)?.toRecord()
            dao.deleteBrewById(brewId)
            if (existing != null) return existing
        }
        if (fallbackBrewNumber > 0) {
            val match = dao.getRecentBrewsList().firstOrNull { it.brewNumber == fallbackBrewNumber }
            if (match != null) {
                dao.deleteBrewById(match.id)
                return match.toRecord()
            }
        }
        return null
    }

    suspend fun clearHistory() {
        dao.clearHistory()
    }
}

fun BrewShotHistoryEntity.toRecord(): BrewShotRecord {
    return BrewShotRecord(
        brewNumber = brewNumber,
        brewMethod = brewMethod,
        totalMs = totalMs,
        doseGrams = doseGrams,
        targetWaterMl = targetWaterMl,
        actualYieldMl = actualYieldMl,
        grindSize = grindSize,
        ratio = ratio,
        pourCount = pourCount,
        pourStages = BrewRecipeCodec.decodePourStages(pourStagesJson),
        waterTemp = waterTemp,
        waterPpm = waterPpm,
        grinder = grinder,
        coffeeKey = coffeeKey,
        coffeeName = coffeeName,
        coffeeOrigin = coffeeOrigin,
        coffeeVariety = coffeeVariety,
        coffeeProcess = coffeeProcess,
        timestamp = timestamp,
        id = id
    )
}
