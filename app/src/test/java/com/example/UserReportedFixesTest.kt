package com.example

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.core.app.ApplicationProvider
import com.example.data.lens.CoffeeLensGeminiScanner
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.OcrLineBox
import com.example.data.lens.OcrScanPage
import com.example.data.lens.ParsedLensResult
import com.example.data.local.CoffeeDatabase
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.model.PublicRecipe
import com.example.ui.CoffeeApp
import com.example.ui.CoffeeViewModel
import com.example.ui.SyncCheckState
import com.example.ui.SyncStatus
import com.example.ui.auth.StorageLocation
import com.example.ui.dialogs.CoffeeVarietyTreeDialog
import com.example.ui.dialogs.CommunityRecipesDialog
import com.example.ui.dialogs.InfoMenuDialog
import com.example.ui.dialogs.SettingsDialog
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import com.example.data.origin.CoffeeCountries
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        composeRule.onNodeWithTag("btn_menu_coffee_knowledge").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_menu_espresso_compass").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_menu_variety_tree").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_menu_variety_tree").performClick()
        assertTrue(varietyTreeOpened)
    }

    @Test
    fun testCoffeeVarietyTreeDialogRendersHeaderAndCloseButton() {
        var dismissed = false
        composeRule.setContent {
            CoffeeVarietyTreeDialog(
                onDismiss = { dismissed = true }
            )
        }
        composeRule.onNodeWithTag("dialog_coffee_variety_tree").assertIsDisplayed()
        composeRule.onNodeWithText("Coffee Variety Family Tree").assertIsDisplayed()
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

        val grinderBounds = composeRule.onNodeWithTag("recipe_grinder_r-grinder-test").getUnclippedBoundsInRoot()
        val publicToggleBounds = composeRule.onNodeWithTag("toggle_public_r-grinder-test").getUnclippedBoundsInRoot()
        assertTrue(
            "Grinder name width (${grinderBounds.right - grinderBounds.left}) must be generous enough for multi-word names",
            (grinderBounds.right - grinderBounds.left) >= androidx.compose.ui.unit.Dp(160f)
        )
        assertTrue(
            "Public/Original pills row (${publicToggleBounds.top}) must sit cleanly below grinder row (${grinderBounds.bottom})",
            publicToggleBounds.top >= grinderBounds.bottom - androidx.compose.ui.unit.Dp(1f)
        )
    }
}
