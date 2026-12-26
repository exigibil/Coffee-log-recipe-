package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CoffeeDatabase
import com.example.data.local.entity.BrewRecipeCodec
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.EspressoExtractionCodec
import com.example.data.local.entity.EspressoExtractionStage
import com.example.data.local.entity.RECIPE_TYPE_ESPRESSO
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.model.PublicRecipe
import com.example.data.model.PublicRecipeValidator
import com.example.data.repository.CoffeeCryptoAndShareHelper
import com.example.data.repository.CoffeeRecipeAndStopwatchHelper
import com.example.ui.matchesCoffeeQuery
import com.example.ui.components.RecipeBlock
import com.example.ui.theme.CoffeeLogTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EspressoExtractionStagesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleCoffee() = CoffeeEntity(
        id = "c1",
        name = "Idido",
        roaster = "Guido",
        origin = "Ethiopia",
        process = "Washed",
        variety = "Heirloom",
        notes = ""
    )

    private fun sampleRecipe(pourStagesJson: String = "") = RecipeEntity(
        id = "r1",
        coffeeId = "c1",
        grinder = "Mignon Specialita",
        grinderType = "Original",
        grinderUpgrade = "",
        machine = "Lelit Bianca",
        dose = "18",
        yieldMl = "40",
        time = "28",
        grindSetting = "1.4",
        waterTemp = "93",
        roast = "Espresso",
        recipeType = RECIPE_TYPE_ESPRESSO,
        pourStagesJson = pourStagesJson
    )

    @Test
    fun codecRoundTripValidatesBarAndCapsInfusionsAtFive() {
        assertNull(EspressoExtractionCodec.parseBar("0"))
        assertNull(EspressoExtractionCodec.parseBar("0.9"))
        assertNull(EspressoExtractionCodec.parseBar("9.1"))
        assertNull(EspressoExtractionCodec.parseBar("10"))
        assertNull(EspressoExtractionCodec.parseBar("abc"))
        assertEquals(1.0, EspressoExtractionCodec.parseBar("1")!!, 0.001)
        assertEquals(6.5, EspressoExtractionCodec.parseBar("6,5")!!, 0.001)
        assertEquals(9.0, EspressoExtractionCodec.parseBar("9")!!, 0.001)

        val tooMany = listOf(
            EspressoExtractionStage(0, "Pre-infusion", 6, 2.0),
            EspressoExtractionStage(1, "Infusion 1", 10, 9.0),
            EspressoExtractionStage(2, "Infusion 2", 8, 7.5),
            EspressoExtractionStage(3, "Infusion 3", 6, 6.0),
            EspressoExtractionStage(4, "Infusion 4", 5, 4.5),
            EspressoExtractionStage(5, "Infusion 5", 4, 3.0),
            EspressoExtractionStage(6, "Infusion 6", 3, 2.0)
        )
        val encoded = EspressoExtractionCodec.encodeStages(tooMany)
        assertTrue(EspressoExtractionCodec.isEspressoStagesJson(encoded))
        assertTrue(BrewRecipeCodec.decodePourStages(encoded).isEmpty())

        val decoded = EspressoExtractionCodec.decodeStages(encoded)
        assertEquals(6, decoded.size) // Pre-infusion + Infusion 1..5
        assertEquals("Pre-infusion", decoded[0].label)
        assertEquals("Infusion 5", decoded.last().label)
        assertEquals(39, EspressoExtractionCodec.sumTimeSeconds(decoded))
        assertEquals("9", EspressoExtractionCodec.formatBar(9.0))
        assertEquals("7.5", EspressoExtractionCodec.formatBar(7.5))
    }

    @Test
    fun repositoryHelperUpdatesTimeWithoutChangingTargetWaterAndClearsCleanly() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, CoffeeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val coffeeDao = db.coffeeDao()
            val coffee = sampleCoffee()
            val recipe = sampleRecipe().copy(targetWaterMl = "250")
            coffeeDao.insertCoffee(coffee)
            coffeeDao.insertRecipe(recipe)

            val encoded = EspressoExtractionCodec.encodeStages(
                listOf(
                    EspressoExtractionStage(0, "Pre-infusion", 8, 2.5),
                    EspressoExtractionStage(1, "Infusion 1", 12, 9.0),
                    EspressoExtractionStage(2, "Infusion 2", 10, 6.0)
                )
            )
            CoffeeRecipeAndStopwatchHelper.updateRecipeField(
                coffeeDao = coffeeDao,
                coffeeId = coffee.id,
                recipeId = recipe.id,
                field = "pourStagesJson",
                value = encoded
            )
            val updated = coffeeDao.getRecipesForCoffee(coffee.id).single()
            assertEquals(encoded, updated.pourStagesJson)
            assertEquals("30", updated.time) // numeric seconds without "s"
            assertEquals("250", updated.targetWaterMl)

            CoffeeRecipeAndStopwatchHelper.updateRecipeField(
                coffeeDao = coffeeDao,
                coffeeId = coffee.id,
                recipeId = recipe.id,
                field = "pourStagesJson",
                value = ""
            )
            val cleared = coffeeDao.getRecipesForCoffee(coffee.id).single()
            assertEquals("", cleared.pourStagesJson)
            assertEquals("30", cleared.time)
        } finally {
            db.close()
        }
    }

    @Test
    fun shareTextIncludesSeparateExtractionStageLines() {
        val encoded = EspressoExtractionCodec.encodeStages(
            listOf(
                EspressoExtractionStage(0, "Pre-infusion", 7, 2.0),
                EspressoExtractionStage(1, "Infusion 1", 15, 9.0),
                EspressoExtractionStage(2, "Infusion 2", 8, 6.5)
            )
        )
        val shareText = CoffeeCryptoAndShareHelper.buildShareText(
            coffee = CoffeeWithRecipes(
                coffee = sampleCoffee(),
                recipes = listOf(sampleRecipe(pourStagesJson = encoded).copy(time = "30"))
            )
        )
        assertTrue(shareText.contains("Extraction Stages:"))
        assertTrue(shareText.contains("• Pre-infusion: 7s · 2 bar"))
        assertTrue(shareText.contains("• Infusion 1: 15s · 9 bar"))
        assertTrue(shareText.contains("• Infusion 2: 8s · 6.5 bar"))
    }

    @Test
    fun validatorAndLibraryFilterKeepEspressoClassificationWithStages() {
        val encoded = EspressoExtractionCodec.encodeStages(
            listOf(
                EspressoExtractionStage(0, "Pre-infusion", 5, 2.0),
                EspressoExtractionStage(1, "Infusion 1", 20, 9.0)
            )
        )
        val publicEspresso = PublicRecipe(
            id = "p1",
            coffeeName = "Idido",
            roaster = "Guido",
            dose = "18",
            yieldMl = "",
            targetWaterMl = "200",
            time = "25",
            grinder = "Mignon",
            recipeType = RECIPE_TYPE_ESPRESSO,
            brewMethod = "",
            pourStagesJson = encoded
        )
        // Because espresso stages do not convert it into Brew, missing espresso Yield is still reported.
        assertTrue(PublicRecipeValidator.missingPublishFields(publicEspresso).contains("Yield"))

        val cwr = CoffeeWithRecipes(
            coffee = sampleCoffee(),
            recipes = listOf(sampleRecipe(pourStagesJson = encoded))
        )
        assertTrue(matchesCoffeeQuery(cwr, "espresso"))
        assertFalse(matchesCoffeeQuery(cwr, "pourover"))
    }

    @Test
    fun cardHidesBreakdownAndModalSupportsUpToFiveInfusionsAndBarValidation() {
        val initialEncoded = EspressoExtractionCodec.encodeStages(
            listOf(
                EspressoExtractionStage(0, "Pre-infusion", 6, 2.0),
                EspressoExtractionStage(1, "Infusion 1", 14, 9.0)
            )
        )
        var currentRecipe by mutableStateOf(sampleRecipe(pourStagesJson = initialEncoded))
        var savedJson: String? = null

        composeRule.setContent {
            CoffeeLogTheme {
                RecipeBlock(
                    coffeeId = "c1",
                    recipe = currentRecipe,
                    onUpdateRecipeField = { _, _, field, value ->
                        if (field == "pourStagesJson") {
                            savedJson = value
                            currentRecipe = currentRecipe.copy(pourStagesJson = value)
                        }
                    },
                    onCopyRecipe = {},
                    onDeleteRecipe = {}
                )
            }
        }

        // Card must NOT show stage breakdown text.
        assertTrue(composeRule.onAllNodesWithText("Pre-infusion", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Infusion 1", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("2 bar", substring = true).fetchSemanticsNodes().isEmpty())

        // Open modal via button.
        composeRule.onNodeWithTag("btn_espresso_stages_r1").performClick()
        composeRule.onNodeWithTag("dialog_espresso_extraction_stages").assertIsDisplayed()

        // Add infusions 2..5, then verify button disappears at max 5.
        repeat(4) {
            composeRule.onNodeWithTag("btn_add_espresso_infusion").performClick()
        }
        assertTrue(composeRule.onAllNodesWithTag("btn_add_espresso_infusion").fetchSemanticsNodes().isEmpty())

        // Invalid bar > 9 disables Save and shows error.
        composeRule.onNodeWithTag("input_stage_bar_5").performScrollTo().performTextReplacement("10")
        composeRule.onNodeWithTag("text_espresso_stages_error").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_save_espresso_stages").assertIsNotEnabled()

        // Invalid bar < 1 also disables Save.
        composeRule.onNodeWithTag("input_stage_bar_5").performScrollTo().performTextReplacement("0.5")
        composeRule.onNodeWithTag("btn_save_espresso_stages").assertIsNotEnabled()

        // Valid values enable Save and persist.
        composeRule.onNodeWithTag("input_stage_time_5").performScrollTo().performTextReplacement("5")
        composeRule.onNodeWithTag("input_stage_bar_5").performScrollTo().performTextReplacement("4.5")
        composeRule.onNodeWithTag("btn_save_espresso_stages").assertIsEnabled().performClick()

        assertNotNull(savedJson)
        val decoded = EspressoExtractionCodec.decodeStages(savedJson!!)
        assertEquals(6, decoded.size)
        assertEquals(5, decoded.last().timeSec)
        assertEquals(4.5, decoded.last().bar, 0.001)
    }
}
