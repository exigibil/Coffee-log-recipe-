package com.example.data.repository

import com.example.data.lens.CoffeeLensParser
import com.example.data.local.dao.AtomicDuplicateMergeResult
import com.example.data.local.dao.CoffeeDao
import com.example.data.local.dao.RoasterDao
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.isBrewRecipe
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.seed.SeedData
import com.example.data.variety.CoffeeVarietyManager

internal object CoffeeMergeAndCleanupHelper {

    fun standardizeOriginText(text: String): String {
        if (text.isBlank()) return text
        return text.replace(Regex("""\bColumbia\b""", RegexOption.IGNORE_CASE), "Colombia")
    }

    suspend fun mergeCoffeesAndRecipes(
        coffeeDao: CoffeeDao,
        roasterDao: RoasterDao,
        incomingCoffees: List<CoffeeWithRecipes>,
        incomingRoasters: List<RoasterEntity> = emptyList(),
        protectedRecipeIds: Set<String> = emptySet()
    ): MergeStats {
        var coffeesInserted = 0
        var coffeesMerged = 0
        var recipesInserted = 0
        var recipesUpserted = 0
        var roastersAdded = 0

        val existingRoasters = roasterDao.getRoastersList().toMutableList()

        incomingRoasters.forEach { r ->
            val trimmedName = r.name.trim()
            if (trimmedName.isNotEmpty() && existingRoasters.none {
                    CoffeeMatchingUtils.normalizeMatchToken(it.name) == CoffeeMatchingUtils.normalizeMatchToken(trimmedName)
                }
            ) {
                val entity = RoasterEntity(
                    name = trimmedName,
                    bgHex = r.bgHex,
                    textHex = r.textHex,
                    chipHex = r.chipHex,
                    orderIndex = existingRoasters.size
                )
                roasterDao.insertRoaster(entity)
                existingRoasters.add(entity)
                roastersAdded++
            }
        }

        val existingCoffees = coffeeDao.getAllCoffeesList().toMutableList()
        val existingById = existingCoffees.associateBy { it.coffee.id }.toMutableMap()

        for (incoming in incomingCoffees) {
            val incomingRoaster = incoming.coffee.roaster.trim()
            val matchedRoaster = existingRoasters.find {
                CoffeeMatchingUtils.normalizeMatchToken(it.name) == CoffeeMatchingUtils.normalizeMatchToken(incomingRoaster)
            }
            val canonicalRoaster = when {
                matchedRoaster != null -> matchedRoaster.name
                CoffeeMatchingUtils.normalizeRoasterToken(incomingRoaster).isEmpty() -> incomingRoaster.ifBlank { "Unlabeled" }
                else -> {
                    val color = SeedData.colorForRoaster(incomingRoaster, existingRoasters.size)
                    val newRoaster = RoasterEntity(
                        name = incomingRoaster,
                        bgHex = color.first,
                        textHex = color.second,
                        chipHex = color.third,
                        orderIndex = existingRoasters.size
                    )
                    roasterDao.insertRoaster(newRoaster)
                    existingRoasters.add(newRoaster)
                    roastersAdded++
                    incomingRoaster
                }
            }

            val stdOrigin = standardizeOriginText(incoming.coffee.origin).trim()
            val stdVariety = CoffeeVarietyManager.standardizeVariety(incoming.coffee.variety).trim()
            val stdName = incoming.coffee.name.trim()
            val normalizedIncomingCoffee = incoming.coffee.copy(
                roaster = canonicalRoaster,
                origin = stdOrigin,
                variety = stdVariety,
                name = stdName
            )

            val existingMatch = existingById[incoming.coffee.id]
                ?: existingCoffees.firstOrNull { cwr ->
                    CoffeeMatchingUtils.isSameCoffee(cwr.coffee, normalizedIncomingCoffee)
                }

            if (existingMatch != null) {
                val targetCoffeeId = existingMatch.coffee.id
                val incomingPassport = CoffeeLensParser.normalizeValidHttpUrl(incoming.coffee.digitalPassportUrl)
                val updatedCoffee = CoffeeMatchingUtils.fillOnlyEmptyCoffeeFields(
                    existing = existingMatch.coffee,
                    originCountry = incoming.coffee.originCountry,
                    originZone = incoming.coffee.originZone,
                    origin = stdOrigin,
                    process = incoming.coffee.process,
                    variety = stdVariety,
                    farm = incoming.coffee.farm,
                    altitude = incoming.coffee.altitude,
                    notes = incoming.coffee.notes,
                    digitalPassportUrl = incomingPassport,
                    roastLevel = incoming.coffee.roastLevel,
                    roasterIfUnlabeled = canonicalRoaster
                ).let { merged ->
                    if (incoming.coffee.updatedAt > merged.updatedAt) {
                        merged.copy(updatedAt = incoming.coffee.updatedAt)
                    } else merged
                }
                if (updatedCoffee != existingMatch.coffee) {
                    coffeeDao.updateCoffee(updatedCoffee)
                }

                val currentRecipes = existingMatch.recipes.toMutableList()
                for (inRec in incoming.recipes) {
                    val inGrinder = inRec.grinder.trim()
                    val inMachine = inRec.machine.trim()
                    val inIsBrew = inRec.isBrewRecipe()

                    val matchedRecipe = currentRecipes.find { it.id == inRec.id }
                        ?: currentRecipes.find { CoffeeMatchingUtils.isIdenticalRecipeForStopwatchSave(it, inRec) }
                        ?: currentRecipes.find {
                            it.isBrewRecipe() == inIsBrew &&
                                CoffeeMatchingUtils.normalizeMatchToken(it.grinder) == CoffeeMatchingUtils.normalizeMatchToken(inGrinder) &&
                                CoffeeMatchingUtils.normalizeMatchToken(it.machine) == CoffeeMatchingUtils.normalizeMatchToken(inMachine) &&
                                (!inIsBrew || CoffeeMatchingUtils.normalizeMatchToken(it.brewMethod) == CoffeeMatchingUtils.normalizeMatchToken(inRec.brewMethod))
                        }
                        ?: currentRecipes.find {
                            it.isBrewRecipe() == inIsBrew &&
                                inMachine.isBlank() &&
                                CoffeeMatchingUtils.normalizeMatchToken(it.grinder) == CoffeeMatchingUtils.normalizeMatchToken(inGrinder) &&
                                (!inIsBrew || CoffeeMatchingUtils.normalizeMatchToken(it.brewMethod) == CoffeeMatchingUtils.normalizeMatchToken(inRec.brewMethod))
                        }

                    if (matchedRecipe != null) {
                        if (matchedRecipe.id in protectedRecipeIds) continue
                        val updatedRecipe = matchedRecipe.copy(
                            grinder = if (inRec.grinder.isNotBlank()) inRec.grinder else matchedRecipe.grinder,
                            grinderType = if (inRec.grinderType.isNotBlank()) inRec.grinderType else matchedRecipe.grinderType,
                            grinderUpgrade = if (inRec.grinderUpgrade.isNotBlank()) inRec.grinderUpgrade else matchedRecipe.grinderUpgrade,
                            machine = if (inRec.machine.isNotBlank()) inRec.machine else matchedRecipe.machine,
                            dose = if (inRec.dose.isNotBlank()) inRec.dose else matchedRecipe.dose,
                            yieldMl = if (inRec.yieldMl.isNotBlank()) inRec.yieldMl else matchedRecipe.yieldMl,
                            time = if (inRec.time.isNotBlank()) inRec.time else matchedRecipe.time,
                            grindSetting = if (inRec.grindSetting.isNotBlank()) inRec.grindSetting else matchedRecipe.grindSetting,
                            waterTemp = if (inRec.waterTemp.isNotBlank()) inRec.waterTemp else matchedRecipe.waterTemp,
                            roast = if (inRec.roast.isNotBlank()) inRec.roast else matchedRecipe.roast,
                            notes = if (inRec.notes.isNotBlank()) inRec.notes else matchedRecipe.notes,
                            isPublic = inRec.isPublic || matchedRecipe.isPublic,
                            recipeType = if (inRec.recipeType.isNotBlank()) inRec.recipeType else matchedRecipe.recipeType,
                            brewMethod = if (inRec.brewMethod.isNotBlank()) inRec.brewMethod else matchedRecipe.brewMethod,
                            targetWaterMl = if (inRec.targetWaterMl.isNotBlank()) inRec.targetWaterMl else matchedRecipe.targetWaterMl,
                            pourStagesJson = if (inRec.pourStagesJson.isNotBlank()) inRec.pourStagesJson else matchedRecipe.pourStagesJson,
                            waterPpm = if (inRec.waterPpm.isNotBlank()) inRec.waterPpm else matchedRecipe.waterPpm
                        )
                        coffeeDao.updateRecipe(updatedRecipe)
                        val idx = currentRecipes.indexOfFirst { it.id == matchedRecipe.id }
                        if (idx != -1) currentRecipes[idx] = updatedRecipe
                        recipesUpserted++
                    } else {
                        val newRecId = if (inRec.id.isNotBlank() && currentRecipes.none { it.id == inRec.id }) inRec.id else ("r" + System.currentTimeMillis() + "-" + (1000..9999).random())
                        val newRecipe = inRec.copy(
                            id = newRecId,
                            coffeeId = targetCoffeeId,
                            orderIndex = currentRecipes.size
                        )
                        coffeeDao.insertRecipe(newRecipe)
                        currentRecipes.add(newRecipe)
                        recipesInserted++
                    }
                }
                val mergedCwr = CoffeeWithRecipes(updatedCoffee, currentRecipes)
                existingById[targetCoffeeId] = mergedCwr
                val existingIdx = existingCoffees.indexOfFirst { it.coffee.id == targetCoffeeId }
                if (existingIdx != -1) existingCoffees[existingIdx] = mergedCwr
                coffeesMerged++
            } else {
                val newCoffeeId = if (incoming.coffee.id.isNotBlank() && existingCoffees.none { it.coffee.id == incoming.coffee.id }) incoming.coffee.id else ("c" + System.currentTimeMillis() + "-" + (1000..9999).random())
                val newCoffee = normalizedIncomingCoffee.copy(
                    id = newCoffeeId,
                    digitalPassportUrl = CoffeeLensParser.normalizeValidHttpUrl(incoming.coffee.digitalPassportUrl)
                )
                coffeeDao.insertCoffee(newCoffee)

                val insertedRecipes = mutableListOf<RecipeEntity>()
                incoming.recipes.forEachIndexed { idx, inRec ->
                    val rId = if (inRec.id.isNotBlank()) inRec.id else ("r" + System.currentTimeMillis() + "-" + idx + "-" + (1000..9999).random())
                    val newRec = inRec.copy(
                        id = rId,
                        coffeeId = newCoffeeId,
                        orderIndex = idx
                    )
                    coffeeDao.insertRecipe(newRec)
                    insertedRecipes.add(newRec)
                    recipesInserted++
                }
                val insertedCwr = CoffeeWithRecipes(newCoffee, insertedRecipes)
                existingById[newCoffeeId] = insertedCwr
                existingCoffees.add(insertedCwr)
                coffeesInserted++
            }
        }

        return MergeStats(
            coffeesInserted = coffeesInserted,
            coffeesMerged = coffeesMerged,
            recipesInserted = recipesInserted,
            recipesUpserted = recipesUpserted,
            roastersAdded = roastersAdded
        )
    }

    suspend fun findDuplicateCoffeeGroups(coffeeDao: CoffeeDao): List<DuplicateCoffeeGroup> {
        val all = coffeeDao.getAllCoffeesList()
        if (all.size <= 1) return emptyList()

        val visited = BooleanArray(all.size)
        val result = mutableListOf<DuplicateCoffeeGroup>()

        for (i in all.indices) {
            if (visited[i]) continue
            visited[i] = true
            val groupMembers = mutableListOf(all[i])
            val distinctNonEmptyRoasters = mutableSetOf<String>()
            CoffeeMatchingUtils.normalizeRoasterToken(all[i].coffee.roaster)
                .takeIf { it.isNotEmpty() }
                ?.let { distinctNonEmptyRoasters.add(it) }

            for (j in (i + 1) until all.size) {
                if (visited[j]) continue
                val candidate = all[j]
                val candidateRoaster = CoffeeMatchingUtils.normalizeRoasterToken(candidate.coffee.roaster)
                val roasterConflict = candidateRoaster.isNotEmpty() &&
                    distinctNonEmptyRoasters.isNotEmpty() &&
                    candidateRoaster !in distinctNonEmptyRoasters

                if (!roasterConflict && groupMembers.any { member ->
                        CoffeeMatchingUtils.isSameCoffee(member.coffee, candidate.coffee)
                    }
                ) {
                    visited[j] = true
                    groupMembers.add(candidate)
                    if (candidateRoaster.isNotEmpty()) {
                        distinctNonEmptyRoasters.add(candidateRoaster)
                    }
                }
            }

            if (groupMembers.size > 1) {
                val sorted = groupMembers.sortedWith(
                    compareByDescending<CoffeeWithRecipes> {
                        if (CoffeeMatchingUtils.normalizeRoasterToken(it.coffee.roaster).isNotEmpty()) 1 else 0
                    }.thenByDescending { it.recipes.size }
                        .thenByDescending {
                            listOf(
                                it.coffee.originCountry,
                                it.coffee.originZone,
                                it.coffee.process,
                                it.coffee.variety,
                                it.coffee.notes,
                                it.coffee.digitalPassportUrl
                            ).count { f -> f.isNotBlank() }
                        }
                        .thenBy { it.coffee.createdAt }
                )
                result.add(
                    DuplicateCoffeeGroup(
                        keeper = sorted.first(),
                        extras = sorted.drop(1)
                    )
                )
            }
        }
        return result
    }

    suspend fun mergeDuplicateCoffeeGroups(
        coffeeDao: CoffeeDao,
        groups: List<DuplicateCoffeeGroup>
    ): List<AtomicDuplicateMergeResult> = groups.map { grp ->
        coffeeDao.mergeDuplicateCoffeeGroupAtomic(
            keeperId = grp.keeper.coffee.id,
            extraIds = grp.extras.map { it.coffee.id }
        )
    }

    suspend fun findRecipesWithAutoGeneratedShotNotes(coffeeDao: CoffeeDao): List<AutoNoteCleanupCandidate> {
        val all = coffeeDao.getAllCoffeesList()
        val candidates = mutableListOf<AutoNoteCleanupCandidate>()
        for (cwr in all) {
            for (rec in cwr.recipes) {
                if (CoffeeMatchingUtils.containsAutoGeneratedStopwatchNotes(rec.notes)) {
                    val cleaned = CoffeeMatchingUtils.stripAutoGeneratedStopwatchNotes(rec.notes)
                    if (cleaned != rec.notes.trim()) {
                        val label = listOfNotNull(
                            rec.grinder.takeIf { it.isNotBlank() },
                            rec.machine.takeIf { it.isNotBlank() },
                            rec.time.takeIf { it.isNotBlank() }
                        ).joinToString(" · ").ifBlank { if (rec.isBrewRecipe()) "Brew Recipe" else "Espresso Recipe" }
                        candidates.add(
                            AutoNoteCleanupCandidate(
                                coffeeId = cwr.coffee.id,
                                coffeeName = cwr.coffee.name,
                                roaster = cwr.coffee.roaster,
                                recipeId = rec.id,
                                recipeLabel = label,
                                originalNotes = rec.notes,
                                cleanedNotes = cleaned
                            )
                        )
                    }
                }
            }
        }
        return candidates
    }

    suspend fun cleanAutoGeneratedShotNotes(
        coffeeDao: CoffeeDao,
        candidates: List<AutoNoteCleanupCandidate>
    ): Int {
        var cleanedCount = 0
        for (item in candidates) {
            val current = coffeeDao.getRecipeById(item.recipeId) ?: continue
            val stripped = CoffeeMatchingUtils.stripAutoGeneratedStopwatchNotes(current.notes)
            if (stripped != current.notes) {
                coffeeDao.updateRecipe(current.copy(notes = stripped))
                cleanedCount++
            }
        }
        return cleanedCount
    }

    suspend fun findDuplicateRecipeGroups(coffeeDao: CoffeeDao): List<DuplicateRecipeGroup> {
        val coffees = coffeeDao.getAllCoffeesList()
        val result = mutableListOf<DuplicateRecipeGroup>()
        coffees.forEach { cwr ->
            if (cwr.recipes.size <= 1) return@forEach
            val grouped = cwr.recipes
                .sortedBy { it.orderIndex }
                .groupBy { r ->
                    listOf(
                        r.grinder,
                        r.machine,
                        r.dose,
                        r.yieldMl,
                        r.time,
                        r.grindSetting,
                        r.waterTemp,
                        r.roast,
                        r.grinderType,
                        r.grinderUpgrade,
                        r.notes,
                        r.recipeType,
                        r.brewMethod,
                        r.targetWaterMl,
                        r.pourStagesJson,
                        r.waterPpm
                    ).joinToString("|||") { it.trim().lowercase() }
                }
            grouped.values.forEach { recs ->
                if (recs.size > 1) {
                    val sample = recs.first()
                    val hasAnyData = sample.grinder.isNotBlank() ||
                        sample.machine.isNotBlank() ||
                        sample.dose.isNotBlank() ||
                        sample.yieldMl.isNotBlank() ||
                        sample.brewMethod.isNotBlank()
                    if (hasAnyData) {
                        result.add(
                            DuplicateRecipeGroup(
                                coffeeId = cwr.coffee.id,
                                coffeeName = cwr.coffee.name,
                                roaster = cwr.coffee.roaster,
                                keeper = recs.first(),
                                duplicates = recs.drop(1)
                            )
                        )
                    }
                }
            }
        }
        return result
    }
}
