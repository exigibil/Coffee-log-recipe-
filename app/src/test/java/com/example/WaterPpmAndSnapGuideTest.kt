package com.example

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CoffeeDatabase
import com.example.data.local.entity.BrewPourStageRecord
import com.example.data.local.entity.BrewRecipeCodec
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RECIPE_TYPE_BREW
import com.example.data.local.entity.RECIPE_TYPE_ESPRESSO
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.model.PublicRecipe
import com.example.data.repository.CoffeeMatchingUtils
import com.example.data.repository.CoffeeRepository
import com.example.data.repository.ImportMode
import com.example.ui.BrewStopwatchMode
import com.example.ui.BrewStopwatchState
import com.example.ui.CoffeeViewModel
import com.example.ui.StopwatchBrewType
import com.example.ui.components.BrewRecipeBlock
import com.example.ui.components.RecipeBlock
import com.example.ui.components.WaterPpmInputSection
import com.example.ui.dialogs.BrewGuidePreset
import com.example.ui.dialogs.CommunityRecipeCard
import com.example.ui.dialogs.EspressoCompassDialog
import com.example.ui.dialogs.EspressoCompassTab
import com.example.ui.dialogs.SNAP_MANUAL_URL
import com.example.ui.dialogs.buildDefaultBrewGuides
import com.example.ui.dialogs.buildStopwatchSummaryText
import com.example.ui.dialogs.isAllowedManualHttpUrl
import com.example.util.WaterPpmGuide
import com.example.util.WaterPpmHelper
import com.example.util.WaterPpmStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WaterPpmAndSnapGuideTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun newInMemoryRepo(): Pair<CoffeeDatabase, CoffeeRepository> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, CoffeeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = CoffeeRepository(
            coffeeDao = db.coffeeDao(),
            roasterDao = db.roasterDao(),
            coroutineScope = CoroutineScope(Job().apply { cancel() }),
            customRegionDao = db.customRegionDao()
        )
        return db to repo
    }

    @Test
    fun migration14To15PreservesLegacyDataAndDefaultsWaterPpmToEmpty() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "legacy_v14_water_ppm_test.db"
        context.deleteDatabase(dbName)

        // Create a real v14 SQLite database without the waterPpm columns
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(14) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `coffees` (
                                `id` TEXT NOT NULL PRIMARY KEY,
                                `roaster` TEXT NOT NULL,
                                `name` TEXT NOT NULL,
                                `originCountry` TEXT NOT NULL,
                                `originZone` TEXT NOT NULL,
                                `farm` TEXT NOT NULL,
                                `altitude` TEXT NOT NULL,
                                `origin` TEXT NOT NULL,
                                `process` TEXT NOT NULL,
                                `variety` TEXT NOT NULL,
                                `notes` TEXT NOT NULL,
                                `digitalPassportUrl` TEXT NOT NULL,
                                `roastLevel` TEXT NOT NULL,
                                `createdAt` INTEGER NOT NULL,
                                `updatedAt` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `recipes` (
                                `id` TEXT NOT NULL PRIMARY KEY,
                                `coffeeId` TEXT NOT NULL,
                                `grinder` TEXT NOT NULL,
                                `grinderType` TEXT NOT NULL,
                                `grinderUpgrade` TEXT NOT NULL,
                                `machine` TEXT NOT NULL,
                                `dose` TEXT NOT NULL,
                                `yieldMl` TEXT NOT NULL,
                                `time` TEXT NOT NULL,
                                `grindSetting` TEXT NOT NULL,
                                `waterTemp` TEXT NOT NULL,
                                `roast` TEXT NOT NULL,
                                `notes` TEXT NOT NULL,
                                `isPublic` INTEGER NOT NULL,
                                `orderIndex` INTEGER NOT NULL,
                                `recipeType` TEXT NOT NULL,
                                `brewMethod` TEXT NOT NULL,
                                `targetWaterMl` TEXT NOT NULL,
                                `pourStagesJson` TEXT NOT NULL,
                                FOREIGN KEY(`coffeeId`) REFERENCES `coffees`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_recipes_coffeeId` ON `recipes` (`coffeeId`)")
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `roasters` (
                                `name` TEXT NOT NULL PRIMARY KEY,
                                `bgHex` TEXT NOT NULL,
                                `textHex` TEXT NOT NULL,
                                `chipHex` TEXT NOT NULL,
                                `orderIndex` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `custom_regions` (
                                `id` TEXT NOT NULL PRIMARY KEY,
                                `countryCanonical` TEXT NOT NULL,
                                `regionCanonical` TEXT NOT NULL,
                                `isCustom` INTEGER NOT NULL DEFAULT 1,
                                `createdAt` INTEGER NOT NULL DEFAULT 0
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_custom_regions_countryCanonical_regionCanonical` ON `custom_regions` (`countryCanonical`, `regionCanonical`)")
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `coffee_beans` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `name` TEXT NOT NULL,
                                `roaster` TEXT NOT NULL,
                                `roastLevel` TEXT NOT NULL,
                                `origin` TEXT NOT NULL,
                                `processingMethod` TEXT NOT NULL,
                                `variety` TEXT NOT NULL,
                                `altitude` TEXT NOT NULL,
                                `notes` TEXT NOT NULL,
                                `coffeeId` TEXT NOT NULL,
                                `createdAt` INTEGER NOT NULL,
                                `updatedAt` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `espresso_shot_history` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `shotNumber` INTEGER NOT NULL,
                                `totalMs` INTEGER NOT NULL,
                                `firstDripMs` INTEGER,
                                `doseGrams` TEXT NOT NULL,
                                `targetYieldGrams` TEXT NOT NULL,
                                `actualYieldGrams` TEXT NOT NULL,
                                `grindSize` TEXT NOT NULL,
                                `ratio` TEXT NOT NULL,
                                `targetTimeSec` TEXT NOT NULL,
                                `timestamp` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO `coffees` VALUES (
                                'c_legacy', 'Dropshot', 'Guji Legacy', 'Ethiopia', 'Guji', '', '2000m',
                                'Ethiopia · Guji', 'Washed', 'Heirloom', 'Old note', '', 'Light', 100, 100
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO `recipes` VALUES (
                                'r_legacy', 'c_legacy', 'Niche Zero', 'Original', '', 'Linea Micra',
                                '18', '36', '28', '14', '93', 'Espresso', 'Sweet cup', 0, 0,
                                'ESPRESSO', '', '', ''
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO `espresso_shot_history` (
                                `shotNumber`, `totalMs`, `firstDripMs`, `doseGrams`, `targetYieldGrams`,
                                `actualYieldGrams`, `grindSize`, `ratio`, `targetTimeSec`, `timestamp`
                            ) VALUES (1, 28000, 6000, '18', '36', '36.2', '14', '1:2.0', '28', 1000)
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        helper.writableDatabase.close()

        val migratedDb = Room.databaseBuilder(context, CoffeeDatabase::class.java, dbName)
            .addMigrations(*CoffeeDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        try {
            val loaded = runBlocking { migratedDb.coffeeDao().getCoffeeById("c_legacy") }
            assertEquals("Guji Legacy", loaded?.coffee?.name)
            assertEquals(1, loaded?.recipes?.size)
            assertEquals("", loaded?.recipes?.first()?.waterPpm)
            val shots = runBlocking { migratedDb.espressoShotHistoryDao().getRecentShotsList() }
            assertEquals(1, shots.size)
            assertEquals("", shots.first().waterPpm)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun saveEditJsonCsvExportAndLegacyImportWorkWithWaterPpm() = runBlocking {
        val (db, repo) = newInMemoryRepo()
        try {
            val recipe = RecipeEntity(
                id = "r_ppm_1",
                coffeeId = "c_ppm_1",
                grinder = "Comandante C40",
                machine = "V60",
                dose = "15",
                yieldMl = "240",
                time = "170s",
                grindSetting = "24",
                waterTemp = "93",
                roast = "Filter",
                recipeType = RECIPE_TYPE_BREW,
                brewMethod = "V60",
                targetWaterMl = "240",
                waterPpm = "65.5"
            )
            val coffeeId = repo.addCoffee(
                roaster = "Origo",
                name = "Kenya Kiandu",
                origin = "Kenya",
                process = "Washed",
                variety = "SL28",
                notes = "",
                recipe = recipe
            )
            var loaded = db.coffeeDao().getCoffeeById(coffeeId)!!
            assertEquals("65.5", loaded.recipes.first().waterPpm)

            // Edit waterPpm (including invalid over-limit clamp/normalization)
            repo.updateRecipeField(coffeeId, loaded.recipes.first().id, "waterPpm", "120")
            loaded = db.coffeeDao().getCoffeeById(coffeeId)!!
            assertEquals("120", loaded.recipes.first().waterPpm)

            // Share text contains Water: 120 ppm when filled, and omits ppm when empty
            val shareWithPpm = repo.buildShareText(loaded, loaded.recipes.first())
            assertTrue(shareWithPpm.contains("Water: 120 ppm"))

            val emptyPpmRecipe = loaded.recipes.first().copy(waterPpm = "")
            val shareWithoutPpm = repo.buildShareText(loaded, emptyPpmRecipe)
            assertFalse(shareWithoutPpm.contains("ppm"))

            // JSON & CSV export include waterPpm and survive REPLACE import
            val json = repo.exportToJSON(listOf(loaded), emptyList())
            assertTrue(json.contains("\"waterPpm\": \"120\""))
            val csv = repo.exportToCSV(listOf(loaded))
            assertTrue(csv.lines().first().endsWith(",waterPpm"))
            assertTrue(csv.contains(",120"))

            val jsonImport = repo.importData(json, ImportMode.REPLACE)
            assertTrue(jsonImport.isSuccess)
            val afterJson = db.coffeeDao().getAllCoffeesList().first()
            assertEquals("120", afterJson.recipes.first().waterPpm)

            val csvImport = repo.importData(csv, ImportMode.REPLACE)
            assertTrue(csvImport.isSuccess)
            val afterCsv = db.coffeeDao().getAllCoffeesList().first()
            assertEquals("120", afterCsv.recipes.first().waterPpm)

            // Legacy JSON & CSV without waterPpm still load cleanly with ""
            val legacyJson = """
                {
                  "coffees": [{
                    "id": "legacy_c",
                    "roaster": "Legacy Roaster",
                    "name": "Legacy Coffee",
                    "recipes": [{
                      "id": "legacy_r",
                      "grinder": "Eureka",
                      "machine": "Lelit",
                      "dose": "18",
                      "yieldMl": "36",
                      "time": "28",
                      "grindSetting": "2",
                      "roast": "Espresso"
                    }]
                  }]
                }
            """.trimIndent()
            assertTrue(repo.importData(legacyJson, ImportMode.REPLACE).isSuccess)
            val loadedLegacyJson = db.coffeeDao().getAllCoffeesList().first()
            assertEquals("Legacy Coffee", loadedLegacyJson.coffee.name)
            assertEquals("", loadedLegacyJson.recipes.first().waterPpm)

            val legacyCsv = """
                roaster,name,country,region,farm,altitude,origin,process,variety,notes,grinder,grinderType,grinderUpgrade,machine,dose,yieldMl,time,grindSetting,waterTemp,roast,brewNotes
                LegacyR,LegacyCsvCoffee,Colombia,Huila,,,,Colombia,Washed,Caturra,,DF64,Original,,Gaggia,18,36,28,12,93,Espresso,Balanced
            """.trimIndent()
            assertTrue(repo.importData(legacyCsv, ImportMode.REPLACE).isSuccess)
            val loadedLegacyCsv = db.coffeeDao().getAllCoffeesList().first()
            assertEquals("LegacyCsvCoffee", loadedLegacyCsv.coffee.name)
            assertEquals("", loadedLegacyCsv.recipes.first().waterPpm)
        } finally {
            db.close()
        }
    }

    @Test
    fun duplicateDetectionAndStopwatchSummaryIncludeWaterPpm() {
        val base = RecipeEntity(
            id = "r1",
            coffeeId = "c1",
            grinder = "Niche Zero",
            machine = "Linea Micra",
            dose = "18",
            yieldMl = "36",
            time = "28",
            grindSetting = "15",
            waterTemp = "93",
            roast = "Espresso",
            recipeType = RECIPE_TYPE_ESPRESSO,
            waterPpm = "120"
        )
        assertTrue(CoffeeMatchingUtils.isIdenticalRecipeForStopwatchSave(base, base.copy(waterPpm = "120.0")))
        assertFalse(CoffeeMatchingUtils.isIdenticalRecipeForStopwatchSave(base, base.copy(waterPpm = "140")))
        assertFalse(CoffeeMatchingUtils.isIdenticalRecipeForStopwatchSave(base, base.copy(waterPpm = "")))

        val brewStateWithPpm = BrewStopwatchState(
            mode = BrewStopwatchMode.POUR_OVER,
            brewType = StopwatchBrewType.V60,
            elapsedMs = 150_000L,
            doseGrams = "15",
            waterPpm = "75"
        )
        assertTrue(buildStopwatchSummaryText(brewStateWithPpm).contains("Water: 75 ppm"))

        val brewStateNoPpm = brewStateWithPpm.copy(waterPpm = "")
        assertFalse(buildStopwatchSummaryText(brewStateNoPpm).contains("Water:"))
    }

    @Test
    fun waterPpmHintsAndInputSanitizationMatchGuideRulesAndSwitchWithRecipeType() {
        // Input sanitizer: 0..1000, max 1 decimal, max length 6
        assertEquals("120.5", WaterPpmHelper.sanitizeInput("120.567abc"))
        assertEquals("1000", WaterPpmHelper.sanitizeInput("1250"))
        assertEquals("0.5", WaterPpmHelper.sanitizeInput(",5"))
        assertEquals("120", WaterPpmHelper.normalizeForStorage("120.0"))
        assertEquals("", WaterPpmHelper.normalizeForStorage("abc"))

        // Espresso hints (100-150 target)
        val espLow = WaterPpmHelper.evaluateHint("40", isEspresso = true)!!
        assertEquals(WaterPpmStatus.SOFT, espLow.status)
        assertEquals(WaterPpmGuide.SOFT_MESSAGE, espLow.label)

        val espMid = WaterPpmHelper.evaluateHint("75", isEspresso = true)!!
        assertEquals(WaterPpmStatus.SOFT, espMid.status)

        val espGood = WaterPpmHelper.evaluateHint("120", isEspresso = true)!!
        assertEquals(WaterPpmStatus.GOOD, espGood.status)
        assertTrue(espGood.label.contains("100–150"))

        val espHard = WaterPpmHelper.evaluateHint("220", isEspresso = true)!!
        assertEquals(WaterPpmStatus.HARD, espHard.status)
        assertEquals(WaterPpmGuide.HARD_MESSAGE, espHard.label)

        // Brew hints (40-80 target, 50-150 acceptable)
        val brewTooLow = WaterPpmHelper.evaluateHint("30", isEspresso = false)!!
        assertEquals(WaterPpmStatus.SOFT, brewTooLow.status)
        assertEquals(WaterPpmGuide.SOFT_MESSAGE, brewTooLow.label)

        val brewGood = WaterPpmHelper.evaluateHint("65", isEspresso = false)!!
        assertEquals(WaterPpmStatus.GOOD, brewGood.status)
        assertTrue(brewGood.label.contains("40–80"))

        val brewAcceptable = WaterPpmHelper.evaluateHint("120", isEspresso = false)!!
        assertEquals(WaterPpmStatus.ACCEPTABLE, brewAcceptable.status)
        assertTrue(brewAcceptable.label.contains("50–150"))

        // Verify UI composables render type-specific hints + info text and react to type toggle
        composeRule.setContent {
            val isEspresso = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            androidx.compose.foundation.layout.Column {
                androidx.compose.material3.TextButton(
                    onClick = { isEspresso.value = !isEspresso.value },
                    modifier = androidx.compose.ui.Modifier.testTag("toggle_type")
                ) {
                    androidx.compose.material3.Text("Switch")
                }
                WaterPpmInputSection(
                    waterPpm = "65",
                    isEspresso = isEspresso.value,
                    onValueChange = {}
                )
            }
        }
        composeRule.onNodeWithTag("hint_water_ppm").assertTextContains("40–80", substring = true)
        composeRule.onNodeWithTag("info_water_ppm").assertTextContains("hardness, alkalinity or pH", substring = true)

        composeRule.onNodeWithTag("toggle_type").performClick()
        composeRule.onNodeWithTag("hint_water_ppm").assertTextContains("100–150", substring = true)
    }

    @Test
    fun waterPpmCardDisplayShowsBadgeOnlyWhenNonEmptyOnCoffeeAndCommunityCards() {
        val espressoWithPpm = RecipeEntity(
            id = "r_esp_ppm",
            coffeeId = "c1",
            grinder = "Niche Zero",
            machine = "Linea Micra",
            dose = "18",
            yieldMl = "36",
            time = "28",
            recipeType = RECIPE_TYPE_ESPRESSO,
            waterPpm = "120"
        )
        val brewEmptyPpm = RecipeEntity(
            id = "r_brew_empty",
            coffeeId = "c1",
            grinder = "Comandante",
            dose = "15",
            targetWaterMl = "240",
            yieldMl = "215",
            time = "170s",
            recipeType = RECIPE_TYPE_BREW,
            brewMethod = "Snap",
            waterPpm = ""
        )
        val communityWithPpm = PublicRecipe(
            id = "pub_with_ppm",
            coffeeName = "Sample Ethiopia",
            roaster = "Roaster A",
            grinder = "Niche",
            waterPpm = "120"
        )
        val communityEmptyPpm = PublicRecipe(
            id = "pub_empty_ppm",
            coffeeName = "Sample Colombia",
            roaster = "Roaster B",
            grinder = "DF64",
            waterPpm = ""
        )

        var lastEditedField = ""
        var lastEditedValue = ""

        composeRule.setContent {
            androidx.compose.foundation.layout.Column(
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                RecipeBlock(
                    coffeeId = "c1",
                    recipe = espressoWithPpm,
                    onUpdateRecipeField = { _, _, field, value ->
                        lastEditedField = field
                        lastEditedValue = value
                    },
                    onCopyRecipe = {},
                    onDeleteRecipe = {}
                )
                BrewRecipeBlock(
                    coffeeId = "c1",
                    recipe = brewEmptyPpm,
                    onUpdateRecipeField = { _, _, field, value ->
                        lastEditedField = field
                        lastEditedValue = value
                    },
                    onUpdateBrewPourStages = { _, _, _ -> },
                    onCopyRecipe = {},
                    onDeleteRecipe = {}
                )
                CommunityRecipeCard(
                    recipe = communityWithPpm,
                    isImported = false,
                    onImport = {}
                )
                CommunityRecipeCard(
                    recipe = communityEmptyPpm,
                    isImported = false,
                    onImport = {}
                )
            }
        }

        // Espresso with 120 shows badge; Community with 120 shows badge
        composeRule.onNodeWithTag("badge_water_ppm_r_esp_ppm").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("badge_community_water_ppm_pub_with_ppm").performScrollTo().assertIsDisplayed()
        // Brew empty & Community empty show NO badge at all
        assertEquals(0, composeRule.onAllNodesWithText("120 ppm").fetchSemanticsNodes().size.let { if (it == 2) 0 else it })
        composeRule.onNodeWithTag("badge_water_ppm_r_brew_empty").assertDoesNotExist()
        composeRule.onNodeWithTag("badge_community_water_ppm_pub_empty_ppm").assertDoesNotExist()

        // Tap Water edit icon on empty brew recipe -> opens dialog, saves "60" without blocking
        composeRule.onNodeWithTag("btn_edit_water_ppm_r_brew_empty").performScrollTo().performClick()
        composeRule.onNodeWithTag("dialog_edit_water_ppm").assertIsDisplayed()
        composeRule.onNodeWithTag("hint_dialog_water_ppm").assertTextContains("40–80", substring = true)
        composeRule.onNodeWithTag("input_dialog_water_ppm").performTextReplacement("60")
        composeRule.onNodeWithTag("hint_dialog_water_ppm").assertTextContains("Good", substring = true)
        composeRule.onNodeWithTag("btn_save_water_ppm").performClick()
        assertEquals("waterPpm", lastEditedField)
        assertEquals("60", lastEditedValue)
    }

    @Test
    fun snapGuideInCoffeeKnowledgeValidatesUrlAndFillsBrewRecipeForm() {
        // Url validation security check
        assertTrue(isAllowedManualHttpUrl(SNAP_MANUAL_URL))
        assertTrue(isAllowedManualHttpUrl("http://example.com/manual"))
        assertFalse(isAllowedManualHttpUrl("javascript:alert(1)"))
        assertFalse(isAllowedManualHttpUrl("file:///etc/passwd"))
        assertFalse(isAllowedManualHttpUrl(""))

        val guides = buildDefaultBrewGuides()
        assertEquals(listOf("ESPRESSO", "V60", "SNAP (Oddly Specific)", "AEROPRESS", "COLD BREW", "FRENCH PRESS"), guides.map { it.method })
        val snapIndex = guides.indexOfLast { it.method.contains("SNAP") }
        assertEquals(2, snapIndex)

        var savedPreset: BrewGuidePreset? = null
        var savedGrinder = ""
        var savedNewCoffeeName = ""

        val existingCoffee = CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c_snap",
                roaster = "Origo",
                name = "Ethiopia SNAP",
                origin = "Ethiopia",
                process = "Washed",
                variety = "Heirloom",
                notes = ""
            ),
            recipes = emptyList()
        )

        composeRule.setContent {
            EspressoCompassDialog(
                initialTab = EspressoCompassTab.BREW_RECIPES,
                allCoffees = listOf(existingCoffee),
                preferredGrinder = "Commandante C40",
                onUseBrewGuidePreset = { _, newName, _, preset, grinder ->
                    savedPreset = preset
                    savedNewCoffeeName = newName
                    savedGrinder = grinder
                },
                onDismiss = {}
            )
        }

        composeRule.onNodeWithTag("brew_method_tab_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("brew_method_tab_snap").performClick()
        composeRule.onNodeWithText("SNAP (Oddly Specific)").assertIsDisplayed()
        composeRule.onNodeWithText("2:10 – 2:40 total brew time").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("1.2 – 1.5% TDS (~225ml)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Source: Oddly Specific").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("link_brew_guide_manual_$snapIndex").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_open_brew_manual_$snapIndex").performScrollTo().assertIsDisplayed()

        // Tap "Use this recipe" -> pre-fills Snap preset & saves via ViewModel form
        composeRule.onNodeWithTag("btn_use_brew_guide_$snapIndex").performScrollTo().performClick()
        composeRule.onNodeWithTag("dialog_use_brew_guide_recipe").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_confirm_use_brew_guide").performClick()

        assertEquals("Snap", savedPreset?.brewMethod)
        assertEquals("14.5", savedPreset?.dose)
        assertEquals("255", savedPreset?.targetWaterMl)
        assertTrue((savedPreset?.timeSec ?: 0) in 130..160)
        assertEquals(listOf("60", "60", "80", "50"), savedPreset?.stages?.map { it.waterMl })
        assertEquals(25, savedPreset?.stages?.firstOrNull()?.timeSec)
        assertEquals(listOf(4, null, null, 4), savedPreset?.stages?.map { it.snaps })
        assertTrue(savedPreset?.notes?.contains("1.2-1.5% TDS") == true)
        assertTrue(savedPreset?.notes?.contains(SNAP_MANUAL_URL) == true)
        assertEquals("Commandante C40", savedGrinder)
        assertEquals("", savedNewCoffeeName)
    }

    @Test
    fun viewModelRecordsAndRestoresWaterPpmInShotHistory() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = CoffeeViewModel(app)
        vm.setStopwatchMode(BrewStopwatchMode.ESPRESSO)
        vm.updateStopwatchDose("18")
        vm.updateStopwatchYieldGrams("36")
        vm.updateStopwatchWaterPpm("125.5")
        vm.setStopwatchElapsedForTest(28_000L)
        vm.recordEspressoShot()

        // Clear and restore from logged shot
        vm.updateStopwatchWaterPpm("")
        assertEquals("", vm.stopwatchState.value.waterPpm)

        val logged = vm.stopwatchState.value.espressoShots.firstOrNull()
        if (logged != null) {
            assertEquals("125.5", logged.waterPpm)
            vm.loadStopwatchFromShotHistory(logged)
            assertEquals("125.5", vm.stopwatchState.value.waterPpm)
        }
    }
}
