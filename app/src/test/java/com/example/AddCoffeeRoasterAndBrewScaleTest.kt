package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CoffeeDatabase
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RECIPE_TYPE_BREW
import com.example.data.local.entity.RECIPE_TYPE_ESPRESSO
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.entity.sortedUnlabeledFirst
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.analysis.BrewAnalysisCalculator
import com.example.ui.analysis.BrewAnalysisChartExporter
import com.example.ui.analysis.BrewAnalysisFilter
import com.example.ui.analysis.ScatterAxisMode
import com.example.ui.analysis.resolveScatterAxisBounds
import com.example.ui.dialogs.AddCoffeeDialog
import com.example.ui.dialogs.BrewAnalysisDialog
import com.example.ui.theme.CoffeeLogTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp")
class AddCoffeeRoasterAndBrewScaleTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun testRoasterDaoAndSortHelperPlaceUnlabeledFirstThenAlphabeticalAZ() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, CoffeeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.roasterDao()
            // Intentionally insert with orderIndex that contradicts alphabetical order
            dao.insertRoasters(
                listOf(
                    RoasterEntity("Zebra", "#111", "#EEE", "#222", orderIndex = 1),
                    RoasterEntity("alpha", "#111", "#EEE", "#222", orderIndex = 2),
                    RoasterEntity("Mabo", "#111", "#EEE", "#222", orderIndex = 3),
                    RoasterEntity("Unlabeled", "#111", "#EEE", "#222", orderIndex = 99),
                    RoasterEntity("Dropshot", "#111", "#EEE", "#222", orderIndex = 0)
                )
            )
            val fromDb = dao.getRoastersList().map { it.name }
            assertEquals(listOf("Unlabeled", "alpha", "Dropshot", "Mabo", "Zebra"), fromDb)

            val sortedInMem = listOf(
                RoasterEntity("Zebra", "#1", "#2", "#3", orderIndex = 0),
                RoasterEntity("Dropshot", "#1", "#2", "#3", orderIndex = 1),
                RoasterEntity("Unlabeled", "#1", "#2", "#3", orderIndex = 5),
                RoasterEntity("arusha", "#1", "#2", "#3", orderIndex = 2)
            ).sortedUnlabeledFirst().map { it.name }
            assertEquals(listOf("Unlabeled", "arusha", "Dropshot", "Zebra"), sortedInMem)
        } finally {
            db.close()
        }
    }

    @Test
    fun testAddCoffeeDialogFitsCompactlyWithoutScrollingAndSavesAllFields() {
        val unsortedRoasters = listOf(
            RoasterEntity("Zebra", "#1F1F1F", "#FFFFFF", "#333333", orderIndex = 0),
            RoasterEntity("Guido", "#1F1F1F", "#FFFFFF", "#333333", orderIndex = 1),
            RoasterEntity("Unlabeled", "#2A2A2A", "#E0E0E0", "#3A3A3A", orderIndex = 99),
            RoasterEntity("Dropshot", "#1F1F1F", "#FFFFFF", "#333333", orderIndex = 2)
        )
        var savedRoaster = ""
        var savedName = ""
        var savedFarm = ""
        var savedRoastLevel = ""
        var savedNotes = ""

        composeRule.setContent {
            CoffeeLogTheme {
                Box(modifier = Modifier.width(390.dp).height(760.dp)) {
                    AddCoffeeDialog(
                        roasters = unsortedRoasters,
                        defaultRoaster = "All",
                        onDismiss = {},
                        onConfirm = { _, _, _, _, _, _, _, _, _ -> },
                        onAddNewRoaster = {},
                        onOpenLens = {},
                        onConfirmWithDetails = { r, n, _, _, f, _, _, _, no, rl ->
                            savedRoaster = r
                            savedName = n
                            savedFarm = f
                            savedRoastLevel = rl
                            savedNotes = no
                        }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // All primary inputs and Add Coffee button must be visible immediately with zero scrolling
        composeRule.onNodeWithTag("dialog_add_coffee").assertIsDisplayed()
        composeRule.onNodeWithTag("add_coffee_roaster_select").assertIsDisplayed()
        composeRule.onNodeWithTag("input_coffee_name").assertIsDisplayed()
        composeRule.onNodeWithTag("input_origin_country").assertIsDisplayed()
        composeRule.onNodeWithTag("input_origin_zone").assertIsDisplayed()
        composeRule.onNodeWithTag("input_origin_altitude").assertIsDisplayed()
        composeRule.onNodeWithTag("input_coffee_farm").assertIsDisplayed()
        composeRule.onNodeWithTag("input_roast_level").assertIsDisplayed()
        composeRule.onNodeWithTag("input_coffee_process").assertIsDisplayed()
        composeRule.onNodeWithTag("input_coffee_variety").assertIsDisplayed()
        composeRule.onNodeWithTag("input_coffee_notes").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_save_new_coffee").assertIsDisplayed()

        val dialogBounds = composeRule.onNodeWithTag("dialog_add_coffee").getUnclippedBoundsInRoot()
        val formBounds = composeRule.onNodeWithTag("add_coffee_form_column").getUnclippedBoundsInRoot()
        val saveBtnBounds = composeRule.onNodeWithTag("btn_save_new_coffee").getUnclippedBoundsInRoot()
        val dialogHeight = dialogBounds.bottom.value - dialogBounds.top.value
        val contentHeight = saveBtnBounds.bottom.value - dialogBounds.top.value
        val formHeight = formBounds.bottom.value - formBounds.top.value
        assertTrue(
            "Add Coffee dialog must be vertically centered instead of pushed to the bottom (top=${dialogBounds.top}, bottom=${dialogBounds.bottom})",
            dialogBounds.top.value >= 20f && kotlin.math.abs(dialogBounds.top.value - (640f - dialogBounds.bottom.value)) <= 80f
        )
        assertTrue(
            "Add Coffee dialog must fit without scrolling (dialog=$dialogHeight, content=$contentHeight, form=$formHeight)",
            dialogHeight <= 600f && contentHeight <= 590f && formHeight <= 460f
        )

        // Open roaster dropdown -> verify fixed search bar sits above scrollable A-Z list with Unlabeled first
        composeRule.onNodeWithTag("add_coffee_roaster_select").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("add_coffee_roaster_search_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("add_coffee_roaster_dropdown_list").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_add_coffee_new_roaster").assertIsDisplayed()
        val searchBounds = composeRule.onNodeWithTag("add_coffee_roaster_search_bar").getUnclippedBoundsInRoot()
        val listBounds = composeRule.onNodeWithTag("add_coffee_roaster_dropdown_list").getUnclippedBoundsInRoot()
        assertTrue(
            "Fixed search bar bottom (${searchBounds.bottom}) must sit above dropdown list top (${listBounds.top})",
            searchBounds.bottom <= listBounds.top + 2.dp
        )

        val unlabeledTop = composeRule.onNodeWithTag("add_coffee_roaster_option_Unlabeled").getUnclippedBoundsInRoot().top
        val dropshotTop = composeRule.onNodeWithTag("add_coffee_roaster_option_Dropshot").getUnclippedBoundsInRoot().top
        val guidoTop = composeRule.onNodeWithTag("add_coffee_roaster_option_Guido").getUnclippedBoundsInRoot().top
        val zebraTop = composeRule.onNodeWithTag("add_coffee_roaster_option_Zebra").getUnclippedBoundsInRoot().top
        assertTrue("Unlabeled must come first", unlabeledTop < dropshotTop)
        assertTrue("Dropshot before Guido (A-Z)", dropshotTop < guidoTop)
        assertTrue("Guido before Zebra (A-Z)", guidoTop < zebraTop)

        // Filter search inside dropdown and select Dropshot
        composeRule.onNodeWithTag("input_add_coffee_roaster_search").performTextReplacement("Drop")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_coffee_roaster_option_Dropshot").assertIsDisplayed()
        composeRule.onAllNodesWithTag("add_coffee_roaster_option_Zebra").assertCountEquals(0)
        composeRule.onNodeWithTag("add_coffee_roaster_option_Dropshot").performClick()
        composeRule.waitForIdle()

        // Fill form directly without any scrolling and submit
        composeRule.onNodeWithTag("input_coffee_name").performTextReplacement("Kenya Kagumo")
        composeRule.onNodeWithTag("input_coffee_farm").performTextReplacement("Kagumo AA")
        composeRule.onNodeWithTag("input_roast_level").performTextReplacement("Light")
        composeRule.onNodeWithTag("input_coffee_notes").performTextReplacement("Red currant, jasmine")
        composeRule.onNodeWithTag("btn_save_new_coffee").performClick()
        composeRule.waitForIdle()

        assertEquals("Dropshot", savedRoaster)
        assertEquals("Kenya Kagumo", savedName)
        assertEquals("Kagumo AA", savedFarm)
        assertEquals("Light", savedRoastLevel)
        assertEquals("Red currant, jasmine", savedNotes)
    }

    @Test
    fun testAddCoffeeCountryDropdownHasFixedSearchBarAndAZOrder() {
        var savedCountry = ""
        composeRule.setContent {
            CoffeeLogTheme {
                Box(modifier = Modifier.width(390.dp).height(760.dp)) {
                    AddCoffeeDialog(
                        roasters = emptyList(),
                        defaultRoaster = "All",
                        onDismiss = {},
                        onConfirm = { _, _, _, _, _, _, _, _, _ -> },
                        onAddNewRoaster = {},
                        onOpenLens = {},
                        onConfirmWithDetails = { _, _, country, _, _, _, _, _, _, _ ->
                            savedCountry = country
                        }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("input_origin_country").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("country_search_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("country_dropdown_list").assertIsDisplayed()
        composeRule.onNodeWithTag("country_option_custom").assertIsDisplayed()

        val searchBounds = composeRule.onNodeWithTag("country_search_bar").getUnclippedBoundsInRoot()
        val listBounds = composeRule.onNodeWithTag("country_dropdown_list").getUnclippedBoundsInRoot()
        assertTrue(
            "Fixed country search bar bottom (${searchBounds.bottom}) must sit above dropdown list top (${listBounds.top})",
            searchBounds.bottom <= listBounds.top + 2.dp
        )

        // Verify strict A-Z order among the initial visible countries
        val boliviaTop = composeRule.onNodeWithTag("country_option_bolivia").getUnclippedBoundsInRoot().top
        val brazilTop = composeRule.onNodeWithTag("country_option_brazil").getUnclippedBoundsInRoot().top
        val burundiTop = composeRule.onNodeWithTag("country_option_burundi").getUnclippedBoundsInRoot().top
        val chinaTop = composeRule.onNodeWithTag("country_option_china").getUnclippedBoundsInRoot().top
        val colombiaTop = composeRule.onNodeWithTag("country_option_colombia").getUnclippedBoundsInRoot().top
        assertTrue("Bolivia before Brazil (A-Z)", boliviaTop < brazilTop)
        assertTrue("Brazil before Burundi (A-Z)", brazilTop < burundiTop)
        assertTrue("Burundi before China (A-Z)", burundiTop < chinaTop)
        assertTrue("China before Colombia (A-Z)", chinaTop < colombiaTop)

        // Search filters while search bar remains pinned at top
        composeRule.onNodeWithTag("input_origin_country_search").performTextReplacement("eth")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("country_search_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("country_option_ethiopia").assertIsDisplayed()
        composeRule.onAllNodesWithTag("country_option_brazil").assertCountEquals(0)

        // Clear search button restores A-Z countries
        composeRule.onNodeWithTag("btn_clear_country_search").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("country_option_brazil").assertIsDisplayed()

        // Filter and select Ethiopia, enter coffee name, and confirm
        composeRule.onNodeWithTag("input_origin_country_search").performTextReplacement("Ethiopia")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("country_option_ethiopia").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("input_coffee_name").performTextReplacement("Guji Natural")
        composeRule.onNodeWithTag("btn_save_new_coffee").performClick()
        composeRule.waitForIdle()

        assertEquals("Ethiopia", savedCountry)
    }

    @Test
    fun testBrewAnalysisAxisBoundsUseEspresso45s60mlAndBrew180s300ml() {
        val c = CoffeeEntity(
            id = "c_scale",
            roaster = "Guido",
            name = "Ethiopia Scale",
            origin = "Ethiopia",
            process = "Washed",
            variety = "Heirloom",
            notes = ""
        )
        val esp = RecipeEntity(
            id = "r_esp",
            coffeeId = "c_scale",
            grinder = "DF64",
            dose = "18",
            yieldMl = "36",
            time = "28s",
            grindSetting = "10",
            recipeType = RECIPE_TYPE_ESPRESSO,
            waterPpm = "110"
        )
        val brew = RecipeEntity(
            id = "r_brew",
            coffeeId = "c_scale",
            grinder = "Comandante",
            dose = "15",
            yieldMl = "250",
            time = "150s",
            grindSetting = "24",
            recipeType = RECIPE_TYPE_BREW,
            brewMethod = "V60",
            waterPpm = "85"
        )
        val coffees = listOf(CoffeeWithRecipes(c, listOf(esp, brew)))

        val (espPoints, espTotal) = BrewAnalysisCalculator.extractPoints(coffees, BrewAnalysisFilter.ESPRESSO)
        val (brewPoints, brewTotal) = BrewAnalysisCalculator.extractPoints(coffees, BrewAnalysisFilter.BREW)

        // Espresso: max brew time = 45s, max yield = 60ml
        val espTimeYield = resolveScatterAxisBounds(espPoints, ScatterAxisMode.TIME_VS_YIELD, BrewAnalysisFilter.ESPRESSO)
        assertEquals(0.0, espTimeYield.xMin, 0.01)
        assertEquals(45.0, espTimeYield.xMax, 0.01)
        assertEquals(0.0, espTimeYield.yMin, 0.01)
        assertEquals(60.0, espTimeYield.yMax, 0.01)

        val espTdsYield = resolveScatterAxisBounds(espPoints, ScatterAxisMode.TDS_VS_YIELD, BrewAnalysisFilter.ESPRESSO)
        assertEquals(0.0, espTdsYield.yMin, 0.01)
        assertEquals(60.0, espTdsYield.yMax, 0.01)

        val espTimeTds = resolveScatterAxisBounds(espPoints, ScatterAxisMode.TIME_VS_TDS, BrewAnalysisFilter.ESPRESSO)
        assertEquals(0.0, espTimeTds.xMin, 0.01)
        assertEquals(45.0, espTimeTds.xMax, 0.01)

        // Brew: max brew time = 3 min (180s), max yield = 300ml
        val brewTimeYield = resolveScatterAxisBounds(brewPoints, ScatterAxisMode.TIME_VS_YIELD, BrewAnalysisFilter.BREW)
        assertEquals(0.0, brewTimeYield.xMin, 0.01)
        assertEquals(180.0, brewTimeYield.xMax, 0.01)
        assertEquals(0.0, brewTimeYield.yMin, 0.01)
        assertEquals(300.0, brewTimeYield.yMax, 0.01)

        val brewTdsYield = resolveScatterAxisBounds(brewPoints, ScatterAxisMode.TDS_VS_YIELD, BrewAnalysisFilter.BREW)
        assertEquals(0.0, brewTdsYield.yMin, 0.01)
        assertEquals(300.0, brewTdsYield.yMax, 0.01)

        val brewTimeTds = resolveScatterAxisBounds(brewPoints, ScatterAxisMode.TIME_VS_TDS, BrewAnalysisFilter.BREW)
        assertEquals(0.0, brewTimeTds.xMin, 0.01)
        assertEquals(180.0, brewTimeTds.xMax, 0.01)

        // Export PNG succeeds for both Espresso and Brew fixed scales
        val espBmp = BrewAnalysisChartExporter.renderChartBitmap(
            points = espPoints,
            axisMode = ScatterAxisMode.TIME_VS_YIELD,
            filter = BrewAnalysisFilter.ESPRESSO,
            summary = BrewAnalysisCalculator.buildSummary(espPoints, espTotal),
            selectedPointId = espPoints.first().recipeId
        )
        val brewBmp = BrewAnalysisChartExporter.renderChartBitmap(
            points = brewPoints,
            axisMode = ScatterAxisMode.TIME_VS_YIELD,
            filter = BrewAnalysisFilter.BREW,
            summary = BrewAnalysisCalculator.buildSummary(brewPoints, brewTotal),
            selectedPointId = brewPoints.first().recipeId
        )
        assertEquals(1200, espBmp.width)
        assertEquals(1200, brewBmp.width)

        // UI renders Espresso and Brew filter views cleanly
        composeRule.setContent {
            CoffeeLogTheme {
                BrewAnalysisDialog(allCoffees = coffees, onDismiss = {})
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chip_analysis_filter_espresso").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("canvas_brew_analysis_scatter").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("chip_analysis_filter_brew").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("canvas_brew_analysis_scatter").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Ethiopia Scale", substring = true).assertExists()
    }
}
