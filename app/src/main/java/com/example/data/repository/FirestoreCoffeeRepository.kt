package com.example.data.repository

import android.util.Log
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.CustomRegionEntity
import com.example.data.local.entity.GrinderLearningEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.buildCustomRegionId
import com.example.data.model.PublicRecipe
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

private const val TAG = "FirestoreCoffeeRepo"

class FirestoreCoffeeRepository(
    private val db: FirebaseFirestore
) {
    private fun grinderDocId(grinderKey: String): String {
        val cleaned = grinderKey.trim()
            .replace("/", "_")
            .replace(".", "_")
            .take(128)
        return cleaned.ifBlank { "default_grinder" }
    }

    fun listenToUserData(
        userId: String,
        onCoffeesUpdated: (List<CoffeeEntity>) -> Unit,
        onRecipesUpdated: (List<RecipeEntity>) -> Unit,
        onRoastersUpdated: (List<RoasterEntity>) -> Unit,
        onCustomRegionsUpdated: (List<CustomRegionEntity>) -> Unit = {},
        onGrinderProfilesUpdated: (List<GrinderLearningEntity>) -> Unit = {},
        onEquipmentDefaultsUpdated: ((preferredGrinder: String, preferredMachine: String) -> Unit)? = null
    ): () -> Unit {
        val userDoc = db.collection("users").document(userId)

        val coffeesReg: ListenerRegistration = userDoc.collection("coffees")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Error listening to coffees", error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val coffees = snapshot.documents.mapNotNull { doc ->
                        try {
                            val rawOrigin = doc.getString("origin") ?: ""
                            val c = doc.getString("originCountry") ?: com.example.data.local.entity.extractCountry(rawOrigin)
                            val z = doc.getString("originZone") ?: com.example.data.local.entity.extractZone(rawOrigin)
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
                            Log.w(TAG, "Failed to parse coffee doc: ${doc.id}", e)
                            null
                        }
                    }
                    onCoffeesUpdated(coffees)
                }
            }

        val recipesReg: ListenerRegistration = userDoc.collection("recipes")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Error listening to recipes", error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val recipes = snapshot.documents.mapNotNull { doc ->
                        try {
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
                                recipeType = doc.getString("recipeType") ?: com.example.data.local.entity.RECIPE_TYPE_ESPRESSO,
                                brewMethod = doc.getString("brewMethod") ?: "",
                                targetWaterMl = doc.getString("targetWaterMl") ?: "",
                                pourStagesJson = doc.getString("pourStagesJson") ?: "",
                                waterPpm = com.example.util.WaterPpmHelper.normalizeForStorage(doc.getString("waterPpm") ?: "")
                            )
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed to parse recipe doc: ${doc.id}", e)
                            null
                        }
                    }
                    onRecipesUpdated(recipes)
                }
            }

        val roastersReg: ListenerRegistration = userDoc.collection("roasters")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Error listening to roasters", error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val roasters = snapshot.documents.mapNotNull { doc ->
                        try {
                            RoasterEntity(
                                name = doc.getString("name") ?: doc.id,
                                bgHex = doc.getString("bgHex") ?: "#261E1A",
                                textHex = doc.getString("textHex") ?: "#F7F2EE",
                                chipHex = doc.getString("chipHex") ?: "#362E28",
                                orderIndex = (doc.getLong("orderIndex") ?: 0L).toInt()
                            )
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed to parse roaster doc: ${doc.id}", e)
                            null
                        }
                    }
                    onRoastersUpdated(roasters)
                }
            }

        val customRegionsReg: ListenerRegistration = userDoc.collection("custom_regions")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Error listening to custom_regions", error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val regions = snapshot.documents.mapNotNull { doc ->
                        try {
                            val countryCanonical = doc.getString("countryCanonical") ?: ""
                            val regionCanonical = doc.getString("regionCanonical") ?: ""
                            if (countryCanonical.isBlank() || regionCanonical.isBlank()) return@mapNotNull null
                            CustomRegionEntity(
                                id = doc.getString("id") ?: doc.id,
                                countryCanonical = countryCanonical,
                                regionCanonical = regionCanonical,
                                isCustom = doc.getBoolean("isCustom") ?: true,
                                createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                            )
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed to parse custom region doc: ${doc.id}", e)
                            null
                        }
                    }
                    onCustomRegionsUpdated(regions)
                }
            }

        val grinderProfilesReg: ListenerRegistration = userDoc.collection("grinder_settings")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Error listening to grinder_settings", error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val profiles = snapshot.documents.mapNotNull { doc ->
                        try {
                            val key = doc.getString("grinderKey") ?: doc.id
                            if (key.isBlank()) return@mapNotNull null
                            GrinderLearningEntity(
                                grinderKey = key,
                                grinderName = doc.getString("grinderName") ?: "",
                                secondsPerGrindUnit = doc.getDouble("secondsPerGrindUnit"),
                                sampleCount = (doc.getLong("sampleCount") ?: 0L).toInt().coerceAtLeast(0),
                                grindStep = doc.getDouble("grindStep") ?: 0.0,
                                minGrind = doc.getDouble("minGrind") ?: 0.0,
                                lastUpdated = doc.getLong("lastUpdated") ?: System.currentTimeMillis(),
                                baseSecondsPerGrindUnit = doc.getDouble("baseSecondsPerGrindUnit"),
                                baseSampleCount = (doc.getLong("baseSampleCount") ?: 0L).toInt().coerceAtLeast(0),
                                activeSessionKey = doc.getString("activeSessionKey") ?: "",
                                activeSessionLastTimestamp = doc.getLong("activeSessionLastTimestamp") ?: 0L
                            )
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed to parse grinder_settings doc: ${doc.id}", e)
                            null
                        }
                    }
                    onGrinderProfilesUpdated(profiles)
                }
            }

        val userProfileReg: ListenerRegistration? = onEquipmentDefaultsUpdated?.let { callback ->
            userDoc.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Error listening to user equipment defaults", error)
                    return@addSnapshotListener
                }
                if (snapshot != null && snapshot.exists()) {
                    val prefGrinder = snapshot.getString("preferredGrinder") ?: ""
                    val prefMachine = snapshot.getString("preferredMachine") ?: ""
                    callback(prefGrinder, prefMachine)
                }
            }
        }

        return {
            coffeesReg.remove()
            recipesReg.remove()
            roastersReg.remove()
            customRegionsReg.remove()
            grinderProfilesReg.remove()
            userProfileReg?.remove()
        }
    }

    suspend fun saveEquipmentDefaults(userId: String, preferredGrinder: String, preferredMachine: String) {
        val docRef = db.collection("users").document(userId)
        val data = mapOf(
            "preferredGrinder" to preferredGrinder.trim(),
            "preferredMachine" to preferredMachine.trim(),
            "equipmentUpdatedAt" to System.currentTimeMillis()
        )
        docRef.set(data, SetOptions.merge()).await()
    }

    suspend fun saveGrinderProfile(userId: String, profile: GrinderLearningEntity) {
        val docRef = db.collection("users").document(userId)
            .collection("grinder_settings").document(grinderDocId(profile.grinderKey))
        val data = hashMapOf<String, Any?>(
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
            "activeSessionLastTimestamp" to profile.activeSessionLastTimestamp
        )
        docRef.set(data).await()
    }

    suspend fun deleteGrinderProfile(userId: String, grinderKey: String) {
        db.collection("users").document(userId)
            .collection("grinder_settings").document(grinderDocId(grinderKey)).delete().await()
    }

    suspend fun fetchGrinderProfiles(userId: String): List<GrinderLearningEntity> {
        val snap = db.collection("users").document(userId).collection("grinder_settings").get().await()
        return snap.documents.mapNotNull { doc ->
            try {
                val key = doc.getString("grinderKey") ?: doc.id
                if (key.isBlank()) return@mapNotNull null
                GrinderLearningEntity(
                    grinderKey = key,
                    grinderName = doc.getString("grinderName") ?: "",
                    secondsPerGrindUnit = doc.getDouble("secondsPerGrindUnit"),
                    sampleCount = (doc.getLong("sampleCount") ?: 0L).toInt().coerceAtLeast(0),
                    grindStep = doc.getDouble("grindStep") ?: 0.0,
                    minGrind = doc.getDouble("minGrind") ?: 0.0,
                    lastUpdated = doc.getLong("lastUpdated") ?: System.currentTimeMillis(),
                    baseSecondsPerGrindUnit = doc.getDouble("baseSecondsPerGrindUnit"),
                    baseSampleCount = (doc.getLong("baseSampleCount") ?: 0L).toInt().coerceAtLeast(0),
                    activeSessionKey = doc.getString("activeSessionKey") ?: "",
                    activeSessionLastTimestamp = doc.getLong("activeSessionLastTimestamp") ?: 0L
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    suspend fun saveCustomRegion(userId: String, region: CustomRegionEntity) {
        val docId = region.id.ifBlank { buildCustomRegionId(region.countryCanonical, region.regionCanonical) }
        val docRef = db.collection("users").document(userId)
            .collection("custom_regions").document(docId)
        val data = mapOf(
            "id" to docId,
            "countryCanonical" to region.countryCanonical,
            "regionCanonical" to region.regionCanonical,
            "isCustom" to true,
            "createdAt" to region.createdAt
        )
        docRef.set(data).await()
    }

    suspend fun saveCoffee(userId: String, coffee: CoffeeEntity) {
        val docRef = db.collection("users").document(userId)
            .collection("coffees").document(coffee.id)
        val data = mapOf(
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
        docRef.set(data).await()
    }

    suspend fun deleteCoffee(userId: String, coffeeId: String) {
        db.collection("users").document(userId)
            .collection("coffees").document(coffeeId).delete().await()
    }

    suspend fun saveRecipe(
        userId: String,
        recipe: RecipeEntity,
        coffee: CoffeeEntity? = null,
        authorName: String = "Coffee Barista"
    ) {
        val docRef = db.collection("users").document(userId)
            .collection("recipes").document(recipe.id)
        val data = mapOf(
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
            "waterPpm" to com.example.util.WaterPpmHelper.normalizeForStorage(recipe.waterPpm)
        )
        docRef.set(data).await()

        // Sync to public_recipes if isPublic is true (preserving existing starCount)
        val publicDocRef = db.collection("public_recipes").document(recipe.id)
        if (recipe.isPublic && coffee != null) {
            val existingSnap = try { publicDocRef.get().await() } catch (_: Exception) { null }
            val preservedStars = (existingSnap?.getLong("starCount") ?: 0L).toInt().coerceAtLeast(0)
            val publicData = mapOf(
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
                "waterPpm" to com.example.util.WaterPpmHelper.normalizeForStorage(recipe.waterPpm)
            )
            publicDocRef.set(publicData).await()
        } else if (!recipe.isPublic) {
            try {
                publicDocRef.delete().await()
            } catch (_: Exception) {
                // Ignore if didn't exist
            }
        }
    }

    suspend fun deleteRecipe(userId: String, recipeId: String) {
        db.collection("users").document(userId)
            .collection("recipes").document(recipeId).delete().await()
        try {
            db.collection("public_recipes").document(recipeId).delete().await()
        } catch (e: Exception) {
            // Ignore if not in public_recipes
        }
    }

    suspend fun deletePublicRecipe(recipeId: String): Boolean {
        return try {
            db.collection("public_recipes").document(recipeId).delete().await()
            true
        } catch (e: Exception) {
            Log.w(TAG, "Failed to delete public recipe: $recipeId", e)
            false
        }
    }

    suspend fun saveRoaster(userId: String, roaster: RoasterEntity) {
        val docRef = db.collection("users").document(userId)
            .collection("roasters").document(roaster.name)
        val data = mapOf(
            "name" to roaster.name,
            "bgHex" to roaster.bgHex,
            "textHex" to roaster.textHex,
            "chipHex" to roaster.chipHex,
            "orderIndex" to roaster.orderIndex
        )
        docRef.set(data).await()
    }

    suspend fun deleteRoaster(userId: String, roasterName: String) {
        db.collection("users").document(userId)
            .collection("roasters").document(roasterName).delete().await()
    }

    fun observePublicRecipes(): Flow<List<PublicRecipe>> = callbackFlow {
        val reg = db.collection("public_recipes")
            .whereEqualTo("isPublic", true)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Error listening to public recipes", error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val recipes = snapshot.documents.mapNotNull { doc ->
                        try {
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
                                recipeType = doc.getString("recipeType") ?: com.example.data.local.entity.RECIPE_TYPE_ESPRESSO,
                                brewMethod = doc.getString("brewMethod") ?: "",
                                targetWaterMl = doc.getString("targetWaterMl") ?: "",
                                pourStagesJson = doc.getString("pourStagesJson") ?: "",
                                waterPpm = com.example.util.WaterPpmHelper.normalizeForStorage(doc.getString("waterPpm") ?: "")
                            )
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed to parse public recipe", e)
                            null
                        }
                    }
                    trySend(recipes)
                }
            }
        awaitClose { reg.remove() }
    }

    /**
     * Checks `/public_recipes/{recipeId}/likes/{userId}` for each visible recipe ID.
     * Avoids requiring a Firestore collectionGroup index while enforcing 1 star per (recipeId, userId).
     */
    suspend fun fetchUserStarredRecipeIds(userId: String, recipeIds: List<String>): Set<String> {
        if (userId.isBlank() || recipeIds.isEmpty()) return emptySet()
        return try {
            coroutineScope {
                recipeIds.distinct().map { recipeId ->
                    async {
                        try {
                            val snap = db.collection("public_recipes")
                                .document(recipeId)
                                .collection("likes")
                                .document(userId)
                                .get()
                                .await()
                            if (snap.exists()) recipeId else null
                        } catch (_: Exception) {
                            null
                        }
                    }
                }.awaitAll().filterNotNull().toSet()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to fetch starred recipe IDs", e)
            emptySet()
        }
    }

    /**
     * Atomically toggles a user's star on [recipeId] using a Firestore transaction over
     * `/public_recipes/{recipeId}` and `/public_recipes/{recipeId}/likes/{userId}`.
     * Returns true if now starred, false if unstarred.
     */
    suspend fun toggleStarPublicRecipe(recipeId: String, userId: String): Boolean {
        val recipeRef = db.collection("public_recipes").document(recipeId)
        val likeRef = recipeRef.collection("likes").document(userId)
        return db.runTransaction { tx ->
            val likeSnap = tx.get(likeRef)
            val recipeSnap = tx.get(recipeRef)
            if (!recipeSnap.exists()) {
                throw IllegalStateException("Recipe no longer exists")
            }
            val currentStars = (recipeSnap.getLong("starCount") ?: 0L).toInt().coerceAtLeast(0)
            if (likeSnap.exists()) {
                tx.delete(likeRef)
                tx.update(
                    recipeRef,
                    mapOf(
                        "starCount" to (currentStars - 1).coerceAtLeast(0),
                        "updatedAt" to System.currentTimeMillis()
                    )
                )
                false
            } else {
                tx.set(
                    likeRef,
                    mapOf(
                        "userId" to userId,
                        "createdAt" to System.currentTimeMillis()
                    )
                )
                tx.update(
                    recipeRef,
                    mapOf(
                        "starCount" to currentStars + 1,
                        "updatedAt" to System.currentTimeMillis()
                    )
                )
                true
            }
        }.await()
    }

    suspend fun syncAllLocalToFirebase(
        userId: String,
        coffees: List<CoffeeEntity>,
        recipes: List<RecipeEntity>,
        roasters: List<RoasterEntity>,
        authorName: String = "Coffee Barista",
        customRegions: List<CustomRegionEntity> = emptyList(),
        grinderProfiles: List<GrinderLearningEntity> = emptyList()
    ) {
        coffees.forEach { saveCoffee(userId, it) }
        recipes.forEach { recipe ->
            val coffee = coffees.find { it.id == recipe.coffeeId }
            saveRecipe(userId, recipe, coffee, authorName)
        }
        roasters.forEach { saveRoaster(userId, it) }
        customRegions.forEach { saveCustomRegion(userId, it) }
        grinderProfiles.forEach { saveGrinderProfile(userId, it) }
    }

    suspend fun fetchCustomRegions(userId: String): List<CustomRegionEntity> {
        val snap = db.collection("users").document(userId).collection("custom_regions").get().await()
        return snap.documents.mapNotNull { doc ->
            try {
                val countryCanonical = doc.getString("countryCanonical") ?: ""
                val regionCanonical = doc.getString("regionCanonical") ?: ""
                if (countryCanonical.isBlank() || regionCanonical.isBlank()) return@mapNotNull null
                CustomRegionEntity(
                    id = doc.getString("id") ?: doc.id,
                    countryCanonical = countryCanonical,
                    regionCanonical = regionCanonical,
                    isCustom = doc.getBoolean("isCustom") ?: true,
                    createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    suspend fun fetchAllUserData(userId: String): Triple<List<CoffeeEntity>, List<RecipeEntity>, List<RoasterEntity>> {
        val userDoc = db.collection("users").document(userId)

        val coffeesSnap = userDoc.collection("coffees").get().await()
        val coffees = coffeesSnap.documents.mapNotNull { doc ->
            try {
                val rawOrigin = doc.getString("origin") ?: ""
                val c = doc.getString("originCountry") ?: com.example.data.local.entity.extractCountry(rawOrigin)
                val z = doc.getString("originZone") ?: com.example.data.local.entity.extractZone(rawOrigin)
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
                null
            }
        }

        val recipesSnap = userDoc.collection("recipes").get().await()
        val recipes = recipesSnap.documents.mapNotNull { doc ->
            try {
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
                    recipeType = doc.getString("recipeType") ?: com.example.data.local.entity.RECIPE_TYPE_ESPRESSO,
                    brewMethod = doc.getString("brewMethod") ?: "",
                    targetWaterMl = doc.getString("targetWaterMl") ?: "",
                    pourStagesJson = doc.getString("pourStagesJson") ?: "",
                    waterPpm = com.example.util.WaterPpmHelper.normalizeForStorage(doc.getString("waterPpm") ?: "")
                )
            } catch (e: Exception) {
                null
            }
        }

        val roastersSnap = userDoc.collection("roasters").get().await()
        val roasters = roastersSnap.documents.mapNotNull { doc ->
            try {
                RoasterEntity(
                    name = doc.getString("name") ?: doc.id,
                    bgHex = doc.getString("bgHex") ?: "#261E1A",
                    textHex = doc.getString("textHex") ?: "#F7F2EE",
                    chipHex = doc.getString("chipHex") ?: "#362E28",
                    orderIndex = (doc.getLong("orderIndex") ?: 0L).toInt()
                )
            } catch (e: Exception) {
                null
            }
        }

        return Triple(coffees, recipes, roasters)
    }
}
