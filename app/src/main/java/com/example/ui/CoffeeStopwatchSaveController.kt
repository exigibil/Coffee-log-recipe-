package com.example.ui

import com.example.data.local.dao.AtomicStopwatchSaveResult
import com.example.data.local.entity.BrewPourStageRecord
import com.example.data.local.entity.BrewRecipeCodec
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RECIPE_TYPE_BREW
import com.example.data.local.entity.RECIPE_TYPE_ESPRESSO
import com.example.data.local.entity.RecipeEntity
import com.example.util.TempDisplayUnit
import com.example.util.TempUnitHelper
import com.example.util.WaterPpmGuide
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
        normalizedWaterTemp: String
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
                grindSetting = state.brewGrindSize.trim(),
                waterTemp = normalizedWaterTemp,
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
            waterTemp = normalizedWaterTemp,
            roast = "Espresso",
            notes = "",
            recipeType = RECIPE_TYPE_ESPRESSO,
            waterPpm = WaterPpmHelper.normalizeForStorage(state.waterPpm)
        )
    }

    private fun validateWaterPpmOrError(rawPpm: String): Pair<String, String?> {
        val trimmed = rawPpm.trim()
        if (trimmed.isEmpty()) return "" to null
        val numeric = trimmed.replace(',', '.').toDoubleOrNull()
        if (numeric == null || !numeric.isFinite() || numeric < WaterPpmGuide.MIN_PPM || numeric > WaterPpmGuide.MAX_PPM) {
            return "" to "Water TDS must be between 0 and 1000 ppm"
        }
        return WaterPpmHelper.normalizeForStorage(trimmed) to null
    }

    private fun buildRecipeUpdateChangeSummary(before: RecipeEntity, after: RecipeEntity): String {
        val changes = buildList {
            if (before.dose != after.dose && after.dose.isNotBlank()) add("dose ${after.dose}g")
            if (before.yieldMl != after.yieldMl && after.yieldMl.isNotBlank()) add("yield ${after.yieldMl}")
            if (before.time != after.time && after.time.isNotBlank()) add("time ${after.time}")
            if (before.grindSetting != after.grindSetting && after.grindSetting.isNotBlank()) add("grind ${after.grindSetting}")
            if (before.waterTemp != after.waterTemp) {
                if (after.waterTemp.isNotBlank()) add("temp ${after.waterTemp}") else add("temp cleared")
            }
            if (before.waterPpm != after.waterPpm) {
                if (after.waterPpm.isNotBlank()) add("water ${after.waterPpm} ppm") else add("water ppm cleared")
            }
            if (before.grinder != after.grinder && after.grinder.isNotBlank()) add("grinder ${after.grinder}")
            if (before.machine != after.machine && after.machine.isNotBlank()) add("machine ${after.machine}")
        }
        return if (changes.isEmpty()) "Recipe updated" else "Recipe updated: ${changes.joinToString(", ")}"
    }

    fun applyStopwatchToRecipe(
        coffeeId: String,
        recipeId: String,
        grinder: String? = null,
        machine: String? = null,
        waterTemp: String? = null,
        waterPpm: String? = null
    ) {
        if (env.isSavingStopwatch.value) return
        val stateSnapshot = env.stopwatchState.value
        val elapsed = getElapsedMs()
        val totalSec = ((elapsed + 500L) / 1000L).toInt().coerceAtLeast(0)
        if (totalSec <= 0) {
            env.saveState.value = "error"
            env.stopwatchFeedback.tryEmit(
                StopwatchSaveFeedback.InfoMessage("Run the stopwatch above 0s before updating a recipe", coffeeId.takeIf { it.isNotBlank() })
            )
            return
        }
        if (coffeeId.isBlank() || recipeId.isBlank()) {
            env.saveState.value = "error"
            env.stopwatchFeedback.tryEmit(
                StopwatchSaveFeedback.InfoMessage("Select an existing coffee and recipe to update")
            )
            return
        }

        val normalizedTemp: String? = if (waterTemp != null) {
            val (parsedTemp, tempErr) = TempUnitHelper.parseValidatedBrewTempToCelsiusStorage(waterTemp, TempDisplayUnit.CELSIUS)
            if (tempErr != null) {
                env.saveState.value = "error"
                env.stopwatchFeedback.tryEmit(StopwatchSaveFeedback.InfoMessage(tempErr, coffeeId))
                return
            }
            parsedTemp
        } else null

        val rawPpm = waterPpm ?: stateSnapshot.waterPpm
        val (normalizedPpm, ppmErr) = validateWaterPpmOrError(rawPpm)
        if (ppmErr != null) {
            env.saveState.value = "error"
            env.stopwatchFeedback.tryEmit(StopwatchSaveFeedback.InfoMessage(ppmErr, coffeeId))
            return
        }

        env.isSavingStopwatch.value = true
        env.scope.launch {
            env.saveState.value = "saving…"
            synchronized(env.dirtyRecipeIds) { env.dirtyRecipeIds.add(recipeId) }
            try {
                val existing = env.database.coffeeDao().getRecipeById(recipeId)
                if (existing == null || existing.coffeeId != coffeeId) {
                    env.saveState.value = "error"
                    env.stopwatchFeedback.tryEmit(
                        StopwatchSaveFeedback.InfoMessage(
                            "Selected recipe could not be found for this coffee. No new recipe was created.",
                            coffeeId
                        )
                    )
                    return@launch
                }

                val updated = if (!stateSnapshot.brewType.isEspresso) {
                    val stageRecords = toBrewPourStageRecords(stateSnapshot)
                    val summedTimeSec = BrewRecipeCodec.sumPourTimeSeconds(stageRecords).let { if (it > 0) it else totalSec }
                    val targetWaterStr = stateSnapshot.targetWaterSumMl.takeIf { it > 0 }?.toString()
                        ?: stateSnapshot.targetWaterGrams.trim()
                    val yieldOut = stateSnapshot.brewActualYieldMl.trim().ifBlank { targetWaterStr }
                    val pourJson = BrewRecipeCodec.encodePourStages(stageRecords)
                    existing.copy(
                        recipeType = RECIPE_TYPE_BREW,
                        brewMethod = stateSnapshot.brewType.displayName,
                        dose = stateSnapshot.doseGrams.trim().ifBlank { existing.dose },
                        targetWaterMl = targetWaterStr.ifBlank { existing.targetWaterMl },
                        yieldMl = yieldOut.ifBlank { existing.yieldMl },
                        time = "${summedTimeSec}s",
                        grindSetting = stateSnapshot.brewGrindSize.trim().ifBlank { existing.grindSetting },
                        pourStagesJson = pourJson,
                        grinder = grinder?.trim() ?: existing.grinder,
                        machine = machine?.trim() ?: existing.machine,
                        waterTemp = normalizedTemp ?: existing.waterTemp,
                        waterPpm = if (waterPpm != null) normalizedPpm else normalizedPpm.ifBlank { existing.waterPpm }
                    )
                } else {
                    val yieldOut = stateSnapshot.espressoActualYieldGrams.trim().ifBlank { stateSnapshot.espressoYieldGrams.trim() }
                    existing.copy(
                        dose = stateSnapshot.doseGrams.trim().ifBlank { existing.dose },
                        yieldMl = yieldOut.ifBlank { existing.yieldMl },
                        time = "${totalSec}s",
                        grindSetting = stateSnapshot.espressoGrindSize.trim().ifBlank { existing.grindSetting },
                        grinder = grinder?.trim() ?: existing.grinder,
                        machine = machine?.trim() ?: existing.machine,
                        waterTemp = normalizedTemp ?: existing.waterTemp,
                        waterPpm = if (waterPpm != null) normalizedPpm else normalizedPpm.ifBlank { existing.waterPpm }
                    )
                }

                env.rememberEquipmentUsed(updated.grinder, updated.machine)
                env.repository.updateRecipe(updated)
                env.cachedRemoteRecipes = env.cachedRemoteRecipes?.map { r ->
                    if (r.id == existing.id) updated else r
                }
                env.executeFirebaseSync { uid ->
                    val coffee = env.database.coffeeDao().getCoffeeById(existing.coffeeId)?.coffee
                    val delegate = env.syncDelegateOverride
                    if (delegate != null) {
                        delegate.saveRecipe(uid, updated, coffee, env.currentAuthorName)
                    } else {
                        env.firestoreRepo?.saveRecipe(uid, updated, coffee, env.currentAuthorName)
                    }
                }
                env.stopwatchFeedback.tryEmit(
                    StopwatchSaveFeedback.InfoMessage(buildRecipeUpdateChangeSummary(existing, updated), existing.coffeeId)
                )
                env.saveState.value = "saved"
            } catch (e: Exception) {
                env.saveState.value = "error"
                env.stopwatchFeedback.tryEmit(
                    StopwatchSaveFeedback.InfoMessage("Failed to update recipe: ${e.localizedMessage ?: "unknown error"}", coffeeId)
                )
            } finally {
                synchronized(env.dirtyRecipeIds) { env.dirtyRecipeIds.remove(recipeId) }
                env.isSavingStopwatch.value = false
            }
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
        val (normalizedTemp, tempErr) = TempUnitHelper.parseValidatedBrewTempToCelsiusStorage(waterTemp, TempDisplayUnit.CELSIUS)
        if (tempErr != null) {
            env.saveState.value = "error"
            env.stopwatchFeedback.tryEmit(StopwatchSaveFeedback.InfoMessage(tempErr, coffeeId))
            return
        }
        env.rememberEquipmentUsed(grinder, machine)

        val template = buildRecipeEntityFromStopwatch(
            coffeeId = coffeeId,
            state = stateSnapshot,
            totalSec = totalSec,
            grinder = grinder,
            machine = machine,
            normalizedWaterTemp = normalizedTemp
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
                            val delegate = env.syncDelegateOverride
                            if (outcome.coffeeAfter != outcome.coffeeBefore) {
                                env.firestoreRepo?.saveCoffee(uid, outcome.coffeeAfter)
                            }
                            if (delegate != null) delegate.saveRecipe(uid, outcome.addedRecipe, outcome.coffeeAfter, env.currentAuthorName)
                            else env.firestoreRepo?.saveRecipe(uid, outcome.addedRecipe, outcome.coffeeAfter, env.currentAuthorName)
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
        val (normalizedTemp, tempErr) = TempUnitHelper.parseValidatedBrewTempToCelsiusStorage(waterTemp, TempDisplayUnit.CELSIUS)
        if (tempErr != null) {
            env.saveState.value = "error"
            env.stopwatchFeedback.tryEmit(StopwatchSaveFeedback.InfoMessage(tempErr))
            return
        }
        env.rememberEquipmentUsed(grinder, machine)

        val template = buildRecipeEntityFromStopwatch(
            coffeeId = "",
            state = stateSnapshot,
            totalSec = totalSec,
            grinder = grinder,
            machine = machine,
            normalizedWaterTemp = normalizedTemp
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
                            val delegate = env.syncDelegateOverride
                            env.firestoreRepo?.saveCoffee(uid, outcome.coffee)
                            if (delegate != null) {
                                delegate.saveRecipe(uid, outcome.addedRecipe, outcome.coffee, env.currentAuthorName)
                            } else {
                                env.firestoreRepo?.saveRecipe(uid, outcome.addedRecipe, outcome.coffee, env.currentAuthorName)
                            }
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
                            val delegate = env.syncDelegateOverride
                            if (outcome.coffeeAfter != outcome.coffeeBefore) {
                                env.firestoreRepo?.saveCoffee(uid, outcome.coffeeAfter)
                            }
                            if (delegate != null) delegate.saveRecipe(uid, outcome.addedRecipe, outcome.coffeeAfter, env.currentAuthorName)
                            else env.firestoreRepo?.saveRecipe(uid, outcome.addedRecipe, outcome.coffeeAfter, env.currentAuthorName)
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
