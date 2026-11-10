package com.example.data.repository

import android.util.Log
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.model.PublicRecipe
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.channels.awaitClose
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
        onRoastersUpdated: (List<RoasterEntity>) -> Unit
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
                                yieldMl = doc.getString("yieldMl") ?: "40",
                                time = doc.getString("time") ?: "",
                                grindSetting = doc.getString("grindSetting") ?: "",
                                roast = doc.getString("roast") ?: "Espresso",
                                notes = doc.getString("notes") ?: "",
                                isPublic = doc.getBoolean("isPublic") ?: false,
                                orderIndex = (doc.getLong("orderIndex") ?: 0L).toInt()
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

        return {
            coffeesReg.remove()
            recipesReg.remove()
            roastersReg.remove()
        }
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
            "roast" to recipe.roast,
            "notes" to recipe.notes,
            "isPublic" to recipe.isPublic,
            "orderIndex" to recipe.orderIndex
        )
        docRef.set(data).await()

        // Sync to public_recipes if isPublic is true
        val publicDocRef = db.collection("public_recipes").document(recipe.id)
        if (recipe.isPublic && coffee != null) {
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
                "createdAt" to coffee.createdAt,
                "updatedAt" to System.currentTimeMillis()
            )
            publicDocRef.set(publicData).await()
        } else if (!recipe.isPublic) {
            try {
                publicDocRef.delete().await()
            } catch (e: Exception) {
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

    suspend fun deletePublicRecipe(recipeId: String) {
        try {
            db.collection("public_recipes").document(recipeId).delete().await()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to delete public recipe: $recipeId", e)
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
                                yieldMl = doc.getString("yieldMl") ?: "40",
                                time = doc.getString("time") ?: "",
                                grindSetting = doc.getString("grindSetting") ?: "",
                                roast = doc.getString("roast") ?: "Espresso",
                                notes = doc.getString("notes") ?: "",
                                isPublic = doc.getBoolean("isPublic") ?: true,
                                createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis(),
                                updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis()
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

    suspend fun syncAllLocalToFirebase(
        userId: String,
        coffees: List<CoffeeEntity>,
        recipes: List<RecipeEntity>,
        roasters: List<RoasterEntity>,
        authorName: String = "Coffee Barista"
    ) {
        coffees.forEach { saveCoffee(userId, it) }
        recipes.forEach { recipe ->
            val coffee = coffees.find { it.id == recipe.coffeeId }
            saveRecipe(userId, recipe, coffee, authorName)
        }
        roasters.forEach { saveRoaster(userId, it) }
    }

    suspend fun fetchAllUserData(userId: String): Triple<List<CoffeeEntity>, List<RecipeEntity>, List<RoasterEntity>> {
        val userDoc = db.collection("users").document(userId)

        val coffeesSnap = userDoc.collection("coffees").get().await()
        val coffees = coffeesSnap.documents.mapNotNull { doc ->
            try {
                val rawOrigin = doc.getString("origin") ?: ""
                val c = doc.getString("originCountry") ?: com.example.data.local.entity.extractCountry(rawOrigin)
                val z = doc.getString("originZone") ?: com.example.data.local.entity.extractZone(rawOrigin)
                CoffeeEntity(
                    id = doc.getString("id") ?: doc.id,
                    roaster = doc.getString("roaster") ?: "",
                    name = doc.getString("name") ?: "",
                    originCountry = c,
                    originZone = z,
                    origin = rawOrigin,
                    process = doc.getString("process") ?: "",
                    variety = doc.getString("variety") ?: "",
                    notes = doc.getString("notes") ?: "",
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
                    yieldMl = doc.getString("yieldMl") ?: "40",
                    time = doc.getString("time") ?: "",
                    grindSetting = doc.getString("grindSetting") ?: "",
                    roast = doc.getString("roast") ?: "Espresso",
                    notes = doc.getString("notes") ?: "",
                    isPublic = doc.getBoolean("isPublic") ?: false,
                    orderIndex = (doc.getLong("orderIndex") ?: 0L).toInt()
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
