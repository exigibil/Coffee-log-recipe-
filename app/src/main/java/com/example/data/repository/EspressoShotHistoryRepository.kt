package com.example.data.repository

import com.example.data.local.dao.EspressoShotHistoryDao
import com.example.data.local.entity.EspressoShotHistoryEntity
import com.example.ui.EspressoShotRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class EspressoShotHistoryRepository(
    private val dao: EspressoShotHistoryDao
) {
    companion object {
        const val MAX_SHOT_HISTORY_COUNT = 200
    }

    fun observeRecentShots(): Flow<List<EspressoShotRecord>> {
        return dao.observeRecentShots().map { entities ->
            entities.map { it.toRecord() }
        }
    }

    suspend fun getRecentShots(): List<EspressoShotRecord> {
        return dao.getRecentShotsList().map { it.toRecord() }
    }

    suspend fun getShotById(id: Long): EspressoShotRecord? {
        return dao.getShotById(id)?.toRecord()
    }

    suspend fun recordShot(
        entity: EspressoShotHistoryEntity,
        maxCount: Int = MAX_SHOT_HISTORY_COUNT
    ): Long {
        return dao.recordShotKeepingLatest(entity, maxCount = maxCount)
    }

    suspend fun updateShot(entity: EspressoShotHistoryEntity) {
        dao.updateShot(entity)
    }

    suspend fun deleteShot(shotId: Long, fallbackShotNumber: Int = -1): EspressoShotRecord? {
        if (shotId > 0L) {
            val existing = dao.getShotById(shotId)?.toRecord()
            dao.deleteShotById(shotId)
            if (existing != null) return existing
        }
        if (fallbackShotNumber > 0) {
            val match = dao.getRecentShotsList().firstOrNull { it.shotNumber == fallbackShotNumber }
            if (match != null) {
                dao.deleteShotById(match.id)
                return match.toRecord()
            }
        }
        return null
    }

    suspend fun clearHistory() {
        dao.clearHistory()
    }
}

fun EspressoShotHistoryEntity.toRecord(): EspressoShotRecord {
    return EspressoShotRecord(
        shotNumber = shotNumber,
        totalMs = totalMs,
        firstDripMs = firstDripMs,
        doseGrams = doseGrams,
        yieldGrams = actualYieldGrams.ifBlank { targetYieldGrams },
        grindSize = grindSize,
        targetYieldGrams = targetYieldGrams,
        ratio = ratio,
        targetTimeSec = targetTimeSec,
        waterTemp = waterTemp,
        waterPpm = waterPpm,
        grinder = grinder,
        coffeeKey = coffeeKey,
        coffeeName = coffeeName,
        coffeeOrigin = coffeeOrigin,
        coffeeVariety = coffeeVariety,
        coffeeProcess = coffeeProcess,
        timestamp = timestamp,
        id = id,
        excludedFromLearning = excludedFromLearning
    )
}
