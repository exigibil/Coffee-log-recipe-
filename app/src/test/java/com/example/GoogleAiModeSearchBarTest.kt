package com.example

import android.app.Application
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.BaristaChatUiState
import com.example.data.equipment.EquipmentMemoryState
import com.example.ui.BrewStopwatchState
import com.example.ui.dialogs.BaristaChatDialog
import com.example.ui.dialogs.buildGoogleAiModeSearchUrl
import com.example.ui.dialogs.openGoogleAiModeInBrowser
import com.example.ui.theme.CoffeeLogTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GoogleAiModeSearchBarTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun testBuildGoogleAiModeSearchUrlFormatsBlankAndEncodedQueries() {
        assertEquals(
            "https://www.google.com/search?udm=50",
            buildGoogleAiModeSearchUrl("   ")
        )
        assertEquals(
            "https://www.google.com/search?q=ethiopia%20guji%20v60&udm=50",
            buildGoogleAiModeSearchUrl("  ethiopia guji v60  ")
        )
    }

    @Test
    fun testOpenGoogleAiModeInBrowserStartsActionViewIntentWithUdm50() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val launched = openGoogleAiModeInBrowser(app, "fermented anaerobic recipe")
        assertTrue(launched)

        val startedIntent = Shadows.shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, startedIntent.action)
        assertEquals(
            "https://www.google.com/search?q=fermented%20anaerobic%20recipe&udm=50",
            startedIntent.dataString
        )
    }

    @Test
    fun testGoogleAiModeSearchBarVisibleSignedOutAndSignedInAndTriggersCallback() {
        val launchedQueries = mutableListOf<String>()

        composeRule.setContent {
            CoffeeLogTheme {
                BaristaChatDialog(
                    messages = emptyList(),
                    uiState = BaristaChatUiState.Idle,
                    allCoffees = emptyList(),
                    focusedCoffeeId = null,
                    equipment = EquipmentMemoryState(),
                    stopwatch = BrewStopwatchState(),
                    signedInUserEmail = "barista@example.com",
                    onSelectFocusedCoffee = {},
                    onSendMessage = { _, _ -> },
                    onRetryLast = {},
                    onClearChat = {},
                    onDismiss = {},
                    onLaunchGoogleAiMode = { launchedQueries += it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("row_google_ai_mode_search").assertIsDisplayed()
        composeRule.onNodeWithTag("input_google_ai_mode_search").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_launch_google_ai_mode").assertIsDisplayed()

        composeRule.onNodeWithTag("input_google_ai_mode_search")
            .performTextReplacement("Panama Geisha pour over")
        composeRule.onNodeWithTag("btn_launch_google_ai_mode").performClick()
        assertEquals(listOf("Panama Geisha pour over"), launchedQueries)

        composeRule.onNodeWithTag("input_google_ai_mode_search")
            .performTextReplacement("espresso channeling fix")
        composeRule.onNodeWithTag("input_google_ai_mode_search").performImeAction()
        assertEquals(
            listOf("Panama Geisha pour over", "espresso channeling fix"),
            launchedQueries
        )

        composeRule.onNodeWithTag("btn_clear_google_ai_mode_search").performClick()
        composeRule.onNodeWithTag("btn_launch_google_ai_mode").performClick()
        assertEquals(
            listOf("Panama Geisha pour over", "espresso channeling fix", ""),
            launchedQueries
        )

        composeRule.onNodeWithTag("tab_barista_knowledge_room").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("row_google_ai_mode_search").assertDoesNotExist()
    }

    @Test
    fun testGoogleAiModeSearchBarAlsoVisibleWhenSignedOut() {
        val launchedQueries = mutableListOf<String>()

        composeRule.setContent {
            CoffeeLogTheme {
                BaristaChatDialog(
                    messages = emptyList(),
                    uiState = BaristaChatUiState.Idle,
                    allCoffees = emptyList(),
                    focusedCoffeeId = null,
                    equipment = EquipmentMemoryState(),
                    stopwatch = BrewStopwatchState(),
                    signedInUserEmail = null,
                    onSelectFocusedCoffee = {},
                    onSendMessage = { _, _ -> },
                    onRetryLast = {},
                    onClearChat = {},
                    onDismiss = {},
                    onLaunchGoogleAiMode = { launchedQueries += it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("row_google_ai_mode_search").assertIsDisplayed()
        composeRule.onNodeWithTag("input_google_ai_mode_search").performTextReplacement("roast profile")
        composeRule.onNodeWithTag("btn_launch_google_ai_mode").performClick()
        assertEquals(listOf("roast profile"), launchedQueries)
    }
}
