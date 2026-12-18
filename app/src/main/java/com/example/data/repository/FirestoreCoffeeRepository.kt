package com.example.data.repository

import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.CustomRegionEntity
import com.example.data.local.entity.GrinderLearningEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.buildCustomRegionId
import com.example.data.model.PublicRecipe
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.WriteBatch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

private const val TAG = "FirestoreCoffeeRepo"

data class PublicRecipesPage(
    val recipes: List<PublicRecipe>,
    val lastVisible: DocumentSnapshot?,
    val hasMore: Boolean
)

class FirestoreCoffeeRepository(
    private val db: FirebaseFirestore
) {
    companion object {
        const val PUBLIC_RECIPES_PAGE_SIZE = 25
        // Leave headroom below Firestore's 500-operation WriteBatch limit.
        const val MAX_BATCH_OPS = 450
    }

    private suspend fun commitWriteOps(ops: List<(WriteBatch) -> Unit>, userId: String, path: String) {
        if (ops.isEmpty()) return
        for (chunk in ops.chunked(MAX_BATCH_OPS)) {
            val batch = db.batch()
            chunk.forEach { applyOp -> applyOp(batch) }
            try {
                batch.commit().await()
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                FirestoreErrorHandler.handle(e, FirestoreOperationType.WRITE, path, userId)
                throw e
            }
        }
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
        val validUid = FirestoreErrorHandler.requireValidUserId(userId)
        val userDoc = db.collection("users").document(validUid)

        val coffeesReg: ListenerRegistration = userDoc.collection("coffees")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    FirestoreErrorHandler.handle(error, FirestoreOperationType.LIST, "users/$validUid/coffees", validUid)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    onCoffeesUpdated(snapshot.documents.mapNotNull { FirestoreDocumentMappers.coffeeFromDoc(it, TAG) })
                }
            }

        val recipesReg: ListenerRegistration = userDoc.collection("recipes")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    FirestoreErrorHandler.handle(error, FirestoreOperationType.LIST, "users/$validUid/recipes", validUid)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    onRecipesUpdated(snapshot.documents.mapNotNull { FirestoreDocumentMappers.recipeFromDoc(it, TAG) })
                }
            }

        val roastersReg: ListenerRegistration = userDoc.collection("roasters")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    FirestoreErrorHandler.handle(error, FirestoreOperationType.LIST, "users/$validUid/roasters", validUid)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    onRoastersUpdated(snapshot.documents.mapNotNull { FirestoreDocumentMappers.roasterFromDoc(it, TAG) })
                }
            }

        val customRegionsReg: ListenerRegistration = userDoc.collection("custom_regions")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    FirestoreErrorHandler.handle(error, FirestoreOperationType.LIST, "users/$validUid/custom_regions", validUid)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    onCustomRegionsUpdated(snapshot.documents.mapNotNull { FirestoreDocumentMappers.customRegionFromDoc(it, TAG) })
                }
            }

        val grinderProfilesReg: ListenerRegistration = userDoc.collection("grinder_settings")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    FirestoreErrorHandler.handle(error, FirestoreOperationType.LIST, "users/$validUid/grinder_settings", validUid)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    onGrinderProfilesUpdated(snapshot.documents.mapNotNull { FirestoreDocumentMappers.grinderProfileFromDoc(it, TAG) })
                }
            }

        val userProfileReg: ListenerRegistration? = onEquipmentDefaultsUpdated?.let { callback ->
            userDoc.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    FirestoreErrorHandler.handle(error, FirestoreOperationType.GET, "users/$validUid", validUid)
                    return@addSnapshotListener
                }
                if (snapshot != null && snapshot.exists()) {
                    callback(
                        snapshot.getString("preferredGrinder") ?: "",
                        snapshot.getString("preferredMachine") ?: ""
                    )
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
        val validUid = FirestoreErrorHandler.requireValidUserId(userId)
        val data = mapOf(
            "preferredGrinder" to preferredGrinder.trim().take(200),
            "preferredMachine" to preferredMachine.trim().take(200),
            "equipmentUpdatedAt" to System.currentTimeMillis()
        )
        db.collection("users").document(validUid).set(data, SetOptions.merge()).await()
    }

    suspend fun saveGrinderProfile(userId: String, profile: GrinderLearningEntity) {
        val validUid = FirestoreErrorHandler.requireValidUserId(userId)
        db.collection("users").document(validUid)
            .collection("grinder_settings")
            .document(FirestoreDocumentMappers.grinderDocId(profile.grinderKey))
            .set(FirestoreDocumentMappers.grinderProfileToMap(profile))
            .await()
    }

    suspend fun syncGrinderProfilesBatch(userId: String, profiles: List<GrinderLearningEntity>) {
        if (profiles.isEmpty()) return
        val validUid = FirestoreErrorHandler.requireValidUserId(userId)
        val col = db.collection("users").document(validUid).collection("grinder_settings")
        val ops = mutableListOf<(WriteBatch) -> Unit>()
        profiles.forEach { profile ->
            val ref = col.document(FirestoreDocumentMappers.grinderDocId(profile.grinderKey))
            val payload = FirestoreDocumentMappers.grinderProfileToMap(profile)
            ops.add { batch -> batch.set(ref, payload) }
        }
        commitWriteOps(ops, validUid, "users/$validUid/grinder_settings")
    }

    suspend fun deleteGrinderProfile(userId: String, grinderKey: String) {
        val validUid = FirestoreErrorHandler.requireValidUserId(userId)
        db.collection("users").document(validUid)
            .collection("grinder_settings")
            .document(FirestoreDocumentMappers.grinderDocId(grinderKey))
            .delete()
            .await()
    }

    suspend fun fetchGrinderProfiles(userId: String): List<GrinderLearningEntity> {
        val validUid = FirestoreErrorHandler.requireValidUserId(userId)
        val snap = db.collection("users").document(validUid).collection("grinder_settings").get().await()
        return snap.documents.mapNotNull { FirestoreDocumentMappers.grinderProfileFromDoc(it) }
    }

    suspend fun saveCustomRegion(userId: String, region: CustomRegionEntity) {
        val validUid = FirestoreErrorHandler.requireValidUserId(userId)
        val docId = region.id.ifBlank { buildCustomRegionId(region.countryCanonical, region.regionCanonical) }
        db.collection("users").document(validUid)
            .collection("custom_regions").document(docId)
            .set(FirestoreDocumentMappers.customRegionToMap(docId, region))
            .await()
    }

    suspend fun deleteCustomRegion(userId: String, regionId: String) {
        val validUid = FirestoreErrorHandler.requireValidUserId(userId)
        if (regionId.isBlank()) return
        db.collection("users").document(validUid)
            .collection("custom_regions").document(regionId).delete().await()
    }

    suspend fun saveCoffee(userId: String, coffee: CoffeeEntity) {
        val validUid = FirestoreErrorHandler.requireValidUserId(userId)
        db.collection("users").document(validUid)
            .collection("coffees").document(coffee.id)
            .set(FirestoreDocumentMappers.coffeeToMap(coffee))
            .await()
    }

    suspend fun deleteCoffee(userId: String, coffeeId: String) {
        val validUid = FirestoreErrorHandler.requireValidUserId(userId)
        val userDoc = db.collection("users").document(validUid)
        val childRecipes = try {
            userDoc.collection("recipes").whereEqualTo("coffeeId", coffeeId).get().await().documents
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            FirestoreErrorHandler.handle(e, FirestoreOperationType.LIST, "users/$validUid/recipes", validUid)
            emptyList()
        }
        val publicIdsToDelete = childRecipes.filter { it.getBoolean("isPublic") == true }.map { it.id }
        val ops = buildList<(WriteBatch) -> Unit> {
            add { batch -> batch.delete(userDoc.collection("coffees").document(coffeeId)) }
            childRecipes.forEach { doc ->
                add { batch -> batch.delete(userDoc.collection("recipes").document(doc.id)) }
            }
        }
        commitWriteOps(ops, validUid, "users/$validUid/coffees/$coffeeId")
        publicIdsToDelete.forEach { recipeId -> FirestorePublicRecipesHelper.deleteBestEffort(db, recipeId) }
    }

    suspend fun saveRecipe(
        userId: String,
        recipe: RecipeEntity,
        coffee: CoffeeEntity? = null,
        authorName: String = "Coffee Barista",
        deletePublicIfUnpublished: Boolean = true
    ) {
        val validUid = FirestoreErrorHandler.requireValidUserId(userId)
        db.collection("users").document(validUid)
            .collection("recipes").document(recipe.id)
            .set(FirestoreDocumentMappers.recipeToMap(recipe))
            .await()
        FirestorePublicRecipesHelper.upsertOrDeletePublicRecipe(
            db, validUid, recipe, coffee, authorName, deletePublicIfUnpublished
        )
    }

    suspend fun deleteRecipe(userId: String, recipeId: String, wasPublic: Boolean = true) {
        val validUid = FirestoreErrorHandler.requireValidUserId(userId)
        db.collection("users").document(validUid)
            .collection("recipes").document(recipeId).delete().await()
        if (wasPublic) FirestorePublicRecipesHelper.deleteBestEffort(db, recipeId)
    }

    suspend fun deletePublicRecipe(recipeId: String): Boolean =
        FirestorePublicRecipesHelper.deletePublicRecipe(db, recipeId)

    suspend fun saveRoaster(userId: String, roaster: RoasterEntity) {
        val validUid = FirestoreErrorHandler.requireValidUserId(userId)
        db.collection("users").document(validUid)
            .collection("roasters").document(roaster.name)
            .set(FirestoreDocumentMappers.roasterToMap(roaster))
            .await()
    }

    suspend fun deleteRoaster(userId: String, roasterName: String) {
        val validUid = FirestoreErrorHandler.requireValidUserId(userId)
        db.collection("users").document(validUid)
            .collection("roasters").document(roasterName).delete().await()
    }

    fun observePublicRecipes(limit: Int = PUBLIC_RECIPES_PAGE_SIZE): Flow<PublicRecipesPage> =
        FirestorePublicRecipesHelper.observePage(db, limit)

    suspend fun fetchPublicRecipesPage(
        pageSize: Int = PUBLIC_RECIPES_PAGE_SIZE,
        startAfterDoc: DocumentSnapshot? = null
    ): PublicRecipesPage =
        FirestorePublicRecipesHelper.fetchPage(db, pageSize, startAfterDoc)

    suspend fun fetchUserStarredRecipeIds(
        userId: String,
        recipeIds: List<String>,
        alreadyCheckedIds: Set<String> = emptySet()
    ): Set<String> =
        FirestorePublicRecipesHelper.fetchStarredIds(db, userId, recipeIds, alreadyCheckedIds)

    suspend fun toggleStarPublicRecipe(recipeId: String, userId: String): Boolean =
        FirestorePublicRecipesHelper.toggleStar(db, recipeId, userId)

    suspend fun syncAllLocalToFirebase(
        userId: String,
        coffees: List<CoffeeEntity>,
        recipes: List<RecipeEntity>,
        roasters: List<RoasterEntity>,
        authorName: String = "Coffee Barista",
        customRegions: List<CustomRegionEntity> = emptyList(),
        grinderProfiles: List<GrinderLearningEntity> = emptyList(),
        previouslyPublicRecipeIds: Set<String> = emptySet()
    ) {
        val validUid = FirestoreErrorHandler.requireValidUserId(userId)
        val userDoc = db.collection("users").document(validUid)
        val ops = buildList<(WriteBatch) -> Unit> {
            coffees.forEach { coffee ->
                val ref = userDoc.collection("coffees").document(coffee.id)
                val payload = FirestoreDocumentMappers.coffeeToMap(coffee)
                add { batch -> batch.set(ref, payload) }
            }
            recipes.forEach { recipe ->
                val ref = userDoc.collection("recipes").document(recipe.id)
                val payload = FirestoreDocumentMappers.recipeToMap(recipe)
                add { batch -> batch.set(ref, payload) }
            }
            roasters.forEach { roaster ->
                val ref = userDoc.collection("roasters").document(roaster.name)
                val payload = FirestoreDocumentMappers.roasterToMap(roaster)
                add { batch -> batch.set(ref, payload) }
            }
            customRegions.forEach { region ->
                val docId = region.id.ifBlank { buildCustomRegionId(region.countryCanonical, region.regionCanonical) }
                val ref = userDoc.collection("custom_regions").document(docId)
                val payload = FirestoreDocumentMappers.customRegionToMap(docId, region)
                add { batch -> batch.set(ref, payload) }
            }
            grinderProfiles.forEach { profile ->
                val ref = userDoc.collection("grinder_settings").document(FirestoreDocumentMappers.grinderDocId(profile.grinderKey))
                val payload = FirestoreDocumentMappers.grinderProfileToMap(profile)
                add { batch -> batch.set(ref, payload) }
            }
        }
        commitWriteOps(ops, validUid, "users/$validUid")

        val coffeesById = coffees.associateBy { it.id }
        recipes.forEach { recipe ->
            FirestorePublicRecipesHelper.upsertOrDeletePublicRecipe(
                db = db,
                userId = validUid,
                recipe = recipe,
                coffee = coffeesById[recipe.coffeeId],
                authorName = authorName,
                deletePublicIfUnpublished = recipe.id in previouslyPublicRecipeIds
            )
        }
    }

    suspend fun fetchCustomRegions(userId: String): List<CustomRegionEntity> {
        val validUid = FirestoreErrorHandler.requireValidUserId(userId)
        val snap = db.collection("users").document(validUid).collection("custom_regions").get().await()
        return snap.documents.mapNotNull { FirestoreDocumentMappers.customRegionFromDoc(it) }
    }

    suspend fun fetchAllUserData(userId: String): Triple<List<CoffeeEntity>, List<RecipeEntity>, List<RoasterEntity>> {
        val validUid = FirestoreErrorHandler.requireValidUserId(userId)
        val userDoc = db.collection("users").document(validUid)
        return coroutineScope {
            val coffeesDef = async { userDoc.collection("coffees").get().await() }
            val recipesDef = async { userDoc.collection("recipes").get().await() }
            val roastersDef = async { userDoc.collection("roasters").get().await() }
            Triple(
                coffeesDef.await().documents.mapNotNull { FirestoreDocumentMappers.coffeeFromDoc(it) },
                recipesDef.await().documents.mapNotNull { FirestoreDocumentMappers.recipeFromDoc(it) },
                roastersDef.await().documents.mapNotNull { FirestoreDocumentMappers.roasterFromDoc(it) }
            )
        }
    }
}
