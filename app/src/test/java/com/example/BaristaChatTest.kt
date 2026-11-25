package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.BaristaChatContextBuilder
import com.example.data.ai.BaristaChatMessage
import com.example.data.ai.BaristaChatRole
import com.example.data.ai.BaristaChatUiState
import com.example.data.equipment.EquipmentMemoryState
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RECIPE_TYPE_ESPRESSO
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.BrewStopwatchState
import com.example.ui.CoffeeApp
import com.example.ui.CoffeeViewModel
import com.example.ui.EspressoShotRecord
import com.example.ui.dialogs.BaristaChatDialog
import com.example.ui.theme.CoffeeLogTheme
import org.junit.Assert.assertEquals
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
        return listOf(CoffeeWithRecipes(coffee = c1, recipes = listOf(r1)))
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
    }

    @Test
    fun testBaristaChatDialogEmptyStateQuickPromptFocusAndComposeInput() {
        val coffees = sampleCoffees()
        var selectedFocus: String? = null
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
                    onSelectFocusedCoffee = { selectedFocus = it },
                    onSendMessage = { prompt, _ -> sentPrompt = prompt },
                    onRetryLast = {},
                    onClearChat = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dialog_barista_chat").assertIsDisplayed()
        composeRule.onNodeWithTag("chip_barista_focus_0").performClick()
        assertEquals("c1", selectedFocus)

        composeRule.onNodeWithTag("chip_barista_prompt_0").performScrollTo().performClick()
        assertEquals("Dial in my last espresso shot", sentPrompt)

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
                text = "Grind slightly finer on DF64 and extend yield to 40g in ~27s."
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
}
