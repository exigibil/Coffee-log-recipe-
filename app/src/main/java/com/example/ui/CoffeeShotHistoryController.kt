package com.example.ui

import com.example.data.espresso.GrindTimeLearner
import com.example.data.espresso.LearnedGrinderProfile
import com.example.data.espresso.LearnerShot
import com.example.data.local.entity.EspressoShotHistoryEntity
import com.example.data.local.entity.GrinderLearningEntity
import com.example.data.local.entity.toDomain
import com.example.data.local.entity.toEntity
import com.example.data.repository.CoffeeMatchingUtils
import com.example.data.repository.EspressoShotHistoryRepository
import com.example.util.WaterPpmHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicLong

internal class CoffeeShotHistoryController(
    private val env: CoffeeVmEnv,
    val shotHistoryRepository: EspressoShotHistoryRepository,
    private val learnedGrinderProfiles: StateFlow<Map<String, LearnedGrinderProfile>>,
    private val userGrinders: StateFlow<List<com.example.data.local.entity.UserGrinderEntity>>,
    private val ticker: CoffeeStopwatchTicker
) {
    private val shotHistoryMutex = Mutex()
    private val shotHistoryResetGen = AtomicLong(0L)

    fun resolveActiveGrinderName(state: BrewStopwatchState = env.stopwatchState.value): String {
        return GrindTimeLearner.resolveGrinderName(state.activeGrinder, env.equipmentState.value.preferredGrinder)
    }

    fun getActiveLearnedProfile(state: BrewStopwatchState = env.stopwatchState.value): LearnedGrinderProfile? {
        val key = GrindTimeLearner.resolveGrinderKey(state.activeGrinder, env.equipmentState.value.preferredGrinder)
        val learned = learnedGrinderProfiles.value[key]
        val ug = userGrinders.value.firstOrNull { it.grinderKey == key }
        return GrinderProfileSyncHelper.buildMergedLearnedProfile(key, learned, ug)
    }

    fun updateStopwatchShotContext(grinder: String, coffeeKey: String, coffeeName: String) {
        env.stopwatchState.update { st ->
            if (st.activeGrinder == grinder && st.activeCoffeeKey == coffeeKey && st.activeCoffeeName == coffeeName) {
                st
            } else {
                st.copy(
                    activeGrinder = grinder.trim(),
                    activeCoffeeKey = coffeeKey.trim(),
                    activeCoffeeName = coffeeName.trim()
                )
            }
        }
    }

    fun applySuggestedGrind(suggestedGrind: Double) {
        val formatted = GrindTimeLearner.formatCompactDecimal(suggestedGrind, 2)
        env.stopwatchState.update { it.copy(espressoGrindSize = formatted) }
    }

    fun resetGrinderLearning(grinderName: String) {
        val key = GrindTimeLearner.resolveGrinderKey(grinderName, env.equipmentState.value.preferredGrinder)
        env.scope.launch(Dispatchers.IO) {
            shotHistoryMutex.withLock {
                env.database.grinderLearningDao().deleteByKey(key)
            }
            env.executeFirebaseSync { uid ->
                env.firestoreRepo?.deleteGrinderProfile(uid, key)
            }
        }
    }

    fun toggleStopwatchDoseLocked() {
        val next = !env.stopwatchState.value.isDoseLocked
        env.prefs.edit().putBoolean("espresso_dose_locked", next).apply()
        env.stopwatchState.update { it.copy(isDoseLocked = next) }
    }

    private fun EspressoShotRecord.toLearnerShot(): LearnerShot = LearnerShot(
        grindSetting = GrindTimeLearner.parseNumber(grindSize),
        timeSec = totalMs / 1000.0,
        doseGrams = GrindTimeLearner.parseNumber(doseGrams),
        yieldGrams = GrindTimeLearner.parseNumber(yieldGrams.ifBlank { targetYieldGrams }),
        targetTimeSec = GrindTimeLearner.parseNumber(targetTimeSec),
        timestamp = timestamp,
        coffeeKey = coffeeKey,
        grinder = grinder,
        coffeeOrigin = coffeeOrigin,
        excludedFromLearning = excludedFromLearning,
        coffeeName = coffeeName,
        coffeeVariety = coffeeVariety,
        coffeeProcess = coffeeProcess
    )

    private fun EspressoShotRecord.toEntity(explicitId: Long = id.coerceAtLeast(0L)): EspressoShotHistoryEntity =
        EspressoShotHistoryEntity(
            id = explicitId,
            shotNumber = shotNumber,
            totalMs = totalMs,
            firstDripMs = firstDripMs,
            doseGrams = doseGrams,
            targetYieldGrams = targetYieldGrams,
            actualYieldGrams = yieldGrams,
            grindSize = grindSize,
            ratio = ratio,
            targetTimeSec = targetTimeSec,
            waterPpm = waterPpm,
            grinder = grinder,
            coffeeKey = coffeeKey,
            coffeeName = coffeeName,
            coffeeOrigin = coffeeOrigin,
            coffeeVariety = coffeeVariety,
            coffeeProcess = coffeeProcess,
            timestamp = timestamp,
            excludedFromLearning = excludedFromLearning
        )

    private suspend fun recomputeAndPersistGrinderProfile(
        grinderName: String,
        coffeeKeyHint: String = "",
        nowMs: Long = System.currentTimeMillis(),
        targetShot: LearnerShot? = null
    ) {
        val defaultGrinder = env.equipmentState.value.preferredGrinder
        val resolvedGrinder = GrindTimeLearner.resolveGrinderName(grinderName, defaultGrinder)
        val grinderKey = GrindTimeLearner.normalizeKey(resolvedGrinder)
        val recentEntities = shotHistoryRepository.getRecentShots().reversed()
        val learnerShots = recentEntities.map { it.toLearnerShot() }
        val userGrinder = env.database.userGrinderDao().getByKey(grinderKey)
        val existingLearning = env.database.grinderLearningDao().getByKey(grinderKey)
        val existingMerged = GrinderProfileSyncHelper.buildMergedLearnedProfile(
            grinderKey = grinderKey,
            learned = existingLearning?.toDomain(),
            userGrinder = userGrinder
        )
        val configuredStep = userGrinder?.stepSize?.takeIf { it > 0.0 }
            ?: existingMerged?.grindStep?.takeIf { it > 0.0 }
            ?: 0.0
        val updatedProfile = GrindTimeLearner.learnFromHistory(
            existingProfile = existingMerged?.copy(baseSecondsPerGrindUnit = null, baseSampleCount = 0),
            historyShots = learnerShots,
            defaultGrinder = defaultGrinder,
            targetCoffeeKey = coffeeKeyHint,
            targetGrinder = resolvedGrinder,
            nowMs = nowMs,
            grindStep = configuredStep,
            targetShot = targetShot
        )
        if (updatedProfile == null || updatedProfile.secondsPerGrindUnit == null) {
            if (userGrinder != null) {
                val clearedLearning = GrinderLearningEntity(
                    grinderKey = grinderKey,
                    grinderName = userGrinder.name.ifBlank { resolvedGrinder },
                    secondsPerGrindUnit = null,
                    sampleCount = 0,
                    grindStep = userGrinder.stepSize,
                    minGrind = userGrinder.minGrind,
                    lastUpdated = nowMs,
                    linesBetweenWholeNumbers = userGrinder.linesBetweenWholeNumbers,
                    numbersPerTurn = userGrinder.totalWheelSteps,
                    maxGrind = userGrinder.maxGrind,
                    directionOverride = userGrinder.directionOverride
                )
                env.database.grinderLearningDao().upsert(clearedLearning)
                env.executeFirebaseSync { uid ->
                    env.firestoreRepo?.saveGrinderProfile(uid, clearedLearning)
                }
            } else {
                env.database.grinderLearningDao().deleteByKey(grinderKey)
                env.executeFirebaseSync { uid ->
                    env.firestoreRepo?.deleteGrinderProfile(uid, grinderKey)
                }
            }
        } else {
            val entity = updatedProfile.toEntity()
            env.database.grinderLearningDao().upsert(entity)
            env.executeFirebaseSync { uid ->
                env.firestoreRepo?.saveGrinderProfile(uid, entity)
            }
        }
    }

    fun recordEspressoShot() {
        val elapsed = ticker.currentElapsedStopwatchMs()
        if (elapsed <= 0L) return
        if (env.stopwatchState.value.isRunning) {
            ticker.toggleStopwatchRunning()
        }
        val stateSnapshot = env.stopwatchState.value
        val targetYield = stateSnapshot.espressoYieldGrams.trim()
        val actualYield = stateSnapshot.espressoActualYieldGrams.trim()
        val effectiveYield = actualYield.ifBlank { targetYield }
        val dose = stateSnapshot.doseGrams.trim()
        val grind = stateSnapshot.espressoGrindSize.trim()
        val ratio = CoffeeMatchingUtils.formatBrewRatio(dose, effectiveYield).orEmpty()
        val now = System.currentTimeMillis()
        val nextNumber = (stateSnapshot.espressoShots.maxOfOrNull { it.shotNumber } ?: 0) + 1
        val targetTime = stateSnapshot.espressoTargetTimeSec.trim()
        val ppm = WaterPpmHelper.normalizeForStorage(stateSnapshot.waterPpm)
        val defaultGrinder = env.equipmentState.value.preferredGrinder
        val resolvedGrinder = GrindTimeLearner.resolveGrinderName(stateSnapshot.activeGrinder, defaultGrinder)
        val shotCoffeeKey = stateSnapshot.activeCoffeeKey.trim()
        val shotCoffeeName = stateSnapshot.activeCoffeeName.trim()
        val shotCoffeeOrigin = stateSnapshot.espressoOrigin.trim()
        val shotCoffeeVariety = stateSnapshot.espressoVariety.trim()
        val shotCoffeeProcess = stateSnapshot.espressoProcess.trim()

        val immediateRecord = EspressoShotRecord(
            shotNumber = nextNumber,
            totalMs = elapsed,
            firstDripMs = stateSnapshot.espressoFirstDripMs,
            doseGrams = dose,
            yieldGrams = effectiveYield,
            grindSize = grind,
            targetYieldGrams = targetYield,
            ratio = ratio,
            targetTimeSec = targetTime,
            waterPpm = ppm,
            grinder = resolvedGrinder,
            coffeeKey = shotCoffeeKey,
            coffeeName = shotCoffeeName,
            coffeeOrigin = shotCoffeeOrigin,
            timestamp = now,
            coffeeVariety = shotCoffeeVariety,
            coffeeProcess = shotCoffeeProcess
        )
        env.stopwatchState.update { state ->
            val updatedList = (listOf(immediateRecord) + state.espressoShots)
                .take(EspressoShotHistoryRepository.MAX_SHOT_HISTORY_COUNT)
            state.copy(elapsedMs = elapsed, espressoShots = updatedList)
        }

        val genAtCapture = shotHistoryResetGen.get()
        env.scope.launch(Dispatchers.IO) {
            shotHistoryMutex.withLock {
                if (shotHistoryResetGen.get() != genAtCapture) return@withLock
                val insertedId = shotHistoryRepository.recordShot(
                    EspressoShotHistoryEntity(
                        shotNumber = nextNumber,
                        totalMs = elapsed,
                        firstDripMs = stateSnapshot.espressoFirstDripMs,
                        doseGrams = dose,
                        targetYieldGrams = targetYield,
                        actualYieldGrams = actualYield,
                        grindSize = grind,
                        ratio = ratio,
                        targetTimeSec = targetTime,
                        waterPpm = ppm,
                        grinder = resolvedGrinder,
                        coffeeKey = shotCoffeeKey,
                        coffeeName = shotCoffeeName,
                        coffeeOrigin = shotCoffeeOrigin,
                        coffeeVariety = shotCoffeeVariety,
                        coffeeProcess = shotCoffeeProcess,
                        timestamp = now
                    ),
                    maxCount = EspressoShotHistoryRepository.MAX_SHOT_HISTORY_COUNT
                )
                env.stopwatchState.update { st ->
                    st.copy(
                        espressoShots = st.espressoShots.map { rec ->
                            if (rec.id == 0L && rec.shotNumber == nextNumber && rec.timestamp == now) {
                                rec.copy(id = insertedId)
                            } else rec
                        }
                    )
                }
                recomputeAndPersistGrinderProfile(
                    grinderName = resolvedGrinder,
                    coffeeKeyHint = shotCoffeeKey,
                    nowMs = now,
                    targetShot = immediateRecord.toLearnerShot()
                )
            }
        }
    }

    fun editEspressoShot(updatedShot: EspressoShotRecord) {
        val recomputedRatio = CoffeeMatchingUtils.formatBrewRatio(
            updatedShot.doseGrams,
            updatedShot.yieldGrams.ifBlank { updatedShot.targetYieldGrams }
        ).orEmpty()
        val normalized = updatedShot.copy(
            ratio = recomputedRatio,
            targetYieldGrams = updatedShot.targetYieldGrams
        )
        fun matchesShot(candidate: EspressoShotRecord): Boolean {
            return (normalized.id > 0L && candidate.id == normalized.id) ||
                (candidate.shotNumber == normalized.shotNumber && candidate.timestamp == normalized.timestamp)
        }
        val prevShot = (env.stopwatchState.value.espressoShots + env.stopwatchState.value.shotHistory)
            .firstOrNull { matchesShot(it) }
        val prevGrinder = prevShot?.grinder

        env.stopwatchState.update { st ->
            val latestSessionShot = st.espressoShots.firstOrNull()
            val shouldSyncActiveStopwatch = !st.isRunning &&
                latestSessionShot != null &&
                matchesShot(latestSessionShot) &&
                prevShot != null &&
                (st.elapsedMs == prevShot.totalMs || st.elapsedMs == 0L)
            if (shouldSyncActiveStopwatch) {
                ticker.setEspressoAccumulatedMs(normalized.totalMs)
            }
            st.copy(
                espressoShots = st.espressoShots.map { if (matchesShot(it)) normalized else it },
                shotHistory = st.shotHistory.map { if (matchesShot(it)) normalized else it },
                elapsedMs = if (shouldSyncActiveStopwatch) normalized.totalMs else st.elapsedMs,
                espressoFirstDripMs = if (shouldSyncActiveStopwatch) normalized.firstDripMs else st.espressoFirstDripMs,
                espressoGrindSize = if (shouldSyncActiveStopwatch) normalized.grindSize else st.espressoGrindSize,
                espressoTargetTimeSec = if (shouldSyncActiveStopwatch && normalized.targetTimeSec.isNotBlank()) {
                    normalized.targetTimeSec
                } else st.espressoTargetTimeSec,
                doseGrams = if (shouldSyncActiveStopwatch && normalized.doseGrams.isNotBlank()) {
                    normalized.doseGrams
                } else st.doseGrams,
                espressoYieldGrams = if (shouldSyncActiveStopwatch && normalized.targetYieldGrams.isNotBlank()) {
                    normalized.targetYieldGrams
                } else st.espressoYieldGrams,
                espressoActualYieldGrams = if (shouldSyncActiveStopwatch) normalized.yieldGrams else st.espressoActualYieldGrams,
                activeCoffeeKey = if (shouldSyncActiveStopwatch) normalized.coffeeKey else st.activeCoffeeKey,
                activeCoffeeName = if (shouldSyncActiveStopwatch) normalized.coffeeName else st.activeCoffeeName,
                espressoOrigin = if (shouldSyncActiveStopwatch) normalized.coffeeOrigin else st.espressoOrigin,
                espressoVariety = if (shouldSyncActiveStopwatch) normalized.coffeeVariety else st.espressoVariety,
                espressoProcess = if (shouldSyncActiveStopwatch) normalized.coffeeProcess else st.espressoProcess
            )
        }
        val genAtCapture = shotHistoryResetGen.get()
        env.scope.launch(Dispatchers.IO) {
            shotHistoryMutex.withLock {
                if (shotHistoryResetGen.get() != genAtCapture) return@withLock
                val targetId = if (normalized.id > 0L) {
                    normalized.id
                } else {
                    shotHistoryRepository.getRecentShots().firstOrNull { matchesShot(it) }?.id ?: 0L
                }
                if (targetId > 0L) {
                    shotHistoryRepository.updateShot(normalized.copy(id = targetId).toEntity(targetId))
                }
                val now = System.currentTimeMillis()
                recomputeAndPersistGrinderProfile(
                    grinderName = normalized.grinder,
                    coffeeKeyHint = normalized.coffeeKey,
                    nowMs = now,
                    targetShot = normalized.toLearnerShot()
                )
                if (!prevGrinder.isNullOrBlank() &&
                    GrindTimeLearner.normalizeKey(prevGrinder) != GrindTimeLearner.normalizeKey(normalized.grinder)
                ) {
                    recomputeAndPersistGrinderProfile(grinderName = prevGrinder, nowMs = now)
                }
            }
        }
    }

    fun deleteEspressoShot(shotId: Long, fallbackShotNumber: Int = -1) {
        val stateSnapshot = env.stopwatchState.value
        val targetShot = stateSnapshot.espressoShots.firstOrNull {
            (shotId > 0L && it.id == shotId) || (shotId <= 0L && it.shotNumber == fallbackShotNumber)
        } ?: stateSnapshot.shotHistory.firstOrNull {
            (shotId > 0L && it.id == shotId) || (shotId <= 0L && it.shotNumber == fallbackShotNumber)
        }
        val wasInSession = stateSnapshot.espressoShots.any {
            (shotId > 0L && it.id == shotId) || (shotId <= 0L && it.shotNumber == fallbackShotNumber)
        }

        env.stopwatchState.update { st ->
            st.copy(
                espressoShots = st.espressoShots.filterNot {
                    (shotId > 0L && it.id == shotId) || (shotId <= 0L && it.shotNumber == fallbackShotNumber)
                },
                shotHistory = st.shotHistory.filterNot {
                    (shotId > 0L && it.id == shotId) || (shotId <= 0L && it.shotNumber == fallbackShotNumber)
                }
            )
        }
        if (targetShot != null) {
            env.stopwatchFeedback.tryEmit(
                StopwatchSaveFeedback.ShotDeleted(shot = targetShot, restoreToSessionLog = wasInSession)
            )
        }

        val genAtCapture = shotHistoryResetGen.get()
        env.scope.launch(Dispatchers.IO) {
            shotHistoryMutex.withLock {
                if (shotHistoryResetGen.get() != genAtCapture) return@withLock
                val deleted = shotHistoryRepository.deleteShot(shotId, fallbackShotNumber)
                val affectedGrinder = deleted?.grinder ?: targetShot?.grinder ?: stateSnapshot.activeGrinder
                val affectedCoffee = deleted?.coffeeKey ?: targetShot?.coffeeKey ?: stateSnapshot.activeCoffeeKey
                recomputeAndPersistGrinderProfile(grinderName = affectedGrinder, coffeeKeyHint = affectedCoffee)
            }
        }
    }

    fun undoDeleteEspressoShot(shot: EspressoShotRecord, restoreToSessionLog: Boolean) {
        if (restoreToSessionLog) {
            env.stopwatchState.update { st ->
                val alreadyExists = st.espressoShots.any {
                    it.shotNumber == shot.shotNumber && it.timestamp == shot.timestamp
                }
                if (alreadyExists) st else {
                    st.copy(espressoShots = (listOf(shot) + st.espressoShots).sortedByDescending { it.timestamp })
                }
            }
        }
        val genAtCapture = shotHistoryResetGen.get()
        env.scope.launch(Dispatchers.IO) {
            shotHistoryMutex.withLock {
                if (shotHistoryResetGen.get() != genAtCapture) return@withLock
                val insertedId = shotHistoryRepository.recordShot(
                    shot.toEntity(explicitId = 0L),
                    maxCount = EspressoShotHistoryRepository.MAX_SHOT_HISTORY_COUNT
                )
                if (restoreToSessionLog) {
                    env.stopwatchState.update { st ->
                        st.copy(
                            espressoShots = st.espressoShots.map { rec ->
                                if (rec.shotNumber == shot.shotNumber && rec.timestamp == shot.timestamp) {
                                    rec.copy(id = insertedId)
                                } else rec
                            }
                        )
                    }
                }
                recomputeAndPersistGrinderProfile(grinderName = shot.grinder, coffeeKeyHint = shot.coffeeKey)
            }
        }
    }

    fun resetEspressoShots() {
        env.stopwatchState.update { it.copy(espressoShots = emptyList()) }
    }

    fun clearEspressoShotHistory() {
        shotHistoryResetGen.incrementAndGet()
        env.stopwatchState.update { it.copy(espressoShots = emptyList(), shotHistory = emptyList()) }
        env.scope.launch(Dispatchers.IO) {
            shotHistoryMutex.withLock {
                val oldProfiles = env.database.grinderLearningDao().getAllList()
                shotHistoryRepository.clearHistory()
                env.database.grinderLearningDao().deleteAll()
                env.executeFirebaseSync { uid ->
                    oldProfiles.forEach { prof ->
                        env.firestoreRepo?.deleteGrinderProfile(uid, prof.grinderKey)
                    }
                }
            }
        }
    }

    fun loadStopwatchFromShotHistory(shot: EspressoShotRecord) {
        val loadedTotalMs = shot.totalMs.coerceAtLeast(0L)
        ticker.resetAnchorsForLoadedShot(loadedTotalMs)
        val targetYieldToFill = shot.yieldGrams.trim().ifBlank { shot.targetYieldGrams.trim() }
        val targetTimeToFill = shot.targetTimeSec.trim().ifBlank {
            ((loadedTotalMs + 500L) / 1000L).toInt().coerceAtLeast(1).toString()
        }
        env.stopwatchState.update { st ->
            st.copy(
                mode = BrewStopwatchMode.ESPRESSO,
                brewType = StopwatchBrewType.ESPRESSO,
                isRunning = false,
                elapsedMs = loadedTotalMs,
                espressoFirstDripMs = shot.firstDripMs,
                doseGrams = shot.doseGrams.trim().ifBlank { st.doseGrams },
                espressoYieldGrams = targetYieldToFill.ifBlank { st.espressoYieldGrams },
                espressoActualYieldGrams = "",
                espressoGrindSize = shot.grindSize.trim(),
                espressoTargetTimeSec = targetTimeToFill,
                waterPpm = shot.waterPpm.trim(),
                activeGrinder = shot.grinder.ifBlank { st.activeGrinder },
                activeCoffeeKey = shot.coffeeKey.ifBlank { st.activeCoffeeKey },
                activeCoffeeName = shot.coffeeName.ifBlank { st.activeCoffeeName },
                espressoOrigin = shot.coffeeOrigin.trim(),
                espressoVariety = shot.coffeeVariety.trim(),
                espressoProcess = shot.coffeeProcess.trim()
            )
        }
    }
}
