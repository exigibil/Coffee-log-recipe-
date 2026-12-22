package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AppKnowledgeScanner
import com.example.data.ai.BaristaChatContextBuilder
import com.example.data.ai.BaristaChatHistoryStore
import com.example.data.ai.BaristaChatMessage
import com.example.data.ai.BaristaChatRole
import com.example.data.ai.KnowledgeRoomRetriever
import com.example.data.equipment.EquipmentMemoryState
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RECIPE_TYPE_BREW
import com.example.data.local.entity.RECIPE_TYPE_ESPRESSO
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.BrewStopwatchState
import com.example.ui.StopwatchBrewType
import com.example.ui.dialogs.KnowledgeRoomPanel
import com.example.ui.dialogs.formatBaristaMarkdown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BaristaHistoryAndRoutingTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun historyStoreCapsAtLastTenInteractionsIsolatesAccountsAndClears() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("test_barista_history_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val messages = buildList {
            for (i in 1..13) {
                add(BaristaChatMessage(id = "u$i", role = BaristaChatRole.USER, text = "Question $i"))
                add(BaristaChatMessage(id = "m$i", role = BaristaChatRole.MODEL, text = "Answer $i", totalTokens = i * 10))
            }
        }

        BaristaChatHistoryStore.save(prefs, "Alice@Example.com", messages)
        BaristaChatHistoryStore.save(
            prefs,
            "bob@example.com",
            listOf(
                BaristaChatMessage(id = "bu1", role = BaristaChatRole.USER, text = "Bob Q"),
                BaristaChatMessage(id = "bm1", role = BaristaChatRole.MODEL, text = "Bob A")
            )
        )

        val aliceLoaded = BaristaChatHistoryStore.load(prefs, "alice@example.com")
        assertEquals(20, aliceLoaded.size)
        assertEquals(10, BaristaChatHistoryStore.countInteractions(aliceLoaded))
        assertEquals("Question 4", aliceLoaded.first().text)
        assertEquals("Answer 13", aliceLoaded.last().text)
        assertEquals(130, aliceLoaded.last().totalTokens)

        val bobLoaded = BaristaChatHistoryStore.load(prefs, "bob@example.com")
        assertEquals(2, bobLoaded.size)
        assertEquals("Bob Q", bobLoaded.first().text)

        BaristaChatHistoryStore.clear(prefs, "alice@example.com")
        assertTrue(BaristaChatHistoryStore.load(prefs, "alice@example.com").isEmpty())
        assertEquals(2, BaristaChatHistoryStore.load(prefs, "bob@example.com").size)
    }

    @Test
    fun grinderSetupQuestionRoutesToAppNavigationAndSkipsV60DraftAndCrossReference() {
        val query = "how I set up my grinder in app?"
        assertTrue(KnowledgeRoomRetriever.isAppSetupOrNavigationQuery(query))
        assertFalse(KnowledgeRoomRetriever.isAppSetupOrNavigationQuery("how do I dial in my grinder for V60?"))
        assertFalse(KnowledgeRoomRetriever.isAppSetupOrNavigationQuery("suggest grind offset for my espresso"))

        val pairedCoffee = CoffeeWithRecipes(
            coffee = CoffeeEntity(id = "c1", roaster = "Morra", name = "Bugisu", origin = "Uganda", process = "Washed", variety = "", notes = ""),
            recipes = listOf(
                RecipeEntity(
                    id = "r1", coffeeId = "c1", grinder = "Mignon Specialita",
                    dose = "18", yieldMl = "36", time = "28s", grindSetting = "1.3", recipeType = RECIPE_TYPE_ESPRESSO
                ),
                RecipeEntity(
                    id = "r2", coffeeId = "c1", grinder = "Mignon Specialita",
                    dose = "15", targetWaterMl = "200", time = "150s", grindSetting = "18.4",
                    recipeType = RECIPE_TYPE_BREW, brewMethod = "V60"
                )
            )
        )
        val v60Timer = BrewStopwatchState(
            brewType = StopwatchBrewType.V60,
            doseGrams = "15",
            targetWaterGrams = "200"
        )
        val equipment = EquipmentMemoryState(preferredGrinder = "Mignon Specialita", preferredMachine = "")

        val entries = AppKnowledgeScanner.buildScannedEntries(
            userEmail = "test@example.com",
            allCoffees = listOf(pairedCoffee),
            roasters = emptyList(),
            customRegions = emptyList(),
            equipment = equipment,
            stopwatch = v60Timer,
            learnedGrinders = emptyMap()
        )
        val retrieval = KnowledgeRoomRetriever.retrieveForQuery(entries, query)
        assertEquals("skill:navigation_directory", retrieval.selectedEntries.first().entryKey)
        assertTrue(retrieval.formattedKnowledgeContext.contains("My Grinder & Machine"))
        assertTrue(retrieval.formattedKnowledgeContext.contains("Configure Grinder Wheel"))
        assertFalse(retrieval.selectedEntries.any { it.entryKey == "timer:recent_shots" })
        assertFalse(retrieval.selectedEntries.any { it.entryKey == "equipment:grinder_cross_calibration" })

        val context = BaristaChatContextBuilder.buildContextSummary(
            allCoffees = listOf(pairedCoffee),
            focusedCoffeeId = null,
            equipment = equipment,
            stopwatch = v60Timer,
            userQuery = query,
            knowledgeRoomContext = retrieval.formattedKnowledgeContext
        )
        assertTrue(context.contains("QUERY INTENT: App Setup / Navigation How-To"))
        assertFalse(context.contains("ACTIVE BREW TIMER DRAFT"))
        assertFalse(context.contains("SAME-GRINDER ESPRESSO <-> BREW CROSS-REFERENCE"))
    }

    @Test
    fun markdownFormatterRendersCleanBulletsWithoutRawMarkers() {
        val formatted = formatBaristaMarkdown("* **Navigate:** Open `Settings` now")
        assertEquals("• Navigate: Open Settings now", formatted.text)
    }

    @Test
    fun knowledgeRoomPanelShowsClearQuickQuestionChips() {
        var clickedPrompt: String? = null
        composeRule.setContent {
            KnowledgeRoomPanel(
                userEmail = "barista@example.com",
                entries = emptyList(),
                tokenAccount = null,
                isScanning = false,
                onScanApp = {},
                onAddLearnedNote = { _, _ -> },
                onDeleteEntry = {},
                onAskAboutEntry = {},
                onAskPreset = { clickedPrompt = it }
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chip_kr_quick_grinder").assertIsDisplayed().performClick()
        assertEquals("How do I set up my grinder in the app?", clickedPrompt)
        composeRule.onNodeWithTag("chip_kr_quick_where").assertExists()
        composeRule.onNodeWithTag("chip_kr_quick_espresso").assertExists()
        composeRule.onNodeWithTag("chip_kr_quick_v60").assertExists()
        composeRule.onNodeWithTag("chip_kr_quick_taste_espresso").assertExists()
        composeRule.onNodeWithTag("chip_kr_quick_taste_brew").assertExists()
    }
}
