package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.local.entity.BrewPourStageRecord
import com.example.data.local.entity.BrewRecipeCodec
import com.example.data.local.entity.RECIPE_TYPE_BREW
import com.example.data.local.entity.RECIPE_TYPE_ESPRESSO
import com.example.data.local.entity.RecipeEntity
import com.example.data.model.PublicRecipe
import com.example.data.model.PublicRecipeValidator
import com.example.ui.dialogs.CommunityRecipesDialog
import com.example.ui.filterPublicRecipesList
import com.example.ui.theme.CoffeeLogTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CommunityRecipeValidationAndInspectTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun testValidatorRejectsMissingDoseYieldTimeOrGrinderAndAcceptsCompleteRecipes() {
        val completeEspresso = RecipeEntity(
            id = "r1",
            coffeeId = "c1",
            grinder = "Mignon Specialita",
            dose = "18.2",
            yieldMl = "40",
            time = "28s",
            recipeType = RECIPE_TYPE_ESPRESSO
        )
        assertTrue(PublicRecipeValidator.isCompleteForCommunity(completeEspresso))

        val missingDose = completeEspresso.copy(dose = "")
        assertEquals(listOf("Dose"), PublicRecipeValidator.missingPublishFields(missingDose))

        val zeroYield = completeEspresso.copy(yieldMl = "0g")
        assertEquals(listOf("Yield"), PublicRecipeValidator.missingPublishFields(zeroYield))

        val zeroTime = completeEspresso.copy(time = "0s")
        assertEquals(listOf("Time"), PublicRecipeValidator.missingPublishFields(zeroTime))

        val missingGrinder = completeEspresso.copy(grinder = "   ")
        assertEquals(listOf("Grinder"), PublicRecipeValidator.missingPublishFields(missingGrinder))

        val starterBrew = RecipeEntity(
            id = "r2",
            coffeeId = "c1",
            grinder = "",
            dose = "15",
            yieldMl = "",
            targetWaterMl = "250",
            time = "0s",
            recipeType = RECIPE_TYPE_BREW
        )
        assertEquals(listOf("Time", "Grinder"), PublicRecipeValidator.missingPublishFields(starterBrew))

        val completeBrew = starterBrew.copy(grinder = "Comandante C40", time = "3:00")
        assertTrue(PublicRecipeValidator.isCompleteForCommunity(completeBrew))
        assertEquals("250ml", PublicRecipeValidator.formatYieldForDisplay(true, "", "250"))
        assertEquals("3:00", PublicRecipeValidator.formatTimeForDisplay("3:00"))
        assertEquals("28s", PublicRecipeValidator.formatTimeForDisplay("28"))
        assertEquals("28s", PublicRecipeValidator.formatTimeForDisplay("28s"))
        assertEquals("1:2.2", PublicRecipeValidator.formatRatio("18.2", "40"))
    }

    @Test
    fun testEnforceCommunityRequirementsAutoUnpublishesWhenFieldCleared() {
        val incompletePublic = RecipeEntity(
            id = "r-inc",
            coffeeId = "c1",
            grinder = "DF64",
            dose = "18",
            yieldMl = "",
            time = "27",
            isPublic = true
        )
        val (sanitized, msg) = PublicRecipeValidator.enforceCommunityRequirements(incompletePublic)
        assertFalse(sanitized.isPublic)
        assertTrue(msg != null && msg.contains("Yield"))
    }

    @Test
    fun testFilterPublicRecipesListHidesIncompleteEntriesEvenWhenSearchIsBlank() {
        val valid = PublicRecipe(
            id = "pub-valid",
            coffeeName = "Ethiopia Guji",
            roaster = "Guido",
            grinder = "DF64",
            dose = "18.2",
            yieldMl = "40",
            time = "28s"
        )
        val missingGrinder = valid.copy(id = "pub-no-grinder", grinder = "")
        val missingDose = valid.copy(id = "pub-no-dose", dose = "")
        val missingTime = valid.copy(id = "pub-no-time", time = "0s")
        val missingYield = valid.copy(id = "pub-no-yield", yieldMl = "", targetWaterMl = "")
        val missingCoffeeName = valid.copy(id = "pub-no-name", coffeeName = "")

        val filtered = filterPublicRecipesList(
            listOf(valid, missingGrinder, missingDose, missingTime, missingYield, missingCoffeeName),
            query = ""
        )
        assertEquals(listOf("pub-valid"), filtered.map { it.id })
    }

    @Test
    @org.robolectric.annotation.Config(sdk = [34], qualifiers = "w360dp-h760dp")
    fun testCommunityDialogCompactCardOpensInspectModalBeforeSavingAndHidesIncomplete() {
        var importedRecipe: PublicRecipe? = null
        val completeBrew = PublicRecipe(
            id = "pub-brew-1",
            authorId = "author-1",
            authorName = "Elena",
            coffeeName = "Kenya Nyeri AA",
            roaster = "Dropshot",
            origin = "Kenya · Nyeri",
            process = "Washed",
            variety = "SL28",
            tastingNotes = "Blackcurrant, Bergamot",
            grinder = "Comandante C40",
            grindSetting = "24 clicks",
            machine = "V60",
            dose = "15",
            yieldMl = "",
            targetWaterMl = "250",
            time = "180s",
            recipeType = RECIPE_TYPE_BREW,
            brewMethod = "V60",
            waterPpm = "85",
            pourStagesJson = BrewRecipeCodec.encodePourStages(
                listOf(
                    BrewPourStageRecord(stepNumber = 1, label = "Bloom", waterMl = "50", timeSec = 30, waitSec = 15),
                    BrewPourStageRecord(stepNumber = 2, label = "Pour 2", waterMl = "200", timeSec = 135)
                )
            ),
            notes = "Gentle swirl after bloom",
            starCount = 5
        )
        val incomplete = completeBrew.copy(id = "pub-incomplete", grinder = "")

        composeRule.setContent {
            CoffeeLogTheme {
                CommunityRecipesDialog(
                    publicRecipes = listOf(completeBrew, incomplete),
                    searchQuery = "",
                    onSearchQueryChange = {},
                    onImportRecipe = { importedRecipe = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Incomplete recipe must not be shown
        composeRule.onNodeWithTag("community_recipe_card_pub-incomplete").assertDoesNotExist()
        composeRule.onNodeWithTag("community_recipe_card_pub-brew-1").assertIsDisplayed()
        composeRule.onNodeWithText("1 recipes available").assertIsDisplayed()

        // Tap Inspect to review complete recipe before saving
        composeRule.onNodeWithTag("btn_inspect_recipe_pub-brew-1").performClick()
        composeRule.waitForIdle()

        val inspectNode = composeRule.onNodeWithTag("dialog_inspect_community_recipe")
        inspectNode.assertIsDisplayed()
        composeRule.onNodeWithTag("inspect_pour_stages_pub-brew-1").assertIsDisplayed()
        composeRule.onNodeWithText("Comandante C40").assertIsDisplayed()
        composeRule.onNodeWithTag("badge_inspect_water_ppm_pub-brew-1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Blackcurrant, Bergamot").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Gentle swirl after bloom").performScrollTo().assertIsDisplayed()

        // Saving from inside the inspection modal imports the recipe and dismisses inspector
        composeRule.onNodeWithTag("btn_inspect_import_recipe_pub-brew-1").performClick()
        composeRule.waitForIdle()

        assertEquals("pub-brew-1", importedRecipe?.id)
        composeRule.onNodeWithTag("dialog_inspect_community_recipe").assertDoesNotExist()
        composeRule.onNodeWithTag("community_recipe_card_pub-brew-1").assertIsDisplayed()
    }
}
