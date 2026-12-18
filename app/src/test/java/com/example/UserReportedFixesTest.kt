package com.example

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.data.lens.CoffeeLensGeminiScanner
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.OcrLineBox
import com.example.data.lens.OcrScanPage
import com.example.data.lens.ParsedLensResult
import com.example.data.local.CoffeeDatabase
import com.example.data.local.entity.BrewPourStageRecord
import com.example.data.local.entity.BrewRecipeCodec
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RECIPE_TYPE_BREW
import com.example.data.local.entity.RECIPE_TYPE_ESPRESSO
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.model.PublicRecipe
import com.example.ui.CoffeeApp
import com.example.ui.CoffeeViewModel
import com.example.ui.SyncCheckState
import com.example.ui.SyncStatus
import com.example.ui.auth.AuthViewModel
import com.example.ui.auth.LoginScreen
import com.example.ui.auth.StorageLocation
import com.example.ui.dialogs.CoffeeVarietyTreeDialog
import com.example.ui.dialogs.CommunityRecipesDialog
import com.example.ui.dialogs.EspressoCompassDialog
import com.example.ui.dialogs.InfoMenuDialog
import com.example.ui.dialogs.SettingsDialog
import com.example.ui.dialogs.BrewStopwatchDialog
import com.example.ui.BrewStopwatchState
import com.example.ui.components.CoffeeActionSnackbarVisuals
import com.example.ui.components.CoffeeMultiActionSnackbarHost
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import com.example.data.origin.CoffeeCountries
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeLogTheme
import com.example.ui.theme.DarkCoffeePalette
import com.example.ui.theme.LightCoffeePalette
import androidx.compose.ui.graphics.Color
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UserReportedFixesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @After
    fun tearDown() {
        CoffeeCountries.clearCustomRegions()
    }

    @Test
    fun testSingleHeaderSettingsButtonAndSyncHealthCheck() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = CoffeeViewModel(app)

        composeRule.setContent {
            CoffeeApp(viewModel = viewModel)
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            viewModel.allCoffees.value.isNotEmpty()
        }
        composeRule.waitForIdle()
        val seeded = viewModel.allCoffees.value
        assertTrue("Expected initial coffees loaded", seeded.isNotEmpty())

        // Single settings button present; old redundant pills must be gone
        composeRule.onNodeWithTag("btn_settings").assertIsDisplayed()
        composeRule.onAllNodesWithTag("sync_status_badge").assertCountEquals(0)
        composeRule.onAllNodesWithTag("storage_mode_badge").assertCountEquals(0)
        composeRule.onAllNodesWithText("saved").assertCountEquals(0)

        // Clicking Settings opens SettingsDialog and runs sync check (Local-only reports AttentionNeeded cleanly)
        composeRule.onNodeWithTag("btn_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_check_sync_health").assertIsDisplayed()
        composeRule.onNodeWithTag("sync_health_banner").assertIsDisplayed()

        // Verify checkSyncHealth transitions to Healthy when cloud matches local IDs in Firebase mode
        viewModel.setStorageLocation(StorageLocation.FIREBASE, userId = "test-uid-sync", databaseId = "")
        val localCoffees = seeded.map { it.coffee }
        val localRecipes = seeded.flatMap { it.recipes }
        viewModel.syncHealthFetcherOverride = {
            Triple(localCoffees, localRecipes, emptyList())
        }
        viewModel.checkSyncHealth()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            viewModel.syncCheckState.value is SyncCheckState.Healthy
        }
        val healthy = viewModel.syncCheckState.value as? SyncCheckState.Healthy
        assertTrue("Expected SyncCheckState.Healthy when local matches remote", healthy != null)
        assertEquals(localCoffees.size, healthy!!.localCoffees)
        assertEquals(localRecipes.size, healthy.remoteRecipes)

        // When remote is missing a coffee, checkSyncHealth flags AttentionNeeded
        viewModel.syncHealthFetcherOverride = {
            Triple(localCoffees.drop(1), localRecipes, emptyList())
        }
        viewModel.checkSyncHealth()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            viewModel.syncCheckState.value is SyncCheckState.AttentionNeeded
        }
        val attention = viewModel.syncCheckState.value as? SyncCheckState.AttentionNeeded
        assertTrue("Expected AttentionNeeded when cloud differs", attention != null)
        assertTrue(attention!!.detail.contains("waiting upload", ignoreCase = true))
    }

    @Test
    fun testSettingsDialogDisplaysSyncHealthyAndAttentionStates() {
        var recheckClicked = false
        val state = SyncCheckState.Healthy(
            localCoffees = 14,
            remoteCoffees = 14,
            localRecipes = 20,
            remoteRecipes = 20,
            checkedAt = 1000L
        )
        composeRule.setContent {
            SettingsDialog(
                currentLocation = StorageLocation.FIREBASE,
                currentUser = null,
                syncStatus = SyncStatus.SYNCED,
                isAutoSyncEnabled = true,
                lastSyncTime = 1000L,
                pendingChangesCount = 0,
                syncFeedbackMessage = null,
                totalCoffeesCount = 14,
                totalRecipesCount = 20,
                syncCheckState = state,
                onCheckSyncHealth = { recheckClicked = true },
                onToggleAutoSync = {},
                onTriggerFullSync = {},
                onSwitchStorageRequested = {},
                onSignOutRequested = {},
                onOpenExportImport = {},
                onDismiss = {}
            )
        }
        composeRule.onNodeWithTag("sync_health_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Sync All Good (14 coffees · 20 recipes)").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_check_sync_health").performClick()
        assertTrue(recheckClicked)
    }

    @Test
    fun testCommunityDialogLastCardCompletelyVisibleWithinListBounds() {
        val recipes = (1..12).map { idx ->
            PublicRecipe(
                id = "pub-$idx",
                authorId = "author-$idx",
                authorName = "Barista $idx",
                coffeeName = "Lot Last Check $idx",
                roaster = "Roaster $idx",
                dose = "18.2",
                yieldMl = "40",
                time = "30",
                grinder = "DF64",
                starCount = idx
            )
        }

        composeRule.setContent {
            CommunityRecipesDialog(
                publicRecipes = recipes,
                searchQuery = "",
                onSearchQueryChange = {},
                onImportRecipe = {},
                onDismiss = {}
            )
        }

        composeRule.onNodeWithTag("community_recipes_list").performScrollToIndex(recipes.size)
        composeRule.waitForIdle()

        val listBounds = composeRule.onNodeWithTag("community_recipes_list").getUnclippedBoundsInRoot()
        val lastCardBounds = composeRule.onNodeWithTag("community_recipe_card_pub-12").getUnclippedBoundsInRoot()
        val lastImportBtnBounds = composeRule.onNodeWithTag("btn_import_recipe_pub-12").getUnclippedBoundsInRoot()

        assertTrue(
            "Last card bottom (${lastCardBounds.bottom}) must be within list bottom (${listBounds.bottom})",
            lastCardBounds.bottom <= listBounds.bottom + androidx.compose.ui.unit.Dp(1f)
        )
        assertTrue(
            "Last card import button bottom (${lastImportBtnBounds.bottom}) must be visible inside list (${listBounds.bottom})",
            lastImportBtnBounds.bottom <= listBounds.bottom + androidx.compose.ui.unit.Dp(1f)
        )
        composeRule.onNodeWithTag("btn_import_recipe_pub-12").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_star_recipe_pub-12").assertIsDisplayed()
    }

    @Test
    fun testAroresaLabelsNeverGuessArushaNeverUseExploreCodeAndFallbackToRegion() {
        // Reproduce exact front + back OCR from user's uploaded images (20261029_203034 & 20261029_203040):
        // Handwritten "18,2 / 6,8 / 40ml / 30 sec" overlaps printed "EXPLORE" -> OCR reads "6e/G8 éxPLORE".
        // Back label has "(G)" monogram only (no roaster name printed).
        val frontPage = OcrScanPage(
            text = """
                18,2/
                6e/G8 éxPLORE
                40ml / 30 sec
                ETHIOPIA
                ARORESA
                250 g
                PAPAYA • PASSION FRUIT • GRAPEFRUIT
            """.trimIndent(),
            lines = listOf(
                OcrLineBox("18,2/", 180, 120, 260, 155),
                OcrLineBox("6e/G8 éxPLORE", 265, 120, 480, 155),
                OcrLineBox("40ml / 30 sec", 490, 120, 660, 155),
                OcrLineBox("ETHIOPIA", 80, 160, 210, 195),
                OcrLineBox("ARORESA", 80, 240, 340, 300),
                OcrLineBox("250 g", 720, 160, 810, 195),
                OcrLineBox("PAPAYA • PASSION FRUIT • GRAPEFRUIT", 80, 340, 740, 375)
            )
        )
        val backPage = OcrScanPage(
            text = """
                REGION / REGIUNE
                Sidama, Aroresa
                PROCESSING / PROCESARE
                Washed
                ALTITUDE / ALTITUDINE
                1800 - 2200 m
                VARIETAL / VARIETATE
                Heirloom
                GROWER / CULTIVATOR
                Smallholder Farmers
                ROASTING PROFILE / PROFIL PRĂJIRE
                O Filter ● Espresso O OMNI
            """.trimIndent()
        )

        // Even when library already contains Arusha & Guido coffees (including an Aroresa coffee!),
        // roaster must NOT be autofilled because no roaster name is printed on the label!
        val libraryWithTrapCoffees = listOf(
            CoffeeWithRecipes(
                coffee = CoffeeEntity(
                    id = "trap-1",
                    roaster = "Arusha",
                    name = "Aroresa",
                    originCountry = "Ethiopia",
                    originZone = "Sidama",
                    origin = "Ethiopia · Sidama",
                    process = "Washed",
                    variety = "Heirloom",
                    notes = "Papaya, passion fruit, grapefruit"
                ),
                recipes = emptyList()
            ),
            CoffeeWithRecipes(
                coffee = CoffeeEntity(
                    id = "trap-2",
                    roaster = "Guido",
                    name = "Aroresa Lot 2",
                    originCountry = "Ethiopia",
                    originZone = "Sidama",
                    origin = "Ethiopia · Sidama",
                    process = "Washed",
                    variety = "Heirloom",
                    notes = "Papaya, passion fruit, grapefruit"
                ),
                recipes = emptyList()
            )
        )

        val parsed = CoffeeLensParser.parsePages(
            pages = listOf(frontPage, backPage),
            knownRoasters = listOf("Arusha", "Guido", "Dropshoot"),
            existingCoffees = libraryWithTrapCoffees
        )

        assertEquals("", parsed.roaster)
        assertTrue(
            "Expected Aroresa coffee name, got '${parsed.name}'",
            parsed.name.equals("Aroresa", ignoreCase = true)
        )
        assertFalse(parsed.name.contains("explore", ignoreCase = true))
        assertFalse(parsed.name.contains("6e/G8", ignoreCase = true))
        assertEquals("Ethiopia", parsed.originCountry)
        assertTrue(parsed.originZone.contains("Sidama", ignoreCase = true))
        assertEquals("Washed", parsed.process)
        assertEquals("Heirloom", parsed.variety)
        assertEquals("Espresso", parsed.roast)

        // Simulated Gemini hallucination during live/photo merge ("Arusha" + "6e/G8 éxPLORE") must be rejected
        val rawCombined = frontPage.text + "\n\n" + backPage.text
        val geminiHallucinated = ParsedLensResult(
            roaster = "Arusha",
            name = "6e/G8 éxPLORE",
            originCountry = "Ethiopia",
            originZone = "Sidama",
            process = "Washed",
            variety = "Heirloom",
            dose = "18.2",
            grindSetting = "6.8",
            yieldMl = "40",
            time = "30"
        )
        val merged = CoffeeLensParser.mergeGeminiAndOcr(
            gemini = geminiHallucinated,
            ocr = parsed,
            rawText = rawCombined
        )
        assertEquals("", merged.roaster)
        assertTrue(merged.name.equals("Aroresa", ignoreCase = true))
        assertFalse(merged.name.contains("explore", ignoreCase = true))

        // Gemini strict JSON parser must also strip 6e/G8 éxPLORE
        val geminiJson = """
            {
              "dose": "18.2",
              "yieldMl": "40",
              "time": "30",
              "grindSetting": "6.8",
              "roaster": "",
              "name": "6e/G8 éxPLORE",
              "country": "Ethiopia",
              "region": "Sidama"
            }
        """.trimIndent()
        val parsedJson = CoffeeLensGeminiScanner.parseStrictJson(geminiJson)
        assertEquals("", parsedJson.name)

        // When coffee name is NOT defined on label, complete with the region name (never prepending country)
        val regionOnlyBack = """
            COUNTRY: Ethiopia
            REGION: Guji
            PROCESSING: Natural
            VARIETY: Arusha
        """.trimIndent()
        val parsedRegionOnly = CoffeeLensParser.parse(
            text = regionOnlyBack,
            knownRoasters = listOf("Arusha", "Guido")
        )
        assertEquals("", parsedRegionOnly.roaster) // "VARIETY: Arusha" must NEVER trigger roaster="Arusha"
        assertEquals("Guji", parsedRegionOnly.name)
    }

    @Test
    fun testInfoMenuHasVarietyTreeButtonWithoutBoldBordersAndAssetExists() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val html = context.assets.open("coffee-variety-tree.html").bufferedReader().use { it.readText() }
        assertTrue(html.contains("data-theme=\"dark\""))
        assertTrue(html.contains("Coffee variety family tree"))
        assertTrue(html.contains("Coffea arabica"))
        // Distinct per-branch color definitions & vertical spine labels
        assertTrue(html.contains("BCOL"))
        assertTrue(html.contains("\"Coffea arabica\":\"#F0A040\""))
        assertTrue(html.contains("\"Ethiopian landraces\":\"#34D399\""))
        assertTrue(html.contains("\"Typica\":\"#FBBF24\""))
        assertTrue(html.contains("\"Bourbon\":\"#F472B6\""))
        assertTrue(html.contains("writing-mode:vertical-rl"))
        assertTrue(html.contains("vtag"))
        assertTrue(html.contains("buildTreeRoots"))
        assertTrue(html.contains("Parent species (Arabica)"))
        assertTrue(html.contains("br(D,0)"))
        assertTrue(html.contains("remWeight>=5"))
        // Tree branch vertical line terminates cleanly at the last fork (L-elbow) with no dangling vertical line
        assertTrue(html.contains(".tr .tr>li:not(:last-child)::after"))
        assertTrue(html.contains(".tr .tr>li:not(:last-child)::before"))
        assertTrue(html.contains(".tr .tr>li:last-child::after"))
        assertTrue(html.contains("var(--pbr,var(--br))"))
        assertTrue(html.contains(";--pbr:"))
        assertTrue(html.contains("border-bottom-left-radius:6px"))
        assertFalse(html.contains(".tr .tr{position:relative;margin-left:14px;padding-left:18px;border-left:"))
        // Scrolled/visual-viewport modal centering & close controls
        assertTrue(html.contains("syncModalPosition"))
        assertTrue(html.contains("visualViewport"))
        assertTrue(html.contains("align-items:center"))

        var varietyTreeOpened = false
        composeRule.setContent {
            InfoMenuDialog(
                onDismiss = {},
                onOpenCoffeeKnowledge = {},
                onOpenEspressoCompass = {},
                onOpenVarietyTree = { varietyTreeOpened = true }
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_menu_espresso_compass").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_menu_coffee_knowledge").assertIsDisplayed()
        composeRule.onNodeWithText("Coffee Guide").assertIsDisplayed()
        composeRule.onNodeWithText("Espresso/Brew").assertIsDisplayed()
        composeRule.onNodeWithText("Step by Step guide for beginners").assertIsDisplayed()
        // Coffee Guide must be first (above Coffee Knowledge)
        val guideBounds = composeRule.onNodeWithTag("btn_menu_espresso_compass").getUnclippedBoundsInRoot()
        val knowledgeBounds = composeRule.onNodeWithTag("btn_menu_coffee_knowledge").getUnclippedBoundsInRoot()
        assertTrue(
            "Coffee Guide (${guideBounds.top}) must appear above Coffee Knowledge (${knowledgeBounds.top})",
            guideBounds.top < knowledgeBounds.top
        )
        // Standard Brew Ratios & Dial-in Golden Rules were moved into each recipe tab inside Brew Recipes
        composeRule.onAllNodesWithText("Standard Brew Ratios", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("Dial-in Golden Rules", substring = true).assertCountEquals(0)

        composeRule.onNodeWithTag("btn_menu_variety_tree").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_menu_variety_tree").performClick()
        assertTrue(varietyTreeOpened)
    }

    @Test
    fun testEspressoCompassReunitesTasteCompassAndBrewRecipesTabs() {
        composeRule.setContent {
            EspressoCompassDialog(onDismiss = {})
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("espresso_compass_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Coffee Guide").assertIsDisplayed()
        composeRule.onNodeWithText("Step by Step guide for beginners").assertIsDisplayed()
        composeRule.onNodeWithTag("compass_brew_tab_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("compass_tab_brew_recipes").assertIsDisplayed()
        composeRule.onNodeWithTag("compass_tab_compass").assertIsDisplayed()

        // Brew Recipes is first (to the left of Taste Compass) and is open by default
        val brewTabBounds = composeRule.onNodeWithTag("compass_tab_brew_recipes").getUnclippedBoundsInRoot()
        val compassTabBounds = composeRule.onNodeWithTag("compass_tab_compass").getUnclippedBoundsInRoot()
        assertTrue(
            "Brew Recipes tab (${brewTabBounds.left}) must sit to the left of Taste Compass tab (${compassTabBounds.left})",
            brewTabBounds.left < compassTabBounds.left
        )

        composeRule.onNodeWithTag("brew_method_tab_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("brew_method_tab_espresso").assertIsDisplayed()
        composeRule.onNodeWithTag("brew_method_tab_v60").assertIsDisplayed()
        composeRule.onNodeWithTag("brew_method_tab_snap").assertIsDisplayed()
        composeRule.onNodeWithTag("brew_method_tab_aeropress").assertIsDisplayed()
        composeRule.onNodeWithTag("brew_method_tab_cold_brew").assertIsDisplayed()
        composeRule.onNodeWithTag("brew_method_tab_french_press").assertIsDisplayed()
        composeRule.onNodeWithTag("knowledge_brew_guides_list").assertIsDisplayed()
        composeRule.onNodeWithText("ESPRESSO").assertIsDisplayed()

        // Espresso tab shows its tailored Standard Brew Ratios & Dial-in Golden Rules below the guide card
        composeRule.onNodeWithTag("knowledge_brew_guides_list").performScrollToIndex(1)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("card_recipe_brew_ratios_0").assertIsDisplayed()
        composeRule.onNodeWithText("Ristretto").assertIsDisplayed()
        composeRule.onNodeWithTag("card_recipe_golden_rules_0").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Dial-in Golden Rules", substring = true).performScrollTo().assertIsDisplayed()

        // Verify V60 tab shows "V60" without "POUR-OVER" and shows V60 ratios & golden rules
        composeRule.onNodeWithTag("brew_method_tab_v60").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("knowledge_brew_guides_list").performScrollToIndex(0)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("V60 / POUR-OVER").assertDoesNotExist()
        composeRule.onNodeWithText("PERCOLATION FILTER").assertIsDisplayed()
        composeRule.onNodeWithTag("knowledge_brew_guides_list").performScrollToIndex(1)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("card_recipe_brew_ratios_1").assertIsDisplayed()
        composeRule.onNodeWithText("Filter / V60 Standard").assertIsDisplayed()
        composeRule.onNodeWithTag("card_recipe_golden_rules_1").performScrollTo().assertIsDisplayed()

        // Verify Snap tab and card header display SNAP 029 L-stripe badge instead of ⚡
        composeRule.onAllNodesWithText("⚡", substring = true).assertCountEquals(0)
        val snapTabBounds = composeRule.onNodeWithTag("brew_method_tab_snap").getUnclippedBoundsInRoot()
        val snapBadgeNode = composeRule.onNodeWithTag("snap_029_badge_tab", useUnmergedTree = true)
        val snapBadgeBounds = snapBadgeNode.getUnclippedBoundsInRoot()
        assertTrue(
            "snapBadgeBounds=$snapBadgeBounds must be inside snapTabBounds=$snapTabBounds",
            snapBadgeBounds.right > snapBadgeBounds.left && snapBadgeBounds.bottom > snapBadgeBounds.top
        )
        snapBadgeNode.assertIsDisplayed()
        composeRule.onNodeWithTag("brew_method_tab_snap").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("knowledge_brew_guides_list").performScrollToIndex(0)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("SNAP (Oddly Specific)").assertIsDisplayed()
        composeRule.onNodeWithTag("snap_029_badge_card").assertIsDisplayed()
        composeRule.onAllNodesWithText("029", useUnmergedTree = true).assertCountEquals(2)

        // Verify AeroPress tab switches to AEROPRESS guide
        composeRule.onNodeWithTag("brew_method_tab_aeropress").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("knowledge_brew_guides_list").performScrollToIndex(0)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("AEROPRESS").assertIsDisplayed()

        // Verify Cold Brew and French Press tabs switch cleanly
        composeRule.onNodeWithTag("brew_method_tab_cold_brew").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("COLD BREW").assertIsDisplayed()
        composeRule.onNodeWithTag("brew_method_tab_french_press").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("FRENCH PRESS").assertIsDisplayed()

        // Switch to Taste Compass (2nd tab)
        composeRule.onNodeWithTag("compass_tab_compass").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_open_compass_source").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun testInfoMenuSubDialogsShowBackToInfoButtonAndNavigateBack() {
        var backClicks = 0
        val dialogStep = androidx.compose.runtime.mutableIntStateOf(0)
        composeRule.setContent {
            when (dialogStep.intValue) {
                0 -> EspressoCompassDialog(
                    onBackToInfo = { backClicks++ },
                    onDismiss = {}
                )
                1 -> com.example.ui.dialogs.CoffeeKnowledgeDialog(
                    onBackToInfo = { backClicks++ },
                    onDismiss = {}
                )
                2 -> com.example.ui.dialogs.BrewAnalysisDialog(
                    allCoffees = emptyList(),
                    onBackToInfo = { backClicks++ },
                    onDismiss = {}
                )
                else -> com.example.ui.dialogs.BrewAnalysisDialog(
                    allCoffees = emptyList(),
                    onBackToInfo = null,
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_back_to_info").assertIsDisplayed().performClick()
        assertEquals(1, backClicks)

        dialogStep.intValue = 1
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_back_to_info").assertIsDisplayed().performClick()
        assertEquals(2, backClicks)

        dialogStep.intValue = 2
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_back_to_info").assertIsDisplayed().performClick()
        assertEquals(3, backClicks)

        // When not opened from Info menu (onBackToInfo = null), back button is hidden
        dialogStep.intValue = 3
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("btn_back_to_info").assertCountEquals(0)
    }

    @Test
    fun testCoffeeVarietyTreeDialogRendersHeaderAndCloseButton() {
        var dismissed = false
        var backClicked = false
        composeRule.setContent {
            CoffeeVarietyTreeDialog(
                onBackToInfo = { backClicked = true },
                onDismiss = { dismissed = true }
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_coffee_variety_tree").assertIsDisplayed()
        composeRule.onNodeWithText("Coffee Variety Family Tree").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_back_to_info").assertIsDisplayed().performClick()
        assertTrue(backClicked)
        composeRule.onNodeWithTag("btn_close_variety_tree").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun testRecipeCardShowsFullMultiWordGrinderNameWithoutOverlap() {
        val coffee = CoffeeEntity(
            id = "c-grinder-test",
            roaster = "Guido",
            name = "Ethiopia Sidama",
            originCountry = "Ethiopia",
            originZone = "Sidama",
            origin = "Ethiopia · Sidama",
            process = "Washed",
            variety = "Heirloom",
            notes = ""
        )
        val recipe = RecipeEntity(
            id = "r-grinder-test",
            coffeeId = "c-grinder-test",
            grinder = "Eureka Mignon Specialita",
            grinderType = "Original",
            machine = "Lelit Anna",
            dose = "18.2",
            yieldMl = "40",
            time = "28",
            grindSetting = "1.4",
            roast = "Espresso"
        )
        composeRule.setContent {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                com.example.ui.components.CoffeeCard(
                    coffeeWithRecipes = CoffeeWithRecipes(coffee, listOf(recipe)),
                    roasterEntity = null,
                    allRoasters = emptyList(),
                    onUpdateCoffeeField = { _, _, _ -> },
                    onUpdateRecipeField = { _, _, _, _ -> },
                    onAddRecipe = {},
                    onDeleteRecipe = { _, _ -> },
                    onDeleteCoffee = {},
                    onCopyCoffee = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("recipe_grinder_r-grinder-test").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Eureka Mignon Specialita").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_public_r-grinder-test").performScrollTo().assertIsDisplayed()

        val grinderLabelBounds = composeRule.onNodeWithText("GRINDER").performScrollTo().getUnclippedBoundsInRoot()
        val grinderBounds = composeRule.onNodeWithTag("recipe_grinder_r-grinder-test").getUnclippedBoundsInRoot()
        val publicToggleBounds = composeRule.onNodeWithTag("toggle_public_r-grinder-test").getUnclippedBoundsInRoot()
        val copyBtnBounds = composeRule.onNodeWithTag("btn_copy_recipe_r-grinder-test").getUnclippedBoundsInRoot()
        assertTrue(
            "GRINDER label (${grinderLabelBounds.top}) and Grinder field (${grinderBounds.top}) must sit on the same row",
            kotlin.math.abs(grinderLabelBounds.top.value - grinderBounds.top.value) < 12f
        )
        assertTrue(
            "Private/Public toggle (${publicToggleBounds.right}) must sit to the left of Copy (${copyBtnBounds.left})",
            publicToggleBounds.right <= copyBtnBounds.left + androidx.compose.ui.unit.Dp(2f)
        )
    }

    @Test
    fun testDedicatedBrewStopwatchPourOverAndEspressoAndApplyToRecipe() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = CoffeeViewModel(app)

        composeRule.setContent {
            CoffeeApp(viewModel = viewModel)
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            viewModel.allCoffees.value.any { it.recipes.isNotEmpty() }
        }
        composeRule.waitForIdle()

        // Stopwatch button sits next to Add button in the nav bar
        composeRule.onNodeWithTag("btn_add_coffee").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_brew_stopwatch").assertIsDisplayed()
        val addBounds = composeRule.onNodeWithTag("btn_add_coffee").getUnclippedBoundsInRoot()
        val timerBounds = composeRule.onNodeWithTag("btn_brew_stopwatch").getUnclippedBoundsInRoot()
        assertTrue(
            "Stopwatch button (${timerBounds.left}) must be placed to the right of Add button (${addBounds.right})",
            timerBounds.left >= addBounds.right - androidx.compose.ui.unit.Dp(2f)
        )

        // Filter, Sort button, A→Z toggle, and Table view button all sit on the SAME row; database coffee sum is on a new row below
        composeRule.onNodeWithTag("filter_roaster_dropdown").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_sort").assertIsDisplayed()
        composeRule.onNodeWithTag("active_sort_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_table_view").assertIsDisplayed()
        composeRule.onNodeWithTag("text_database_coffee_sum").assertIsDisplayed()
        val roasterFilterBounds = composeRule.onNodeWithTag("filter_roaster_dropdown").getUnclippedBoundsInRoot()
        val sortBtnBounds = composeRule.onNodeWithTag("btn_sort").getUnclippedBoundsInRoot()
        val aToZBtnBounds = composeRule.onNodeWithTag("active_sort_bar").getUnclippedBoundsInRoot()
        val tableToggleBounds = composeRule.onNodeWithTag("toggle_table_view").getUnclippedBoundsInRoot()
        val coffeeSumBounds = composeRule.onNodeWithTag("text_database_coffee_sum").getUnclippedBoundsInRoot()
        assertTrue(
            "Roasters filter (${roasterFilterBounds.top}), Sort (${sortBtnBounds.top}), A→Z (${aToZBtnBounds.top}), and Table (${tableToggleBounds.top}) must be on the same horizontal row with Table to the right of A→Z",
            roasterFilterBounds.right <= sortBtnBounds.left + androidx.compose.ui.unit.Dp(2f) &&
                sortBtnBounds.right <= aToZBtnBounds.left + androidx.compose.ui.unit.Dp(2f) &&
                aToZBtnBounds.right <= tableToggleBounds.left + androidx.compose.ui.unit.Dp(2f) &&
                kotlin.math.abs(roasterFilterBounds.top.value - sortBtnBounds.top.value) < 16f &&
                kotlin.math.abs(sortBtnBounds.top.value - aToZBtnBounds.top.value) < 16f &&
                kotlin.math.abs(aToZBtnBounds.top.value - tableToggleBounds.top.value) < 16f
        )
        assertTrue(
            "Database coffee sum (${coffeeSumBounds.top}) must be on a new row below Sort/Filter/A→Z/Table row (${sortBtnBounds.bottom})",
            coffeeSumBounds.top >= sortBtnBounds.bottom - androidx.compose.ui.unit.Dp(1f)
        )

        // Verify Table <-> Cards view toggle works in its new position
        composeRule.onNodeWithTag("toggle_table_view").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("toggle_cards_view").assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_cards_view").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("toggle_table_view").assertIsDisplayed()

        // Open Brew Stopwatch dialog
        composeRule.onNodeWithTag("btn_brew_stopwatch").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_brew_stopwatch").assertIsDisplayed()

        // 1. Verify "Brew" tab (not "Brew / V60 / Snap"), no "Espresso" chip inside Brew list, no "French Press", and "BREW" chip present
        composeRule.onNodeWithText("Brew").assertIsDisplayed()
        composeRule.onAllNodesWithTag("chip_brew_type_espresso").assertCountEquals(0)
        composeRule.onAllNodesWithTag("chip_brew_type_french_press").assertCountEquals(0)
        composeRule.onNodeWithTag("chip_brew_type_brew").assertExists()
        composeRule.onAllNodesWithText("Switch", substring = true).assertCountEquals(0)

        composeRule.onNodeWithTag("chip_brew_type_snap").performClick()
        composeRule.waitForIdle()
        assertEquals(com.example.ui.StopwatchBrewType.SNAP, viewModel.stopwatchState.value.brewType)
        assertEquals("Snap", viewModel.stopwatchState.value.brewType.displayName)
        assertEquals(3, viewModel.stopwatchState.value.pourCount)
        assertEquals(listOf("Bloom", "Pour 2", "Pour 3"), viewModel.stopwatchState.value.preparedPours.map { it.label })

        // Global 1..6 snap selector must NOT exist; per-pour 0..6 Snap dropdowns must exist on #1 Bloom, #2 Pour 2, #3 Pour 3
        (1..6).forEach { count ->
            composeRule.onAllNodesWithTag("btn_snap_count_$count").assertCountEquals(0)
        }
        (1..3).forEach { step ->
            composeRule.onNodeWithTag("dropdown_pour_snap_$step").performScrollTo().assertIsDisplayed()
        }
        composeRule.onNodeWithTag("dropdown_pour_snap_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        (0..6).forEach { opt ->
            composeRule.onNodeWithTag("option_pour_snap_1_$opt").assertExists()
        }
        composeRule.onNodeWithTag("option_pour_snap_1_2").performClick()
        composeRule.waitForIdle()
        assertEquals(2, viewModel.stopwatchState.value.preparedPours[0].snapCount)

        composeRule.onNodeWithTag("dropdown_pour_snap_2").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("option_pour_snap_2_4").performClick()
        composeRule.waitForIdle()
        assertEquals(4, viewModel.stopwatchState.value.preparedPours[1].snapCount)
        assertEquals(0, viewModel.stopwatchState.value.preparedPours[2].snapCount)

        composeRule.onNodeWithTag("btn_pour_count_3").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_pour_ml_1").performScrollTo().performTextReplacement("45")
        composeRule.onNodeWithTag("input_pour_ml_2").performScrollTo().performTextReplacement("100")
        composeRule.onNodeWithTag("input_pour_ml_3").performScrollTo().performTextReplacement("105")
        composeRule.waitForIdle()
        assertEquals(250, viewModel.stopwatchState.value.targetWaterSumMl)
        composeRule.onNodeWithText("250 ml").performScrollTo().assertIsDisplayed()

        // 2. Sequential stage stopwatch: pour #1 (30s) -> Next -> pour #2 (40s) -> Next -> pour #3 (50s) -> Finish = 120s sum
        viewModel.setStopwatchElapsedForTest(30_000L)
        composeRule.onNodeWithTag("btn_stopwatch_next_pour").performScrollTo().performClick()
        composeRule.waitForIdle()
        val afterStage1 = viewModel.stopwatchState.value
        assertEquals(1, afterStage1.activePourIndex)
        assertTrue(afterStage1.preparedPours[0].isCompleted)
        assertTrue("Stage 1 should record ~30s", afterStage1.preparedPours[0].elapsedMs in 30_000L..32_000L)
        assertTrue("Stopwatch must continue running onto stage #2", afterStage1.isRunning)

        viewModel.setStopwatchElapsedForTest(40_000L)
        composeRule.onNodeWithTag("btn_stopwatch_next_pour").performScrollTo().performClick()
        composeRule.waitForIdle()
        val afterStage2 = viewModel.stopwatchState.value
        assertEquals(2, afterStage2.activePourIndex)
        assertEquals(afterStage2.preparedPours.sumOf { it.elapsedMs }, afterStage2.elapsedMs)
        assertTrue("Stage 1+2 sum should be ~70s", afterStage2.elapsedMs in 70_000L..73_000L)

        viewModel.setStopwatchElapsedForTest(50_000L)
        composeRule.onNodeWithTag("btn_stopwatch_next_pour").performScrollTo().performClick()
        composeRule.waitForIdle()
        val afterStage3 = viewModel.stopwatchState.value
        assertFalse("Finishing last pour should stop timer", afterStage3.isRunning)
        assertEquals(afterStage3.preparedPours.sumOf { it.elapsedMs }, afterStage3.elapsedMs)
        assertTrue("Total brew time must equal sum (~120s)", afterStage3.elapsedMs in 120_000L..124_000L)
        val expectedSumSec = ((afterStage3.elapsedMs + 500L) / 1000L).toInt()

        // 3. Save brew result as a NEW RECIPE on an existing coffee (expand Save Brew card first)
        val targetCoffee = viewModel.allCoffees.value.first { it.recipes.isNotEmpty() }
        val initialRecipeCount = targetCoffee.recipes.size
        composeRule.onNodeWithTag("btn_toggle_stopwatch_save_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dropdown_save_mode").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_save_mode_new_recipe").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_stopwatch_save_new_recipe").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            val updated = viewModel.allCoffees.value.find { it.coffee.id == targetCoffee.coffee.id }
            (updated?.recipes?.size ?: 0) == initialRecipeCount + 1
        }
        val addedRecipe = viewModel.allCoffees.value
            .find { it.coffee.id == targetCoffee.coffee.id }!!
            .recipes.last()
        assertEquals(RECIPE_TYPE_BREW, addedRecipe.recipeType)
        assertEquals("Snap", addedRecipe.brewMethod)
        assertEquals("250", addedRecipe.targetWaterMl)
        assertEquals("250", addedRecipe.yieldMl)
        assertEquals("", addedRecipe.notes) // Personal notes must NOT contain brew recipe breakdown
        val decodedStages = BrewRecipeCodec.decodePourStages(addedRecipe.pourStagesJson)
        assertEquals(3, decodedStages.size)
        assertEquals(listOf("Bloom", "Pour 2", "Pour 3"), decodedStages.map { it.label })
        assertEquals(2, decodedStages[0].snaps)
        assertEquals(4, decodedStages[1].snaps)
        assertEquals(null, decodedStages[2].snaps)
        assertEquals(250, BrewRecipeCodec.sumPourWaterMl(decodedStages))
        val composedStageSumSec = BrewRecipeCodec.sumPourTimeSeconds(decodedStages)
        assertEquals("${composedStageSumSec}s", addedRecipe.time)

        // 3b. Verify "Update Recipe" on a coffee WITHOUT a Brew recipe shows notice and NEVER inserts a new recipe
        val espressoOnlyCoffee = viewModel.allCoffees.value.first { cwr ->
            cwr.recipes.isNotEmpty() && cwr.recipes.none { it.recipeType == RECIPE_TYPE_BREW }
        }
        val espressoOnlyInitialCount = espressoOnlyCoffee.recipes.size
        val espressoOnlyExistingId = espressoOnlyCoffee.recipes.first().id
        composeRule.onNodeWithTag("dropdown_save_mode").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_save_mode_update_recipe").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dropdown_stopwatch_update_coffee").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("${espressoOnlyCoffee.coffee.roaster} – ${espressoOnlyCoffee.coffee.name}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("text_update_fallback_notice").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithTag("btn_stopwatch_apply_recipe").assertCountEquals(0)
        val refreshedAfterNotice = viewModel.allCoffees.value.find { it.coffee.id == espressoOnlyCoffee.coffee.id }!!
        assertEquals(espressoOnlyInitialCount, refreshedAfterNotice.recipes.size)
        assertEquals(RECIPE_TYPE_ESPRESSO, refreshedAfterNotice.recipes.first { it.id == espressoOnlyExistingId }.recipeType)

        // 4. Switch to Espresso: verify all 5 KPI target fields (including Temp °C) sit in ONE row
        composeRule.onNodeWithTag("tab_stopwatch_espresso").performClick()
        composeRule.waitForIdle()
        viewModel.resetStopwatch()
        composeRule.onNodeWithTag("row_espresso_kpi_targets").performScrollTo().assertIsDisplayed()
        val kpiDoseBounds = composeRule.onNodeWithTag("input_stopwatch_espresso_dose").getUnclippedBoundsInRoot()
        val kpiYieldBounds = composeRule.onNodeWithTag("input_stopwatch_espresso_yield").getUnclippedBoundsInRoot()
        val kpiTimeBounds = composeRule.onNodeWithTag("input_stopwatch_espresso_target_time").getUnclippedBoundsInRoot()
        val kpiGrindBounds = composeRule.onNodeWithTag("input_stopwatch_espresso_grind").getUnclippedBoundsInRoot()
        val kpiTempBounds = composeRule.onNodeWithTag("input_stopwatch_espresso_temp").getUnclippedBoundsInRoot()
        assertTrue(
            "All 5 Espresso KPI target inputs (including Temp) must share one row",
            kotlin.math.abs(kpiDoseBounds.top.value - kpiTempBounds.top.value) < 6f &&
                kpiDoseBounds.right <= kpiYieldBounds.left + androidx.compose.ui.unit.Dp(4f) &&
                kpiYieldBounds.right <= kpiTimeBounds.left + androidx.compose.ui.unit.Dp(4f) &&
                kpiTimeBounds.right <= kpiGrindBounds.left + androidx.compose.ui.unit.Dp(4f) &&
                kpiGrindBounds.right <= kpiTempBounds.left + androidx.compose.ui.unit.Dp(4f)
        )

        composeRule.onNodeWithTag("input_stopwatch_espresso_dose").performScrollTo().performTextReplacement("18")
        composeRule.onNodeWithTag("input_stopwatch_espresso_yield").performScrollTo().performTextReplacement("36")
        composeRule.onNodeWithTag("input_stopwatch_espresso_target_time").performScrollTo().performTextReplacement("28")

        // Advice card never shows from running/unlogged timer; log 2 shots (2.6 @ 17s, then 2.4 @ 21s)
        composeRule.onNodeWithTag("input_stopwatch_espresso_grind").performScrollTo().performTextReplacement("2.6")
        viewModel.setStopwatchElapsedForTest(17_000L)
        composeRule.onNodeWithTag("btn_stopwatch_save_shot").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("input_stopwatch_espresso_grind").performScrollTo().performTextReplacement("2.4")
        viewModel.setStopwatchElapsedForTest(21_000L)
        composeRule.onNodeWithTag("btn_stopwatch_first_drip").performScrollTo().performClick()
        composeRule.onNodeWithTag("btn_stopwatch_save_shot").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            viewModel.stopwatchState.value.espressoShots.size >= 2
        }
        composeRule.onNodeWithTag("card_espresso_kpi_advice").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Grind finer", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Too fast: 21.0 s / 28 s", substring = true).assertIsDisplayed()

        // Reset button clears shot log
        composeRule.onNodeWithTag("espresso_shot_row_1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_stopwatch_reset_shots").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            viewModel.stopwatchState.value.espressoShots.isEmpty() &&
                composeRule.onAllNodesWithTag("espresso_shot_row_1").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onAllNodesWithTag("espresso_shot_row_1").assertCountEquals(0)
        assertTrue("Reset must clear espresso shot log", viewModel.stopwatchState.value.espressoShots.isEmpty())

        // Log slow 35s shot -> shows Too slow verdict from stopped shot
        viewModel.setStopwatchElapsedForTest(35_000L)
        composeRule.onNodeWithTag("btn_stopwatch_save_shot").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            viewModel.stopwatchState.value.espressoShots.isNotEmpty()
        }
        composeRule.onNodeWithText("Too slow: 35.0 s / 28 s", substring = true).performScrollTo().assertIsDisplayed()

        // Apply to existing Espresso recipe by id (choosing coffee -> recipe -> waterTemp) updates time, grindSetting, waterTemp without inserting
        val currentTargetCoffee = viewModel.allCoffees.value.first { it.coffee.id == targetCoffee.coffee.id }
        val targetRecipe = currentTargetCoffee.recipes.first { it.recipeType != RECIPE_TYPE_BREW }
        val countBeforeUpdate = currentTargetCoffee.recipes.size
        composeRule.onNodeWithTag("btn_toggle_stopwatch_save_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dropdown_save_mode").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_save_mode_update_recipe").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dropdown_stopwatch_update_coffee").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("${targetCoffee.coffee.roaster} – ${targetCoffee.coffee.name}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_stopwatch_recipe_temp").performScrollTo().performTextReplacement("93")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_stopwatch_apply_recipe").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            val refreshedCoffee = viewModel.allCoffees.value.find { it.coffee.id == targetCoffee.coffee.id }
            val updated = refreshedCoffee?.recipes?.find { it.id == targetRecipe.id }
            refreshedCoffee?.recipes?.size == countBeforeUpdate &&
                updated?.time == "35s" &&
                updated.grindSetting == "2.4" &&
                updated.waterTemp == "93°C" &&
                !updated.notes.contains("First drip")
        }

        // 5. Add a brand NEW COFFEE with this stopwatch recipe
        val countBeforeNewCoffee = viewModel.allCoffees.value.size
        composeRule.onNodeWithTag("dropdown_save_mode").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_save_mode_new_coffee").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_stopwatch_new_coffee_roaster").performScrollTo().performTextReplacement("Stopwatch Roasters")
        composeRule.onNodeWithTag("input_stopwatch_new_coffee_name").performScrollTo().performTextReplacement("Stopwatch Dial Lot")
        composeRule.onNodeWithTag("btn_stopwatch_save_new_coffee").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            viewModel.allCoffees.value.size == countBeforeNewCoffee + 1
        }
        val createdCoffee = viewModel.allCoffees.value.find { it.coffee.name == "Stopwatch Dial Lot" }
        assertTrue("Expected new coffee with stopwatch recipe", createdCoffee != null)
        assertEquals("35s", createdCoffee!!.recipes.first().time)
        assertEquals("2.4", createdCoffee.recipes.first().grindSetting)
    }

    @Test
    fun testBrewRecipeBlockDisplaysMethodAndComposedPourTimesWithoutNotesLeak() {
        val coffee = CoffeeEntity(
            id = "c-brew-card",
            roaster = "Guido",
            name = "Ethiopia Filter Lot",
            originCountry = "Ethiopia",
            originZone = "Sidama",
            origin = "Ethiopia · Sidama",
            process = "Washed",
            variety = "Heirloom",
            notes = "Jasmine, peach"
        )
        val stages = listOf(
            BrewPourStageRecord(1, "Bloom", "50", 35),
            BrewPourStageRecord(2, "Pour 2", "100", 40),
            BrewPourStageRecord(3, "Pour 3", "100", 45)
        )
        val brewRecipe = RecipeEntity(
            id = "r-brew-card",
            coffeeId = "c-brew-card",
            grinder = "Comandante C40",
            dose = "15",
            targetWaterMl = "250",
            yieldMl = "225",
            time = "${BrewRecipeCodec.sumPourTimeSeconds(stages)}s",
            waterTemp = "94°C",
            roast = "Filter",
            notes = "",
            recipeType = RECIPE_TYPE_BREW,
            brewMethod = "V60",
            pourStagesJson = BrewRecipeCodec.encodePourStages(stages)
        )
        var addedBrewCount = 0
        composeRule.setContent {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                com.example.ui.components.CoffeeCard(
                    coffeeWithRecipes = CoffeeWithRecipes(coffee, listOf(brewRecipe)),
                    roasterEntity = null,
                    allRoasters = emptyList(),
                    onUpdateCoffeeField = { _, _, _ -> },
                    onUpdateRecipeField = { _, _, _, _ -> },
                    onAddRecipe = {},
                    onDeleteRecipe = { _, _ -> },
                    onDeleteCoffee = {},
                    onCopyCoffee = { _, _ -> },
                    onAddBrewRecipe = { addedBrewCount++ }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("badge_brew_recipe_r-brew-card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("brew_method_select_r-brew-card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("V60").assertIsDisplayed()
        composeRule.onNodeWithTag("brew_total_time_r-brew-card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("brew_pour_stages_r-brew-card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("brew_pour_stage_r-brew-card_1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("#1 Bloom").assertIsDisplayed()
        composeRule.onNodeWithText("POUR-OVERS (3) · 120s · 250ml").assertIsDisplayed()
        composeRule.onNodeWithTag("recipe_notes_r-brew-card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("recipe_notes_r-brew-card").assertTextContains("Personal info")
        composeRule.onNodeWithTag("btn_add_brew_recipe_c-brew-card").performScrollTo().performClick()
        assertEquals(1, addedBrewCount)
    }

    @Test
    fun testSettingsDarkModeSwitchTogglesThemeAndPersists() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = app.getSharedPreferences("coffee_settings_prefs", Context.MODE_PRIVATE)
        prefs.edit().remove("dark_mode_enabled").apply()

        val viewModel = CoffeeViewModel(app)
        var observedBg: Color = DarkCoffeePalette.background

        composeRule.setContent {
            val isDark by viewModel.isDarkMode.collectAsState()
            CoffeeLogTheme(darkTheme = isDark) {
                observedBg = CoffeeBackground
            }
            CoffeeApp(viewModel = viewModel)
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            viewModel.allCoffees.value.isNotEmpty()
        }
        composeRule.waitForIdle()

        assertTrue("Dark mode must be enabled by default", viewModel.isDarkMode.value)
        assertEquals(DarkCoffeePalette.background, observedBg)

        composeRule.onNodeWithTag("btn_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("switch_dark_mode").assertIsDisplayed()
        val headerIconBounds = composeRule.onNodeWithTag("icon_settings_header").getUnclippedBoundsInRoot()
        val darkSwitchBounds = composeRule.onNodeWithTag("switch_dark_mode").getUnclippedBoundsInRoot()
        val headerCenterY = (headerIconBounds.top + headerIconBounds.bottom) / 2
        val switchCenterY = (darkSwitchBounds.top + darkSwitchBounds.bottom) / 2
        assertTrue(
            "Dark mode toggle must be on the same row as the Settings icon",
            kotlin.math.abs(headerCenterY.value - switchCenterY.value) <= 12f
        )
        composeRule.onNodeWithTag("switch_dark_mode").performClick()
        composeRule.waitForIdle()

        assertFalse("Dark mode should toggle off when switch clicked", viewModel.isDarkMode.value)
        assertEquals(LightCoffeePalette.background, observedBg)

        // Verify preference survives a fresh ViewModel instance
        val reloadedVm = CoffeeViewModel(app)
        assertFalse("Light mode preference should persist", reloadedVm.isDarkMode.value)

        // Restore default cleanly
        viewModel.setDarkMode(true)
    }

    @Test
    fun testSyncAndMergeReconcilesSupersededRemoteIdsToHealthy() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = CoffeeViewModel(app)

        composeRule.setContent {
            CoffeeApp(viewModel = viewModel)
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            viewModel.allCoffees.value.any { it.recipes.isNotEmpty() }
        }
        composeRule.waitForIdle()

        val localList = viewModel.allCoffees.value
        val firstCoffee = localList.first { it.recipes.isNotEmpty() }
        val firstRecipe = firstCoffee.recipes.first()

        // Remote simulates a duplicate coffee+recipe ID uploaded from another device with matching coffeeDeduplicationKey & grinder/machine
        val remoteCoffeesMap = localList.associate { it.coffee.id to it.coffee }.toMutableMap()
        val remoteRecipesMap = localList.flatMap { it.recipes }.associateBy { it.id }.toMutableMap()
        val remoteRoastersMap = viewModel.allRoasters.value.associateBy { it.name }.toMutableMap()

        val dupCoffeeId = "remote-dup-coffee-id"
        val dupRecipeId = "remote-dup-recipe-id"
        remoteCoffeesMap[dupCoffeeId] = firstCoffee.coffee.copy(id = dupCoffeeId, notes = "Remote merged tasting note")
        remoteRecipesMap[dupRecipeId] = firstRecipe.copy(id = dupRecipeId, coffeeId = dupCoffeeId)

        val deletedRemoteCoffees = mutableListOf<String>()
        val deletedRemoteRecipes = mutableListOf<String>()

        viewModel.syncDelegateOverride = object : CoffeeViewModel.FirestoreSyncDelegate {
            override suspend fun fetchAllUserData(userId: String) =
                Triple(remoteCoffeesMap.values.toList(), remoteRecipesMap.values.toList(), remoteRoastersMap.values.toList())

            override suspend fun fetchCustomRegions(userId: String) = emptyList<com.example.data.local.entity.CustomRegionEntity>()

            override suspend fun syncAllLocalToFirebase(
                userId: String,
                coffees: List<CoffeeEntity>,
                recipes: List<RecipeEntity>,
                roasters: List<com.example.data.local.entity.RoasterEntity>,
                authorName: String,
                customRegions: List<com.example.data.local.entity.CustomRegionEntity>
            ) {
                coffees.forEach { remoteCoffeesMap[it.id] = it }
                recipes.forEach { remoteRecipesMap[it.id] = it }
                roasters.forEach { remoteRoastersMap[it.name] = it }
            }

            override suspend fun deleteCoffee(userId: String, coffeeId: String) {
                deletedRemoteCoffees.add(coffeeId)
                remoteCoffeesMap.remove(coffeeId)
            }

            override suspend fun deleteRecipe(userId: String, recipeId: String) {
                deletedRemoteRecipes.add(recipeId)
                remoteRecipesMap.remove(recipeId)
            }
        }

        viewModel.setStorageLocation(StorageLocation.FIREBASE, userId = "test-reconcile-uid", databaseId = "")

        // Before full sync, remote duplicate IDs would cause Sync out of date
        viewModel.checkSyncHealth()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            viewModel.syncCheckState.value is SyncCheckState.AttentionNeeded
        }

        // Now run full sync & merge: superseded remote IDs must be cleaned up and post-merge check must be Healthy!
        viewModel.triggerFullDatabaseSync()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            viewModel.syncCheckState.value is SyncCheckState.Healthy
        }

        assertTrue("Superseded duplicate coffee ID must be removed from Firestore", dupCoffeeId in deletedRemoteCoffees)
        assertTrue("Superseded duplicate recipe ID must be removed from Firestore", dupRecipeId in deletedRemoteRecipes)
        assertEquals(SyncStatus.SYNCED, viewModel.syncStatus.value)
        val healthy = viewModel.syncCheckState.value as SyncCheckState.Healthy
        assertEquals(healthy.localCoffees, healthy.remoteCoffees)
        assertEquals(healthy.localRecipes, healthy.remoteRecipes)
    }

    @Test
    fun testOfflineRoomDatabaseStoresAndQueriesCoffeeBeanEntries() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, CoffeeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val coffeeDao = db.coffeeDao()

        val ethiopiaBean = CoffeeEntity(
            id = "c-offline-1",
            roaster = "Guido",
            name = "Bensa Segera",
            originCountry = "Ethiopia",
            originZone = "Sidama",
            altitude = "2100m",
            origin = "Ethiopia · Sidama",
            process = "Washed",
            variety = "Heirloom",
            notes = "Jasmine, bergamot",
            roastLevel = "Filter"
        )
        val colombiaBean = CoffeeEntity(
            id = "c-offline-2",
            roaster = "Dropshot",
            name = "El Paraiso Lychee",
            originCountry = "Colombia",
            originZone = "Cauca",
            altitude = "1950m",
            origin = "Colombia · Cauca",
            process = "Anaerobic Washed",
            variety = "Pink Bourbon",
            notes = "Lychee, rose",
            roastLevel = "Omni"
        )
        val brewRecipe = RecipeEntity(
            id = "r-offline-brew",
            coffeeId = "c-offline-1",
            grinder = "Comandante C40",
            dose = "15",
            targetWaterMl = "250",
            yieldMl = "225",
            time = "135s",
            roast = "Filter",
            recipeType = RECIPE_TYPE_BREW,
            brewMethod = "V60",
            pourStagesJson = BrewRecipeCodec.encodePourStages(
                listOf(
                    BrewPourStageRecord(1, "Bloom", "50", 35),
                    BrewPourStageRecord(2, "Pour 2", "100", 50),
                    BrewPourStageRecord(3, "Pour 3", "100", 50)
                )
            )
        )

        coffeeDao.upsertCoffeeWithRecipes(ethiopiaBean, listOf(brewRecipe))
        coffeeDao.insertCoffee(colombiaBean)

        val allOffline = coffeeDao.getAllCoffees().first()
        assertEquals(2, allOffline.size)

        val searchSidama = coffeeDao.searchCoffeesOffline("Sidama").first()
        assertEquals(1, searchSidama.size)
        assertEquals("Bensa Segera", searchSidama.first().coffee.name)
        assertEquals(1, searchSidama.first().recipes.size)

        val byRoaster = coffeeDao.getCoffeesByRoasterOffline("Dropshot").first()
        assertEquals(1, byRoaster.size)
        assertEquals("El Paraiso Lychee", byRoaster.first().coffee.name)

        db.close()
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w360dp-h640dp")
    fun testStopwatchButtonsFitSingleLineAndMokaPotRemovedFromBrew() {
        assertFalse(
            "Moka Pot must NOT be in Brew method options",
            com.example.ui.components.BREW_METHOD_OPTIONS.any { it.contains("Moka", ignoreCase = true) }
        )
        assertFalse(
            "French Press must be removed from Brew method options",
            com.example.ui.components.BREW_METHOD_OPTIONS.any { it.equals("French Press", ignoreCase = true) }
        )
        assertTrue(
            "BREW must replace French Press in Brew method options",
            com.example.ui.components.BREW_METHOD_OPTIONS.contains("BREW")
        )
        assertTrue(
            "Moka pot and Ibrik must share one Roast option",
            com.example.ui.components.ROAST_PROFILE_OPTIONS.contains("Moka pot / Ibrik")
        )
        assertFalse(com.example.ui.components.ROAST_PROFILE_OPTIONS.contains("Ibrik"))

        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = CoffeeViewModel(app)

        composeRule.setContent {
            com.example.ui.dialogs.BrewStopwatchDialog(
                state = viewModel.stopwatchState.collectAsState().value,
                allCoffees = emptyList(),
                onToggleRunning = { viewModel.toggleStopwatchRunning() },
                onReset = { viewModel.resetStopwatch() },
                onSelectMode = { viewModel.setStopwatchMode(it) },
                onSelectBrewType = { viewModel.setStopwatchBrewType(it) },
                onSetPourCount = { viewModel.setPourCount(it) },
                onUpdateStageWaterMl = { _, _ -> },
                onSelectActiveStage = {},
                onAdvancePourStage = { viewModel.advancePourStage() },
                onRemovePourSplit = {},
                onMarkFirstDrip = { viewModel.markEspressoFirstDrip() },
                onRecordEspressoShot = {},
                onUpdateDose = {},
                onUpdateYieldGrams = {},
                onUpdateTargetTimeSec = {},
                onUpdateGrindSize = {},
                onUpdateActualYieldGrams = {},
                onApplyToRecipe = { _, _ -> },
                onSaveAsNewRecipe = { _, _, _, _ -> },
                onSaveAsNewCoffeeWithRecipe = { _, _, _, _, _, _, _, _, _ -> },
                onDismiss = {}
            )
        }
        composeRule.waitForIdle()

        // Moka Pot & French Press chips must NOT exist in Brew Stopwatch; BREW chip must exist
        composeRule.onAllNodesWithTag("chip_brew_type_moka_pot").assertCountEquals(0)
        composeRule.onAllNodesWithTag("chip_brew_type_french_press").assertCountEquals(0)
        composeRule.onAllNodesWithText("Moka Pot").assertCountEquals(0)
        composeRule.onAllNodesWithText("French Press").assertCountEquals(0)
        composeRule.onNodeWithTag("chip_brew_type_brew").assertExists()

        // Brew "Next: Pour 2" text must fit on a single line without overflow inside btn_stopwatch_next_pour
        val nextBtn = composeRule.onNodeWithTag("btn_stopwatch_next_pour")
        nextBtn.assertIsDisplayed()
        val nextTextNode = composeRule.onNodeWithText("Next: Pour 2", useUnmergedTree = true)
        nextTextNode.assertIsDisplayed()
        val nextBtnBounds = nextBtn.getUnclippedBoundsInRoot()
        val nextTextBounds = nextTextNode.getUnclippedBoundsInRoot()
        val nextLayoutResults = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        nextTextNode.fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult]
            .action?.invoke(nextLayoutResults)
        assertTrue("Expected TextLayoutResult for Next: Pour 2", nextLayoutResults.isNotEmpty())
        val nextLayout = nextLayoutResults.first()
        val nextBtnWidthPx = (nextBtnBounds.right - nextBtnBounds.left).value * app.resources.displayMetrics.density
        val nextLineWidth = nextLayout.getLineRight(0) - nextLayout.getLineLeft(0)
        val nextDiag = "bounds=$nextBtnBounds textBounds=$nextTextBounds layoutSize=${nextLayout.size} lineW=$nextLineWidth mpW=${nextLayout.multiParagraph.width} ellipsized=${nextLayout.isLineEllipsized(0)}"
        assertEquals("Next: Pour 2 must render on 1 line ($nextDiag)", 1, nextLayout.lineCount)
        assertFalse("Next: Pour 2 must not be ellipsized ($nextDiag)", nextLayout.isLineEllipsized(0))
        assertFalse("Next: Pour 2 must not overflow vertically ($nextDiag)", nextLayout.didOverflowHeight)
        assertTrue(
            "Next: Pour 2 measured glyph width must fit comfortably inside button ($nextDiag)",
            nextLineWidth > 0f && nextLineWidth <= nextLayout.size.width + 1f && nextLayout.size.width < nextBtnWidthPx
        )
        assertTrue(
            "Next: Pour 2 must fit horizontally inside button ($nextDiag)",
            nextTextBounds.left >= nextBtnBounds.left && nextTextBounds.right <= nextBtnBounds.right
        )

        // Switch to Espresso: "First Drip" text must fit on a single line without truncation inside btn_stopwatch_first_drip
        composeRule.onNodeWithTag("tab_stopwatch_espresso").performClick()
        composeRule.waitForIdle()
        val dripBtn = composeRule.onNodeWithTag("btn_stopwatch_first_drip")
        dripBtn.assertIsDisplayed()
        val dripTextNode = composeRule.onNodeWithText("First Drip", useUnmergedTree = true)
        dripTextNode.assertIsDisplayed()
        val dripBtnBounds = dripBtn.getUnclippedBoundsInRoot()
        val dripTextBounds = dripTextNode.getUnclippedBoundsInRoot()
        val dripLayoutResults = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        dripTextNode.fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult]
            .action?.invoke(dripLayoutResults)
        assertTrue("Expected TextLayoutResult for First Drip", dripLayoutResults.isNotEmpty())
        val dripLayout = dripLayoutResults.first()
        val dripBtnWidthPx = (dripBtnBounds.right - dripBtnBounds.left).value * app.resources.displayMetrics.density
        val dripLineWidth = dripLayout.getLineRight(0) - dripLayout.getLineLeft(0)
        val dripDiag = "bounds=$dripBtnBounds textBounds=$dripTextBounds layoutSize=${dripLayout.size} lineW=$dripLineWidth mpW=${dripLayout.multiParagraph.width} ellipsized=${dripLayout.isLineEllipsized(0)}"
        assertEquals("First Drip must render on 1 line ($dripDiag)", 1, dripLayout.lineCount)
        assertFalse("First Drip must not be ellipsized ($dripDiag)", dripLayout.isLineEllipsized(0))
        assertFalse("First Drip must not overflow vertically ($dripDiag)", dripLayout.didOverflowHeight)
        assertTrue(
            "First Drip measured glyph width must fit comfortably inside button ($dripDiag)",
            dripLineWidth > 0f && dripLineWidth <= dripLayout.size.width + 1f && dripLayout.size.width < dripBtnWidthPx
        )
        assertTrue(
            "First Drip must fit horizontally inside button ($dripDiag)",
            dripTextBounds.left >= dripBtnBounds.left && dripTextBounds.right <= dripBtnBounds.right
        )
    }

    @Test
    fun testCoffeeBeanEntityAndDaoLocalPersistence() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, CoffeeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val beanDao = db.coffeeBeanDao()
        val beanRepository = com.example.data.local.repository.CoffeeBeanRepository(beanDao)

        val bean1 = com.example.data.local.entity.CoffeeBean(
            name = "Yirgacheffe Worka",
            roaster = "DropShot",
            roastLevel = "Light",
            origin = "Ethiopia · Gedeb",
            processingMethod = "Washed",
            variety = "Heirloom",
            altitude = "2100m",
            notes = "Jasmine, bergamot"
        )
        val bean2 = com.example.data.local.entity.CoffeeBean(
            name = "Finca La Palma",
            roaster = "Origo",
            roastLevel = "Medium",
            origin = "Colombia · Huila",
            processingMethod = "Natural",
            variety = "Caturra",
            altitude = "1850m",
            notes = "Red berry, cocoa"
        )

        val id1 = beanRepository.insert(bean1)
        val id2 = beanRepository.insert(bean2)
        assertTrue(id1 > 0L && id2 > 0L)

        val allBeans = beanRepository.allCoffeeBeans.first()
        assertEquals(2, allBeans.size)

        val loaded = beanRepository.getById(id1)
        assertTrue(loaded != null)
        assertEquals("Yirgacheffe Worka", loaded!!.name)
        assertEquals("DropShot", loaded.roaster)
        assertEquals("Light", loaded.roastLevel)
        assertEquals("Ethiopia · Gedeb", loaded.origin)
        assertEquals("Washed", loaded.processingMethod)

        val searchNatural = beanRepository.searchCoffeeBeans("Natural").first()
        assertEquals(1, searchNatural.size)
        assertEquals("Finca La Palma", searchNatural.first().name)

        beanRepository.update(loaded.copy(roastLevel = "Medium-Light"))
        assertEquals("Medium-Light", beanRepository.getById(id1)?.roastLevel)

        beanRepository.deleteById(id2)
        assertEquals(1, beanRepository.getAllCoffeeBeansList().size)

        db.close()
    }

    @Test
    fun testCoffeeBeanScannerViewModelProcessesCameraBitmapAndSavesIdentifiedBean() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, CoffeeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val beanRepo = com.example.data.local.repository.CoffeeBeanRepository(db.coffeeBeanDao())
        val app = ApplicationProvider.getApplicationContext<Application>()
        val scannerVm = com.example.ui.CoffeeBeanScannerViewModel(app, beanRepo)

        val sampleBagText = """
            TIM WENDELBOE COFFEE ROASTERS
            TAMANA PEABERRY
            Origin: Colombia, Huila
            Process: Washed
            Roast Level: Light
            Variety: Caturra
            Altitude: 1950m
            Notes: Apricot, milk chocolate
        """.trimIndent()

        scannerVm.textRecognitionOverride = {
            OcrScanPage(
                text = sampleBagText,
                lines = listOf(
                    OcrLineBox("TIM WENDELBOE COFFEE ROASTERS", 20, 20, 440, 65),
                    OcrLineBox("TAMANA PEABERRY", 20, 80, 420, 140),
                    OcrLineBox("Origin: Colombia, Huila", 20, 160, 400, 200),
                    OcrLineBox("Process: Washed", 20, 210, 320, 245),
                    OcrLineBox("Roast Level: Light", 20, 255, 340, 290),
                    OcrLineBox("Variety: Caturra", 20, 300, 300, 335),
                    OcrLineBox("Altitude: 1950m", 20, 345, 300, 380),
                    OcrLineBox("Notes: Apricot, milk chocolate", 20, 390, 460, 425)
                ),
                width = 480,
                height = 480
            )
        }

        val cameraBitmap = android.graphics.Bitmap.createBitmap(
            480,
            480,
            android.graphics.Bitmap.Config.ARGB_8888
        )
        scannerVm.processCameraBitmap(cameraBitmap, 0)

        var attempts = 0
        while (scannerVm.uiState.value.status !is com.example.ui.CoffeeBeanScanStatus.Identified && attempts < 100) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            kotlinx.coroutines.delay(50)
            attempts++
        }

        val state = scannerVm.uiState.value
        assertTrue("Expected Identified status, got ${state.status}", state.status is com.example.ui.CoffeeBeanScanStatus.Identified)
        val identified = state.identifiedBean
        assertTrue("Expected non-null identifiedBean", identified != null)
        assertTrue("Expected name to contain Tamana, got ${identified!!.name}", identified.name.contains("Tamana", ignoreCase = true))
        assertTrue("Expected roaster to contain Tim Wendelboe, got ${identified.roaster}", identified.roaster.contains("Tim Wendelboe", ignoreCase = true))
        assertTrue("Expected origin to contain Colombia, got ${identified.origin}", identified.origin.contains("Colombia", ignoreCase = true))
        assertTrue("Expected processingMethod to contain Washed, got ${identified.processingMethod}", identified.processingMethod.contains("Washed", ignoreCase = true))
        assertEquals("Light", identified.roastLevel)

        scannerVm.saveIdentifiedBean()
        var saveAttempts = 0
        while (beanRepo.getAllCoffeeBeansList().isEmpty() && saveAttempts < 100) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            kotlinx.coroutines.delay(50)
            saveAttempts++
        }

        val persistedBeans = beanRepo.getAllCoffeeBeansList()
        assertEquals(1, persistedBeans.size)
        assertEquals(identified.name, persistedBeans.first().name)
        assertEquals(identified.roaster, persistedBeans.first().roaster)

        cameraBitmap.recycle()
        db.close()
    }

    @Test
    fun testSimplifiedSettingsUnifiedSyncExportImportDuplicateMergeAndClearLocalDatabase(): Unit = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("coffee_settings_prefs", Context.MODE_PRIVATE)
            .edit()
            .remove("fresh_empty_database")
            .commit()

        val viewModel = CoffeeViewModel(app)
        composeRule.setContent {
            CoffeeApp(viewModel = viewModel)
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            viewModel.allCoffees.value.isNotEmpty()
        }
        composeRule.waitForIdle()

        // 1. Open Settings -> verify unified compact Firebase Sync card, header row, Equipment button (not inline), single Export / Import, no Secure Sync / old cleanup tools
        composeRule.onNodeWithTag("btn_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("row_settings_header").assertIsDisplayed()
        composeRule.onNodeWithTag("switch_dark_mode").assertIsDisplayed()
        composeRule.onNodeWithTag("card_firebase_sync_menu").assertIsDisplayed()
        composeRule.onNodeWithTag("sync_health_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("switch_auto_sync").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_trigger_full_sync").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_settings_equipment").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithTag("input_settings_preferred_grinder").assertCountEquals(0)
        composeRule.onAllNodesWithText("Share & Sync").assertCountEquals(0)
        composeRule.onAllNodesWithText("Secure Sync").assertCountEquals(0)
        composeRule.onAllNodesWithText("Field Cleanup & Undo Log").assertCountEquals(0)
        composeRule.onAllNodesWithText("Clean Auto-Generated Shot Notes…").assertCountEquals(0)

        // 2. Open Export / Import -> no Secure Sync tab, has Export + Import + Merge Duplicate Coffees
        composeRule.onNodeWithTag("btn_settings_export_import").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_export_import").assertIsDisplayed()
        composeRule.onAllNodesWithText("Secure Sync").assertCountEquals(0)
        composeRule.onNodeWithTag("btn_save_json_file").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_save_csv_file").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_pick_import_file").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_import_merge").performScrollTo().assertIsDisplayed()

        // 3. Tap Merge Duplicate Coffees when no duplicates exist -> shows clear message
        composeRule.onNodeWithTag("btn_export_import_merge_duplicates").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            viewModel.mergeDuplicatesStatus.value != null
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("text_merge_duplicates_status")
            .performScrollTo()
            .assertTextContains("No duplicate coffees found", substring = true)

        // 4. Add an actual duplicate coffee, then tap Merge Duplicate Coffees -> message + user review dialog -> confirm merge
        val existingCoffee = viewModel.allCoffees.value.first().coffee
        viewModel.addCoffee(
            roaster = existingCoffee.roaster,
            name = existingCoffee.name,
            originCountry = existingCoffee.originCountry,
            originZone = existingCoffee.originZone,
            process = existingCoffee.process,
            variety = existingCoffee.variety,
            notes = ""
        )
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            viewModel.allCoffees.value.count {
                it.coffee.roaster.equals(existingCoffee.roaster, ignoreCase = true) &&
                    it.coffee.name.equals(existingCoffee.name, ignoreCase = true)
            } >= 2
        }
        composeRule.onNodeWithTag("btn_export_import_merge_duplicates").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            viewModel.duplicateCoffeeGroupsToConfirm.value.isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_duplicate_coffees_cleanup").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_confirm_merge_duplicate_coffees").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            viewModel.duplicateCoffeeGroupsToConfirm.value.isEmpty() &&
                viewModel.mergeDuplicatesStatus.value?.contains("Merged", ignoreCase = true) == true
        }
        composeRule.onNodeWithTag("btn_close_export_import").performClick()
        composeRule.waitForIdle()

        // 5. Open Settings -> Clean Up Local Database -> confirm -> database becomes empty and stays empty on fresh ViewModel
        composeRule.onNodeWithTag("btn_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_clear_local_database").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_confirm_clear_local_database").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            viewModel.allCoffees.value.isEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("empty_database_state").assertIsDisplayed()

        // Simulate app restart with fresh ViewModel: must stay empty (not re-seed sample database)
        val freshVm = CoffeeViewModel(app)
        freshVm.repository.awaitInitialSeed()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertEquals(0, app.let {
            CoffeeDatabase.getDatabase(it).coffeeDao().getCoffeeCount()
        })

        // Clean up shared preference and restore seed data synchronously for subsequent tests
        app.getSharedPreferences("coffee_settings_prefs", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("fresh_empty_database", false)
            .commit()
        freshVm.repository.resetToSeedData()
    }

    @Test
    fun testAccountSelectionBackButtonReturnsToSettingsMenu() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val authViewModel = AuthViewModel()
        val coffeeViewModel = CoffeeViewModel(app)

        // Initial launch before any storage choice: no back button shown
        assertFalse(authViewModel.returnToSettingsOnBack.value)
        assertNull(authViewModel.previousStorageLocation.value)

        authViewModel.chooseStorageLocation(StorageLocation.LOCAL)
        assertEquals(StorageLocation.LOCAL, authViewModel.storageLocation.value)

        // Switching storage mode from Settings remembers previous location and enables Back
        authViewModel.resetStorageChoice(fromSettings = true)
        assertNull(authViewModel.storageLocation.value)
        assertEquals(StorageLocation.LOCAL, authViewModel.previousStorageLocation.value)
        assertTrue(authViewModel.returnToSettingsOnBack.value)

        composeRule.setContent {
            CoffeeLogTheme {
                LoginScreen(
                    authViewModel = authViewModel,
                    onStorageSelected = {},
                    onBackToSettings = {
                        if (authViewModel.returnToPreviousStorage() != null) {
                            coffeeViewModel.isSettingsOpen.value = true
                        }
                    }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("btn_back_to_settings").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(StorageLocation.LOCAL, authViewModel.storageLocation.value)
        assertFalse(authViewModel.returnToSettingsOnBack.value)
        assertNull(authViewModel.previousStorageLocation.value)
        assertTrue(coffeeViewModel.isSettingsOpen.value)

        // If user came from FIREBASE via Settings and is signed out, returning restores LOCAL safely
        authViewModel.chooseStorageLocation(StorageLocation.FIREBASE)
        authViewModel.signOut(fromSettings = true)
        assertTrue(authViewModel.returnToSettingsOnBack.value)
        assertEquals(StorageLocation.LOCAL, authViewModel.returnToPreviousStorage())
    }

    @Test
    fun testExportImportBackButtonReturnsToSettingsMenu() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = CoffeeViewModel(app)
        viewModel.setStorageLocation(StorageLocation.LOCAL)

        composeRule.setContent {
            CoffeeLogTheme {
                CoffeeApp(viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("btn_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("row_settings_header").assertIsDisplayed()

        composeRule.onNodeWithTag("btn_settings_export_import").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_export_import").assertIsDisplayed()
        composeRule.onAllNodesWithTag("row_settings_header").assertCountEquals(0)

        composeRule.onNodeWithTag("btn_back_export_import_to_settings").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onAllNodesWithTag("dialog_export_import").assertCountEquals(0)
        composeRule.onNodeWithTag("row_settings_header").assertIsDisplayed()
        assertTrue(viewModel.isSettingsOpen.value)
        assertFalse(viewModel.isShareSyncOpen.value)
    }

    @Test
    fun testCoffeeCardHeaderSingleRowWithBeanInfoBetweenNameAndCopy() {
        val coffee = CoffeeEntity(
            id = "c-header-test",
            roaster = "Gardelli",
            name = "Ethiopia Worka",
            originCountry = "Ethiopia",
            originZone = "Gedeb",
            process = "Washed",
            variety = "Heirloom",
            notes = "Jasmine"
        )
        var knowledgeOpened = false
        composeRule.setContent {
            CoffeeLogTheme {
                Box(modifier = Modifier.width(androidx.compose.ui.unit.Dp(360f))) {
                    com.example.ui.components.CoffeeCard(
                        coffeeWithRecipes = CoffeeWithRecipes(coffee, emptyList()),
                        roasterEntity = null,
                        allRoasters = emptyList(),
                        onUpdateCoffeeField = { _, _, _ -> },
                        onUpdateRecipeField = { _, _, _, _ -> },
                        onAddRecipe = {},
                        onDeleteRecipe = { _, _ -> },
                        onDeleteCoffee = {},
                        onCopyCoffee = { _, _ -> },
                        onOpenKnowledge = { knowledgeOpened = true }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val roasterBounds = composeRule.onNodeWithTag("roaster_select_c-header-test").assertIsDisplayed().getUnclippedBoundsInRoot()
        val nameBounds = composeRule.onNodeWithTag("cell_Coffee Name").assertIsDisplayed().getUnclippedBoundsInRoot()
        val infoBounds = composeRule.onNodeWithTag("btn_coffee_knowledge_c-header-test").assertIsDisplayed().getUnclippedBoundsInRoot()
        val copyBounds = composeRule.onNodeWithTag("btn_copy_all_c-header-test").assertIsDisplayed().getUnclippedBoundsInRoot()
        val deleteBounds = composeRule.onNodeWithTag("btn_delete_c-header-test").assertIsDisplayed().getUnclippedBoundsInRoot()

        val centerY = { b: androidx.compose.ui.unit.DpRect -> (b.top.value + b.bottom.value) / 2f }
        val refY = centerY(roasterBounds)
        assertTrue("Coffee name must be on the same row as roaster", kotlin.math.abs(centerY(nameBounds) - refY) < 12f)
        assertTrue("Info button must be on the same row as roaster", kotlin.math.abs(centerY(infoBounds) - refY) < 12f)
        assertTrue("Copy button must be on the same row as roaster", kotlin.math.abs(centerY(copyBounds) - refY) < 12f)
        assertTrue("Delete button must be on the same row as roaster", kotlin.math.abs(centerY(deleteBounds) - refY) < 12f)

        assertTrue("Roaster must be left of Coffee Name", roasterBounds.right <= nameBounds.left + androidx.compose.ui.unit.Dp(2f))
        assertTrue("Coffee Name must be left of Info button", nameBounds.right <= infoBounds.left + androidx.compose.ui.unit.Dp(2f))
        assertTrue("Info button must be between Coffee Name and Copy button", infoBounds.right <= copyBounds.left + androidx.compose.ui.unit.Dp(2f))
        assertTrue("Copy button must be left of Delete button", copyBounds.right <= deleteBounds.left + androidx.compose.ui.unit.Dp(2f))

        composeRule.onNodeWithTag("btn_coffee_knowledge_c-header-test").performClick()
        assertTrue("Clicking coffee-bean info icon must open knowledge dialog", knowledgeOpened)
    }

    @Test
    fun testBrewRecipeSnapAndV60SingleCompactRowPerPourWithInlineWait() {
        val snapStages = listOf(
            BrewPourStageRecord(stepNumber = 1, label = "Bloom", waterMl = "50", timeSec = 35, snaps = 2, waitSec = 15),
            BrewPourStageRecord(stepNumber = 2, label = "Pour 2", waterMl = "100", timeSec = 30, snaps = 3, waitSec = 10),
            BrewPourStageRecord(stepNumber = 3, label = "Pour 3", waterMl = "100", timeSec = 35, snaps = 1, waitSec = 0)
        )
        val snapRecipe = RecipeEntity(
            id = "r-snap-compact",
            coffeeId = "c-compact",
            grinder = "Comandante C40",
            dose = "15",
            targetWaterMl = "250",
            yieldMl = "225",
            time = "125",
            waterTemp = "93°C",
            roast = "Filter",
            notes = "",
            recipeType = RECIPE_TYPE_BREW,
            brewMethod = "Snap",
            pourStagesJson = BrewRecipeCodec.encodePourStages(snapStages)
        )
        composeRule.setContent {
            CoffeeLogTheme {
                Box(modifier = Modifier.width(androidx.compose.ui.unit.Dp(360f))) {
                    com.example.ui.components.BrewRecipeBlock(
                        coffeeId = "c-compact",
                        recipe = snapRecipe,
                        onUpdateRecipeField = { _, _, _, _ -> },
                        onUpdateBrewPourStages = { _, _, _ -> },
                        onCopyRecipe = {},
                        onDeleteRecipe = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val stage1RowBounds = composeRule.onNodeWithTag("brew_pour_stage_r-snap-compact_1").assertIsDisplayed().getUnclippedBoundsInRoot()
        val snap1Bounds = composeRule.onNodeWithTag("dropdown_recipe_pour_snap_r-snap-compact_1").assertIsDisplayed().getUnclippedBoundsInRoot()
        val wait1Bounds = composeRule.onNodeWithTag("brew_pour_wait_r-snap-compact_1").assertIsDisplayed().getUnclippedBoundsInRoot()
        val stage2RowBounds = composeRule.onNodeWithTag("brew_pour_stage_r-snap-compact_2").assertIsDisplayed().getUnclippedBoundsInRoot()

        val centerY = { b: androidx.compose.ui.unit.DpRect -> (b.top.value + b.bottom.value) / 2f }
        assertTrue(
            "Snap dropdown must sit on the exact same row as Stage 1",
            kotlin.math.abs(centerY(snap1Bounds) - centerY(stage1RowBounds)) < 4f
        )
        assertTrue(
            "Wait field must sit inline on the same row as Stage 1 instead of adding an extra row",
            kotlin.math.abs(centerY(wait1Bounds) - centerY(stage1RowBounds)) < 4f &&
                wait1Bounds.bottom <= stage2RowBounds.top + androidx.compose.ui.unit.Dp(2f)
        )
        val rowHeight = stage1RowBounds.bottom.value - stage1RowBounds.top.value
        assertTrue(
            "Compact single-row pour height should stay compact (<= 44dp in Robolectric), was ${rowHeight}dp (snap=${snap1Bounds.bottom.value - snap1Bounds.top.value}, wait=${wait1Bounds.bottom.value - wait1Bounds.top.value})",
            rowHeight <= 44f
        )
    }

    @Test
    fun testCoffeeCardNotesAndRecipeWaterTempPersonalInfoSameRowAndTwoLineWrap() {
        val coffeeShort = CoffeeEntity(
            id = "c-row-short",
            roaster = "Guido",
            name = "Ethiopia Guji",
            origin = "Ethiopia",
            process = "Natural",
            variety = "Heirloom",
            notes = "Jasmine"
        )
        val espressoShort = RecipeEntity(
            id = "r-row-short",
            coffeeId = "c-row-short",
            grinder = "DF64",
            dose = "18",
            yieldMl = "36",
            time = "28s",
            waterTemp = "93°C",
            notes = "Sweet",
            recipeType = RECIPE_TYPE_ESPRESSO
        )
        val brewLong = RecipeEntity(
            id = "r-row-long",
            coffeeId = "c-row-short",
            grinder = "Comandante",
            dose = "15",
            targetWaterMl = "250",
            yieldMl = "225",
            time = "180",
            waterTemp = "94°C",
            notes = "Bright citrus aroma\nSilky honey finish\nGrind 1 click finer next brew",
            recipeType = RECIPE_TYPE_BREW,
            brewMethod = "V60",
            pourStagesJson = BrewRecipeCodec.encodePourStages(
                listOf(BrewPourStageRecord(1, "Bloom", "50", 30, waitSec = 15))
            )
        )

        composeRule.setContent {
            CoffeeLogTheme {
                Box(
                    modifier = Modifier
                        .width(androidx.compose.ui.unit.Dp(412f))
                        .verticalScroll(androidx.compose.foundation.rememberScrollState())
                ) {
                    com.example.ui.components.CoffeeCard(
                        coffeeWithRecipes = CoffeeWithRecipes(
                            coffee = coffeeShort,
                            recipes = listOf(espressoShort, brewLong)
                        ),
                        roasterEntity = null,
                        allRoasters = emptyList(),
                        onUpdateCoffeeField = { _, _, _ -> },
                        onUpdateRecipeField = { _, _, _, _ -> },
                        onUpdateBrewPourStages = { _, _, _ -> },
                        onAddRecipe = {},
                        onDeleteRecipe = { _, _ -> },
                        onDeleteCoffee = {},
                        onCopyCoffee = { _, _ -> }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val centerY = { b: androidx.compose.ui.unit.DpRect -> (b.top.value + b.bottom.value) / 2f }

        // 1. Coffee card NOTES label and coffee_notes field on the same row
        val coffeeNotesLabelBounds = composeRule.onNodeWithText("NOTES").performScrollTo().getUnclippedBoundsInRoot()
        val coffeeNotesFieldBounds = composeRule.onNodeWithTag("coffee_notes_c-row-short").performScrollTo().getUnclippedBoundsInRoot()
        assertTrue(
            "Coffee NOTES label (${coffeeNotesLabelBounds.right}) must sit left of notes field (${coffeeNotesFieldBounds.left})",
            coffeeNotesLabelBounds.right <= coffeeNotesFieldBounds.left + androidx.compose.ui.unit.Dp(2f)
        )
        assertTrue(
            "Coffee NOTES label and field must share the same row",
            kotlin.math.abs(centerY(coffeeNotesLabelBounds) - centerY(coffeeNotesFieldBounds)) <= 10f
        )

        // 2. Espresso recipe: Water Temp and short Personal Info ("Sweet") share the same row and stay 1 line tall
        val espTempBounds = composeRule.onNodeWithTag("recipe_water_temp_r-row-short").performScrollTo().getUnclippedBoundsInRoot()
        val espNotesBounds = composeRule.onNodeWithTag("recipe_notes_r-row-short").performScrollTo().getUnclippedBoundsInRoot()
        assertTrue(
            "Water temp (${espTempBounds.right}) must sit left of Personal Info (${espNotesBounds.left}) on the same row",
            espTempBounds.right <= espNotesBounds.left + androidx.compose.ui.unit.Dp(2f)
        )
        assertTrue(
            "Water temp and short Personal Info must align on the same row",
            kotlin.math.abs(centerY(espTempBounds) - centerY(espNotesBounds)) <= 10f
        )

        // 3. Brew recipe: Water Temp and long Personal Info share the same row, with long Personal Info wrapping to 2 rows (taller than 1-row short memo)
        val brewTempBounds = composeRule.onNodeWithTag("recipe_water_temp_r-row-long").performScrollTo().getUnclippedBoundsInRoot()
        val brewNotesBounds = composeRule.onNodeWithTag("recipe_notes_r-row-long").performScrollTo().getUnclippedBoundsInRoot()
        assertTrue(
            "Brew Water temp (${brewTempBounds.right}) must sit left of Personal Info (${brewNotesBounds.left}) on the same row",
            brewTempBounds.right <= brewNotesBounds.left + androidx.compose.ui.unit.Dp(2f)
        )
        composeRule.onAllNodesWithText("WATER TEMP").assertCountEquals(0)
        val shortHeight = espNotesBounds.bottom.value - espNotesBounds.top.value
        val longHeight = brewNotesBounds.bottom.value - brewNotesBounds.top.value
        val espTempWidth = espTempBounds.right.value - espTempBounds.left.value
        val espNotesWidth = espNotesBounds.right.value - espNotesBounds.left.value
        assertTrue(
            "Brew Water temp and 2-row Personal Info must stay on the same row",
            kotlin.math.abs(centerY(brewTempBounds) - centerY(brewNotesBounds)) <= 16f
        )
        assertTrue(
            "Water temp field must stay compact (<= 47dp), was ${espTempWidth}dp",
            espTempWidth <= 47f
        )
        assertTrue(
            "Personal info field must expand into freed space (>= 180dp and > 3x temp field ${espTempWidth}dp), was ${espNotesWidth}dp",
            espNotesWidth >= 180f && espNotesWidth > espTempWidth * 3f
        )
        assertTrue(
            "Short personal info ($shortHeight dp) must stay compact single-row height",
            shortHeight <= 44f
        )
        assertTrue(
            "Long personal info ($longHeight dp) must cap cleanly at 2 rows without expanding to 3+ rows",
            longHeight <= 44f
        )
    }

    @Test
    fun testStopwatchAndAppSnackbarBottomPlacementAndOpenButtonVisible() {
        val hostState = SnackbarHostState()
        var opened = false
        var undone = false

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                val scope = rememberCoroutineScope()
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    scope.launch {
                        hostState.showSnackbar(
                            CoffeeActionSnackbarVisuals(
                                message = "Coffee already in your log: added a new recipe",
                                undoLabel = "Undo",
                                onUndo = { undone = true },
                                openLabel = "Open",
                                onOpen = { opened = true }
                            )
                        )
                    }
                }
                BrewStopwatchDialog(
                    state = BrewStopwatchState(),
                    allCoffees = emptyList(),
                    onToggleRunning = {},
                    onReset = {},
                    onSelectMode = {},
                    onSelectBrewType = {},
                    onSetPourCount = {},
                    onUpdateStageWaterMl = { _, _ -> },
                    onSelectActiveStage = {},
                    onAdvancePourStage = {},
                    onRemovePourSplit = {},
                    onMarkFirstDrip = {},
                    onRecordEspressoShot = {},
                    onUpdateDose = {},
                    onUpdateYieldGrams = {},
                    onUpdateTargetTimeSec = {},
                    onUpdateGrindSize = {},
                    onUpdateActualYieldGrams = {},
                    onApplyToRecipe = { _, _ -> },
                    onSaveAsNewRecipe = { _, _, _, _ -> },
                    onSaveAsNewCoffeeWithRecipe = { _, _, _, _, _, _, _, _, _ -> },
                    onDismiss = {},
                    snackbarHostState = hostState
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithTag("coffee_action_snackbar").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("coffee_action_snackbar").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_snackbar_undo").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_snackbar_open").assertIsDisplayed()

        val dialogBounds = composeRule.onNodeWithTag("dialog_brew_stopwatch").getUnclippedBoundsInRoot()
        val snackbarBounds = composeRule.onNodeWithTag("coffee_action_snackbar").getUnclippedBoundsInRoot()
        val openBounds = composeRule.onNodeWithTag("btn_snackbar_open").getUnclippedBoundsInRoot()
        val undoBounds = composeRule.onNodeWithTag("btn_snackbar_undo").getUnclippedBoundsInRoot()

        val dialogMidY = (dialogBounds.top.value + dialogBounds.bottom.value) / 2f
        assertTrue(
            "Stopwatch snackbar top (${snackbarBounds.top}) must be in bottom half (> $dialogMidY), never overlapping top-left header/logo",
            snackbarBounds.top.value > dialogMidY
        )
        assertTrue(
            "Open button (${openBounds.left}..${openBounds.right}) must fit inside snackbar (${snackbarBounds.left}..${snackbarBounds.right})",
            openBounds.left.value >= snackbarBounds.left.value && openBounds.right.value <= snackbarBounds.right.value
        )
        assertTrue(
            "Undo (${undoBounds.right}) must sit cleanly left of Open (${openBounds.left})",
            undoBounds.right.value <= openBounds.left.value + 1f
        )
        assertTrue(
            "Open button must satisfy >= 48dp touch target, was ${(openBounds.bottom.value - openBounds.top.value)}dp",
            (openBounds.bottom.value - openBounds.top.value) >= 47.5f
        )

        composeRule.onNodeWithTag("btn_snackbar_open").performClick()
        composeRule.waitForIdle()
        assertTrue("Clicking Open on snackbar must invoke onOpen", opened)
        assertFalse("Clicking Open must not invoke onUndo", undone)
    }

    @Test
    fun testCoffeeAppScaffoldSnackbarSitsAtBottomBelowHeaderLogo() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = CoffeeViewModel(app)
        val hostState = SnackbarHostState()

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = CoffeeBackground,
                    snackbarHost = {
                        CoffeeMultiActionSnackbarHost(hostState = hostState)
                    }
                ) { _ ->
                    Box(modifier = Modifier.fillMaxSize()) {
                        CoffeeApp(viewModel = viewModel)
                    }
                }
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    hostState.showSnackbar(
                        CoffeeActionSnackbarVisuals(
                            message = "Updated recipe (28s)",
                            openLabel = "Open",
                            onOpen = {}
                        )
                    )
                }
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithTag("coffee_action_snackbar").fetchSemanticsNodes().isNotEmpty()
        }

        val logoBounds = composeRule.onNodeWithContentDescription("Coffee Log Logo").getUnclippedBoundsInRoot()
        val snackbarBounds = composeRule.onNodeWithTag("coffee_action_snackbar").getUnclippedBoundsInRoot()
        val openBounds = composeRule.onNodeWithTag("btn_snackbar_open").getUnclippedBoundsInRoot()

        assertTrue(
            "Snackbar top (${snackbarBounds.top}) must be far below Coffee Log logo bottom (${logoBounds.bottom})",
            snackbarBounds.top.value > logoBounds.bottom.value + 150f
        )
        assertTrue(
            "Open button (${openBounds.left}..${openBounds.right}) must fit cleanly inside snackbar",
            openBounds.left.value >= snackbarBounds.left.value && openBounds.right.value <= snackbarBounds.right.value
        )
    }

    @Test
    fun testCoffeeCardRoasterDropdownIsCompactWithFixedSearchBarOnTop() {
        val coffee = CoffeeEntity(
            id = "c-roaster-search",
            roaster = "Guido",
            name = "Sidama Bensa",
            origin = "Ethiopia · Sidama",
            process = "Washed",
            variety = "Heirloom",
            notes = ""
        )
        val roasters = (listOf("Guido", "Dropshot", "Nomad", "Manhattan") + (1..12).map { "Roaster $it" })
            .map {
                com.example.data.local.entity.RoasterEntity(
                    name = it,
                    bgHex = "#2A2A2A",
                    textHex = "#FFFFFF",
                    chipHex = "#3A3A3A"
                )
            }
        var updatedRoaster: String? = null

        composeRule.setContent {
            CoffeeLogTheme {
                Box(modifier = Modifier.width(androidx.compose.ui.unit.Dp(360f))) {
                    com.example.ui.components.CoffeeCard(
                        coffeeWithRecipes = CoffeeWithRecipes(coffee, emptyList()),
                        roasterEntity = roasters.first(),
                        allRoasters = roasters,
                        onUpdateCoffeeField = { _, field, value ->
                            if (field == "roaster") updatedRoaster = value
                        },
                        onUpdateRecipeField = { _, _, _, _ -> },
                        onAddRecipe = {},
                        onDeleteRecipe = { _, _ -> },
                        onDeleteCoffee = {},
                        onCopyCoffee = { _, _ -> }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("roaster_select_c-roaster-search").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("roaster_search_bar_c-roaster-search").assertIsDisplayed()
        composeRule.onNodeWithTag("input_roaster_search_c-roaster-search").assertIsDisplayed()
        composeRule.onNodeWithTag("roaster_dropdown_list_c-roaster-search").assertIsDisplayed()

        val searchBounds = composeRule.onNodeWithTag("roaster_search_bar_c-roaster-search").getUnclippedBoundsInRoot()
        val listBounds = composeRule.onNodeWithTag("roaster_dropdown_list_c-roaster-search").getUnclippedBoundsInRoot()
        assertTrue(
            "Fixed search bar bottom (${searchBounds.bottom}) must sit above scrollable roasters list top (${listBounds.top})",
            searchBounds.bottom <= listBounds.top + androidx.compose.ui.unit.Dp(2f)
        )
        val listHeight = listBounds.bottom.value - listBounds.top.value
        assertTrue(
            "Roaster list height (${listHeight}dp) must be compact (<= 175dp)",
            listHeight <= 175f
        )

        composeRule.onNodeWithTag("input_roaster_search_c-roaster-search").performTextReplacement("Drop")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("roaster_option_c-roaster-search_Dropshot").assertIsDisplayed()
        composeRule.onAllNodesWithTag("roaster_option_c-roaster-search_Guido").assertCountEquals(0)

        composeRule.onNodeWithTag("roaster_option_c-roaster-search_Dropshot").performClick()
        composeRule.waitForIdle()

        assertEquals("Dropshot", updatedRoaster)
    }

    @Test
    fun testDeleteCoffeeCardConfirmBarShowsRecipeCountAndDeletesCoffeeWithAllRecipesLocally() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, CoffeeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = com.example.data.repository.CoffeeRepository(
            db.coffeeDao(),
            db.roasterDao(),
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Job().apply { cancel() })
        )

        val coffee = CoffeeEntity(
            id = "c-delete-card-ui",
            roaster = "Guido",
            name = "Ethiopia Worka",
            origin = "Ethiopia · Gedeb",
            process = "Washed",
            variety = "Heirloom",
            notes = "Bergamot"
        )
        val espressoRecipe = RecipeEntity(
            id = "r-del-esp",
            coffeeId = coffee.id,
            grinder = "Mignon Specialita",
            dose = "18.5",
            yieldMl = "40",
            time = "28s",
            grindSetting = "2.5"
        )
        val brewRecipe = RecipeEntity(
            id = "r-del-brew",
            coffeeId = coffee.id,
            grinder = "Comandante C40",
            dose = "15",
            targetWaterMl = "250",
            yieldMl = "225",
            time = "150s",
            recipeType = RECIPE_TYPE_BREW,
            brewMethod = "V60"
        )
        db.coffeeDao().insertCoffee(coffee)
        db.coffeeDao().insertRecipes(listOf(espressoRecipe, brewRecipe))

        var deletedCoffeeId: String? = null
        composeRule.setContent {
            CoffeeLogTheme {
                Box(modifier = Modifier.width(androidx.compose.ui.unit.Dp(360f))) {
                    com.example.ui.components.CoffeeCard(
                        coffeeWithRecipes = CoffeeWithRecipes(coffee, listOf(espressoRecipe, brewRecipe)),
                        roasterEntity = null,
                        allRoasters = emptyList(),
                        onUpdateCoffeeField = { _, _, _ -> },
                        onUpdateRecipeField = { _, _, _, _ -> },
                        onAddRecipe = {},
                        onDeleteRecipe = { _, _ -> },
                        onDeleteCoffee = { deletedCoffeeId = it },
                        onCopyCoffee = { _, _ -> }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("btn_delete_c-delete-card-ui").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("confirm_delete_coffee_bar_c-delete-card-ui").assertIsDisplayed()
        composeRule.onNodeWithText("Delete \"Ethiopia Worka\" and 2 recipes?").assertIsDisplayed()

        composeRule.onNodeWithTag("btn_confirm_delete_coffee_c-delete-card-ui").performClick()
        composeRule.waitForIdle()

        assertEquals("c-delete-card-ui", deletedCoffeeId)
        repo.deleteCoffee(deletedCoffeeId!!)

        assertNull(db.coffeeDao().getCoffeeById("c-delete-card-ui"))
        assertTrue(db.coffeeDao().getRecipesForCoffee("c-delete-card-ui").isEmpty())
        assertNull(db.coffeeDao().getRecipeById("r-del-esp"))
        assertNull(db.coffeeDao().getRecipeById("r-del-brew"))
        db.close()
    }

    @Test
    fun testDeleteCoffeeWithRecipesPersistsAcrossOfflineAndCloudSyncWithoutResurrection() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = CoffeeDatabase.getDatabase(context)
        context.getSharedPreferences("coffee_settings_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        val coffee = CoffeeEntity(
            id = "c-cloud-del-1",
            roaster = "Guido",
            name = "Kirinyaga AA",
            origin = "Kenya · Kirinyaga",
            process = "Washed",
            variety = "SL28",
            notes = "Blackcurrant"
        )
        val r1 = RecipeEntity(
            id = "r-cloud-del-1",
            coffeeId = coffee.id,
            grinder = "Mignon Specialita",
            dose = "18.2",
            yieldMl = "40",
            time = "28s",
            grindSetting = "2.2"
        )
        val r2 = RecipeEntity(
            id = "r-cloud-del-2",
            coffeeId = coffee.id,
            grinder = "Comandante C40",
            dose = "15",
            targetWaterMl = "250",
            yieldMl = "225",
            time = "140s",
            recipeType = RECIPE_TYPE_BREW,
            brewMethod = "V60"
        )

        db.coffeeDao().insertCoffee(coffee)
        db.coffeeDao().insertRecipes(listOf(r1, r2))

        val remoteCoffeesMap = linkedMapOf(coffee.id to coffee)
        val remoteRecipesMap = linkedMapOf(r1.id to r1, r2.id to r2)
        val remoteRoastersMap = linkedMapOf<String, com.example.data.local.entity.RoasterEntity>()
        val deletedRemoteCoffees = mutableListOf<String>()
        val deletedRemoteRecipes = mutableListOf<String>()

        val viewModel = CoffeeViewModel(context.applicationContext as android.app.Application)
        viewModel.toggleAutoSync(false)
        viewModel.syncDelegateOverride = object : CoffeeViewModel.FirestoreSyncDelegate {
            override suspend fun fetchAllUserData(userId: String) =
                Triple(remoteCoffeesMap.values.toList(), remoteRecipesMap.values.toList(), remoteRoastersMap.values.toList())

            override suspend fun fetchCustomRegions(userId: String) =
                emptyList<com.example.data.local.entity.CustomRegionEntity>()

            override suspend fun syncAllLocalToFirebase(
                userId: String,
                coffees: List<CoffeeEntity>,
                recipes: List<RecipeEntity>,
                roasters: List<com.example.data.local.entity.RoasterEntity>,
                authorName: String,
                customRegions: List<com.example.data.local.entity.CustomRegionEntity>
            ) {
                coffees.forEach { remoteCoffeesMap[it.id] = it }
                recipes.forEach { remoteRecipesMap[it.id] = it }
                roasters.forEach { remoteRoastersMap[it.name] = it }
            }

            override suspend fun deleteCoffee(userId: String, coffeeId: String) {
                deletedRemoteCoffees.add(coffeeId)
                remoteCoffeesMap.remove(coffeeId)
            }

            override suspend fun deleteRecipe(userId: String, recipeId: String) {
                deletedRemoteRecipes.add(recipeId)
                remoteRecipesMap.remove(recipeId)
            }
        }
        viewModel.setStorageLocation(StorageLocation.FIREBASE, userId = "test-del-uid", databaseId = "")

        // Delete coffee while auto-sync is off (remote still contains the coffee & both recipes)
        viewModel.deleteCoffee(coffee.id)
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            runBlocking { db.coffeeDao().getCoffeeById(coffee.id) == null }
        }
        assertTrue(db.coffeeDao().getRecipesForCoffee(coffee.id).isEmpty())

        // Now run full sync: stale remote coffee & recipes MUST be deleted remotely and MUST NOT reappear locally
        viewModel.triggerFullDatabaseSync()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            coffee.id in deletedRemoteCoffees &&
                r1.id in deletedRemoteRecipes &&
                r2.id in deletedRemoteRecipes
        }

        assertNull("Deleted coffee must not be resurrected by cloud sync", db.coffeeDao().getCoffeeById(coffee.id))
        assertTrue("Deleted child recipes must not be resurrected by cloud sync", db.coffeeDao().getRecipesForCoffee(coffee.id).isEmpty())
        assertFalse(remoteCoffeesMap.containsKey(coffee.id))
        assertFalse(remoteRecipesMap.containsKey(r1.id))
        assertFalse(remoteRecipesMap.containsKey(r2.id))
    }

    @Test
    fun testTimerPopupsDismissImmediatelyOnSwitchToHomeAndAutoDismissQuickly() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = CoffeeViewModel(app)
        runBlocking { viewModel.repository.awaitInitialSeed() }

        composeRule.setContent {
            CoffeeApp(viewModel = viewModel)
        }
        composeRule.waitForIdle()

        // Open Brew Timer modal from Home
        composeRule.onNodeWithContentDescription("Brew Stopwatch").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_brew_stopwatch").assertIsDisplayed()

        // Record & delete a shot inside Timer -> Undo popup appears inside Timer
        viewModel.setStopwatchBrewType(com.example.ui.StopwatchBrewType.ESPRESSO)
        viewModel.setStopwatchElapsedForTest(28_000L)
        viewModel.recordEspressoShot()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            viewModel.stopwatchState.value.espressoShots.isNotEmpty()
        }
        val recorded = viewModel.stopwatchState.value.espressoShots.first()
        viewModel.deleteEspressoShot(recorded.id, recorded.shotNumber)
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithTag("coffee_action_snackbar").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("btn_snackbar_undo").assertIsDisplayed()

        // Switch back to Home -> delete popup MUST NOT remain on Home screen
        composeRule.onNodeWithTag("btn_close_stopwatch").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithTag("dialog_brew_stopwatch").fetchSemanticsNodes().isEmpty() &&
                composeRule.onAllNodesWithTag("coffee_action_snackbar").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onAllNodesWithTag("coffee_action_snackbar").assertCountEquals(0)

        // Re-open Timer, trigger update confirmation popup, then switch to Home -> MUST NOT stay on Home
        composeRule.onNodeWithContentDescription("Brew Stopwatch").performClick()
        composeRule.waitForIdle()
        val firstCoffee = viewModel.allCoffees.value.first()
        val firstRecipe = firstCoffee.recipes.first()
        viewModel.applyStopwatchToRecipe(firstCoffee.coffee.id, firstRecipe.id)
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithTag("coffee_action_snackbar").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("btn_close_stopwatch").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithTag("dialog_brew_stopwatch").fetchSemanticsNodes().isEmpty() &&
                composeRule.onAllNodesWithTag("coffee_action_snackbar").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onAllNodesWithTag("coffee_action_snackbar").assertCountEquals(0)
    }

    @Test
    fun testRedesignedShotCardInSessionLogHistoryPickerAndEditDialog() {
        val shot = com.example.ui.EspressoShotRecord(
            id = 42L,
            shotNumber = 1,
            totalMs = 29_400L,
            firstDripMs = 5_200L,
            doseGrams = "18",
            yieldGrams = "38",
            grindSize = "2.5",
            targetYieldGrams = "36",
            ratio = "1 : 2.1",
            targetTimeSec = "28",
            waterTemp = "93°C",
            waterPpm = "110",
            grinder = "Lagom P64",
            coffeeKey = "c_worka",
            coffeeName = "Worka",
            coffeeOrigin = "Ethiopia",
            coffeeVariety = "Heirloom",
            coffeeProcess = "Washed",
            timestamp = 1_700_000_000_000L
        )
        val state = BrewStopwatchState(
            mode = com.example.ui.BrewStopwatchMode.ESPRESSO,
            brewType = com.example.ui.StopwatchBrewType.ESPRESSO,
            elapsedMs = 29_400L,
            doseGrams = "18",
            espressoYieldGrams = "36",
            espressoActualYieldGrams = "38",
            espressoTargetTimeSec = "28",
            espressoGrindSize = "2.5",
            waterTemp = "93",
            activeGrinder = "Lagom P64",
            espressoShots = listOf(shot),
            shotHistory = listOf(shot)
        )

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                BrewStopwatchDialog(
                    state = state,
                    allCoffees = emptyList(),
                    onToggleRunning = {},
                    onReset = {},
                    onSelectMode = {},
                    onSelectBrewType = {},
                    onSetPourCount = {},
                    onUpdateStageWaterMl = { _, _ -> },
                    onSelectActiveStage = {},
                    onAdvancePourStage = {},
                    onRemovePourSplit = {},
                    onMarkFirstDrip = {},
                    onRecordEspressoShot = {},
                    onUpdateDose = {},
                    onUpdateYieldGrams = {},
                    onUpdateTargetTimeSec = {},
                    onUpdateGrindSize = {},
                    onUpdateActualYieldGrams = {},
                    onApplyToRecipe = { _, _ -> },
                    onSaveAsNewRecipe = { _, _, _, _ -> },
                    onSaveAsNewCoffeeWithRecipe = { _, _, _, _, _, _, _, _, _ -> },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Espresso KPI Target label uses ml
        composeRule.onNodeWithText("Target (ml)").performScrollTo().assertIsDisplayed()

        // Session Shot Log card verification
        composeRule.onNodeWithTag("espresso_shot_row_1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("espresso_shot_grinder_1").performScrollTo().assertIsDisplayed()
        val logTitleBounds = composeRule.onNodeWithText("Shot #1", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val logNameBounds = composeRule.onNodeWithTag("espresso_shot_name_1").assertIsDisplayed().getUnclippedBoundsInRoot()
        val logOriginBounds = composeRule.onNodeWithTag("espresso_shot_origin_1").assertIsDisplayed().getUnclippedBoundsInRoot()
        val logMetaBounds = composeRule.onNodeWithTag("espresso_shot_meta_1").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(
            "Coffee name, origin, and meta must share top row with Shot #1",
            kotlin.math.abs(logTitleBounds.top.value - logNameBounds.top.value) < 8f &&
                kotlin.math.abs(logTitleBounds.top.value - logOriginBounds.top.value) < 8f &&
                kotlin.math.abs(logTitleBounds.top.value - logMetaBounds.top.value) < 8f
        )

        val logParamsBounds = composeRule.onNodeWithTag("espresso_shot_params_1").performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()
        val logGrinderBounds = composeRule.onNodeWithTag("espresso_shot_grinder_1").performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(
            "Grinder row (${logGrinderBounds.top}) must sit below extraction params (${logParamsBounds.bottom})",
            logGrinderBounds.top.value >= logParamsBounds.bottom.value - 1f
        )
        composeRule.onNodeWithText("38ml", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("29.4s", useUnmergedTree = true).assertIsDisplayed()

        // Row 2 includes TEMP in place of Ratio/Pre, and Row 3 holds Grinder -> RATIO -> PRE
        val tempBounds = composeRule.onNodeWithText("93°C", useUnmergedTree = true).assertIsDisplayed().getUnclippedBoundsInRoot()
        val grinderLabelBounds = composeRule.onNodeWithText("Lagom P64", useUnmergedTree = true).assertIsDisplayed().getUnclippedBoundsInRoot()
        val ratioBounds = composeRule.onNode(
            androidx.compose.ui.test.hasText("1:2.1") and
                androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.hasTestTag("espresso_shot_grinder_1")),
            useUnmergedTree = true
        ).assertIsDisplayed().getUnclippedBoundsInRoot()
        val preBounds = composeRule.onNodeWithText("5.2s", useUnmergedTree = true).assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(
            "TEMP must be in Row 2 (within params bounds top..bottom)",
            tempBounds.top.value >= logParamsBounds.top.value - 2f &&
                tempBounds.bottom.value <= logParamsBounds.bottom.value + 2f
        )
        assertTrue(
            "RATIO and PRE must follow Grinder on Row 3",
            grinderLabelBounds.right.value <= ratioBounds.left.value + 16f &&
                ratioBounds.right.value <= preBounds.left.value + 16f &&
                kotlin.math.abs(ratioBounds.top.value - grinderLabelBounds.top.value) < 10f &&
                kotlin.math.abs(preBounds.top.value - ratioBounds.top.value) < 6f
        )

        val logEditBounds = composeRule.onNodeWithTag("btn_edit_espresso_shot_0").performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()
        val logDeleteBounds = composeRule.onNodeWithTag("btn_delete_espresso_shot_0").performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()
        val logEditH = logEditBounds.bottom.value - logEditBounds.top.value
        val logDeleteH = logDeleteBounds.bottom.value - logDeleteBounds.top.value
        assertTrue(
            "Edit must be stacked vertically above Delete on the right (editBottom=${logEditBounds.bottom}, deleteTop=${logDeleteBounds.top})",
            logEditBounds.bottom.value <= logDeleteBounds.top.value + 2f &&
                kotlin.math.abs(logEditBounds.left.value - logDeleteBounds.left.value) < 2f &&
                logEditBounds.left.value >= logParamsBounds.right.value - 2f
        )
        assertTrue(
            "Edit ($logEditH dp) and Delete ($logDeleteH dp) must split vertical height 50% each",
            kotlin.math.abs(logEditH - logDeleteH) <= 3f
        )

        // Clicking Edit opens EditEspressoShotDialog with Yield (ml) and Temp (°C) fields
        composeRule.onNodeWithTag("btn_edit_espresso_shot_0").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_edit_espresso_shot").assertIsDisplayed()
        composeRule.onNodeWithText("Yield (ml)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("input_edit_shot_temp").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_edit_shot_cancel").performClick()
        composeRule.waitForIdle()

        // Open Add from Shot History and verify identical redesigned ShotHistoryPickerRow
        composeRule.onNodeWithTag("btn_toggle_stopwatch_save_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_add_from_history").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_shot_history_picker").assertIsDisplayed()

        val histNameBounds = composeRule.onNodeWithTag("shot_history_name_0").assertIsDisplayed().getUnclippedBoundsInRoot()
        val histOriginBounds = composeRule.onNodeWithTag("shot_history_origin_0").performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()
        val histMetaBounds = composeRule.onNodeWithTag("shot_history_meta_0").performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(
            "History card coffee name, origin, and meta must align on the top row",
            kotlin.math.abs(histNameBounds.top.value - histOriginBounds.top.value) < 6f &&
                kotlin.math.abs(histNameBounds.top.value - histMetaBounds.top.value) < 6f
        )

        val histParamsBounds = composeRule.onNodeWithTag("shot_history_params_0").assertIsDisplayed().getUnclippedBoundsInRoot()
        val histGrinderBounds = composeRule.onNodeWithTag("shot_history_grinder_0").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(
            "History card grinder (${histGrinderBounds.top}) must sit below params (${histParamsBounds.bottom})",
            histGrinderBounds.top.value >= histParamsBounds.bottom.value - 1f
        )

        val histEditBounds = composeRule.onNodeWithTag("btn_history_picker_edit_0").assertIsDisplayed().getUnclippedBoundsInRoot()
        val histDeleteBounds = composeRule.onNodeWithTag("btn_history_picker_delete_0").assertIsDisplayed().getUnclippedBoundsInRoot()
        val histEditH = histEditBounds.bottom.value - histEditBounds.top.value
        val histDeleteH = histDeleteBounds.bottom.value - histDeleteBounds.top.value
        assertTrue(
            "History card Edit must be stacked vertically above Delete on the right",
            histEditBounds.bottom.value <= histDeleteBounds.top.value + 2f &&
                kotlin.math.abs(histEditBounds.left.value - histDeleteBounds.left.value) < 2f &&
                histEditBounds.left.value >= histParamsBounds.right.value - 2f
        )
        assertTrue(
            "History card Edit ($histEditH dp) and Delete ($histDeleteH dp) must split vertical height 50% each",
            kotlin.math.abs(histEditH - histDeleteH) <= 3f
        )
    }
}
