package com.example.data.repository

import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.model.PublicRecipeValidator
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

private const val PUBLIC_TAG = "FirestorePublicRepo"

internal object FirestorePublicRecipesHelper {

    suspend fun upsertOrDeletePublicRecipe(
        db: FirebaseFirestore,
        userId: String,
        recipe: RecipeEntity,
        coffee: CoffeeEntity?,
        authorName: String,
        deletePublicIfUnpublished: Boolean
    ) {
        val publicDocRef = db.collection("public_recipes").document(recipe.id)
        val hasRequired = PublicRecipeValidator.isCompleteForCommunity(recipe)
        if (recipe.isPublic && coffee != null && hasRequired) {
            val existingSnap = try {
                publicDocRef.get().await()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                null
            }
            val preservedStars = (existingSnap?.getLong("starCount") ?: 0L).toInt().coerceAtLeast(0)
            val preservedCreatedAt = existingSnap?.getLong("createdAt") ?: coffee.createdAt
            val payload = FirestoreDocumentMappers.publicRecipeToMap(
                userId, recipe, coffee, authorName, preservedStars
            ).toMutableMap().apply {
                this["createdAt"] = preservedCreatedAt
            }
            publicDocRef.set(payload).await()
        } else if (deletePublicIfUnpublished) {
            deleteBestEffort(db, recipe.id)
        }
    }

    suspend fun deleteBestEffort(db: FirebaseFirestore, recipeId: String) {
        try {
            db.collection("public_recipes").document(recipeId).delete().await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            // Expected when recipe was never published or already deleted
        }
    }

    suspend fun deletePublicRecipe(db: FirebaseFirestore, recipeId: String): Boolean {
        return try {
            db.collection("public_recipes").document(recipeId).delete().await()
            true
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            FirestoreErrorHandler.handle(e, FirestoreOperationType.DELETE, "public_recipes/$recipeId")
            false
        }
    }

    fun observePage(db: FirebaseFirestore, limit: Int): Flow<PublicRecipesPage> = callbackFlow {
        val cappedLimit = limit.coerceIn(1, 200).toLong()
        val reg = db.collection("public_recipes")
            .whereEqualTo("isPublic", true)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(cappedLimit)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    FirestoreErrorHandler.handle(error, FirestoreOperationType.LIST, "public_recipes")
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val items = snapshot.documents.mapNotNull { FirestoreDocumentMappers.publicRecipeFromDoc(it, PUBLIC_TAG) }
                    trySend(
                        PublicRecipesPage(
                            recipes = items,
                            lastVisible = snapshot.documents.lastOrNull(),
                            hasMore = snapshot.documents.size >= cappedLimit.toInt()
                        )
                    )
                }
            }
        awaitClose { reg.remove() }
    }

    suspend fun fetchPage(
        db: FirebaseFirestore,
        pageSize: Int,
        startAfterDoc: DocumentSnapshot?
    ): PublicRecipesPage {
        val cappedSize = pageSize.coerceIn(1, 100).toLong()
        var query: Query = db.collection("public_recipes")
            .whereEqualTo("isPublic", true)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(cappedSize)
        if (startAfterDoc != null) {
            query = query.startAfter(startAfterDoc)
        }
        val snapshot = query.get().await()
        val items = snapshot.documents.mapNotNull { FirestoreDocumentMappers.publicRecipeFromDoc(it, PUBLIC_TAG) }
        return PublicRecipesPage(
            recipes = items,
            lastVisible = snapshot.documents.lastOrNull(),
            hasMore = snapshot.documents.size >= cappedSize.toInt()
        )
    }

    suspend fun fetchStarredIds(
        db: FirebaseFirestore,
        userId: String,
        recipeIds: List<String>,
        alreadyCheckedIds: Set<String>
    ): Set<String> {
        val validUid = try {
            FirestoreErrorHandler.requireValidUserId(userId)
        } catch (_: IllegalArgumentException) {
            return emptySet()
        }
        val toFetch = recipeIds.distinct().filter { it !in alreadyCheckedIds }
        if (toFetch.isEmpty()) return emptySet()
        return try {
            coroutineScope {
                toFetch.map { recipeId ->
                    async {
                        try {
                            val snap = db.collection("public_recipes")
                                .document(recipeId)
                                .collection("likes")
                                .document(validUid)
                                .get()
                                .await()
                            if (snap.exists()) recipeId else null
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (_: Exception) {
                            null
                        }
                    }
                }.awaitAll().filterNotNull().toSet()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            FirestoreErrorHandler.handle(e, FirestoreOperationType.GET, "public_recipes/*/likes/$validUid", validUid)
            emptySet()
        }
    }

    suspend fun toggleStar(db: FirebaseFirestore, recipeId: String, userId: String): Boolean {
        val validUid = FirestoreErrorHandler.requireValidUserId(userId)
        val recipeRef = db.collection("public_recipes").document(recipeId)
        val likeRef = recipeRef.collection("likes").document(validUid)
        return db.runTransaction { tx ->
            val likeSnap = tx.get(likeRef)
            val recipeSnap = tx.get(recipeRef)
            if (!recipeSnap.exists()) {
                throw IllegalStateException("Recipe no longer exists")
            }
            val currentStars = (recipeSnap.getLong("starCount") ?: 0L).toInt().coerceAtLeast(0)
            val now = System.currentTimeMillis()
            if (likeSnap.exists()) {
                tx.delete(likeRef)
                tx.update(recipeRef, mapOf("starCount" to (currentStars - 1).coerceAtLeast(0), "updatedAt" to now))
                false
            } else {
                tx.set(likeRef, mapOf("userId" to validUid, "createdAt" to now))
                tx.update(recipeRef, mapOf("starCount" to currentStars + 1, "updatedAt" to now))
                true
            }
        }.await()
    }
}
