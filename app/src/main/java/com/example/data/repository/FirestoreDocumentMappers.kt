package com.example.data.repository

import android.util.Log
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.CustomRegionEntity
import com.example.data.local.entity.GrinderLearningEntity
import com.example.data.local.entity.RECIPE_TYPE_ESPRESSO
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.buildCustomRegionId
import com.example.data.local.entity.extractCountry
import com.example.data.local.entity.extractZone
import com.example.data.model.PublicRecipe
import com.example.util.WaterPpmHelper
import com.google.firebase.firestore.DocumentSnapshot

internal object FirestoreDocumentMappers {

    fun grinderDocId(grinderKey: String): String {
        val cleaned = grinderKey.trim()
            .replace("/", "_")
            .replace(".", "_")
            .take(128)
        return cleaned.ifBlank { "default_grinder" }
    }

    fun coffeeFromDoc(doc: DocumentSnapshot, tag: String? = null): CoffeeEntity? {
        return try {
            val rawOrigin = doc.getString("origin") ?: ""
            val c = doc.getString("originCountry") ?: extractCountry(rawOrigin)
            val z = doc.getString("originZone") ?: extractZone(rawOrigin)
            val farm = doc.getString("farm") ?: ""
            val altitude = doc.getString("altitude") ?: ""
            val digitalPassportUrl = doc.getString("digitalPassportUrl") ?: ""
            CoffeeEntity(
                id = doc.getString("id") ?: doc.id,
                roaster = doc.getString("roaster") ?: "",
                name = doc.getString("name") ?: "",
                originCountry = c,
                originZone = z,
                farm = farm,
                altitude = altitude,
                origin = rawOrigin,
                process = doc.getString("process") ?: "",
                variety = doc.getString("variety") ?: "",
                notes = doc.getString("notes") ?: "",
                digitalPassportUrl = digitalPassportUrl,
                roastLevel = doc.getString("roastLevel") ?: "",
                createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis(),
                updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis()
            )
        } catch (e: Exception) {
            if (tag != null) Log.w(tag, "Failed to parse coffee doc: ${doc.id}", e)
            null
        }
    }

    fun coffeeToMap(coffee: CoffeeEntity): Map<String, Any> = mapOf(
        "id" to coffee.id,
        "roaster" to coffee.roaster,
        "name" to coffee.name,
        "originCountry" to coffee.displayCountry,
        "originZone" to coffee.displayZone,
        "farm" to coffee.farm,
        "altitude" to coffee.altitude,
        "origin" to coffee.displayOrigin,
        "process" to coffee.process,
        "variety" to coffee.variety,
        "notes" to coffee.notes,
        "digitalPassportUrl" to coffee.digitalPassportUrl,
        "roastLevel" to coffee.roastLevel,
        "createdAt" to coffee.createdAt,
        "updatedAt" to coffee.updatedAt
    )

    fun recipeFromDoc(doc: DocumentSnapshot, tag: String? = null): RecipeEntity? {
        return try {
            RecipeEntity(
                id = doc.getString("id") ?: doc.id,
                coffeeId = doc.getString("coffeeId") ?: "",
                grinder = doc.getString("grinder") ?: "",
                grinderType = doc.getString("grinderType") ?: "Original",
                grinderUpgrade = doc.getString("grinderUpgrade") ?: "",
                machine = doc.getString("machine") ?: "",
                dose = doc.getString("dose") ?: "",
                yieldMl = doc.getString("yieldMl") ?: "",
                time = doc.getString("time") ?: "",
                grindSetting = doc.getString("grindSetting") ?: "",
                waterTemp = doc.getString("waterTemp") ?: "",
                roast = doc.getString("roast") ?: "",
                notes = doc.getString("notes") ?: "",
                isPublic = doc.getBoolean("isPublic") ?: false,
                orderIndex = (doc.getLong("orderIndex") ?: 0L).toInt(),
                recipeType = doc.getString("recipeType") ?: RECIPE_TYPE_ESPRESSO,
                brewMethod = doc.getString("brewMethod") ?: "",
                targetWaterMl = doc.getString("targetWaterMl") ?: "",
                pourStagesJson = doc.getString("pourStagesJson") ?: "",
                waterPpm = WaterPpmHelper.normalizeForStorage(doc.getString("waterPpm") ?: "")
            )
        } catch (e: Exception) {
            if (tag != null) Log.w(tag, "Failed to parse recipe doc: ${doc.id}", e)
            null
        }
    }

    fun recipeToMap(recipe: RecipeEntity): Map<String, Any> = mapOf(
        "id" to recipe.id,
        "coffeeId" to recipe.coffeeId,
        "grinder" to recipe.grinder,
        "grinderType" to recipe.grinderType,
        "grinderUpgrade" to recipe.grinderUpgrade,
        "machine" to recipe.machine,
        "dose" to recipe.dose,
        "yieldMl" to recipe.yieldMl,
        "time" to recipe.time,
        "grindSetting" to recipe.grindSetting,
        "waterTemp" to recipe.waterTemp,
        "roast" to recipe.roast,
        "notes" to recipe.notes,
        "isPublic" to recipe.isPublic,
        "orderIndex" to recipe.orderIndex,
        "recipeType" to recipe.recipeType,
        "brewMethod" to recipe.brewMethod,
        "targetWaterMl" to recipe.targetWaterMl,
        "pourStagesJson" to recipe.pourStagesJson,
        "waterPpm" to WaterPpmHelper.normalizeForStorage(recipe.waterPpm)
    )

    fun publicRecipeToMap(
        userId: String,
        recipe: RecipeEntity,
        coffee: CoffeeEntity,
        authorName: String,
        preservedStars: Int
    ): Map<String, Any> = mapOf(
        "id" to recipe.id,
        "authorId" to userId,
        "authorName" to authorName,
        "coffeeName" to coffee.name,
        "roaster" to coffee.roaster,
        "origin" to coffee.origin,
        "process" to coffee.process,
        "variety" to coffee.variety,
        "tastingNotes" to coffee.notes,
        "grinder" to recipe.grinder,
        "grinderType" to recipe.grinderType,
        "grinderUpgrade" to recipe.grinderUpgrade,
        "machine" to recipe.machine,
        "dose" to recipe.dose,
        "yieldMl" to recipe.yieldMl,
        "time" to recipe.time,
        "grindSetting" to recipe.grindSetting,
        "roast" to recipe.roast,
        "notes" to recipe.notes,
        "isPublic" to true,
        "starCount" to preservedStars,
        "createdAt" to coffee.createdAt,
        "updatedAt" to System.currentTimeMillis(),
        "recipeType" to recipe.recipeType,
        "brewMethod" to recipe.brewMethod,
        "targetWaterMl" to recipe.targetWaterMl,
        "pourStagesJson" to recipe.pourStagesJson,
        "waterPpm" to WaterPpmHelper.normalizeForStorage(recipe.waterPpm)
    )

    fun publicRecipeFromDoc(doc: DocumentSnapshot, tag: String? = null): PublicRecipe? {
        return try {
            PublicRecipe(
                id = doc.getString("id") ?: doc.id,
                authorId = doc.getString("authorId") ?: "",
                authorName = doc.getString("authorName") ?: "Barista",
                coffeeName = doc.getString("coffeeName") ?: "Coffee",
                roaster = doc.getString("roaster") ?: "Roaster",
                origin = doc.getString("origin") ?: "",
                process = doc.getString("process") ?: "",
                variety = doc.getString("variety") ?: "",
                tastingNotes = doc.getString("tastingNotes") ?: "",
                grinder = doc.getString("grinder") ?: "",
                grinderType = doc.getString("grinderType") ?: "Original",
                grinderUpgrade = doc.getString("grinderUpgrade") ?: "",
                machine = doc.getString("machine") ?: "",
                dose = doc.getString("dose") ?: "",
                yieldMl = doc.getString("yieldMl") ?: "",
                time = doc.getString("time") ?: "",
                grindSetting = doc.getString("grindSetting") ?: "",
                roast = doc.getString("roast") ?: "",
                notes = doc.getString("notes") ?: "",
                isPublic = doc.getBoolean("isPublic") ?: true,
                starCount = (doc.getLong("starCount") ?: 0L).toInt().coerceAtLeast(0),
                createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis(),
                updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis(),
                recipeType = doc.getString("recipeType") ?: RECIPE_TYPE_ESPRESSO,
                brewMethod = doc.getString("brewMethod") ?: "",
                targetWaterMl = doc.getString("targetWaterMl") ?: "",
                pourStagesJson = doc.getString("pourStagesJson") ?: "",
                waterPpm = WaterPpmHelper.normalizeForStorage(doc.getString("waterPpm") ?: "")
            )
        } catch (e: Exception) {
            if (tag != null) Log.w(tag, "Failed to parse public recipe", e)
            null
        }
    }

    fun roasterFromDoc(doc: DocumentSnapshot, tag: String? = null): RoasterEntity? {
        return try {
            RoasterEntity(
                name = doc.getString("name") ?: doc.id,
                bgHex = doc.getString("bgHex") ?: "#261E1A",
                textHex = doc.getString("textHex") ?: "#F7F2EE",
                chipHex = doc.getString("chipHex") ?: "#362E28",
                orderIndex = (doc.getLong("orderIndex") ?: 0L).toInt()
            )
        } catch (e: Exception) {
            if (tag != null) Log.w(tag, "Failed to parse roaster doc: ${doc.id}", e)
            null
        }
    }

    fun roasterToMap(roaster: RoasterEntity): Map<String, Any> = mapOf(
        "name" to roaster.name,
        "bgHex" to roaster.bgHex,
        "textHex" to roaster.textHex,
        "chipHex" to roaster.chipHex,
        "orderIndex" to roaster.orderIndex
    )

    fun customRegionFromDoc(doc: DocumentSnapshot, tag: String? = null): CustomRegionEntity? {
        return try {
            val countryCanonical = doc.getString("countryCanonical") ?: ""
            val regionCanonical = doc.getString("regionCanonical") ?: ""
            if (countryCanonical.isBlank() || regionCanonical.isBlank()) return null
            CustomRegionEntity(
                id = doc.getString("id") ?: doc.id,
                countryCanonical = countryCanonical,
                regionCanonical = regionCanonical,
                isCustom = doc.getBoolean("isCustom") ?: true,
                createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
            )
        } catch (e: Exception) {
            if (tag != null) Log.w(tag, "Failed to parse custom region doc: ${doc.id}", e)
            null
        }
    }

    fun customRegionToMap(docId: String, region: CustomRegionEntity): Map<String, Any> = mapOf(
        "id" to docId,
        "countryCanonical" to region.countryCanonical,
        "regionCanonical" to region.regionCanonical,
        "isCustom" to true,
        "createdAt" to region.createdAt
    )

    fun grinderProfileFromDoc(doc: DocumentSnapshot, tag: String? = null): GrinderLearningEntity? {
        return try {
            val key = doc.getString("grinderKey") ?: doc.id
            if (key.isBlank()) return null
            val step = doc.getDouble("grindStep")?.takeIf { it > 0.0 }
                ?: com.example.data.local.entity.UserGrinderEntity.DEFAULT_STEP_SIZE
            val lines = (doc.getLong("linesBetweenWholeNumbers")?.toInt())
                ?: com.example.data.local.entity.UserGrinderEntity.roundToSubSteps(step)
            val numbersPerTurn = (doc.getLong("numbersPerTurn")?.toInt()?.takeIf { it > 0 })
                ?: com.example.data.local.entity.UserGrinderEntity.DEFAULT_WHEEL_STEPS
            val minGrind = (doc.getDouble("minGrind") ?: 0.0).coerceAtLeast(0.0)
            val maxGrind = doc.getDouble("maxGrind")?.takeIf { it.isFinite() && it >= minGrind }
                ?: com.example.data.local.entity.UserGrinderEntity.DEFAULT_MAX_GRIND
            val directionOverride = doc.getString("directionOverride")
                ?.takeIf {
                    it == com.example.data.local.entity.UserGrinderEntity.DIRECTION_AUTO ||
                        it == com.example.data.local.entity.UserGrinderEntity.DIRECTION_HIGHER_COARSER ||
                        it == com.example.data.local.entity.UserGrinderEntity.DIRECTION_HIGHER_FINER
                } ?: ""
            val grinderType = com.example.data.local.entity.UserGrinderEntity.normalizeGrinderType(
                doc.getString("grinderType") ?: com.example.data.local.entity.UserGrinderEntity.GRINDER_TYPE_ORIGINAL
            )
            val isUpgraded = grinderType != com.example.data.local.entity.UserGrinderEntity.GRINDER_TYPE_ORIGINAL
            val grinderUpgrade = if (isUpgraded) (doc.getString("grinderUpgrade") ?: "").trim().take(200) else ""
            val zeroPointOffset = if (isUpgraded) {
                com.example.data.local.entity.UserGrinderEntity.clampZeroOffset(doc.getDouble("zeroPointOffset") ?: 0.0)
            } else 0.0
            GrinderLearningEntity(
                grinderKey = key,
                grinderName = doc.getString("grinderName") ?: "",
                secondsPerGrindUnit = doc.getDouble("secondsPerGrindUnit"),
                sampleCount = (doc.getLong("sampleCount") ?: 0L).toInt().coerceAtLeast(0),
                grindStep = step,
                minGrind = minGrind,
                lastUpdated = doc.getLong("lastUpdated") ?: System.currentTimeMillis(),
                baseSecondsPerGrindUnit = doc.getDouble("baseSecondsPerGrindUnit"),
                baseSampleCount = (doc.getLong("baseSampleCount") ?: 0L).toInt().coerceAtLeast(0),
                activeSessionKey = doc.getString("activeSessionKey") ?: "",
                activeSessionLastTimestamp = doc.getLong("activeSessionLastTimestamp") ?: 0L,
                linesBetweenWholeNumbers = lines.coerceAtLeast(0),
                numbersPerTurn = numbersPerTurn,
                maxGrind = maxGrind,
                directionOverride = directionOverride,
                grinderType = grinderType,
                grinderUpgrade = grinderUpgrade,
                zeroPointOffset = zeroPointOffset
            )
        } catch (e: Exception) {
            if (tag != null) Log.w(tag, "Failed to parse grinder_settings doc: ${doc.id}", e)
            null
        }
    }

    fun grinderProfileToMap(profile: GrinderLearningEntity): HashMap<String, Any?> {
        val safeType = com.example.data.local.entity.UserGrinderEntity.normalizeGrinderType(profile.grinderType)
        val isUpgraded = safeType != com.example.data.local.entity.UserGrinderEntity.GRINDER_TYPE_ORIGINAL
        return hashMapOf(
            "grinderKey" to profile.grinderKey,
            "grinderName" to profile.grinderName,
            "secondsPerGrindUnit" to profile.secondsPerGrindUnit,
            "sampleCount" to profile.sampleCount,
            "grindStep" to profile.grindStep,
            "minGrind" to profile.minGrind,
            "lastUpdated" to profile.lastUpdated,
            "baseSecondsPerGrindUnit" to profile.baseSecondsPerGrindUnit,
            "baseSampleCount" to profile.baseSampleCount,
            "activeSessionKey" to profile.activeSessionKey,
            "activeSessionLastTimestamp" to profile.activeSessionLastTimestamp,
            "linesBetweenWholeNumbers" to profile.linesBetweenWholeNumbers,
            "numbersPerTurn" to profile.numbersPerTurn,
            "maxGrind" to profile.maxGrind,
            "directionOverride" to profile.directionOverride,
            "grinderType" to safeType,
            "grinderUpgrade" to if (isUpgraded) profile.grinderUpgrade.trim().take(200) else "",
            "zeroPointOffset" to if (isUpgraded) {
                com.example.data.local.entity.UserGrinderEntity.clampZeroOffset(profile.zeroPointOffset)
            } else 0.0
        )
    }
}
