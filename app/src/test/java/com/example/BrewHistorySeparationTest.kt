package com.example

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CoffeeDatabase
import com.example.data.local.CoffeeDatabaseMigrations
import com.example.data.local.entity.BrewPourStageRecord
import com.example.ui.BrewShotRecord
import com.example.ui.BrewStopwatchMode
import com.example.ui.BrewStopwatchState
import com.example.ui.CoffeeViewModel
import com.example.ui.EspressoShotRecord
import com.example.ui.StopwatchBrewType
import com.example.ui.dialogs.BrewStopwatchDialog
import com.example.ui.theme.CoffeeLogTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BrewHistorySeparationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun testRoomMigration24To25CreatesBrewShotHistoryAndPreservesEspressoHistory() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_24_25_test_${System.nanoTime()}.db"
        context.deleteDatabase(dbName)

        val callback = object : SupportSQLiteOpenHelper.Callback(24) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `espresso_shot_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `shotNumber` INTEGER NOT NULL,
                        `totalMs` INTEGER NOT NULL,
                        `firstDripMs` INTEGER,
                        `doseGrams` TEXT NOT NULL,
                        `yieldGrams` TEXT NOT NULL,
                        `grindSize` TEXT NOT NULL,
                        `targetYieldGrams` TEXT NOT NULL,
                        `ratio` TEXT NOT NULL,
                        `targetTimeSec` TEXT NOT NULL,
                        `waterPpm` TEXT NOT NULL,
                        `grinder` TEXT NOT NULL,
                        `coffeeKey` TEXT NOT NULL,
                        `coffeeName` TEXT NOT NULL,
                        `coffeeOrigin` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `excludedFromLearning` INTEGER NOT NULL,
                        `coffeeVariety` TEXT NOT NULL,
                        `coffeeProcess` TEXT NOT NULL,
                        `waterTemp` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build()
        )
        try {
            val db = helper.writableDatabase
            db.execSQL(
                """
                INSERT INTO `espresso_shot_history` (
                    `shotNumber`, `totalMs`, `firstDripMs`, `doseGrams`, `yieldGrams`, `grindSize`,
                    `targetYieldGrams`, `ratio`, `targetTimeSec`, `waterPpm`, `grinder`,
                    `coffeeKey`, `coffeeName`, `coffeeOrigin`, `timestamp`,
                    `excludedFromLearning`, `coffeeVariety`, `coffeeProcess`, `waterTemp`
                ) VALUES (1, 29000, 4500, '18', '36', '2.5', '36', '1 : 2.0', '29', '', 'Niche Zero',
                    'c1', 'Ethiopia Guji', 'Ethiopia', 1700000000000, 0, 'Heirloom', 'Washed', '93°C')
                """.trimIndent()
            )

            CoffeeDatabaseMigrations.MIGRATION_24_25.migrate(db)

            db.query("SELECT COUNT(*) FROM `brew_shot_history`").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(0, c.getInt(0))
            }
            db.execSQL(
                """
                INSERT INTO `brew_shot_history` (
                    `brewNumber`, `brewMethod`, `totalMs`, `doseGrams`, `targetWaterMl`, `actualYieldMl`,
                    `ratio`, `pourCount`, `pourStagesJson`, `waterTemp`, `waterPpm`, `grinder`,
                    `coffeeKey`, `coffeeName`, `coffeeOrigin`, `coffeeVariety`, `coffeeProcess`, `timestamp`
                ) VALUES (1, 'V60', 165000, '15', '250', '235', '1 : 15.7', 3, '[]', '93°C', '80', 'Comandante',
                    'c2', 'Kenya AA', 'Kenya', 'SL28', 'Washed', 1700000050000)
                """.trimIndent()
            )
            db.query("SELECT brewMethod, pourCount FROM `brew_shot_history`").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("V60", c.getString(0))
                assertEquals(3, c.getInt(1))
            }
            db.query("SELECT coffeeName, grinder FROM `espresso_shot_history`").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Ethiopia Guji", c.getString(0))
                assertEquals("Niche Zero", c.getString(1))
            }
        } finally {
            helper.close()
            SQLiteDatabase.deleteDatabase(context.getDatabasePath(dbName))
        }
    }

    @Test
    fun testRecordingBrewDoesNotPolluteEspressoHistoryAndViceVersa() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = CoffeeViewModel(app)
        vm.clearBrewShotHistory()
        vm.clearEspressoShotHistory()
        runBlocking {
            withTimeout(5_000) {
                while (vm.stopwatchState.value.brewHistory.isNotEmpty() || vm.stopwatchState.value.shotHistory.isNotEmpty()) {
                    ShadowLooper.idleMainLooper()
                    delay(20)
                }
            }
        }

        // 1. Record V60 brew
        vm.setStopwatchBrewType(StopwatchBrewType.V60)
        vm.updateStopwatchDose("15")
        vm.updatePreparedPourWaterMl(1, "50")
        vm.updatePreparedPourWaterMl(2, "100")
        vm.updatePreparedPourWaterMl(3, "100")
        vm.updateStopwatchEspressoOrigin("Kenya Nyeri")
        vm.updateStopwatchEspressoCoffeeName("Karindundu AA")
        vm.setStopwatchElapsedForTest(165_000L)
        vm.recordBrewShot()

        // 2. Record Snap brew
        vm.setStopwatchBrewType(StopwatchBrewType.SNAP)
        vm.updatePreparedPourSnapCount(1, 2)
        vm.updatePreparedPourWaitSec(1, 35)
        vm.setStopwatchElapsedForTest(180_000L)
        vm.recordBrewShot()

        // 3. Record Espresso shot
        vm.setStopwatchBrewType(StopwatchBrewType.ESPRESSO)
        vm.updateStopwatchDose("18")
        vm.updateStopwatchYieldGrams("36")
        vm.updateStopwatchGrindSize("2.5")
        vm.setStopwatchElapsedForTest(29_000L)
        vm.recordEspressoShot()

        runBlocking {
            withTimeout(5_000) {
                while (vm.stopwatchState.value.brewHistory.size < 2 || vm.stopwatchState.value.shotHistory.isEmpty()) {
                    ShadowLooper.idleMainLooper()
                    delay(20)
                }
            }
        }

        val state = vm.stopwatchState.value
        assertEquals(2, state.brewHistory.size)
        assertEquals(2, state.brewShots.size)
        assertEquals(1, state.shotHistory.size)
        assertEquals(1, state.espressoShots.size)
        assertTrue(state.brewHistory.any { it.brewMethod == "V60" })
        assertTrue(state.brewHistory.any { it.brewMethod == "Snap" })

        // Clearing brew history leaves espresso shot history intact
        vm.clearBrewShotHistory()
        runBlocking {
            withTimeout(5_000) {
                while (vm.stopwatchState.value.brewHistory.isNotEmpty()) {
                    ShadowLooper.idleMainLooper()
                    delay(20)
                }
            }
        }
        assertEquals(0, vm.stopwatchState.value.brewHistory.size)
        assertEquals(0, vm.stopwatchState.value.brewShots.size)
        assertEquals(1, vm.stopwatchState.value.shotHistory.size)
        assertEquals(1, vm.stopwatchState.value.espressoShots.size)

        // Record another brew, then clear espresso shot history -> brew history stays intact
        vm.setStopwatchBrewType(StopwatchBrewType.CHEMEX)
        vm.setStopwatchElapsedForTest(210_000L)
        vm.recordBrewShot()
        runBlocking {
            withTimeout(5_000) {
                while (vm.stopwatchState.value.brewHistory.isEmpty()) {
                    ShadowLooper.idleMainLooper()
                    delay(20)
                }
            }
        }
        vm.clearEspressoShotHistory()
        runBlocking {
            withTimeout(5_000) {
                while (vm.stopwatchState.value.shotHistory.isNotEmpty()) {
                    ShadowLooper.idleMainLooper()
                    delay(20)
                }
            }
        }
        assertEquals(0, vm.stopwatchState.value.shotHistory.size)
        assertEquals(1, vm.stopwatchState.value.brewHistory.size)
        assertEquals("Chemex", vm.stopwatchState.value.brewHistory.first().brewMethod)
    }

    @Test
    fun testLoadStopwatchFromBrewHistoryRestoresMethodPoursSnapsWaitAndCoffee() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = CoffeeViewModel(app)
        vm.setStopwatchBrewType(StopwatchBrewType.ESPRESSO)

        val savedBrew = BrewShotRecord(
            brewNumber = 4,
            brewMethod = "Snap",
            totalMs = 192_000L,
            doseGrams = "16.5",
            targetWaterMl = "260",
            actualYieldMl = "245",
            ratio = "1 : 14.8",
            pourCount = 3,
            pourStages = listOf(
                BrewPourStageRecord(stepNumber = 1, label = "Bloom", waterMl = "60", timeSec = 40, snaps = 2, waitSec = 30),
                BrewPourStageRecord(stepNumber = 2, label = "Pour 2", waterMl = "100", timeSec = 75, snaps = 3, waitSec = 15),
                BrewPourStageRecord(stepNumber = 3, label = "Pour 3", waterMl = "100", timeSec = 77, snaps = 1, waitSec = 0)
            ),
            waterTemp = "92°C",
            waterPpm = "85",
            grinder = "Comandante C40",
            coffeeKey = "c_palma",
            coffeeName = "Finca La Palma",
            coffeeOrigin = "Colombia Huila",
            coffeeVariety = "Pink Bourbon",
            coffeeProcess = "Natural",
            timestamp = 1700000100000L,
            id = 42L
        )

        vm.loadStopwatchFromBrewHistory(savedBrew)
        val loaded = vm.stopwatchState.value

        assertEquals(BrewStopwatchMode.POUR_OVER, loaded.mode)
        assertEquals(StopwatchBrewType.SNAP, loaded.brewType)
        assertFalse(loaded.isRunning)
        assertEquals(192_000L, loaded.elapsedMs)
        assertEquals(3, loaded.pourCount)
        assertEquals(3, loaded.preparedPours.size)
        assertEquals("60", loaded.preparedPours[0].targetWaterMl)
        assertEquals(40_000L, loaded.preparedPours[0].elapsedMs)
        assertEquals(2, loaded.preparedPours[0].snapCount)
        assertEquals(30, loaded.preparedPours[0].waitSec)
        assertEquals(3, loaded.preparedPours[1].snapCount)
        assertEquals(15, loaded.preparedPours[1].waitSec)
        assertEquals(3, loaded.pourSplits.size)
        assertEquals("16.5", loaded.doseGrams)
        assertEquals("260", loaded.targetWaterGrams)
        assertEquals("245", loaded.brewActualYieldMl)
        assertEquals("85", loaded.waterPpm)
        assertEquals("Comandante C40", loaded.activeGrinder)
        assertEquals("Finca La Palma", loaded.activeCoffeeName)
        assertEquals("Colombia Huila", loaded.espressoOrigin)
        assertEquals("Pink Bourbon", loaded.espressoVariety)
        assertEquals("Natural", loaded.espressoProcess)
    }

    @Test
    fun testTimerAddFromHistoryOpensSeparateDialogsInBrewAndEspressoModes() {
        val sampleBrews = listOf(
            BrewShotRecord(
                id = 1L,
                brewNumber = 2,
                brewMethod = "Snap",
                totalMs = 180_000L,
                doseGrams = "15",
                targetWaterMl = "250",
                actualYieldMl = "238",
                pourCount = 3,
                pourStages = listOf(
                    BrewPourStageRecord(1, "Bloom", "50", 35, snaps = 2, waitSec = 30),
                    BrewPourStageRecord(2, "Pour 2", "100", 70, snaps = 2, waitSec = 0),
                    BrewPourStageRecord(3, "Pour 3", "100", 75, snaps = 1, waitSec = 0)
                ),
                coffeeName = "Kenya AA",
                coffeeOrigin = "Kenya"
            ),
            BrewShotRecord(
                id = 2L,
                brewNumber = 1,
                brewMethod = "V60",
                totalMs = 155_000L,
                doseGrams = "15",
                targetWaterMl = "250",
                pourCount = 3,
                coffeeName = "Worka Sakaro",
                coffeeOrigin = "Ethiopia"
            )
        )
        val sampleShots = listOf(
            EspressoShotRecord(
                id = 10L,
                shotNumber = 1,
                totalMs = 29_000L,
                doseGrams = "18",
                yieldGrams = "36",
                grindSize = "2.5",
                coffeeName = "Bugisu",
                coffeeOrigin = "Uganda"
            )
        )

        composeRule.setContent {
            var state by remember {
                mutableStateOf(
                    BrewStopwatchState(
                        mode = BrewStopwatchMode.POUR_OVER,
                        brewType = StopwatchBrewType.V60,
                        elapsedMs = 150_000L,
                        brewHistory = sampleBrews,
                        shotHistory = sampleShots
                    )
                )
            }
            CoffeeLogTheme(darkTheme = true) {
                BrewStopwatchDialog(
                    state = state,
                    allCoffees = emptyList(),
                    onToggleRunning = {},
                    onReset = {},
                    onSelectMode = { mode ->
                        state = state.copy(
                            mode = mode,
                            brewType = if (mode == BrewStopwatchMode.ESPRESSO) StopwatchBrewType.ESPRESSO else StopwatchBrewType.V60
                        )
                    },
                    onSelectBrewType = { type ->
                        state = state.copy(
                            brewType = type,
                            mode = if (type.isEspresso) BrewStopwatchMode.ESPRESSO else BrewStopwatchMode.POUR_OVER
                        )
                    },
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

        // 1. Brew tab -> Add from history opens Brew History Picker with ONLY brews (2/200)
        composeRule.onNodeWithTag("btn_toggle_stopwatch_save_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_add_from_history").performScrollTo().assertTextContains("2/200", substring = true)
        composeRule.onNodeWithTag("btn_add_from_history").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dialog_brew_history_picker").assertIsDisplayed()
        composeRule.onNodeWithTag("dialog_shot_history_picker").assertDoesNotExist()
        composeRule.onNodeWithText("Add from Brew History").assertIsDisplayed()
        composeRule.onNodeWithTag("brew_history_item_0").assertIsDisplayed()
        composeRule.onNodeWithTag("brew_history_item_1").assertIsDisplayed()
        composeRule.onNodeWithTag("shot_history_item_0").assertDoesNotExist()

        composeRule.onNodeWithTag("btn_close_brew_history_picker").performClick()
        composeRule.waitForIdle()

        // 2. Switch to Espresso tab -> Add from history opens Shot History Picker with ONLY espresso shots (1/200)
        composeRule.onNodeWithTag("tab_stopwatch_espresso").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_toggle_stopwatch_save_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_add_from_history").performScrollTo().assertTextContains("1/200", substring = true)
        composeRule.onNodeWithTag("btn_add_from_history").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dialog_shot_history_picker").assertIsDisplayed()
        composeRule.onNodeWithTag("dialog_brew_history_picker").assertDoesNotExist()
        composeRule.onNodeWithText("Add from Shot History").assertIsDisplayed()
        composeRule.onNodeWithTag("shot_history_item_0").assertIsDisplayed()
        composeRule.onNodeWithTag("brew_history_item_0").assertDoesNotExist()
    }
}
