package com.example.ui

import com.example.data.espresso.GrindTimeLearner
import com.example.data.espresso.LearnedGrinderProfile
import com.example.data.local.CoffeeDatabase
import com.example.data.local.entity.GrinderLearningEntity
import com.example.data.local.entity.UserGrinderEntity
import com.example.data.local.entity.toDomain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal object GrinderProfileSyncHelper {
    private const val KEY_MIGNON_SEEDED = "mignon_specialita_seeded_v1"
    private const val KEY_MIGNON_DIRECTION_V2 = "mignon_specialita_direction_v2"

    suspend fun ensureMignonSpecialitaSeeded(env: CoffeeVmEnv) {
        withContext(Dispatchers.IO) {
            val dao = env.database.userGrinderDao()
            if (!env.prefs.getBoolean(KEY_MIGNON_SEEDED, false)) {
                if (dao.getByKey(UserGrinderEntity.MIGNON_SPECIALITA_KEY) == null) {
                    dao.upsert(UserGrinderEntity.mignonSpecialitaDefault())
                }
                env.prefs.edit().putBoolean(KEY_MIGNON_SEEDED, true).apply()
            }
            if (!env.prefs.getBoolean(KEY_MIGNON_DIRECTION_V2, false)) {
                val existing = dao.getByKey(UserGrinderEntity.MIGNON_SPECIALITA_KEY)
                if (existing != null && existing.directionOverride == UserGrinderEntity.DIRECTION_AUTO) {
                    dao.upsert(
                        existing.copy(directionOverride = UserGrinderEntity.DIRECTION_HIGHER_COARSER)
                    )
                }
                env.prefs.edit().putBoolean(KEY_MIGNON_DIRECTION_V2, true).apply()
            }
        }
    }

    suspend fun saveUserGrinderAndLearning(
        env: CoffeeVmEnv,
        name: String,
        stepSize: Double,
        numbersPerTurn: Int,
        linesBetweenWholeNumbers: Int,
        minGrind: Double,
        maxGrind: Double,
        directionOverride: String,
        grinderType: String = UserGrinderEntity.GRINDER_TYPE_ORIGINAL,
        grinderUpgrade: String = "",
        zeroPointOffset: Double = 0.0
    ): GrinderLearningEntity? {
        val clean = name.trim()
        if (clean.isBlank()) return null
        val safeStep = if (stepSize > 0.0 && stepSize.isFinite()) stepSize else UserGrinderEntity.DEFAULT_STEP_SIZE
        val safeTurn = if (numbersPerTurn > 0) numbersPerTurn else UserGrinderEntity.DEFAULT_WHEEL_STEPS
        val safeLines = linesBetweenWholeNumbers.coerceAtLeast(0)
        val safeMin = minGrind.takeIf { it.isFinite() && it >= 0.0 } ?: UserGrinderEntity.DEFAULT_MIN_GRIND
        val safeMax = maxGrind.takeIf { it.isFinite() && it >= safeMin }
            ?: maxOf(safeMin, UserGrinderEntity.DEFAULT_MAX_GRIND)
        val safeDirection = when (directionOverride) {
            UserGrinderEntity.DIRECTION_HIGHER_COARSER,
            UserGrinderEntity.DIRECTION_HIGHER_FINER -> directionOverride
            else -> UserGrinderEntity.DIRECTION_AUTO
        }
        val safeType = UserGrinderEntity.normalizeGrinderType(grinderType)
        val isUpgraded = safeType != UserGrinderEntity.GRINDER_TYPE_ORIGINAL
        val safeUpgrade = if (isUpgraded) grinderUpgrade.trim().take(200) else ""
        val safeZeroOffset = if (isUpgraded) UserGrinderEntity.clampZeroOffset(zeroPointOffset) else 0.0
        val key = GrindTimeLearner.normalizeKey(clean)
        val now = System.currentTimeMillis()
        val userGrinder = UserGrinderEntity(
            grinderKey = key,
            name = clean,
            stepSize = safeStep,
            totalWheelSteps = safeTurn,
            updatedAt = now,
            linesBetweenWholeNumbers = safeLines,
            minGrind = safeMin,
            maxGrind = safeMax,
            directionOverride = safeDirection,
            grinderType = safeType,
            grinderUpgrade = safeUpgrade,
            zeroPointOffset = safeZeroOffset
        )
        env.database.userGrinderDao().upsert(userGrinder)

        val existingLearning = env.database.grinderLearningDao().getByKey(key)
        val updatedLearning = (existingLearning ?: GrinderLearningEntity(grinderKey = key, grinderName = clean)).copy(
            grinderName = clean,
            grindStep = safeStep,
            minGrind = safeMin,
            maxGrind = safeMax,
            linesBetweenWholeNumbers = safeLines,
            numbersPerTurn = safeTurn,
            directionOverride = safeDirection,
            grinderType = safeType,
            grinderUpgrade = safeUpgrade,
            zeroPointOffset = safeZeroOffset,
            lastUpdated = now
        )
        env.database.grinderLearningDao().upsert(updatedLearning)
        return updatedLearning
    }

    suspend fun collectProfilesForCloudSync(database: CoffeeDatabase): List<GrinderLearningEntity> {
        val learning = database.grinderLearningDao().getAllList().associateBy { it.grinderKey }.toMutableMap()
        val userGrinders = database.userGrinderDao().getAllList()
        userGrinders.forEach { ug ->
            val current = learning[ug.grinderKey]
            learning[ug.grinderKey] = if (current == null || ug.updatedAt > current.lastUpdated) {
                (current ?: GrinderLearningEntity(grinderKey = ug.grinderKey, grinderName = ug.name)).copy(
                    grinderName = ug.name,
                    grindStep = ug.stepSize,
                    minGrind = ug.minGrind,
                    maxGrind = ug.maxGrind,
                    linesBetweenWholeNumbers = ug.linesBetweenWholeNumbers,
                    numbersPerTurn = ug.totalWheelSteps,
                    directionOverride = ug.directionOverride,
                    grinderType = ug.grinderType,
                    grinderUpgrade = ug.grinderUpgrade,
                    zeroPointOffset = ug.zeroPointOffset,
                    lastUpdated = maxOf(ug.updatedAt, current?.lastUpdated ?: 0L)
                )
            } else {
                current
            }
        }
        return learning.values.toList()
    }

    suspend fun mergeRemoteGrinderProfiles(
        env: CoffeeVmEnv,
        remoteProfiles: List<GrinderLearningEntity>
    ) {
        if (remoteProfiles.isEmpty()) return
        withContext(Dispatchers.IO) {
            remoteProfiles.forEach { remote ->
                val localLearning = env.database.grinderLearningDao().getByKey(remote.grinderKey)
                if (localLearning == null || remote.lastUpdated > localLearning.lastUpdated) {
                    env.database.grinderLearningDao().upsert(remote)
                }
                val localUserGrinder = env.database.userGrinderDao().getByKey(remote.grinderKey)
                if (localUserGrinder == null || remote.lastUpdated > localUserGrinder.updatedAt) {
                    val safeStep = remote.grindStep.takeIf { it > 0.0 && it.isFinite() }
                        ?: UserGrinderEntity.DEFAULT_STEP_SIZE
                    val resolvedName = remote.grinderName.ifBlank { localUserGrinder?.name ?: remote.grinderKey }
                    val safeType = UserGrinderEntity.normalizeGrinderType(remote.grinderType)
                    val isUpgraded = safeType != UserGrinderEntity.GRINDER_TYPE_ORIGINAL
                    env.database.userGrinderDao().upsert(
                        UserGrinderEntity(
                            grinderKey = remote.grinderKey,
                            name = resolvedName,
                            stepSize = safeStep,
                            totalWheelSteps = remote.numbersPerTurn.takeIf { it > 0 }
                                ?: UserGrinderEntity.DEFAULT_WHEEL_STEPS,
                            updatedAt = remote.lastUpdated,
                            linesBetweenWholeNumbers = remote.linesBetweenWholeNumbers.coerceAtLeast(0),
                            minGrind = remote.minGrind.coerceAtLeast(0.0),
                            maxGrind = remote.maxGrind.takeIf { it >= remote.minGrind }
                                ?: UserGrinderEntity.DEFAULT_MAX_GRIND,
                            directionOverride = remote.directionOverride,
                            grinderType = safeType,
                            grinderUpgrade = if (isUpgraded) remote.grinderUpgrade.trim().take(200) else "",
                            zeroPointOffset = if (isUpgraded) UserGrinderEntity.clampZeroOffset(remote.zeroPointOffset) else 0.0
                        )
                    )
                }
            }
        }
    }

    fun buildMergedLearnedProfile(
        grinderKey: String,
        learned: LearnedGrinderProfile?,
        userGrinder: UserGrinderEntity?
    ): LearnedGrinderProfile? {
        if (learned == null && userGrinder == null) return null
        if (learned == null && userGrinder != null) {
            return LearnedGrinderProfile(
                grinderKey = userGrinder.grinderKey,
                grinderName = userGrinder.name,
                secondsPerGrindUnit = null,
                sampleCount = 0,
                lastUpdated = userGrinder.updatedAt,
                grindStep = userGrinder.stepSize,
                minGrind = userGrinder.minGrind,
                maxGrind = userGrinder.maxGrind,
                linesBetweenWholeNumbers = userGrinder.linesBetweenWholeNumbers,
                numbersPerTurn = userGrinder.totalWheelSteps,
                directionOverride = userGrinder.directionOverride,
                grinderType = userGrinder.grinderType,
                grinderUpgrade = userGrinder.grinderUpgrade,
                zeroPointOffset = userGrinder.zeroPointOffset
            )
        }
        return if (userGrinder != null) {
            learned!!.copy(
                grinderName = userGrinder.name.ifBlank { learned.grinderName },
                grindStep = userGrinder.stepSize.takeIf { it > 0.0 } ?: learned.grindStep,
                minGrind = userGrinder.minGrind,
                maxGrind = userGrinder.maxGrind,
                linesBetweenWholeNumbers = userGrinder.linesBetweenWholeNumbers,
                numbersPerTurn = userGrinder.totalWheelSteps,
                directionOverride = userGrinder.directionOverride,
                grinderType = userGrinder.grinderType,
                grinderUpgrade = userGrinder.grinderUpgrade,
                zeroPointOffset = userGrinder.zeroPointOffset
            )
        } else {
            learned
        }
    }

    fun LearningFromGrinder(grinder: UserGrinderEntity, learning: GrinderLearningEntity?): LearnedGrinderProfile =
        learning?.toDomain()?.let { buildMergedLearnedProfile(grinder.grinderKey, it, grinder) }
            ?: buildMergedLearnedProfile(grinder.grinderKey, null, grinder)!!
}
