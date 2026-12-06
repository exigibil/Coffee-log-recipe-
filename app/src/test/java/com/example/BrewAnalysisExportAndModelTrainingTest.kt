package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import com.example.data.lens.CoffeeLabelCustomModel
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.CustomLabelTarget
import com.example.data.lens.OcrLineBox
import com.example.data.lens.OcrScanPage
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RECIPE_TYPE_BREW
import com.example.data.local.entity.RECIPE_TYPE_ESPRESSO
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.BrewStopwatchState
import com.example.ui.EspressoShotRecord
import com.example.ui.StopwatchBrewType
import com.example.ui.analysis.BrewAnalysisCalculator
import com.example.ui.analysis.BrewAnalysisChartExporter
import com.example.ui.analysis.BrewAnalysisFilter
import com.example.ui.analysis.ScatterAxisMode
import com.example.ui.analysis.ScatterPointColorBucket
import com.example.ui.analysis.buildDotFullDescription
import com.example.ui.analysis.buildDotShortLabel
import com.example.ui.analysis.classifyPointColorBucket
import com.example.ui.analysis.computeGroupedKeySectionHeight
import com.example.ui.analysis.waterPpmColorBucket
import com.example.ui.dialogs.BrewAnalysisDialog
import com.example.ui.dialogs.BrewStopwatchDialog
import com.example.ui.dialogs.CoffeeLensDialog
import com.example.ui.dialogs.buildEspressoShotSessionExportText
import com.example.ui.theme.CoffeeLogTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BrewAnalysisExportAndModelTrainingTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleCoffeesForAnalysis(): List<CoffeeWithRecipes> {
        val c1 = CoffeeEntity(id = "c1", roaster = "Guido", name = "Ethiopia Guji", origin = "Ethiopia · Guji", process = "Washed", variety = "Heirloom", notes = "")
        val c2 = CoffeeEntity(id = "c2", roaster = "Dropshoot", name = "Colombia Huila", origin = "Colombia · Huila", process = "Natural", variety = "Caturra", notes = "")
        val r1 = RecipeEntity(
            id = "r1",
            coffeeId = "c1",
            grinder = "DF64",
            dose = "18",
            yieldMl = "36",
            time = "28s",
            grindSetting = "10",
            waterTemp = "93°C",
            recipeType = RECIPE_TYPE_ESPRESSO,
            waterPpm = "120"
        )
        val r2 = RecipeEntity(
            id = "r2",
            coffeeId = "c1",
            grinder = "Comandante",
            dose = "14.5",
            yieldMl = "255",
            time = "02:25",
            grindSetting = "24",
            waterTemp = "94°C",
            recipeType = RECIPE_TYPE_BREW,
            brewMethod = "Snap",
            waterPpm = "65"
        )
        val r3 = RecipeEntity(
            id = "r3",
            coffeeId = "c2",
            grinder = "Niche Zero",
            dose = "19",
            yieldMl = "42",
            time = "32",
            grindSetting = "12",
            recipeType = RECIPE_TYPE_ESPRESSO,
            waterPpm = "215"
        )
        return listOf(
            CoffeeWithRecipes(coffee = c1, recipes = listOf(r1, r2)),
            CoffeeWithRecipes(coffee = c2, recipes = listOf(r3))
        )
    }

    // =========================================================================
    // FEATURE 1: BREW ANALYSIS SCREEN (TIME x TDS x YIELD SCATTER PLOT)
    // =========================================================================

    @Test
    fun testBrewAnalysisCalculatorParsesTimeTdsAndYieldAcrossFormats() {
        assertEquals(28.0, BrewAnalysisCalculator.parseBrewTimeSeconds("28s")!!, 0.01)
        assertEquals(145.0, BrewAnalysisCalculator.parseBrewTimeSeconds("02:25")!!, 0.01)
        assertEquals(90.0, BrewAnalysisCalculator.parseBrewTimeSeconds("1m 30s")!!, 0.01)
        assertEquals(120.0, BrewAnalysisCalculator.parseWaterTdsPpm("120 ppm")!!, 0.01)

        val coffees = sampleCoffeesForAnalysis()
        val (allPoints, allTotal) = BrewAnalysisCalculator.extractPoints(coffees, BrewAnalysisFilter.ALL)
        assertEquals(3, allTotal)
        assertEquals(3, allPoints.size)

        val (espPoints, espTotal) = BrewAnalysisCalculator.extractPoints(coffees, BrewAnalysisFilter.ESPRESSO)
        assertEquals(2, espTotal)
        assertEquals(2, espPoints.size)

        val (brewPoints, brewTotal) = BrewAnalysisCalculator.extractPoints(coffees, BrewAnalysisFilter.BREW)
        assertEquals(1, brewTotal)
        assertEquals(1, brewPoints.size)
        assertEquals(145.0, brewPoints[0].brewTimeSec, 0.01)
        assertEquals(255.0, brewPoints[0].yieldMl, 0.01)
        assertEquals(65.0, brewPoints[0].waterPpm!!, 0.01)

        val summary = BrewAnalysisCalculator.buildSummary(allPoints, allTotal)
        assertEquals(3, summary.tdsRecordedCount)
        assertNotNull(summary.timeYieldCorrelation)
        assertTrue(summary.avgWaterPpm!! > 100.0)
    }

    @Test
    fun testBrewAnalysisDialogRendersScatterPlotFiltersAxesAndPointInspection() {
        val coffees = sampleCoffeesForAnalysis()
        composeRule.setContent {
            CoffeeLogTheme {
                BrewAnalysisDialog(allCoffees = coffees, onDismiss = {})
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dialog_brew_analysis").assertIsDisplayed()
        composeRule.onNodeWithTag("canvas_brew_analysis_scatter").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("card_analysis_selected_point").performScrollTo().assertIsDisplayed()

        // Switch axis mode to TDS x Yield and filter to Brew
        composeRule.onNodeWithTag("tab_axis_tds_yield").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("canvas_brew_analysis_scatter").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("chip_analysis_filter_brew").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("card_analysis_selected_point")
            .performScrollTo()
            .assertTextContains("Ethiopia Guji", substring = true)
    }

    @Test
    fun testBrewAnalysisWaterPpm100IsGreenBucketAndChartExportsValidPng() {
        assertEquals(ScatterPointColorBucket.SOFT_BLUE, waterPpmColorBucket(35.0))
        assertEquals(ScatterPointColorBucket.IDEAL_GREEN, waterPpmColorBucket(100.0))
        assertEquals(ScatterPointColorBucket.IDEAL_GREEN, waterPpmColorBucket(150.0))
        assertEquals(ScatterPointColorBucket.MODERATE_YELLOW, waterPpmColorBucket(175.0))
        assertEquals(ScatterPointColorBucket.HARD_RED, waterPpmColorBucket(230.0))
        assertEquals(ScatterPointColorBucket.MISSING_MUTED, waterPpmColorBucket(null))

        val coffee = CoffeeEntity(
            id = "c_100",
            roaster = "Guido",
            name = "Kenya 100ppm",
            origin = "Kenya",
            process = "Washed",
            variety = "SL28",
            notes = ""
        )
        val recipe100 = RecipeEntity(
            id = "r_100",
            coffeeId = "c_100",
            grinder = "DF64",
            dose = "18",
            yieldMl = "36",
            time = "28s",
            grindSetting = "10",
            recipeType = RECIPE_TYPE_ESPRESSO,
            waterPpm = "100"
        )
        val recipeSlowFilter = RecipeEntity(
            id = "r_slow",
            coffeeId = "c_100",
            grinder = "Comandante",
            dose = "15",
            yieldMl = "250",
            time = "210s",
            recipeType = RECIPE_TYPE_BREW,
            brewMethod = "V60",
            waterPpm = "65"
        )
        val coffees = listOf(CoffeeWithRecipes(coffee, listOf(recipe100, recipeSlowFilter)))
        val (points, total) = BrewAnalysisCalculator.extractPoints(coffees, BrewAnalysisFilter.ALL)
        assertEquals(2, points.size)
        assertEquals(
            ScatterPointColorBucket.IDEAL_GREEN,
            classifyPointColorBucket(points[0], ScatterAxisMode.TIME_VS_YIELD)
        )
        assertEquals(
            ScatterPointColorBucket.HARD_RED,
            classifyPointColorBucket(points[1], ScatterAxisMode.TDS_VS_YIELD)
        )
        assertEquals(
            ScatterPointColorBucket.HARD_RED,
            classifyPointColorBucket(points[1], ScatterAxisMode.TIME_VS_TDS)
        )

        val summary = BrewAnalysisCalculator.buildSummary(points, total)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pngFile = BrewAnalysisChartExporter.exportChartPngToCache(
            context = context,
            points = points,
            axisMode = ScatterAxisMode.TIME_VS_YIELD,
            filter = BrewAnalysisFilter.ALL,
            summary = summary,
            selectedPointId = points[0].recipeId,
            isDarkTheme = true
        )
        assertTrue(pngFile.exists())
        val bytes = pngFile.readBytes()
        assertTrue("Expected non-empty PNG file", bytes.size > 1000)
        assertEquals(0x89.toByte(), bytes[0])
        assertEquals(0x50.toByte(), bytes[1])
        assertEquals(0x4E.toByte(), bytes[2])
        assertEquals(0x47.toByte(), bytes[3])
        val uri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pngFile
        )
        assertNotNull(uri)
        pngFile.delete()

        // Verify Export Chart button & modal + Selected legend item appear in UI
        composeRule.setContent {
            CoffeeLogTheme {
                BrewAnalysisDialog(allCoffees = coffees, onDismiss = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("legend_brew_analysis").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Selected", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_export_brew_chart").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dialog_export_brew_chart").assertIsDisplayed()
        composeRule.onNodeWithTag("img_export_brew_chart_preview").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_save_brew_chart_png").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_share_brew_chart_png").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_close_export_brew_chart").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("dialog_export_brew_chart").assertCountEquals(0)
    }

    @Test
    fun testExportSingleCoffeeMultipleRecipesSelectsAllDotsWithDifferentiatedLabels() {
        val coffee = CoffeeEntity(
            id = "c_multi",
            roaster = "Guido",
            name = "Ethiopia Worka",
            origin = "Ethiopia",
            process = "Natural",
            variety = "74110",
            notes = ""
        )
        val rEsp = RecipeEntity(
            id = "r_m1",
            coffeeId = "c_multi",
            grinder = "DF64",
            dose = "18",
            yieldMl = "38",
            time = "27s",
            grindSetting = "10.5",
            recipeType = RECIPE_TYPE_ESPRESSO,
            waterPpm = "100"
        )
        val rV60 = RecipeEntity(
            id = "r_m2",
            coffeeId = "c_multi",
            grinder = "Comandante",
            dose = "15",
            yieldMl = "250",
            time = "165s",
            grindSetting = "24",
            recipeType = RECIPE_TYPE_BREW,
            brewMethod = "V60",
            waterPpm = "65"
        )
        val rSnap = RecipeEntity(
            id = "r_m3",
            coffeeId = "c_multi",
            grinder = "Comandante",
            dose = "16",
            yieldMl = "260",
            time = "140s",
            grindSetting = "22",
            recipeType = RECIPE_TYPE_BREW,
            brewMethod = "Snap",
            waterPpm = "85"
        )
        val coffees = listOf(CoffeeWithRecipes(coffee, listOf(rEsp, rV60, rSnap)))
        val (points, total) = BrewAnalysisCalculator.extractPoints(coffees, BrewAnalysisFilter.ALL)
        assertEquals(3, points.size)

        // Differentiated dot labels distinguish every recipe of the same coffee
        val short1 = buildDotShortLabel(1, points[0], sameCoffeeCount = 3, multipleCoffees = false)
        val short2 = buildDotShortLabel(2, points[1], sameCoffeeCount = 3, multipleCoffees = false)
        val short3 = buildDotShortLabel(3, points[2], sameCoffeeCount = 3, multipleCoffees = false)
        assertTrue(short1.startsWith("#1 Espresso"))
        assertTrue(short2.startsWith("#2 V60"))
        assertTrue(short3.startsWith("#3 Snap"))
        assertTrue(setOf(short1, short2, short3).size == 3)

        val full2 = buildDotFullDescription(2, points[1])
        assertTrue(full2.contains("#2 Guido — Ethiopia Worka"))
        assertTrue(full2.contains("V60"))
        assertTrue(full2.contains("Grind 24"))
        assertTrue(full2.contains("65ppm"))

        // Exported bitmap height expands below 860px to render the Dots/Recipes Key
        val summary = BrewAnalysisCalculator.buildSummary(points, total)
        val bmp = BrewAnalysisChartExporter.renderChartBitmap(
            points = points,
            axisMode = ScatterAxisMode.TIME_VS_YIELD,
            filter = BrewAnalysisFilter.ALL,
            summary = summary,
            selectedPointId = points[0].recipeId,
            isDarkTheme = true
        )
        assertEquals(1200, bmp.width)
        assertTrue("Expected dynamic height with Dot Key > 860, got ${bmp.height}", bmp.height > 860)

        composeRule.setContent {
            CoffeeLogTheme {
                BrewAnalysisDialog(allCoffees = coffees, onDismiss = {})
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("btn_export_brew_chart").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dialog_export_brew_chart").assertIsDisplayed()
        composeRule.onNodeWithTag("text_export_selection_count").performScrollTo().assertTextContains("3/3", substring = true)
        composeRule.onNodeWithTag("checkbox_export_coffee_c_multi").performScrollTo().assertIsOn()
        composeRule.onNodeWithTag("checkbox_export_recipe_r_m1").performScrollTo().assertIsOn()
        composeRule.onNodeWithTag("checkbox_export_recipe_r_m2").performScrollTo().assertIsOn()
        composeRule.onNodeWithTag("checkbox_export_recipe_r_m3").performScrollTo().assertIsOn()

        // Clear all -> disables export, then click coffee checkbox -> selects all 3 recipes of that coffee
        composeRule.onNodeWithTag("btn_export_clear_all_recipes").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("text_export_selection_count").performScrollTo().assertTextContains("0/3", substring = true)
        composeRule.onNodeWithTag("btn_save_brew_chart_png").assertIsNotEnabled()
        composeRule.onNodeWithTag("btn_share_brew_chart_png").assertIsNotEnabled()
        composeRule.onNodeWithTag("empty_export_chart_selection").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("checkbox_export_coffee_c_multi").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("text_export_selection_count").performScrollTo().assertTextContains("3/3", substring = true)
        composeRule.onNodeWithTag("checkbox_export_recipe_r_m1").performScrollTo().assertIsOn()
        composeRule.onNodeWithTag("checkbox_export_recipe_r_m2").performScrollTo().assertIsOn()
        composeRule.onNodeWithTag("checkbox_export_recipe_r_m3").performScrollTo().assertIsOn()
        composeRule.onNodeWithTag("btn_save_brew_chart_png").assertIsEnabled()
        composeRule.onNodeWithTag("btn_share_brew_chart_png").assertIsEnabled()

        // Toggle off just one recipe -> coffee checkbox becomes unchecked while 2/3 stay plotted
        composeRule.onNodeWithTag("checkbox_export_recipe_r_m2").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("text_export_selection_count").performScrollTo().assertTextContains("2/3", substring = true)
        composeRule.onNodeWithTag("checkbox_export_coffee_c_multi").performScrollTo().assertIsOff()
        composeRule.onNodeWithTag("checkbox_export_recipe_r_m2").performScrollTo().assertIsOff()
    }

    @Test
    fun testExportFiveCoffeesOneRecipeEachMapsEveryCoffeeToItsDot() {
        val fiveCoffees = (1..5).map { idx ->
            val coffee = CoffeeEntity(
                id = "c_$idx",
                roaster = "Roaster $idx",
                name = "Origin Bean $idx",
                origin = "Region $idx",
                process = "Washed",
                variety = "Bourbon",
                notes = ""
            )
            val recipe = RecipeEntity(
                id = "r_$idx",
                coffeeId = "c_$idx",
                grinder = "DF64",
                dose = "18",
                yieldMl = "${34 + idx * 2}",
                time = "${25 + idx}s",
                grindSetting = "${10 + idx * 0.2}",
                recipeType = RECIPE_TYPE_ESPRESSO,
                waterPpm = "${80 + idx * 15}"
            )
            CoffeeWithRecipes(coffee, listOf(recipe))
        }

        val (points, _) = BrewAnalysisCalculator.extractPoints(fiveCoffees, BrewAnalysisFilter.ALL)
        assertEquals(5, points.size)
        points.forEachIndexed { idx, pt ->
            val shortLabel = buildDotShortLabel(idx + 1, pt, sameCoffeeCount = 1, multipleCoffees = true)
            assertTrue(shortLabel.startsWith("#${idx + 1} Origin Bean ${idx + 1}"))
        }

        composeRule.setContent {
            CoffeeLogTheme {
                BrewAnalysisDialog(allCoffees = fiveCoffees, onDismiss = {})
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("btn_export_brew_chart").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("text_export_selection_count").performScrollTo().assertTextContains("5/5", substring = true)
        (1..5).forEach { idx ->
            composeRule.onNodeWithTag("checkbox_export_coffee_c_$idx").performScrollTo().assertIsOn()
        }

        // Deselect 2 coffees -> 3/5 remain selected
        composeRule.onNodeWithTag("checkbox_export_coffee_c_2").performScrollTo().performClick()
        composeRule.onNodeWithTag("checkbox_export_coffee_c_4").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("text_export_selection_count").performScrollTo().assertTextContains("3/5", substring = true)
        composeRule.onNodeWithTag("checkbox_export_coffee_c_1").performScrollTo().assertIsOn()
        composeRule.onNodeWithTag("checkbox_export_coffee_c_2").performScrollTo().assertIsOff()
        composeRule.onNodeWithTag("checkbox_export_coffee_c_3").performScrollTo().assertIsOn()
        composeRule.onNodeWithTag("checkbox_export_coffee_c_4").performScrollTo().assertIsOff()
        composeRule.onNodeWithTag("checkbox_export_coffee_c_5").performScrollTo().assertIsOn()

        // Re-select all -> 5/5 restored
        composeRule.onNodeWithTag("btn_export_select_all_recipes").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("text_export_selection_count").performScrollTo().assertTextContains("5/5", substring = true)
        composeRule.onNodeWithTag("text_export_preview_scroll_hint").performScrollTo()
        composeRule.onNodeWithTag("img_export_brew_chart_preview").assertIsDisplayed()

        // Search filter narrows list to matching coffee/recipe and clear button restores all 5
        composeRule.onNodeWithTag("input_export_chart_search")
            .performScrollTo()
            .performTextReplacement("Origin Bean 3")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("checkbox_export_coffee_c_3").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithTag("checkbox_export_coffee_c_1").assertCountEquals(0)

        composeRule.onNodeWithTag("btn_clear_export_chart_search").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("checkbox_export_coffee_c_1").performScrollTo().assertIsDisplayed()

        // Non-matching search shows empty search state
        composeRule.onNodeWithTag("input_export_chart_search")
            .performScrollTo()
            .performTextReplacement("Nonexistent Roast XYZ")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("empty_export_chart_search").performScrollTo().assertIsDisplayed()
    }

    // =========================================================================
    // FEATURE 2: EXPORT TEXT OF LOGGED SHOT SESSION IN ESPRESSO TIMER
    // =========================================================================

    @Test
    fun testBuildEspressoShotSessionExportTextIncludesSummaryAndAllShots() {
        val shots = listOf(
            EspressoShotRecord(
                id = 1L,
                shotNumber = 1,
                totalMs = 28400L,
                firstDripMs = 6200L,
                doseGrams = "18.0",
                yieldGrams = "36.0",
                grindSize = "10.5",
                targetYieldGrams = "36",
                ratio = "1:2.0",
                targetTimeSec = "28",
                waterPpm = "118",
                timestamp = 1700000000000L
            ),
            EspressoShotRecord(
                id = 2L,
                shotNumber = 2,
                totalMs = 30100L,
                firstDripMs = 7000L,
                doseGrams = "18.0",
                yieldGrams = "38.0",
                grindSize = "11.0",
                targetYieldGrams = "36",
                ratio = "1:2.11",
                targetTimeSec = "28",
                waterPpm = "118",
                timestamp = 1700000060000L
            )
        )

        val exported = buildEspressoShotSessionExportText(
            shots = shots,
            sessionWaterPpm = "118",
            preferredGrinder = "DF64 Gen 2",
            preferredMachine = "Lelit Bianca",
            nowMs = 1700000100000L
        )

        assertTrue(exported.contains("Espresso Shot Session Log"))
        assertTrue(exported.contains("Shots: 2"))
        assertTrue(exported.contains("Grinder: DF64 Gen 2"))
        assertTrue(exported.contains("Machine: Lelit Bianca"))
        assertTrue(exported.contains("Water TDS: 118 ppm"))
        assertTrue(exported.contains("Shot #1"))
        assertTrue(exported.contains("28.4s"))
        assertTrue(exported.contains("Pre-infusion 6.2s"))
        assertTrue(exported.contains("18.0g → 36.0ml"))
        assertTrue(exported.contains("Shot #2"))
        assertTrue(exported.contains("Grind 11.0"))
    }

    @Test
    fun testStopwatchDialogShowsExportShotSessionModalWithFormattedText() {
        val state = BrewStopwatchState(
            brewType = StopwatchBrewType.ESPRESSO,
            waterPpm = "125",
            espressoShots = listOf(
                EspressoShotRecord(
                    id = 10L,
                    shotNumber = 1,
                    totalMs = 27500L,
                    firstDripMs = 5800L,
                    doseGrams = "18",
                    yieldGrams = "36",
                    grindSize = "9.5",
                    targetYieldGrams = "36",
                    ratio = "1:2",
                    targetTimeSec = "28",
                    waterPpm = "125",
                    timestamp = 1700000000000L
                )
            )
        )

        composeRule.setContent {
            CoffeeLogTheme {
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
                    preferredGrinder = "Niche Zero",
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("btn_export_shot_session").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("text_shot_session_export_preview")
            .assertIsDisplayed()
            .assertTextContains("Shot #1", substring = true)
            .assertTextContains("27.5s", substring = true)
            .assertTextContains("Niche Zero", substring = true)
    }

    // =========================================================================
    // FEATURE 3: CUSTOM MODEL TRAINING FOR ELEVATION RECOGNITION (DATES IGNORED)
    // =========================================================================

    @Test
    fun testCustomModelBaselineAndOnDeviceTrainingForElevationIgnoringDates() {
        val model = CoffeeLabelCustomModel.createInMemoryForTest()

        // 1. Baseline detection from spatial ML Kit line boxes (printed roast dates ignored)
        val baselinePage = OcrScanPage(
            text = "Guido\nEthiopia Guji\nRoasted on: 18/09/26\nElevation: 1950 msnm",
            lines = listOf(
                OcrLineBox("Guido", 10, 10, 200, 45),
                OcrLineBox("Ethiopia Guji", 10, 55, 280, 90),
                OcrLineBox("Roasted on: 18/09/26", 10, 110, 320, 140),
                OcrLineBox("Elevation: 1950 msnm", 10, 150, 310, 180)
            ),
            width = 400,
            height = 300
        )

        val baselineParsed = CoffeeLensParser.parsePages(
            pages = listOf(baselinePage),
            customModel = model
        )
        assertEquals("1950m", baselineParsed.altitude)
        assertEquals("Guido", baselineParsed.roaster)
        assertTrue(!baselineParsed.name.contains("18/09/26"))

        // 2. Teach custom ambiguous bag formats not handled without training
        model.trainExample(CustomLabelTarget.ELEVATION, "Finca Height: 1850")

        val stats = model.getStats()
        assertEquals(1, stats.elevationExamplesCount)

        val customPage = OcrScanPage(
            text = "Sloane\nColombia Tolima\nRoasted on: 22.09.2026\nFinca Height: 1850",
            lines = listOf(
                OcrLineBox("Sloane", 10, 10, 180, 40),
                OcrLineBox("Colombia Tolima", 10, 50, 300, 85),
                OcrLineBox("Roasted on: 22.09.2026", 10, 100, 260, 130),
                OcrLineBox("Finca Height: 1850", 10, 145, 290, 175)
            ),
            width = 400,
            height = 300
        )

        val customParsed = CoffeeLensParser.parsePages(
            pages = listOf(customPage),
            customModel = model
        )
        assertEquals("1850m", customParsed.altitude)
        assertTrue(!customParsed.notes.contains("2026"))

        // Verify slash recipe numbers are never mistaken for dates
        val recipeCheck = CoffeeLensParser.parse(
            text = "Guido\nEthiopia Guji\nRoasted on: 18/09/26\n18/10/36/28",
            customModel = model
        )
        assertEquals("18", recipeCheck.dose)
        assertEquals("10", recipeCheck.grindSetting)
        assertEquals("36", recipeCheck.yieldMl)
        assertEquals("28", recipeCheck.time)
    }

    @Test
    fun testCoffeeLensDialogCustomModelTrainerUiUpdatesStatsAndFields() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        CoffeeLabelCustomModel.getInstance(ctx).resetTraining()

        composeRule.setContent {
            CoffeeLogTheme {
                CoffeeLensDialog(
                    onDismiss = {},
                    onSaveNew = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Roast Date input field and training controls are completely removed
        composeRule.onAllNodesWithTag("input_lens_roast_date").assertCountEquals(0)

        composeRule.onNodeWithTag("btn_toggle_model_trainer").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Train Roast Date button & chip are completely removed
        composeRule.onAllNodesWithTag("btn_train_roast_date").assertCountEquals(0)
        composeRule.onAllNodesWithTag("chip_train_target_roast_date").assertCountEquals(0)

        composeRule.onNodeWithTag("input_trainer_sample_line")
            .performScrollTo()
            .performTextReplacement("Finca Height: 1920m")
        composeRule.onNodeWithTag("chip_train_target_elevation")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("btn_train_selected_field").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Trained samples: 1 (Elevation 1)", substring = true)
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.onNodeWithTag("btn_reset_custom_model").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(0, CoffeeLabelCustomModel.getInstance(ctx).getStats().totalTrainedExamples)
    }

    @Test
    fun testCustomModelOriginCountryAndRegionWithOcrTypoMapping() {
        val model = CoffeeLabelCustomModel.createInMemoryForTest()

        // Unrecognized OCR typo "BKENYA" and "K1R1NYAGA" before training
        val page = OcrScanPage(
            text = "Guido\nBKENYA\nK1R1NYAGA\n18/10/36/28",
            lines = listOf(
                OcrLineBox("Guido", 10, 10, 180, 40),
                OcrLineBox("BKENYA", 10, 50, 180, 80),
                OcrLineBox("K1R1NYAGA", 10, 90, 220, 120),
                OcrLineBox("18/10/36/28", 10, 130, 240, 160)
            ),
            width = 400,
            height = 300
        )

        val before = CoffeeLensParser.parsePages(pages = listOf(page), customModel = model)
        assertEquals("", before.originCountry)
        assertEquals("", before.originZone)

        // Teach BKENYA -> Kenia (maps to canonical Kenya) as ORIGIN_COUNTRY, and K1R1NYAGA -> Kirinyaga as REGION
        model.trainExample(CustomLabelTarget.ORIGIN_COUNTRY, "BKENYA", correctedValue = "Kenia")
        model.trainExample(CustomLabelTarget.REGION, "K1R1NYAGA", correctedValue = "Kirinyaga")

        val stats = model.getStats()
        assertEquals(1, stats.originCountryExamplesCount)
        assertEquals(1, stats.regionExamplesCount)

        val after = CoffeeLensParser.parsePages(pages = listOf(page), customModel = model)
        assertEquals("Kenya", after.originCountry)
        assertEquals("Kirinyaga", after.originZone)
        assertEquals("18", after.dose)
        assertEquals("36", after.yieldMl)

        // Also test marking raw text directly as Region without correctedValue
        model.trainExample(CustomLabelTarget.REGION, "Kaffa Highlands")
        val regionPage = OcrScanPage(text = "Roaster X\nEthiopia\nKaffa Highlands")
        val regionParsed = CoffeeLensParser.parsePages(pages = listOf(regionPage), customModel = model)
        assertEquals("Ethiopia", regionParsed.originCountry)
        assertEquals("Kaffa Highlands", regionParsed.originZone)
    }

    @Test
    fun testCoffeeLensDialogSimplifiedUploadAndOriginRegionTrainerUi() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        CoffeeLabelCustomModel.getInstance(ctx).resetTraining()

        composeRule.setContent {
            CoffeeLogTheme {
                CoffeeLensDialog(
                    onDismiss = {},
                    onSaveNew = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Simplified upload card: Browse button exists, Side 1 & Side 2 buttons are removed
        composeRule.onNodeWithTag("btn_lens_pick_photos").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithTag("btn_lens_pick_side1").assertCountEquals(0)
        composeRule.onAllNodesWithTag("btn_lens_pick_side2").assertCountEquals(0)

        // Enter scanned label text containing BKENYA and K1R1NYAGA
        composeRule.onNodeWithTag("input_lens_text")
            .performScrollTo()
            .performTextReplacement("Guido\nBKENYA\nK1R1NYAGA")
        composeRule.waitForIdle()

        // Open Bag Label Trainer and map BKENYA -> Kenia as Origin Country
        composeRule.onNodeWithTag("btn_toggle_model_trainer").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("input_trainer_sample_line")
            .performScrollTo()
            .performTextReplacement("BKENYA")
        composeRule.onNodeWithTag("input_trainer_corrected_value")
            .performScrollTo()
            .performTextReplacement("Kenia")
        composeRule.onNodeWithTag("chip_train_target_origin_country").performScrollTo().performClick()
        composeRule.onNodeWithTag("btn_train_selected_field").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Country field immediately updates to Kenya and Learned Rules button appears
        composeRule.onNodeWithTag("input_lens_origin_country")
            .performScrollTo()
            .assertTextContains("Kenya", substring = true)
        composeRule.onNodeWithTag("btn_open_learned_rules")
            .performScrollTo()
            .assertTextContains("Learned Rules (1)", substring = true)

        // Teach K1R1NYAGA -> Kirinyaga as Region
        composeRule.onNodeWithTag("input_trainer_sample_line")
            .performScrollTo()
            .performTextReplacement("K1R1NYAGA")
        composeRule.onNodeWithTag("input_trainer_corrected_value")
            .performScrollTo()
            .performTextReplacement("Kirinyaga")
        composeRule.onNodeWithTag("chip_train_target_region").performScrollTo().performClick()
        composeRule.onNodeWithTag("btn_train_selected_field").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("input_lens_origin_zone")
            .performScrollTo()
            .assertTextContains("Kirinyaga", substring = true)

        // Open Learned Rules modal and remove first trained rule cleanly
        composeRule.onNodeWithTag("btn_open_learned_rules")
            .performScrollTo()
            .assertTextContains("Learned Rules (2)", substring = true)
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dialog_learned_rules").assertIsDisplayed()
        composeRule.onNodeWithTag("trained_rule_item_0")
            .assertTextContains("BKENYA", substring = true)
            .assertTextContains("Kenia", substring = true)

        composeRule.onNodeWithTag("btn_remove_trained_rule_0").performClick()
        composeRule.waitForIdle()
        assertEquals(1, CoffeeLabelCustomModel.getInstance(ctx).getStats().totalTrainedExamples)

        composeRule.onNodeWithTag("btn_close_learned_rules").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun testCustomModelAndUiTrainVarietyYieldGrindSizeAndProcess() {
        val model = CoffeeLabelCustomModel.createInMemoryForTest()

        // Train custom headers / OCR tokens for Variety, Process, Yield, and Grind Size
        model.trainExample(CustomLabelTarget.VARIETY, "SOI SPECIAL: SL28X", correctedValue = "SL28")
        model.trainExample(CustomLabelTarget.PROCESS, "Metoda: Fermentat", correctedValue = "Anaerobic")
        model.trainExample(CustomLabelTarget.YIELD, "Cesk: 44ml")
        model.trainExample(CustomLabelTarget.GRIND_SETTING, "Treapta: 11.5")

        val customPage = OcrScanPage(
            text = "Roaster Custom\nSOI SPECIAL: SL28X\nMetoda: Fermentat\nCesk: 44ml\nTreapta: 11.5",
            lines = listOf(
                OcrLineBox("Roaster Custom", 10, 10, 220, 40),
                OcrLineBox("SOI SPECIAL: SL28X", 10, 50, 260, 80),
                OcrLineBox("Metoda: Fermentat", 10, 90, 250, 120),
                OcrLineBox("Cesk: 44ml", 10, 130, 180, 160),
                OcrLineBox("Treapta: 11.5", 10, 170, 200, 200)
            ),
            width = 400,
            height = 300
        )

        val parsed = CoffeeLensParser.parsePages(pages = listOf(customPage), customModel = model)
        assertEquals("SL28", parsed.variety)
        assertEquals("Anaerobic", parsed.process)
        assertEquals("44", parsed.yieldMl)
        assertEquals("11.5", parsed.grindSetting)

        // Also test UI flow inside CoffeeLensDialog for Variety, Yield, and Grind Size
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        CoffeeLabelCustomModel.getInstance(ctx).resetTraining()

        composeRule.setContent {
            CoffeeLogTheme {
                CoffeeLensDialog(
                    onDismiss = {},
                    onSaveNew = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("input_lens_text")
            .performScrollTo()
            .performTextReplacement("Guido\nSL2B\nFinal cup: 41ml\nDial: 12.5")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("btn_toggle_model_trainer").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Train SL2B -> SL28 as Variety
        composeRule.onNodeWithTag("input_trainer_sample_line")
            .performScrollTo()
            .performTextReplacement("SL2B")
        composeRule.onNodeWithTag("input_trainer_corrected_value")
            .performScrollTo()
            .performTextReplacement("SL28")
        composeRule.onNodeWithTag("chip_train_target_variety").performScrollTo().performClick()
        composeRule.onNodeWithTag("btn_train_selected_field").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("input_lens_variety")
            .performScrollTo()
            .assertTextContains("SL28", substring = true)

        // Train Final cup: 41ml as Yield
        composeRule.onNodeWithTag("input_trainer_sample_line")
            .performScrollTo()
            .performTextReplacement("Final cup: 41ml")
        composeRule.onNodeWithTag("chip_train_target_yield").performScrollTo().performClick()
        composeRule.onNodeWithTag("btn_train_selected_field").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("input_lens_yield")
            .performScrollTo()
            .assertTextContains("41", substring = true)

        // Train Dial: 12.5 as Grind Size
        composeRule.onNodeWithTag("input_trainer_sample_line")
            .performScrollTo()
            .performTextReplacement("Dial: 12.5")
        composeRule.onNodeWithTag("chip_train_target_grind_setting").performScrollTo().performClick()
        composeRule.onNodeWithTag("btn_train_selected_field").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("input_lens_grind")
            .performScrollTo()
            .assertTextContains("12.5", substring = true)
    }

    @Test
    fun testExportAllCoffeesSelectedGroupsLegendAndPreviewScrollsAtFullWidth() {
        val manyCoffees = (1..12).map { idx ->
            val coffee = CoffeeEntity(
                id = "c_many_$idx",
                roaster = "Roaster $idx",
                name = "Lot $idx",
                origin = "Ethiopia",
                process = "Washed",
                variety = "Bourbon",
                notes = ""
            )
            val esp = RecipeEntity(
                id = "r_esp_$idx",
                coffeeId = coffee.id,
                grinder = "DF64",
                dose = "18",
                yieldMl = "${34 + idx}",
                time = "${25 + (idx % 6)}s",
                grindSetting = "${10 + idx * 0.2}",
                recipeType = RECIPE_TYPE_ESPRESSO,
                waterPpm = "95"
            )
            val brew = RecipeEntity(
                id = "r_brew_$idx",
                coffeeId = coffee.id,
                grinder = "Comandante",
                dose = "15",
                yieldMl = "${230 + idx * 3}",
                time = "${135 + idx * 2}s",
                grindSetting = "24",
                recipeType = RECIPE_TYPE_BREW,
                brewMethod = "V60",
                waterPpm = "75"
            )
            CoffeeWithRecipes(coffee, listOf(esp, brew))
        }

        val (points, total) = BrewAnalysisCalculator.extractPoints(manyCoffees, BrewAnalysisFilter.ALL)
        assertEquals(24, points.size)

        val summary = BrewAnalysisCalculator.buildSummary(points, total)
        val bmp = BrewAnalysisChartExporter.renderChartBitmap(
            points = points,
            axisMode = ScatterAxisMode.TIME_VS_YIELD,
            filter = BrewAnalysisFilter.ALL,
            summary = summary,
            selectedPointId = points.first().recipeId,
            isDarkTheme = true
        )
        assertEquals(1200, bmp.width)
        val expectedKeyHeight = computeGroupedKeySectionHeight(
            points = points,
            maxKeyItems = 60,
            keyHeaderHeight = 52,
            coffeeHeaderHeight = 32,
            keyRowHeight = 34,
            groupGap = 10,
            bottomPadding = 28
        )
        assertEquals(860 + expectedKeyHeight, bmp.height)

        composeRule.setContent {
            CoffeeLogTheme {
                BrewAnalysisDialog(allCoffees = manyCoffees, onDismiss = {})
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("btn_export_brew_chart").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dialog_export_brew_chart").assertIsDisplayed()
        composeRule.onNodeWithTag("text_export_selection_count").performScrollTo().assertTextContains("24/24", substring = true)
        composeRule.onNodeWithTag("scroll_export_chart_preview").assertIsDisplayed()
        composeRule.onNodeWithTag("text_export_preview_scroll_hint").assertTextContains("Scroll preview", substring = true)
        composeRule.onNodeWithTag("img_export_brew_chart_preview").assertIsDisplayed()

        val previewBounds = composeRule.onNodeWithTag("img_export_brew_chart_preview").getUnclippedBoundsInRoot()
        val previewWidthDp = previewBounds.right.value - previewBounds.left.value
        val previewHeightDp = previewBounds.bottom.value - previewBounds.top.value
        assertTrue(
            "Chart preview must stay full width instead of shrinking sideways (width=$previewWidthDp)",
            previewWidthDp >= 240f
        )
        assertTrue(
            "Tall grouped export image should expand vertically inside scrollable viewport (height=$previewHeightDp)",
            previewHeightDp > 280f
        )

        composeRule.onNodeWithTag("scroll_export_chart_preview").performTouchInput { swipeUp() }
        composeRule.waitForIdle()
    }
}
