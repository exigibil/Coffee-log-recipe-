package com.example

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.espresso.ConfidenceLevel
import com.example.data.espresso.GrindDirection
import com.example.data.espresso.GrindTimeLearner
import com.example.data.espresso.LearnedGrinderProfile
import com.example.data.espresso.LearnerShot
import com.example.data.local.CoffeeDatabase
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.UserGrinderEntity
import com.example.data.local.entity.toDomain
import com.example.data.local.entity.toEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.BrewStopwatchMode
import com.example.ui.BrewStopwatchState
import com.example.ui.CoffeeViewModel
import com.example.ui.EspressoShotRecord
import com.example.ui.StopwatchBrewType
import com.example.ui.dialogs.BrewStopwatchDialog
import com.example.ui.dialogs.DefaultEquipmentDialog
import com.example.ui.dialogs.EditEspressoShotDialog
import com.example.ui.dialogs.StopwatchEspressoAdviceCard
import com.example.ui.dialogs.StopwatchEspressoSection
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
@Config(sdk = [34])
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
        // [3.25, 3.00, 2.75] slope = -10.0 s/unit, step = 0.25 -> 2.5s/click -> needed +7.0s -> 3 clicks = -0.75 -> 2.5
        assertEquals(2.5, suggestion.suggestedGrind, 0.001)
        assertEquals("Grind finer 3 clicks (\u22120.75) → 2.5", suggestion.summaryText)
        assertEquals("≈ 2.5 s per click (≈ 1 s per 0.1)", suggestion.slopeDisplayText)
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
        // Going finer increases number: +7.0s / (+10 * 0.25) = 3 clicks -> 1.75
        assertEquals(1.75, suggestion.suggestedGrind, 0.01)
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
        // Raw needed change = (50 - 12) / -10 = -3.8 -> 15 clicks, capped to 10 clicks of 0.25 (-2.5) -> clamped at min 0.0
        val step25Profile = profile.copy(grindStep = 0.25)
        val minClamped = GrindTimeLearner.suggestGrindAdjustment(
            measuredTimeSec = 12.0,
            targetTimeSec = 29.0,
            currentGrind = 0.4,
            profile = step25Profile
        )
        assertNotNull(minClamped)
        assertEquals(0.0, minClamped!!.suggestedGrind, 0.0001)

        // Normal cap check: 3.5 @ 12s targeting 50s (slope -10, step 0.25) -> 15 clicks raw, capped at 10 clicks (-2.5) -> 1.0
        val capped = GrindTimeLearner.suggestGrindAdjustment(
            measuredTimeSec = 12.0,
            targetTimeSec = 50.0,
            currentGrind = 3.5,
            profile = step25Profile
        )
        assertNotNull(capped)
        assertEquals(1.0, capped!!.suggestedGrind, 0.0001)
        assertTrue(capped.isCapped)
        assertEquals("Capped at 10 clicks, repeat after the next shot", capped.capNoticeText)
        assertNull(capped.expectedTimeSec)

        // Rule C1: Recomputes strictly from remaining shots in history (no stale carryover when < 2 distinct grinds)
        val clearedEstimate = GrindTimeLearner.learnFromHistory(
            existingProfile = step25Profile.copy(sampleCount = 12),
            historyShots = emptyList(),
            defaultGrinder = "G",
            targetGrinder = "G",
            nowMs = 12_000L
        )
        assertNull(clearedEstimate)

        val newSessionShots = listOf(
            LearnerShot(grindSetting = 3.0, timeSec = 24.0, doseGrams = 18.0, timestamp = 10_000L, coffeeKey = "c2", grinder = "G"),
            LearnerShot(grindSetting = 2.5, timeSec = 31.0, doseGrams = 18.0, timestamp = 11_000L, coffeeKey = "c2", grinder = "G") // slope -14.0, step 0.25, 2 shots
        )
        val recomputed = GrindTimeLearner.learnFromHistory(
            existingProfile = step25Profile.copy(sampleCount = 12),
            historyShots = newSessionShots,
            defaultGrinder = "G",
            targetCoffeeKey = "c2",
            targetGrinder = "G",
            nowMs = 12_000L
        )
        assertNotNull(recomputed)
        assertEquals(-14.0, recomputed!!.secondsPerGrindUnit!!, 0.05)
        assertEquals(2, recomputed.sampleCount)
        assertEquals("Learned: ≈ 3.5 s per click (≈ 1.4 s per 0.1) (2 shots)", GrindTimeLearner.formatLearnedSummaryLine(recomputed))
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
        assertEquals("Learned: ≈ 5.5 s per click (≈ 2.2 s per 0.1) (2 shots)", GrindTimeLearner.formatLearnedSummaryLine(learnedProfile))

        // KPI evaluation respects existing 2.0s tolerance -> target met at 29.4s vs 28s
        val eval = evaluateEspressoDialIn(state, learnedProfile)
        assertNotNull(eval)
        assertTrue(eval!!.isOnTarget)
        assertEquals("Target met ✓ keep grind 6.75", eval.grindSuggestion?.summaryText)
        assertEquals("Learned from 2 shots · ≈ 5.5 s per click (≈ 2.2 s per 0.1) · low confidence", eval.grindSuggestion?.confidenceText)

        // Copy Log and Export Text unify Pre-infusion wording and include half-click suggestion (0.5 click -> 6.875)
        val copyText = buildStopwatchSummaryText(state, learnedProfile)
        assertFalse(copyText.contains("First drip"))
        assertFalse(copyText.contains(" · Pre "))
        assertTrue(copyText.contains("Pre-infusion 3.5s"))
        assertTrue(copyText.contains("Suggestion: coarser 0.5 click (+0.125) → 6.875 (≈ 5.5 s per click (≈ 2.2 s per 0.1))"))

        val exportText = buildEspressoShotSessionExportText(state, preferredGrinder = "Lagom", learnedProfile = learnedProfile)
        assertTrue(exportText.contains("Avg Pre-infusion: 3.6s"))
        assertTrue(exportText.contains("Pre-infusion 3.7s"))
        assertTrue(exportText.contains("Pre-infusion 3.5s"))
        assertTrue(exportText.contains("Suggestion: coarser 0.5 click (+0.125) → 6.875 (≈ 5.5 s per click (≈ 2.2 s per 0.1))"))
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

        // Resetting UI session log keeps Room history & learned slope intact
        vm.resetEspressoShots()
        delay(300)
        ShadowLooper.idleMainLooper()
        assertTrue(vm.stopwatchState.value.espressoShots.isEmpty())
        assertNotNull(vm.learnedGrinderProfiles.value["eureka specialita"]?.secondsPerGrindUnit)

        // Rule C3: Clear history clears BOTH history AND learned grinder profiles
        vm.clearEspressoShotHistory()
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
        val shots = listOf(
            EspressoShotRecord(shotNumber = 1, totalMs = 27_000L, doseGrams = "18", yieldGrams = "36", grindSize = "2.75", targetYieldGrams = "36", ratio = "1 : 2", targetTimeSec = "29", grinder = "Niche Zero", timestamp = 1_000L, id = 1L),
            EspressoShotRecord(shotNumber = 2, totalMs = 24_500L, doseGrams = "18", yieldGrams = "36", grindSize = "3.00", targetYieldGrams = "36", ratio = "1 : 2", targetTimeSec = "29", grinder = "Niche Zero", timestamp = 2_000L, id = 2L),
            EspressoShotRecord(shotNumber = 3, totalMs = 22_000L, doseGrams = "18", yieldGrams = "36", grindSize = "3.25", targetYieldGrams = "36", ratio = "1 : 2", targetTimeSec = "29", grinder = "Niche Zero", timestamp = 3_000L, id = 3L)
        )
        val state = BrewStopwatchState(
            mode = BrewStopwatchMode.ESPRESSO,
            brewType = StopwatchBrewType.ESPRESSO,
            isRunning = false,
            elapsedMs = 22_000L,
            doseGrams = "18",
            espressoYieldGrams = "36",
            espressoTargetTimeSec = "29",
            espressoGrindSize = "3.25",
            activeGrinder = "Niche Zero",
            espressoShots = shots.reversed()
        )
        val evalWithSlope = evaluateEspressoDialIn(state, null)!!

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    StopwatchEspressoAdviceCard(
                        evaluation = evalWithSlope,
                        onApplySuggestedGrind = { appliedGrind = it }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("text_kpi_grind_suggestion").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("text_kpi_grind_confidence").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_apply_grind_suggestion").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(2.5, appliedGrind!!, 0.01)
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
            espressoGrindSize = "3.25",
            espressoShots = listOf(
                EspressoShotRecord(shotNumber = 1, totalMs = 22_000L, doseGrams = "18", yieldGrams = "36", grindSize = "3.25", targetYieldGrams = "36", ratio = "1 : 2", targetTimeSec = "29", grinder = "Niche Zero", timestamp = 1_000L, id = 1L)
            )
        )
        val evalNoSlope = evaluateEspressoDialIn(state, null)!!

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    StopwatchEspressoAdviceCard(evaluation = evalNoSlope)
                }
            }
        }
        composeRule.onNodeWithTag("text_kpi_no_learning_hint").performScrollTo().assertIsDisplayed()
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
        composeRule.onNodeWithText("Learned: ≈ 0.5 s per click (≈ 1 s per 0.1) (3 shots)").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_reset_grinder_learning").performScrollTo().performClick()
        assertEquals("Niche Zero", resetCalledFor)
    }

    @Test
    fun testOrderIndependenceEqualWeightSlopeAndSuggestion() {
        val shotsOrderA = listOf(
            LearnerShot(grindSetting = 6.25, timeSec = 40.4, doseGrams = 18.0, timestamp = 1_000L, coffeeKey = "kenya", grinder = "GrinderX"),
            LearnerShot(grindSetting = 6.75, timeSec = 29.4, doseGrams = 18.0, timestamp = 2_000L, coffeeKey = "kenya", grinder = "GrinderX"),
            LearnerShot(grindSetting = 6.50, timeSec = 34.9, doseGrams = 18.0, timestamp = 3_000L, coffeeKey = "kenya", grinder = "GrinderX"),
            LearnerShot(grindSetting = 7.00, timeSec = 23.9, doseGrams = 18.0, timestamp = 4_000L, coffeeKey = "kenya", grinder = "GrinderX")
        )
        val shotsOrderB = listOf(shotsOrderA[2], shotsOrderA[0], shotsOrderA[3], shotsOrderA[1]).mapIndexed { idx, s ->
            s.copy(timestamp = 10_000L + idx * 500L)
        }

        val profileA = GrindTimeLearner.learnFromHistory(null, shotsOrderA, targetGrinder = "GrinderX")
        val profileB = GrindTimeLearner.learnFromHistory(null, shotsOrderB, targetGrinder = "GrinderX")
        assertNotNull(profileA)
        assertNotNull(profileB)
        assertEquals(profileA!!.secondsPerGrindUnit!!, profileB!!.secondsPerGrindUnit!!, 1e-6)
        assertEquals(profileA.grindStep, profileB.grindStep, 1e-6)

        val sugA = GrindTimeLearner.suggestGrindAdjustment(22.3, 28.0, 4.0, profileA)!!
        val sugB = GrindTimeLearner.suggestGrindAdjustment(22.3, 28.0, 4.0, profileB)!!
        assertEquals(sugA.suggestedGrind, sugB.suggestedGrind, 1e-6)
        assertEquals(sugA.expectedTimeSec!!, sugB.expectedTimeSec!!, 1e-6)
        assertEquals(sugA.summaryText, sugB.summaryText)
    }

    @Test
    fun testHigherIsCoarserUserScenario625_675_4_Returns375AndTooSlowSuggestsCoarserAbove() {
        val shots = listOf(
            EspressoShotRecord(shotNumber = 1, totalMs = 40_400L, doseGrams = "18", yieldGrams = "40", grindSize = "6.25", targetYieldGrams = "40", ratio = "1 : 2.2", targetTimeSec = "28", grinder = "Lagom", coffeeKey = "ethiopia", timestamp = 1_000L, id = 1L),
            EspressoShotRecord(shotNumber = 2, totalMs = 29_400L, doseGrams = "18", yieldGrams = "40", grindSize = "6.75", targetYieldGrams = "40", ratio = "1 : 2.2", targetTimeSec = "28", grinder = "Lagom", coffeeKey = "ethiopia", timestamp = 2_000L, id = 2L),
            EspressoShotRecord(shotNumber = 3, totalMs = 22_300L, firstDripMs = 2_700L, doseGrams = "18", yieldGrams = "43", grindSize = "4", targetYieldGrams = "40", ratio = "1 : 2.2", targetTimeSec = "28", grinder = "Lagom", coffeeKey = "colombia", timestamp = 3_000L, id = 3L)
        )
        val profile = GrindTimeLearner.learnFromHistory(
            null,
            shots.map {
                LearnerShot(it.grindSize.toDouble(), it.totalMs / 1000.0, 18.0, it.yieldGrams.toDoubleOrNull(), 28.0, it.timestamp, it.coffeeKey, "Lagom")
            },
            targetGrinder = "Lagom"
        )
        assertNotNull(profile)
        assertEquals(0.25, profile!!.grindStep, 0.001)
        assertEquals(-22.0, profile.secondsPerGrindUnit!!, 0.2)

        val state = BrewStopwatchState(
            mode = BrewStopwatchMode.ESPRESSO,
            brewType = StopwatchBrewType.ESPRESSO,
            isRunning = false,
            elapsedMs = 22_300L,
            espressoFirstDripMs = 2_700L,
            doseGrams = "18",
            espressoYieldGrams = "40",
            espressoActualYieldGrams = "43",
            espressoTargetTimeSec = "28",
            espressoGrindSize = "4",
            activeGrinder = "Lagom",
            espressoShots = shots.reversed()
        )
        val eval = evaluateEspressoDialIn(state, profile)!!
        assertEquals("Grind finer 1.5 clicks (\u22120.375) → 3.625", eval.primaryGrindLine)
        assertEquals(3.625, eval.grindSuggestion!!.suggestedGrind, 0.001)
        assertTrue(eval.grindSuggestion!!.suggestedGrind < 4.0)
        assertTrue(eval.verdictLine.startsWith("Too fast: 22.3 s / 28 s"))
        assertEquals(listOf("43/40\u00A0ml", "1:2.4", "1.9\u00A0ml/s", "pre\u00A02.7\u00A0s"), eval.metricsTokens)

        // Too-slow shot at grind 4.0 -> suggestion must be ABOVE 4.0 (coarser)
        val slowSuggestion = GrindTimeLearner.suggestGrindAdjustment(
            measuredTimeSec = 34.0,
            targetTimeSec = 28.0,
            currentGrind = 4.0,
            profile = profile
        )!!
        assertEquals(GrindDirection.COARSER, slowSuggestion.direction)
        assertTrue(slowSuggestion.suggestedGrind > 4.0)
        assertEquals(4.25, slowSuggestion.suggestedGrind, 0.001)
        assertEquals("Grind coarser 1 click (+0.25) → 4.25", slowSuggestion.summaryText)
    }

    @Test
    fun testSmallDeviationNotMetStillStepsHalfGridStep() {
        val profile = LearnedGrinderProfile(
            grinderKey = "lagom",
            grinderName = "Lagom",
            secondsPerGrindUnit = -22.0,
            sampleCount = 3,
            lastUpdated = 1_000L,
            grindStep = 0.25
        )
        // 25.5s vs 28s (-2.5s exceeds tolerance 2.0s), needed +2.5s / -5.5 per click -> -0.5 click (3.875)
        val sug = GrindTimeLearner.suggestGrindAdjustment(
            measuredTimeSec = 25.5,
            targetTimeSec = 28.0,
            currentGrind = 4.0,
            profile = profile
        )!!
        assertEquals(3.875, sug.suggestedGrind, 0.001)
        assertEquals("Grind finer 0.5 click (\u22120.125) → 3.875", sug.summaryText)
    }

    @Test
    fun testFewerThanTwoDistinctGrindsShowsHintAndClearsCachedLearning() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = CoffeeDatabase.getDatabase(app)
        db.espressoShotHistoryDao().clearHistory()
        db.grinderLearningDao().deleteAll()

        val vm = CoffeeViewModel(app)
        vm.repository.awaitInitialSeed()
        vm.setPreferredGrinder("Lagom")
        vm.setStopwatchBrewType(StopwatchBrewType.ESPRESSO)
        vm.updateStopwatchDose("18")
        vm.updateStopwatchYieldGrams("40")
        vm.updateStopwatchTargetTimeSec("28")

        // Log 2 shots with DIFFERENT grinds
        vm.updateStopwatchGrindSize("6.25")
        vm.setStopwatchElapsedForTest(40_400L)
        vm.recordEspressoShot()
        delay(50)

        vm.updateStopwatchGrindSize("6.75")
        vm.setStopwatchElapsedForTest(29_400L)
        vm.recordEspressoShot()
        delay(50)

        // Log 3rd shot with 4.0 -> 22.3s
        vm.updateStopwatchGrindSize("4")
        vm.setStopwatchElapsedForTest(22_300L)
        vm.recordEspressoShot()

        var wait = 0
        while (vm.learnedGrinderProfiles.value["lagom"]?.secondsPerGrindUnit == null && wait < 40) {
            delay(50)
            ShadowLooper.idleMainLooper()
            wait++
        }
        assertEquals(-22.0, vm.learnedGrinderProfiles.value["lagom"]!!.secondsPerGrindUnit!!, 0.2)

        // Edit Shot #2 grind to match Shot #1 -> slope changes immediately
        val shotsBeforeEdit = vm.stopwatchState.value.espressoShots
        val shot2 = shotsBeforeEdit.first { it.grindSize == "6.75" }
        vm.editEspressoShot(shot2.copy(grindSize = "6.50"))
        var editWait = 0
        while (abs((vm.learnedGrinderProfiles.value["lagom"]?.secondsPerGrindUnit ?: 0.0) - (-44.0)) > 1.0 && editWait < 40) {
            delay(50)
            ShadowLooper.idleMainLooper()
            editWait++
        }
        assertEquals(-44.0, vm.learnedGrinderProfiles.value["lagom"]!!.secondsPerGrindUnit!!, 1.0)

        // Edit Shot #3's targetTimeSec and exclude Shot #2 from learning -> recomputes using remaining non-excluded shots (#1 and #3)
        val shot3 = vm.stopwatchState.value.espressoShots.first { it.grindSize == "4" }
        vm.editEspressoShot(shot3.copy(targetTimeSec = "25"))
        assertEquals("25", vm.stopwatchState.value.espressoTargetTimeSec)
        val shot2Updated = vm.stopwatchState.value.espressoShots.first { it.shotNumber == shot2.shotNumber }
        vm.editEspressoShot(shot2Updated.copy(excludedFromLearning = true))
        delay(200)
        ShadowLooper.idleMainLooper()

        // Delete Shot #1 -> only 1 non-excluded shot (#3) remains -> cached learning MUST clear!
        val shot1 = vm.stopwatchState.value.espressoShots.first { it.grindSize == "6.25" }
        vm.deleteEspressoShot(shot1.id, shot1.shotNumber)
        var clearWait = 0
        while (vm.learnedGrinderProfiles.value["lagom"] != null && clearWait < 40) {
            delay(50)
            ShadowLooper.idleMainLooper()
            clearWait++
        }
        assertNull(vm.learnedGrinderProfiles.value["lagom"])
        val evalHint = evaluateEspressoDialIn(vm.stopwatchState.value, vm.getActiveLearnedProfile(vm.stopwatchState.value))!!
        assertEquals("Log 2 shots with different grind settings", evalHint.noLearningHint)
        assertNull(evalHint.grindSuggestion)

        vm.clearEspressoShotHistory()
        delay(100)
        ShadowLooper.idleMainLooper()
    }

    @Test
    fun testDoseLockedTipOrderingAndAdviceCardLayoutAndExpansion() {
        val shots = listOf(
            EspressoShotRecord(shotNumber = 1, totalMs = 40_400L, doseGrams = "18", yieldGrams = "40", grindSize = "6.25", targetYieldGrams = "40", ratio = "1 : 2.2", targetTimeSec = "28", grinder = "Lagom", coffeeKey = "ethiopia", timestamp = 1_000L, id = 1L),
            EspressoShotRecord(shotNumber = 2, totalMs = 29_400L, doseGrams = "18", yieldGrams = "40", grindSize = "6.75", targetYieldGrams = "40", ratio = "1 : 2.2", targetTimeSec = "28", grinder = "Lagom", coffeeKey = "ethiopia", timestamp = 2_000L, id = 2L),
            EspressoShotRecord(shotNumber = 3, totalMs = 22_300L, firstDripMs = 2_700L, doseGrams = "18", yieldGrams = "43", grindSize = "4", targetYieldGrams = "40", ratio = "1 : 2.2", targetTimeSec = "28", grinder = "Lagom", coffeeKey = "colombia", timestamp = 3_000L, id = 3L)
        )
        val baseState = BrewStopwatchState(
            mode = BrewStopwatchMode.ESPRESSO,
            brewType = StopwatchBrewType.ESPRESSO,
            isRunning = false,
            elapsedMs = 22_300L,
            espressoFirstDripMs = 2_700L,
            doseGrams = "18",
            espressoYieldGrams = "40",
            espressoActualYieldGrams = "43",
            espressoTargetTimeSec = "28",
            espressoGrindSize = "4",
            activeGrinder = "Lagom",
            isDoseLocked = false,
            espressoShots = shots.reversed()
        )

        val unlockedEval = evaluateEspressoDialIn(baseState, null)!!
        assertTrue(unlockedEval.structuredTips.first().text.contains("dose", ignoreCase = true))
        assertFalse(unlockedEval.structuredTips.first().isDimmed)

        val lockedEval = evaluateEspressoDialIn(baseState.copy(isDoseLocked = true), null)!!
        assertTrue(lockedEval.structuredTips.size >= 4)
        assertTrue(lockedEval.structuredTips.last().text.contains("dose locked"))
        assertTrue(lockedEval.structuredTips.last().isDimmed)

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                StopwatchEspressoAdviceCard(evaluation = lockedEval)
            }
        }

        val primaryNode = composeRule.onNodeWithTag("grind_suggestion_primary").assertIsDisplayed()
        val verdictNode = composeRule.onNodeWithTag("text_kpi_verdict").assertIsDisplayed()
        val metricsNode = composeRule.onNodeWithTag("row_kpi_metrics").assertIsDisplayed()
        val primaryTop = primaryNode.fetchSemanticsNode().boundsInRoot.top
        val verdictTop = verdictNode.fetchSemanticsNode().boundsInRoot.top
        val metricsTop = metricsNode.fetchSemanticsNode().boundsInRoot.top
        assertTrue(primaryTop < verdictTop && verdictTop < metricsTop)

        // Never shows more than 2 tips until "More tips" toggle is clicked
        composeRule.onNodeWithTag("text_kpi_tip_0").assertIsDisplayed()
        composeRule.onNodeWithTag("text_kpi_tip_1").assertIsDisplayed()
        composeRule.onAllNodesWithTag("text_kpi_tip_2").fetchSemanticsNodes().let { assertEquals(0, it.size) }

        composeRule.onNodeWithTag("btn_toggle_more_tips").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("text_kpi_tip_2").assertIsDisplayed()
        composeRule.onNodeWithTag("text_kpi_tip_3").assertIsDisplayed()
    }

    @Test
    fun testRoomMigration18To19AddsExcludedFromLearningColumn() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_18_19_test.db"
        context.deleteDatabase(dbName)

        val v18Helper = FrameworkSQLiteOpenHelperFactory().create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(18) {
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
                                `waterPpm` TEXT NOT NULL,
                                `grinder` TEXT NOT NULL,
                                `coffeeKey` TEXT NOT NULL,
                                `coffeeName` TEXT NOT NULL,
                                `coffeeOrigin` TEXT NOT NULL,
                                `timestamp` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `grinder_learning` (
                                `grinderKey` TEXT NOT NULL,
                                `grinderName` TEXT NOT NULL,
                                `secondsPerGrindUnit` REAL,
                                `sampleCount` INTEGER NOT NULL,
                                `grindStep` REAL NOT NULL,
                                `minGrind` REAL NOT NULL,
                                `lastUpdated` INTEGER NOT NULL,
                                `baseSecondsPerGrindUnit` REAL,
                                `baseSampleCount` INTEGER NOT NULL,
                                `activeSessionKey` TEXT NOT NULL,
                                `activeSessionLastTimestamp` INTEGER NOT NULL,
                                PRIMARY KEY(`grinderKey`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `knowledge_room_entries` (
                                `id` TEXT NOT NULL,
                                `userEmail` TEXT NOT NULL,
                                `entryKey` TEXT NOT NULL,
                                `sourceType` TEXT NOT NULL,
                                `skillCategory` TEXT NOT NULL,
                                `title` TEXT NOT NULL,
                                `content` TEXT NOT NULL,
                                `tags` TEXT NOT NULL DEFAULT '',
                                `updatedAt` INTEGER NOT NULL DEFAULT 0,
                                PRIMARY KEY(`id`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_knowledge_room_entries_userEmail` ON `knowledge_room_entries` (`userEmail`)")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_knowledge_room_entries_userEmail_entryKey` ON `knowledge_room_entries` (`userEmail`, `entryKey`)")
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `user_token_accounts` (
                                `userEmail` TEXT NOT NULL,
                                `userUid` TEXT NOT NULL DEFAULT '',
                                `displayName` TEXT NOT NULL DEFAULT '',
                                `dailyTokenQuota` INTEGER NOT NULL DEFAULT 25000,
                                `todayDateKey` TEXT NOT NULL DEFAULT '',
                                `todayPromptTokens` INTEGER NOT NULL DEFAULT 0,
                                `todayCompletionTokens` INTEGER NOT NULL DEFAULT 0,
                                `todayTotalTokens` INTEGER NOT NULL DEFAULT 0,
                                `lifetimePromptTokens` INTEGER NOT NULL DEFAULT 0,
                                `lifetimeCompletionTokens` INTEGER NOT NULL DEFAULT 0,
                                `lifetimeTotalTokens` INTEGER NOT NULL DEFAULT 0,
                                `requestsToday` INTEGER NOT NULL DEFAULT 0,
                                `lifetimeRequests` INTEGER NOT NULL DEFAULT 0,
                                `lastScanAt` INTEGER NOT NULL DEFAULT 0,
                                `updatedAt` INTEGER NOT NULL DEFAULT 0,
                                PRIMARY KEY(`userEmail`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO espresso_shot_history
                            (shotNumber, totalMs, firstDripMs, doseGrams, targetYieldGrams, actualYieldGrams, grindSize, ratio, targetTimeSec, waterPpm, grinder, coffeeKey, coffeeName, coffeeOrigin, timestamp)
                            VALUES (1, 28000, 3200, '18', '36', '36', '4.0', '1 : 2', '28', '100', 'Lagom', 'eth', 'Guji', 'Ethiopia', 1700000000000)
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        v18Helper.writableDatabase.close()
        v18Helper.close()

        val migratedDb = androidx.room.Room.databaseBuilder(context, CoffeeDatabase::class.java, dbName)
            .addMigrations(*CoffeeDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        val shots = runBlocking { migratedDb.espressoShotHistoryDao().getRecentShotsList() }
        assertEquals(1, shots.size)
        assertFalse(shots.first().excludedFromLearning)
        migratedDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun testUserSection3ExactCalculationIsolationAndValidation() {
        val shot1 = EspressoShotRecord(
            id = 1L,
            shotNumber = 1,
            totalMs = 35_600L,
            firstDripMs = null,
            doseGrams = "18.2",
            yieldGrams = "40.8",
            grindSize = "2.25",
            targetYieldGrams = "40",
            ratio = "1 : 2.2",
            targetTimeSec = "30",
            waterPpm = "",
            grinder = "MyWheel",
            timestamp = 1_000L
        )
        val shot2 = EspressoShotRecord(
            id = 2L,
            shotNumber = 2,
            totalMs = 27_900L,
            firstDripMs = null,
            doseGrams = "18.2",
            yieldGrams = "41.6",
            grindSize = "3",
            targetYieldGrams = "40",
            ratio = "1 : 2.2",
            targetTimeSec = "30",
            waterPpm = "",
            grinder = "MyWheel",
            timestamp = 2_000L
        )
        val baseState = BrewStopwatchState(
            mode = BrewStopwatchMode.ESPRESSO,
            brewType = StopwatchBrewType.ESPRESSO,
            isRunning = false,
            elapsedMs = 27_900L,
            doseGrams = "18.2",
            espressoYieldGrams = "40",
            espressoActualYieldGrams = "41.6",
            espressoTargetTimeSec = "30",
            espressoGrindSize = "3",
            activeGrinder = "MyWheel",
            espressoShots = listOf(shot2, shot1)
        )

        val eval = evaluateEspressoDialIn(baseState, null)!!
        assertNull(eval.validationWarning)
        val sug = eval.grindSuggestion!!
        assertEquals(-10.2667, sug.secondsPerGrindUnit, 0.05)
        assertEquals(26.827, sug.effectiveTimeSec, 0.1)
        assertEquals(3.173, sug.neededTimeChangeSec, 0.1)
        assertEquals(1, sug.clicks)
        assertEquals(GrindDirection.FINER, sug.direction)
        assertEquals(2.75, sug.suggestedGrind, 0.001)
        assertTrue(sug.suggestedGrind < 3.0)
        assertEquals("Grind finer 1 click (\u22120.25) → 2.75", sug.summaryText)
        assertEquals(29.39, sug.expectedTimeSec!!, 0.1)
        assertEquals("≈ 2.6 s per click (≈ 1 s per 0.1)", sug.slopeDisplayText)
        assertEquals("Learned from 2 shots · ≈ 2.6 s per click (≈ 1 s per 0.1) · low confidence", sug.confidenceText)

        // Editing KPI form fields (Grind = 2.9, Target = 25, live elapsed = 900ms) does NOT move the suggestion
        val formEditedState = baseState.copy(
            espressoGrindSize = "2.9",
            espressoTargetTimeSec = "25",
            elapsedMs = 900L
        )
        val evalAfterFormEdit = evaluateEspressoDialIn(formEditedState, null)!!
        assertEquals(2.75, evalAfterFormEdit.grindSuggestion!!.suggestedGrind, 0.001)
        assertEquals(sug.summaryText, evalAfterFormEdit.grindSuggestion!!.summaryText)

        // Running timer or unlogged timer produces NO suggestion
        assertNull(evaluateEspressoDialIn(baseState.copy(isRunning = true), null))
        assertNull(evaluateEspressoDialIn(baseState.copy(isRunning = false, elapsedMs = 900L, espressoShots = emptyList()), null))

        // Deleting Shot 1 leaves only 1 shot -> no slope & hint only
        val afterDelete = evaluateEspressoDialIn(baseState.copy(espressoShots = listOf(shot2)), null)!!
        assertNull(afterDelete.grindSuggestion)
        assertEquals("Log 2 shots with different grind settings", afterDelete.noLearningHint)

        // Capped change (> 10 clicks of 0.25) -> 60s target requires +48s -> ~19 clicks, capped at 10 clicks and NEVER shows expected time
        val capBaseline1 = shot1.copy(id = 10L, shotNumber = 1, grindSize = "2.0", totalMs = 38_000L, yieldGrams = "40", targetTimeSec = "60")
        val capBaseline2 = shot1.copy(id = 11L, shotNumber = 2, grindSize = "2.5", totalMs = 33_000L, yieldGrams = "40", targetTimeSec = "60")
        val capBaseline3 = shot1.copy(id = 12L, shotNumber = 3, grindSize = "3.0", totalMs = 28_000L, yieldGrams = "40", targetTimeSec = "60")
        val capBaseline4 = shot1.copy(id = 13L, shotNumber = 4, grindSize = "4.0", totalMs = 18_000L, yieldGrams = "40", targetTimeSec = "60")
        val fastLatest = shot2.copy(id = 14L, shotNumber = 5, grindSize = "4.0", totalMs = 12_000L, yieldGrams = "40", targetTimeSec = "60")
        val cappedEval = evaluateEspressoDialIn(
            baseState.copy(espressoShots = listOf(fastLatest, capBaseline4, capBaseline3, capBaseline2, capBaseline1)),
            null
        )!!
        val cappedSug = cappedEval.grindSuggestion!!
        assertTrue(cappedSug.isCapped)
        assertEquals(10, cappedSug.clicks)
        assertEquals("Capped at 10 clicks, repeat after the next shot", cappedSug.capNoticeText)
        assertNull(cappedSug.expectedTimeSec)
        assertFalse(cappedEval.verdictLine.contains("expected", ignoreCase = true))

        // Pairs narrower than half a step are ignored when step is 0.25 (< 0.125)
        val tinyStep = listOf(
            LearnerShot(grindSetting = 3.00, timeSec = 25.0, doseGrams = 18.0, grinder = "MyWheel"),
            LearnerShot(grindSetting = 3.10, timeSec = 24.0, doseGrams = 18.0, grinder = "MyWheel")
        )
        assertNull(GrindTimeLearner.computeSessionSlope(tinyStep, targetGrinder = "MyWheel", grindStep = 0.25))

        // Target yield < dose (10g < 18.2g) -> warning and NO suggestion
        val invalidTargetShot2 = shot2.copy(targetYieldGrams = "10", yieldGrams = "10")
        val invalidEval = evaluateEspressoDialIn(baseState.copy(espressoShots = listOf(invalidTargetShot2, shot1)), null)!!
        assertNotNull(invalidEval.validationWarning)
        assertNull(invalidEval.grindSuggestion)
    }

    @Test
    fun testAdviceCardExpanderAndValidationWarningUi() {
        val shot1 = EspressoShotRecord(shotNumber = 1, totalMs = 35_600L, doseGrams = "18.2", yieldGrams = "40.8", grindSize = "2.25", targetYieldGrams = "40", ratio = "1 : 2.2", targetTimeSec = "30", grinder = "MyWheel", timestamp = 1_000L, id = 1L)
        val shot2 = EspressoShotRecord(shotNumber = 2, totalMs = 27_900L, doseGrams = "18.2", yieldGrams = "41.6", grindSize = "3", targetYieldGrams = "40", ratio = "1 : 2.2", targetTimeSec = "30", grinder = "MyWheel", timestamp = 2_000L, id = 2L)
        val validEval = evaluateEspressoDialIn(
            BrewStopwatchState(
                mode = BrewStopwatchMode.ESPRESSO,
                brewType = StopwatchBrewType.ESPRESSO,
                isRunning = false,
                activeGrinder = "MyWheel",
                espressoShots = listOf(shot2, shot1)
            ),
            null
        )!!
        val invalidEval = evaluateEspressoDialIn(
            BrewStopwatchState(
                mode = BrewStopwatchMode.ESPRESSO,
                brewType = StopwatchBrewType.ESPRESSO,
                isRunning = false,
                activeGrinder = "MyWheel",
                espressoShots = listOf(shot2.copy(targetYieldGrams = "10"), shot1)
            ),
            null
        )!!
        val currentEval = androidx.compose.runtime.mutableStateOf(validEval)

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    StopwatchEspressoAdviceCard(evaluation = currentEval.value)
                }
            }
        }
        composeRule.onNodeWithTag("text_kpi_grind_confidence").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Learned from 2 shots", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_toggle_calc_details").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("card_kpi_calc_details").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Slope:", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Effective time: 26.8 s", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Needed change: +3.2 s → 1 click (0.25/click)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Expected shot time: ≈ 29.4 s").performScrollTo().assertIsDisplayed()

        composeRule.runOnUiThread {
            currentEval.value = invalidEval
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("text_kpi_validation_warning").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithTag("btn_apply_grind_suggestion").fetchSemanticsNodes().let { assertEquals(0, it.size) }
    }

    @Test
    fun testRoomMigration19To20CreatesUserGrindersWithWheelSpec() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_19_20_test.db"
        context.deleteDatabase(dbName)

        val v19Helper = FrameworkSQLiteOpenHelperFactory().create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(19) {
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
                        db.execSQL("CREATE TABLE IF NOT EXISTS `roasters` (`name` TEXT NOT NULL, `bgHex` TEXT NOT NULL, `textHex` TEXT NOT NULL, `chipHex` TEXT NOT NULL, `orderIndex` INTEGER NOT NULL, PRIMARY KEY(`name`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `custom_regions` (`id` TEXT NOT NULL, `countryCanonical` TEXT NOT NULL, `regionCanonical` TEXT NOT NULL, `isCustom` INTEGER NOT NULL DEFAULT 1, `createdAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_custom_regions_countryCanonical_regionCanonical` ON `custom_regions` (`countryCanonical`, `regionCanonical`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `coffee_beans` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `roaster` TEXT NOT NULL, `roastLevel` TEXT NOT NULL, `origin` TEXT NOT NULL, `processingMethod` TEXT NOT NULL, `variety` TEXT NOT NULL, `altitude` TEXT NOT NULL, `notes` TEXT NOT NULL, `coffeeId` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `espresso_shot_history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `shotNumber` INTEGER NOT NULL, `totalMs` INTEGER NOT NULL, `firstDripMs` INTEGER, `doseGrams` TEXT NOT NULL, `targetYieldGrams` TEXT NOT NULL, `actualYieldGrams` TEXT NOT NULL, `grindSize` TEXT NOT NULL, `ratio` TEXT NOT NULL, `targetTimeSec` TEXT NOT NULL, `waterPpm` TEXT NOT NULL, `grinder` TEXT NOT NULL, `coffeeKey` TEXT NOT NULL, `coffeeName` TEXT NOT NULL, `coffeeOrigin` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `excludedFromLearning` INTEGER NOT NULL DEFAULT 0)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `grinder_learning` (`grinderKey` TEXT NOT NULL, `grinderName` TEXT NOT NULL, `secondsPerGrindUnit` REAL, `sampleCount` INTEGER NOT NULL, `grindStep` REAL NOT NULL, `minGrind` REAL NOT NULL, `lastUpdated` INTEGER NOT NULL, `baseSecondsPerGrindUnit` REAL, `baseSampleCount` INTEGER NOT NULL, `activeSessionKey` TEXT NOT NULL, `activeSessionLastTimestamp` INTEGER NOT NULL, PRIMARY KEY(`grinderKey`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `knowledge_room_entries` (`id` TEXT NOT NULL, `userEmail` TEXT NOT NULL, `entryKey` TEXT NOT NULL, `sourceType` TEXT NOT NULL, `skillCategory` TEXT NOT NULL, `title` TEXT NOT NULL, `content` TEXT NOT NULL, `tags` TEXT NOT NULL DEFAULT '', `updatedAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_knowledge_room_entries_userEmail` ON `knowledge_room_entries` (`userEmail`)")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_knowledge_room_entries_userEmail_entryKey` ON `knowledge_room_entries` (`userEmail`, `entryKey`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `user_token_accounts` (`userEmail` TEXT NOT NULL, `userUid` TEXT NOT NULL DEFAULT '', `displayName` TEXT NOT NULL DEFAULT '', `dailyTokenQuota` INTEGER NOT NULL DEFAULT 25000, `todayDateKey` TEXT NOT NULL DEFAULT '', `todayPromptTokens` INTEGER NOT NULL DEFAULT 0, `todayCompletionTokens` INTEGER NOT NULL DEFAULT 0, `todayTotalTokens` INTEGER NOT NULL DEFAULT 0, `lifetimePromptTokens` INTEGER NOT NULL DEFAULT 0, `lifetimeCompletionTokens` INTEGER NOT NULL DEFAULT 0, `lifetimeTotalTokens` INTEGER NOT NULL DEFAULT 0, `requestsToday` INTEGER NOT NULL DEFAULT 0, `lifetimeRequests` INTEGER NOT NULL DEFAULT 0, `lastScanAt` INTEGER NOT NULL DEFAULT 0, `updatedAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`userEmail`))")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        v19Helper.writableDatabase.close()
        v19Helper.close()

        val migratedDb = androidx.room.Room.databaseBuilder(context, CoffeeDatabase::class.java, dbName)
            .addMigrations(*CoffeeDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        runBlocking {
            val grinder = com.example.data.local.entity.UserGrinderEntity(
                grinderKey = "lagom",
                name = "Lagom",
                stepSize = 0.25,
                totalWheelSteps = 20
            )
            migratedDb.userGrinderDao().upsert(grinder)
            val loaded = migratedDb.userGrinderDao().getByKey("lagom")
            assertNotNull(loaded)
            assertEquals(0.25, loaded!!.stepSize, 0.0001)
            assertEquals(20, loaded.totalWheelSteps)
            assertEquals(3, loaded.subStepsBetweenWholeNumbers)
            assertEquals(80, (loaded.totalWheelSteps / loaded.stepSize).toInt())
        }
        migratedDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun testDerivedStepFromLinesClicksPerTurnSnappingAndClamping() {
        assertEquals(0.25, UserGrinderEntity.stepSizeFromLines(3), 0.0001)
        assertEquals(0.5, UserGrinderEntity.stepSizeFromLines(1), 0.0001)
        assertEquals(0.1, UserGrinderEntity.stepSizeFromLines(9), 0.0001)
        assertEquals(80, UserGrinderEntity.computeClicksPerTurn(20, 0.25))

        val mignon = UserGrinderEntity.mignonSpecialitaDefault()
        assertEquals("Mignon Specialita", mignon.name)
        assertEquals(3, mignon.linesBetweenWholeNumbers)
        assertEquals(0.25, mignon.stepSize, 0.0001)
        assertEquals(20, mignon.numbersPerTurn)
        assertEquals(80, mignon.clicksPerTurn)
        assertEquals(0.0, mignon.minGrind, 0.0001)
        assertEquals(30.0, mignon.maxGrind, 0.0001)

        assertTrue(GrindTimeLearner.isValidGrindInput(2.25, step = 0.25, minGrind = 0.0, maxGrind = 30.0))
        assertFalse(GrindTimeLearner.isValidGrindInput(2.3, step = 0.25, minGrind = 0.0, maxGrind = 30.0))
        assertEquals(2.25, GrindTimeLearner.nearestValidGrind(2.3, step = 0.25, minGrind = 0.0, maxGrind = 30.0), 0.0001)
        assertEquals(30.0, GrindTimeLearner.nearestValidGrind(32.0, step = 0.25, minGrind = 0.0, maxGrind = 30.0), 0.0001)
        assertEquals(0.0, GrindTimeLearner.nearestValidGrind(-0.5, step = 0.25, minGrind = 0.0, maxGrind = 30.0), 0.0001)

        val profileAtBounds = LearnedGrinderProfile(
            grinderKey = "mignon specialita",
            grinderName = "Mignon Specialita",
            secondsPerGrindUnit = -10.27,
            sampleCount = 4,
            lastUpdated = 1_000L,
            grindStep = 0.25,
            minGrind = 0.0,
            maxGrind = 30.0,
            linesBetweenWholeNumbers = 3,
            numbersPerTurn = 20
        )
        val clampMin = GrindTimeLearner.suggestGrindAdjustment(
            measuredTimeSec = 15.0,
            targetTimeSec = 30.0,
            currentGrind = 0.25,
            profile = profileAtBounds
        )!!
        assertEquals(0.0, clampMin.suggestedGrind, 0.0001)
        assertEquals(1, clampMin.clicks)

        val alreadyMin = GrindTimeLearner.suggestGrindAdjustment(
            measuredTimeSec = 18.0,
            targetTimeSec = 30.0,
            currentGrind = 0.0,
            profile = profileAtBounds
        )!!
        assertEquals("At grinder min (0)", alreadyMin.summaryText)

        val clampMax = GrindTimeLearner.suggestGrindAdjustment(
            measuredTimeSec = 42.0,
            targetTimeSec = 28.0,
            currentGrind = 29.75,
            profile = profileAtBounds
        )!!
        assertEquals(30.0, clampMax.suggestedGrind, 0.0001)
        assertEquals("30 → wheel 10, turn 2", clampMax.wheelDisplayText)
    }

    @Test
    fun testWheelDisplayForTwentyPlusAndDirectionOverride() {
        assertEquals("22.5 → wheel 2.5, turn 2", GrindTimeLearner.formatWheelReading(22.5, 20))
        assertEquals("20 → wheel 0, turn 2", GrindTimeLearner.formatWheelReading(20.0, 20))
        assertEquals("41.25 → wheel 1.25, turn 3", GrindTimeLearner.formatWheelReading(41.25, 20))
        assertNull(GrindTimeLearner.formatWheelReading(19.75, 20))

        val highTurnProfile = LearnedGrinderProfile(
            grinderKey = "mignon specialita",
            grinderName = "Mignon Specialita",
            secondsPerGrindUnit = -10.27,
            sampleCount = 2,
            lastUpdated = 1_000L,
            grindStep = 0.25,
            minGrind = 0.0,
            maxGrind = 30.0,
            linesBetweenWholeNumbers = 3,
            numbersPerTurn = 20,
            directionOverride = UserGrinderEntity.DIRECTION_AUTO
        )
        val sugHigh = GrindTimeLearner.suggestGrindAdjustment(
            measuredTimeSec = 27.9,
            targetTimeSec = 30.0,
            currentGrind = 22.75,
            profile = highTurnProfile,
            actualYieldGrams = 41.6,
            targetYieldGrams = 40.0,
            doseGrams = 18.2
        )!!
        assertEquals(22.5, sugHigh.suggestedGrind, 0.0001)
        assertEquals("22.5 → wheel 2.5, turn 2", sugHigh.wheelDisplayText)

        // Direction label and override reversal check
        assertEquals("Higher number = coarser", GrindTimeLearner.formatDirectionLabel(-10.27, UserGrinderEntity.DIRECTION_AUTO))
        assertEquals(
            "Higher number = finer (override)",
            GrindTimeLearner.formatDirectionLabel(-10.27, UserGrinderEntity.DIRECTION_HIGHER_FINER)
        )
        val reversedProfile = highTurnProfile.copy(directionOverride = UserGrinderEntity.DIRECTION_HIGHER_FINER)
        val reversedSug = GrindTimeLearner.suggestGrindAdjustment(
            measuredTimeSec = 27.9,
            targetTimeSec = 30.0,
            currentGrind = 22.75,
            profile = reversedProfile,
            actualYieldGrams = 41.6,
            targetYieldGrams = 40.0,
            doseGrams = 18.2
        )!!
        assertEquals(GrindDirection.FINER, reversedSug.direction)
        assertEquals(23.0, reversedSug.suggestedGrind, 0.0001)
    }

    @Test
    fun testDefaultEquipmentModalWheelFieldsAndMignonPrefillUi() {
        var savedTuple: List<Any>? = null
        val mignon = UserGrinderEntity.mignonSpecialitaDefault()

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                DefaultEquipmentDialog(
                    preferredGrinder = "Mignon Specialita",
                    preferredMachine = "Lelit Anna",
                    rememberedGrinders = listOf("Mignon Specialita"),
                    rememberedMachines = listOf("Lelit Anna"),
                    onSavePreferredGrinder = {},
                    onSavePreferredMachine = {},
                    userGrinders = listOf(mignon),
                    onSaveGrinderSpec = { name, step, wheel, lines, minG, maxG, dir ->
                        savedTuple = listOf(name, step, wheel, lines, minG, maxG, dir)
                    },
                    onDismiss = {}
                )
            }
        }

        // Open grinder wheel spec modal
        composeRule.onNodeWithTag("btn_open_grinder_wheel_modal").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("input_settings_grinder_lines").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("input_settings_grinder_step_size").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("input_settings_grinder_wheel_steps").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("80 clicks per turn", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Higher number = coarser", substring = true).performScrollTo().assertIsDisplayed()

        // Change lines from 3 -> 1 => derived step 0.5 & 40 clicks per turn
        composeRule.onNodeWithTag("input_settings_grinder_lines").performScrollTo().performTextReplacement("1")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("40 clicks per turn", substring = true).performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("chip_grinder_dir_finer").performScrollTo().performClick()
        // Close modal
        composeRule.onNodeWithTag("btn_close_grinder_wheel_modal").performClick()
        composeRule.waitForIdle()

        // Save settings equipment
        composeRule.onNodeWithTag("btn_save_settings_equipment").performClick()
        composeRule.waitForIdle()

        assertNotNull(savedTuple)
        assertEquals("Mignon Specialita", savedTuple!![0])
        assertEquals(0.5, savedTuple!![1] as Double, 0.0001)
        assertEquals(20, savedTuple!![2])
        assertEquals(1, savedTuple!![3])
        assertEquals(0.0, savedTuple!![4] as Double, 0.0001)
        assertEquals(30.0, savedTuple!![5] as Double, 0.0001)
        assertEquals(UserGrinderEntity.DIRECTION_HIGHER_FINER, savedTuple!![6])
    }

    @Test
    fun testTwoGrindersDifferentLinesSaveIndependentlyUi() {
        val mignon = UserGrinderEntity.mignonSpecialitaDefault() // 3 lines
        val grindersState = androidx.compose.runtime.mutableStateOf(listOf(mignon))
        val preferredState = androidx.compose.runtime.mutableStateOf("Mignon Specialita")
        val savedList = mutableListOf<Triple<String, Double, Int>>()

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                DefaultEquipmentDialog(
                    preferredGrinder = preferredState.value,
                    preferredMachine = "Lelit Anna",
                    rememberedGrinders = listOf("Mignon Specialita"),
                    rememberedMachines = listOf("Lelit Anna"),
                    onSavePreferredGrinder = { preferredState.value = it },
                    onSavePreferredMachine = {},
                    userGrinders = grindersState.value,
                    onSaveGrinderSpec = { name, step, wheel, lines, minG, maxG, dir ->
                        savedList.add(Triple(name, step, lines))
                        preferredState.value = name
                        val key = GrindTimeLearner.normalizeKey(name)
                        val updated = UserGrinderEntity(
                            grinderKey = key,
                            name = name,
                            stepSize = step,
                            totalWheelSteps = wheel,
                            linesBetweenWholeNumbers = lines,
                            minGrind = minG,
                            maxGrind = maxG,
                            directionOverride = dir
                        )
                        grindersState.value = grindersState.value.filterNot { it.grinderKey == key } + updated
                    },
                    onDismiss = {}
                )
            }
        }

        // Switch name to a 2nd grinder, configure 4 lines (step 0.2), and save from wheel modal
        composeRule.onNodeWithTag("input_settings_preferred_grinder").performScrollTo().performTextReplacement("DF64 Gen 2")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_open_grinder_wheel_modal").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_settings_grinder_lines").performScrollTo().performTextReplacement("4")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_close_grinder_wheel_modal").performClick()
        composeRule.waitForIdle()

        // Confirm DF64 Gen 2 was saved with step=0.2 and lines=4, and Mignon Specialita keeps lines=3
        val df64 = grindersState.value.firstOrNull { it.name == "DF64 Gen 2" }
        val mignonStored = grindersState.value.firstOrNull { it.name == "Mignon Specialita" }
        assertNotNull(df64)
        assertNotNull(mignonStored)
        assertEquals(4, df64!!.linesBetweenWholeNumbers)
        assertEquals(0.2, df64.stepSize, 0.0001)
        assertEquals(3, mignonStored!!.linesBetweenWholeNumbers)
        assertEquals(0.25, mignonStored.stepSize, 0.0001)

        // Pressing main Save keeps 4 lines (not reverted to 3 lines)
        composeRule.onNodeWithTag("btn_save_settings_equipment").performClick()
        composeRule.waitForIdle()
        assertEquals(4, grindersState.value.first { it.name == "DF64 Gen 2" }.linesBetweenWholeNumbers)
        assertEquals(0.2, grindersState.value.first { it.name == "DF64 Gen 2" }.stepSize, 0.0001)
    }

    @Test
    fun testOffStepStopwatchWarningSnapAndWheelDisplayUi() {
        val mignon = UserGrinderEntity.mignonSpecialitaDefault()
        val grindState = androidx.compose.runtime.mutableStateOf("2.3")

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                StopwatchEspressoSection(
                    state = BrewStopwatchState(
                        mode = BrewStopwatchMode.ESPRESSO,
                        brewType = StopwatchBrewType.ESPRESSO,
                        isRunning = false,
                        doseGrams = "18.2",
                        espressoYieldGrams = "40",
                        espressoTargetTimeSec = "30",
                        espressoGrindSize = grindState.value,
                        activeGrinder = "Mignon Specialita"
                    ),
                    activeGrinderSpec = mignon,
                    onUpdateDose = {},
                    onUpdateYieldGrams = {},
                    onUpdateTargetTimeSec = {},
                    onUpdateGrindSize = { grindState.value = it },
                    onUpdateActualYieldGrams = {},
                    onRecordEspressoShot = {},
                    onResetEspressoShots = {},
                    onDeleteEspressoShot = { _, _ -> }
                )
            }
        }

        composeRule.onNodeWithTag("text_espresso_grind_step_warning").assertIsDisplayed()
        composeRule.onNodeWithText("nearest: 2.25", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("btn_snap_espresso_grind").performClick()
        composeRule.waitForIdle()
        assertEquals("2.25", grindState.value)

        // Setting 22.5 displays wheel reading 22.5 -> wheel 2.5, turn 2
        composeRule.runOnUiThread { grindState.value = "22.5" }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("text_stopwatch_grind_wheel_reading").assertIsDisplayed()
        composeRule.onNodeWithText("22.5 → wheel 2.5, turn 2").assertIsDisplayed()
    }

    @Test
    fun testRoomMigration20To21PreservesExistingGrindersLearningAndShots() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_20_21_test.db"
        context.deleteDatabase(dbName)

        val v20Helper = FrameworkSQLiteOpenHelperFactory().create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(20) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `coffees` (`id` TEXT NOT NULL, `roaster` TEXT NOT NULL, `name` TEXT NOT NULL, `originCountry` TEXT NOT NULL, `originZone` TEXT NOT NULL, `farm` TEXT NOT NULL, `altitude` TEXT NOT NULL, `origin` TEXT NOT NULL, `process` TEXT NOT NULL, `variety` TEXT NOT NULL, `notes` TEXT NOT NULL, `digitalPassportUrl` TEXT NOT NULL, `roastLevel` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `recipes` (`id` TEXT NOT NULL, `coffeeId` TEXT NOT NULL, `grinder` TEXT NOT NULL, `grinderType` TEXT NOT NULL, `grinderUpgrade` TEXT NOT NULL, `machine` TEXT NOT NULL, `dose` TEXT NOT NULL, `yieldMl` TEXT NOT NULL, `time` TEXT NOT NULL, `grindSetting` TEXT NOT NULL, `waterTemp` TEXT NOT NULL, `roast` TEXT NOT NULL, `notes` TEXT NOT NULL, `isPublic` INTEGER NOT NULL, `orderIndex` INTEGER NOT NULL, `recipeType` TEXT NOT NULL, `brewMethod` TEXT NOT NULL, `targetWaterMl` TEXT NOT NULL, `pourStagesJson` TEXT NOT NULL, `waterPpm` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`coffeeId`) REFERENCES `coffees`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_recipes_coffeeId` ON `recipes` (`coffeeId`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `roasters` (`name` TEXT NOT NULL, `bgHex` TEXT NOT NULL, `textHex` TEXT NOT NULL, `chipHex` TEXT NOT NULL, `orderIndex` INTEGER NOT NULL, PRIMARY KEY(`name`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `custom_regions` (`id` TEXT NOT NULL, `countryCanonical` TEXT NOT NULL, `regionCanonical` TEXT NOT NULL, `isCustom` INTEGER NOT NULL DEFAULT 1, `createdAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_custom_regions_countryCanonical_regionCanonical` ON `custom_regions` (`countryCanonical`, `regionCanonical`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `coffee_beans` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `roaster` TEXT NOT NULL, `roastLevel` TEXT NOT NULL, `origin` TEXT NOT NULL, `processingMethod` TEXT NOT NULL, `variety` TEXT NOT NULL, `altitude` TEXT NOT NULL, `notes` TEXT NOT NULL, `coffeeId` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `espresso_shot_history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `shotNumber` INTEGER NOT NULL, `totalMs` INTEGER NOT NULL, `firstDripMs` INTEGER, `doseGrams` TEXT NOT NULL, `targetYieldGrams` TEXT NOT NULL, `actualYieldGrams` TEXT NOT NULL, `grindSize` TEXT NOT NULL, `ratio` TEXT NOT NULL, `targetTimeSec` TEXT NOT NULL, `waterPpm` TEXT NOT NULL, `grinder` TEXT NOT NULL, `coffeeKey` TEXT NOT NULL, `coffeeName` TEXT NOT NULL, `coffeeOrigin` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `excludedFromLearning` INTEGER NOT NULL DEFAULT 0)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `grinder_learning` (`grinderKey` TEXT NOT NULL, `grinderName` TEXT NOT NULL, `secondsPerGrindUnit` REAL, `sampleCount` INTEGER NOT NULL, `grindStep` REAL NOT NULL, `minGrind` REAL NOT NULL, `lastUpdated` INTEGER NOT NULL, `baseSecondsPerGrindUnit` REAL, `baseSampleCount` INTEGER NOT NULL, `activeSessionKey` TEXT NOT NULL, `activeSessionLastTimestamp` INTEGER NOT NULL, PRIMARY KEY(`grinderKey`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `knowledge_room_entries` (`id` TEXT NOT NULL, `userEmail` TEXT NOT NULL, `entryKey` TEXT NOT NULL, `sourceType` TEXT NOT NULL, `skillCategory` TEXT NOT NULL, `title` TEXT NOT NULL, `content` TEXT NOT NULL, `tags` TEXT NOT NULL DEFAULT '', `updatedAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_knowledge_room_entries_userEmail` ON `knowledge_room_entries` (`userEmail`)")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_knowledge_room_entries_userEmail_entryKey` ON `knowledge_room_entries` (`userEmail`, `entryKey`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `user_token_accounts` (`userEmail` TEXT NOT NULL, `userUid` TEXT NOT NULL DEFAULT '', `displayName` TEXT NOT NULL DEFAULT '', `dailyTokenQuota` INTEGER NOT NULL DEFAULT 25000, `todayDateKey` TEXT NOT NULL DEFAULT '', `todayPromptTokens` INTEGER NOT NULL DEFAULT 0, `todayCompletionTokens` INTEGER NOT NULL DEFAULT 0, `todayTotalTokens` INTEGER NOT NULL DEFAULT 0, `lifetimePromptTokens` INTEGER NOT NULL DEFAULT 0, `lifetimeCompletionTokens` INTEGER NOT NULL DEFAULT 0, `lifetimeTotalTokens` INTEGER NOT NULL DEFAULT 0, `requestsToday` INTEGER NOT NULL DEFAULT 0, `lifetimeRequests` INTEGER NOT NULL DEFAULT 0, `lastScanAt` INTEGER NOT NULL DEFAULT 0, `updatedAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`userEmail`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `user_grinders` (`grinderKey` TEXT NOT NULL, `name` TEXT NOT NULL, `stepSize` REAL NOT NULL, `totalWheelSteps` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`grinderKey`))")

                        db.execSQL("INSERT INTO `user_grinders` VALUES ('lagom', 'Lagom P64', 0.5, 10, 5000)")
                        db.execSQL("INSERT INTO `grinder_learning` VALUES ('lagom', 'Lagom P64', -9.2, 3, 0.5, 0.0, 5000, NULL, 0, 'c1|lagom', 5000)")
                        db.execSQL("INSERT INTO `espresso_shot_history` VALUES (1, 1, 28500, 5200, '18.2', '40', '40.5', '2.5', '1 : 2.2', '28', '110', 'Lagom P64', 'c1', 'Uganda', 'Uganda', 5000, 0)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        v20Helper.writableDatabase.close()
        v20Helper.close()

        val migratedDb = androidx.room.Room.databaseBuilder(context, CoffeeDatabase::class.java, dbName)
            .addMigrations(*CoffeeDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        runBlocking {
            val lagom = migratedDb.userGrinderDao().getByKey("lagom")
            assertNotNull(lagom)
            assertEquals("Lagom P64", lagom!!.name)
            assertEquals(0.5, lagom.stepSize, 0.0001)
            assertEquals(10, lagom.totalWheelSteps)
            assertEquals(3, lagom.linesBetweenWholeNumbers)
            assertEquals(0.0, lagom.minGrind, 0.0001)
            assertEquals(30.0, lagom.maxGrind, 0.0001)

            val mignon = migratedDb.userGrinderDao().getByKey(UserGrinderEntity.MIGNON_SPECIALITA_KEY)
            assertNotNull(mignon)
            assertEquals("Mignon Specialita", mignon!!.name)
            assertEquals(0.25, mignon.stepSize, 0.0001)
            assertEquals(20, mignon.numbersPerTurn)
            assertEquals(80, mignon.clicksPerTurn)
            assertEquals(30.0, mignon.maxGrind, 0.0001)

            val lagomLearning = migratedDb.grinderLearningDao().getByKey("lagom")
            assertNotNull(lagomLearning)
            assertEquals(-9.2, lagomLearning!!.secondsPerGrindUnit!!, 0.0001)
            assertEquals(3, lagomLearning.sampleCount)
            assertEquals(30.0, lagomLearning.maxGrind, 0.0001)

            val shots = migratedDb.espressoShotHistoryDao().getRecentShotsList()
            assertEquals(1, shots.size)
            assertEquals("2.5", shots.first().grindSize)
            assertEquals("Uganda", shots.first().coffeeOrigin)
        }
        migratedDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun testNormalizedCoffeeIdentityMatchingAndExclusion() {
        val a = LearnerShot(grindSetting = 2.25, timeSec = 35.6, coffeeOrigin = " Éthiopia ", coffeeVariety = "Bourbon ", coffeeProcess = "Washed", grinder = "Mignon")
        val b = LearnerShot(grindSetting = 3.00, timeSec = 27.9, coffeeOrigin = "ethiopia", coffeeVariety = "bourbon", coffeeProcess = " washed ", grinder = "Mignon")
        val diffVariety = LearnerShot(grindSetting = 3.50, timeSec = 22.0, coffeeOrigin = "Ethiopia", coffeeVariety = "Geisha", coffeeProcess = "Washed", grinder = "Mignon")
        val diffProcess = LearnerShot(grindSetting = 3.50, timeSec = 22.0, coffeeOrigin = "Ethiopia", coffeeVariety = "Bourbon", coffeeProcess = "Natural", grinder = "Mignon")
        val diffName = LearnerShot(grindSetting = 3.50, timeSec = 22.0, coffeeOrigin = "Ethiopia", coffeeName = "Hambela", grinder = "Mignon")
        val nameWorka = LearnerShot(grindSetting = 2.50, timeSec = 33.0, coffeeOrigin = "Ethiopia", coffeeName = "Worka", grinder = "Mignon")

        assertTrue(GrindTimeLearner.shotsMatchCoffee(a, b))
        assertFalse(GrindTimeLearner.shotsMatchCoffee(a, diffVariety))
        assertFalse(GrindTimeLearner.shotsMatchCoffee(a, diffProcess))
        assertFalse(GrindTimeLearner.shotsMatchCoffee(nameWorka, diffName))

        // Target shot of Ethiopia + Geisha only has 1 shot -> falls back across Mignon coffees with mixed coffees low confidence
        val mixedEstimate = GrindTimeLearner.computeSessionSlope(
            rawShots = listOf(a, b, diffVariety),
            targetGrinder = "Mignon",
            grindStep = 0.25,
            targetShot = diffVariety
        )!!
        assertTrue(mixedEstimate.isMixedCoffeeFallback)
        assertEquals(ConfidenceLevel.LOW, mixedEstimate.confidence)
        assertEquals(2, mixedEstimate.sampleCount)
        assertEquals(-10.2666, mixedEstimate.slopeSecondsPerUnit, 0.05)

        // No-coffee shot in current session only groups with no-coffee session shots, never pulling in labeled shots
        val unlabeled = LearnerShot(grindSetting = 2.5, timeSec = 30.0, timestamp = 10_000L, grinder = "Mignon")
        val noCoffeeEstimate = GrindTimeLearner.computeSessionSlope(
            rawShots = listOf(a, b, unlabeled),
            targetGrinder = "Mignon",
            grindStep = 0.25,
            targetShot = unlabeled
        )
        assertNull(noCoffeeEstimate)
    }

    @Test
    fun testBasisLabelMixedFallbackAndMissingCoffeeInfoHintUi() {
        val shotA1 = EspressoShotRecord(
            shotNumber = 1, totalMs = 35_600L, doseGrams = "18.2", yieldGrams = "40",
            grindSize = "2.25", targetYieldGrams = "40", targetTimeSec = "30",
            grinder = "Mignon Specialita", coffeeOrigin = "Uganda", coffeeVariety = "SL28", coffeeProcess = "Washed",
            timestamp = 1_000L, id = 1L
        )
        val shotA2 = EspressoShotRecord(
            shotNumber = 2, totalMs = 27_900L, doseGrams = "18.2", yieldGrams = "41.6",
            grindSize = "3", targetYieldGrams = "40", targetTimeSec = "30",
            grinder = "Mignon Specialita", coffeeOrigin = "Uganda", coffeeVariety = "SL28", coffeeProcess = "Washed",
            timestamp = 2_000L, id = 2L
        )
        val sameEval = evaluateEspressoDialIn(
            BrewStopwatchState(
                mode = BrewStopwatchMode.ESPRESSO,
                brewType = StopwatchBrewType.ESPRESSO,
                espressoShots = listOf(shotA2, shotA1),
                activeGrinder = "Mignon Specialita"
            )
        )!!
        assertFalse(sameEval.isMixedCoffeeFallback)
        assertEquals("Compared with 2 shots of Uganda · SL28 · Washed", sameEval.basisText)
        assertNull(sameEval.coffeeInfoHint)

        // Third shot is a different coffee -> falls back to Mignon mixed coffees
        val shotB1 = EspressoShotRecord(
            shotNumber = 3, totalMs = 24_000L, doseGrams = "18.2", yieldGrams = "40",
            grindSize = "3.25", targetYieldGrams = "40", targetTimeSec = "30",
            grinder = "Mignon Specialita", coffeeOrigin = "Colombia", coffeeVariety = "Caturra", coffeeProcess = "Natural",
            timestamp = 3_000L, id = 3L
        )
        val mixedEval = evaluateEspressoDialIn(
            BrewStopwatchState(
                mode = BrewStopwatchMode.ESPRESSO,
                brewType = StopwatchBrewType.ESPRESSO,
                espressoShots = listOf(shotB1, shotA2, shotA1),
                activeGrinder = "Mignon Specialita"
            )
        )!!
        assertTrue(mixedEval.isMixedCoffeeFallback)
        assertTrue(mixedEval.learnedFooterLine!!.contains("mixed coffees, low confidence"))
        assertTrue(mixedEval.basisText!!.contains("Mixed coffees on Mignon Specialita"))

        // Shot with no coffee info -> renders missing coffee info hint
        val unlabeled1 = EspressoShotRecord(
            shotNumber = 1, totalMs = 35_600L, doseGrams = "18.2", yieldGrams = "40",
            grindSize = "2.25", targetYieldGrams = "40", targetTimeSec = "30",
            grinder = "Mignon Specialita", timestamp = 4_000L, id = 4L
        )
        val unlabeled2 = EspressoShotRecord(
            shotNumber = 2, totalMs = 27_900L, doseGrams = "18.2", yieldGrams = "41.6",
            grindSize = "3", targetYieldGrams = "40", targetTimeSec = "30",
            grinder = "Mignon Specialita", timestamp = 5_000L, id = 5L
        )
        val unlabeledEval = evaluateEspressoDialIn(
            BrewStopwatchState(
                mode = BrewStopwatchMode.ESPRESSO,
                brewType = StopwatchBrewType.ESPRESSO,
                espressoShots = listOf(unlabeled2, unlabeled1),
                activeGrinder = "Mignon Specialita"
            )
        )!!
        assertEquals("Add origin or variety so the app compares the right shots", unlabeledEval.coffeeInfoHint)

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    StopwatchEspressoAdviceCard(evaluation = unlabeledEval)
                }
            }
        }
        composeRule.onNodeWithTag("text_kpi_comparison_basis").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("text_kpi_coffee_info_hint").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Add origin or variety so the app compares the right shots").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun testEditShotCoffeeSectionAndPickFromMyCoffeesRecomputesGrouping() {
        val sampleCoffee = CoffeeEntity(
            id = "coffee-eth-1",
            roaster = "Morra Origini",
            name = "Worka Sakaro",
            origin = "Ethiopia",
            process = "Washed",
            variety = "Heirloom",
            notes = ""
        )
        val initialShot = EspressoShotRecord(
            shotNumber = 1,
            totalMs = 35_000L,
            doseGrams = "18",
            yieldGrams = "36",
            grindSize = "2.25",
            targetYieldGrams = "36",
            targetTimeSec = "28",
            grinder = "Mignon Specialita",
            timestamp = 1_000L,
            id = 10L
        )
        var savedShot: EspressoShotRecord? = null

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                EditEspressoShotDialog(
                    shot = initialShot,
                    allCoffees = listOf(CoffeeWithRecipes(coffee = sampleCoffee, recipes = emptyList())),
                    onSave = { savedShot = it },
                    onDismiss = {}
                )
            }
        }

        // Open coffee picker, select saved coffee, verify Coffee section fields populate
        composeRule.onNodeWithTag("btn_edit_shot_pick_coffee").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_pick_coffee_for_shot").assertIsDisplayed()
        composeRule.onNodeWithTag("pick_coffee_item_0").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("btn_edit_shot_save").performClick()
        composeRule.waitForIdle()

        assertNotNull(savedShot)
        assertEquals("coffee-eth-1", savedShot!!.coffeeKey)
        assertEquals("Morra Origini – Worka Sakaro", savedShot!!.coffeeName)
        assertEquals("Ethiopia", savedShot!!.coffeeOrigin)
        assertEquals("Heirloom", savedShot!!.coffeeVariety)
        assertEquals("Washed", savedShot!!.coffeeProcess)

        // ViewModel test: edit an existing shot without coffee info later -> recomputes group and suggestion
        val vm = CoffeeViewModel(ApplicationProvider.getApplicationContext<Application>())
        runBlocking {
            vm.setStopwatchBrewType(StopwatchBrewType.ESPRESSO)
            vm.updateStopwatchShotContext("Mignon Specialita", "", "")
            vm.updateStopwatchGrindSize("2.25")
            vm.updateStopwatchDose("18.2")
            vm.updateStopwatchYieldGrams("40")
            vm.updateStopwatchActualYieldGrams("40.8")
            vm.updateStopwatchTargetTimeSec("30")
            vm.setStopwatchElapsedForTest(35_600L)
            vm.recordEspressoShot()

            vm.updateStopwatchGrindSize("3")
            vm.updateStopwatchActualYieldGrams("41.6")
            vm.setStopwatchElapsedForTest(27_900L)
            vm.recordEspressoShot()
            delay(250)
            ShadowLooper.idleMainLooper()

            val latest = vm.stopwatchState.value.espressoShots.first()
            vm.editEspressoShot(
                latest.copy(
                    coffeeOrigin = "Kenya",
                    coffeeVariety = "SL28",
                    coffeeProcess = "Washed"
                )
            )
            delay(250)
            ShadowLooper.idleMainLooper()

            val afterOneEditEval = evaluateEspressoDialIn(vm.stopwatchState.value, vm.getActiveLearnedProfile())!!
            assertTrue(afterOneEditEval.isMixedCoffeeFallback)
            assertTrue(afterOneEditEval.basisText!!.contains("Mixed coffees on Mignon Specialita"))

            val firstShot = vm.stopwatchState.value.espressoShots.last()
            vm.editEspressoShot(
                firstShot.copy(
                    coffeeOrigin = "Kenya",
                    coffeeVariety = "SL28",
                    coffeeProcess = "Washed"
                )
            )
            delay(250)
            ShadowLooper.idleMainLooper()

            val afterBothEditedEval = evaluateEspressoDialIn(vm.stopwatchState.value, vm.getActiveLearnedProfile())!!
            assertFalse(afterBothEditedEval.isMixedCoffeeFallback)
            assertEquals("Compared with 2 shots of Kenya · SL28 · Washed", afterBothEditedEval.basisText)
        }
    }

    @Test
    fun testCompactCoffeeInfoExpandAndScreenAwakeBadgeWhileRunning() {
        val sampleCoffee = CoffeeEntity(
            id = "c-uga", roaster = "Morra", name = "Bukonzo",
            origin = "Uganda", process = "Natural", variety = "SL14", notes = ""
        )
        val runningState = androidx.compose.runtime.mutableStateOf(
            BrewStopwatchState(
                mode = BrewStopwatchMode.ESPRESSO,
                brewType = StopwatchBrewType.ESPRESSO,
                isRunning = true,
                elapsedMs = 4_200L,
                activeGrinder = "Mignon Specialita"
            )
        )

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                BrewStopwatchDialog(
                    state = runningState.value,
                    allCoffees = listOf(CoffeeWithRecipes(coffee = sampleCoffee, recipes = emptyList())),
                    onToggleRunning = { runningState.value = runningState.value.copy(isRunning = !runningState.value.isRunning) },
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
                    onPickCoffeeForShot = { picked ->
                        if (picked != null) {
                            runningState.value = runningState.value.copy(
                                activeCoffeeKey = picked.id,
                                activeCoffeeName = picked.name,
                                espressoOrigin = picked.origin,
                                espressoVariety = picked.variety,
                                espressoProcess = picked.process
                            )
                        }
                    }
                )
            }
        }

        // Running stopwatch shows Screen awake badge
        composeRule.onNodeWithTag("badge_stopwatch_screen_on").assertIsDisplayed()
        composeRule.onNodeWithText("Screen awake").assertIsDisplayed()

        // Expand compact Coffee info & pick from saved coffees
        composeRule.onNodeWithTag("btn_toggle_coffee_info").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_stopwatch_espresso_variety").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("input_stopwatch_espresso_process").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("input_stopwatch_espresso_coffee_name").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_pick_coffee_for_shot").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pick_coffee_item_0").performClick()
        composeRule.waitForIdle()
        assertEquals("Uganda", runningState.value.espressoOrigin)
        assertEquals("SL14", runningState.value.espressoVariety)
        assertEquals("Natural", runningState.value.espressoProcess)

        // Pausing hides Screen awake badge
        composeRule.onNodeWithTag("btn_stopwatch_start_pause").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("badge_stopwatch_screen_on").fetchSemanticsNodes().size)
    }

    @Test
    fun testRoomMigration21To22PreservesExistingShotsWithEmptyVarietyAndProcess() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_21_22_test.db"
        context.deleteDatabase(dbName)

        val v21Helper = FrameworkSQLiteOpenHelperFactory().create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(21) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `coffees` (`id` TEXT NOT NULL, `roaster` TEXT NOT NULL, `name` TEXT NOT NULL, `originCountry` TEXT NOT NULL, `originZone` TEXT NOT NULL, `farm` TEXT NOT NULL, `altitude` TEXT NOT NULL, `origin` TEXT NOT NULL, `process` TEXT NOT NULL, `variety` TEXT NOT NULL, `notes` TEXT NOT NULL, `digitalPassportUrl` TEXT NOT NULL, `roastLevel` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `recipes` (`id` TEXT NOT NULL, `coffeeId` TEXT NOT NULL, `grinder` TEXT NOT NULL, `grinderType` TEXT NOT NULL, `grinderUpgrade` TEXT NOT NULL, `machine` TEXT NOT NULL, `dose` TEXT NOT NULL, `yieldMl` TEXT NOT NULL, `time` TEXT NOT NULL, `grindSetting` TEXT NOT NULL, `waterTemp` TEXT NOT NULL, `roast` TEXT NOT NULL, `notes` TEXT NOT NULL, `isPublic` INTEGER NOT NULL, `orderIndex` INTEGER NOT NULL, `recipeType` TEXT NOT NULL, `brewMethod` TEXT NOT NULL, `targetWaterMl` TEXT NOT NULL, `pourStagesJson` TEXT NOT NULL, `waterPpm` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`coffeeId`) REFERENCES `coffees`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_recipes_coffeeId` ON `recipes` (`coffeeId`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `roasters` (`name` TEXT NOT NULL, `bgHex` TEXT NOT NULL, `textHex` TEXT NOT NULL, `chipHex` TEXT NOT NULL, `orderIndex` INTEGER NOT NULL, PRIMARY KEY(`name`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `custom_regions` (`id` TEXT NOT NULL, `countryCanonical` TEXT NOT NULL, `regionCanonical` TEXT NOT NULL, `isCustom` INTEGER NOT NULL DEFAULT 1, `createdAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_custom_regions_countryCanonical_regionCanonical` ON `custom_regions` (`countryCanonical`, `regionCanonical`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `coffee_beans` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `roaster` TEXT NOT NULL, `roastLevel` TEXT NOT NULL, `origin` TEXT NOT NULL, `processingMethod` TEXT NOT NULL, `variety` TEXT NOT NULL, `altitude` TEXT NOT NULL, `notes` TEXT NOT NULL, `coffeeId` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `espresso_shot_history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `shotNumber` INTEGER NOT NULL, `totalMs` INTEGER NOT NULL, `firstDripMs` INTEGER, `doseGrams` TEXT NOT NULL, `targetYieldGrams` TEXT NOT NULL, `actualYieldGrams` TEXT NOT NULL, `grindSize` TEXT NOT NULL, `ratio` TEXT NOT NULL, `targetTimeSec` TEXT NOT NULL, `waterPpm` TEXT NOT NULL, `grinder` TEXT NOT NULL, `coffeeKey` TEXT NOT NULL, `coffeeName` TEXT NOT NULL, `coffeeOrigin` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `excludedFromLearning` INTEGER NOT NULL DEFAULT 0)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `grinder_learning` (`grinderKey` TEXT NOT NULL, `grinderName` TEXT NOT NULL, `secondsPerGrindUnit` REAL, `sampleCount` INTEGER NOT NULL, `grindStep` REAL NOT NULL, `minGrind` REAL NOT NULL, `lastUpdated` INTEGER NOT NULL, `baseSecondsPerGrindUnit` REAL, `baseSampleCount` INTEGER NOT NULL, `activeSessionKey` TEXT NOT NULL, `activeSessionLastTimestamp` INTEGER NOT NULL, `linesBetweenWholeNumbers` INTEGER NOT NULL DEFAULT 3, `numbersPerTurn` INTEGER NOT NULL DEFAULT 20, `maxGrind` REAL NOT NULL DEFAULT 30.0, `directionOverride` TEXT NOT NULL DEFAULT '', PRIMARY KEY(`grinderKey`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `knowledge_room_entries` (`id` TEXT NOT NULL, `userEmail` TEXT NOT NULL, `entryKey` TEXT NOT NULL, `sourceType` TEXT NOT NULL, `skillCategory` TEXT NOT NULL, `title` TEXT NOT NULL, `content` TEXT NOT NULL, `tags` TEXT NOT NULL DEFAULT '', `updatedAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_knowledge_room_entries_userEmail` ON `knowledge_room_entries` (`userEmail`)")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_knowledge_room_entries_userEmail_entryKey` ON `knowledge_room_entries` (`userEmail`, `entryKey`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `user_token_accounts` (`userEmail` TEXT NOT NULL, `userUid` TEXT NOT NULL DEFAULT '', `displayName` TEXT NOT NULL DEFAULT '', `dailyTokenQuota` INTEGER NOT NULL DEFAULT 25000, `todayDateKey` TEXT NOT NULL DEFAULT '', `todayPromptTokens` INTEGER NOT NULL DEFAULT 0, `todayCompletionTokens` INTEGER NOT NULL DEFAULT 0, `todayTotalTokens` INTEGER NOT NULL DEFAULT 0, `lifetimePromptTokens` INTEGER NOT NULL DEFAULT 0, `lifetimeCompletionTokens` INTEGER NOT NULL DEFAULT 0, `lifetimeTotalTokens` INTEGER NOT NULL DEFAULT 0, `requestsToday` INTEGER NOT NULL DEFAULT 0, `lifetimeRequests` INTEGER NOT NULL DEFAULT 0, `lastScanAt` INTEGER NOT NULL DEFAULT 0, `updatedAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`userEmail`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `user_grinders` (`grinderKey` TEXT NOT NULL, `name` TEXT NOT NULL, `stepSize` REAL NOT NULL, `totalWheelSteps` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `linesBetweenWholeNumbers` INTEGER NOT NULL DEFAULT 3, `minGrind` REAL NOT NULL DEFAULT 0.0, `maxGrind` REAL NOT NULL DEFAULT 30.0, `directionOverride` TEXT NOT NULL DEFAULT '', PRIMARY KEY(`grinderKey`))")

                        db.execSQL("INSERT INTO `espresso_shot_history` VALUES (7, 3, 29400, 4800, '18.2', '40', '40.1', '2.75', '1 : 2.2', '30', '95', 'Mignon Specialita', 'c-eth', 'Worka', 'Ethiopia', 9000, 0)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        v21Helper.writableDatabase.close()
        v21Helper.close()

        val migratedDb = androidx.room.Room.databaseBuilder(context, CoffeeDatabase::class.java, dbName)
            .addMigrations(*CoffeeDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        runBlocking {
            val shots = migratedDb.espressoShotHistoryDao().getRecentShotsList()
            assertEquals(1, shots.size)
            val s = shots.first()
            assertEquals(7L, s.id)
            assertEquals("Ethiopia", s.coffeeOrigin)
            assertEquals("Worka", s.coffeeName)
            assertEquals("", s.coffeeVariety)
            assertEquals("", s.coffeeProcess)

            // Can update existing shot later with variety and process
            migratedDb.espressoShotHistoryDao().updateShot(s.copy(coffeeVariety = "Heirloom", coffeeProcess = "Washed"))
            val updated = migratedDb.espressoShotHistoryDao().getRecentShotsList().first()
            assertEquals("Heirloom", updated.coffeeVariety)
            assertEquals("Washed", updated.coffeeProcess)
        }
        migratedDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun testRoomMigration22To23AddsWaterTempColumnAndPreservesShots() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_22_23_test.db"
        context.deleteDatabase(dbName)

        val v22Helper = FrameworkSQLiteOpenHelperFactory().create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(22) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `coffees` (`id` TEXT NOT NULL, `roaster` TEXT NOT NULL, `name` TEXT NOT NULL, `originCountry` TEXT NOT NULL, `originZone` TEXT NOT NULL, `farm` TEXT NOT NULL, `altitude` TEXT NOT NULL, `origin` TEXT NOT NULL, `process` TEXT NOT NULL, `variety` TEXT NOT NULL, `notes` TEXT NOT NULL, `digitalPassportUrl` TEXT NOT NULL, `roastLevel` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `recipes` (`id` TEXT NOT NULL, `coffeeId` TEXT NOT NULL, `grinder` TEXT NOT NULL, `grinderType` TEXT NOT NULL, `grinderUpgrade` TEXT NOT NULL, `machine` TEXT NOT NULL, `dose` TEXT NOT NULL, `yieldMl` TEXT NOT NULL, `time` TEXT NOT NULL, `grindSetting` TEXT NOT NULL, `waterTemp` TEXT NOT NULL, `roast` TEXT NOT NULL, `notes` TEXT NOT NULL, `isPublic` INTEGER NOT NULL, `orderIndex` INTEGER NOT NULL, `recipeType` TEXT NOT NULL, `brewMethod` TEXT NOT NULL, `targetWaterMl` TEXT NOT NULL, `pourStagesJson` TEXT NOT NULL, `waterPpm` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`coffeeId`) REFERENCES `coffees`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_recipes_coffeeId` ON `recipes` (`coffeeId`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `roasters` (`name` TEXT NOT NULL, `bgHex` TEXT NOT NULL, `textHex` TEXT NOT NULL, `chipHex` TEXT NOT NULL, `orderIndex` INTEGER NOT NULL, PRIMARY KEY(`name`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `custom_regions` (`id` TEXT NOT NULL, `countryCanonical` TEXT NOT NULL, `regionCanonical` TEXT NOT NULL, `isCustom` INTEGER NOT NULL DEFAULT 1, `createdAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_custom_regions_countryCanonical_regionCanonical` ON `custom_regions` (`countryCanonical`, `regionCanonical`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `coffee_beans` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `roaster` TEXT NOT NULL, `roastLevel` TEXT NOT NULL, `origin` TEXT NOT NULL, `processingMethod` TEXT NOT NULL, `variety` TEXT NOT NULL, `altitude` TEXT NOT NULL, `notes` TEXT NOT NULL, `coffeeId` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `espresso_shot_history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `shotNumber` INTEGER NOT NULL, `totalMs` INTEGER NOT NULL, `firstDripMs` INTEGER, `doseGrams` TEXT NOT NULL, `targetYieldGrams` TEXT NOT NULL, `actualYieldGrams` TEXT NOT NULL, `grindSize` TEXT NOT NULL, `ratio` TEXT NOT NULL, `targetTimeSec` TEXT NOT NULL, `waterPpm` TEXT NOT NULL, `grinder` TEXT NOT NULL, `coffeeKey` TEXT NOT NULL, `coffeeName` TEXT NOT NULL, `coffeeOrigin` TEXT NOT NULL, `coffeeVariety` TEXT NOT NULL, `coffeeProcess` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `excludedFromLearning` INTEGER NOT NULL DEFAULT 0)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `grinder_learning` (`grinderKey` TEXT NOT NULL, `grinderName` TEXT NOT NULL, `secondsPerGrindUnit` REAL, `sampleCount` INTEGER NOT NULL, `grindStep` REAL NOT NULL, `minGrind` REAL NOT NULL, `lastUpdated` INTEGER NOT NULL, `baseSecondsPerGrindUnit` REAL, `baseSampleCount` INTEGER NOT NULL, `activeSessionKey` TEXT NOT NULL, `activeSessionLastTimestamp` INTEGER NOT NULL, `linesBetweenWholeNumbers` INTEGER NOT NULL DEFAULT 3, `numbersPerTurn` INTEGER NOT NULL DEFAULT 20, `maxGrind` REAL NOT NULL DEFAULT 30.0, `directionOverride` TEXT NOT NULL DEFAULT '', PRIMARY KEY(`grinderKey`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `knowledge_room_entries` (`id` TEXT NOT NULL, `userEmail` TEXT NOT NULL, `entryKey` TEXT NOT NULL, `sourceType` TEXT NOT NULL, `skillCategory` TEXT NOT NULL, `title` TEXT NOT NULL, `content` TEXT NOT NULL, `tags` TEXT NOT NULL DEFAULT '', `updatedAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_knowledge_room_entries_userEmail` ON `knowledge_room_entries` (`userEmail`)")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_knowledge_room_entries_userEmail_entryKey` ON `knowledge_room_entries` (`userEmail`, `entryKey`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `user_token_accounts` (`userEmail` TEXT NOT NULL, `userUid` TEXT NOT NULL DEFAULT '', `displayName` TEXT NOT NULL DEFAULT '', `dailyTokenQuota` INTEGER NOT NULL DEFAULT 25000, `todayDateKey` TEXT NOT NULL DEFAULT '', `todayPromptTokens` INTEGER NOT NULL DEFAULT 0, `todayCompletionTokens` INTEGER NOT NULL DEFAULT 0, `todayTotalTokens` INTEGER NOT NULL DEFAULT 0, `lifetimePromptTokens` INTEGER NOT NULL DEFAULT 0, `lifetimeCompletionTokens` INTEGER NOT NULL DEFAULT 0, `lifetimeTotalTokens` INTEGER NOT NULL DEFAULT 0, `requestsToday` INTEGER NOT NULL DEFAULT 0, `lifetimeRequests` INTEGER NOT NULL DEFAULT 0, `lastScanAt` INTEGER NOT NULL DEFAULT 0, `updatedAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`userEmail`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `user_grinders` (`grinderKey` TEXT NOT NULL, `name` TEXT NOT NULL, `stepSize` REAL NOT NULL, `totalWheelSteps` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `linesBetweenWholeNumbers` INTEGER NOT NULL DEFAULT 3, `minGrind` REAL NOT NULL DEFAULT 0.0, `maxGrind` REAL NOT NULL DEFAULT 30.0, `directionOverride` TEXT NOT NULL DEFAULT '', PRIMARY KEY(`grinderKey`))")

                        db.execSQL("INSERT INTO `espresso_shot_history` VALUES (11, 1, 28500, 4200, '18', '36', '36.2', '2.25', '1 : 2', '28', '90', 'Mignon Specialita', 'c-eth', 'Worka', 'Ethiopia', 'Heirloom', 'Washed', 12000, 0)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        v22Helper.writableDatabase.close()
        v22Helper.close()

        val migratedDb = androidx.room.Room.databaseBuilder(context, CoffeeDatabase::class.java, dbName)
            .addMigrations(*CoffeeDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        runBlocking {
            val shots = migratedDb.espressoShotHistoryDao().getRecentShotsList()
            assertEquals(1, shots.size)
            val existing = shots.first()
            assertEquals(11L, existing.id)
            assertEquals("Worka", existing.coffeeName)
            assertEquals("", existing.waterTemp)

            migratedDb.espressoShotHistoryDao().updateShot(existing.copy(waterTemp = "93°C"))
            val updated = migratedDb.espressoShotHistoryDao().getRecentShotsList().first()
            assertEquals("93°C", updated.waterTemp)
        }
        migratedDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun testHalfClickSuggestionSecondsImpactAndHistoryCommonPointsUi() {
        val profile = LearnedGrinderProfile(
            grinderKey = "mignon specialita",
            grinderName = "Mignon Specialita",
            secondsPerGrindUnit = -20.0,
            sampleCount = 3,
            lastUpdated = 5_000L,
            grindStep = 0.25,
            minGrind = 0.0,
            maxGrind = 30.0
        )
        val halfClickSug = GrindTimeLearner.suggestGrindAdjustment(
            measuredTimeSec = 30.5,
            targetTimeSec = 28.0,
            currentGrind = 2.25,
            profile = profile
        )!!
        assertEquals(0.5, halfClickSug.clickCount, 0.0001)
        assertEquals("0.5", halfClickSug.clicksDisplayText)
        assertEquals(2.375, halfClickSug.suggestedGrind, 0.0001)
        assertEquals(5.0, halfClickSug.stepTimeImpactSec, 0.001)
        assertEquals(2.5, halfClickSug.halfStepTimeImpactSec, 0.001)
        assertTrue(GrindTimeLearner.isHalfClickGrindInput(2.375, step = 0.25, minGrind = 0.0, maxGrind = 30.0))
        assertFalse(GrindTimeLearner.isHalfClickGrindInput(2.25, step = 0.25, minGrind = 0.0, maxGrind = 30.0))

        // 1 session shot (Uganda) + 1 matching history shot (Uganda, Mignon Specialita) -> history common points cohort activates
        val sessionShot = EspressoShotRecord(
            id = 102L,
            shotNumber = 1,
            totalMs = 30_500L,
            firstDripMs = 4_500L,
            doseGrams = "18",
            yieldGrams = "36",
            grindSize = "2.25",
            targetYieldGrams = "36",
            ratio = "1 : 2",
            targetTimeSec = "28",
            waterTemp = "93°C",
            grinder = "Mignon Specialita",
            coffeeKey = "c-uga",
            coffeeName = "Uganda",
            coffeeOrigin = "Uganda",
            timestamp = 20_000L
        )
        val historyShot = EspressoShotRecord(
            id = 101L,
            shotNumber = 1,
            totalMs = 25_500L,
            firstDripMs = 4_000L,
            doseGrams = "18",
            yieldGrams = "36",
            grindSize = "2.50",
            targetYieldGrams = "36",
            ratio = "1 : 2",
            targetTimeSec = "28",
            waterTemp = "93°C",
            grinder = "Mignon Specialita",
            coffeeKey = "c-uga",
            coffeeName = "Uganda",
            coffeeOrigin = "Uganda",
            timestamp = 10_000L
        )
        val eval = evaluateEspressoDialIn(
            state = BrewStopwatchState(
                mode = BrewStopwatchMode.ESPRESSO,
                brewType = StopwatchBrewType.ESPRESSO,
                isRunning = false,
                elapsedMs = 30_500L,
                doseGrams = "18",
                espressoYieldGrams = "36",
                espressoActualYieldGrams = "36",
                espressoTargetTimeSec = "28",
                espressoGrindSize = "2.25",
                waterTemp = "93",
                activeGrinder = "Mignon Specialita",
                activeCoffeeKey = "c-uga",
                activeCoffeeName = "Uganda",
                espressoOrigin = "Uganda",
                espressoShots = listOf(sessionShot),
                shotHistory = listOf(sessionShot, historyShot)
            ),
            learnedProfile = null
        )!!

        assertNotNull(eval.grindSuggestion)
        assertEquals("0.5", eval.grindSuggestion!!.clicksDisplayText)
        assertEquals(2.375, eval.grindSuggestion!!.suggestedGrind, 0.0001)
        assertTrue(eval.sessionLearningLine!!.startsWith("1. Session shots:"))
        assertTrue(eval.combinedLearningLine!!.startsWith("2. Session + history ("))
        assertTrue(eval.combinedLearningLine!!.contains("≈ 5 s per click"))

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    StopwatchEspressoAdviceCard(evaluation = eval)
                }
            }
        }

        composeRule.onNodeWithTag("text_kpi_click_definition").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("chip_kpi_move_impact").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("text_kpi_click_seconds_impact").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Apply 2.375").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("text_kpi_calc_session_line").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("text_kpi_calc_history_line").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun testCrossDayShotHistoryNeverSuggestsCoarserWhenNeedingFiner() {
        val dayMs = 24L * 60L * 60L * 1000L
        val baseDec3 = 1_764_747_180_000L // Dec 3

        val historyDec3 = EspressoShotRecord(
            id = 1L, shotNumber = 1, totalMs = 30_400L, firstDripMs = 3_400L,
            doseGrams = "18", yieldGrams = "40", grindSize = "3", targetYieldGrams = "40",
            targetTimeSec = "29", grinder = "Mignon Specialita",
            coffeeKey = "c-bugisu", coffeeName = "Morra Origini – Uganda Bugisu",
            coffeeOrigin = "Uganda", coffeeVariety = "Bourbon, SL28", coffeeProcess = "Washed",
            timestamp = baseDec3
        )
        val historyDec4a = EspressoShotRecord(
            id = 2L, shotNumber = 1, totalMs = 30_000L, firstDripMs = 3_600L,
            doseGrams = "18.2", yieldGrams = "41.2", grindSize = "2.9", targetYieldGrams = "40",
            targetTimeSec = "29", grinder = "Mignon Specialita",
            coffeeKey = "c-bugisu", coffeeName = "Morra Origini – Uganda Bugisu",
            coffeeOrigin = "Uganda", coffeeVariety = "Bourbon, SL28", coffeeProcess = "Washed",
            timestamp = baseDec3 + dayMs
        )
        val historyDec4b = historyDec4a.copy(
            id = 3L, shotNumber = 2, totalMs = 29_800L, firstDripMs = 3_700L,
            yieldGrams = "40.5", timestamp = baseDec3 + dayMs + 420_000L
        )
        val historyDec5 = EspressoShotRecord(
            id = 4L, shotNumber = 1, totalMs = 32_300L, firstDripMs = 3_700L,
            doseGrams = "18.2", yieldGrams = "40.4", grindSize = "2.9", targetYieldGrams = "40",
            targetTimeSec = "30", grinder = "Mignon Specialita",
            coffeeKey = "c-bugisu", coffeeName = "Morra Origini – Uganda Bugisu",
            coffeeOrigin = "Uganda", coffeeVariety = "Bourbon, SL28", coffeeProcess = "Washed",
            timestamp = baseDec3 + 2 * dayMs + 2_200_000L
        )

        // Today (Dec 6): shots ran faster (25.7s - 27.2s) than Dec 3-5 due to bean aging
        val dec6Base = baseDec3 + 3 * dayMs + 3_000_000L
        val session1 = EspressoShotRecord(
            id = 5L, shotNumber = 1, totalMs = 27_000L, firstDripMs = 3_300L,
            doseGrams = "18.2", yieldGrams = "40.3", grindSize = "3", targetYieldGrams = "40",
            targetTimeSec = "30", grinder = "Mignon Specialita",
            coffeeKey = "c-bugisu", coffeeName = "Morra Origini – Uganda Bugisu",
            coffeeOrigin = "Uganda", coffeeVariety = "Bourbon, SL28", coffeeProcess = "Washed",
            timestamp = dec6Base
        )
        val session2 = session1.copy(
            id = 6L, shotNumber = 2, totalMs = 25_700L, firstDripMs = 3_700L,
            yieldGrams = "41.9", grindSize = "2.9", timestamp = dec6Base + 480_000L
        )
        val session3 = session1.copy(
            id = 7L, shotNumber = 3, totalMs = 27_200L, firstDripMs = 3_700L,
            yieldGrams = "41", grindSize = "2.75", timestamp = dec6Base + 960_000L
        )

        val allShots = listOf(session3, session2, session1, historyDec5, historyDec4b, historyDec4a, historyDec3)
        // Even with DIRECTION_AUTO (existing DB rows), cross-day drift must NEVER recommend 3 (coarser) when finer is needed
        val autoSpec = UserGrinderEntity.mignonSpecialitaDefault().copy(directionOverride = UserGrinderEntity.DIRECTION_AUTO)
        val evalAuto = evaluateEspressoDialIn(
            state = BrewStopwatchState(
                mode = BrewStopwatchMode.ESPRESSO,
                brewType = StopwatchBrewType.ESPRESSO,
                isRunning = false,
                elapsedMs = 27_200L,
                doseGrams = "18.2",
                espressoYieldGrams = "40",
                espressoActualYieldGrams = "41",
                espressoTargetTimeSec = "30",
                espressoGrindSize = "2.75",
                activeGrinder = "Mignon Specialita",
                activeCoffeeKey = "c-bugisu",
                activeCoffeeName = "Morra Origini – Uganda Bugisu",
                espressoOrigin = "Uganda",
                espressoVariety = "Bourbon, SL28",
                espressoProcess = "Washed",
                espressoShots = listOf(session3, session2, session1),
                shotHistory = allShots
            ),
            learnedProfile = null,
            grinderSpec = autoSpec
        )!!
        assertEquals("Grind finer", evalAuto.primaryGrindLine)
        assertNull(evalAuto.grindSuggestion)

        // Default Mignon Specialita directionOverride is Higher = coarser
        assertEquals(
            UserGrinderEntity.DIRECTION_HIGHER_COARSER,
            UserGrinderEntity.mignonSpecialitaDefault().directionOverride
        )

        // Single-shot today (2.75 @ 27.2s) vs yesterday (2.9 @ 32.3s) under DIRECTION_AUTO also must NOT invert to 3
        val singleTodayEval = evaluateEspressoDialIn(
            state = BrewStopwatchState(
                mode = BrewStopwatchMode.ESPRESSO,
                brewType = StopwatchBrewType.ESPRESSO,
                isRunning = false,
                elapsedMs = 27_200L,
                doseGrams = "18.2",
                espressoYieldGrams = "40",
                espressoActualYieldGrams = "41",
                espressoTargetTimeSec = "30",
                espressoGrindSize = "2.75",
                activeGrinder = "Mignon Specialita",
                activeCoffeeKey = "c-bugisu",
                activeCoffeeName = "Morra Origini – Uganda Bugisu",
                espressoOrigin = "Uganda",
                espressoVariety = "Bourbon, SL28",
                espressoProcess = "Washed",
                espressoShots = listOf(session3),
                shotHistory = listOf(session3, historyDec5)
            ),
            learnedProfile = null,
            grinderSpec = autoSpec
        )!!
        assertEquals("Grind finer", singleTodayEval.primaryGrindLine)
        assertNull(singleTodayEval.grindSuggestion)

        // When a 4th shot today at 2.5 pulls 31.0s, same-session learning kicks in cleanly and suggests finer < 2.75 if fast
        val session4 = session1.copy(
            id = 8L, shotNumber = 4, totalMs = 31_000L, firstDripMs = 4_200L,
            yieldGrams = "40", grindSize = "2.5", timestamp = dec6Base + 1_440_000L
        )
        val afterFourthEval = evaluateEspressoDialIn(
            state = BrewStopwatchState(
                mode = BrewStopwatchMode.ESPRESSO,
                brewType = StopwatchBrewType.ESPRESSO,
                isRunning = false,
                elapsedMs = 31_000L,
                doseGrams = "18.2",
                espressoYieldGrams = "40",
                espressoActualYieldGrams = "40",
                espressoTargetTimeSec = "30",
                espressoGrindSize = "2.5",
                activeGrinder = "Mignon Specialita",
                activeCoffeeKey = "c-bugisu",
                activeCoffeeName = "Morra Origini – Uganda Bugisu",
                espressoOrigin = "Uganda",
                espressoVariety = "Bourbon, SL28",
                espressoProcess = "Washed",
                espressoShots = listOf(session4, session3, session2, session1),
                shotHistory = listOf(session4) + allShots
            ),
            learnedProfile = null,
            grinderSpec = UserGrinderEntity.mignonSpecialitaDefault()
        )!!
        assertTrue(afterFourthEval.isOnTarget)
        assertTrue(afterFourthEval.grindSuggestion!!.secondsPerGrindUnit < 0.0)
    }

    @Test
    fun testRoomMigration23To24AddsZeroPointOffsetColumnsAndDefaults() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_23_24_test.db"
        context.deleteDatabase(dbName)

        val v23Helper = FrameworkSQLiteOpenHelperFactory().create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(23) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `coffees` (`id` TEXT NOT NULL, `roaster` TEXT NOT NULL, `name` TEXT NOT NULL, `originCountry` TEXT NOT NULL, `originZone` TEXT NOT NULL, `farm` TEXT NOT NULL, `altitude` TEXT NOT NULL, `origin` TEXT NOT NULL, `process` TEXT NOT NULL, `variety` TEXT NOT NULL, `notes` TEXT NOT NULL, `digitalPassportUrl` TEXT NOT NULL, `roastLevel` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `recipes` (`id` TEXT NOT NULL, `coffeeId` TEXT NOT NULL, `grinder` TEXT NOT NULL, `grinderType` TEXT NOT NULL, `grinderUpgrade` TEXT NOT NULL, `machine` TEXT NOT NULL, `dose` TEXT NOT NULL, `yieldMl` TEXT NOT NULL, `time` TEXT NOT NULL, `grindSetting` TEXT NOT NULL, `waterTemp` TEXT NOT NULL, `roast` TEXT NOT NULL, `notes` TEXT NOT NULL, `isPublic` INTEGER NOT NULL, `orderIndex` INTEGER NOT NULL, `recipeType` TEXT NOT NULL, `brewMethod` TEXT NOT NULL, `targetWaterMl` TEXT NOT NULL, `pourStagesJson` TEXT NOT NULL, `waterPpm` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`coffeeId`) REFERENCES `coffees`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_recipes_coffeeId` ON `recipes` (`coffeeId`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `roasters` (`name` TEXT NOT NULL, `bgHex` TEXT NOT NULL, `textHex` TEXT NOT NULL, `chipHex` TEXT NOT NULL, `orderIndex` INTEGER NOT NULL, PRIMARY KEY(`name`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `custom_regions` (`id` TEXT NOT NULL, `countryCanonical` TEXT NOT NULL, `regionCanonical` TEXT NOT NULL, `isCustom` INTEGER NOT NULL DEFAULT 1, `createdAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_custom_regions_countryCanonical_regionCanonical` ON `custom_regions` (`countryCanonical`, `regionCanonical`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `coffee_beans` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `roaster` TEXT NOT NULL, `roastLevel` TEXT NOT NULL, `origin` TEXT NOT NULL, `processingMethod` TEXT NOT NULL, `variety` TEXT NOT NULL, `altitude` TEXT NOT NULL, `notes` TEXT NOT NULL, `coffeeId` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `espresso_shot_history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `shotNumber` INTEGER NOT NULL, `totalMs` INTEGER NOT NULL, `firstDripMs` INTEGER, `doseGrams` TEXT NOT NULL, `targetYieldGrams` TEXT NOT NULL, `actualYieldGrams` TEXT NOT NULL, `grindSize` TEXT NOT NULL, `ratio` TEXT NOT NULL, `targetTimeSec` TEXT NOT NULL, `waterPpm` TEXT NOT NULL, `grinder` TEXT NOT NULL, `coffeeKey` TEXT NOT NULL, `coffeeName` TEXT NOT NULL, `coffeeOrigin` TEXT NOT NULL, `coffeeVariety` TEXT NOT NULL, `coffeeProcess` TEXT NOT NULL, `waterTemp` TEXT NOT NULL DEFAULT '', `timestamp` INTEGER NOT NULL, `excludedFromLearning` INTEGER NOT NULL DEFAULT 0)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `grinder_learning` (`grinderKey` TEXT NOT NULL, `grinderName` TEXT NOT NULL, `secondsPerGrindUnit` REAL, `sampleCount` INTEGER NOT NULL, `grindStep` REAL NOT NULL, `minGrind` REAL NOT NULL, `lastUpdated` INTEGER NOT NULL, `baseSecondsPerGrindUnit` REAL, `baseSampleCount` INTEGER NOT NULL, `activeSessionKey` TEXT NOT NULL, `activeSessionLastTimestamp` INTEGER NOT NULL, `linesBetweenWholeNumbers` INTEGER NOT NULL DEFAULT 3, `numbersPerTurn` INTEGER NOT NULL DEFAULT 20, `maxGrind` REAL NOT NULL DEFAULT 30.0, `directionOverride` TEXT NOT NULL DEFAULT '', PRIMARY KEY(`grinderKey`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `knowledge_room_entries` (`id` TEXT NOT NULL, `userEmail` TEXT NOT NULL, `entryKey` TEXT NOT NULL, `sourceType` TEXT NOT NULL, `skillCategory` TEXT NOT NULL, `title` TEXT NOT NULL, `content` TEXT NOT NULL, `tags` TEXT NOT NULL DEFAULT '', `updatedAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_knowledge_room_entries_userEmail` ON `knowledge_room_entries` (`userEmail`)")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_knowledge_room_entries_userEmail_entryKey` ON `knowledge_room_entries` (`userEmail`, `entryKey`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `user_token_accounts` (`userEmail` TEXT NOT NULL, `userUid` TEXT NOT NULL DEFAULT '', `displayName` TEXT NOT NULL DEFAULT '', `dailyTokenQuota` INTEGER NOT NULL DEFAULT 25000, `todayDateKey` TEXT NOT NULL DEFAULT '', `todayPromptTokens` INTEGER NOT NULL DEFAULT 0, `todayCompletionTokens` INTEGER NOT NULL DEFAULT 0, `todayTotalTokens` INTEGER NOT NULL DEFAULT 0, `lifetimePromptTokens` INTEGER NOT NULL DEFAULT 0, `lifetimeCompletionTokens` INTEGER NOT NULL DEFAULT 0, `lifetimeTotalTokens` INTEGER NOT NULL DEFAULT 0, `requestsToday` INTEGER NOT NULL DEFAULT 0, `lifetimeRequests` INTEGER NOT NULL DEFAULT 0, `lastScanAt` INTEGER NOT NULL DEFAULT 0, `updatedAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`userEmail`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `user_grinders` (`grinderKey` TEXT NOT NULL, `name` TEXT NOT NULL, `stepSize` REAL NOT NULL, `totalWheelSteps` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `linesBetweenWholeNumbers` INTEGER NOT NULL DEFAULT 3, `minGrind` REAL NOT NULL DEFAULT 0.0, `maxGrind` REAL NOT NULL DEFAULT 30.0, `directionOverride` TEXT NOT NULL DEFAULT '', PRIMARY KEY(`grinderKey`))")

                        db.execSQL("INSERT INTO `user_grinders` VALUES ('df64', 'DF64', 0.5, 90, 8000, 1, 0.0, 90.0, 'higher_coarser')")
                        db.execSQL("INSERT INTO `grinder_learning` VALUES ('df64', 'DF64', -6.0, 4, 0.5, 0.0, 8000, NULL, 0, 'c1|df64', 8000, 1, 90, 90.0, 'higher_coarser')")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        v23Helper.writableDatabase.close()
        v23Helper.close()

        val migratedDb = androidx.room.Room.databaseBuilder(context, CoffeeDatabase::class.java, dbName)
            .addMigrations(*CoffeeDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        runBlocking {
            val df64 = migratedDb.userGrinderDao().getByKey("df64")
            assertNotNull(df64)
            assertEquals(UserGrinderEntity.GRINDER_TYPE_ORIGINAL, df64!!.grinderType)
            assertEquals("", df64.grinderUpgrade)
            assertEquals(0.0, df64.zeroPointOffset, 0.0001)

            val df64Learning = migratedDb.grinderLearningDao().getByKey("df64")
            assertNotNull(df64Learning)
            assertEquals(UserGrinderEntity.GRINDER_TYPE_ORIGINAL, df64Learning!!.grinderType)
            assertEquals("", df64Learning.grinderUpgrade)
            assertEquals(0.0, df64Learning.zeroPointOffset, 0.0001)

            migratedDb.userGrinderDao().upsert(
                df64.copy(
                    grinderType = UserGrinderEntity.GRINDER_TYPE_UPGRADE,
                    grinderUpgrade = "SSP HU burrs",
                    zeroPointOffset = 0.5
                )
            )
            val upgraded = migratedDb.userGrinderDao().getByKey("df64")!!
            assertTrue(upgraded.isBurrUpgraded)
            assertEquals(0.5, upgraded.effectiveZeroPointOffset, 0.0001)
            assertEquals(0.5, upgraded.effectiveMinGrind, 0.0001)
        }
        migratedDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun testGrinderZeroPointOffsetCalculationsAndSuggestionClamping() {
        assertEquals(0.5, GrindTimeLearner.parseSignedNumber("+0,5")!!, 0.0001)
        assertEquals(-0.25, GrindTimeLearner.parseSignedNumber("-0.25")!!, 0.0001)
        assertNull(GrindTimeLearner.parseSignedNumber("-"))

        assertEquals(2.0, GrindTimeLearner.computeFromZeroSetting(2.5, 0.5), 0.0001)
        assertEquals(2.75, GrindTimeLearner.computeFromZeroSetting(2.5, -0.25), 0.0001)

        // Legacy zero-offset behavior preserved when offset == 0
        assertNull(GrindTimeLearner.formatWheelReading(2.5, 20, 0.0))
        assertEquals(
            "2.5 → 2 from zero (+0.5)",
            GrindTimeLearner.formatWheelReading(2.5, 20, 0.5)
        )
        assertEquals(
            "22.5 → wheel 2.5, turn 2 · 22 from zero (+0.5)",
            GrindTimeLearner.formatWheelReading(22.5, 20, 0.5)
        )

        // Burr touch at +0.5 prevents suggestGrindAdjustment from recommending finer than 0.5
        val upgradedProfile = LearnedGrinderProfile(
            grinderKey = "mignon specialita",
            grinderName = "Mignon Specialita",
            secondsPerGrindUnit = -20.0,
            sampleCount = 4,
            lastUpdated = 10_000L,
            grindStep = 0.25,
            minGrind = 0.0,
            maxGrind = 30.0,
            grinderType = UserGrinderEntity.GRINDER_TYPE_UPGRADE,
            grinderUpgrade = "SSP burrs",
            zeroPointOffset = 0.5
        )
        val clampedSuggestion = GrindTimeLearner.suggestGrindAdjustment(
            measuredTimeSec = 20.0,
            targetTimeSec = 30.0,
            currentGrind = 0.5,
            profile = upgradedProfile
        )!!
        assertEquals("At grinder min (0.5)", clampedSuggestion.summaryText)
        assertEquals(0.5, clampedSuggestion.suggestedGrind, 0.0001)

        val normalSuggestion = GrindTimeLearner.suggestGrindAdjustment(
            measuredTimeSec = 25.0,
            targetTimeSec = 30.0,
            currentGrind = 2.5,
            profile = upgradedProfile
        )!!
        assertEquals(2.25, normalSuggestion.suggestedGrind, 0.0001)
        assertEquals("2.25 → 1.75 from zero (+0.5)", normalSuggestion.wheelDisplayText)
    }

    @Test
    fun testGrinderSettingsUpgradeZeroPointOffsetUi() {
        val mignon = UserGrinderEntity.mignonSpecialitaDefault()
        var savedType: String? = null
        var savedUpgrade: String? = null
        var savedOffset: Double? = null

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                DefaultEquipmentDialog(
                    preferredGrinder = "Mignon Specialita",
                    preferredMachine = "Lelit Anna",
                    rememberedGrinders = listOf("Mignon Specialita"),
                    rememberedMachines = listOf("Lelit Anna"),
                    onSavePreferredGrinder = {},
                    onSavePreferredMachine = {},
                    userGrinders = listOf(mignon),
                    onSaveGrinderFullSpec = { _, _, _, _, _, _, _, gType, gUpgrade, zeroOffset ->
                        savedType = gType
                        savedUpgrade = gUpgrade
                        savedOffset = zeroOffset
                    },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("btn_open_grinder_wheel_modal").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Original is default: upgrade detail and zero-point offset inputs are hidden
        composeRule.onNodeWithTag("chip_settings_grinder_type_original").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("input_settings_grinder_zero_offset").assertDoesNotExist()

        // Select Upgrade -> reveals upgrade detail, zero-point offset, and preview
        composeRule.onNodeWithTag("chip_settings_grinder_type_upgrade").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_settings_grinder_upgrade_detail").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("input_settings_grinder_zero_offset").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("input_settings_grinder_upgrade_detail")
            .performScrollTo()
            .performTextReplacement("SSP HU burrs")
        composeRule.onNodeWithTag("input_settings_grinder_zero_offset")
            .performScrollTo()
            .performTextReplacement("+0.5")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("text_grinder_zero_offset_preview").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Burr touch at +0.5 → dial 2.5 reads 2 from zero", substring = true)
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.onNodeWithTag("btn_close_grinder_wheel_modal").performClick()
        composeRule.waitForIdle()

        assertEquals(UserGrinderEntity.GRINDER_TYPE_UPGRADE, savedType)
        assertEquals("SSP HU burrs", savedUpgrade)
        assertEquals(0.5, savedOffset!!, 0.0001)
        composeRule.onNodeWithTag("text_settings_grinder_upgrade_summary").assertIsDisplayed()

        // Switching back to Original clears upgrade detail & zero-point offset on save
        composeRule.onNodeWithTag("btn_open_grinder_wheel_modal").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chip_settings_grinder_type_original").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_settings_grinder_zero_offset").assertDoesNotExist()
        composeRule.onNodeWithTag("btn_close_grinder_wheel_modal").performClick()
        composeRule.waitForIdle()

        assertEquals(UserGrinderEntity.GRINDER_TYPE_ORIGINAL, savedType)
        assertEquals("", savedUpgrade)
        assertEquals(0.0, savedOffset!!, 0.0001)
    }

    @Test
    fun testStopwatchZeroPointOffsetWheelReadoutAndBurrTouchWarningUi() {
        val upgraded = UserGrinderEntity.mignonSpecialitaDefault().copy(
            grinderType = UserGrinderEntity.GRINDER_TYPE_UPGRADE,
            grinderUpgrade = "SSP HU burrs",
            zeroPointOffset = 0.5
        )
        val grindState = androidx.compose.runtime.mutableStateOf("2.5")

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                StopwatchEspressoSection(
                    state = BrewStopwatchState(
                        mode = BrewStopwatchMode.ESPRESSO,
                        brewType = StopwatchBrewType.ESPRESSO,
                        isRunning = false,
                        doseGrams = "18.2",
                        espressoYieldGrams = "40",
                        espressoTargetTimeSec = "30",
                        espressoGrindSize = grindState.value,
                        activeGrinder = "Mignon Specialita"
                    ),
                    activeGrinderSpec = upgraded,
                    onUpdateDose = {},
                    onUpdateYieldGrams = {},
                    onUpdateTargetTimeSec = {},
                    onUpdateGrindSize = { grindState.value = it },
                    onUpdateActualYieldGrams = {},
                    onRecordEspressoShot = {},
                    onResetEspressoShots = {},
                    onDeleteEspressoShot = { _, _ -> }
                )
            }
        }

        composeRule.onNodeWithTag("text_stopwatch_grind_wheel_reading").assertIsDisplayed()
        composeRule.onNodeWithText("2.5 → 2 from zero (+0.5)").assertIsDisplayed()

        // Below burr touch (+0.5) shows burr-touch warning with snap to 0.5
        composeRule.runOnUiThread { grindState.value = "0.25" }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("text_espresso_grind_step_warning").assertIsDisplayed()
        composeRule.onNodeWithText("Below burr touch 0.5 (nearest: 0.5)").assertIsDisplayed()
    }

    @Test
    fun testActiveSessionPrioritizedOverShiftedHistoryAndCapsFlatJump() {
        val dayMs = 24L * 60L * 60L * 1000L
        val dec6 = 1_765_010_000_000L
        val dec7 = dec6 + dayMs
        val dec8 = dec7 + dayMs

        val hist1 = EspressoShotRecord(
            id = 1L, shotNumber = 2, totalMs = 25_700L, firstDripMs = 3_700L,
            doseGrams = "18.2", yieldGrams = "41.9", grindSize = "2.9", targetYieldGrams = "40",
            targetTimeSec = "30", grinder = "Mignon Specialita",
            coffeeKey = "c-bugisu", coffeeName = "Morra Origini – Bugisu",
            coffeeOrigin = "Uganda", coffeeVariety = "Bourbon, SL28", coffeeProcess = "Washed",
            timestamp = dec6
        )
        val hist2 = hist1.copy(
            id = 2L, shotNumber = 3, totalMs = 27_200L, yieldGrams = "41",
            grindSize = "2.75", timestamp = dec6 + 480_000L
        )
        val hist3 = hist1.copy(
            id = 3L, shotNumber = 1, totalMs = 30_500L, yieldGrams = "41.6",
            grindSize = "2.6", timestamp = dec7
        )
        val hist4 = hist1.copy(
            id = 4L, shotNumber = 2, totalMs = 25_600L, yieldGrams = "40.07",
            grindSize = "2.6", timestamp = dec7 + 300_000L
        )

        // Active session on Dec 8: shots at 2.25 (32.4s) and 2.5 (32.0s) — shifted slower by climate/age
        val active1 = hist1.copy(
            id = 5L, shotNumber = 1, totalMs = 32_400L, firstDripMs = 5_000L,
            yieldGrams = "40.4", grindSize = "2.25", timestamp = dec8
        )
        val active2 = hist1.copy(
            id = 6L, shotNumber = 2, totalMs = 32_000L, firstDripMs = 4_000L,
            yieldGrams = "39.7", grindSize = "2.5", timestamp = dec8 + 360_000L
        )

        val eval = evaluateEspressoDialIn(
            state = BrewStopwatchState(
                mode = BrewStopwatchMode.ESPRESSO,
                brewType = StopwatchBrewType.ESPRESSO,
                isRunning = false,
                elapsedMs = 32_000L,
                doseGrams = "18.2",
                espressoYieldGrams = "40",
                espressoActualYieldGrams = "39.7",
                espressoTargetTimeSec = "30",
                espressoGrindSize = "2.5",
                activeGrinder = "Mignon Specialita",
                activeCoffeeKey = "c-bugisu",
                activeCoffeeName = "Morra Origini – Bugisu",
                espressoOrigin = "Uganda",
                espressoVariety = "Bourbon, SL28",
                espressoProcess = "Washed",
                espressoShots = listOf(active2, active1),
                shotHistory = listOf(active2, active1, hist4, hist3, hist2, hist1)
            ),
            learnedProfile = null,
            grinderSpec = UserGrinderEntity.mignonSpecialitaDefault()
        )!!

        val sug = eval.grindSuggestion!!
        // Must NEVER jump to 4 (+6 clicks); capped cleanly at 2 clicks (+0.5) -> 3
        assertEquals(GrindDirection.COARSER, sug.direction)
        assertEquals(3.0, sug.suggestedGrind, 0.0001)
        assertEquals(2, sug.clicks)
        assertTrue(sug.isCapped)
        assertEquals("Capped at 2 clicks, repeat after the next shot", sug.capNoticeText)
        assertTrue(eval.combinedLearningLine!!.contains("differs from active shots"))
        assertTrue(eval.combinedLearningLine!!.contains("using active shots"))
    }

    @Test
    fun testHistoryConfirmedWhenConsistentWithActiveSession() {
        val dayMs = 24L * 60L * 60L * 1000L
        val day1 = 1_765_010_000_000L
        val day2 = day1 + dayMs

        val h1 = EspressoShotRecord(
            id = 1L, shotNumber = 1, totalMs = 33_500L,
            doseGrams = "18", yieldGrams = "40", grindSize = "2.25", targetYieldGrams = "40",
            targetTimeSec = "30", grinder = "Mignon Specialita",
            coffeeKey = "c-eth", coffeeName = "Worka", coffeeOrigin = "Ethiopia",
            timestamp = day1
        )
        val h2 = h1.copy(id = 2L, shotNumber = 2, totalMs = 26_000L, grindSize = "3.0", timestamp = day1 + 300_000L)

        // Day 2 active session matches exact same -10 s/1.0 trend and baseline
        val s1 = h1.copy(id = 3L, shotNumber = 1, totalMs = 31_000L, grindSize = "2.5", timestamp = day2)
        val s2 = h1.copy(id = 4L, shotNumber = 2, totalMs = 28_500L, grindSize = "2.75", timestamp = day2 + 300_000L)

        val eval = evaluateEspressoDialIn(
            state = BrewStopwatchState(
                mode = BrewStopwatchMode.ESPRESSO,
                brewType = StopwatchBrewType.ESPRESSO,
                isRunning = false,
                elapsedMs = 28_500L,
                doseGrams = "18",
                espressoYieldGrams = "40",
                espressoActualYieldGrams = "40",
                espressoTargetTimeSec = "30",
                espressoGrindSize = "2.75",
                activeGrinder = "Mignon Specialita",
                activeCoffeeKey = "c-eth",
                activeCoffeeName = "Worka",
                espressoOrigin = "Ethiopia",
                espressoShots = listOf(s2, s1),
                shotHistory = listOf(s2, s1, h2, h1)
            ),
            learnedProfile = null,
            grinderSpec = UserGrinderEntity.mignonSpecialitaDefault()
        )!!

        assertTrue(eval.combinedLearningLine!!.contains("trend match"))
        assertEquals(4, eval.grindSuggestion!!.sampleCount)
        assertEquals(-10.0, eval.grindSuggestion!!.secondsPerGrindUnit, 0.5)
    }
}
