package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RecipeEntity
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.UUID

class FirestoreCoffeeRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun saveCoffee_validDigitalPassport_persistsAndReadsForOwner() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val repo = FirestoreCoffeeRepository(firestore)
        val coffeeId = "coffee-${UUID.randomUUID()}"
        val passport = "https://guido.ro/passport/aroresa?lot=2026"

        withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.saveCoffee(
                aliceUid,
                CoffeeEntity(
                    id = coffeeId,
                    roaster = "Guido",
                    name = "Aroresa",
                    originCountry = "Ethiopia",
                    originZone = "Sidama",
                    origin = "Ethiopia · Sidama",
                    process = "Washed",
                    variety = "Heirloom",
                    notes = "Papaya",
                    digitalPassportUrl = passport
                )
            )
            val (coffees, _, _) = repo.fetchAllUserData(aliceUid)
            val saved = coffees.firstOrNull { it.id == coffeeId }
            assertNotNull(saved)
            assertEquals(passport, saved!!.digitalPassportUrl)
        }
    }

    @Test
    fun saveCoffee_unsafePassportScheme_failsWithPermissionDenied() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val repo = FirestoreCoffeeRepository(firestore)
        val coffeeId = "coffee-bad-${UUID.randomUUID()}"

        try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                repo.saveCoffee(
                    aliceUid,
                    CoffeeEntity(
                        id = coffeeId,
                        roaster = "Guido",
                        name = "Aroresa",
                        origin = "Ethiopia",
                        process = "Washed",
                        variety = "Heirloom",
                        notes = "Papaya",
                        digitalPassportUrl = "javascript:alert(1)"
                    )
                )
            }
            fail("Expected PERMISSION_DENIED for unsafe digitalPassportUrl")
        } catch (e: Exception) {
            val fsEx = e.unwrapFirestoreException()
            assertNotNull("Expected FirebaseFirestoreException, got $e", fsEx)
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx!!.code)
        }
    }

    @Test
    fun fetchUserData_crossUserAndUnauthenticated_failWithPermissionDenied() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        signInTestUser(BOB_EMAIL)
        val repo = FirestoreCoffeeRepository(firestore)

        try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                repo.fetchAllUserData(aliceUid)
            }
            fail("Expected cross-user read to fail with PERMISSION_DENIED")
        } catch (e: Exception) {
            val fsEx = e.unwrapFirestoreException()
            assertNotNull("Expected FirebaseFirestoreException, got $e", fsEx)
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx!!.code)
        }

        auth.signOut()
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                repo.fetchAllUserData(aliceUid)
            }
            fail("Expected unauthenticated read to fail with PERMISSION_DENIED")
        } catch (e: Exception) {
            val fsEx = e.unwrapFirestoreException()
            assertNotNull("Expected FirebaseFirestoreException, got $e", fsEx)
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx!!.code)
        }
    }

    @Test
    fun toggleStarPublicRecipe_atomicVoteAndObservePublicRecipes() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val repo = FirestoreCoffeeRepository(firestore)
        val coffeeId = "c-pub-${UUID.randomUUID()}"
        val recipeId = "r-pub-${UUID.randomUUID()}"

        val coffee = CoffeeEntity(
            id = coffeeId,
            roaster = "Dropshoot",
            name = "Acalem",
            originCountry = "Ethiopia",
            originZone = "Guji",
            origin = "Ethiopia · Guji",
            process = "Natural",
            variety = "Heirloom",
            notes = "Peach"
        )
        val recipe = RecipeEntity(
            id = recipeId,
            coffeeId = coffeeId,
            grinder = "Mignon",
            machine = "Lelit Anna",
            dose = "18.2",
            yieldMl = "40",
            time = "28",
            isPublic = true
        )

        withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.saveCoffee(aliceUid, coffee)
            repo.saveRecipe(aliceUid, recipe, coffee, "Alice")
        }

        val bobUid = signInTestUser(BOB_EMAIL)
        val starred = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.toggleStarPublicRecipe(recipeId, bobUid)
        }
        assertTrue(starred)

        val starredIds = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.fetchUserStarredRecipeIds(bobUid, listOf(recipeId))
        }
        assertTrue(starredIds.contains(recipeId))

        val publicAfterStar = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observePublicRecipes().first { page -> page.recipes.any { it.id == recipeId && it.starCount == 1 } }
        }
        assertEquals(1, publicAfterStar.recipes.first { it.id == recipeId }.starCount)

        val unstarred = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.toggleStarPublicRecipe(recipeId, bobUid)
        }
        assertFalse(unstarred)

        val publicAfterUnstar = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observePublicRecipes().first { page -> page.recipes.any { it.id == recipeId && it.starCount == 0 } }
        }
        assertEquals(0, publicAfterUnstar.recipes.first { it.id == recipeId }.starCount)
    }

    private companion object {
        const val ALICE_EMAIL = "alice_coffee@test.com"
        const val BOB_EMAIL = "bob_coffee@test.com"
        const val DEFAULT_TIMEOUT_MS = 8000L
        const val FLOW_TIMEOUT_MS = 5000L
    }
}
