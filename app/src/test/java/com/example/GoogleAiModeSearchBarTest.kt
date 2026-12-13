package com.example

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageInfo
import android.net.Uri
import android.view.View
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.BaristaChatUiState
import com.example.data.equipment.EquipmentMemoryState
import com.example.ui.BrewStopwatchState
import com.example.ui.dialogs.BaristaChatDialog
import com.example.ui.dialogs.buildGoogleAiModeSearchUrl
import com.example.ui.dialogs.openGoogleAiModeInBrowser
import com.example.ui.dialogs.resolvePreferredBrowserPackage
import com.example.ui.theme.CoffeeLogTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GoogleAiModeSearchBarTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun testBuildGoogleAiModeSearchUrlFormatsBlankWhitespaceAndSpecialCharacters() {
        assertEquals(
            "https://www.google.com/search?udm=50",
            buildGoogleAiModeSearchUrl("   ")
        )
        assertEquals(
            "https://www.google.com/search?q=ethiopia%20guji%20v60&udm=50",
            buildGoogleAiModeSearchUrl("  ethiopia   guji\n  v60  ")
        )
        val specialUrl = buildGoogleAiModeSearchUrl("18g -> 38g & 93C? + sweet")
        val parsed = Uri.parse(specialUrl)
        assertEquals("18g -> 38g & 93C? + sweet", parsed.getQueryParameter("q"))
        assertEquals("50", parsed.getQueryParameter("udm"))
    }

    @Test
    fun testOpenGoogleAiModeInBrowserStartsActionViewIntentWithUdm50() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val launched = openGoogleAiModeInBrowser(app, "fermented anaerobic recipe")
        assertTrue(launched)

        val startedIntent = Shadows.shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, startedIntent.action)
        assertTrue(startedIntent.hasCategory(Intent.CATEGORY_BROWSABLE))
        assertEquals(
            "https://www.google.com/search?q=fermented%20anaerobic%20recipe&udm=50",
            startedIntent.dataString
        )
    }

    @Test
    fun testOpenGoogleAiModeInBrowserBypassesGoogleSearchAppAndTargetsBrowser() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val shadowPm = Shadows.shadowOf(app.packageManager)

        fun registerHttpsHandler(pkg: String, cls: String) {
            val comp = ComponentName(pkg, cls)
            val activityInfo = ActivityInfo().apply {
                packageName = pkg
                name = cls
                exported = true
            }
            shadowPm.addOrUpdateActivity(activityInfo)
            val filter = IntentFilter(Intent.ACTION_VIEW).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addCategory(Intent.CATEGORY_BROWSABLE)
                addDataScheme("https")
            }
            shadowPm.addIntentFilterForActivity(comp, filter)
        }

        registerHttpsHandler("com.google.android.googlequicksearchbox", "com.google.SearchActivity")
        registerHttpsHandler("com.android.chrome", "com.google.android.apps.chrome.Main")

        val preferred = resolvePreferredBrowserPackage(app)
        assertEquals("com.android.chrome", preferred)
        assertNotEquals("com.google.android.googlequicksearchbox", preferred)

        val launched = openGoogleAiModeInBrowser(app, "kenya v60 bloom temperature")
        assertTrue(launched)

        val startedIntent = Shadows.shadowOf(app).nextStartedActivity
        assertEquals("com.android.chrome", startedIntent.`package`)
        assertEquals(
            "kenya v60 bloom temperature",
            startedIntent.data?.getQueryParameter("q")
        )
        assertEquals("50", startedIntent.data?.getQueryParameter("udm"))
    }

    @Test
    fun testGoogleAiModeButtonSitsNearTokensStaysVisibleOnImeAndParsesText() {
        val launchedQueries = mutableListOf<String>()
        var hostView: View? = null

        composeRule.setContent {
            hostView = LocalView.current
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

        composeRule.onNodeWithTag("pill_barista_tokens").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_launch_google_ai_mode").assertIsDisplayed()
        composeRule.onNodeWithTag("row_google_ai_mode_search").assertIsDisplayed()
        composeRule.onNodeWithTag("input_google_ai_mode_search").assertIsDisplayed()

        // Verify AI Mode button sits beside the tokens pill on the same horizontal row
        val tokenBounds = composeRule.onNodeWithTag("pill_barista_tokens")
            .fetchSemanticsNode()
            .boundsInRoot
        val aiButtonBounds = composeRule.onNodeWithTag("btn_launch_google_ai_mode")
            .fetchSemanticsNode()
            .boundsInRoot
        assertTrue(
            "AI Mode button (${aiButtonBounds.left}) should sit to the right of tokens pill (${tokenBounds.right})",
            aiButtonBounds.left >= tokenBounds.right - 2f
        )
        assertTrue(
            "AI Mode button centerY (${aiButtonBounds.center.y}) should align on same row as tokens (${tokenBounds.center.y})",
            abs(aiButtonBounds.center.y - tokenBounds.center.y) <= 24f
        )

        // Remains visible when IME keyboard opens
        composeRule.runOnUiThread {
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, 200))
                .build()
                .toWindowInsets()!!
            hostView!!.dispatchApplyWindowInsets(insets)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pill_barista_tokens").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_launch_google_ai_mode").assertIsDisplayed()

        // Typing in Google search input passes text to AI Mode button near tokens
        composeRule.onNodeWithTag("input_google_ai_mode_search")
            .performTextReplacement("Panama Geisha pour over")
        composeRule.onNodeWithTag("btn_launch_google_ai_mode").performClick()
        assertEquals(listOf("Panama Geisha pour over"), launchedQueries)

        // Keyboard IME search action works directly on input
        composeRule.onNodeWithTag("input_google_ai_mode_search")
            .performTextReplacement("espresso channeling fix")
        composeRule.onNodeWithTag("input_google_ai_mode_search").performImeAction()
        assertEquals(
            listOf("Panama Geisha pour over", "espresso channeling fix"),
            launchedQueries
        )

        // Clearing search bar falls back to chat composer text if user typed there
        composeRule.onNodeWithTag("btn_clear_google_ai_mode_search").performClick()
        composeRule.onNodeWithTag("input_barista_chat_message")
            .performTextReplacement("washed ethiopia bloom ratio")
        composeRule.onNodeWithTag("btn_launch_google_ai_mode").performClick()
        assertEquals(
            listOf("Panama Geisha pour over", "espresso channeling fix", "washed ethiopia bloom ratio"),
            launchedQueries
        )

        // Knowledge Room tab still hides the chat-tab search input row while keeping header AI button
        composeRule.onNodeWithTag("tab_barista_knowledge_room").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("row_google_ai_mode_search").assertDoesNotExist()
        composeRule.onNodeWithTag("btn_launch_google_ai_mode").assertIsDisplayed()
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
