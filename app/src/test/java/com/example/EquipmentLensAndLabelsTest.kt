package com.example

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.equipment.EquipmentPrefs
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.LabelLanguageDictionary
import com.example.data.lens.OcrScanPage
import com.example.data.lens.RuleMatchStatus
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RECIPE_TYPE_ESPRESSO
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.BrewStopwatchMode
import com.example.ui.BrewStopwatchState
import com.example.ui.CoffeeViewModel
import com.example.ui.StopwatchBrewType
import com.example.ui.SyncCheckState
import com.example.ui.SyncStatus
import com.example.ui.auth.StorageLocation
import com.example.ui.components.CoffeeCard
import com.example.ui.dialogs.BrewStopwatchDialog
import com.example.ui.dialogs.CoffeeLensDialog
import com.example.ui.dialogs.NormalizationHistoryDialog
import com.example.ui.dialogs.SettingsDialog
import com.example.ui.theme.CoffeeLogTheme
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h915dp")
class EquipmentLensAndLabelsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("coffee_log_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    // =========================================================================
    // 1. REMEMBER GRINDER & MACHINE + 1-TAP SELECTION
    // =========================================================================

    @Test
    fun equipmentPrefsRemembersDeduplicatesAndPrioritizesPreferred() {
        val prefs = context.getSharedPreferences("coffee_log_prefs", Context.MODE_PRIVATE)
        EquipmentPrefs.rememberGrinder(prefs, "DF64 Gen 2")
        EquipmentPrefs.rememberGrinder(prefs, "Niche Zero")
        EquipmentPrefs.rememberGrinder(prefs, "df64 gen 2") // case-insensitive dedup
        EquipmentPrefs.setPreferredGrinder(prefs, "Comandante C40")

        EquipmentPrefs.rememberMachine(prefs, "Bianca V3")
        EquipmentPrefs.setPreferredMachine(prefs, "Linea Micra")

        val dbCoffees = listOf(
            CoffeeWithRecipes(
                coffee = CoffeeEntity(
                    id = "c1",
                    roaster = "Guido",
                    name = "Kenya",
                    process = "Washed",
                    variety = "SL28",
                    notes = ""
                ),
                recipes = listOf(
                    RecipeEntity(
                        id = "r1",
                        coffeeId = "c1",
                        grinder = "Lagom P64",
                        machine = "Decent DE1",
                        dose = "18.2"
                    )
                )
            )
        )

        val state = EquipmentPrefs.loadState(prefs, dbCoffees)
        assertEquals("Comandante C40", state.preferredGrinder)
        assertEquals("Linea Micra", state.preferredMachine)
        assertEquals(listOf("Comandante C40", "df64 gen 2", "Niche Zero", "Lagom P64"), state.rememberedGrinders)
        assertEquals(listOf("Linea Micra", "Bianca V3", "Decent DE1"), state.rememberedMachines)
    }

    @Test
    fun coffeeViewModelRemembersEquipmentAndSettingsSavesPreferredDefaults() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = CoffeeViewModel(app)

        vm.setPreferredGrinder("Eureka Mignon")
        vm.setPreferredMachine("Profitec GO")
        assertEquals("Eureka Mignon", vm.equipmentState.value.preferredGrinder)
        assertEquals("Profitec GO", vm.equipmentState.value.preferredMachine)

        var savedGrinder = ""
        var savedMachine = ""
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
                    totalCoffeesCount = 1,
                    totalRecipesCount = 1,
                    syncCheckState = SyncCheckState.Idle,
                    isDarkMode = true,
                    onToggleDarkMode = {},
                    onCheckSyncHealth = {},
                    onToggleAutoSync = {},
                    onTriggerFullSync = {},
                    onSwitchStorageRequested = {},
                    onSignOutRequested = {},
                    onOpenShareSync = {},
                    onOpenExportImport = {},
                    onOpenNormalizationHistory = {},
                    onResetDatabase = {},
                    preferredGrinder = vm.equipmentState.value.preferredGrinder,
                    preferredMachine = vm.equipmentState.value.preferredMachine,
                    rememberedGrinders = vm.equipmentState.value.rememberedGrinders,
                    rememberedMachines = vm.equipmentState.value.rememberedMachines,
                    onSavePreferredGrinder = {
                        savedGrinder = it
                        vm.setPreferredGrinder(it)
                    },
                    onSavePreferredMachine = {
                        savedMachine = it
                        vm.setPreferredMachine(it)
                    },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("input_settings_preferred_grinder")
            .performScrollTo()
            .performTextReplacement("Mazzer Philos")
        composeRule.onNodeWithTag("input_settings_preferred_machine")
            .performScrollTo()
            .performTextReplacement("Lelit Mara X")
        composeRule.onNodeWithTag("btn_save_settings_equipment")
            .performScrollTo()
            .performClick()

        assertEquals("Mazzer Philos", savedGrinder)
        assertEquals("Lelit Mara X", savedMachine)
        assertEquals("Mazzer Philos", vm.equipmentState.value.preferredGrinder)
        assertEquals("Lelit Mara X", vm.equipmentState.value.preferredMachine)
    }

    @Test
    fun coffeeCardOneTapEquipmentPickUpdatesRecipeFields() {
        var updatedField = ""
        var updatedValue = ""
        val sampleCoffee = CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c-eq",
                roaster = "Mabo",
                name = "Condor",
                process = "Washed",
                variety = "Caturra",
                notes = ""
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "r-eq",
                    coffeeId = "c-eq",
                    recipeType = RECIPE_TYPE_ESPRESSO,
                    grinder = "DF64",
                    machine = "Bianca",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "28",
                    grindSetting = "1.2",
                    waterTemp = "93"
                )
            )
        )

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    CoffeeCard(
                        coffeeWithRecipes = sampleCoffee,
                        roasterEntity = null,
                        allRoasters = emptyList(),
                        onUpdateCoffeeField = { _, _, _ -> },
                        onUpdateRecipeField = { _, _, field, value ->
                            updatedField = field
                            updatedValue = value
                        },
                        onAddRecipe = {},
                        onDeleteRecipe = { _, _ -> },
                        onDeleteCoffee = {},
                        onCopyCoffee = { _, _ -> },
                        rememberedGrinders = listOf("Niche Zero", "DF64"),
                        rememberedMachines = listOf("Linea Micra", "Bianca"),
                        preferredGrinder = "Niche Zero",
                        preferredMachine = "Linea Micra"
                    )
                }
            }
        }

        composeRule.onNodeWithTag("btn_pick_recipe_grinder_r-eq").performScrollTo().performClick()
        composeRule.onNodeWithTag("option_recipe_grinder_r-eq_0").performClick()
        assertEquals("grinder", updatedField)
        assertEquals("Niche Zero", updatedValue)

        composeRule.onNodeWithTag("btn_pick_recipe_machine_r-eq").performScrollTo().performClick()
        composeRule.onNodeWithTag("option_recipe_machine_r-eq_0").performClick()
        assertEquals("machine", updatedField)
        assertEquals("Linea Micra", updatedValue)
    }

    @Test
    fun brewStopwatchPrefillsPreferredEquipmentAndAllowsOneTapChipSwitch() {
        val state = BrewStopwatchState(
            mode = BrewStopwatchMode.ESPRESSO,
            brewType = StopwatchBrewType.ESPRESSO,
            elapsedMs = 28_000L,
            doseGrams = "18.2",
            espressoActualYieldGrams = "40",
            espressoGrindSize = "1.4"
        )

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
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
                    preferredMachine = "Linea Micra",
                    rememberedGrinders = listOf("Niche Zero", "Comandante C40"),
                    rememberedMachines = listOf("Linea Micra", "Flair 58"),
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("btn_save_mode_new_coffee").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_stopwatch_new_coffee_grinder")
            .performScrollTo()
            .assertTextContains("Niche Zero")
        composeRule.onNodeWithTag("input_stopwatch_new_coffee_machine")
            .performScrollTo()
            .assertTextContains("Linea Micra")

        // Ensure quick chips strip is vertically scrolled into Dialog viewport before horizontal scroll/click
        composeRule.onNodeWithTag("btn_add_from_history").performScrollTo()
        composeRule.onNodeWithTag("chip_stopwatch_new_coffee_grinder_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_stopwatch_new_coffee_grinder")
            .performScrollTo()
            .assertTextContains("Comandante C40")

        composeRule.onNodeWithTag("btn_add_from_history").performScrollTo()
        composeRule.onNodeWithTag("chip_stopwatch_new_coffee_machine_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_stopwatch_new_coffee_machine")
            .performScrollTo()
            .assertTextContains("Flair 58")
    }

    // =========================================================================
    // 2. SCAN °C | K TOGGLE MATCHES RECIPE CARDS STYLE & POSITION
    // =========================================================================

    @Test
    fun coffeeLensTempToggleMatchesRecipeCardGeometryPositionAndKelvinConversion() {
        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                CoffeeLensDialog(
                    onDismiss = {},
                    onSaveNew = {}
                )
            }
        }

        composeRule.onNodeWithTag("input_lens_water_temp").performScrollTo()

        val toggleBounds = composeRule.onNodeWithTag("lens_toggle_temp_unit").getUnclippedBoundsInRoot()
        val labelBounds = composeRule.onNodeWithText("WATER TEMP").getUnclippedBoundsInRoot()
        val fieldBounds = composeRule.onNodeWithTag("input_lens_water_temp").getUnclippedBoundsInRoot()
        val cBounds = composeRule.onNodeWithTag("lens_temp_unit_celsius").getUnclippedBoundsInRoot()
        val kBounds = composeRule.onNodeWithTag("lens_temp_unit_kelvin").getUnclippedBoundsInRoot()

        assertTrue(
            "Lens °C|K toggle (${toggleBounds.right}) must sit in front of WATER TEMP (${labelBounds.left})",
            toggleBounds.right <= labelBounds.left + 1.dp
        )
        assertTrue(
            "Water temp field (${fieldBounds.left}) must sit next to WATER TEMP (${labelBounds.right})",
            fieldBounds.left >= labelBounds.right - 1.dp
        )
        val labelCenterY = (labelBounds.top + labelBounds.bottom) / 2
        val fieldCenterY = (fieldBounds.top + fieldBounds.bottom) / 2
        assertTrue(
            "WATER TEMP and input must share the same row",
            abs(labelCenterY.value - fieldCenterY.value) <= 12f
        )

        val cW = (cBounds.right - cBounds.left).value
        val cH = (cBounds.bottom - cBounds.top).value
        val kW = (kBounds.right - kBounds.left).value
        val kH = (kBounds.bottom - kBounds.top).value
        assertTrue("°C ($cW) and K ($kW) widths must match", abs(cW - kW) <= 0.5f)
        assertTrue("°C ($cH) and K ($kH) heights must match", abs(cH - kH) <= 0.5f)
        assertTrue("°C/K buttons must be squarish ($cW x $cH)", abs(cW - cH) <= 4f)

        composeRule.onNodeWithTag("input_lens_water_temp").performScrollTo().performTextReplacement("93")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lens_temp_unit_kelvin").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_lens_water_temp").performScrollTo().assertTextContains("366.15")
    }

    // =========================================================================
    // 3. CLEARER LABEL: FIELD CLEANUP & UNDO LOG
    // =========================================================================

    @Test
    fun settingsDialogUsesFieldCleanupAndUndoLogLabel() {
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
                    totalCoffeesCount = 0,
                    totalRecipesCount = 0,
                    syncCheckState = SyncCheckState.Idle,
                    isDarkMode = true,
                    onToggleDarkMode = {},
                    onCheckSyncHealth = {},
                    onToggleAutoSync = {},
                    onTriggerFullSync = {},
                    onSwitchStorageRequested = {},
                    onSignOutRequested = {},
                    onOpenShareSync = {},
                    onOpenExportImport = {},
                    onOpenNormalizationHistory = {},
                    onResetDatabase = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("btn_settings_normalization_history")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Field Cleanup & Undo Log").assertIsDisplayed()
        composeRule.onAllNodesWithText("Extraction History & Undo Log").assertCountEquals(0)
    }

    @Test
    fun normalizationHistoryDialogUsesFieldCleanupAndUndoLogLabel() {
        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                NormalizationHistoryDialog(
                    history = emptyList(),
                    onRevertItem = {},
                    onRevertAll = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithText("Field Cleanup & Undo Log").assertIsDisplayed()
        composeRule.onAllNodesWithText("Extraction History & Undo").assertCountEquals(0)
    }

    // =========================================================================
    // 4. HANDWRITING SCAN VERIFICATION AGAINST ACTIVE LABEL EXTRACTION RULES
    // =========================================================================

    @Test
    fun handwrittenLabelOcrIsVerifiedAgainstActiveExtractionRulesAndScoredForRotation() {
        val handwrittenSample = "18,2 / 6,5 / 3O / 4O\n250g · 14s · 20.09.2026"
        val parsed = CoffeeLensParser.parse(handwrittenSample)

        assertEquals("18.2", parsed.dose)
        assertEquals("6.5", parsed.grindSetting)
        assertEquals("30", parsed.time)
        assertEquals("40", parsed.yieldMl)

        val verification = CoffeeLensParser.verifyActiveExtractionRules(handwrittenSample, parsed)
        assertEquals(4, verification.matchedCount)
        assertTrue(verification.items.all { it.status == RuleMatchStatus.MATCHED })
        assertTrue("Expected out-of-range 250g in ignored candidates: ${verification.ignoredCandidates}",
            verification.ignoredCandidates.contains("250g")
        )
        assertTrue("Expected out-of-range 14s in ignored candidates: ${verification.ignoredCandidates}",
            verification.ignoredCandidates.contains("14s")
        )
        assertFalse(verification.ignoredCandidates.any { it.contains("2026") })

        val outOfRangeVerification = CoffeeLensParser.verifyActiveExtractionRules(
            rawText = "12g / 40ml",
            parsed = parsed.copy(dose = "12")
        )
        val doseCheck = outOfRangeVerification.items.first { it.fieldKey == "dose" }
        assertEquals(RuleMatchStatus.OUT_OF_RANGE, doseCheck.status)

        val handwrittenScore = LabelLanguageDictionary.scoreRecognizedPage(
            OcrScanPage(text = "18.2 / 6.5 / 30 / 40")
        )
        val garbageRotatedScore = LabelLanguageDictionary.scoreRecognizedPage(
            OcrScanPage(text = "||| ...")
        )
        assertTrue("Handwritten numeric tuple ($handwrittenScore) should outscore rotated noise ($garbageRotatedScore)",
            handwrittenScore > garbageRotatedScore
        )
    }

    @Test
    fun handwrittenPresetInLensDialogPopulatesLiveRulesVerificationBadges() {
        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                CoffeeLensDialog(
                    onDismiss = {},
                    onSaveNew = {}
                )
            }
        }

        composeRule.onNodeWithTag("input_lens_text").performScrollTo()
        composeRule.onNodeWithTag("chip_preset_handwritten_rules").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("badge_rules_verification_summary")
            .performScrollTo()
            .assertTextContains("Matched 4/4 rules")
        composeRule.onNodeWithTag("rule_status_dose").performScrollTo().assertTextContains("✓ 18.2g")
        composeRule.onNodeWithTag("rule_status_yield").performScrollTo().assertTextContains("✓ 40ml")
        composeRule.onNodeWithTag("rule_status_time").performScrollTo().assertTextContains("✓ 30s")
        composeRule.onNodeWithTag("rule_status_grind").performScrollTo().assertTextContains("✓ 6.5")
        composeRule.onNodeWithTag("text_rules_ignored_candidates").performScrollTo().assertTextContains("250g")
        composeRule.onNodeWithTag("text_rules_ignored_candidates").assertTextContains("14s")
    }
}
