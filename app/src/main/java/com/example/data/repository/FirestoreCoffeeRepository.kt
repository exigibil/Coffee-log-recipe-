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
                    onCoffeesUpdated(snapshot.documents.mapNotNull { FirestoreDocumentMappers.coffeeFromDoc(it, TAG) })
                }
            }

        val recipesReg: ListenerRegistration = userDoc.collection("recipes")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Error listening to recipes", error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    onRecipesUpdated(snapshot.documents.mapNotNull { FirestoreDocumentMappers.recipeFromDoc(it, TAG) })
                }
            }

        val roastersReg: ListenerRegistration = userDoc.collection("roasters")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Error listening to roasters", error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    onRoastersUpdated(snapshot.documents.mapNotNull { FirestoreDocumentMappers.roasterFromDoc(it, TAG) })
                }
            }

        val customRegionsReg: ListenerRegistration = userDoc.collection("custom_regions")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Error listening to custom_regions", error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    onCustomRegionsUpdated(snapshot.documents.mapNotNull { FirestoreDocumentMappers.customRegionFromDoc(it, TAG) })
                }
            }

        val grinderProfilesReg: ListenerRegistration = userDoc.collection("grinder_settings")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Error listening to grinder_settings", error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    onGrinderProfilesUpdated(snapshot.documents.mapNotNull { FirestoreDocumentMappers.grinderProfileFromDoc(it, TAG) })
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
            .collection("grinder_settings").document(FirestoreDocumentMappers.grinderDocId(profile.grinderKey))
        docRef.set(FirestoreDocumentMappers.grinderProfileToMap(profile)).await()
    }

    suspend fun deleteGrinderProfile(userId: String, grinderKey: String) {
        db.collection("users").document(userId)
            .collection("grinder_settings").document(FirestoreDocumentMappers.grinderDocId(grinderKey)).delete().await()
    }

    suspend fun fetchGrinderProfiles(userId: String): List<GrinderLearningEntity> {
        val snap = db.collection("users").document(userId).collection("grinder_settings").get().await()
        return snap.documents.mapNotNull { FirestoreDocumentMappers.grinderProfileFromDoc(it) }
    }

    suspend fun saveCustomRegion(userId: String, region: CustomRegionEntity) {
        val docId = region.id.ifBlank { buildCustomRegionId(region.countryCanonical, region.regionCanonical) }
        val docRef = db.collection("users").document(userId)
            .collection("custom_regions").document(docId)
        docRef.set(FirestoreDocumentMappers.customRegionToMap(docId, region)).await()
    }

    suspend fun deleteCustomRegion(userId: String, regionId: String) {
        if (regionId.isBlank()) return
        db.collection("users").document(userId)
            .collection("custom_regions").document(regionId).delete().await()
    }

    suspend fun saveCoffee(userId: String, coffee: CoffeeEntity) {
        val docRef = db.collection("users").document(userId)
            .collection("coffees").document(coffee.id)
        docRef.set(FirestoreDocumentMappers.coffeeToMap(coffee)).await()
    }

    suspend fun deleteCoffee(userId: String, coffeeId: String) {
        val userDoc = db.collection("users").document(userId)
        userDoc.collection("coffees").document(coffeeId).delete().await()
        try {
            val childRecipes = userDoc.collection("recipes")
                .whereEqualTo("coffeeId", coffeeId)
                .get()
                .await()
            childRecipes.documents.forEach { doc ->
                deleteRecipe(userId, doc.id)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to sweep child recipes for deleted coffee $coffeeId", e)
        }
    }

    suspend fun saveRecipe(
        userId: String,
        recipe: RecipeEntity,
        coffee: CoffeeEntity? = null,
        authorName: String = "Coffee Barista"
    ) {
        val docRef = db.collection("users").document(userId)
            .collection("recipes").document(recipe.id)
        docRef.set(FirestoreDocumentMappers.recipeToMap(recipe)).await()

        val publicDocRef = db.collection("public_recipes").document(recipe.id)
        if (recipe.isPublic && coffee != null) {
            val existingSnap = try { publicDocRef.get().await() } catch (_: Exception) { null }
            val preservedStars = (existingSnap?.getLong("starCount") ?: 0L).toInt().coerceAtLeast(0)
            publicDocRef.set(
                FirestoreDocumentMappers.publicRecipeToMap(userId, recipe, coffee, authorName, preservedStars)
            ).await()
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
        } catch (_: Exception) {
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
        docRef.set(FirestoreDocumentMappers.roasterToMap(roaster)).await()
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
                    trySend(snapshot.documents.mapNotNull { FirestoreDocumentMappers.publicRecipeFromDoc(it, TAG) })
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
        return snap.documents.mapNotNull { FirestoreDocumentMappers.customRegionFromDoc(it) }
    }

    suspend fun fetchAllUserData(userId: String): Triple<List<CoffeeEntity>, List<RecipeEntity>, List<RoasterEntity>> {
        val userDoc = db.collection("users").document(userId)

        val coffeesSnap = userDoc.collection("coffees").get().await()
        val coffees = coffeesSnap.documents.mapNotNull { FirestoreDocumentMappers.coffeeFromDoc(it) }

        val recipesSnap = userDoc.collection("recipes").get().await()
        val recipes = recipesSnap.documents.mapNotNull { FirestoreDocumentMappers.recipeFromDoc(it) }

        val roastersSnap = userDoc.collection("roasters").get().await()
        val roasters = roastersSnap.documents.mapNotNull { FirestoreDocumentMappers.roasterFromDoc(it) }

        return Triple(coffees, recipes, roasters)
    }
}
