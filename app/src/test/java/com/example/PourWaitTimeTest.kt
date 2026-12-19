package com.example

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CoffeeDatabase
import com.example.data.local.entity.BrewPourStageRecord
import com.example.data.local.entity.BrewRecipeCodec
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RECIPE_TYPE_BREW
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.model.PublicRecipe
import com.example.data.repository.CoffeeRepository
import com.example.ui.CoffeeViewModel
import com.example.ui.StopwatchBrewType
import com.example.ui.components.BrewRecipeBlock
import com.example.ui.dialogs.BrewStopwatchDialog
import com.example.ui.dialogs.CommunityRecipeCard
import com.example.ui.dialogs.CommunityRecipeDetailContent
import com.example.ui.dialogs.buildStopwatchSummaryText
import com.example.util.BrewTimeDisplayUnit
import com.example.util.BrewTimeHelper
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
class PourWaitTimeTest {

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
    fun codecEncodesDecodesWaitSecAndSumsBetweenPourWaitsCorrectly() {
        val stages = listOf(
            BrewPourStageRecord(1, "Bloom", "50", 30, snaps = 2, waitSec = 15),
            BrewPourStageRecord(2, "Pour 2", "100", 40, snaps = null, waitSec = 20),
            BrewPourStageRecord(3, "Pour 3", "100", 45, snaps = null, waitSec = 99) // trailing wait ignored in between-pours sum
        )

        val encoded = BrewRecipeCodec.encodePourStages(stages)
        val decoded = BrewRecipeCodec.decodePourStages(encoded)

        assertEquals(3, decoded.size)
        assertEquals(15, decoded[0].waitSec)
        assertEquals(20, decoded[1].waitSec)
        assertEquals(99, decoded[2].waitSec)

        // 30 + 15 + 40 + 20 + 45 = 150s (trailing wait on final stage is not counted)
        assertEquals(150, BrewRecipeCodec.sumPourTimeSeconds(decoded))

        // Legacy JSON without waitSec defaults cleanly to 0
        val legacy = BrewRecipeCodec.decodePourStages(
            """[{"step":1,"label":"Bloom","waterMl":"50","timeSec":30},{"step":2,"label":"Pour 2","waterMl":"200","timeSec":60}]"""
        )
        assertEquals(listOf(0, 0), legacy.map { it.waitSec })
        assertEquals(90, BrewRecipeCodec.sumPourTimeSeconds(legacy))
    }

    @Test
    fun stopwatchWaitDropdownAppearsAcrossAllBrewTypesAndCountsDownBeforeNextPour() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = CoffeeViewModel(app)

        composeRule.setContent {
            val state = viewModel.stopwatchState.collectAsState().value
            BrewStopwatchDialog(
                state = state,
                allCoffees = emptyList(),
                onToggleRunning = { viewModel.toggleStopwatchRunning() },
                onReset = { viewModel.resetStopwatch() },
                onSelectMode = { viewModel.setStopwatchMode(it) },
                onSelectBrewType = { viewModel.setStopwatchBrewType(it) },
                onSetPourCount = { viewModel.setPourCount(it) },
                onUpdateStageSnapCount = { step, snaps -> viewModel.updatePreparedPourSnapCount(step, snaps) },
                onUpdateStageWaitSec = { step, sec -> viewModel.updatePreparedPourWaitSec(step, sec) },
                onUpdateStageWaterMl = { step, ml -> viewModel.updatePreparedPourWaterMl(step, ml) },
                onSelectActiveStage = { viewModel.selectActivePourStage(it) },
                onAdvancePourStage = { viewModel.advancePourStage() },
                onRemovePourSplit = { viewModel.removePourSplit(it) },
                onMarkFirstDrip = {},
                onRecordEspressoShot = {},
                onUpdateDose = { viewModel.updateStopwatchDose(it) },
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

        // Verify wait dropdown is present on ALL non-espresso brew types
        val brewTypes = listOf(
            StopwatchBrewType.SNAP,
            StopwatchBrewType.V60,
            StopwatchBrewType.KALITA,
            StopwatchBrewType.AEROPRESS,
            StopwatchBrewType.CHEMEX,
            StopwatchBrewType.BREW
        )
        brewTypes.forEach { brewType ->
            composeRule.onNodeWithTag("chip_brew_type_${brewType.name.lowercase()}").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("dropdown_pour_wait_1").performScrollTo().assertIsDisplayed()
            if (brewType == StopwatchBrewType.SNAP) {
                composeRule.onNodeWithTag("dropdown_pour_snap_1").performScrollTo().assertIsDisplayed()
            } else {
                composeRule.onNodeWithTag("dropdown_pour_snap_1").assertDoesNotExist()
            }
        }

        // Switch to Snap, configure 15s wait after Bloom and custom 22s wait after Pour 2
        composeRule.onNodeWithTag("chip_brew_type_snap").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dropdown_pour_wait_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("option_pour_wait_1_15").performClick()
        composeRule.waitForIdle()
        assertEquals(15, viewModel.stopwatchState.value.preparedPours[0].waitSec)

        composeRule.onNodeWithTag("dropdown_pour_wait_2").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("option_pour_wait_2_custom").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_custom_wait_2").performTextReplacement("22")
        composeRule.onNodeWithTag("btn_confirm_custom_wait_2").performClick()
        composeRule.waitForIdle()
        assertEquals(22, viewModel.stopwatchState.value.preparedPours[1].waitSec)

        // Last stage (Pour 3) does not have a "between pours" wait dropdown
        composeRule.onNodeWithTag("dropdown_pour_wait_3").assertDoesNotExist()

        // Simulate Pour 1 running for 25s, then tap Next: Pour 2 -> enters Wait countdown!
        viewModel.setStopwatchElapsedForTest(25_000L)
        composeRule.onNodeWithTag("btn_stopwatch_next_pour").performScrollTo().performClick()
        composeRule.waitForIdle()

        val waitingState = viewModel.stopwatchState.value
        assertTrue(waitingState.isRunning)
        assertTrue(waitingState.isWaitingBetweenPours)
        assertEquals(15_000L, waitingState.waitTargetMs)
        assertTrue("Expected countdown below or at 15000ms, got ${waitingState.waitRemainingMs}", waitingState.waitRemainingMs in 12_000L..15_000L)
        assertEquals(0, waitingState.activePourIndex) // still before Pour 2 until countdown finishes
        assertEquals(1, waitingState.waitNextPourIndex)
        composeRule.onNodeWithTag("text_wait_countdown_readout").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_stopwatch_next_pour").performScrollTo().assertTextContains("Skip Wait", substring = true)

        // Advance wait by 6s -> 9s remaining, pause & resume preserves waiting countdown
        viewModel.advanceStopwatchTimeForTest(6_000L)
        composeRule.waitForIdle()
        val midWait = viewModel.stopwatchState.value
        assertTrue(midWait.isWaitingBetweenPours)
        assertTrue(midWait.waitRemainingMs in 8_500L..9_000L)

        composeRule.onNodeWithTag("btn_stopwatch_start_pause").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(viewModel.stopwatchState.value.isRunning)
        assertTrue(viewModel.stopwatchState.value.isWaitingBetweenPours)

        composeRule.onNodeWithTag("btn_stopwatch_start_pause").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(viewModel.stopwatchState.value.isRunning)
        assertTrue(viewModel.stopwatchState.value.isWaitingBetweenPours)

        // Advance remaining 9.2s -> wait finishes and stopwatch automatically continues onto Pour 2!
        viewModel.advanceStopwatchTimeForTest(9_200L)
        composeRule.waitForIdle()

        val afterWait = viewModel.stopwatchState.value
        assertFalse("Waiting phase must end when countdown hits 0", afterWait.isWaitingBetweenPours)
        assertTrue("Stopwatch must keep running on Pour 2", afterWait.isRunning)
        assertEquals(1, afterWait.activePourIndex)
        assertEquals(15_000L, afterWait.preparedPours[0].waitElapsedMs)
        composeRule.onNodeWithTag("text_active_stage_readout").performScrollTo().assertTextContains("Active Pour 2", substring = true)

        // Summary text for Copy Log includes the wait lines between pours
        val summary = buildStopwatchSummaryText(afterWait)
        assertTrue(summary.contains("Wait 15s before Pour 2"))
        assertTrue(summary.contains("Wait 22s before Pour 3"))

        // Pour 2 -> Next enters 22s wait -> clicking Skip Wait immediately starts Pour 3
        viewModel.advanceStopwatchTimeForTest(30_000L)
        composeRule.onNodeWithTag("btn_stopwatch_next_pour").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(viewModel.stopwatchState.value.isWaitingBetweenPours)
        assertEquals(22_000L, viewModel.stopwatchState.value.waitTargetMs)

        composeRule.onNodeWithTag("btn_stopwatch_next_pour").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(viewModel.stopwatchState.value.isWaitingBetweenPours)
        assertEquals(2, viewModel.stopwatchState.value.activePourIndex)
        assertTrue(viewModel.stopwatchState.value.isRunning)
    }

    @Test
    fun recipeBlockAndRepositoryPersistWaitTimeAndIncludeItInSharing() = runBlocking {
        val (db, repo) = newInMemoryRepo()
        val initialStages = listOf(
            BrewPourStageRecord(1, "Bloom", "50", 30, waitSec = 15),
            BrewPourStageRecord(2, "Pour 2", "100", 40, waitSec = 10),
            BrewPourStageRecord(3, "Pour 3", "100", 45, waitSec = 0)
        )

        val coffeeId = repo.addCoffee(
            roaster = "Origo",
            name = "Wait Time Kenya",
            origin = "Kenya",
            process = "Washed",
            variety = "SL28",
            notes = "",
            recipe = RecipeEntity(
                id = "r_wait_v60",
                coffeeId = "",
                grinder = "Comandante C40",
                dose = "15",
                targetWaterMl = "250",
                yieldMl = "225",
                time = "140s",
                recipeType = RECIPE_TYPE_BREW,
                brewMethod = "V60",
                pourStagesJson = BrewRecipeCodec.encodePourStages(initialStages)
            )
        )

        val createdRecipeId = db.coffeeDao().getCoffeeById(coffeeId)!!.recipes.first().id

        // Update pour stages via repository for Kalita / V60 / etc. preserves waitSec
        val updatedStages = listOf(
            BrewPourStageRecord(1, "Bloom", "50", 30, waitSec = 25),
            BrewPourStageRecord(2, "Pour 2", "100", 40, waitSec = 10),
            BrewPourStageRecord(3, "Pour 3", "100", 45, waitSec = 0)
        )
        repo.updateBrewPourStages(coffeeId, createdRecipeId, updatedStages)

        val savedCoffee = db.coffeeDao().getCoffeeById(coffeeId)!!
        val savedRecipe = savedCoffee.recipes.first()
        val decoded = BrewRecipeCodec.decodePourStages(savedRecipe.pourStagesJson)
        assertEquals(listOf(25, 10, 0), decoded.map { it.waitSec })
        // 30 + 25 + 40 + 10 + 45 = 150s
        assertEquals("150s", savedRecipe.time)

        // Share text includes wait time between pours
        val shareText = repo.buildShareText(savedCoffee, savedRecipe)
        assertTrue(shareText.contains("#1 Bloom: 50ml · 30s"))
        assertTrue(shareText.contains("Wait 25s before Pour 2"))
        assertTrue(shareText.contains("Wait 10s before Pour 3"))

        // Render BrewRecipeBlock and CommunityRecipeCard (pure in-memory DTO, no Firestore call)
        val previewCommunityRecipe = PublicRecipe(
            id = "pub_wait_preview",
            authorId = "local",
            authorName = "Barista",
            coffeeName = "Wait Time Kenya",
            roaster = "Origo",
            grinder = "Comandante C40",
            dose = "15",
            yieldMl = "225",
            time = "150s",
            roast = "Filter",
            recipeType = RECIPE_TYPE_BREW,
            brewMethod = "Kalita Wave",
            targetWaterMl = "250",
            pourStagesJson = savedRecipe.pourStagesJson
        )

        var editedWaitSec = -1
        var showCommunityDetail by mutableStateOf(false)
        composeRule.setContent {
            if (!showCommunityDetail) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    BrewRecipeBlock(
                        coffeeId = coffeeId,
                        recipe = savedRecipe,
                        onUpdateRecipeField = { _, _, _, _ -> },
                        onUpdateBrewPourStages = { _, _, newStages ->
                            editedWaitSec = newStages.firstOrNull()?.waitSec ?: -1
                        },
                        onCopyRecipe = {},
                        onDeleteRecipe = {}
                    )
                }
            } else {
                CommunityRecipeDetailContent(
                    recipe = previewCommunityRecipe,
                    isImported = false,
                    isStarred = false,
                    onImport = {},
                    onToggleStar = null,
                    onBack = {},
                    onCloseAll = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("POUR-OVERS (3) · 150s · 250ml").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("brew_pour_wait_${createdRecipeId}_1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("brew_pour_wait_${createdRecipeId}_2").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("brew_pour_wait_${createdRecipeId}_3").assertDoesNotExist()

        // Edit wait before Pour 2 via BrewRecipeBlock cell dialog
        composeRule.onNodeWithTag("brew_pour_wait_${createdRecipeId}_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_input_Wait Before Pour 2 (s)").performTextReplacement("18")
        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitForIdle()
        assertEquals(18, editedWaitSec)

        // Verify CommunityRecipeDetailContent displays pour breakdown including wait times between pours
        showCommunityDetail = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("inspect_pour_stages_pub_wait_preview").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("  ↳ Wait 25s before Pour 2").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("  ↳ Wait 10s before Pour 3").performScrollTo().assertIsDisplayed()

        db.close()
    }

    @Test
    fun brewRecipeKpiRowShowsGrindSizeAndTogglesTotalTimeBetweenSecondsAndMinutes() {
        assertEquals(150, BrewTimeHelper.parseTimeToSeconds("150s"))
        assertEquals(135, BrewTimeHelper.parseTimeToSeconds("2:15"))
        assertEquals("2:30", BrewTimeHelper.formatTotalTime(150, "", BrewTimeDisplayUnit.MINUTES))
        assertEquals("150s", BrewTimeHelper.formatTotalTime(150, "", BrewTimeDisplayUnit.SECONDS))

        val stages = listOf(
            BrewPourStageRecord(1, "Bloom", "50", 35),
            BrewPourStageRecord(2, "Pour 2", "100", 55),
            BrewPourStageRecord(3, "Pour 3", "100", 60)
        )
        val brewRecipe = RecipeEntity(
            id = "r-grind-time",
            coffeeId = "c-1",
            grinder = "Comandante C40",
            dose = "15",
            targetWaterMl = "250",
            yieldMl = "220",
            grindSetting = "24",
            time = "150s",
            waterTemp = "93°C",
            recipeType = RECIPE_TYPE_BREW,
            brewMethod = "V60",
            pourStagesJson = BrewRecipeCodec.encodePourStages(stages)
        )
        var updatedGrind = ""
        composeRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BrewRecipeBlock(
                    coffeeId = "c-1",
                    recipe = brewRecipe,
                    onUpdateRecipeField = { _, _, field, value ->
                        if (field == "grindSetting") updatedGrind = value
                    },
                    onUpdateBrewPourStages = { _, _, _ -> },
                    onCopyRecipe = {},
                    onDeleteRecipe = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Verify Dose, Yield Target, Grind, and Total Time align horizontally on the same row,
        // with the Yield field removed and the [s|m] toggle placed left of the Total Time readout
        val recipeBounds = composeRule.onNodeWithTag("recipe_block_r-grind-time").getUnclippedBoundsInRoot()
        val doseBounds = composeRule.onNodeWithTag("recipe_brew_dose_r-grind-time").getUnclippedBoundsInRoot()
        val targetBounds = composeRule.onNodeWithTag("recipe_brew_target_r-grind-time").getUnclippedBoundsInRoot()
        val grindBounds = composeRule.onNodeWithTag("recipe_brew_grind_r-grind-time").getUnclippedBoundsInRoot()
        val toggleBounds = composeRule.onNodeWithTag("toggle_brew_time_unit_r-grind-time").getUnclippedBoundsInRoot()
        val timeBounds = composeRule.onNodeWithTag("brew_total_time_r-grind-time").getUnclippedBoundsInRoot()

        composeRule.onNodeWithTag("recipe_brew_yield_r-grind-time").assertDoesNotExist()
        composeRule.onNodeWithText("YIELD TARGET").assertIsDisplayed()

        val rowCenters = listOf(doseBounds, targetBounds, grindBounds, toggleBounds, timeBounds)
            .map { (it.top.value + it.bottom.value) / 2f }
        assertTrue((rowCenters.max() - rowCenters.min()) < 6f)
        assertTrue(grindBounds.left >= targetBounds.right)
        assertTrue(toggleBounds.left >= grindBounds.right)
        assertTrue(timeBounds.left >= toggleBounds.right)
        assertTrue((recipeBounds.right - toggleBounds.right).value >= 35f)

        // Total time starts in seconds and switches to minutes and back cleanly via [s|m] toggle pill
        composeRule.onNodeWithTag("brew_total_time_r-grind-time").assertTextContains("150s")
        composeRule.onNodeWithText("POUR-OVERS (3) · 150s · 250ml").assertIsDisplayed()

        composeRule.onNodeWithTag("brew_time_unit_minutes_r-grind-time").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("brew_total_time_r-grind-time").assertTextContains("2:30")
        composeRule.onNodeWithText("POUR-OVERS (3) · 2:30 · 250ml").assertIsDisplayed()

        composeRule.onNodeWithTag("brew_time_unit_seconds_r-grind-time").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("brew_total_time_r-grind-time").assertTextContains("150s")

        // Grind cell on the Brew KPI row is directly editable
        composeRule.onNodeWithTag("recipe_brew_grind_r-grind-time").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_input_GRIND").performTextReplacement("26")
        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitForIdle()
        assertEquals("26", updatedGrind)
    }
}
