package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.CustomRegionEntity
import com.example.data.local.entity.GrinderLearningEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.model.PublicRecipe
import com.example.data.repository.FirestoreErrorHandler
import com.example.data.repository.FirestoreOperationType
import com.example.ui.computeSyncDelta
import com.example.ui.dialogs.CommunityRecipesDialog
import com.example.ui.mergePublicRecipePages
import com.example.ui.theme.CoffeeLogTheme
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h760dp")
class FirestoreOptimizationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun testRequireValidUserIdRejectsBlankAndInvalidCharacters() {
        assertEquals("user_123-abc", FirestoreErrorHandler.requireValidUserId(" user_123-abc "))
        listOf("", "   ", "bad/uid", "bad.uid", "a".repeat(129)).forEach { invalid ->
            var threw = false
            try {
                FirestoreErrorHandler.requireValidUserId(invalid)
            } catch (_: IllegalArgumentException) {
                threw = true
            }
            assertTrue("Expected rejection for '$invalid'", threw)
        }
    }

    @Test
    fun testFormatErrorJsonProducesStructuredPayloadWithoutEmail() {
        val jsonStr = FirestoreErrorHandler.formatErrorJson(
            exception = IllegalStateException("Permission denied"),
            operationType = FirestoreOperationType.LIST,
            path = "public_recipes",
            userId = "uid-abc"
        )
        val obj = JSONObject(jsonStr)
        assertEquals("Permission denied", obj.getString("error"))
        assertEquals("list", obj.getString("operationType"))
        assertEquals("public_recipes", obj.getString("path"))
        assertTrue(obj.getBoolean("isAuthenticated"))
        assertEquals("uid-abc", obj.getString("userId"))
        assertFalse(obj.has("email"))
    }

    @Test
    fun testComputeSyncDeltaSkipsUnchangedEntities() {
        val coffee1 = CoffeeEntity(
            id = "c1", roaster = "Guido", name = "Aroresa", origin = "Ethiopia",
            process = "Washed", variety = "Heirloom", notes = "Jasmine"
        )
        val coffee2 = CoffeeEntity(
            id = "c2", roaster = "Dropshot", name = "Huila", origin = "Colombia",
            process = "Washed", variety = "Caturra", notes = "Caramel"
        )
        val recipe1 = RecipeEntity(id = "r1", coffeeId = "c1", dose = "18", yieldMl = "40", time = "28s", grinder = "DF64")
        val recipe2Modified = recipe1.copy(time = "30s")
        val roaster1 = RoasterEntity(name = "Guido", bgHex = "#261E1A", textHex = "#F7F2EE", chipHex = "#362E28")
        val region1 = CustomRegionEntity(id = "rwanda__gisagara", countryCanonical = "Rwanda", regionCanonical = "Gisagara")
        val grinder1 = GrinderLearningEntity(grinderKey = "df64", grinderName = "DF64", lastUpdated = 100L)

        val noDiff = computeSyncDelta(
            postCoffees = listOf(coffee1),
            remoteCoffees = listOf(coffee1),
            postRecipes = listOf(recipe1),
            remoteRecipes = listOf(recipe1),
            postRoasters = listOf(roaster1),
            remoteRoasters = listOf(roaster1),
            postRegions = listOf(region1),
            remoteRegions = listOf(region1),
            postGrinders = listOf(grinder1),
            remoteGrinders = listOf(grinder1)
        )
        assertTrue(noDiff.isEmpty)

        val withDiff = computeSyncDelta(
            postCoffees = listOf(coffee1, coffee2),
            remoteCoffees = listOf(coffee1),
            postRecipes = listOf(recipe2Modified),
            remoteRecipes = listOf(recipe1),
            postRoasters = listOf(roaster1),
            remoteRoasters = listOf(roaster1),
            postRegions = listOf(region1),
            remoteRegions = listOf(region1),
            postGrinders = listOf(grinder1),
            remoteGrinders = listOf(grinder1)
        )
        assertEquals(listOf("c2"), withDiff.coffeesToUpload.map { it.id })
        assertEquals(listOf("r1"), withDiff.recipesToUpload.map { it.id })
        assertTrue(withDiff.roastersToUpload.isEmpty())
        assertTrue(withDiff.customRegionsToUpload.isEmpty())
        assertTrue(withDiff.grinderProfilesToUpload.isEmpty())
    }

    @Test
    fun testMergePublicRecipePagesDeduplicatesAndKeepsNewestFirst() {
        val older = PublicRecipe(id = "p1", coffeeName = "Old", roaster = "R", dose = "18", yieldMl = "40", time = "28s", grinder = "DF64")
        val updated = PublicRecipe(id = "p2", coffeeName = "New", roaster = "R", dose = "18", yieldMl = "40", time = "28s", grinder = "DF64")
        val newest = PublicRecipe(id = "p3", coffeeName = "Newest", roaster = "R", dose = "18", yieldMl = "40", time = "28s", grinder = "DF64")

        val merged = mergePublicRecipePages(
            existing = listOf(updated, older),
            incoming = listOf(newest, updated)
        )
        assertEquals(listOf("p3", "p2", "p1"), merged.map { it.id })
    }

    @Test
    fun testCommunityDialogLoadMoreButtonAppearsWhenHasMoreAndTriggersCallback() {
        var loadMoreClicked = false
        val sample = PublicRecipe(
            id = "pub-page-1",
            coffeeName = "Ethiopia Guji",
            roaster = "Guido",
            dose = "18",
            yieldMl = "40",
            time = "28s",
            grinder = "DF64"
        )

        composeRule.setContent {
            CoffeeLogTheme {
                CommunityRecipesDialog(
                    publicRecipes = listOf(sample),
                    searchQuery = "",
                    onSearchQueryChange = {},
                    onImportRecipe = {},
                    hasMore = true,
                    isLoadingMore = false,
                    onLoadMore = { loadMoreClicked = true },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("btn_load_more_community_recipes").assertIsDisplayed().performClick()
        assertTrue(loadMoreClicked)
    }
}
