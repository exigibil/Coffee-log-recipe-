package com.example

import android.app.Application
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AppKnowledgeScanner
import com.example.data.ai.BaristaChatContextBuilder
import com.example.data.ai.BaristaChatMessage
import com.example.data.ai.BaristaChatRole
import com.example.data.ai.BaristaChatUiState
import com.example.data.ai.KnowledgeRoomRepository
import com.example.data.ai.KnowledgeRoomRetriever
import com.example.data.equipment.EquipmentMemoryState
import com.example.data.local.CoffeeDatabase
import com.example.data.local.entity.BrewPourStageRecord
import com.example.data.local.entity.BrewRecipeCodec
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.DEFAULT_DAILY_USER_TOKEN_QUOTA
import com.example.data.local.entity.KnowledgeRoomEntryEntity
import com.example.data.local.entity.KnowledgeSourceType
import com.example.data.local.entity.RECIPE_TYPE_BREW
import com.example.data.local.entity.RECIPE_TYPE_ESPRESSO
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.UserTokenAccountEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.BrewStopwatchState
import com.example.ui.CoffeeApp
import com.example.ui.CoffeeViewModel
import com.example.ui.EspressoShotRecord
import com.example.ui.dialogs.BaristaChatDialog
import com.example.ui.theme.CoffeeLogTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BaristaChatTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleCoffees(): List<CoffeeWithRecipes> {
        val c1 = CoffeeEntity(
            id = "c1",
            roaster = "Guido",
            name = "Ethiopia Guji",
            origin = "Ethiopia · Guji",
            process = "Natural",
            variety = "Heirloom",
            notes = "Blueberry, Jasmine"
        )
        val r1 = RecipeEntity(
            id = "r1",
            coffeeId = "c1",
            grinder = "DF64",
            machine = "Lelit Bianca",
            dose = "18.2",
            yieldMl = "38",
            time = "28s",
            grindSetting = "10.5",
            waterTemp = "93°C",
            recipeType = RECIPE_TYPE_ESPRESSO,
            waterPpm = "112"
        )
        val r2 = RecipeEntity(
            id = "r2",
            coffeeId = "c1",
            grinder = "Comandante",
            machine = "SNAP",
            dose = "15",
            yieldMl = "250",
            time = "180s",
            grindSetting = "24",
            waterTemp = "93°C",
            recipeType = RECIPE_TYPE_BREW,
            brewMethod = "SNAP",
            targetWaterMl = "250",
            pourStagesJson = BrewRecipeCodec.encodePourStages(
                listOf(
                    BrewPourStageRecord(stepNumber = 1, label = "Bloom", waterMl = "50", timeSec = 30, waitSec = 20),
                    BrewPourStageRecord(stepNumber = 2, label = "Pour 2", waterMl = "100", timeSec = 45, snaps = 2, waitSec = 15),
                    BrewPourStageRecord(stepNumber = 3, label = "Pour 3", waterMl = "100", timeSec = 55)
                )
            ),
            waterPpm = "85"
        )
        return listOf(CoffeeWithRecipes(coffee = c1, recipes = listOf(r1, r2)))
    }

    @Test
    fun testBaristaChatContextBuilderIncludesEquipmentTimerShotsAndFocusedCoffee() {
        val coffees = sampleCoffees()
        val equipment = EquipmentMemoryState(
            preferredGrinder = "DF64 Gen 2",
            preferredMachine = "Lelit Bianca"
        )
        val stopwatch = BrewStopwatchState(
            waterPpm = "112",
            doseGrams = "18.2",
            espressoYieldGrams = "38",
            espressoTargetTimeSec = "28",
            espressoGrindSize = "10.5",
            espressoShots = listOf(
                EspressoShotRecord(
                    id = 1L,
                    shotNumber = 1,
                    totalMs = 24500L,
                    firstDripMs = 5500L,
                    doseGrams = "18.2",
                    yieldGrams = "38",
                    grindSize = "10.5",
                    targetYieldGrams = "38",
                    ratio = "1:2.09",
                    targetTimeSec = "28",
                    waterPpm = "112",
                    timestamp = 1700000000000L
                )
            )
        )

        val summary = BaristaChatContextBuilder.buildContextSummary(
            allCoffees = coffees,
            focusedCoffeeId = "c1",
            equipment = equipment,
            stopwatch = stopwatch
        )

        assertTrue(summary.contains("Preferred Grinder: DF64 Gen 2"))
        assertTrue(summary.contains("Preferred Espresso Machine / Brewer: Lelit Bianca"))
        assertTrue(summary.contains("Water TDS: 112 ppm"))
        assertTrue(summary.contains("Shot #1: 18.2g -> 38g in 24.5s (5.5s pre-infusion)"))
        assertTrue(summary.contains("FOCUSED COFFEE SELECTED BY USER"))
        assertTrue(summary.contains("Guido — Ethiopia Guji"))
        assertTrue(summary.contains("TDS 112ppm"))
    }

    @Test
    fun testBaristaChatContextBuilderSearchesFullLibraryBeyondFirstTenCoffees() {
        val manyCoffees = (1..15).map { idx ->
            val name = if (idx == 14) "Kenya Nyeri Peaberry" else "Blend $idx"
            val coffee = CoffeeEntity(
                id = "c_$idx",
                roaster = if (idx == 14) "Nordic Roasters" else "Roaster $idx",
                name = name,
                origin = if (idx == 14) "Kenya" else "Brazil",
                process = "Washed",
                variety = "SL28",
                notes = ""
            )
            val recipe = RecipeEntity(
                id = "r_$idx",
                coffeeId = "c_$idx",
                grinder = "Comandante",
                dose = "15",
                yieldMl = "250",
                time = "165s",
                grindSetting = "23",
                recipeType = RECIPE_TYPE_ESPRESSO,
                brewMethod = if (idx == 14) "V60" else "Espresso"
            )
            CoffeeWithRecipes(coffee, listOf(recipe))
        }

        val summary = BaristaChatContextBuilder.buildContextSummary(
            allCoffees = manyCoffees,
            focusedCoffeeId = null,
            equipment = EquipmentMemoryState(),
            stopwatch = BrewStopwatchState(),
            userQuery = "Find my Kenya V60 recipe"
        )

        assertTrue(summary.contains("QUERY-MATCHED COFFEES & RECIPES"))
        assertTrue(summary.contains("Nordic Roasters — Kenya Nyeri Peaberry"))
        assertTrue(summary.contains("V60"))
        assertFalse(summary.contains("Blend 1 "))
        assertFalse(summary.contains("FULL DATABASE BY VARIETY"))
    }

    @Test
    fun testBaristaChatDialogSignedOutShowsGoogleSignInGateAndHidesComposer() {
        var signInClicked = false

        composeRule.setContent {
            CoffeeLogTheme {
                BaristaChatDialog(
                    messages = emptyList(),
                    uiState = BaristaChatUiState.Idle,
                    allCoffees = sampleCoffees(),
                    focusedCoffeeId = null,
                    equipment = EquipmentMemoryState(),
                    stopwatch = BrewStopwatchState(),
                    signedInUserEmail = null,
                    onSignInWithGoogle = { signInClicked = true },
                    onSelectFocusedCoffee = {},
                    onSendMessage = { _, _ -> },
                    onRetryLast = {},
                    onClearChat = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dialog_barista_chat").assertIsDisplayed()
        composeRule.onNodeWithTag("card_barista_google_signin_gate").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_barista_google_signin").assertIsDisplayed().performClick()
        assertTrue(signInClicked)

        composeRule.onNodeWithTag("input_barista_chat_message").assertDoesNotExist()
    }

    @Test
    fun testBaristaChatContextBuilderIncludesFullDatabaseByVarietyAcrossAllBeans() {
        val varietyCoffees = (1..14).map { idx ->
            val coffee = CoffeeEntity(
                id = "vc_$idx",
                roaster = "Roaster $idx",
                name = "Lot $idx",
                origin = if (idx == 13) "Panama Boquete" else "Ethiopia $idx",
                process = if (idx == 13) "Natural" else "Washed",
                variety = if (idx == 13) "Geisha" else "Bourbon",
                notes = if (idx == 13) "Bergamot, Peach, Honey" else "Chocolate"
            )
            CoffeeWithRecipes(coffee, emptyList())
        }

        val summary = BaristaChatContextBuilder.buildContextSummary(
            allCoffees = varietyCoffees,
            focusedCoffeeId = null,
            equipment = EquipmentMemoryState(),
            stopwatch = BrewStopwatchState(),
            userQuery = "What is my best coffee by variety?"
        )

        assertTrue(summary.contains("FULL DATABASE BY VARIETY"))
        assertTrue(summary.contains("across 14 coffees"))
        assertTrue(summary.contains("Geisha (1): Roaster 13—Lot 13"))
        assertTrue(summary.contains("Roaster 14 — Lot 14"))
    }

    @Test
    fun testBaristaChatDialogCleanEmptyStateAndQaRoomPresets() {
        val coffees = sampleCoffees()
        var sentPrompt: String? = null

        composeRule.setContent {
            CoffeeLogTheme {
                BaristaChatDialog(
                    messages = emptyList(),
                    uiState = BaristaChatUiState.Idle,
                    allCoffees = coffees,
                    focusedCoffeeId = null,
                    equipment = EquipmentMemoryState(preferredGrinder = "Niche Zero"),
                    stopwatch = BrewStopwatchState(),
                    signedInUserEmail = "barista@example.com",
                    tokenAccount = UserTokenAccountEntity(
                        userEmail = "barista@example.com",
                        dailyTokenQuota = 25_000L,
                        todayTotalTokens = 1_250L
                    ),
                    onSelectFocusedCoffee = {},
                    onSendMessage = { prompt, _ -> sentPrompt = prompt },
                    onRetryLast = {},
                    onClearChat = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dialog_barista_chat").assertIsDisplayed()
        composeRule.onNodeWithTag("pill_barista_tokens").assertIsDisplayed()
        // Carousel and inline prompt chips are hidden for a clean empty chat
        composeRule.onNodeWithTag("chip_barista_focus_all").assertDoesNotExist()
        composeRule.onNodeWithTag("chip_barista_focus_0").assertDoesNotExist()
        composeRule.onNodeWithTag("chip_barista_prompt_0").assertDoesNotExist()
        composeRule.onNodeWithTag("barista_empty_chat").assertIsDisplayed()

        // Open Q&A Room from Q&A button
        composeRule.onNodeWithTag("btn_barista_qa").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_barista_qa_room").assertIsDisplayed()

        // All presets exist across clear How to / Where I find / How it is made / Taste sections
        composeRule.onNodeWithTag("btn_qa_preset_0").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_qa_preset_1").assertExists()
        composeRule.onNodeWithTag("btn_qa_preset_2").assertExists()
        composeRule.onNodeWithTag("btn_qa_preset_3").assertExists()
        composeRule.onNodeWithTag("btn_qa_preset_4").assertExists()
        composeRule.onNodeWithTag("btn_qa_preset_5").assertExists()

        composeRule.onNodeWithTag("btn_qa_preset_0").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(sentPrompt?.contains("best coffee by variety", ignoreCase = true) == true)
        composeRule.onNodeWithTag("dialog_barista_qa_room").assertDoesNotExist()

        // Re-open Q&A and test Origin / Variety / Process form
        composeRule.onNodeWithTag("btn_barista_qa").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_qa_preset_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_qa_bean_origin").performScrollTo().performTextReplacement("Panama Boquete")
        composeRule.onNodeWithTag("input_qa_bean_variety").performScrollTo().performTextReplacement("Geisha")
        composeRule.onNodeWithTag("input_qa_bean_process").performScrollTo().performTextReplacement("Washed")
        composeRule.onNodeWithTag("btn_qa_bean_submit").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(sentPrompt?.contains("Panama Boquete") == true)
        assertTrue(sentPrompt?.contains("Geisha") == true)
        assertTrue(sentPrompt?.contains("Washed") == true)

        // Re-open Q&A and test SNAP 029 & Step-by-step Brew
        composeRule.onNodeWithTag("btn_barista_qa").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_qa_preset_2").performScrollTo()
        composeRule.onNodeWithTag("btn_qa_preset_3").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(sentPrompt?.contains("SNAP 029") == true)

        composeRule.onNodeWithTag("btn_barista_qa").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_qa_step_brew").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(sentPrompt?.contains("step by step", ignoreCase = true) == true)

        composeRule.onNodeWithTag("input_barista_chat_message")
            .performTextReplacement("Should I grind finer for 22s sour shot?")
        composeRule.onNodeWithTag("btn_barista_send").performClick()
        assertEquals("Should I grind finer for 22s sour shot?", sentPrompt)
    }

    @Test
    fun testBaristaChatDialogDisplaysConversationStreamingErrorAndClear() {
        var retried = false
        var cleared = false

        val msgs = listOf(
            BaristaChatMessage(
                id = "m1",
                role = BaristaChatRole.USER,
                text = "My shot ran 21s and tastes sour.",
                focusCoffeeLabel = "Guido · Ethiopia Guji"
            ),
            BaristaChatMessage(
                id = "m2",
                role = BaristaChatRole.MODEL,
                text = "Grind slightly finer on DF64 and extend yield to 40g in ~27s.",
                promptTokens = 410,
                completionTokens = 82,
                totalTokens = 492,
                matchedSkillTitles = listOf("Skill: Espresso Compass"),
                learnedNoteTitle = "Guji Finer Grind"
            )
        )

        composeRule.setContent {
            CoffeeLogTheme {
                BaristaChatDialog(
                    messages = msgs,
                    uiState = BaristaChatUiState.Error("No internet connection. Connect to the internet to chat with Barista AI."),
                    allCoffees = sampleCoffees(),
                    focusedCoffeeId = "c1",
                    equipment = EquipmentMemoryState(),
                    stopwatch = BrewStopwatchState(),
                    signedInUserEmail = "barista@example.com",
                    onSelectFocusedCoffee = {},
                    onSendMessage = { _, _ -> },
                    onRetryLast = { retried = true },
                    onClearChat = { cleared = true },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("card_barista_error")
            .assertIsDisplayed()
            .assertTextContains("No internet connection", substring = true)

        composeRule.onNodeWithTag("btn_retry_barista_chat").performClick()
        assertTrue(retried)

        composeRule.onNodeWithTag("btn_clear_barista_chat").performClick()
        assertTrue(cleared)

        composeRule.onNodeWithTag("bubble_barista_model").assertExists()
    }

    @Test
    fun testBaristaChatDialogKnowledgeRoomTabScanTeachAndDelete() {
        var scanCalled = false
        var addedTitle: String? = null
        var addedContent: String? = null
        var deletedId: String? = null

        val learnedEntry = KnowledgeRoomEntryEntity(
            id = "barista@example.com::learned:niche_offset",
            userEmail = "barista@example.com",
            entryKey = "learned:niche_offset",
            sourceType = KnowledgeSourceType.LEARNED_MEMORY,
            skillCategory = "Learned Insight",
            title = "Niche Offset",
            content = "My Niche Zero sits +2 ticks coarser after cleaning.",
            tags = "niche grinder learned",
            updatedAt = 1700000000000L
        )

        composeRule.setContent {
            CoffeeLogTheme {
                BaristaChatDialog(
                    messages = emptyList(),
                    uiState = BaristaChatUiState.Idle,
                    allCoffees = sampleCoffees(),
                    focusedCoffeeId = null,
                    equipment = EquipmentMemoryState(),
                    stopwatch = BrewStopwatchState(),
                    signedInUserEmail = "barista@example.com",
                    knowledgeEntries = listOf(learnedEntry),
                    tokenAccount = UserTokenAccountEntity(
                        userEmail = "barista@example.com",
                        dailyTokenQuota = DEFAULT_DAILY_USER_TOKEN_QUOTA,
                        todayTotalTokens = 600L,
                        todayPromptTokens = 450L,
                        todayCompletionTokens = 150L,
                        requestsToday = 2
                    ),
                    onScanAppKnowledge = { scanCalled = true },
                    onAddLearnedNote = { title, content ->
                        addedTitle = title
                        addedContent = content
                    },
                    onDeleteKnowledgeEntry = { deletedId = it },
                    onSelectFocusedCoffee = {},
                    onSendMessage = { _, _ -> },
                    onRetryLast = {},
                    onClearChat = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tab_barista_knowledge_room").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("card_knowledge_token_account").assertIsDisplayed()
        composeRule.onNodeWithTag("chip_knowledge_filter_all").assertDoesNotExist()
        composeRule.onNodeWithTag("chip_knowledge_filter_skills").assertIsDisplayed()
        composeRule.onNodeWithTag("chip_knowledge_filter_coffees").assertIsDisplayed()
        composeRule.onNodeWithTag("chip_knowledge_filter_gear_timer").assertIsDisplayed()
        composeRule.onNodeWithTag("chip_knowledge_filter_learned").assertIsDisplayed()

        composeRule.onNodeWithTag("btn_scan_app_knowledge").performClick()
        assertTrue(scanCalled)

        composeRule.onNodeWithTag("btn_add_knowledge_note").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("list_knowledge_room_entries")
            .performScrollToNode(hasTestTag("input_knowledge_note_title"))
        composeRule.onNodeWithTag("input_knowledge_note_title")
            .performTextReplacement("Water Target")
        composeRule.onNodeWithTag("list_knowledge_room_entries")
            .performScrollToNode(hasTestTag("input_knowledge_note_content"))
        composeRule.onNodeWithTag("input_knowledge_note_content")
            .performTextReplacement("Use 85ppm remineralized water for washed Kenya")
        composeRule.onNodeWithTag("list_knowledge_room_entries")
            .performScrollToNode(hasTestTag("btn_save_knowledge_note"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_save_knowledge_note").performClick()
        composeRule.waitForIdle()

        assertEquals("Water Target", addedTitle)
        assertEquals("Use 85ppm remineralized water for washed Kenya", addedContent)

        composeRule.onNodeWithTag("chip_knowledge_filter_learned").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("list_knowledge_room_entries")
            .performScrollToNode(hasTestTag("btn_delete_knowledge_0"))
        composeRule.onNodeWithTag("btn_delete_knowledge_0").performClick()
        assertEquals("barista@example.com::learned:niche_offset", deletedId)
    }

    @Test
    fun testAppKnowledgeScannerAndRetrieverIndexesSkillsPourWaitAndLearnTags() {
        val coffees = sampleCoffees()
        val entries = AppKnowledgeScanner.buildScannedEntries(
            userEmail = "Alice@Gmail.com",
            allCoffees = coffees,
            roasters = emptyList(),
            customRegions = emptyList(),
            equipment = EquipmentMemoryState(preferredGrinder = "DF64", preferredMachine = "Lelit Bianca"),
            stopwatch = BrewStopwatchState(waterPpm = "110"),
            learnedGrinders = emptyMap(),
            nowMs = 1700000000000L
        )

        assertTrue(entries.all { it.userEmail == "alice@gmail.com" })
        assertTrue(entries.any { it.sourceType == KnowledgeSourceType.APP_SKILL })
        assertTrue(entries.any { it.sourceType == KnowledgeSourceType.BREW_GUIDE })
        val gujiEntry = entries.firstOrNull { it.sourceType == KnowledgeSourceType.COFFEE_LOG }
        assertNotNull(gujiEntry)
        assertTrue(gujiEntry!!.content.contains("wait 20s"))

        val retrieval = KnowledgeRoomRetriever.retrieveForQuery(
            entries = entries,
            userQuery = "How should I set my SNAP pour wait time for Ethiopia Guji?"
        )
        assertTrue(retrieval.matchedSkillTitles.isNotEmpty())
        assertTrue(retrieval.formattedKnowledgeContext.contains("Ethiopia Guji"))

        val parsed = KnowledgeRoomRetriever.parseAgentLearningTags(
            "Try 92C water on your next SNAP brew.\n[[LEARN: Guji Temperature | Brew Ethiopia Guji at 92C with a 20s bloom wait]]"
        )
        assertFalse(parsed.visibleText.contains("[[LEARN:"))
        assertEquals(1, parsed.learnedFacts.size)
        assertEquals("Guji Temperature", parsed.learnedFacts.first().title)
        assertTrue(parsed.learnedFacts.first().content.contains("20s bloom wait"))
    }

    @Test
    fun testKnowledgeRoomRepositoryPerUserTokenQuotaRolloverAndEmailIsolation() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = Room.inMemoryDatabaseBuilder(context, CoffeeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            var currentDay = "2026-11-28"
            val repo = KnowledgeRoomRepository(
                dao = db.knowledgeRoomDao(),
                todayProvider = { currentDay }
            )

            // Scan app and teach memory for Alice
            val aliceScanned = repo.scanAppIntoKnowledgeRoom(
                userEmail = "Alice@Example.com",
                userUid = "uid_alice",
                displayName = "Alice",
                allCoffees = sampleCoffees(),
                roasters = emptyList(),
                customRegions = emptyList(),
                equipment = EquipmentMemoryState(preferredGrinder = "DF64"),
                stopwatch = BrewStopwatchState(),
                learnedGrinders = emptyMap()
            )
            assertTrue(aliceScanned > 0)
            repo.saveLearnedMemory(
                userEmail = "alice@example.com",
                title = "Alice Zero Point",
                content = "Chirp at 0.2 on DF64"
            )

            // Bob has his own separate Room entries and learned memories
            repo.saveLearnedMemory(
                userEmail = "bob@example.com",
                title = "Bob Zero Point",
                content = "Comandante 22 clicks"
            )

            val aliceEntries = repo.getEntriesForEmail("alice@example.com")
            val bobEntries = repo.getEntriesForEmail("bob@example.com")
            assertTrue(aliceEntries.any { it.title == "Alice Zero Point" })
            assertFalse(aliceEntries.any { it.title == "Bob Zero Point" })
            assertEquals(1, bobEntries.size)
            assertEquals("Bob Zero Point", bobEntries.first().title)

            // Re-scanning Alice refreshes app skills while preserving her LEARNED_MEMORY
            repo.scanAppIntoKnowledgeRoom(
                userEmail = "alice@example.com",
                allCoffees = sampleCoffees(),
                roasters = emptyList(),
                customRegions = emptyList(),
                equipment = EquipmentMemoryState(preferredGrinder = "DF64"),
                stopwatch = BrewStopwatchState(),
                learnedGrinders = emptyMap()
            )
            assertTrue(repo.getEntriesForEmail("alice@example.com").any { it.title == "Alice Zero Point" })

            // Record tokens up to Alice's daily quota and verify Bob is unaffected
            assertTrue(repo.hasRemainingDailyTokens("alice@example.com"))
            val afterSpend = repo.recordTokenUsage(
                userEmail = "alice@example.com",
                promptTokens = 400_000,
                completionTokens = 100_000,
                totalTokens = 500_000
            )
            assertEquals(DEFAULT_DAILY_USER_TOKEN_QUOTA, afterSpend.dailyTokenQuota)
            assertEquals(500_000L, afterSpend.todayTotalTokens)
            assertEquals(0L, afterSpend.remainingTodayTokens())
            assertFalse(repo.hasRemainingDailyTokens("alice@example.com"))
            assertTrue(repo.hasRemainingDailyTokens("bob@example.com"))

            // Next calendar date resets Alice's daily quota while preserving lifetime totals
            currentDay = "2026-11-29"
            assertTrue(repo.hasRemainingDailyTokens("alice@example.com"))
            val rolledOver = repo.ensureTokenAccount("alice@example.com")
            assertEquals(0L, rolledOver.todayTotalTokens)
            assertEquals(500_000L, rolledOver.lifetimeTotalTokens)
            assertEquals(DEFAULT_DAILY_USER_TOKEN_QUOTA, rolledOver.remainingTodayTokens())

            // Existing legacy 25k account upgrades automatically to DEFAULT_DAILY_USER_TOKEN_QUOTA
            db.knowledgeRoomDao().upsertTokenAccount(
                UserTokenAccountEntity(
                    userEmail = "legacy@example.com",
                    dailyTokenQuota = 25_000L,
                    todayDateKey = currentDay
                )
            )
            val upgraded = repo.ensureTokenAccount("legacy@example.com")
            assertEquals(DEFAULT_DAILY_USER_TOKEN_QUOTA, upgraded.dailyTokenQuota)
            assertEquals(DEFAULT_DAILY_USER_TOKEN_QUOTA, upgraded.remainingTodayTokens())
        } finally {
            db.close()
        }
    }

    @Test
    fun testCoffeeAppHeaderShowsBaristaChatIconNearAppNameAndSettingsAndOpensDialog() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = CoffeeViewModel(app)

        composeRule.setContent {
            CoffeeLogTheme {
                CoffeeApp(viewModel = vm)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("btn_barista_chat").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_settings").assertIsDisplayed()

        composeRule.onNodeWithTag("btn_barista_chat").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dialog_barista_chat").assertIsDisplayed()
    }

    @Test
    fun testGrindCrossReferenceAnalyzerSuggestsSingleRecipeGrindOnSameGrinderOnly() {
        val guji = CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c-guji",
                roaster = "Guido",
                name = "Ethiopia Guji",
                origin = "Ethiopia · Guji",
                process = "Natural",
                variety = "Heirloom",
                notes = "",
                roastLevel = "Omni"
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "r-guji-esp",
                    coffeeId = "c-guji",
                    grinder = "DF64",
                    dose = "18",
                    yieldMl = "38",
                    time = "28s",
                    grindSetting = "10.0",
                    recipeType = RECIPE_TYPE_ESPRESSO
                ),
                RecipeEntity(
                    id = "r-guji-brew",
                    coffeeId = "c-guji",
                    grinder = "df64",
                    dose = "15",
                    yieldMl = "250",
                    time = "180s",
                    grindSetting = "22.0",
                    recipeType = RECIPE_TYPE_BREW,
                    brewMethod = "V60"
                )
            )
        )
        val kenyaSingleEsp = CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c-kenya",
                roaster = "Nordic",
                name = "Kenya Nyeri",
                origin = "Kenya · Nyeri",
                process = "Washed",
                variety = "SL28",
                notes = "",
                roastLevel = "Filter"
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "r-kenya-esp",
                    coffeeId = "c-kenya",
                    grinder = "DF64",
                    dose = "18",
                    yieldMl = "40",
                    time = "29s",
                    grindSetting = "10.5",
                    recipeType = RECIPE_TYPE_ESPRESSO
                )
            )
        )
        val colombiaDifferentGrinder = CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c-col",
                roaster = "Dropshot",
                name = "Colombia Huila",
                origin = "Colombia · Huila",
                process = "Washed",
                variety = "Pink Bourbon",
                notes = "",
                roastLevel = "Filter"
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "r-col-brew",
                    coffeeId = "c-col",
                    grinder = "Comandante",
                    dose = "15",
                    yieldMl = "250",
                    time = "175s",
                    grindSetting = "24",
                    recipeType = RECIPE_TYPE_BREW,
                    brewMethod = "V60"
                )
            )
        )

        val coffees = listOf(guji, kenyaSingleEsp, colombiaDifferentGrinder)
        val report = com.example.data.ai.GrindCrossReferenceAnalyzer.analyze(coffees)

        assertEquals(1, report.sameCoffeePairs.size)
        assertEquals(12.0, report.sameCoffeePairs.first().delta, 0.01)

        val kenyaSuggestion = report.singleRecipeSuggestions.first { it.coffeeId == "c-kenya" }
        assertEquals("Espresso", kenyaSuggestion.existingType)
        assertEquals("Brew", kenyaSuggestion.missingType)
        assertEquals("DF64", kenyaSuggestion.grinderName)
        assertEquals(22.5, kenyaSuggestion.suggestedGrind ?: 0.0, 0.01)

        val colSuggestion = report.singleRecipeSuggestions.first { it.coffeeId == "c-col" }
        assertEquals("Comandante", colSuggestion.grinderName)
        assertEquals(null, colSuggestion.suggestedGrind)
        assertTrue(colSuggestion.basisNote.contains("Comandante"))

        val entries = AppKnowledgeScanner.buildScannedEntries(
            userEmail = "barista@example.com",
            allCoffees = coffees,
            roasters = emptyList(),
            customRegions = emptyList(),
            equipment = EquipmentMemoryState(preferredGrinder = "DF64"),
            stopwatch = BrewStopwatchState(),
            learnedGrinders = emptyMap()
        )
        assertTrue(entries.any { it.entryKey == "equipment:grinder_cross_calibration" })

        val contextSummary = BaristaChatContextBuilder.buildContextSummary(
            allCoffees = coffees,
            focusedCoffeeId = "c-kenya",
            equipment = EquipmentMemoryState(preferredGrinder = "DF64"),
            stopwatch = BrewStopwatchState(),
            userQuery = "What brew grind size should I use for Kenya Nyeri on the same grinder?"
        )
        assertTrue(contextSummary.contains("SAME-GRINDER ESPRESSO <-> BREW CROSS-REFERENCE"))
        assertTrue(contextSummary.contains("22.5"))
    }

    @Test
    fun testBaristaChatServiceFastModelErrorMessagesAndGoogleSearchToggleUi() {
        assertEquals("gemini-3.5-flash-lite", com.example.data.ai.BaristaChatService.MODEL_NAME)
        assertTrue(com.example.data.ai.BaristaChatService.isRetryableBusyOrTransient(RuntimeException("503 Service Unavailable")))
        assertTrue(com.example.data.ai.BaristaChatService.isRetryableBusyOrTransient(RuntimeException("429 RESOURCE_EXHAUSTED")))
        assertFalse(com.example.data.ai.BaristaChatService.isRetryableBusyOrTransient(RuntimeException("403 App Check error")))

        assertTrue(
            com.example.data.ai.BaristaChatService.formatReadableError(RuntimeException("503 Model overloaded"))
                .contains("busy", ignoreCase = true)
        )
        assertTrue(
            com.example.data.ai.BaristaChatService.formatReadableError(RuntimeException("429 rate limit exceeded"))
                .contains("rate limit", ignoreCase = true)
        )

        var launchedGoogleQuery: String? = null
        val groundedMessage = BaristaChatMessage(
            id = "m-grounded",
            role = BaristaChatRole.MODEL,
            text = "For DF64 Gen 2, start filter around 50-60.",
            groundingSources = listOf(
                com.example.data.ai.BaristaGroundingSource(
                    title = "DF64 Dial-In Guide",
                    uri = "https://example.com/df64"
                )
            )
        )

        composeRule.setContent {
            CoffeeLogTheme {
                BaristaChatDialog(
                    messages = listOf(groundedMessage),
                    uiState = BaristaChatUiState.Idle,
                    allCoffees = sampleCoffees(),
                    focusedCoffeeId = null,
                    equipment = EquipmentMemoryState(),
                    stopwatch = BrewStopwatchState(),
                    signedInUserEmail = "barista@example.com",
                    onSelectFocusedCoffee = {},
                    onSendMessage = { _, _ -> },
                    onRetryLast = {},
                    onClearChat = {},
                    onDismiss = {},
                    onLaunchGoogleAiMode = { launchedGoogleQuery = it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chip_barista_google_search").assertDoesNotExist()
        composeRule.onNodeWithTag("row_google_ai_mode_search").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_launch_google_ai_mode").assertIsDisplayed().performClick()
        assertEquals("", launchedGoogleQuery)

        composeRule.onNodeWithTag("bubble_grounding_sources").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun testBaristaChatDialogAskRowRemainsVisibleAboveKeyboardAndInsideDialogBounds() {
        composeRule.setContent {
            CoffeeLogTheme {
                BaristaChatDialog(
                    messages = listOf(
                        BaristaChatMessage(
                            id = "m1",
                            role = BaristaChatRole.USER,
                            text = "How should I dial in Ethiopia Guji?"
                        ),
                        BaristaChatMessage(
                            id = "m2",
                            role = BaristaChatRole.MODEL,
                            text = "Try 18.2g in, 38g out in 28s at 93C."
                        )
                    ),
                    uiState = BaristaChatUiState.Idle,
                    allCoffees = sampleCoffees(),
                    focusedCoffeeId = null,
                    equipment = EquipmentMemoryState(preferredGrinder = "DF64"),
                    stopwatch = BrewStopwatchState(),
                    signedInUserEmail = "barista@example.com",
                    onSelectFocusedCoffee = {},
                    onSendMessage = { _, _ -> },
                    onRetryLast = {},
                    onClearChat = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("row_barista_input").assertIsDisplayed()
        composeRule.onNodeWithTag("input_barista_chat_message").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_barista_attach_photo").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_barista_send").assertIsDisplayed()

        val dialogBounds = composeRule.onNodeWithTag("dialog_barista_chat")
            .fetchSemanticsNode()
            .boundsInRoot
        val inputRowBounds = composeRule.onNodeWithTag("row_barista_input")
            .fetchSemanticsNode()
            .boundsInRoot
        val sendBtnBounds = composeRule.onNodeWithTag("btn_barista_send")
            .fetchSemanticsNode()
            .boundsInRoot

        assertTrue(
            "Ask input row bottom (${inputRowBounds.bottom}) must stay inside dialog bottom (${dialogBounds.bottom})",
            inputRowBounds.bottom <= dialogBounds.bottom + 1f
        )
        assertTrue(
            "Send button bottom (${sendBtnBounds.bottom}) must stay inside dialog bottom (${dialogBounds.bottom})",
            sendBtnBounds.bottom <= dialogBounds.bottom + 1f
        )
    }

    @Test
    fun testBaristaChatDialogFillsFullScreenAndRespondsToTouchInputWithMovement() {
        var useGoogle = androidx.compose.runtime.mutableStateOf(false)
        var scanClicked = 0
        var sentPrompt: String? = null
        var dismissed = false
        var underneathClicked = false

        composeRule.setContent {
            CoffeeLogTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    Button(
                        onClick = { underneathClicked = true },
                        modifier = Modifier.testTag("btn_underneath_scaffold")
                    ) {
                        Text("Underneath")
                    }
                    BaristaChatDialog(
                        messages = emptyList(),
                        uiState = BaristaChatUiState.Idle,
                        allCoffees = sampleCoffees(),
                        focusedCoffeeId = null,
                        equipment = EquipmentMemoryState(preferredGrinder = "DF64"),
                        stopwatch = BrewStopwatchState(),
                        signedInUserEmail = "barista@example.com",
                        useGoogleSearch = useGoogle.value,
                        onToggleGoogleSearch = { useGoogle.value = it },
                        onScanAppKnowledge = { scanClicked++ },
                        onSelectFocusedCoffee = {},
                        onSendMessage = { prompt, _ -> sentPrompt = prompt },
                        onRetryLast = {},
                        onClearChat = {},
                        onDismiss = { dismissed = true }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val rootBounds = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        val dialogBounds = composeRule.onNodeWithTag("dialog_barista_chat")
            .fetchSemanticsNode()
            .boundsInRoot
        assertEquals(rootBounds.width, dialogBounds.width, 1f)
        assertEquals(rootBounds.height, dialogBounds.height, 1f)

        // Tap top-left corner of overlay where underneath button lives: must NOT pass through
        composeRule.onNodeWithTag("dialog_barista_chat").performTouchInput {
            down(Offset(20f, 20f))
            moveBy(Offset(2f, 2f))
            up()
        }
        composeRule.waitForIdle()
        assertFalse("Overlay should absorb non-button touches without hitting Scaffold underneath", underneathClicked)

        // Real touch with finger micro-movement on buttons/chips/tabs/inputs must trigger callbacks
        composeRule.onNodeWithTag("chip_barista_google_search").assertDoesNotExist()
        composeRule.onNodeWithTag("btn_launch_google_ai_mode").assertIsDisplayed()

        composeRule.onNodeWithTag("btn_header_scan_app").performTouchInput {
            down(center)
            moveBy(Offset(3f, 3f))
            up()
        }
        composeRule.waitForIdle()
        assertEquals(1, scanClicked)

        composeRule.onNodeWithTag("tab_barista_knowledge_room").performTouchInput {
            down(center)
            moveBy(Offset(3f, 3f))
            up()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_scan_app_knowledge").assertIsDisplayed()

        composeRule.onNodeWithTag("tab_barista_chat").performTouchInput {
            down(center)
            moveBy(Offset(3f, 3f))
            up()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("input_barista_chat_message").performTextReplacement("Hello fast barista")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_barista_send").performTouchInput {
            down(center)
            moveBy(Offset(4f, 4f))
            up()
        }
        composeRule.waitForIdle()
        assertEquals("Hello fast barista", sentPrompt)

        composeRule.onNodeWithTag("btn_close_barista_chat").performTouchInput {
            down(center)
            moveBy(Offset(3f, 3f))
            up()
        }
        composeRule.waitForIdle()
        assertTrue("Close button must respond to real touch", dismissed)
    }

    @Test
    fun testBaristaChatDialogAskInputLiftsAboveImeKeyboardInsets() {
        var hostView: View? = null
        composeRule.setContent {
            hostView = LocalView.current
            CoffeeLogTheme {
                BaristaChatDialog(
                    messages = listOf(
                        BaristaChatMessage(
                            id = "m1",
                            role = BaristaChatRole.USER,
                            text = "Dial in Guji"
                        )
                    ),
                    uiState = BaristaChatUiState.Idle,
                    allCoffees = sampleCoffees(),
                    focusedCoffeeId = null,
                    equipment = EquipmentMemoryState(),
                    stopwatch = BrewStopwatchState(),
                    signedInUserEmail = "barista@example.com",
                    onSelectFocusedCoffee = {},
                    onSendMessage = { _, _ -> },
                    onRetryLast = {},
                    onClearChat = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        val initialInputBottom = composeRule.onNodeWithTag("row_barista_input")
            .fetchSemanticsNode()
            .boundsInRoot
            .bottom

        val imeHeightPx = 420
        composeRule.runOnUiThread {
            val v = hostView!!
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, imeHeightPx))
                .build()
                .toWindowInsets()!!
            v.dispatchApplyWindowInsets(insets)
        }
        composeRule.waitForIdle()

        val inputBoundsWithIme = composeRule.onNodeWithTag("row_barista_input")
            .fetchSemanticsNode()
            .boundsInRoot
        val dialogBottom = composeRule.onNodeWithTag("dialog_barista_chat")
            .fetchSemanticsNode()
            .boundsInRoot
            .bottom

        assertTrue(
            "Ask input row bottom (${inputBoundsWithIme.bottom}) must move above IME (${dialogBottom - imeHeightPx}) instead of staying at $initialInputBottom",
            inputBoundsWithIme.bottom <= dialogBottom - imeHeightPx + 2f
        )
    }

    @Test
    fun testBaristaContextAndKnowledgeRoomSeparateBrewTargetsFromEspressoTargets() = runBlocking {
        val brewStopwatch = BrewStopwatchState(
            mode = com.example.ui.BrewStopwatchMode.POUR_OVER,
            brewType = com.example.ui.StopwatchBrewType.V60,
            doseGrams = "15",
            targetWaterGrams = "250",
            brewActualYieldMl = "235",
            brewGrindSize = "24",
            waterTemp = "92",
            espressoYieldGrams = "36",
            espressoTargetTimeSec = "28",
            espressoGrindSize = "2.5"
        )

        val brewTimerEntry = AppKnowledgeScanner.buildTimerKnowledgeEntry("barista@example.com", brewStopwatch)
        assertEquals("Brew Timer", brewTimerEntry.skillCategory)
        assertEquals("Stopwatch Draft & Recent Brew Telemetry", brewTimerEntry.title)
        assertTrue(brewTimerEntry.content.contains("V60"))
        assertTrue(brewTimerEntry.content.contains("Dose: 15g"))
        assertTrue(brewTimerEntry.content.contains("Target Water: 250ml"))
        assertTrue(brewTimerEntry.content.contains("Brew Yield: 235"))
        assertTrue(brewTimerEntry.content.contains("Brew Grind: 24"))
        assertTrue(brewTimerEntry.content.contains("Water Temp: 92°C"))
        assertFalse(brewTimerEntry.content.contains("36g espresso", ignoreCase = true))
        assertFalse(brewTimerEntry.content.contains("Target Yield: 36"))
        assertFalse(brewTimerEntry.content.contains("Target Time: 28s"))
        assertFalse(brewTimerEntry.content.contains("Grind: 2.5"))
        assertFalse(brewTimerEntry.content.contains("Recent Recorded Espresso Shots"))

        val brewContext = BaristaChatContextBuilder.buildContextSummary(
            allCoffees = sampleCoffees(),
            focusedCoffeeId = null,
            equipment = EquipmentMemoryState(preferredGrinder = "Mignon Specialita", preferredMachine = "Lelit Anna"),
            stopwatch = brewStopwatch,
            knowledgeRoomContext = brewTimerEntry.content
        )
        assertTrue(brewContext.contains("ACTIVE BREW TIMER DRAFT (V60 — POUR-OVER / FILTER, NOT ESPRESSO):"))
        assertTrue(brewContext.contains("15g dose -> 250ml target water, yield 235ml, grind 24, temp 92°C"))
        assertFalse(brewContext.contains("36g espresso"))
        assertFalse(brewContext.contains("espresso target"))
        assertFalse(brewContext.contains("target 28s"))
        assertFalse(brewContext.contains("Recorded Shot History: None yet"))

        val espressoStopwatch = BrewStopwatchState(
            mode = com.example.ui.BrewStopwatchMode.ESPRESSO,
            brewType = com.example.ui.StopwatchBrewType.ESPRESSO,
            doseGrams = "18.5",
            targetWaterGrams = "250",
            espressoYieldGrams = "40",
            espressoTargetTimeSec = "29",
            espressoGrindSize = "3.1",
            waterTemp = "94"
        )
        val espressoTimerEntry = AppKnowledgeScanner.buildTimerKnowledgeEntry("barista@example.com", espressoStopwatch)
        assertEquals("Espresso Timer", espressoTimerEntry.skillCategory)
        assertEquals("Stopwatch Draft & Recent Shot Telemetry", espressoTimerEntry.title)
        assertTrue(espressoTimerEntry.content.contains("Dose: 18.5g"))
        assertTrue(espressoTimerEntry.content.contains("Target Yield: 40ml"))
        assertTrue(espressoTimerEntry.content.contains("Target Time: 29s"))
        assertTrue(espressoTimerEntry.content.contains("Espresso Grind: 3.1"))
        assertTrue(espressoTimerEntry.content.contains("Water Temp: 94°C"))
        assertFalse(espressoTimerEntry.content.contains("250ml"))
        assertFalse(espressoTimerEntry.content.contains("Active Pour Plan"))

        val espressoContext = BaristaChatContextBuilder.buildContextSummary(
            allCoffees = sampleCoffees(),
            focusedCoffeeId = null,
            equipment = EquipmentMemoryState(),
            stopwatch = espressoStopwatch,
            knowledgeRoomContext = espressoTimerEntry.content
        )
        assertTrue(espressoContext.contains("ACTIVE ESPRESSO TIMER DRAFT:"))
        assertTrue(espressoContext.contains("18.5g dose -> 40ml espresso target, target 29s, grind 3.1, temp 94°C"))
        assertFalse(espressoContext.contains("target water"))
        assertFalse(espressoContext.contains("Active Pour Plan"))

        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = Room.inMemoryDatabaseBuilder(app, CoffeeDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repo = KnowledgeRoomRepository(db.knowledgeRoomDao())
            repo.refreshTimerEntry("barista@example.com", brewStopwatch)
            assertEquals(
                "Stopwatch Draft & Recent Brew Telemetry",
                repo.getEntriesForEmail("barista@example.com").first { it.entryKey == "timer:recent_shots" }.title
            )
            repo.refreshTimerEntry("barista@example.com", espressoStopwatch)
            assertEquals(
                "Stopwatch Draft & Recent Shot Telemetry",
                repo.getEntriesForEmail("barista@example.com").first { it.entryKey == "timer:recent_shots" }.title
            )
        } finally {
            db.close()
        }
    }
}
