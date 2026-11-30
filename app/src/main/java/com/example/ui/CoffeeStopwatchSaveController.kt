package com.example.ui

import com.example.data.local.dao.AtomicStopwatchSaveResult
import com.example.data.local.entity.BrewPourStageRecord
import com.example.data.local.entity.BrewRecipeCodec
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RECIPE_TYPE_BREW
import com.example.data.local.entity.RECIPE_TYPE_ESPRESSO
import com.example.data.local.entity.RecipeEntity
import com.example.util.WaterPpmHelper
import kotlinx.coroutines.launch
import java.util.UUID

internal class CoffeeStopwatchSaveController(
    private val env: CoffeeVmEnv,
    private val getElapsedMs: () -> Long
) {
    private fun toBrewPourStageRecords(state: BrewStopwatchState): List<BrewPourStageRecord> {
        val isSnap = state.brewType == StopwatchBrewType.SNAP
        return state.preparedPours.mapIndexed { idx, stage ->
            val sec = ((stage.elapsedMs + 500L) / 1000L).toInt().coerceAtLeast(0)
            val betweenWaitSec = if (idx < state.preparedPours.lastIndex) {
                stage.waitSec.coerceIn(0, 600)
            } else 0
            BrewPourStageRecord(
                stepNumber = stage.stepNumber,
                label = stage.label,
                waterMl = stage.targetWaterMl.trim(),
                timeSec = sec,
                snaps = if (isSnap && stage.snapCount > 0) stage.snapCount.coerceIn(0, 6) else null,
                waitSec = betweenWaitSec
            )
        }
    }

    private fun buildRecipeEntityFromStopwatch(
        coffeeId: String,
        state: BrewStopwatchState,
        totalSec: Int,
        grinder: String,
        machine: String,
        waterTemp: String
    ): RecipeEntity {
        if (!state.brewType.isEspresso) {
            val stageRecords = toBrewPourStageRecords(state)
            val summedTimeSec = BrewRecipeCodec.sumPourTimeSeconds(stageRecords).let { if (it > 0) it else totalSec }
            val targetWaterStr = state.targetWaterSumMl.takeIf { it > 0 }?.toString()
                ?: state.targetWaterGrams.trim()
            val yieldOut = state.brewActualYieldMl.trim().ifBlank { targetWaterStr }
            return RecipeEntity(
                id = "r_${UUID.randomUUID()}",
                coffeeId = coffeeId,
                grinder = grinder.trim(),
                grinderType = "Original",
                grinderUpgrade = "",
                machine = machine.trim(),
                dose = state.doseGrams.trim(),
                yieldMl = yieldOut,
                time = "${summedTimeSec}s",
                grindSetting = "",
                waterTemp = waterTemp.trim(),
                roast = "Filter",
                notes = "",
                recipeType = RECIPE_TYPE_BREW,
                brewMethod = state.brewType.displayName,
                targetWaterMl = targetWaterStr,
                pourStagesJson = BrewRecipeCodec.encodePourStages(stageRecords),
                waterPpm = WaterPpmHelper.normalizeForStorage(state.waterPpm)
            )
        }

        val yieldOut = state.espressoActualYieldGrams.trim().ifBlank { state.espressoYieldGrams.trim() }
        return RecipeEntity(
            id = "r_${UUID.randomUUID()}",
            coffeeId = coffeeId,
            grinder = grinder.trim(),
            grinderType = "Original",
            grinderUpgrade = "",
            machine = machine.trim(),
            dose = state.doseGrams.trim(),
            yieldMl = yieldOut,
            time = "${totalSec}s",
            grindSetting = state.espressoGrindSize.trim(),
            waterTemp = waterTemp.trim(),
            roast = "Espresso",
            notes = "",
            recipeType = RECIPE_TYPE_ESPRESSO,
            waterPpm = WaterPpmHelper.normalizeForStorage(state.waterPpm)
        )
    }

    fun applyStopwatchToRecipe(coffeeId: String, recipeId: String) {
        if (env.isSavingStopwatch.value) return
        val stateSnapshot = env.stopwatchState.value
        val elapsed = getElapsedMs()
        val totalSec = ((elapsed + 500L) / 1000L).toInt().coerceAtLeast(0)
        if (totalSec <= 0) return

        env.isSavingStopwatch.value = true
        env.scope.launch {
            env.saveState.value = "saving…"
            if (recipeId.isNotBlank()) {
                synchronized(env.dirtyRecipeIds) { env.dirtyRecipeIds.add(recipeId) }
            }
            try {
                if (!stateSnapshot.brewType.isEspresso) {
                    applyBrewStopwatchUpdate(coffeeId, recipeId, stateSnapshot, totalSec)
                } else {
                    applyEspressoStopwatchUpdate(coffeeId, recipeId, stateSnapshot, totalSec)
                }
                env.saveState.value = "saved"
            } catch (_: Exception) {
                env.saveState.value = "error"
                env.stopwatchFeedback.tryEmit(StopwatchSaveFeedback.InfoMessage("Failed to save recipe"))
            } finally {
                if (recipeId.isNotBlank()) {
                    synchronized(env.dirtyRecipeIds) { env.dirtyRecipeIds.remove(recipeId) }
                }
                env.isSavingStopwatch.value = false
            }
        }
    }

    private suspend fun applyBrewStopwatchUpdate(
        coffeeId: String,
        recipeId: String,
        stateSnapshot: BrewStopwatchState,
        totalSec: Int
    ) {
        val stageRecords = toBrewPourStageRecords(stateSnapshot)
        val summedTimeSec = BrewRecipeCodec.sumPourTimeSeconds(stageRecords).let { if (it > 0) it else totalSec }
        val targetWaterStr = stateSnapshot.targetWaterSumMl.takeIf { it > 0 }?.toString()
            ?: stateSnapshot.targetWaterGrams.trim()
        val yieldOut = stateSnapshot.brewActualYieldMl.trim().ifBlank { targetWaterStr }
        val pourJson = BrewRecipeCodec.encodePourStages(stageRecords)

        val existing = recipeId.takeIf { it.isNotBlank() }?.let { env.database.coffeeDao().getRecipeById(it) }
        if (existing != null) {
            val normalizedPpm = WaterPpmHelper.normalizeForStorage(stateSnapshot.waterPpm)
            val updatedBrew = existing.copy(
                recipeType = RECIPE_TYPE_BREW,
                brewMethod = stateSnapshot.brewType.displayName,
                dose = stateSnapshot.doseGrams.trim().ifBlank { existing.dose },
                targetWaterMl = targetWaterStr.ifBlank { existing.targetWaterMl },
                yieldMl = yieldOut.ifBlank { existing.yieldMl },
                time = "${summedTimeSec}s",
                pourStagesJson = pourJson,
                waterPpm = normalizedPpm.ifBlank { existing.waterPpm }
            )
            env.repository.updateRecipe(updatedBrew)
            env.cachedRemoteRecipes = env.cachedRemoteRecipes?.map { r ->
                if (r.id == existing.id) updatedBrew else r
            }
            env.executeFirebaseSync { uid ->
                val coffee = env.database.coffeeDao().getCoffeeById(existing.coffeeId)?.coffee
                env.firestoreRepo?.saveRecipe(uid, updatedBrew, coffee, env.currentAuthorName)
            }
            env.stopwatchFeedback.tryEmit(
                StopwatchSaveFeedback.InfoMessage("Updated recipe (${summedTimeSec}s)", existing.coffeeId)
            )
        } else {
            val newBrewTemplate = buildRecipeEntityFromStopwatch(
                coffeeId = coffeeId,
                state = stateSnapshot,
                totalSec = summedTimeSec,
                grinder = "",
                machine = "",
                waterTemp = ""
            )
            val created = env.repository.createRecipe(coffeeId, newBrewTemplate)
            env.executeFirebaseSync { uid ->
                val coffee = env.database.coffeeDao().getCoffeeById(coffeeId)?.coffee
                env.firestoreRepo?.saveRecipe(uid, created, coffee, env.currentAuthorName)
            }
            env.stopwatchFeedback.tryEmit(
                StopwatchSaveFeedback.InfoMessage("Added new Brew recipe (${summedTimeSec}s)", coffeeId)
            )
        }
    }

    private suspend fun applyEspressoStopwatchUpdate(
        coffeeId: String,
        recipeId: String,
        stateSnapshot: BrewStopwatchState,
        totalSec: Int
    ) {
        val formattedTime = "${totalSec}s"
        val existing = recipeId.takeIf { it.isNotBlank() }?.let { env.database.coffeeDao().getRecipeById(it) }
        if (existing != null) {
            val yieldOut = stateSnapshot.espressoActualYieldGrams.trim().ifBlank { stateSnapshot.espressoYieldGrams.trim() }
            val normalizedPpm = WaterPpmHelper.normalizeForStorage(stateSnapshot.waterPpm)
            val updatedEspresso = existing.copy(
                dose = stateSnapshot.doseGrams.trim().ifBlank { existing.dose },
                yieldMl = yieldOut.ifBlank { existing.yieldMl },
                time = formattedTime,
                grindSetting = stateSnapshot.espressoGrindSize.trim().ifBlank { existing.grindSetting },
                waterPpm = normalizedPpm.ifBlank { existing.waterPpm }
            )
            env.repository.updateRecipe(updatedEspresso)
            env.cachedRemoteRecipes = env.cachedRemoteRecipes?.map { r ->
                if (r.id == recipeId) updatedEspresso else r
            }
            env.executeFirebaseSync { uid ->
                val coffee = env.database.coffeeDao().getCoffeeById(existing.coffeeId)?.coffee
                env.firestoreRepo?.saveRecipe(uid, updatedEspresso, coffee, env.currentAuthorName)
            }
            env.stopwatchFeedback.tryEmit(
                StopwatchSaveFeedback.InfoMessage("Updated recipe (${totalSec}s)", existing.coffeeId)
            )
        } else {
            val newEspressoTemplate = buildRecipeEntityFromStopwatch(
                coffeeId = coffeeId,
                state = stateSnapshot,
                totalSec = totalSec,
                grinder = "",
                machine = "",
                waterTemp = ""
            )
            val created = env.repository.createRecipe(coffeeId, newEspressoTemplate)
            env.executeFirebaseSync { uid ->
                val coffee = env.database.coffeeDao().getCoffeeById(coffeeId)?.coffee
                env.firestoreRepo?.saveRecipe(uid, created, coffee, env.currentAuthorName)
            }
            env.stopwatchFeedback.tryEmit(
                StopwatchSaveFeedback.InfoMessage("Added new Espresso recipe (${totalSec}s)", coffeeId)
            )
        }
    }

    fun saveStopwatchAsNewRecipe(
        coffeeId: String,
        grinder: String = "",
        machine: String = "",
        waterTemp: String = "",
        originCountry: String = "",
        originZone: String = "",
        process: String = "",
        variety: String = "",
        matchedFromExistingPrompt: Boolean = false
    ) {
        if (env.isSavingStopwatch.value) return
        val stateSnapshot = env.stopwatchState.value
        val elapsed = getElapsedMs()
        val totalSec = ((elapsed + 500L) / 1000L).toInt().coerceAtLeast(0)
        if (totalSec <= 0) return
        env.rememberEquipmentUsed(grinder, machine)

        val template = buildRecipeEntityFromStopwatch(
            coffeeId = coffeeId,
            state = stateSnapshot,
            totalSec = totalSec,
            grinder = grinder,
            machine = machine,
            waterTemp = waterTemp
        )
        env.isSavingStopwatch.value = true
        env.scope.launch {
            env.saveState.value = "saving…"
            try {
                when (val outcome = env.repository.saveStopwatchRecipeToExistingCoffee(
                    coffeeId = coffeeId,
                    recipe = template,
                    originCountry = originCountry,
                    originZone = originZone,
                    process = process,
                    variety = variety
                )) {
                    is AtomicStopwatchSaveResult.AddedRecipeToExistingCoffee -> {
                        env.executeFirebaseSync { uid ->
                            if (outcome.coffeeAfter != outcome.coffeeBefore) {
                                env.firestoreRepo?.saveCoffee(uid, outcome.coffeeAfter)
                            }
                            env.firestoreRepo?.saveRecipe(uid, outcome.addedRecipe, outcome.coffeeAfter, env.currentAuthorName)
                        }
                        val msg = if (matchedFromExistingPrompt) {
                            "Coffee already in your log: added a new recipe"
                        } else {
                            "Added new ${totalSec}s recipe to ${outcome.coffeeAfter.name}"
                        }
                        env.stopwatchFeedback.tryEmit(
                            StopwatchSaveFeedback.AddedRecipeToExistingCoffee(
                                message = msg,
                                coffeeId = outcome.coffeeAfter.id,
                                addedRecipeId = outcome.addedRecipe.id,
                                coffeeBefore = outcome.coffeeBefore
                            )
                        )
                        env.saveState.value = "saved"
                    }
                    is AtomicStopwatchSaveResult.DuplicateRecipeSkipped -> {
                        env.stopwatchFeedback.tryEmit(
                            StopwatchSaveFeedback.InfoMessage("Same recipe already saved", outcome.coffee.id)
                        )
                        env.saveState.value = "saved"
                    }
                    else -> {
                        env.saveState.value = "error"
                    }
                }
            } catch (_: Exception) {
                env.saveState.value = "error"
                env.stopwatchFeedback.tryEmit(StopwatchSaveFeedback.InfoMessage("Failed to save recipe"))
            } finally {
                env.isSavingStopwatch.value = false
            }
        }
    }

    fun saveStopwatchAsNewCoffeeWithRecipe(
        roaster: String,
        coffeeName: String,
        originCountry: String = "",
        originZone: String = "",
        process: String = "",
        variety: String = "",
        grinder: String = "",
        machine: String = "",
        waterTemp: String = ""
    ) {
        if (env.isSavingStopwatch.value) return
        val cleanName = coffeeName.trim()
        if (cleanName.isBlank()) return
        val stateSnapshot = env.stopwatchState.value
        val elapsed = getElapsedMs()
        val totalSec = ((elapsed + 500L) / 1000L).toInt().coerceAtLeast(0)
        if (totalSec <= 0) return
        env.rememberEquipmentUsed(grinder, machine)

        val template = buildRecipeEntityFromStopwatch(
            coffeeId = "",
            state = stateSnapshot,
            totalSec = totalSec,
            grinder = grinder,
            machine = machine,
            waterTemp = waterTemp
        )
        env.isSavingStopwatch.value = true
        env.scope.launch {
            env.saveState.value = "saving…"
            try {
                when (val outcome = env.repository.saveStopwatchCoffeeOrAddRecipe(
                    roaster = roaster,
                    name = cleanName,
                    originCountry = originCountry,
                    originZone = originZone,
                    process = process,
                    variety = variety,
                    recipe = template
                )) {
                    is AtomicStopwatchSaveResult.CreatedNewCoffee -> {
                        env.executeFirebaseSync { uid ->
                            env.firestoreRepo?.saveCoffee(uid, outcome.coffee)
                            env.firestoreRepo?.saveRecipe(uid, outcome.addedRecipe, outcome.coffee, env.currentAuthorName)
                            if (originCountry.isNotBlank() && originZone.isNotBlank()) {
                                env.repository.addCustomRegion(originCountry.trim(), originZone.trim())?.let { reg ->
                                    env.firestoreRepo?.saveCustomRegion(uid, reg)
                                }
                            }
                        }
                        env.stopwatchFeedback.tryEmit(
                            StopwatchSaveFeedback.InfoMessage(
                                message = "Saved ${outcome.coffee.name} with ${totalSec}s recipe",
                                coffeeId = outcome.coffee.id
                            )
                        )
                        env.saveState.value = "saved"
                    }
                    is AtomicStopwatchSaveResult.AddedRecipeToExistingCoffee -> {
                        env.executeFirebaseSync { uid ->
                            if (outcome.coffeeAfter != outcome.coffeeBefore) {
                                env.firestoreRepo?.saveCoffee(uid, outcome.coffeeAfter)
                            }
                            env.firestoreRepo?.saveRecipe(uid, outcome.addedRecipe, outcome.coffeeAfter, env.currentAuthorName)
                        }
                        env.stopwatchFeedback.tryEmit(
                            StopwatchSaveFeedback.AddedRecipeToExistingCoffee(
                                message = "Coffee already in your log: added a new recipe",
                                coffeeId = outcome.coffeeAfter.id,
                                addedRecipeId = outcome.addedRecipe.id,
                                coffeeBefore = outcome.coffeeBefore
                            )
                        )
                        env.saveState.value = "saved"
                    }
                    is AtomicStopwatchSaveResult.DuplicateRecipeSkipped -> {
                        env.stopwatchFeedback.tryEmit(
                            StopwatchSaveFeedback.InfoMessage("Same recipe already saved", outcome.coffee.id)
                        )
                        env.saveState.value = "saved"
                    }
                }
            } catch (_: Exception) {
                env.saveState.value = "error"
                env.stopwatchFeedback.tryEmit(StopwatchSaveFeedback.InfoMessage("Failed to save coffee"))
            } finally {
                env.isSavingStopwatch.value = false
            }
        }
    }

    fun undoAddedStopwatchRecipe(addedRecipeId: String, coffeeBefore: CoffeeEntity) {
        env.scope.launch {
            env.repository.revertAddedStopwatchRecipe(addedRecipeId, coffeeBefore)
            env.executeFirebaseSync { uid ->
                env.firestoreRepo?.deleteRecipe(uid, addedRecipeId)
                env.firestoreRepo?.saveCoffee(uid, coffeeBefore)
            }
        }
    }

    fun openCoffeeFromSnackbar(coffeeId: String) {
        env.searchQuery.value = ""
        env.selectedRoasterFilter.value = "All"
        env.viewMode.value = ViewMode.CARDS
        env.openCoffeeRequest.tryEmit(coffeeId)
    }
}
