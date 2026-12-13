package com.example

import android.app.Activity
import android.app.Application
import android.content.Context
import android.view.ContextThemeWrapper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import com.example.ui.components.findActivity
import org.robolectric.Robolectric
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CoffeeDatabase
import com.example.data.local.CoffeeDatabaseMigrations
import com.example.data.local.entity.BrewPourStageRecord
import com.example.data.local.entity.BrewShotHistoryEntity
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RECIPE_TYPE_BREW
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.BrewShotRecord
import com.example.ui.BrewStopwatchMode
import com.example.ui.BrewStopwatchState
import com.example.ui.CoffeeViewModel
import com.example.ui.StopwatchBrewType
import com.example.ui.SyncStatus
import com.example.ui.auth.StorageLocation
import com.example.ui.dialogs.BrewGuidePreset
import com.example.ui.dialogs.BrewStopwatchDialog
import com.example.ui.dialogs.CoffeeLensDialog
import com.example.ui.dialogs.CommunityRecipesDialog
import com.example.ui.dialogs.ManageRoastersDialog
import com.example.ui.dialogs.RoasterFilterDialog
import com.example.ui.dialogs.SettingsDialog
import com.example.ui.dialogs.StopwatchSaveSection
import com.example.ui.dialogs.UseBrewGuideRecipeDialog
import com.example.ui.dialogs.buildStopwatchSummaryText
import com.example.ui.theme.CoffeeLogTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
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
class ModalLayoutAndBrewGrindTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleRoasters(count: Int = 12): List<RoasterEntity> =
        (1..count).map { idx ->
            RoasterEntity(
                name = "Roaster $idx",
                bgHex = "#261E1A",
                textHex = "#F7F2EE",
                chipHex = "#362E28",
                orderIndex = idx
            )
        }

    @Test
    @Config(qualifiers = "w360dp-h640dp")
    fun roasterFilterDialogIsCenteredWithBottomMargin() {
        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                RoasterFilterDialog(
                    selectedRoaster = "All",
                    allRoasters = sampleRoasters(),
                    allCoffees = emptyList(),
                    onSelectRoaster = {},
                    onOpenManageRoasters = {},
                    onDismiss = {}
                )
            }
        }

        val bounds = composeRule.onNodeWithTag("dialog_roaster_filter").assertIsDisplayed().getUnclippedBoundsInRoot()
        val topMargin = bounds.top.value
        val bottomMargin = 640f - bounds.bottom.value

        assertTrue("Roaster filter modal should have >= 16dp horizontal margin (left=${bounds.left})", bounds.left >= 15.dp)
        assertTrue("Roaster filter modal should have >= 20dp bottom margin (was $bottomMargin)", bottomMargin >= 19f)
        assertTrue("Roaster filter modal should have >= 20dp top margin (was $topMargin)", topMargin >= 19f)
        assertTrue("Roaster filter modal should be vertically centered (top=$topMargin, bottomMargin=$bottomMargin)", abs(topMargin - bottomMargin) <= 24f)
        composeRule.onNodeWithTag("roaster_filter_search_input").assertIsDisplayed()
        composeRule.onNodeWithText("Close").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w360dp-h360dp")
    fun roasterFilterDialogSearchAndFooterClearImeHeightViewport() {
        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                RoasterFilterDialog(
                    selectedRoaster = "All",
                    allRoasters = sampleRoasters(18),
                    allCoffees = emptyList(),
                    onSelectRoaster = {},
                    onOpenManageRoasters = {},
                    onDismiss = {}
                )
            }
        }

        val dialogBounds = composeRule.onNodeWithTag("dialog_roaster_filter").assertIsDisplayed().getUnclippedBoundsInRoot()
        val searchBounds = composeRule.onNodeWithTag("roaster_filter_search_input").assertIsDisplayed().getUnclippedBoundsInRoot()
        val manageBounds = composeRule.onNodeWithTag("btn_open_manage_from_filter").assertIsDisplayed().getUnclippedBoundsInRoot()
        val closeBounds = composeRule.onNodeWithText("Close").assertIsDisplayed().getUnclippedBoundsInRoot()

        assertTrue("Dialog must clear bottom of IME-reduced 360dp viewport (bottom=${dialogBounds.bottom})", dialogBounds.bottom <= 345.dp)
        assertTrue("Search bar stays above list/actions without overlap", searchBounds.bottom <= manageBounds.top + 12.dp)
        assertTrue("Close button must stay completely inside visible dialog", closeBounds.bottom <= dialogBounds.bottom)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp")
    fun representativeModalsAreCenteredWithBottomMargin() {
        var mode by mutableStateOf(0)
        val preset = BrewGuidePreset(
            methodName = "V60 Balanced",
            brewMethod = "V60",
            dose = "15",
            targetWaterMl = "250",
            yieldMl = "225",
            timeSec = 165,
            grindSetting = "24",
            waterTemp = "93°C",
            waterPpm = "65",
            stages = listOf(BrewPourStageRecord(1, "Bloom", "50", 35), BrewPourStageRecord(2, "Main", "200", 130))
        )
        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                when (mode) {
                    0 -> ManageRoastersDialog(
                        roasters = sampleRoasters(),
                        coffees = emptyList(),
                        onAddRoaster = {},
                        onRenameRoaster = { _, _ -> },
                        onDeleteRoaster = {},
                        onDismiss = {}
                    )
                    1 -> CommunityRecipesDialog(
                        publicRecipes = emptyList(),
                        searchQuery = "",
                        onSearchQueryChange = {},
                        onImportRecipe = {},
                        onDismiss = {}
                    )
                    2 -> UseBrewGuideRecipeDialog(
                        preset = preset,
                        allCoffees = emptyList(),
                        onDismiss = {},
                        onConfirmSave = { _, _, _, _, _ -> }
                    )
                    else -> SettingsDialog(
                        currentLocation = StorageLocation.LOCAL,
                        currentUser = null,
                        syncStatus = SyncStatus.SYNCED,
                        isAutoSyncEnabled = false,
                        lastSyncTime = null,
                        pendingChangesCount = 0,
                        syncFeedbackMessage = null,
                        totalCoffeesCount = 5,
                        totalRecipesCount = 8,
                        onToggleAutoSync = {},
                        onTriggerFullSync = {},
                        onSwitchStorageRequested = {},
                        onSignOutRequested = {},
                        onOpenExportImport = {},
                        onDismiss = {}
                    )
                }
            }
        }

        val manageBounds = composeRule.onNodeWithTag("dialog_manage_roasters").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("Manage Roasters modal must clear screen bottom (${manageBounds.bottom})", manageBounds.bottom <= 622.dp)
        assertTrue("Manage Roasters modal must be centered vertically", abs((640f - manageBounds.bottom.value) - manageBounds.top.value) <= 24f)

        mode = 1
        composeRule.waitForIdle()
        val communityBounds = composeRule.onNodeWithTag("dialog_community_recipes").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("Community modal must clear screen bottom (${communityBounds.bottom})", communityBounds.bottom <= 626.dp)
        assertTrue("Community modal must be centered vertically", abs((640f - communityBounds.bottom.value) - communityBounds.top.value) <= 24f)

        mode = 2
        composeRule.waitForIdle()
        val guideBounds = composeRule.onNodeWithTag("dialog_use_brew_guide_recipe").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("Brew Guide Save modal must clear screen bottom (${guideBounds.bottom})", guideBounds.bottom <= 622.dp)
        assertTrue("Brew Guide Save modal must clear screen top (${guideBounds.top})", guideBounds.top >= 18.dp)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp")
    fun settingsDialogIsCenteredWithBottomMargin() {
        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                SettingsDialog(
                    currentLocation = StorageLocation.LOCAL,
                    currentUser = null,
                    syncStatus = SyncStatus.SYNCED,
                    isAutoSyncEnabled = false,
                    lastSyncTime = null,
                    pendingChangesCount = 0,
                    syncFeedbackMessage = null,
                    totalCoffeesCount = 5,
                    totalRecipesCount = 8,
                    onToggleAutoSync = {},
                    onTriggerFullSync = {},
                    onSwitchStorageRequested = {},
                    onSignOutRequested = {},
                    onOpenExportImport = {},
                    onDismiss = {}
                )
            }
        }
        val headerBounds = composeRule.onNodeWithTag("row_settings_header").assertIsDisplayed().getUnclippedBoundsInRoot()
        val closeBounds = composeRule.onNodeWithText("Close").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("Settings modal top (${headerBounds.top}) clears screen top", headerBounds.top >= 18.dp)
        assertTrue("Settings modal footer (${closeBounds.bottom}) clears screen bottom", closeBounds.bottom <= 610.dp)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp")
    fun manageRoastersDoneButtonIsInHeaderRowAndCompact() {
        var dismissed = false
        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                ManageRoastersDialog(
                    roasters = sampleRoasters(8),
                    coffees = emptyList(),
                    onAddRoaster = {},
                    onRenameRoaster = { _, _ -> },
                    onDeleteRoaster = {},
                    onDismiss = { dismissed = true }
                )
            }
        }

        val dialogBounds = composeRule.onNodeWithTag("dialog_manage_roasters").assertIsDisplayed().getUnclippedBoundsInRoot()
        val titleBounds = composeRule.onNodeWithText("Manage Roasters").assertIsDisplayed().getUnclippedBoundsInRoot()
        val doneBounds = composeRule.onNodeWithTag("btn_manage_roasters_done").assertIsDisplayed().getUnclippedBoundsInRoot()
        val searchBounds = composeRule.onNodeWithTag("manage_roasters_search_bar").assertIsDisplayed().getUnclippedBoundsInRoot()

        assertTrue("Done button should sit on same header row as Manage Roasters", abs(titleBounds.top.value - doneBounds.top.value) <= 18f)
        assertTrue("Done button should appear to the right of title", titleBounds.right <= doneBounds.left)
        assertTrue("Done button must sit above the search bar", doneBounds.bottom <= searchBounds.top + 4.dp)
        assertTrue("Compact Manage Roasters dialog height should stay <= 480dp (was ${dialogBounds.bottom - dialogBounds.top})", (dialogBounds.bottom - dialogBounds.top) <= 480.dp)

        composeRule.onNodeWithTag("btn_manage_roasters_done").performClick()
        assertTrue("Clicking header Done button dismisses dialog", dismissed)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp")
    fun coffeeLensHasSameRowCameraUploadCompactRulesAndBottomPadding() {
        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                CoffeeLensDialog(
                    onDismiss = {},
                    onSaveNew = {}
                )
            }
        }

        val camBounds = composeRule.onNodeWithTag("btn_lens_live_camera").assertIsDisplayed().getUnclippedBoundsInRoot()
        val pickBounds = composeRule.onNodeWithTag("btn_lens_pick_photos").assertIsDisplayed().getUnclippedBoundsInRoot()
        val rulesBounds = composeRule.onNodeWithTag("card_lens_extraction_rules").assertIsDisplayed().getUnclippedBoundsInRoot()

        assertTrue("Live Camera and Upload Photos must share the same row", abs(camBounds.top.value - pickBounds.top.value) <= 6f)
        assertTrue("Upload Photos sits to the right of Live Camera", camBounds.right <= pickBounds.left)
        assertTrue("Active Extraction Rules card should be compact (<= 130dp, was ${rulesBounds.bottom - rulesBounds.top})", (rulesBounds.bottom - rulesBounds.top) <= 130.dp)

        composeRule.onNodeWithTag("chip_preset_handwritten_rules").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("badge_rules_verification_summary").performScrollTo().assertTextContains("Matched 4/4 rules")
        composeRule.onNodeWithTag("rule_status_dose").performScrollTo().assertTextContains("✓ 18.2g")
        composeRule.onNodeWithTag("rule_status_yield").performScrollTo().assertTextContains("✓ 40ml")
        composeRule.onNodeWithTag("rule_status_time").performScrollTo().assertTextContains("✓ 30s")
        composeRule.onNodeWithTag("rule_status_grind").performScrollTo().assertTextContains("✓ 6.5")

        val notesBounds = composeRule.onNodeWithTag("input_lens_notes").performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()
        val confirmBounds = composeRule.onNodeWithTag("btn_lens_add_confirm").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("Bottom field inside Coffee Lens clears footer without clipping", notesBounds.bottom <= confirmBounds.top - 10.dp)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp")
    fun brewTimerGrindFieldRendersCleanlyIncludesSummaryAndPrefillsOnRecipeUpdate() {
        val brewRecipe = RecipeEntity(
            id = "rec_v60_grind",
            coffeeId = "c_v60_1",
            grinder = "Comandante C40",
            machine = "V60",
            dose = "15",
            targetWaterMl = "250",
            yieldMl = "225",
            time = "165s",
            grindSetting = "24",
            waterTemp = "93°C",
            recipeType = RECIPE_TYPE_BREW,
            brewMethod = "V60"
        )
        val cwr = CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c_v60_1",
                roaster = "Test Roaster",
                name = "Worka",
                origin = "Ethiopia",
                process = "Washed",
                variety = "Heirloom",
                notes = ""
            ),
            recipes = listOf(brewRecipe)
        )
        var state by mutableStateOf(
            BrewStopwatchState(
                mode = BrewStopwatchMode.POUR_OVER,
                brewType = StopwatchBrewType.V60,
                elapsedMs = 165_000L
            )
        )

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                BrewStopwatchDialog(
                        state = state,
                        allCoffees = listOf(cwr),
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
                        onUpdateBrewYieldMl = { state = state.copy(brewActualYieldMl = it) },
                        onUpdateBrewGrindSize = { state = state.copy(brewGrindSize = it) },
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

        val doseBounds = composeRule.onNodeWithTag("input_stopwatch_dose").performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()
        val grindBounds = composeRule.onNodeWithTag("input_stopwatch_brew_grind").performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()
        val targetWaterBounds = composeRule.onNodeWithTag("text_target_water_sum").performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()

        assertTrue("Brew grind field sits cleanly beside Target Water without colliding", grindBounds.right <= targetWaterBounds.left + 8.dp || grindBounds.bottom <= doseBounds.bottom + 90.dp)

        composeRule.onNodeWithTag("input_stopwatch_brew_grind").performTextReplacement("24 clicks")
        composeRule.waitForIdle()
        assertEquals("24 clicks", state.brewGrindSize)
        assertTrue(buildStopwatchSummaryText(state).contains("Grind 24 clicks"))

        // Clear brewGrindSize and open Update Existing mode to verify prefill from existing brew recipe
        state = state.copy(brewGrindSize = "")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_toggle_stopwatch_save_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dropdown_save_mode").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_save_mode_update_recipe").performClick()
        composeRule.waitForIdle()

        assertEquals("24", state.brewGrindSize)
        composeRule.onNodeWithTag("input_stopwatch_brew_grind").performScrollTo().assertTextContains("24")
        val timerDialogBounds = composeRule.onNodeWithTag("dialog_brew_stopwatch").assertIsDisplayed().getUnclippedBoundsInRoot()
        val copyButtonBounds = composeRule.onNodeWithTag("btn_stopwatch_copy").performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("Last actions inside Timer modal keep internal bottom clearance", copyButtonBounds.bottom <= timerDialogBounds.bottom - 14.dp)
    }

    @Test
    fun brewTimerGrindPersistsToNewAndUpdatedRecipesAndHistoryAndMigratesV26ToV27() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "brew_grind_migration_v26_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        // 1. Verify Migration v26 -> v27 preserves existing brew_shot_history and adds grindSize
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(object : SupportSQLiteOpenHelper.Callback(26) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `coffees` (`id` TEXT NOT NULL, `roaster` TEXT NOT NULL, `name` TEXT NOT NULL, `originCountry` TEXT NOT NULL, `originZone` TEXT NOT NULL, `farm` TEXT NOT NULL, `altitude` TEXT NOT NULL, `origin` TEXT NOT NULL, `process` TEXT NOT NULL, `variety` TEXT NOT NULL, `notes` TEXT NOT NULL, `digitalPassportUrl` TEXT NOT NULL, `roastLevel` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `recipes` (`id` TEXT NOT NULL, `coffeeId` TEXT NOT NULL, `grinder` TEXT NOT NULL, `grinderType` TEXT NOT NULL, `grinderUpgrade` TEXT NOT NULL, `machine` TEXT NOT NULL, `dose` TEXT NOT NULL, `yieldMl` TEXT NOT NULL, `time` TEXT NOT NULL, `grindSetting` TEXT NOT NULL, `waterTemp` TEXT NOT NULL, `roast` TEXT NOT NULL, `notes` TEXT NOT NULL, `isPublic` INTEGER NOT NULL, `orderIndex` INTEGER NOT NULL, `recipeType` TEXT NOT NULL, `brewMethod` TEXT NOT NULL, `targetWaterMl` TEXT NOT NULL, `pourStagesJson` TEXT NOT NULL, `waterPpm` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`coffeeId`) REFERENCES `coffees`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_recipes_coffeeId` ON `recipes` (`coffeeId`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `roasters` (`name` TEXT NOT NULL, `bgHex` TEXT NOT NULL, `textHex` TEXT NOT NULL, `chipHex` TEXT NOT NULL, `orderIndex` INTEGER NOT NULL, PRIMARY KEY(`name`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `custom_regions` (`id` TEXT NOT NULL, `countryCanonical` TEXT NOT NULL, `regionCanonical` TEXT NOT NULL, `isCustom` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_custom_regions_countryCanonical_regionCanonical` ON `custom_regions` (`countryCanonical`, `regionCanonical`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `coffee_processes` (`processKey` TEXT NOT NULL, `canonicalName` TEXT NOT NULL, `isDefault` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`processKey`))")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_coffee_processes_canonicalName` ON `coffee_processes` (`canonicalName`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `coffee_beans` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `roaster` TEXT NOT NULL, `roastLevel` TEXT NOT NULL, `origin` TEXT NOT NULL, `processingMethod` TEXT NOT NULL, `variety` TEXT NOT NULL, `altitude` TEXT NOT NULL, `notes` TEXT NOT NULL, `coffeeId` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `espresso_shot_history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `shotNumber` INTEGER NOT NULL, `totalMs` INTEGER NOT NULL, `firstDripMs` INTEGER, `doseGrams` TEXT NOT NULL, `targetYieldGrams` TEXT NOT NULL, `actualYieldGrams` TEXT NOT NULL, `grindSize` TEXT NOT NULL, `ratio` TEXT NOT NULL, `targetTimeSec` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `grinder` TEXT NOT NULL DEFAULT '', `coffeeKey` TEXT NOT NULL DEFAULT '', `coffeeName` TEXT NOT NULL DEFAULT '', `coffeeOrigin` TEXT NOT NULL DEFAULT '', `excludedFromLearning` INTEGER NOT NULL DEFAULT 0, `coffeeVariety` TEXT NOT NULL DEFAULT '', `coffeeProcess` TEXT NOT NULL DEFAULT '', `waterTemp` TEXT NOT NULL DEFAULT '', `waterPpm` TEXT NOT NULL DEFAULT '')")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `grinder_learning` (`grinderKey` TEXT NOT NULL, `grinderName` TEXT NOT NULL, `secondsPerGrindUnit` REAL, `sampleCount` INTEGER NOT NULL, `grindStep` REAL NOT NULL, `minGrind` REAL NOT NULL, `lastUpdated` INTEGER NOT NULL, `baseSecondsPerGrindUnit` REAL, `baseSampleCount` INTEGER NOT NULL, `activeSessionKey` TEXT NOT NULL, `activeSessionLastTimestamp` INTEGER NOT NULL, `linesBetweenWholeNumbers` INTEGER NOT NULL DEFAULT 3, `numbersPerTurn` INTEGER NOT NULL DEFAULT 20, `maxGrind` REAL NOT NULL DEFAULT 30.0, `directionOverride` TEXT NOT NULL DEFAULT '', `grinderType` TEXT NOT NULL DEFAULT 'Original', `grinderUpgrade` TEXT NOT NULL DEFAULT '', `zeroPointOffset` REAL NOT NULL DEFAULT 0.0, PRIMARY KEY(`grinderKey`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `knowledge_room_entries` (`id` TEXT NOT NULL, `userEmail` TEXT NOT NULL, `entryKey` TEXT NOT NULL, `sourceType` TEXT NOT NULL, `skillCategory` TEXT NOT NULL, `title` TEXT NOT NULL, `content` TEXT NOT NULL, `tags` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_knowledge_room_entries_userEmail` ON `knowledge_room_entries` (`userEmail`)")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_knowledge_room_entries_userEmail_entryKey` ON `knowledge_room_entries` (`userEmail`, `entryKey`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `user_token_accounts` (`userEmail` TEXT NOT NULL, `userUid` TEXT NOT NULL, `displayName` TEXT NOT NULL, `dailyTokenQuota` INTEGER NOT NULL, `todayDateKey` TEXT NOT NULL, `todayPromptTokens` INTEGER NOT NULL, `todayCompletionTokens` INTEGER NOT NULL, `todayTotalTokens` INTEGER NOT NULL, `lifetimePromptTokens` INTEGER NOT NULL, `lifetimeCompletionTokens` INTEGER NOT NULL, `lifetimeTotalTokens` INTEGER NOT NULL, `requestsToday` INTEGER NOT NULL, `lifetimeRequests` INTEGER NOT NULL, `lastScanAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`userEmail`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `user_grinders` (`grinderKey` TEXT NOT NULL, `name` TEXT NOT NULL, `stepSize` REAL NOT NULL, `totalWheelSteps` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `linesBetweenWholeNumbers` INTEGER NOT NULL DEFAULT 3, `minGrind` REAL NOT NULL DEFAULT 0.0, `maxGrind` REAL NOT NULL DEFAULT 30.0, `directionOverride` TEXT NOT NULL DEFAULT '', `grinderType` TEXT NOT NULL DEFAULT 'Original', `grinderUpgrade` TEXT NOT NULL DEFAULT '', `zeroPointOffset` REAL NOT NULL DEFAULT 0.0, PRIMARY KEY(`grinderKey`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `brew_shot_history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `brewNumber` INTEGER NOT NULL, `brewMethod` TEXT NOT NULL, `totalMs` INTEGER NOT NULL, `doseGrams` TEXT NOT NULL, `targetWaterMl` TEXT NOT NULL, `actualYieldMl` TEXT NOT NULL, `ratio` TEXT NOT NULL, `pourCount` INTEGER NOT NULL, `pourStagesJson` TEXT NOT NULL, `waterTemp` TEXT NOT NULL, `waterPpm` TEXT NOT NULL, `grinder` TEXT NOT NULL, `coffeeKey` TEXT NOT NULL, `coffeeName` TEXT NOT NULL, `coffeeOrigin` TEXT NOT NULL, `coffeeVariety` TEXT NOT NULL, `coffeeProcess` TEXT NOT NULL, `timestamp` INTEGER NOT NULL)")
                        db.execSQL("INSERT INTO `brew_shot_history` (`brewNumber`, `brewMethod`, `totalMs`, `doseGrams`, `targetWaterMl`, `actualYieldMl`, `ratio`, `pourCount`, `pourStagesJson`, `waterTemp`, `waterPpm`, `grinder`, `coffeeKey`, `coffeeName`, `coffeeOrigin`, `coffeeVariety`, `coffeeProcess`, `timestamp`) VALUES (1, 'V60', 160000, '15', '250', '230', '1 : 15.3', 3, '[]', '93°C', '70', 'Comandante', 'c1', 'Legacy V60', 'Kenya', 'SL28', 'Washed', 1700000000000)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        helper.writableDatabase.close()
        helper.close()

        val migratedDb = Room.databaseBuilder(context, CoffeeDatabase::class.java, dbFile.absolutePath)
            .addMigrations(*CoffeeDatabaseMigrations.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        try {
            val migratedList = migratedDb.brewShotHistoryDao().getRecentBrewsList()
            assertEquals(1, migratedList.size)
            assertEquals("", migratedList.first().grindSize)

            migratedDb.brewShotHistoryDao().insertBrew(
                BrewShotHistoryEntity(
                    brewNumber = 2,
                    brewMethod = "Snap",
                    totalMs = 175_000L,
                    doseGrams = "16",
                    targetWaterMl = "260",
                    actualYieldMl = "240",
                    grindSize = "22"
                )
            )
            val updatedList = migratedDb.brewShotHistoryDao().getRecentBrewsList()
            assertTrue(updatedList.any { it.brewMethod == "Snap" && it.grindSize == "22" })
        } finally {
            migratedDb.close()
            dbFile.delete()
        }

        // 2. Verify CoffeeViewModel brew grind roundtrips through recipes and brew history independently from espresso grind
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = CoffeeViewModel(app)
        vm.clearBrewShotHistory()
        withTimeout(5_000) {
            while (vm.stopwatchState.value.brewHistory.isNotEmpty()) {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
        }

        vm.setStopwatchBrewType(StopwatchBrewType.V60)
        vm.updateStopwatchDose("15")
        vm.updateStopwatchBrewGrindSize("25")
        assertEquals("2.5", vm.stopwatchState.value.espressoGrindSize)
        vm.setStopwatchElapsedForTest(165_000L)

        vm.saveStopwatchAsNewCoffeeWithRecipe(
            roaster = "Timer Grind Roasters",
            coffeeName = "Brew Grind Lot",
            grinder = "Comandante C40",
            machine = "V60",
            waterTemp = "93"
        )
        withTimeout(5_000) {
            while (vm.isSavingStopwatch.value || vm.allCoffees.value.none { it.coffee.name == "Brew Grind Lot" }) {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
        }
        val savedCoffee = vm.allCoffees.value.first { it.coffee.name == "Brew Grind Lot" }
        val savedRecipe = savedCoffee.recipes.first()
        assertEquals(RECIPE_TYPE_BREW, savedRecipe.recipeType)
        assertEquals("25", savedRecipe.grindSetting)

        // Record brew shot to history with grind 27, update recipe to 27, then restore from history
        vm.updateStopwatchBrewGrindSize("27")
        vm.recordBrewShot()
        withTimeout(5_000) {
            while (vm.stopwatchState.value.brewHistory.none { it.grindSize == "27" }) {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
        }
        val recordedBrew = vm.stopwatchState.value.brewHistory.first { it.grindSize == "27" }

        vm.applyStopwatchToRecipe(savedCoffee.coffee.id, savedRecipe.id)
        withTimeout(5_000) {
            while (vm.isSavingStopwatch.value || vm.allCoffees.value.first { it.coffee.id == savedCoffee.coffee.id }.recipes.first().grindSetting != "27") {
                ShadowLooper.idleMainLooper()
                delay(20)
            }
        }
        assertEquals("27", vm.allCoffees.value.first { it.coffee.id == savedCoffee.coffee.id }.recipes.first().grindSetting)

        vm.updateStopwatchBrewGrindSize("99")
        vm.loadStopwatchFromBrewHistory(recordedBrew)
        assertEquals("27", vm.stopwatchState.value.brewGrindSize)
        assertEquals("2.5", vm.stopwatchState.value.espressoGrindSize)
    }

    @Test
    @Config(qualifiers = "w360dp-h520dp")
    fun coffeeLensKeepsFooterButtonsAndBottomContentVisibleInsideSafeMargins() {
        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 28.dp, bottom = 48.dp)
                ) {
                    CoffeeLensDialog(
                        onDismiss = {},
                        onSaveNew = {}
                    )
                }
            }
        }

        val dialogBounds = composeRule.onNodeWithTag("dialog_coffee_lens").assertIsDisplayed().getUnclippedBoundsInRoot()
        val cancelBounds = composeRule.onNodeWithTag("btn_lens_cancel").assertIsDisplayed().getUnclippedBoundsInRoot()
        val confirmBounds = composeRule.onNodeWithTag("btn_lens_add_confirm").assertIsDisplayed().getUnclippedBoundsInRoot()

        assertTrue("Lens modal top (${dialogBounds.top}) must clear status bar + outer margin", dialogBounds.top >= 44.dp)
        assertTrue("Lens modal bottom (${dialogBounds.bottom}) must clear 48dp nav bar + outer margin on 520dp screen", dialogBounds.bottom <= 456.dp)
        assertTrue("Cancel button (${cancelBounds.bottom}) must sit completely inside modal (${dialogBounds.bottom})", cancelBounds.bottom <= dialogBounds.bottom - 8.dp)
        assertTrue("Add Coffee button (${confirmBounds.bottom}) must sit completely inside modal (${dialogBounds.bottom})", confirmBounds.bottom <= dialogBounds.bottom - 8.dp)

        // Scroll to the very bottom of the Lens body and verify final Tasting Notes card clears the footer cleanly
        val notesBounds = composeRule.onNodeWithTag("input_lens_notes").performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("Scrolled notes field (${notesBounds.bottom}) must sit completely above Add button (${confirmBounds.top})", notesBounds.bottom <= confirmBounds.top - 10.dp)

        // Switch to Update Existing mode and verify wider confirm label also fits without bottom clipping
        composeRule.onNodeWithTag("tab_lens_update_existing").performScrollTo().performClick()
        composeRule.waitForIdle()
        val updateConfirmBounds = composeRule.onNodeWithTag("btn_lens_add_confirm").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("Update Coffee & Recipe button (${updateConfirmBounds.bottom}) stays completely inside modal", updateConfirmBounds.bottom <= dialogBounds.bottom - 8.dp)
    }

    @Test
    fun contextFindActivityUnwrapsNestedContextWrappers() {
        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        val activity = controller.get()
        val wrapped = ContextThemeWrapper(ContextThemeWrapper(activity, 0), 0)
        assertEquals(activity, wrapped.findActivity())
    }
}
