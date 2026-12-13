package com.example

import android.app.Application
import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CoffeeDatabase
import com.example.data.local.dao.AtomicStopwatchSaveResult
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.EspressoShotHistoryEntity
import com.example.data.local.entity.RECIPE_TYPE_ESPRESSO
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.repository.CoffeeMatchingUtils
import com.example.data.repository.CoffeeRepository
import com.example.ui.BrewStopwatchMode
import com.example.ui.BrewStopwatchState
import com.example.ui.CoffeeViewModel
import com.example.ui.EspressoShotRecord
import com.example.ui.StopwatchBrewType
import com.example.ui.StopwatchSaveFeedback
import com.example.ui.dialogs.BrewStopwatchDialog
import com.example.ui.dialogs.buildEspressoShotSessionExportText
import com.example.ui.evaluateEspressoDialIn
import com.example.ui.theme.CoffeeLogTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StopwatchAndDeduplicationTest {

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

    // -------------------------------------------------------------------------
    // 1. KPI Ratio Consistency (dose = 18.2, target = 40 -> 1 : 2.2)
    // -------------------------------------------------------------------------

    @Test
    fun testKpiRatioIsConsistentForDose18Point2AndTarget40IncludingAfterReset() {
        assertEquals("1 : 2.2", CoffeeMatchingUtils.formatBrewRatio("18.2", "40"))
        assertEquals("1 : 2.2", CoffeeMatchingUtils.formatBrewRatio(18.2, 40.0))

        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = CoffeeViewModel(app)
        vm.setStopwatchMode(BrewStopwatchMode.ESPRESSO)
        vm.updateStopwatchDose("18.2")
        vm.updateStopwatchYieldGrams("40")
        vm.updateStopwatchActualYieldGrams("42") // stale yield from earlier run
        vm.resetStopwatch() // must clear espressoActualYieldGrams

        assertEquals("", vm.stopwatchState.value.espressoActualYieldGrams)

        // Evaluation on target parameters after stopping & logging shot
        vm.setStopwatchElapsedForTest(29_000L)
        vm.recordEspressoShot()
        runBlocking {
            withTimeout(5_000) {
                while (vm.stopwatchState.value.espressoShots.isEmpty()) {
                    ShadowLooper.idleMainLooper()
                    delay(20)
                }
            }
        }
        val eval = evaluateEspressoDialIn(vm.stopwatchState.value)
        assertNotNull(eval)
        assertTrue("Expected Ratio 1 : 2.2 in ${eval!!.summaryLine}", eval.summaryLine.contains("Ratio 1 : 2.2"))

        // Compose UI check when elapsed == 0 even if stale actual yield were passed in state
        composeRule.setContent {
            BrewStopwatchDialog(
                state = vm.stopwatchState.collectAsState().value.copy(
                    mode = BrewStopwatchMode.ESPRESSO,
                    elapsedMs = 0L,
                    doseGrams = "18.2",
                    espressoYieldGrams = "40",
                    espressoActualYieldGrams = "42"
                ),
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
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("text_espresso_kpi_ratio")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("1 : 2.2", substring = true)
    }

    // -------------------------------------------------------------------------
    // 2. Duplicate Coffee Prevention on "+ New Coffee" Saves, Identical Recipe Skip,
    //    Different Roaster Creates New Coffee, Accent/Case/Space & Empty Field Fill
    // -------------------------------------------------------------------------

    @Test
    fun testSavingNewCoffeeTwiceDeduplicatesAndIdenticalStaysAtTwoAndDifferentRoasterCreatesNew() = runBlocking {
        val (db, repo) = newInMemoryRepo()
        try {
            val baseRecipe = RecipeEntity(
                id = "",
                coffeeId = "",
                grinder = "Niche Zero",
                machine = "Lelit Bianca",
                dose = "18.2",
                yieldMl = "40",
                time = "28s",
                grindSetting = "2.5",
                recipeType = RECIPE_TYPE_ESPRESSO
            )

            // Save 1: + New Coffee ("Guido", "Acalem") with blank process
            val res1 = repo.saveStopwatchCoffeeOrAddRecipe(
                roaster = "Guido",
                name = "Acalem",
                originCountry = "Ethiopia",
                process = "",
                recipe = baseRecipe
            )
            assertTrue(res1 is AtomicStopwatchSaveResult.CreatedNewCoffee)
            val coffeeId = (res1 as AtomicStopwatchSaveResult.CreatedNewCoffee).coffee.id

            // Save 2: + New Coffee again with same roaster + name (different time 31s) + newly entered process
            val res2 = repo.saveStopwatchCoffeeOrAddRecipe(
                roaster = "  guído ",
                name = "ÁCALEM  ",
                originCountry = "Kenya", // must NOT overwrite existing "Ethiopia"
                process = "Natural",    // must fill empty field!
                recipe = baseRecipe.copy(time = "31s")
            )
            assertTrue("Expected AddedRecipeToExistingCoffee, got $res2", res2 is AtomicStopwatchSaveResult.AddedRecipeToExistingCoffee)
            val added2 = res2 as AtomicStopwatchSaveResult.AddedRecipeToExistingCoffee
            assertEquals(coffeeId, added2.coffeeAfter.id)
            assertEquals("Ethiopia", added2.coffeeAfter.originCountry) // preserved existing non-empty field
            assertEquals("Natural", added2.coffeeAfter.process) // filled blank field

            val after2 = db.coffeeDao().getAllCoffeesList()
            assertEquals(1, after2.size)
            assertEquals(2, after2.first().recipes.size)

            // Save 3: Identical parameters to recipe 2 (same grinder, machine, dose, yield, time, grind) -> skipped
            val res3 = repo.saveStopwatchCoffeeOrAddRecipe(
                roaster = "Guido",
                name = "Acalem",
                recipe = baseRecipe.copy(time = "31") // "31" == "31s"
            )
            assertTrue("Expected DuplicateRecipeSkipped, got $res3", res3 is AtomicStopwatchSaveResult.DuplicateRecipeSkipped)
            assertEquals(1, db.coffeeDao().getAllCoffeesList().size)
            assertEquals(2, db.coffeeDao().getAllCoffeesList().first().recipes.size)

            // Save 4: Different roaster with same coffee name -> creates new coffee!
            val res4 = repo.saveStopwatchCoffeeOrAddRecipe(
                roaster = "Dropshot",
                name = "Acalem",
                originCountry = "Ethiopia",
                recipe = baseRecipe.copy(time = "29s")
            )
            assertTrue(res4 is AtomicStopwatchSaveResult.CreatedNewCoffee)
            assertEquals(2, db.coffeeDao().getAllCoffeesList().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun testEmptyRoasterMatchesByNamePlusOriginOnly() = runBlocking {
        val (db, repo) = newInMemoryRepo()
        try {
            val recipeA = RecipeEntity(
                id = "",
                coffeeId = "",
                grinder = "Mignon",
                dose = "18",
                yieldMl = "36",
                time = "27s",
                grindSetting = "4"
            )
            repo.saveStopwatchCoffeeOrAddRecipe(
                roaster = "",
                name = "Guji Highland",
                originCountry = "Ethiopia",
                recipe = recipeA
            )
            // Same name, empty roaster, same origin -> merges (1 coffee, 2 recipes)
            val sameOriginMerge = repo.saveStopwatchCoffeeOrAddRecipe(
                roaster = "",
                name = "  guji   híghland ",
                originCountry = "ethiopia",
                recipe = recipeA.copy(time = "30s")
            )
            assertTrue(sameOriginMerge is AtomicStopwatchSaveResult.AddedRecipeToExistingCoffee)
            assertEquals(1, db.coffeeDao().getAllCoffeesList().size)
            assertEquals(2, db.coffeeDao().getAllCoffeesList().first().recipes.size)

            // Same name, empty roaster, DIFFERENT origin -> creates separate coffee
            val diffOrigin = repo.saveStopwatchCoffeeOrAddRecipe(
                roaster = "",
                name = "Guji Highland",
                originCountry = "Colombia",
                recipe = recipeA.copy(time = "29s")
            )
            assertTrue(diffOrigin is AtomicStopwatchSaveResult.CreatedNewCoffee)
            assertEquals(2, db.coffeeDao().getAllCoffeesList().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun testCloudSyncMergeAppliesSameCoffeeDeduplicationRule() = runBlocking {
        val (db, repo) = newInMemoryRepo()
        try {
            val localCoffee = CoffeeEntity(
                id = "c_local",
                roaster = "Dropshot",
                name = "Café Fincá",
                originCountry = "Colombia",
                originZone = "Huila",
                origin = "Colombia · Huila",
                process = "",
                variety = "Caturra",
                notes = "Caramel"
            )
            val localRecipe = RecipeEntity(
                id = "r_local",
                coffeeId = "c_local",
                grinder = "Niche",
                machine = "Lelit",
                dose = "18",
                yieldMl = "36",
                time = "28s",
                grindSetting = "2.5",
                notes = "Keep local user note"
            )
            db.coffeeDao().upsertCoffeeWithRecipes(localCoffee, listOf(localRecipe))

            val incomingCoffee = CoffeeEntity(
                id = "c_cloud",
                roaster = "  dropshot  ",
                name = "cafe   finca",
                originCountry = "Ethiopia", // existing non-empty must NOT be overwritten
                process = "Washed", // blank on local -> gets filled
                variety = "Pink Bourbon",
                notes = ""
            )
            val incomingRecipeDup = localRecipe.copy(id = "r_cloud_1", coffeeId = "c_cloud")
            val incomingRecipeNew = localRecipe.copy(id = "r_cloud_2", coffeeId = "c_cloud", grinder = "DF64", time = "31s")

            val stats = repo.mergeCoffeesAndRecipes(
                incomingCoffees = listOf(CoffeeWithRecipes(incomingCoffee, listOf(incomingRecipeDup, incomingRecipeNew)))
            )
            assertEquals(0, stats.coffeesInserted)
            assertEquals(1, stats.coffeesMerged)
            assertEquals(1, stats.recipesInserted)

            val all = db.coffeeDao().getAllCoffeesList()
            assertEquals(1, all.size)
            assertEquals("Colombia", all.first().coffee.originCountry)
            assertEquals("Washed", all.first().coffee.process)
            assertEquals(2, all.first().recipes.size)
        } finally {
            db.close()
        }
    }

    // -------------------------------------------------------------------------
    // 3. ViewModel End-to-End: Snackbar Undo & Open, Shot History Persistence (30 cap)
    //    No Notes Polluted, Add From History, Update Recipe By ID
    // -------------------------------------------------------------------------

    @Test
    fun testViewModelStopwatchDeduplicationUndoShotHistoryCapAndNotesIsolation() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = CoffeeDatabase.getDatabase(app)
        val vm = CoffeeViewModel(app)
        vm.repository.awaitInitialSeed()
        db.coffeeDao().deleteAllRecipes()
        db.coffeeDao().deleteAllCoffees()
        db.espressoShotHistoryDao().clearHistory()

        val events = mutableListOf<StopwatchSaveFeedback>()
        val collectJob = launch(Dispatchers.Unconfined) {
            vm.stopwatchFeedback.collect { events.add(it) }
        }

        try {
            // Configure Espresso stopwatch state
            vm.setStopwatchMode(BrewStopwatchMode.ESPRESSO)
            vm.updateStopwatchDose("18.2")
            vm.updateStopwatchYieldGrams("40")
            vm.updateStopwatchTargetTimeSec("28")
            vm.updateStopwatchGrindSize("2.5")
            vm.setStopwatchElapsedForTest(28_000L)

            // 1. First save
            vm.saveStopwatchAsNewCoffeeWithRecipe(
                roaster = "Guido",
                coffeeName = "Acalem",
                originCountry = "Ethiopia",
                process = "",
                grinder = "Niche",
                machine = "Lelit"
            )
            withTimeout(5000) {
                while (db.coffeeDao().getAllCoffeesList().isEmpty() || vm.isSavingStopwatch.value) {
                    ShadowLooper.idleMainLooper()
                    delay(20)
                }
            }
            val coffee1 = db.coffeeDao().getAllCoffeesList().first()
            val recipe1 = coffee1.recipes.first()
            assertEquals("", recipe1.notes)

            // Put user-written note on recipe1
            vm.updateRecipeField(coffee1.coffee.id, recipe1.id, "notes", "Sweet peach jam")
            withTimeout(5000) {
                while (db.coffeeDao().getRecipeById(recipe1.id)?.notes != "Sweet peach jam") {
                    ShadowLooper.idleMainLooper()
                    delay(20)
                }
            }

            // 2. Log 32 shots -> all 32 retained (cap is 200 per grinder), and recipe notes MUST remain untouched!
            for (s in 1..32) {
                vm.setStopwatchElapsedForTest((25 + (s % 6)) * 1000L)
                vm.recordEspressoShot()
                ShadowLooper.idleMainLooper()
                delay(5)
            }
            withTimeout(5000) {
                while (db.espressoShotHistoryDao().getRecentShotsList().size < 32) {
                    ShadowLooper.idleMainLooper()
                    delay(20)
                }
            }
            ShadowLooper.idleMainLooper()
            assertEquals(32, db.espressoShotHistoryDao().getRecentShotsList().size)
            assertEquals(32, vm.stopwatchState.value.espressoShots.size)
            assertEquals("Sweet peach jam", db.coffeeDao().getRecipeById(recipe1.id)?.notes)

            // 3. Second save via "+ New Coffee" with different time -> deduplicates, emits Undo+Open snackbar
            vm.setStopwatchElapsedForTest(31_000L)
            vm.saveStopwatchAsNewCoffeeWithRecipe(
                roaster = "Guido",
                coffeeName = "Acalem",
                originCountry = "Kenya",
                process = "Natural",
                grinder = "Niche",
                machine = "Lelit"
            )
            withTimeout(5000) {
                while (events.none { it is StopwatchSaveFeedback.AddedRecipeToExistingCoffee } || vm.isSavingStopwatch.value) {
                    ShadowLooper.idleMainLooper()
                    delay(20)
                }
            }
            val addedEvent = events.last { it is StopwatchSaveFeedback.AddedRecipeToExistingCoffee } as StopwatchSaveFeedback.AddedRecipeToExistingCoffee
            assertEquals("Coffee already in your log: added a new recipe", addedEvent.message)
            val afterDup = db.coffeeDao().getAllCoffeesList()
            assertEquals(1, afterDup.size)
            assertEquals(2, afterDup.first().recipes.size)
            assertEquals("Natural", afterDup.first().coffee.process)
            assertEquals("Ethiopia", afterDup.first().coffee.originCountry)
            assertEquals("", db.coffeeDao().getRecipeById(addedEvent.addedRecipeId)?.notes)

            // 4. Undo removes the 2nd recipe & restores blank process
            vm.undoAddedStopwatchRecipe(addedEvent.addedRecipeId, addedEvent.coffeeBefore)
            withTimeout(5000) {
                while ((db.coffeeDao().getCoffeeById(coffee1.coffee.id)?.recipes?.size ?: 0) != 1) {
                    ShadowLooper.idleMainLooper()
                    delay(20)
                }
            }
            assertEquals("", db.coffeeDao().getCoffeeById(coffee1.coffee.id)?.coffee?.process)

            // 5. Update Recipe by id -> updates recipe1 in place without inserting & without touching notes
            vm.setStopwatchElapsedForTest(33_000L)
            vm.applyStopwatchToRecipe(coffee1.coffee.id, recipe1.id)
            withTimeout(5000) {
                while (db.coffeeDao().getRecipeById(recipe1.id)?.time != "33s" || vm.isSavingStopwatch.value) {
                    ShadowLooper.idleMainLooper()
                    delay(20)
                }
            }
            assertEquals(1, db.coffeeDao().getCoffeeById(coffee1.coffee.id)?.recipes?.size)
            assertEquals("Sweet peach jam", db.coffeeDao().getRecipeById(recipe1.id)?.notes)

            // 6. Add from history fills dose, target, time, grind, ratio
            vm.updateStopwatchDose("15")
            vm.updateStopwatchYieldGrams("30")
            vm.updateStopwatchGrindSize("")
            vm.loadStopwatchFromShotHistory(
                EspressoShotRecord(
                    shotNumber = 99,
                    totalMs = 29_000L,
                    doseGrams = "18.2",
                    yieldGrams = "40",
                    grindSize = "2.5",
                    targetTimeSec = "28"
                )
            )
            val st = vm.stopwatchState.value
            assertEquals("18.2", st.doseGrams)
            assertEquals("40", st.espressoYieldGrams)
            assertEquals("28", st.espressoTargetTimeSec)
            assertEquals("2.5", st.espressoGrindSize)
            assertEquals(29_000L, st.elapsedMs)
            assertEquals("1 : 2.2", CoffeeMatchingUtils.formatBrewRatio(st.doseGrams, st.espressoYieldGrams))
        } finally {
            collectJob.cancel()
        }
    }

    // -------------------------------------------------------------------------
    // 4. Settings Cleanup Tools: Duplicate Coffee Merge + Auto-Generated Notes Strip
    // -------------------------------------------------------------------------

    @Test
    fun testSettingsCleanupsPreviewFirstAndModifyDbOnlyAfterConfirmation() = runBlocking {
        val (db, repo) = newInMemoryRepo()
        try {
            val c1 = CoffeeEntity(
                id = "c_dup_1",
                roaster = "Dropshot",
                name = "  Café   Guji ",
                originCountry = "Ethiopia",
                process = "",
                variety = "",
                notes = "",
                createdAt = 100L
            )
            val c2 = CoffeeEntity(
                id = "c_dup_2",
                roaster = "dropshot",
                name = "Cafe Guji",
                originCountry = "Colombia", // keeper already has Ethiopia
                process = "Natural",
                variety = "",
                notes = "",
                createdAt = 200L
            )
            val r1 = RecipeEntity(
                id = "r_dup_1",
                coffeeId = "c_dup_1",
                grinder = "Niche",
                machine = "Lelit",
                dose = "18",
                yieldMl = "36",
                time = "28s",
                grindSetting = "2.5",
                notes = "Blueberry pie\nShot 28s · First drip 6.5s @ grind 2.5 (KPI Target Met — Dialed In)\nNice balance"
            )
            val r2Identical = r1.copy(id = "r_dup_2a", coffeeId = "c_dup_2", notes = "")
            val r2Unique = r1.copy(
                id = "r_dup_2b",
                coffeeId = "c_dup_2",
                time = "31s",
                notes = "V60 [180s · 250ml]: 50ml(40s) + 100ml(70s) + 100ml(70s)"
            )
            val c2Clean = c2.copy(originCountry = "") // keeper c1 retains Ethiopia while c2 fills process=Natural
            db.coffeeDao().upsertCoffeeWithRecipes(c1, listOf(r1))
            db.coffeeDao().upsertCoffeeWithRecipes(c2Clean, listOf(r2Identical, r2Unique))

            // 1. Preview duplicate coffees -> DB still has 2 coffees!
            val groups = repo.findDuplicateCoffeeGroups()
            assertEquals(1, groups.size)
            assertEquals(1, groups.first().extras.size)
            assertEquals(2, db.coffeeDao().getAllCoffeesList().size)

            // Confirm merge -> 1 coffee, 2 unique recipes, blank process filled
            repo.mergeDuplicateCoffeeGroups(groups)
            val merged = db.coffeeDao().getAllCoffeesList()
            assertEquals(1, merged.size)
            assertEquals("Natural", merged.first().coffee.process)
            assertEquals("Ethiopia", merged.first().coffee.originCountry)
            assertEquals(2, merged.first().recipes.size)

            // 2. Preview auto-generated shot notes cleanup -> DB untouched beforehand
            val noteCandidates = repo.findRecipesWithAutoGeneratedShotNotes()
            assertEquals(2, noteCandidates.size)
            val c1Preview = noteCandidates.first { it.originalNotes.contains("Blueberry pie") }
            assertEquals("Blueberry pie\nNice balance", c1Preview.cleanedNotes)
            val c2Preview = noteCandidates.first { it.recipeId == "r_dup_2b" }
            assertEquals("", c2Preview.cleanedNotes)
            assertTrue(db.coffeeDao().getRecipeById(c1Preview.recipeId)!!.notes.contains("Shot 28s"))

            // Confirm cleanup -> strips ONLY auto-generated lines, keeps user notes
            val cleanedCount = repo.cleanAutoGeneratedShotNotes(noteCandidates)
            assertEquals(2, cleanedCount)
            assertEquals("Blueberry pie\nNice balance", db.coffeeDao().getRecipeById(c1Preview.recipeId)?.notes)
            assertEquals("", db.coffeeDao().getRecipeById("r_dup_2b")?.notes)
        } finally {
            db.close()
        }
    }

    // -------------------------------------------------------------------------
    // 5. UI Tests: Live Typing Duplicate Match Hint & Mode Switch, + Add from History UI
    // -------------------------------------------------------------------------

    @Test
    fun testLiveTypingMatchShowsHintAndSwitchesModeAndAddFromHistoryFillsForm() {
        val existingCoffee = CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c_ui_1",
                roaster = "Guido",
                name = "Acalem",
                originCountry = "Ethiopia",
                originZone = "Guji",
                process = "",
                variety = "",
                notes = ""
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "r_ui_1",
                    coffeeId = "c_ui_1",
                    grinder = "Niche",
                    dose = "18",
                    yieldMl = "36",
                    time = "28s",
                    grindSetting = "2.5"
                )
            )
        )
        val shotInHistory = EspressoShotRecord(
            shotNumber = 1,
            totalMs = 29_400L,
            firstDripMs = 6_200L,
            doseGrams = "18.2",
            yieldGrams = "40",
            grindSize = "2.5",
            ratio = "1 : 2.2",
            targetTimeSec = "28"
        )

        var loadedShot: EspressoShotRecord? = null
        var currentState = com.example.ui.BrewStopwatchState(
            mode = BrewStopwatchMode.ESPRESSO,
            brewType = com.example.ui.StopwatchBrewType.ESPRESSO,
            elapsedMs = 28_000L,
            espressoShots = listOf(shotInHistory)
        )

        composeRule.setContent {
            var state by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(currentState) }
            BrewStopwatchDialog(
                state = state,
                allCoffees = listOf(existingCoffee),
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
                onUpdateDose = { state = state.copy(doseGrams = it) },
                onUpdateYieldGrams = { state = state.copy(espressoYieldGrams = it) },
                onUpdateTargetTimeSec = { state = state.copy(espressoTargetTimeSec = it) },
                onUpdateGrindSize = { state = state.copy(espressoGrindSize = it) },
                onUpdateActualYieldGrams = {},
                onApplyToRecipe = { _, _ -> },
                onSaveAsNewRecipe = { _, _, _, _ -> },
                onSaveAsNewCoffeeWithRecipe = { _, _, _, _, _, _, _, _, _ -> },
                onLoadShotFromHistory = { shot ->
                    loadedShot = shot
                    state = state.copy(
                        doseGrams = shot.doseGrams,
                        espressoYieldGrams = shot.yieldGrams,
                        espressoGrindSize = shot.grindSize,
                        espressoTargetTimeSec = shot.targetTimeSec,
                        elapsedMs = shot.totalMs
                    )
                },
                onDismiss = {}
            )
        }
        composeRule.waitForIdle()

        // 1. Expand Save Brew card, open "Add from history" and pick shot_history_item_0
        composeRule.onNodeWithTag("btn_toggle_stopwatch_save_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_add_from_history").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_shot_history_picker").assertIsDisplayed()
        composeRule.onNodeWithTag("shot_history_item_0").performClick()
        composeRule.waitForIdle()
        assertEquals(shotInHistory.shotNumber, loadedShot?.shotNumber)
        composeRule.onNodeWithTag("text_espresso_kpi_ratio").performScrollTo().assertTextContains("1 : 2.2", substring = true)

        // 2. Switch to "+ New Coffee", type matching roaster & coffee name with case/accents/spaces
        composeRule.onNodeWithTag("dropdown_save_mode").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_save_mode_new_coffee").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_stopwatch_new_coffee_roaster").performScrollTo().performTextReplacement("  gÚido ")
        composeRule.onNodeWithTag("input_stopwatch_new_coffee_name").performScrollTo().performTextReplacement("ácalem")
        composeRule.waitForIdle()

        // Must show hint AND auto-switch chip to + Recipe on Coffee with existing coffee selected!
        composeRule.onNodeWithTag("hint_coffee_already_in_log").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_stopwatch_save_new_recipe").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("dropdown_stopwatch_existing_coffee").assertTextContains("Guido – Acalem", substring = true)
    }

    @Test
    fun testEspressoTabAddFromHistoryButtonDisplaysDifferentCoffeesAndFiltersPicker() {
        val coffee1 = CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c_hist_1",
                roaster = "Guido",
                name = "Acalem",
                originCountry = "Ethiopia",
                process = "Washed",
                variety = "Heirloom",
                notes = ""
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "r_hist_1",
                    coffeeId = "c_hist_1",
                    grinder = "Niche",
                    dose = "18",
                    yieldMl = "36",
                    time = "28s",
                    grindSetting = "2.5"
                )
            )
        )
        val coffee2 = CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c_hist_2",
                roaster = "Onyx",
                name = "Geometry",
                originCountry = "Colombia",
                process = "Washed",
                variety = "Bourbon",
                notes = ""
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "r_hist_2",
                    coffeeId = "c_hist_2",
                    grinder = "Lagom",
                    dose = "20",
                    yieldMl = "45",
                    time = "26s",
                    grindSetting = "3.1"
                )
            )
        )
        val shot1 = EspressoShotRecord(
            id = 101L,
            shotNumber = 2,
            totalMs = 29_500L,
            firstDripMs = 6_000L,
            doseGrams = "18",
            yieldGrams = "36",
            grindSize = "2.5",
            ratio = "1 : 2.0",
            targetTimeSec = "28",
            grinder = "Niche",
            coffeeKey = "c_hist_1",
            coffeeName = "Guido – Acalem"
        )
        val shot2 = EspressoShotRecord(
            id = 102L,
            shotNumber = 1,
            totalMs = 26_200L,
            firstDripMs = 5_100L,
            doseGrams = "20",
            yieldGrams = "45",
            grindSize = "3.1",
            ratio = "1 : 2.3",
            targetTimeSec = "26",
            grinder = "Lagom",
            coffeeKey = "c_hist_2",
            coffeeName = "Onyx – Geometry"
        )

        var loadedShot: EspressoShotRecord? = null
        composeRule.setContent {
            var state by androidx.compose.runtime.remember {
                mutableStateOf(
                    com.example.ui.BrewStopwatchState(
                        mode = BrewStopwatchMode.ESPRESSO,
                        brewType = com.example.ui.StopwatchBrewType.ESPRESSO,
                        elapsedMs = 28_000L,
                        activeCoffeeKey = "c_hist_1",
                        activeCoffeeName = "Guido – Acalem",
                        espressoShots = listOf(shot1, shot2)
                    )
                )
            }
            BrewStopwatchDialog(
                state = state,
                allCoffees = listOf(coffee1, coffee2),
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
                onUpdateDose = { state = state.copy(doseGrams = it) },
                onUpdateYieldGrams = { state = state.copy(espressoYieldGrams = it) },
                onUpdateTargetTimeSec = { state = state.copy(espressoTargetTimeSec = it) },
                onUpdateGrindSize = { state = state.copy(espressoGrindSize = it) },
                onUpdateActualYieldGrams = {},
                onApplyToRecipe = { _, _ -> },
                onSaveAsNewRecipe = { _, _, _, _ -> },
                onSaveAsNewCoffeeWithRecipe = { _, _, _, _, _, _, _, _, _ -> },
                onLoadShotFromHistory = { shot ->
                    loadedShot = shot
                    state = state.copy(
                        doseGrams = shot.doseGrams,
                        espressoYieldGrams = shot.yieldGrams,
                        espressoGrindSize = shot.grindSize,
                        espressoTargetTimeSec = shot.targetTimeSec,
                        elapsedMs = shot.totalMs,
                        activeGrinder = shot.grinder,
                        activeCoffeeKey = shot.coffeeKey,
                        activeCoffeeName = shot.coffeeName
                    )
                },
                onUpdateShotContext = { grinder, key, name ->
                    state = state.copy(
                        activeGrinder = grinder,
                        activeCoffeeKey = key,
                        activeCoffeeName = name
                    )
                },
                onDismiss = {}
            )
        }
        composeRule.waitForIdle()

        // SESSION SHOT LOG shows shots from different coffees with coffee names on same row as Shot #2, and Export/Share/Reset on one row
        val exportBounds = composeRule.onNodeWithTag("btn_export_shot_session").performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()
        val shareBounds = composeRule.onNodeWithTag("btn_share_shot_session").assertIsDisplayed().getUnclippedBoundsInRoot()
        val resetBounds = composeRule.onNodeWithTag("btn_stopwatch_reset_shots").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(
            "Export, Share, Reset must share one horizontal row (exportTop=${exportBounds.top}, shareTop=${shareBounds.top}, resetTop=${resetBounds.top})",
            kotlin.math.abs(exportBounds.top.value - shareBounds.top.value) < 6f &&
                kotlin.math.abs(exportBounds.top.value - resetBounds.top.value) < 6f
        )
        composeRule.onNodeWithTag("espresso_shot_row_2").performScrollTo().assertIsDisplayed()
        val shot2NameBounds = composeRule.onNodeWithTag("espresso_shot_name_2").performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()
        val shot2TitleBounds = composeRule.onNodeWithText("Shot #2", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue(
            "Coffee name pill must sit on same row as Shot #2 (shotTop=${shot2TitleBounds.top}, nameTop=${shot2NameBounds.top})",
            kotlin.math.abs(shot2TitleBounds.top.value - shot2NameBounds.top.value) < 8f
        )
        composeRule.onNodeWithTag("espresso_shot_row_1").performScrollTo().assertIsDisplayed()

        // Espresso KPI Targets section no longer duplicates "Add from history"; expand Save Brew card to access it
        composeRule.onAllNodesWithTag("btn_espresso_add_from_history").assertCountEquals(0)
        composeRule.onNodeWithTag("btn_toggle_stopwatch_save_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_add_from_history").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dialog_shot_history_picker").assertIsDisplayed()
        composeRule.onNodeWithTag("chip_history_coffee_all").assertIsDisplayed()
        composeRule.onNodeWithTag("chip_history_coffee_1").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Selecting filtered Onyx shot loads its parameters & coffee context
        composeRule.onNodeWithTag("shot_history_item_0").performClick()
        composeRule.waitForIdle()

        assertEquals(shot2.shotNumber, loadedShot?.shotNumber)
        assertEquals("c_hist_2", loadedShot?.coffeeKey)
        composeRule.onNodeWithTag("text_espresso_kpi_ratio").performScrollTo().assertTextContains("1 : 2.3", substring = true)
    }

    @Test
    fun testShotHistoryRoomSavesLast30ShotsAcrossDifferentCoffeesAndSurvivesRestart() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = CoffeeDatabase.getDatabase(app)
        db.espressoShotHistoryDao().clearHistory()

        val vm1 = CoffeeViewModel(app)
        vm1.repository.awaitInitialSeed()
        vm1.setStopwatchMode(BrewStopwatchMode.ESPRESSO)

        val coffees = listOf(
            Triple("c_eth", "Guido – Acalem", "Niche"),
            Triple("c_col", "Onyx – Geometry", "Lagom"),
            Triple("c_pan", "La Cabra – Gesha", "EK43")
        )

        for (i in 1..32) {
            val (cKey, cName, grinder) = coffees[(i - 1) % coffees.size]
            vm1.updateStopwatchShotContext(grinder = grinder, coffeeKey = cKey, coffeeName = cName)
            vm1.updateStopwatchDose("18")
            vm1.updateStopwatchYieldGrams("36")
            vm1.updateStopwatchGrindSize("2.${i % 9}")
            vm1.setStopwatchElapsedForTest((25_000L + (i % 5) * 1000L))
            vm1.recordEspressoShot()
            ShadowLooper.idleMainLooper()
            delay(5)
        }

        withTimeout(5000) {
            while (true) {
                val recent = vm1.shotHistoryRepository.getRecentShots()
                val uiHistory = vm1.stopwatchState.value.shotHistory
                if (recent.size == 32 && recent.firstOrNull()?.shotNumber == 32 &&
                    uiHistory.size == 32 && uiHistory.firstOrNull()?.shotNumber == 32
                ) {
                    break
                }
                ShadowLooper.idleMainLooper()
                delay(20)
            }
        }
        ShadowLooper.idleMainLooper()

        val persisted = vm1.shotHistoryRepository.getRecentShots()
        assertEquals(32, persisted.size)
        assertEquals(32, persisted.first().shotNumber)
        assertEquals(1, persisted.last().shotNumber)
        assertEquals(setOf("Guido – Acalem", "Onyx – Geometry", "La Cabra – Gesha"), persisted.map { it.coffeeName }.toSet())

        // Resetting the actual SESSION SHOT LOG must NOT reset the Room history!
        vm1.resetEspressoShots()
        ShadowLooper.idleMainLooper()
        assertTrue(vm1.stopwatchState.value.espressoShots.isEmpty())
        assertEquals(32, vm1.stopwatchState.value.shotHistory.size)
        assertEquals(32, vm1.shotHistoryRepository.getRecentShots().size)

        // Recreate ViewModel (simulated app restart) -> Room history reloads all 32 multi-coffee shots
        val vm2 = CoffeeViewModel(app)
        withTimeout(5000) {
            while (vm2.stopwatchState.value.shotHistory.size < 32) {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
        }
        assertEquals(32, vm2.stopwatchState.value.shotHistory.size)
        assertEquals(32, vm2.stopwatchState.value.shotHistory.first().shotNumber)
        assertTrue(vm2.stopwatchState.value.shotHistory.any { it.coffeeName == "Onyx – Geometry" })

        vm2.clearEspressoShotHistory()
        withTimeout(5000) {
            while (db.espressoShotHistoryDao().getRecentShotsList().isNotEmpty()) {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
        }
        ShadowLooper.idleMainLooper()
    }

    @Test
    fun testCompactSaveBrewSectionDropdownAndBoundedCoffeePicker() {
        val sampleCoffees = (1..8).map { idx ->
            CoffeeWithRecipes(
                coffee = CoffeeEntity(
                    id = "c_compact_$idx",
                    roaster = if (idx == 6) "Dropshot" else "Roaster $idx",
                    name = if (idx == 6) "Kenya Nyeri" else "Coffee Lot $idx",
                    originCountry = if (idx == 6) "Kenya" else "Ethiopia",
                    process = "Washed",
                    variety = "SL28",
                    notes = ""
                ),
                recipes = listOf(
                    RecipeEntity(
                        id = "r_compact_$idx",
                        coffeeId = "c_compact_$idx",
                        grinder = if (idx == 6) "Lagom P64" else "Niche Zero",
                        dose = "18",
                        yieldMl = "36",
                        time = "28s",
                        grindSetting = "2.2"
                    )
                )
            )
        }
        val state = BrewStopwatchState(
            mode = BrewStopwatchMode.ESPRESSO,
            brewType = StopwatchBrewType.ESPRESSO,
            elapsedMs = 28_000L,
            doseGrams = "18",
            espressoYieldGrams = "36",
            espressoGrindSize = "2.2",
            espressoTargetTimeSec = "28"
        )

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                BrewStopwatchDialog(
                    state = state,
                    allCoffees = sampleCoffees,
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

        // 0. Coffee selector is removed from Espresso KPI Targets; Origin field is present instead
        composeRule.onNodeWithTag("btn_espresso_coffee_selector").assertDoesNotExist()
        composeRule.onNodeWithTag("input_stopwatch_espresso_origin").performScrollTo().assertIsDisplayed()

        // 1. Expand Save Brew card -> unified save mode dropdown defaults to "+ New Coffee" and lists all 3 save modes cleanly
        composeRule.onNodeWithTag("btn_toggle_stopwatch_save_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dropdown_save_mode")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("+ New Coffee")

        // Switch to Update Recipe to verify two-step Update Recipe picker
        composeRule.onNodeWithTag("dropdown_save_mode").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_save_mode_update_recipe").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dropdown_save_mode").assertTextContains("Update Recipe")

        // 2. Two-step Update Recipe picker: choose Coffee first in bounded popup with fixed top search bar
        composeRule.onNodeWithTag("dropdown_stopwatch_update_coffee").performScrollTo().performClick()
        composeRule.waitForIdle()
        val updateMenuBounds = composeRule.onNodeWithTag("menu_stopwatch_update_coffee").assertIsDisplayed().getUnclippedBoundsInRoot()
        val updateMenuHeightDp = updateMenuBounds.bottom.value - updateMenuBounds.top.value
        assertTrue("Update coffee picker height should be compact (<= 220dp), was $updateMenuHeightDp", updateMenuHeightDp <= 220f)
        val filterBeforeScroll = composeRule.onNodeWithTag("input_filter_update_coffee").assertIsDisplayed().getUnclippedBoundsInRoot()
        composeRule.onNodeWithTag("list_stopwatch_update_coffee").performTouchInput { swipeUp() }
        composeRule.waitForIdle()
        val filterAfterScroll = composeRule.onNodeWithTag("input_filter_update_coffee").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(
            "Search bar must stay fixed at top when list scrolls (before=${filterBeforeScroll.top}, after=${filterAfterScroll.top})",
            kotlin.math.abs(filterBeforeScroll.top.value - filterAfterScroll.top.value) < 2f
        )
        composeRule.onNodeWithTag("input_filter_update_coffee").performTextInput("Kenya")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Dropshot – Kenya Nyeri").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dropdown_stopwatch_update_coffee").assertTextContains("Dropshot – Kenya Nyeri")
        composeRule.onNodeWithTag("dropdown_stopwatch_update_target").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("input_stopwatch_recipe_temp").performScrollTo().assertIsDisplayed()

        // 3. Switch mode via the single dropdown button to "+ Recipe on Coffee"
        composeRule.onNodeWithTag("dropdown_save_mode").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_save_mode_update_recipe").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_save_mode_new_coffee").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_save_mode_new_recipe").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dropdown_save_mode").assertTextContains("+ Recipe on Coffee")

        // Verify Temp (°C) and Water TDS sit on ONE compact shared row
        composeRule.onNodeWithTag("input_stopwatch_recipe_temp").performScrollTo().assertIsDisplayed()
        val tempBounds = composeRule.onNodeWithTag("input_stopwatch_recipe_temp").getUnclippedBoundsInRoot()
        val tdsBounds = composeRule.onNodeWithTag("input_stopwatch_water_ppm").getUnclippedBoundsInRoot()
        assertTrue(
            "Temp and Water TDS must share one compact row (tempTop=${tempBounds.top}, tdsTop=${tdsBounds.top})",
            kotlin.math.abs(tempBounds.top.value - tdsBounds.top.value) < 6f
        )

        // 4. Existing coffee picker also opens in a compact bounded popup with fixed top search bar
        composeRule.onNodeWithTag("dropdown_stopwatch_existing_coffee").performScrollTo().performClick()
        composeRule.waitForIdle()
        val existingMenuBounds = composeRule.onNodeWithTag("menu_stopwatch_existing_coffee").assertIsDisplayed().getUnclippedBoundsInRoot()
        val existingMenuHeightDp = existingMenuBounds.bottom.value - existingMenuBounds.top.value
        assertTrue("Existing coffee picker height should be compact (<= 220dp), was $existingMenuHeightDp", existingMenuHeightDp <= 220f)
        val existingFilterBefore = composeRule.onNodeWithTag("input_filter_existing_coffee").assertIsDisplayed().getUnclippedBoundsInRoot()
        composeRule.onNodeWithTag("list_stopwatch_existing_coffee").performTouchInput { swipeUp() }
        composeRule.waitForIdle()
        val existingFilterAfter = composeRule.onNodeWithTag("input_filter_existing_coffee").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(
            "Existing coffee search bar must stay fixed at top when list scrolls",
            kotlin.math.abs(existingFilterBefore.top.value - existingFilterAfter.top.value) < 2f
        )
        composeRule.onNodeWithTag("input_filter_existing_coffee").performTextInput("Kenya")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Dropshot – Kenya Nyeri").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dropdown_stopwatch_existing_coffee").assertTextContains("Dropshot – Kenya Nyeri")
    }

    @Test
    fun testEspressoKpiOriginFlowsToSessionLogHistoryPickerAndDatabase() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = CoffeeDatabase.getDatabase(app)
        db.espressoShotHistoryDao().clearHistory()

        val viewModel = CoffeeViewModel(app)
        viewModel.repository.awaitInitialSeed()
        viewModel.setStopwatchMode(BrewStopwatchMode.ESPRESSO)

        // Log shot #1 with Origin "Ethiopia Guji"
        viewModel.updateStopwatchEspressoOrigin("Ethiopia Guji")
        viewModel.updateStopwatchDose("18")
        viewModel.updateStopwatchYieldGrams("36")
        viewModel.updateStopwatchGrindSize("2.4")
        viewModel.setStopwatchElapsedForTest(27_000L)
        viewModel.recordEspressoShot()
        ShadowLooper.idleMainLooper()

        // Log shot #2 with Origin "Kenya Nyeri"
        viewModel.updateStopwatchEspressoOrigin("Kenya Nyeri")
        viewModel.updateStopwatchGrindSize("2.6")
        viewModel.setStopwatchElapsedForTest(31_000L)
        viewModel.recordEspressoShot()
        ShadowLooper.idleMainLooper()

        withTimeout(5000) {
            while (viewModel.shotHistoryRepository.getRecentShots().size < 2) {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
        }
        val storedShots = viewModel.shotHistoryRepository.getRecentShots()
        assertEquals(listOf("Kenya Nyeri", "Ethiopia Guji"), storedShots.map { it.coffeeOrigin })

        val exportText = buildEspressoShotSessionExportText(viewModel.stopwatchState.value)
        assertTrue(exportText.contains("Ethiopia Guji"))
        assertTrue(exportText.contains("Kenya Nyeri"))

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                val st by viewModel.stopwatchState.collectAsState()
                val coffees by viewModel.allCoffees.collectAsState()
                BrewStopwatchDialog(
                    state = st,
                    allCoffees = coffees,
                    onToggleRunning = {},
                    onReset = {},
                    onSelectMode = { viewModel.setStopwatchMode(it) },
                    onSelectBrewType = {},
                    onSetPourCount = {},
                    onUpdateStageWaterMl = { _, _ -> },
                    onSelectActiveStage = {},
                    onAdvancePourStage = {},
                    onRemovePourSplit = {},
                    onMarkFirstDrip = {},
                    onRecordEspressoShot = { viewModel.recordEspressoShot() },
                    onResetEspressoShots = { viewModel.resetEspressoShots() },
                    onUpdateDose = { viewModel.updateStopwatchDose(it) },
                    onUpdateYieldGrams = { viewModel.updateStopwatchYieldGrams(it) },
                    onUpdateTargetTimeSec = { viewModel.updateStopwatchTargetTimeSec(it) },
                    onUpdateGrindSize = { viewModel.updateStopwatchGrindSize(it) },
                    onUpdateActualYieldGrams = { viewModel.updateStopwatchActualYieldGrams(it) },
                    onUpdateEspressoOrigin = { viewModel.updateStopwatchEspressoOrigin(it) },
                    onApplyToRecipe = { _, _ -> },
                    onSaveAsNewRecipe = { _, _, _, _ -> },
                    onSaveAsNewCoffeeWithRecipe = { _, _, _, _, _, _, _, _, _ -> },
                    onLoadShotFromHistory = { viewModel.loadStopwatchFromShotHistory(it) },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Session Shot Log badges display each shot's Origin
        composeRule.onNodeWithTag("espresso_shot_origin_1").performScrollTo().assertTextContains("Ethiopia Guji")
        composeRule.onNodeWithTag("espresso_shot_origin_2").performScrollTo().assertTextContains("Kenya Nyeri")

        // Expand Save Brew card & open Add from history picker -> shows Origin badges & Origin filter chips
        composeRule.onNodeWithTag("btn_toggle_stopwatch_save_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_add_from_history").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_shot_history_picker").assertIsDisplayed()
        composeRule.onNodeWithTag("shot_history_origin_0").assertTextContains("Kenya Nyeri")
        composeRule.onNodeWithTag("shot_history_origin_1").assertTextContains("Ethiopia Guji")

        // Filter to Ethiopia Guji and pick it -> KPI Origin field reloads "Ethiopia Guji"
        composeRule.onNodeWithTag("chip_history_coffee_1").assertTextContains("Ethiopia Guji", substring = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shot_history_item_0").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_stopwatch_espresso_origin").performScrollTo().assertTextContains("Ethiopia Guji")

        viewModel.clearEspressoShotHistory()
        withTimeout(5000) {
            while (db.espressoShotHistoryDao().getRecentShotsList().isNotEmpty()) {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
        }
        ShadowLooper.idleMainLooper()
    }

    @Test
    fun testUpdateRecipeUpdatesExistingByIdWithWaterTempAndSyncsToCloud() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = CoffeeViewModel(app)
        vm.repository.awaitInitialSeed()
        withTimeout(5000) {
            while (vm.allCoffees.value.isEmpty()) {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
        }

        val targetCoffee = vm.allCoffees.value.first { cwr -> cwr.recipes.any { it.recipeType == RECIPE_TYPE_ESPRESSO } }
        val targetRecipe = targetCoffee.recipes.first { it.recipeType == RECIPE_TYPE_ESPRESSO }
        val initialCoffeeCount = vm.allCoffees.value.size
        val initialRecipeCount = targetCoffee.recipes.size

        val cloudSavedRecipes = mutableListOf<RecipeEntity>()
        vm.setStorageLocation(com.example.ui.auth.StorageLocation.FIREBASE, userId = "cloud-user-1")
        vm.syncDelegateOverride = object : CoffeeViewModel.FirestoreSyncDelegate {
            override suspend fun fetchAllUserData(userId: String) =
                Triple(emptyList<CoffeeEntity>(), emptyList<RecipeEntity>(), emptyList<com.example.data.local.entity.RoasterEntity>())
            override suspend fun fetchCustomRegions(userId: String) = emptyList<com.example.data.local.entity.CustomRegionEntity>()
            override suspend fun syncAllLocalToFirebase(
                userId: String,
                coffees: List<CoffeeEntity>,
                recipes: List<RecipeEntity>,
                roasters: List<com.example.data.local.entity.RoasterEntity>,
                authorName: String,
                customRegions: List<com.example.data.local.entity.CustomRegionEntity>
            ) {}
            override suspend fun deleteCoffee(userId: String, coffeeId: String) {}
            override suspend fun deleteRecipe(userId: String, recipeId: String) {}
            override suspend fun saveRecipe(userId: String, recipe: RecipeEntity, coffee: CoffeeEntity?, authorName: String) {
                cloudSavedRecipes.add(recipe)
            }
        }

        vm.setStopwatchBrewType(StopwatchBrewType.ESPRESSO)
        vm.updateStopwatchDose("18.5")
        vm.updateStopwatchYieldGrams("40")
        vm.updateStopwatchActualYieldGrams("41")
        vm.updateStopwatchGrindSize("2.65")
        vm.setStopwatchElapsedForTest(29_000L)

        val feedbackEvents = mutableListOf<StopwatchSaveFeedback>()
        val collectorJob = launch {
            vm.stopwatchFeedback.collect { feedbackEvents.add(it) }
        }
        delay(20)

        // Update with plain numeric water temp "93" -> normalized "93°C", exact id preserved, no insert, synced to cloud
        vm.applyStopwatchToRecipe(
            coffeeId = targetCoffee.coffee.id,
            recipeId = targetRecipe.id,
            grinder = "Niche Zero",
            machine = "Linea Micra",
            waterTemp = "93",
            waterPpm = "115"
        )

        withTimeout(5000) {
            while (cloudSavedRecipes.isEmpty() || feedbackEvents.isEmpty() || vm.isSavingStopwatch.value) {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
            val persisted = CoffeeDatabase.getDatabase(app).coffeeDao().getRecipeById(targetRecipe.id)
            while (persisted != null && vm.allCoffees.value.find { it.coffee.id == targetCoffee.coffee.id }?.recipes?.find { it.id == targetRecipe.id } != persisted) {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
        }

        val refreshedCoffee = vm.allCoffees.value.find { it.coffee.id == targetCoffee.coffee.id }!!
        assertEquals(initialCoffeeCount, vm.allCoffees.value.size)
        assertEquals(initialRecipeCount, refreshedCoffee.recipes.size)
        val updated = refreshedCoffee.recipes.find { it.id == targetRecipe.id }!!
        assertEquals(targetRecipe.id, updated.id)
        assertEquals("18.5", updated.dose)
        assertEquals("41", updated.yieldMl)
        assertEquals("29s", updated.time)
        assertEquals("2.65", updated.grindSetting)
        assertEquals("93°C", updated.waterTemp)
        assertEquals("115", updated.waterPpm)
        assertEquals("Niche Zero", updated.grinder)
        assertEquals("Linea Micra", updated.machine)

        assertEquals(1, cloudSavedRecipes.size)
        assertEquals(targetRecipe.id, cloudSavedRecipes.first().id)
        assertEquals("93°C", cloudSavedRecipes.first().waterTemp)
        assertTrue(feedbackEvents.any { it is StopwatchSaveFeedback.InfoMessage && it.message.startsWith("Recipe updated") })

        // Invalid water temperature emits explicit error and NEVER fails silently or pushes to cloud
        val countBeforeInvalid = cloudSavedRecipes.size
        vm.applyStopwatchToRecipe(
            coffeeId = targetCoffee.coffee.id,
            recipeId = targetRecipe.id,
            grinder = "Niche Zero",
            machine = "Linea Micra",
            waterTemp = "240",
            waterPpm = "115"
        )
        delay(100)
        ShadowLooper.idleMainLooper()
        assertEquals(countBeforeInvalid, cloudSavedRecipes.size)
        assertTrue(feedbackEvents.any { it is StopwatchSaveFeedback.InfoMessage && it.message.contains("105°C") })

        collectorJob.cancel()
        vm.setStorageLocation(com.example.ui.auth.StorageLocation.LOCAL)
    }

    @Test
    fun testStopwatchKpiCoffeeInfoDoesNotAutocompleteSyncsToNewCoffeeAndTargetMetDefinesOneClick() {
        val sampleCoffee = CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c_uga_sample",
                roaster = "Morra",
                name = "Uganda Bukonzo",
                originCountry = "Uganda",
                process = "Natural",
                variety = "SL14",
                notes = ""
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "r_uga_1",
                    coffeeId = "c_uga_sample",
                    grinder = "Mignon Specialita",
                    dose = "18",
                    yieldMl = "36",
                    time = "28s",
                    grindSetting = "2.5"
                )
            )
        )
        val shot1 = EspressoShotRecord(
            shotNumber = 1, totalMs = 35_000L, doseGrams = "18", yieldGrams = "36",
            grindSize = "2.25", targetYieldGrams = "36", targetTimeSec = "28",
            grinder = "Mignon Specialita", coffeeOrigin = "Uganda", timestamp = 1_000L, id = 1L
        )
        val shot2 = EspressoShotRecord(
            shotNumber = 2, totalMs = 30_500L, doseGrams = "18", yieldGrams = "36",
            grindSize = "2.5", targetYieldGrams = "36", targetTimeSec = "28",
            grinder = "Mignon Specialita", coffeeOrigin = "Uganda", timestamp = 2_000L, id = 2L
        )
        val shot3 = EspressoShotRecord(
            shotNumber = 3, totalMs = 28_200L, doseGrams = "18", yieldGrams = "36",
            grindSize = "2.75", targetYieldGrams = "36", targetTimeSec = "28",
            grinder = "Mignon Specialita", coffeeOrigin = "Uganda", timestamp = 3_000L, id = 3L
        )

        var savedNewCoffeeTuple: List<String>? = null
        var currentState = mutableStateOf(
            BrewStopwatchState(
                mode = BrewStopwatchMode.ESPRESSO,
                brewType = StopwatchBrewType.ESPRESSO,
                elapsedMs = 28_200L,
                doseGrams = "18",
                espressoYieldGrams = "36",
                espressoGrindSize = "2.75",
                espressoTargetTimeSec = "28",
                espressoShots = listOf(shot3, shot2, shot1),
                activeGrinder = "Mignon Specialita"
            )
        )

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                val st = currentState.value
                BrewStopwatchDialog(
                    state = st,
                    allCoffees = listOf(sampleCoffee),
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
                    onUpdateEspressoOrigin = { currentState.value = currentState.value.copy(espressoOrigin = it) },
                    onUpdateEspressoVariety = { currentState.value = currentState.value.copy(espressoVariety = it) },
                    onUpdateEspressoProcess = { currentState.value = currentState.value.copy(espressoProcess = it) },
                    onUpdateEspressoCoffeeName = { currentState.value = currentState.value.copy(activeCoffeeName = it) },
                    onUpdateShotContext = { g, k, n ->
                        currentState.value = currentState.value.copy(activeGrinder = g, activeCoffeeKey = k, activeCoffeeName = n)
                    },
                    onApplyToRecipe = { _, _ -> },
                    onSaveAsNewRecipe = { _, _, _, _ -> },
                    onSaveAsNewCoffeeWithRecipe = { roaster, name, country, zone, process, variety, _, _, _ ->
                        savedNewCoffeeTuple = listOf(roaster, name, country, zone, process, variety)
                    },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Coffee name in Coffee info+ MUST stay blank (not auto-completed from Save Brew dropdowns)
        assertEquals("", currentState.value.activeCoffeeName)
        composeRule.onNodeWithTag("btn_toggle_coffee_info").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_stopwatch_espresso_coffee_name").performScrollTo().assertIsDisplayed()
        assertEquals("", currentState.value.activeCoffeeName)

        // 2. Target met card shows "TARGET MET" once with check badge + seconds result right beside it + 1 click definition
        composeRule.onAllNodesWithText("Target met", substring = true, ignoreCase = true).assertCountEquals(1)
        val badgeBounds = composeRule.onNodeWithTag("badge_kpi_target_met").performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()
        val verdictBounds = composeRule.onNodeWithTag("text_kpi_verdict").performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()
        composeRule.onNodeWithTag("text_kpi_verdict").assertTextContains("28.2 s / 28 s")
        assertTrue(
            "Seconds result should follow TARGET MET badge on the top row",
            verdictBounds.left.value >= badgeBounds.right.value - 2f &&
                kotlin.math.abs(verdictBounds.top.value - badgeBounds.top.value) < 10f
        )
        composeRule.onNodeWithTag("text_kpi_grind_suggestion").performScrollTo().assertTextContains("Keep grind 2.75")
        composeRule.onNodeWithTag("text_kpi_click_definition").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("text_kpi_click_definition").assertTextContains("1 click = 0.25")
        composeRule.onNodeWithTag("text_kpi_click_seconds_impact").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("text_kpi_click_seconds_impact").assertTextContains("1 click ≈", substring = true)
        composeRule.onNodeWithTag("text_kpi_click_seconds_impact").assertTextContains("½ click ≈", substring = true)

        // 3. Completing KPI coffee info automatically pastes into + New Coffee (which is the default save mode)
        composeRule.onNodeWithTag("input_stopwatch_espresso_origin").performScrollTo().performTextReplacement("Ethiopia · Guji")
        composeRule.onNodeWithTag("input_stopwatch_espresso_variety").performScrollTo().performTextReplacement("Heirloom")
        composeRule.onNodeWithTag("input_stopwatch_espresso_process").performScrollTo().performTextReplacement("Washed")
        composeRule.onNodeWithTag("input_stopwatch_espresso_coffee_name").performScrollTo().performTextReplacement("Worka Sakaro")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("btn_toggle_stopwatch_save_card").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dropdown_save_mode").performScrollTo().assertTextContains("+ New Coffee")
        composeRule.onNodeWithTag("input_stopwatch_new_coffee_name").performScrollTo().assertTextContains("Worka Sakaro")
        composeRule.onNodeWithTag("input_stopwatch_new_coffee_origin").performScrollTo().assertTextContains("Ethiopia")
        composeRule.onNodeWithTag("input_stopwatch_new_coffee_process").performScrollTo().assertTextContains("Washed")

        composeRule.onNodeWithTag("btn_stopwatch_save_new_coffee").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertNotNull(savedNewCoffeeTuple)
        assertEquals("Worka Sakaro", savedNewCoffeeTuple!![1])
        assertEquals("Ethiopia", savedNewCoffeeTuple!![2])
        assertEquals("Guji", savedNewCoffeeTuple!![3])
        assertEquals("Washed", savedNewCoffeeTuple!![4])
        assertEquals("Heirloom", savedNewCoffeeTuple!![5])
    }

    @Test
    fun testSaveBrewToDatabaseCardStartsCollapsedInBothBrewAndEspressoTabsAndExpandsOnDemand() {
        composeRule.setContent {
            var state by androidx.compose.runtime.remember {
                mutableStateOf(
                    BrewStopwatchState(
                        mode = BrewStopwatchMode.POUR_OVER,
                        brewType = StopwatchBrewType.V60,
                        elapsedMs = 150_000L
                    )
                )
            }
            CoffeeLogTheme(darkTheme = true) {
                BrewStopwatchDialog(
                    state = state,
                    allCoffees = emptyList(),
                    onToggleRunning = {},
                    onReset = {},
                    onSelectMode = { modeOption ->
                        state = state.copy(
                            mode = modeOption,
                            brewType = if (modeOption == BrewStopwatchMode.ESPRESSO) {
                                StopwatchBrewType.ESPRESSO
                            } else {
                                StopwatchBrewType.V60
                            }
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

        // 1. Brew tab: Save Brew card starts collapsed
        composeRule.onNodeWithTag("btn_toggle_stopwatch_save_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("dropdown_save_mode").assertDoesNotExist()
        composeRule.onNodeWithTag("btn_stopwatch_save_new_coffee").assertDoesNotExist()

        // Tap to expand in Brew tab
        composeRule.onNodeWithTag("btn_toggle_stopwatch_save_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dropdown_save_mode").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_stopwatch_save_new_coffee").performScrollTo().assertIsDisplayed()

        // Tap to collapse again in Brew tab
        composeRule.onNodeWithTag("btn_toggle_stopwatch_save_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dropdown_save_mode").assertDoesNotExist()

        // 2. Switch to Espresso tab: Save Brew card also starts collapsed
        composeRule.onNodeWithTag("tab_stopwatch_espresso").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_toggle_stopwatch_save_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("dropdown_save_mode").assertDoesNotExist()
        composeRule.onNodeWithTag("btn_add_from_history").assertDoesNotExist()
        composeRule.onNodeWithTag("btn_stopwatch_save_new_coffee").assertDoesNotExist()

        // Tap to expand in Espresso tab
        composeRule.onNodeWithTag("btn_toggle_stopwatch_save_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dropdown_save_mode").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_add_from_history").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_stopwatch_save_new_coffee").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun testTimerRemembersLastDoseYieldAndTempAcrossRestartsAndModes() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm1 = CoffeeViewModel(app)

        // Configure Brew (Snap): dose, yield, temp, and pour water
        vm1.setStopwatchBrewType(StopwatchBrewType.SNAP)
        vm1.updateStopwatchDose("16")
        vm1.updateStopwatchBrewActualYieldMl("242")
        vm1.updateStopwatchWaterTemp("92")
        vm1.updatePreparedPourWaterMl(1, "60")
        vm1.updatePreparedPourWaterMl(2, "100")
        vm1.updatePreparedPourWaterMl(3, "100")

        // Switch to Espresso and configure independent dose, target yield, and temp
        vm1.setStopwatchBrewType(StopwatchBrewType.ESPRESSO)
        vm1.updateStopwatchDose("19.2")
        vm1.updateStopwatchYieldGrams("42")
        vm1.updateStopwatchWaterTemp("94")

        // Switch back to Snap -> Brew's saved dose and temp are restored cleanly
        vm1.setStopwatchBrewType(StopwatchBrewType.SNAP)
        val switchedBackBrew = vm1.stopwatchState.value
        assertEquals("16", switchedBackBrew.doseGrams)
        assertEquals("242", switchedBackBrew.brewActualYieldMl)
        assertEquals("92", switchedBackBrew.waterTemp)
        assertEquals(260, switchedBackBrew.targetWaterSumMl)

        // Simulated app restart (new ViewModel) in Brew mode -> restores Snap dose, yield, temp, pours
        val vm2 = CoffeeViewModel(app)
        val restartedBrew = vm2.stopwatchState.value
        assertEquals(StopwatchBrewType.SNAP, restartedBrew.brewType)
        assertEquals("16", restartedBrew.doseGrams)
        assertEquals("242", restartedBrew.brewActualYieldMl)
        assertEquals("92", restartedBrew.waterTemp)
        assertEquals(260, restartedBrew.targetWaterSumMl)

        // Switch to Espresso on vm2 -> restores Espresso's dose, yield, temp
        vm2.setStopwatchBrewType(StopwatchBrewType.ESPRESSO)
        val restartedEspresso = vm2.stopwatchState.value
        assertEquals("19.2", restartedEspresso.doseGrams)
        assertEquals("42", restartedEspresso.espressoYieldGrams)
        assertEquals("94", restartedEspresso.waterTemp)

        // Simulated app restart while last tab was Espresso -> restores Espresso tab, dose, yield, temp
        val vm3 = CoffeeViewModel(app)
        val finalState = vm3.stopwatchState.value
        assertEquals(StopwatchBrewType.ESPRESSO, finalState.brewType)
        assertEquals("19.2", finalState.doseGrams)
        assertEquals("42", finalState.espressoYieldGrams)
        assertEquals("94", finalState.waterTemp)
    }
}

