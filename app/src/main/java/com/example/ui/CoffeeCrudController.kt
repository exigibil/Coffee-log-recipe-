package com.example.ui

import com.example.data.equipment.EquipmentPrefs
import com.example.data.local.entity.BrewPourStageRecord
import com.example.data.local.entity.BrewRecipeCodec
import com.example.data.local.entity.RECIPE_TYPE_BREW
import com.example.data.local.entity.RecipeEntity
import com.example.ui.dialogs.BrewGuidePreset
import com.example.util.TempDisplayUnit
import com.example.util.TempUnitHelper
import com.example.util.WaterPpmHelper
import kotlinx.coroutines.launch
import java.util.UUID

internal class CoffeeCrudController(
    private val env: CoffeeVmEnv
) {
    suspend fun ensureDefaultUserGrinderSeeded() {
        GrinderProfileSyncHelper.ensureMignonSpecialitaSeeded(env)
    }

    fun setPreferredGrinder(value: String) {
        EquipmentPrefs.setPreferredGrinder(env.prefs, value)
        env.equipmentState.value = EquipmentPrefs.loadState(env.prefs, env.allCoffees.value)
        env.scope.launch {
            val clean = value.trim()
            if (clean.isNotBlank()) {
                val key = com.example.data.espresso.GrindTimeLearner.normalizeKey(clean)
                val dao = env.database.userGrinderDao()
                if (dao.getByKey(key) == null) {
                    val entity = if (key == com.example.data.local.entity.UserGrinderEntity.MIGNON_SPECIALITA_KEY) {
                        com.example.data.local.entity.UserGrinderEntity.mignonSpecialitaDefault()
                    } else {
                        com.example.data.local.entity.UserGrinderEntity(grinderKey = key, name = clean)
                    }
                    dao.upsert(entity)
                }
            }
            env.executeFirebaseSync { uid ->
                val eq = env.equipmentState.value
                env.firestoreRepo?.saveEquipmentDefaults(uid, eq.preferredGrinder, eq.preferredMachine)
            }
        }
    }

    fun setPreferredGrinderWithWheel(
        name: String,
        stepSize: Double,
        totalWheelSteps: Int,
        linesBetweenWholeNumbers: Int = com.example.data.local.entity.UserGrinderEntity.DEFAULT_LINES_BETWEEN_WHOLE,
        minGrind: Double = com.example.data.local.entity.UserGrinderEntity.DEFAULT_MIN_GRIND,
        maxGrind: Double = com.example.data.local.entity.UserGrinderEntity.DEFAULT_MAX_GRIND,
        directionOverride: String = com.example.data.local.entity.UserGrinderEntity.DIRECTION_AUTO,
        grinderType: String = com.example.data.local.entity.UserGrinderEntity.GRINDER_TYPE_ORIGINAL,
        grinderUpgrade: String = "",
        zeroPointOffset: Double = 0.0
    ) {
        val clean = name.trim()
        EquipmentPrefs.setPreferredGrinder(env.prefs, clean)
        env.equipmentState.value = EquipmentPrefs.loadState(env.prefs, env.allCoffees.value)
        env.scope.launch {
            val updatedLearning = GrinderProfileSyncHelper.saveUserGrinderAndLearning(
                env = env,
                name = clean,
                stepSize = stepSize,
                numbersPerTurn = totalWheelSteps,
                linesBetweenWholeNumbers = linesBetweenWholeNumbers,
                minGrind = minGrind,
                maxGrind = maxGrind,
                directionOverride = directionOverride,
                grinderType = grinderType,
                grinderUpgrade = grinderUpgrade,
                zeroPointOffset = zeroPointOffset
            )
            env.executeFirebaseSync { uid ->
                val eq = env.equipmentState.value
                env.firestoreRepo?.saveEquipmentDefaults(uid, eq.preferredGrinder, eq.preferredMachine)
                if (updatedLearning != null) {
                    val delegate = env.syncDelegateOverride
                    if (delegate != null) delegate.syncGrinderProfiles(uid, listOf(updatedLearning))
                    else env.firestoreRepo?.saveGrinderProfile(uid, updatedLearning)
                }
            }
        }
    }

    fun deleteUserGrinder(grinderKey: String) {
        if (grinderKey.isBlank()) return
        env.scope.launch {
            env.database.userGrinderDao().deleteByKey(grinderKey)
            val learning = env.database.grinderLearningDao().getByKey(grinderKey)
            if (learning != null && learning.sampleCount == 0 && learning.secondsPerGrindUnit == null) {
                env.database.grinderLearningDao().deleteByKey(grinderKey)
                env.executeFirebaseSync { uid ->
                    env.firestoreRepo?.deleteGrinderProfile(uid, grinderKey)
                }
            }
        }
    }

    fun setPreferredMachine(value: String) {
        EquipmentPrefs.setPreferredMachine(env.prefs, value)
        env.equipmentState.value = EquipmentPrefs.loadState(env.prefs, env.allCoffees.value)
        env.scope.launch {
            env.executeFirebaseSync { uid ->
                val eq = env.equipmentState.value
                env.firestoreRepo?.saveEquipmentDefaults(uid, eq.preferredGrinder, eq.preferredMachine)
            }
        }
    }

    fun removeRememberedGrinder(value: String) {
        EquipmentPrefs.removeGrinder(env.prefs, value)
        env.equipmentState.value = EquipmentPrefs.loadState(env.prefs, env.allCoffees.value)
    }

    fun removeRememberedMachine(value: String) {
        EquipmentPrefs.removeMachine(env.prefs, value)
        env.equipmentState.value = EquipmentPrefs.loadState(env.prefs, env.allCoffees.value)
    }

    fun updateCoffeeField(coffeeId: String, field: String, value: String) {
        env.scope.launch {
            env.saveState.value = "saving…"
            env.repository.updateCoffeeField(coffeeId, field, value)
            env.executeFirebaseSync { uid ->
                env.database.coffeeDao().getCoffeeById(coffeeId)?.coffee?.let { updated ->
                    env.firestoreRepo?.saveCoffee(uid, updated)
                }
            }
            env.saveState.value = "saved"
        }
    }

    fun addCustomRegion(country: String, region: String) =
        CoffeeOriginCrudHelper.addCustomRegion(env, country, region)

    fun deleteCustomRegion(country: String, region: String) =
        CoffeeOriginCrudHelper.deleteCustomRegion(env, country, region)

    fun updateCoffeeOrigin(coffeeId: String, country: String, zone: String) {
        env.scope.launch {
            env.saveState.value = "saving…"
            env.repository.updateCoffeeOrigin(coffeeId, country, zone)
            val savedCustom = if (country.isNotBlank() && zone.isNotBlank()) {
                env.repository.addCustomRegion(country, zone)
            } else null
            env.executeFirebaseSync { uid ->
                env.database.coffeeDao().getCoffeeById(coffeeId)?.coffee?.let { updated ->
                    env.firestoreRepo?.saveCoffee(uid, updated)
                }
                savedCustom?.let { env.firestoreRepo?.saveCustomRegion(uid, it) }
            }
            env.saveState.value = "saved"
        }
    }

    fun updateCoffeeRoaster(coffeeId: String, newRoaster: String) {
        env.scope.launch {
            env.saveState.value = "saving…"
            env.repository.updateCoffeeField(coffeeId, "roaster", newRoaster)
            env.executeFirebaseSync { uid ->
                env.database.coffeeDao().getCoffeeById(coffeeId)?.coffee?.let { updated ->
                    env.firestoreRepo?.saveCoffee(uid, updated)
                }
            }
            env.saveState.value = "saved"
        }
    }

    fun updateRecipeField(coffeeId: String, recipeId: String, field: String, value: String) {
        env.scope.launch {
            env.saveState.value = "saving…"
            synchronized(env.dirtyRecipeIds) { env.dirtyRecipeIds.add(recipeId) }
            try {
                if (!RecipePublishGuard.canPublishFieldToggle(env, recipeId, field, value)) {
                    env.saveState.value = "saved"; return@launch
                }
                env.repository.updateRecipeField(coffeeId, recipeId, field, value)
                if (field == "grinder" && value.isNotBlank()) env.rememberEquipmentUsed(value, "")
                else if (field == "machine" && value.isNotBlank()) env.rememberEquipmentUsed("", value)
                val updated = env.database.coffeeDao().getRecipeById(recipeId)
                    ?.let { RecipePublishGuard.ensureUpdatedRecipeStaysValidForCommunity(env, it) }
                if (updated != null) {
                    env.cachedRemoteRecipes = env.cachedRemoteRecipes?.map { r -> if (r.id == recipeId) updated else r }
                    env.executeFirebaseSync { uid ->
                        val coffee = env.database.coffeeDao().getCoffeeById(coffeeId)?.coffee
                        val delegate = env.syncDelegateOverride
                        if (delegate != null) delegate.saveRecipe(uid, updated, coffee, env.currentAuthorName)
                        else env.firestoreRepo?.saveRecipe(uid, updated, coffee, env.currentAuthorName)
                    }
                }
                env.saveState.value = "saved"
            } catch (_: Exception) {
                env.saveState.value = "error"
            } finally {
                synchronized(env.dirtyRecipeIds) { env.dirtyRecipeIds.remove(recipeId) }
            }
        }
    }

    fun addCoffee(
        roaster: String,
        name: String,
        originCountry: String,
        originZone: String,
        farm: String = "",
        altitude: String = "",
        process: String,
        variety: String,
        notes: String,
        roastLevel: String = ""
    ) {
        env.scope.launch {
            env.saveState.value = "saving…"
            val newCoffeeId = env.repository.addCoffee(
                roaster = roaster,
                name = name,
                originCountry = originCountry,
                originZone = originZone,
                farm = farm,
                altitude = altitude,
                process = process,
                variety = variety,
                notes = notes,
                roastLevel = roastLevel
            )
            env.executeFirebaseSync { uid ->
                env.database.coffeeDao().getCoffeeById(newCoffeeId)?.let { cwr ->
                    env.firestoreRepo?.saveCoffee(uid, cwr.coffee)
                    cwr.recipes.forEach { r -> env.firestoreRepo?.saveRecipe(uid, r, cwr.coffee, env.currentAuthorName) }
                }
                if (originCountry.isNotBlank() && originZone.isNotBlank()) {
                    env.repository.addCustomRegion(originCountry, originZone)?.let { reg ->
                        env.firestoreRepo?.saveCustomRegion(uid, reg)
                    }
                }
            }
            env.saveState.value = "saved"
            env.isAddCoffeeOpen.value = false
        }
    }

    fun addCoffee(roaster: String, name: String, origin: String, process: String, variety: String, notes: String) {
        env.scope.launch {
            env.saveState.value = "saving…"
            val newCoffeeId = env.repository.addCoffee(roaster, name, origin, process, variety, notes)
            env.executeFirebaseSync { uid ->
                env.database.coffeeDao().getCoffeeById(newCoffeeId)?.let { cwr ->
                    env.firestoreRepo?.saveCoffee(uid, cwr.coffee)
                    cwr.recipes.forEach { r -> env.firestoreRepo?.saveRecipe(uid, r, cwr.coffee, env.currentAuthorName) }
                }
            }
            env.saveState.value = "saved"
            env.isAddCoffeeOpen.value = false
        }
    }

    fun deleteCoffee(coffeeId: String) {
        env.scope.launch {
            env.saveState.value = "saving…"
            val childRecipeIds = env.database.coffeeDao().getRecipesForCoffee(coffeeId).map { it.id }
            val cachedChildIds = env.cachedRemoteRecipes?.filter { it.coffeeId == coffeeId }?.map { it.id }.orEmpty()
            val allChildRecipeIds = (childRecipeIds + cachedChildIds).distinct()
            CoffeeDeleteTombstones.recordDeletedCoffee(env, coffeeId, allChildRecipeIds)
            env.repository.deleteCoffee(coffeeId)
            env.executeFirebaseSync { uid ->
                CoffeeDeleteTombstones.deleteRemoteCoffeeAndRecipes(env, uid, coffeeId, allChildRecipeIds)
            }
            env.saveState.value = "saved"
        }
    }

    fun createRecipe(coffeeId: String, template: RecipeEntity? = null) {
        if (template != null) {
            env.rememberEquipmentUsed(template.grinder, template.machine)
        }
        env.scope.launch {
            env.saveState.value = "saving…"
            val created = env.repository.createRecipe(coffeeId, template)
            env.executeFirebaseSync { uid ->
                val cwr = env.database.coffeeDao().getCoffeeById(coffeeId)
                cwr?.coffee?.let { coffee ->
                    env.firestoreRepo?.saveRecipe(uid, created, coffee, env.currentAuthorName)
                }
            }
            env.saveState.value = "saved"
        }
    }

    fun updateRecipe(recipe: RecipeEntity) {
        env.rememberEquipmentUsed(recipe.grinder, recipe.machine)
        env.scope.launch {
            env.saveState.value = "saving…"
            synchronized(env.dirtyRecipeIds) { env.dirtyRecipeIds.add(recipe.id) }
            try {
                val safeRecipe = RecipePublishGuard.sanitizeRecipeBeforeSave(env, recipe)
                env.repository.updateRecipe(safeRecipe)
                env.cachedRemoteRecipes = env.cachedRemoteRecipes?.map { r ->
                    if (r.id == safeRecipe.id) safeRecipe else r
                }
                env.executeFirebaseSync { uid ->
                    val coffee = env.database.coffeeDao().getCoffeeById(safeRecipe.coffeeId)?.coffee
                    val delegate = env.syncDelegateOverride
                    if (delegate != null) delegate.saveRecipe(uid, safeRecipe, coffee, env.currentAuthorName)
                    else env.firestoreRepo?.saveRecipe(uid, safeRecipe, coffee, env.currentAuthorName)
                }
                env.saveState.value = "saved"
            } catch (_: Exception) {
                env.saveState.value = "error"
            } finally {
                synchronized(env.dirtyRecipeIds) { env.dirtyRecipeIds.remove(recipe.id) }
            }
        }
    }

    fun addBrewRecipe(coffeeId: String, brewMethod: String = "V60") {
        env.scope.launch {
            env.saveState.value = "saving…"
            val created = env.repository.addBrewRecipe(coffeeId, brewMethod)
            env.executeFirebaseSync { uid ->
                val cwr = env.database.coffeeDao().getCoffeeById(coffeeId)
                cwr?.coffee?.let { coffee ->
                    env.firestoreRepo?.saveRecipe(uid, created, coffee, env.currentAuthorName)
                }
            }
            env.saveState.value = "saved"
        }
    }

    fun createBrewRecipeFromPreset(
        targetCoffeeId: String?,
        newCoffeeName: String,
        newCoffeeRoaster: String,
        preset: BrewGuidePreset,
        grinder: String = ""
    ) {
        if (grinder.isNotBlank()) {
            env.rememberEquipmentUsed(grinder, "")
        }
        env.scope.launch {
            env.saveState.value = "saving…"
            val storedTemp = TempUnitHelper.parseUserInputToCelsiusStorage(preset.waterTemp, TempDisplayUnit.CELSIUS)
            val storedPpm = WaterPpmHelper.normalizeForStorage(preset.waterPpm)
            val template = RecipeEntity(
                id = "r_${UUID.randomUUID()}",
                coffeeId = targetCoffeeId.orEmpty(),
                grinder = grinder.trim(),
                grinderType = "Original",
                grinderUpgrade = "",
                machine = "",
                dose = preset.dose.trim(),
                yieldMl = preset.yieldMl.trim(),
                time = "${preset.timeSec.coerceAtLeast(0)}s",
                grindSetting = preset.grindSetting.trim(),
                waterTemp = storedTemp,
                roast = "Filter",
                notes = preset.notes.trim().take(200),
                recipeType = RECIPE_TYPE_BREW,
                brewMethod = preset.brewMethod.trim(),
                targetWaterMl = preset.targetWaterMl.trim(),
                pourStagesJson = BrewRecipeCodec.encodePourStages(preset.stages),
                waterPpm = storedPpm
            )
            val resolvedCoffeeId = if (!targetCoffeeId.isNullOrBlank()) {
                val created = env.repository.createRecipe(targetCoffeeId, template)
                env.executeFirebaseSync { uid ->
                    env.database.coffeeDao().getCoffeeById(targetCoffeeId)?.coffee?.let { coffee ->
                        env.firestoreRepo?.saveRecipe(uid, created, coffee, env.currentAuthorName)
                    }
                }
                targetCoffeeId
            } else {
                val cleanName = newCoffeeName.trim().ifBlank { preset.methodName }
                val cleanRoaster = newCoffeeRoaster.trim().ifBlank { "Unlabeled" }
                val createdId = env.repository.addCoffee(
                    roaster = cleanRoaster,
                    name = cleanName,
                    origin = "",
                    process = "",
                    variety = "",
                    notes = "",
                    recipe = template
                )
                env.executeFirebaseSync { uid ->
                    env.database.coffeeDao().getCoffeeById(createdId)?.let { cwr ->
                        env.firestoreRepo?.saveCoffee(uid, cwr.coffee)
                        cwr.recipes.forEach { r -> env.firestoreRepo?.saveRecipe(uid, r, cwr.coffee, env.currentAuthorName) }
                    }
                }
                createdId
            }
            env.stopwatchFeedback.tryEmit(
                StopwatchSaveFeedback.InfoMessage(
                    message = "Saved ${preset.brewMethod} recipe",
                    coffeeId = resolvedCoffeeId
                )
            )
            env.saveState.value = "saved"
        }
    }

    fun updateBrewPourStages(coffeeId: String, recipeId: String, stages: List<BrewPourStageRecord>) {
        env.scope.launch {
            env.saveState.value = "saving…"
            synchronized(env.dirtyRecipeIds) { env.dirtyRecipeIds.add(recipeId) }
            try {
                env.repository.updateBrewPourStages(coffeeId, recipeId, stages)
                val updated = env.database.coffeeDao().getRecipeById(recipeId)
                if (updated != null) {
                    env.cachedRemoteRecipes = env.cachedRemoteRecipes?.map { r ->
                        if (r.id == recipeId) updated else r
                    }
                    env.executeFirebaseSync { uid ->
                        val coffee = env.database.coffeeDao().getCoffeeById(coffeeId)?.coffee
                        env.firestoreRepo?.saveRecipe(uid, updated, coffee, env.currentAuthorName)
                    }
                }
                env.saveState.value = "saved"
            } catch (_: Exception) {
                env.saveState.value = "error"
            } finally {
                synchronized(env.dirtyRecipeIds) { env.dirtyRecipeIds.remove(recipeId) }
            }
        }
    }

    fun deleteRecipe(coffeeId: String, recipeId: String) {
        env.scope.launch {
            env.saveState.value = "saving…"
            CoffeeDeleteTombstones.recordDeletedRecipe(env, recipeId)
            env.repository.deleteRecipe(coffeeId, recipeId)
            env.executeFirebaseSync { uid ->
                CoffeeDeleteTombstones.deleteRemoteRecipe(env, uid, recipeId)
            }
            env.saveState.value = "saved"
        }
    }

    fun addRoaster(name: String) {
        env.scope.launch {
            env.saveState.value = "saving…"
            env.repository.addRoaster(name)
            env.executeFirebaseSync { uid ->
                env.database.roasterDao().getRoastersList().find { it.name.equals(name.trim(), ignoreCase = true) }?.let { roaster ->
                    env.firestoreRepo?.saveRoaster(uid, roaster)
                }
            }
            env.saveState.value = "saved"
        }
    }

    fun renameRoaster(oldName: String, newName: String) {
        env.scope.launch {
            env.saveState.value = "saving…"
            env.repository.renameRoaster(oldName, newName)
            if (env.selectedRoasterFilter.value == oldName) {
                env.selectedRoasterFilter.value = newName.trim()
            }
            env.executeFirebaseSync { uid ->
                env.firestoreRepo?.deleteRoaster(uid, oldName)
                env.database.roasterDao().getRoastersList().find { it.name.equals(newName.trim(), ignoreCase = true) }?.let { roaster ->
                    env.firestoreRepo?.saveRoaster(uid, roaster)
                }
            }
            env.saveState.value = "saved"
        }
    }

    fun deleteRoaster(name: String) {
        env.scope.launch {
            env.saveState.value = "saving…"
            env.repository.deleteRoaster(name)
            if (env.selectedRoasterFilter.value == name) {
                env.selectedRoasterFilter.value = "All"
            }
            env.executeFirebaseSync { uid ->
                env.firestoreRepo?.deleteRoaster(uid, name)
            }
            env.saveState.value = "saved"
        }
    }

    fun refreshRoasters() {
        env.scope.launch { env.repository.syncRoastersWithCoffees() }
    }

    fun openManageRoasters() {
        env.scope.launch { env.repository.syncRoastersWithCoffees() }
        env.isManageRoastersOpen.value = true
    }
}
