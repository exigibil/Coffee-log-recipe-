package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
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
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.lens.ParsedLensResult
import com.example.data.local.CoffeeDatabase
import com.example.data.local.CoffeeDatabaseMigrations
import com.example.data.process.CoffeeProcessManager
import com.example.data.repository.CoffeeRepository
import com.example.ui.EspressoShotRecord
import com.example.ui.components.ProcessSelectorField
import com.example.ui.dialogs.AddCoffeeDialog
import com.example.ui.dialogs.BaristaQaRoomDialog
import com.example.ui.dialogs.CompactStopwatchCoffeeInfoBlock
import com.example.ui.dialogs.EditEspressoShotDialog
import com.example.ui.dialogs.LensBeanDetailsSection
import com.example.ui.dialogs.StopwatchNewCoffeeForm
import com.example.ui.theme.CoffeeLogTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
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
@Config(sdk = [34])
class CoffeeProcessRoomTest {

    @get:Rule
    val composeRule = createComposeRule()

    @After
    fun resetProcessManager() {
        CoffeeProcessManager.resetDefaultsInMemory()
    }

    @Test
    fun migration25To26CreatesAndSeedsDefaultCoffeeProcessesAndSupportsAddDelete() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "process_migration_v25_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        // Create a v25 schema SQLite database without coffee_processes table
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(object : SupportSQLiteOpenHelper.Callback(25) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `coffees` (`id` TEXT NOT NULL, `roaster` TEXT NOT NULL, `name` TEXT NOT NULL, `originCountry` TEXT NOT NULL, `originZone` TEXT NOT NULL, `farm` TEXT NOT NULL, `altitude` TEXT NOT NULL, `origin` TEXT NOT NULL, `process` TEXT NOT NULL, `variety` TEXT NOT NULL, `notes` TEXT NOT NULL, `digitalPassportUrl` TEXT NOT NULL, `roastLevel` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `recipes` (`id` TEXT NOT NULL, `coffeeId` TEXT NOT NULL, `grinder` TEXT NOT NULL, `grinderType` TEXT NOT NULL, `grinderUpgrade` TEXT NOT NULL, `machine` TEXT NOT NULL, `dose` TEXT NOT NULL, `yieldMl` TEXT NOT NULL, `time` TEXT NOT NULL, `grindSetting` TEXT NOT NULL, `waterTemp` TEXT NOT NULL, `roast` TEXT NOT NULL, `notes` TEXT NOT NULL, `isPublic` INTEGER NOT NULL, `orderIndex` INTEGER NOT NULL, `recipeType` TEXT NOT NULL, `brewMethod` TEXT NOT NULL, `targetWaterMl` TEXT NOT NULL, `pourStagesJson` TEXT NOT NULL, `waterPpm` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`coffeeId`) REFERENCES `coffees`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_recipes_coffeeId` ON `recipes` (`coffeeId`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `roasters` (`name` TEXT NOT NULL, `bgHex` TEXT NOT NULL, `textHex` TEXT NOT NULL, `chipHex` TEXT NOT NULL, `orderIndex` INTEGER NOT NULL, PRIMARY KEY(`name`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `custom_regions` (`id` TEXT NOT NULL, `countryCanonical` TEXT NOT NULL, `regionCanonical` TEXT NOT NULL, `isCustom` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_custom_regions_countryCanonical_regionCanonical` ON `custom_regions` (`countryCanonical`, `regionCanonical`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `coffee_beans` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `roaster` TEXT NOT NULL, `roastLevel` TEXT NOT NULL, `origin` TEXT NOT NULL, `processingMethod` TEXT NOT NULL, `variety` TEXT NOT NULL, `altitude` TEXT NOT NULL, `notes` TEXT NOT NULL, `coffeeId` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `espresso_shot_history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `shotNumber` INTEGER NOT NULL, `totalMs` INTEGER NOT NULL, `firstDripMs` INTEGER, `doseGrams` TEXT NOT NULL, `targetYieldGrams` TEXT NOT NULL, `actualYieldGrams` TEXT NOT NULL, `grindSize` TEXT NOT NULL, `ratio` TEXT NOT NULL, `targetTimeSec` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `grinder` TEXT NOT NULL DEFAULT '', `coffeeKey` TEXT NOT NULL DEFAULT '', `coffeeName` TEXT NOT NULL DEFAULT '', `coffeeOrigin` TEXT NOT NULL DEFAULT '', `excludedFromLearning` INTEGER NOT NULL DEFAULT 0, `coffeeVariety` TEXT NOT NULL DEFAULT '', `coffeeProcess` TEXT NOT NULL DEFAULT '', `waterTemp` TEXT NOT NULL DEFAULT '', `waterPpm` TEXT NOT NULL DEFAULT '')")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `grinder_learning` (`grinderKey` TEXT NOT NULL, `grinderName` TEXT NOT NULL, `secondsPerGrindUnit` REAL, `sampleCount` INTEGER NOT NULL, `grindStep` REAL NOT NULL, `minGrind` REAL NOT NULL, `lastUpdated` INTEGER NOT NULL, `baseSecondsPerGrindUnit` REAL, `baseSampleCount` INTEGER NOT NULL, `activeSessionKey` TEXT NOT NULL, `activeSessionLastTimestamp` INTEGER NOT NULL, `linesBetweenWholeNumbers` INTEGER NOT NULL DEFAULT 3, `numbersPerTurn` INTEGER NOT NULL DEFAULT 20, `maxGrind` REAL NOT NULL DEFAULT 30.0, `directionOverride` TEXT NOT NULL DEFAULT '', `grinderType` TEXT NOT NULL DEFAULT 'Original', `grinderUpgrade` TEXT NOT NULL DEFAULT '', `zeroPointOffset` REAL NOT NULL DEFAULT 0.0, PRIMARY KEY(`grinderKey`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `knowledge_room_entries` (`id` TEXT NOT NULL, `userEmail` TEXT NOT NULL, `entryKey` TEXT NOT NULL, `sourceType` TEXT NOT NULL, `skillCategory` TEXT NOT NULL, `title` TEXT NOT NULL, `content` TEXT NOT NULL, `tags` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_knowledge_room_entries_userEmail` ON `knowledge_room_entries` (`userEmail`)")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_knowledge_room_entries_userEmail_entryKey` ON `knowledge_room_entries` (`userEmail`, `entryKey`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `user_token_accounts` (`userEmail` TEXT NOT NULL, `userUid` TEXT NOT NULL, `displayName` TEXT NOT NULL, `dailyTokenQuota` INTEGER NOT NULL, `todayDateKey` TEXT NOT NULL, `todayPromptTokens` INTEGER NOT NULL, `todayCompletionTokens` INTEGER NOT NULL, `todayTotalTokens` INTEGER NOT NULL, `lifetimePromptTokens` INTEGER NOT NULL, `lifetimeCompletionTokens` INTEGER NOT NULL, `lifetimeTotalTokens` INTEGER NOT NULL, `requestsToday` INTEGER NOT NULL, `lifetimeRequests` INTEGER NOT NULL, `lastScanAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`userEmail`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `user_grinders` (`grinderKey` TEXT NOT NULL, `name` TEXT NOT NULL, `stepSize` REAL NOT NULL, `totalWheelSteps` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `linesBetweenWholeNumbers` INTEGER NOT NULL DEFAULT 3, `minGrind` REAL NOT NULL DEFAULT 0.0, `maxGrind` REAL NOT NULL DEFAULT 30.0, `directionOverride` TEXT NOT NULL DEFAULT '', `grinderType` TEXT NOT NULL DEFAULT 'Original', `grinderUpgrade` TEXT NOT NULL DEFAULT '', `zeroPointOffset` REAL NOT NULL DEFAULT 0.0, PRIMARY KEY(`grinderKey`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `brew_shot_history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `brewNumber` INTEGER NOT NULL, `brewMethod` TEXT NOT NULL, `totalMs` INTEGER NOT NULL, `doseGrams` TEXT NOT NULL, `targetWaterMl` TEXT NOT NULL, `actualYieldMl` TEXT NOT NULL, `ratio` TEXT NOT NULL, `pourCount` INTEGER NOT NULL, `pourStagesJson` TEXT NOT NULL, `waterTemp` TEXT NOT NULL, `waterPpm` TEXT NOT NULL, `grinder` TEXT NOT NULL, `coffeeKey` TEXT NOT NULL, `coffeeName` TEXT NOT NULL, `coffeeOrigin` TEXT NOT NULL, `coffeeVariety` TEXT NOT NULL, `coffeeProcess` TEXT NOT NULL, `timestamp` INTEGER NOT NULL)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        helper.writableDatabase.close()
        helper.close()

        val db = Room.databaseBuilder(context, CoffeeDatabase::class.java, dbFile.absolutePath)
            .addMigrations(*CoffeeDatabaseMigrations.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val repo = CoffeeRepository(
                coffeeDao = db.coffeeDao(),
                roasterDao = db.roasterDao(),
                coroutineScope = repoScope,
                coffeeProcessDao = db.coffeeProcessDao(),
                shouldSeedWhenEmpty = { false }
            )
            repo.awaitInitialSeed()

            val initialNames = db.coffeeProcessDao().getAllProcesses().map { it.canonicalName }
            assertEquals(listOf("Anaerobic", "Honey", "Natural", "Washed"), initialNames)

            val added = repo.addProcess("thermal shock")
            assertEquals("Thermal Shock", added?.canonicalName)
            assertTrue(db.coffeeProcessDao().getAllProcesses().any { it.canonicalName == "Thermal Shock" })

            repo.deleteProcess("Honey")
            val afterDelete = db.coffeeProcessDao().getAllProcesses().map { it.canonicalName }
            assertFalse(afterDelete.contains("Honey"))
            assertEquals(listOf("Anaerobic", "Natural", "Thermal Shock", "Washed"), afterDelete)
        } finally {
            repoScope.cancel()
            db.close()
            dbFile.delete()
        }
    }

    @Test
    @Config(qualifiers = "w390dp-h780dp")
    fun reusableProcessSelectorAllowsSelectAddFromListAndDeleteInAddCoffeeModal() {
        var savedProcess = ""
        composeRule.setContent {
            CoffeeLogTheme {
                Box(modifier = Modifier.width(390.dp).height(760.dp)) {
                    AddCoffeeDialog(
                        roasters = emptyList(),
                        defaultRoaster = "All",
                        onDismiss = {},
                        onConfirm = { _, _, _, _, _, _, _, _, _ -> },
                        onAddNewRoaster = {},
                        onConfirmWithDetails = { _, _, _, _, _, _, proc, _, _, _ ->
                            savedProcess = proc
                        }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Verify Process and Variety "Select" buttons are inside their form fields (not in the label row)
        composeRule.onAllNodesWithTag("input_coffee_process_select_label").assertCountEquals(0)
        val processInputBounds = composeRule.onNodeWithTag("input_coffee_process").getUnclippedBoundsInRoot()
        val processSelectBounds = composeRule.onNodeWithTag("input_coffee_process_dropdown").getUnclippedBoundsInRoot()
        assertTrue(processSelectBounds.top >= processInputBounds.top - 12.dp)
        assertTrue(processSelectBounds.bottom <= processInputBounds.bottom + 12.dp)
        assertTrue(processSelectBounds.left >= processInputBounds.right)

        val varietyInputBounds = composeRule.onNodeWithTag("input_coffee_variety").getUnclippedBoundsInRoot()
        val varietySelectBounds = composeRule.onNodeWithTag("btn_open_variety_picker").getUnclippedBoundsInRoot()
        assertTrue(varietySelectBounds.top >= varietyInputBounds.top - 12.dp)
        assertTrue(varietySelectBounds.bottom <= varietyInputBounds.bottom + 12.dp)
        assertTrue(varietySelectBounds.left >= varietyInputBounds.right)

        // Open Process dropdown from Add Coffee modal
        composeRule.onNodeWithTag("input_coffee_process_dropdown").performClick()
        composeRule.waitForIdle()

        // Default 4 Room processes are displayed A-Z with fixed search bar above list
        composeRule.onNodeWithTag("input_coffee_process_search_bar").assertIsDisplayed()
        val anaerobicTop = composeRule.onNodeWithTag("process_option_anaerobic").getUnclippedBoundsInRoot().top
        val honeyTop = composeRule.onNodeWithTag("process_option_honey").getUnclippedBoundsInRoot().top
        val naturalTop = composeRule.onNodeWithTag("process_option_natural").getUnclippedBoundsInRoot().top
        val washedTop = composeRule.onNodeWithTag("process_option_washed").getUnclippedBoundsInRoot().top
        assertTrue(anaerobicTop < honeyTop && honeyTop < naturalTop && naturalTop < washedTop)

        // Delete Honey from the list
        composeRule.onNodeWithTag("btn_delete_process_honey").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("process_option_honey").assertCountEquals(0)

        // Type a new process in the search bar and add it directly from the list
        composeRule.onNodeWithTag("input_coffee_process_search").performTextReplacement("Thermal Shock")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("process_option_add").performClick()
        composeRule.waitForIdle()

        // Verify field was populated & reopening shows Thermal Shock persisted in the list
        composeRule.onNodeWithTag("input_coffee_process").assertTextContains("Thermal Shock")
        composeRule.onNodeWithTag("input_coffee_process_dropdown").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("process_option_thermal_shock").assertIsDisplayed()

        // Select Anaerobic and save Add Coffee form
        composeRule.onNodeWithTag("process_option_anaerobic").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("input_coffee_name").performTextReplacement("Finca Test")
        composeRule.onNodeWithTag("btn_save_new_coffee").performClick()
        composeRule.waitForIdle()

        assertEquals("Anaerobic", savedProcess)
    }

    @Test
    fun editShotAndBaristaQaModalsRenderReusableProcessSelectorDropdown() {
        val sampleShot = EspressoShotRecord(
            shotNumber = 1,
            totalMs = 28000L,
            doseGrams = "18",
            yieldGrams = "36",
            targetYieldGrams = "36",
            grindSize = "4.0",
            ratio = "1:2.0",
            targetTimeSec = "28",
            coffeeProcess = "Washed"
        )
        var savedShotProcess = ""
        composeRule.setContent {
            CoffeeLogTheme {
                EditEspressoShotDialog(
                    shot = sampleShot,
                    onSave = { savedShotProcess = it.coffeeProcess },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("input_edit_shot_process_dropdown").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("process_option_natural").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_edit_shot_save").performClick()
        composeRule.waitForIdle()
        assertEquals("Natural", savedShotProcess)
    }

    @Test
    fun baristaQaModalAndStandaloneProcessSelectorShareProcessList() {
        var valueState by mutableStateOf("Washed")
        var showQaModal by mutableStateOf(true)
        composeRule.setContent {
            CoffeeLogTheme {
                ProcessSelectorField(
                    value = valueState,
                    onValueChange = { valueState = it },
                    fieldTestTag = "standalone_process"
                )
                if (showQaModal) {
                    BaristaQaRoomDialog(
                        onSelectPrompt = {},
                        onDismiss = { showQaModal = false }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Open specific-coffee preset in Barista Q&A Room and verify ProcessSelectorField is present
        composeRule.onNodeWithTag("btn_qa_preset_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_qa_bean_process").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("input_qa_bean_process_dropdown").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Add "Carbonic" inside Barista Q&A Room modal, close it, and verify standalone modal shares it
        composeRule.onNodeWithTag("input_qa_bean_process_search").performTextReplacement("Carbonic")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("process_option_add").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_qa_bean_process").assertTextContains("Carbonic")

        composeRule.onNodeWithTag("btn_close_barista_qa").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("standalone_process_dropdown").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("process_option_carbonic").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals("Carbonic", valueState)
    }

    @Test
    fun stopwatchAndLensModalsRenderReusableProcessSelector() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var stopwatchInfoProcess by mutableStateOf("")
        var stopwatchNewCoffeeProcess by mutableStateOf("")
        var lensParsed by mutableStateOf(ParsedLensResult())

        composeRule.setContent {
            CoffeeLogTheme {
                Column(
                    modifier = Modifier
                        .width(360.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    CompactStopwatchCoffeeInfoBlock(
                        origin = "Ethiopia",
                        variety = "",
                        process = stopwatchInfoProcess,
                        coffeeName = "",
                        expanded = true,
                        onToggleExpanded = {},
                        onOriginChange = {},
                        onVarietyChange = {},
                        onProcessChange = { stopwatchInfoProcess = it },
                        onCoffeeNameChange = {},
                        onOpenPickCoffee = {}
                    )
                    StopwatchNewCoffeeForm(
                        isEspressoMode = true,
                        brewDisplayName = "Espresso",
                        roaster = "",
                        coffeeName = "",
                        originCountry = "",
                        process = stopwatchNewCoffeeProcess,
                        grinder = "",
                        machine = "",
                        matchedExistingCoffee = null,
                        onRoasterChange = {},
                        onCoffeeNameChange = {},
                        onOriginChange = {},
                        onProcessChange = { stopwatchNewCoffeeProcess = it },
                        onGrinderChange = {},
                        onMachineChange = {}
                    )
                    LensBeanDetailsSection(
                        context = context,
                        parsedResult = lensParsed,
                        onUpdateParsed = { transform -> lensParsed = transform(lensParsed) }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("input_stopwatch_espresso_process_dropdown").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("process_option_washed").performClick()
        composeRule.waitForIdle()
        assertEquals("Washed", stopwatchInfoProcess)

        composeRule.onNodeWithTag("input_stopwatch_new_coffee_process_dropdown").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("process_option_honey").performClick()
        composeRule.waitForIdle()
        assertEquals("Honey", stopwatchNewCoffeeProcess)

        composeRule.onNodeWithTag("input_lens_process_dropdown").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("process_option_natural").performClick()
        composeRule.waitForIdle()
        assertEquals("Natural", lensParsed.process)
    }
}
