package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.espresso.ConfidenceLevel
import com.example.data.espresso.GrindDirection
import com.example.data.espresso.GrindTimeLearner
import com.example.data.espresso.LearnedGrinderProfile
import com.example.data.espresso.LearnerShot
import com.example.data.local.CoffeeDatabase
import com.example.data.local.entity.toDomain
import com.example.data.local.entity.toEntity
import com.example.ui.BrewStopwatchMode
import com.example.ui.BrewStopwatchState
import com.example.ui.CoffeeViewModel
import com.example.ui.EspressoShotRecord
import com.example.ui.StopwatchBrewType
import com.example.ui.dialogs.DefaultEquipmentDialog
import com.example.ui.dialogs.StopwatchEspressoAdviceCard
import com.example.ui.dialogs.buildEspressoShotSessionExportText
import com.example.ui.dialogs.buildStopwatchSummaryText
import com.example.ui.evaluateEspressoDialIn
import com.example.ui.theme.CoffeeLogTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GrindTimeLearnerTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun testNegativeSlopeGrinderSuggestsFinerFor29sTarget() {
        val shots = listOf(
            LearnerShot(grindSetting = 3.25, timeSec = 22.0, doseGrams = 18.0, timestamp = 1_000L, coffeeKey = "c1", grinder = "Niche Zero"),
            LearnerShot(grindSetting = 3.00, timeSec = 24.5, doseGrams = 18.0, timestamp = 2_000L, coffeeKey = "c1", grinder = "Niche Zero"),
            LearnerShot(grindSetting = 2.75, timeSec = 27.0, doseGrams = 18.0, timestamp = 3_000L, coffeeKey = "c1", grinder = "Niche Zero")
        )
        val est = GrindTimeLearner.computeSessionSlope(shots, targetCoffeeKey = "c1", targetGrinder = "Niche Zero")
        assertNotNull(est)
        assertEquals(-10.0, est!!.slopeSecondsPerUnit, 0.2)
        assertEquals(3, est.sampleCount)
        assertEquals(ConfidenceLevel.MEDIUM, est.confidence)

        val profile = LearnedGrinderProfile(
            grinderKey = "niche zero",
            grinderName = "Niche Zero",
            secondsPerGrindUnit = est.slopeSecondsPerUnit,
            sampleCount = est.sampleCount,
            lastUpdated = 3_000L,
            grindStep = est.observedGrindStep
        )
        val suggestion = GrindTimeLearner.suggestGrindAdjustment(
            measuredTimeSec = 22.0,
            targetTimeSec = 29.0,
            currentGrind = 3.25,
            profile = profile
        )
        assertNotNull(suggestion)
        assertFalse(suggestion!!.targetMet)
        assertEquals(GrindDirection.FINER, suggestion.direction)
        assertEquals(2.55, suggestion.suggestedGrind, 0.01)
        assertTrue(suggestion.summaryText.contains("finer"))
        assertTrue(suggestion.summaryText.contains("2.55"))
        assertTrue(suggestion.slopeDisplayText.contains("1 s per 0.1"))
        assertTrue(suggestion.confidenceText.contains("medium"))
    }

    @Test
    fun testPositiveSlopeGrinderNeverAssumesDirection() {
        // Grinder where larger number = finer (positive slope +10 s per 1.0 grind)
        val shots = listOf(
            LearnerShot(grindSetting = 1.0, timeSec = 22.0, doseGrams = 18.0, timestamp = 1_000L, coffeeKey = "c1", grinder = "Custom Grinder"),
            LearnerShot(grindSetting = 1.25, timeSec = 24.5, doseGrams = 18.0, timestamp = 2_000L, coffeeKey = "c1", grinder = "Custom Grinder"),
            LearnerShot(grindSetting = 1.5, timeSec = 27.0, doseGrams = 18.0, timestamp = 3_000L, coffeeKey = "c1", grinder = "Custom Grinder")
        )
        val est = GrindTimeLearner.computeSessionSlope(shots, targetCoffeeKey = "c1", targetGrinder = "Custom Grinder")
        assertNotNull(est)
        assertEquals(10.0, est!!.slopeSecondsPerUnit, 0.2)

        val profile = LearnedGrinderProfile(
            grinderKey = "custom grinder",
            grinderName = "Custom Grinder",
            secondsPerGrindUnit = est.slopeSecondsPerUnit,
            sampleCount = est.sampleCount,
            lastUpdated = 3_000L
        )
        val suggestion = GrindTimeLearner.suggestGrindAdjustment(
            measuredTimeSec = 22.0,
            targetTimeSec = 29.0,
            currentGrind = 1.0,
            profile = profile
        )
        assertNotNull(suggestion)
        assertEquals(GrindDirection.FINER, suggestion!!.direction)
        // Going finer increases number to 1.7
        assertEquals(1.7, suggestion.suggestedGrind, 0.01)
    }

    @Test
    fun testWorksWithTwoShotsAndRejectsOneShot() {
        val oneShot = listOf(
            LearnerShot(grindSetting = 3.0, timeSec = 25.0, doseGrams = 18.0, timestamp = 1_000L, coffeeKey = "c1", grinder = "DF64")
        )
        assertNull(GrindTimeLearner.computeSessionSlope(oneShot, targetCoffeeKey = "c1", targetGrinder = "DF64"))

        val twoShots = listOf(
            LearnerShot(grindSetting = 3.0, timeSec = 24.0, doseGrams = 18.0, timestamp = 1_000L, coffeeKey = "c1", grinder = "DF64"),
            LearnerShot(grindSetting = 2.8, timeSec = 28.0, doseGrams = 18.0, timestamp = 2_000L, coffeeKey = "c1", grinder = "DF64")
        )
        val est = GrindTimeLearner.computeSessionSlope(twoShots, targetCoffeeKey = "c1", targetGrinder = "DF64")
        assertNotNull(est)
        assertEquals(-20.0, est!!.slopeSecondsPerUnit, 0.2)
        assertEquals(ConfidenceLevel.LOW, est.confidence)
    }

    @Test
    fun testFiltersInvalidTimesNonNumericGrindsSmallStepsAndDoseOutliers() {
        val shots = listOf(
            // Valid pair: 3.0 -> 24s, 2.8 -> 28s (slope -20)
            LearnerShot(grindSetting = 3.0, timeSec = 24.0, doseGrams = 18.0, timestamp = 1_000L, coffeeKey = "c1", grinder = "G"),
            LearnerShot(grindSetting = 2.8, timeSec = 28.0, doseGrams = 18.0, timestamp = 2_000L, coffeeKey = "c1", grinder = "G"),
            // Invalid time < 10s
            LearnerShot(grindSetting = 4.0, timeSec = 8.0, doseGrams = 18.0, timestamp = 3_000L, coffeeKey = "c1", grinder = "G"),
            // Invalid time > 60s
            LearnerShot(grindSetting = 1.5, timeSec = 65.0, doseGrams = 18.0, timestamp = 4_000L, coffeeKey = "c1", grinder = "G"),
            // Dose differs > 1g from median 18.0g
            LearnerShot(grindSetting = 2.4, timeSec = 42.0, doseGrams = 20.5, timestamp = 5_000L, coffeeKey = "c1", grinder = "G"),
            // Null / non-numeric grind
            LearnerShot(grindSetting = null, timeSec = 30.0, doseGrams = 18.0, timestamp = 6_000L, coffeeKey = "c1", grinder = "G")
        )
        val filtered = GrindTimeLearner.filterSessionShots(shots)
        assertEquals(2, filtered.size)

        val est = GrindTimeLearner.computeSessionSlope(shots, targetCoffeeKey = "c1", targetGrinder = "G")
        assertNotNull(est)
        assertEquals(-20.0, est!!.slopeSecondsPerUnit, 0.2)

        // Pair with |Δgrind| < 0.05 is ignored
        val tinyStep = listOf(
            LearnerShot(grindSetting = 3.00, timeSec = 24.0, doseGrams = 18.0, timestamp = 1_000L, coffeeKey = "c1", grinder = "G"),
            LearnerShot(grindSetting = 3.02, timeSec = 27.0, doseGrams = 18.0, timestamp = 2_000L, coffeeKey = "c1", grinder = "G")
        )
        assertNull(GrindTimeLearner.computeSessionSlope(tinyStep, targetCoffeeKey = "c1", targetGrinder = "G"))
    }

    @Test
    fun testMedianResistsSingleOutlierAndRejectsInconsistentSlopes() {
        // 5 good shots (~ -10 s/unit) + 1 channeled outlier
        val resilientShots = listOf(
            LearnerShot(grindSetting = 3.2, timeSec = 22.0, doseGrams = 18.0, timestamp = 1_000L, coffeeKey = "c1", grinder = "G"),
            LearnerShot(grindSetting = 3.0, timeSec = 24.0, doseGrams = 18.0, timestamp = 2_000L, coffeeKey = "c1", grinder = "G"),
            LearnerShot(grindSetting = 2.8, timeSec = 26.0, doseGrams = 18.0, timestamp = 3_000L, coffeeKey = "c1", grinder = "G"),
            LearnerShot(grindSetting = 2.6, timeSec = 28.0, doseGrams = 18.0, timestamp = 4_000L, coffeeKey = "c1", grinder = "G"),
            LearnerShot(grindSetting = 2.4, timeSec = 30.0, doseGrams = 18.0, timestamp = 5_000L, coffeeKey = "c1", grinder = "G"),
            LearnerShot(grindSetting = 2.5, timeSec = 14.0, doseGrams = 18.0, timestamp = 6_000L, coffeeKey = "c1", grinder = "G")
        )
        val est = GrindTimeLearner.computeSessionSlope(resilientShots, targetCoffeeKey = "c1", targetGrinder = "G")
        assertNotNull(est)
        assertTrue(abs(est!!.slopeSecondsPerUnit - (-10.0)) <= 2.5)
        assertEquals(ConfidenceLevel.GOOD, est.confidence)

        // Inconsistent contradicting slopes in a small sample
        val inconsistent = listOf(
            LearnerShot(grindSetting = 3.0, timeSec = 22.0, doseGrams = 18.0, timestamp = 1_000L, coffeeKey = "c1", grinder = "G"),
            LearnerShot(grindSetting = 2.5, timeSec = 30.0, doseGrams = 18.0, timestamp = 2_000L, coffeeKey = "c1", grinder = "G"),
            LearnerShot(grindSetting = 2.75, timeSec = 42.0, doseGrams = 18.0, timestamp = 3_000L, coffeeKey = "c1", grinder = "G")
        )
        assertNull(GrindTimeLearner.computeSessionSlope(inconsistent, targetCoffeeKey = "c1", targetGrinder = "G"))
    }

    @Test
    fun testCapsSingleSuggestionAndRespectsMinimumAndBlending() {
        val profile = LearnedGrinderProfile(
            grinderKey = "g",
            grinderName = "G",
            secondsPerGrindUnit = -10.0,
            sampleCount = 5,
            lastUpdated = 1_000L,
            grindStep = 0.05,
            minGrind = 0.0
        )
        // Raw needed change = (29 - 12) / -10 = -1.7, capped to -1.0 -> suggested = 0.4 - 1.0 = -0.6 -> clamped to 0.0
        val minClamped = GrindTimeLearner.suggestGrindAdjustment(
            measuredTimeSec = 12.0,
            targetTimeSec = 29.0,
            currentGrind = 0.4,
            profile = profile
        )
        assertNotNull(minClamped)
        assertEquals(0.0, minClamped!!.suggestedGrind, 0.0001)

        // Normal cap check: 3.5 @ 12s -> -1.0 -> 2.5
        val capped = GrindTimeLearner.suggestGrindAdjustment(
            measuredTimeSec = 12.0,
            targetTimeSec = 29.0,
            currentGrind = 3.5,
            profile = profile
        )
        assertNotNull(capped)
        assertEquals(2.5, capped!!.suggestedGrind, 0.0001)

        // Blending preserves capped old weight when a new session arrives after history clear
        val oldCleared = GrindTimeLearner.promoteBaseOnHistoryCleared(
            profile.copy(sampleCount = 12)
        )
        val newSessionShots = listOf(
            LearnerShot(grindSetting = 3.0, timeSec = 24.0, doseGrams = 18.0, timestamp = 10_000L, coffeeKey = "c2", grinder = "G"),
            LearnerShot(grindSetting = 2.5, timeSec = 31.0, doseGrams = 18.0, timestamp = 11_000L, coffeeKey = "c2", grinder = "G") // slope -14.0, 2 shots
        )
        val blended = GrindTimeLearner.learnFromHistory(
            existingProfile = oldCleared,
            historyShots = newSessionShots,
            defaultGrinder = "G",
            targetCoffeeKey = "c2",
            targetGrinder = "G",
            nowMs = 12_000L
        )
        assertNotNull(blended)
        // oldWeight capped at 6 * -10.0 + 2 * -14.0 = -88 / 8 = -11.0
        assertEquals(-11.0, blended!!.secondsPerGrindUnit!!, 0.05)
        assertEquals(14, blended.sampleCount)
        assertEquals("Learned: ≈ 1.1 s per 0.1 (14 shots)", GrindTimeLearner.formatLearnedSummaryLine(blended))
    }

    @Test
    fun testRealSessionTwoShotsExactCalculationsAndCopyExportConsistency() {
        val shot1 = EspressoShotRecord(
            id = 1L,
            shotNumber = 1,
            totalMs = 40_400L,
            firstDripMs = 3_700L,
            doseGrams = "18.2",
            yieldGrams = "40",
            grindSize = "6.25",
            targetYieldGrams = "40",
            ratio = "1 : 2.2",
            targetTimeSec = "28",
            waterPpm = "110",
            grinder = "Lagom",
            coffeeKey = "kenya-aa",
            coffeeName = "Kenya AA",
            timestamp = 1_700_000_000_000L
        )
        val shot2 = EspressoShotRecord(
            id = 2L,
            shotNumber = 2,
            totalMs = 29_400L,
            firstDripMs = 3_500L,
            doseGrams = "18.2",
            yieldGrams = "40",
            grindSize = "6.75",
            targetYieldGrams = "40",
            ratio = "1 : 2.2",
            targetTimeSec = "28",
            waterPpm = "110",
            grinder = "Lagom",
            coffeeKey = "kenya-aa",
            coffeeName = "Kenya AA",
            timestamp = 1_700_000_060_000L
        )

        val state = BrewStopwatchState(
            mode = BrewStopwatchMode.ESPRESSO,
            brewType = StopwatchBrewType.ESPRESSO,
            isRunning = false,
            elapsedMs = 29_400L,
            espressoFirstDripMs = 3_500L,
            doseGrams = "18.2",
            espressoYieldGrams = "40",
            espressoActualYieldGrams = "40",
            espressoTargetTimeSec = "28",
            espressoGrindSize = "6.75",
            waterPpm = "110",
            activeGrinder = "Lagom",
            activeCoffeeKey = "kenya-aa",
            espressoShots = listOf(shot2, shot1)
        )

        val learnedProfile = GrindTimeLearner.learnFromHistory(
            existingProfile = null,
            historyShots = listOf(
                LearnerShot(6.25, 40.4, 18.2, 40.0, 28.0, shot1.timestamp, "kenya-aa", "Lagom"),
                LearnerShot(6.75, 29.4, 18.2, 40.0, 28.0, shot2.timestamp, "kenya-aa", "Lagom")
            ),
            defaultGrinder = "Lagom",
            targetCoffeeKey = "kenya-aa",
            targetGrinder = "Lagom",
            nowMs = 1_700_000_060_000L
        )
        assertNotNull(learnedProfile)
        assertEquals(-22.0, learnedProfile!!.secondsPerGrindUnit!!, 0.05)
        assertEquals("Learned: ≈ 2.2 s per 0.1 (2 shots)", GrindTimeLearner.formatLearnedSummaryLine(learnedProfile))

        // KPI evaluation respects existing 2.0s tolerance -> target met at 29.4s vs 28s
        val eval = evaluateEspressoDialIn(state, learnedProfile)
        assertNotNull(eval)
        assertTrue(eval!!.isOnTarget)
        assertEquals("Target met, keep grind at 6.75", eval.grindSuggestion?.summaryText)
        assertEquals("Confidence: low (2 shots)", eval.grindSuggestion?.confidenceText)

        // Copy Log and Export Text unify Pre-infusion wording and include suggestion (~0.06 -> 6.8)
        val copyText = buildStopwatchSummaryText(state, learnedProfile)
        assertFalse(copyText.contains("First drip"))
        assertFalse(copyText.contains(" · Pre "))
        assertTrue(copyText.contains("Pre-infusion 3.5s"))
        assertTrue(copyText.contains("Suggestion: coarser by ~0.06 → 6.8 (≈ 2.2 s per 0.1)"))

        val exportText = buildEspressoShotSessionExportText(state, preferredGrinder = "Lagom", learnedProfile = learnedProfile)
        assertTrue(exportText.contains("Avg Pre-infusion: 3.6s"))
        assertTrue(exportText.contains("Pre-infusion 3.7s"))
        assertTrue(exportText.contains("Pre-infusion 3.5s"))
        assertTrue(exportText.contains("Suggestion: coarser by ~0.06 → 6.8 (≈ 2.2 s per 0.1)"))
    }

    @Test
    fun testRoomMigration15To16CreatesGrinderLearningAndPreservesHistory() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_15_16_test.db"
        context.deleteDatabase(dbName)

        val v15Helper = FrameworkSQLiteOpenHelperFactory().create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(15) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `coffees` (
                                `id` TEXT NOT NULL, `roaster` TEXT NOT NULL, `name` TEXT NOT NULL,
                                `originCountry` TEXT NOT NULL, `originZone` TEXT NOT NULL, `farm` TEXT NOT NULL,
                                `altitude` TEXT NOT NULL, `origin` TEXT NOT NULL, `process` TEXT NOT NULL,
                                `variety` TEXT NOT NULL, `notes` TEXT NOT NULL, `digitalPassportUrl` TEXT NOT NULL,
                                `roastLevel` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL,
                                PRIMARY KEY(`id`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `recipes` (
                                `id` TEXT NOT NULL, `coffeeId` TEXT NOT NULL, `grinder` TEXT NOT NULL,
                                `grinderType` TEXT NOT NULL, `grinderUpgrade` TEXT NOT NULL, `machine` TEXT NOT NULL,
                                `dose` TEXT NOT NULL, `yieldMl` TEXT NOT NULL, `time` TEXT NOT NULL,
                                `grindSetting` TEXT NOT NULL, `waterTemp` TEXT NOT NULL, `roast` TEXT NOT NULL,
                                `notes` TEXT NOT NULL, `isPublic` INTEGER NOT NULL, `orderIndex` INTEGER NOT NULL,
                                `recipeType` TEXT NOT NULL, `brewMethod` TEXT NOT NULL, `targetWaterMl` TEXT NOT NULL,
                                `pourStagesJson` TEXT NOT NULL, `waterPpm` TEXT NOT NULL,
                                PRIMARY KEY(`id`),
                                FOREIGN KEY(`coffeeId`) REFERENCES `coffees`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_recipes_coffeeId` ON `recipes` (`coffeeId`)")
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `roasters` (
                                `name` TEXT NOT NULL, `bgHex` TEXT NOT NULL, `textHex` TEXT NOT NULL,
                                `chipHex` TEXT NOT NULL, `orderIndex` INTEGER NOT NULL,
                                PRIMARY KEY(`name`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `custom_regions` (
                                `id` TEXT NOT NULL, `countryCanonical` TEXT NOT NULL, `regionCanonical` TEXT NOT NULL,
                                `isCustom` INTEGER NOT NULL DEFAULT 1, `createdAt` INTEGER NOT NULL DEFAULT 0,
                                PRIMARY KEY(`id`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_custom_regions_countryCanonical_regionCanonical` ON `custom_regions` (`countryCanonical`, `regionCanonical`)")
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `coffee_beans` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL,
                                `roaster` TEXT NOT NULL, `roastLevel` TEXT NOT NULL, `origin` TEXT NOT NULL,
                                `processingMethod` TEXT NOT NULL, `variety` TEXT NOT NULL, `altitude` TEXT NOT NULL,
                                `notes` TEXT NOT NULL, `coffeeId` TEXT NOT NULL, `createdAt` INTEGER NOT NULL,
                                `updatedAt` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS espresso_shot_history (
                                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                shotNumber INTEGER NOT NULL,
                                totalMs INTEGER NOT NULL,
                                firstDripMs INTEGER,
                                doseGrams TEXT NOT NULL,
                                targetYieldGrams TEXT NOT NULL,
                                actualYieldGrams TEXT NOT NULL,
                                grindSize TEXT NOT NULL,
                                ratio TEXT NOT NULL,
                                targetTimeSec TEXT NOT NULL,
                                waterPpm TEXT NOT NULL,
                                timestamp INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO espresso_shot_history
                            (shotNumber, totalMs, firstDripMs, doseGrams, targetYieldGrams, actualYieldGrams, grindSize, ratio, targetTimeSec, waterPpm, timestamp)
                            VALUES (1, 28000, 5500, '18', '36', '36', '2.5', '1 : 2', '28', '100', 1700000000000)
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        v15Helper.writableDatabase.close()
        v15Helper.close()

        val migratedDb = androidx.room.Room.databaseBuilder(context, CoffeeDatabase::class.java, dbName)
            .addMigrations(*CoffeeDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        val shots = runBlocking { migratedDb.espressoShotHistoryDao().getRecentShotsList() }
        assertEquals(1, shots.size)
        assertEquals("", shots.first().grinder)

        val profile = LearnedGrinderProfile(
            grinderKey = "niche zero",
            grinderName = "Niche Zero",
            secondsPerGrindUnit = -10.0,
            sampleCount = 2,
            lastUpdated = 1_700_000_000_000L,
            grindStep = 0.05
        )
        runBlocking {
            migratedDb.grinderLearningDao().upsert(profile.toEntity())
            val loaded = migratedDb.grinderLearningDao().getByKey("niche zero")?.toDomain()
            assertNotNull(loaded)
            assertEquals(-10.0, loaded!!.secondsPerGrindUnit!!, 0.01)
        }
        migratedDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun testViewModelLearnsFromShotsPreservesOnClearHistoryAndResetsOnResetLearning() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = CoffeeViewModel(app)
        var seedWait = 0
        while (vm.allCoffees.value.isEmpty() && seedWait < 50) {
            delay(100)
            ShadowLooper.idleMainLooper()
            seedWait++
        }

        val baselineCoffeeCount = vm.allCoffees.value.size
        assertTrue(baselineCoffeeCount > 0)
        val firstCoffee = vm.allCoffees.value.firstOrNull()
        val notesBefore = firstCoffee?.recipes?.map { it.id to it.notes } ?: emptyList()

        vm.setPreferredGrinder("Eureka Specialita")
        vm.setStopwatchBrewType(StopwatchBrewType.ESPRESSO)
        vm.updateStopwatchShotContext("", firstCoffee?.coffee?.id ?: "test_coffee", firstCoffee?.coffee?.name ?: "Test Coffee")
        vm.updateStopwatchDose("18")
        vm.updateStopwatchYieldGrams("36")
        vm.updateStopwatchTargetTimeSec("28")

        // Shot 1: grind 3.25 -> 22s
        vm.updateStopwatchGrindSize("3.25")
        vm.setStopwatchElapsedForTest(22_000L)
        vm.recordEspressoShot()
        delay(200)
        ShadowLooper.idleMainLooper()

        // Shot 2: grind 2.75 -> 27s
        vm.updateStopwatchGrindSize("2.75")
        vm.setStopwatchElapsedForTest(27_000L)
        vm.recordEspressoShot()

        var attempts = 0
        while (vm.learnedGrinderProfiles.value["eureka specialita"]?.secondsPerGrindUnit == null && attempts < 30) {
            delay(100)
            ShadowLooper.idleMainLooper()
            attempts++
        }

        val profiles = vm.learnedGrinderProfiles.value
        val learned = profiles["eureka specialita"]
        assertNotNull("Expected ViewModel to learn slope using preferredGrinder fallback", learned)
        assertEquals(-10.0, learned!!.secondsPerGrindUnit!!, 0.2)
        assertEquals(2, learned.sampleCount)

        // Verify recipe notes and coffee list were NEVER touched by shot logging
        assertEquals(baselineCoffeeCount, vm.allCoffees.value.size)
        val notesAfter = vm.allCoffees.value.firstOrNull()?.recipes?.map { it.id to it.notes } ?: emptyList()
        assertEquals(notesBefore, notesAfter)

        // Apply suggested grind updates ONLY espressoGrindSize
        vm.applySuggestedGrind(2.55)
        assertEquals("2.55", vm.stopwatchState.value.espressoGrindSize)

        // Clearing shot history MUST NOT erase learned slope
        vm.resetEspressoShots()
        delay(300)
        ShadowLooper.idleMainLooper()
        assertTrue(vm.stopwatchState.value.espressoShots.isEmpty())
        assertNotNull(vm.learnedGrinderProfiles.value["eureka specialita"]?.secondsPerGrindUnit)

        // Explicit Reset learning removes learned slope
        vm.resetGrinderLearning("Eureka Specialita")
        var resetAttempts = 0
        while (vm.learnedGrinderProfiles.value["eureka specialita"] != null && resetAttempts < 30) {
            delay(100)
            ShadowLooper.idleMainLooper()
            resetAttempts++
        }
        assertNull(vm.learnedGrinderProfiles.value["eureka specialita"])
    }

    @Test
    fun testKpiAdviceCardShowsSuggestionAndAppliesGrind() {
        var appliedGrind: Double? = null
        val profile = LearnedGrinderProfile(
            grinderKey = "niche zero",
            grinderName = "Niche Zero",
            secondsPerGrindUnit = -10.0,
            sampleCount = 3,
            lastUpdated = 1_000L,
            grindStep = 0.05
        )
        val state = BrewStopwatchState(
            mode = BrewStopwatchMode.ESPRESSO,
            brewType = StopwatchBrewType.ESPRESSO,
            isRunning = false,
            elapsedMs = 22_000L,
            doseGrams = "18",
            espressoYieldGrams = "36",
            espressoTargetTimeSec = "29",
            espressoGrindSize = "3.25"
        )
        val evalWithSlope = evaluateEspressoDialIn(state, profile)!!

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                StopwatchEspressoAdviceCard(
                    evaluation = evalWithSlope,
                    onApplySuggestedGrind = { appliedGrind = it }
                )
            }
        }

        composeRule.onNodeWithTag("text_kpi_grind_suggestion").assertIsDisplayed()
        composeRule.onNodeWithTag("text_kpi_grind_confidence").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_apply_grind_suggestion").assertIsDisplayed().performClick()
        assertEquals(2.55, appliedGrind!!, 0.01)
    }

    @Test
    fun testUncalibratedHintUi() {
        val state = BrewStopwatchState(
            mode = BrewStopwatchMode.ESPRESSO,
            brewType = StopwatchBrewType.ESPRESSO,
            isRunning = false,
            elapsedMs = 22_000L,
            doseGrams = "18",
            espressoYieldGrams = "36",
            espressoTargetTimeSec = "29",
            espressoGrindSize = "3.25"
        )
        val evalNoSlope = evaluateEspressoDialIn(state, null)!!

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                StopwatchEspressoAdviceCard(evaluation = evalNoSlope)
            }
        }
        composeRule.onNodeWithTag("text_kpi_no_learning_hint").assertIsDisplayed()
    }

    @Test
    fun testEquipmentModalResetLearningUi() {
        var resetCalledFor: String? = null
        val profile = LearnedGrinderProfile(
            grinderKey = "niche zero",
            grinderName = "Niche Zero",
            secondsPerGrindUnit = -10.0,
            sampleCount = 3,
            lastUpdated = 1_000L,
            grindStep = 0.05
        )

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                DefaultEquipmentDialog(
                    preferredGrinder = "Niche Zero",
                    preferredMachine = "Micra",
                    rememberedGrinders = listOf("Niche Zero"),
                    rememberedMachines = listOf("Micra"),
                    onSavePreferredGrinder = {},
                    onSavePreferredMachine = {},
                    learnedGrinderProfiles = mapOf("niche zero" to profile),
                    onResetGrinderLearning = { resetCalledFor = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("text_grinder_learned_slope").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Learned: ≈ 1 s per 0.1 (3 shots)").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_reset_grinder_learning").performScrollTo().performClick()
        assertEquals("Niche Zero", resetCalledFor)
    }
}
