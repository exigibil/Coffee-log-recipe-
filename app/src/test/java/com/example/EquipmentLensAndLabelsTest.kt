package com.example

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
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
import com.example.data.variety.CoffeeVarietyManager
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
import com.example.ui.dialogs.VarietySelectorDialog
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
@Config(sdk = [34])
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

        // Removing a wrong grinder or machine — even one present on an older DB recipe — hides it from suggestions
        EquipmentPrefs.removeGrinder(prefs, "Lagom P64")
        EquipmentPrefs.removeGrinder(prefs, "Comandante C40")
        EquipmentPrefs.removeMachine(prefs, "Decent DE1")
        EquipmentPrefs.removeMachine(prefs, "Linea Micra")

        val afterRemove = EquipmentPrefs.loadState(prefs, dbCoffees)
        assertFalse(afterRemove.rememberedGrinders.any { it.equals("Lagom P64", ignoreCase = true) })
        assertFalse(afterRemove.rememberedGrinders.any { it.equals("Comandante C40", ignoreCase = true) })
        assertFalse(afterRemove.rememberedMachines.any { it.equals("Decent DE1", ignoreCase = true) })
        assertFalse(afterRemove.rememberedMachines.any { it.equals("Linea Micra", ignoreCase = true) })
        assertEquals("df64 gen 2", afterRemove.preferredGrinder)
        assertEquals("Bianca V3", afterRemove.preferredMachine)

        // Explicitly re-remembering a previously removed item restores it cleanly
        EquipmentPrefs.rememberGrinder(prefs, "Lagom P64")
        val restored = EquipmentPrefs.loadState(prefs, dbCoffees)
        assertEquals("Lagom P64", restored.preferredGrinder)
        assertTrue(restored.rememberedGrinders.contains("Lagom P64"))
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
                    onOpenExportImport = {},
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

        composeRule.onNodeWithTag("btn_settings_equipment")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_settings_equipment").assertIsDisplayed()

        composeRule.onNodeWithTag("input_settings_preferred_grinder")
            .performScrollTo()
            .performTextReplacement("Mazzer Philos")
        composeRule.onNodeWithTag("input_settings_preferred_machine")
            .performScrollTo()
            .performTextReplacement("Lelit Mara X")
        composeRule.onNodeWithTag("btn_save_settings_equipment")
            .performClick()
        composeRule.waitForIdle()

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

        // Saved picker buttons live inside Edit Grinder / Edit Machine modals, not cluttering the card
        composeRule.onAllNodesWithTag("btn_pick_recipe_grinder_r-eq").assertCountEquals(0)
        composeRule.onAllNodesWithTag("btn_pick_recipe_machine_r-eq").assertCountEquals(0)

        composeRule.onNodeWithTag("recipe_grinder_r-eq").performScrollTo().performClick()
        composeRule.onNodeWithTag("btn_pick_recipe_grinder_r-eq").performClick()
        composeRule.onNodeWithTag("option_recipe_grinder_r-eq_0").performClick()
        composeRule.onNodeWithText("Save").performClick()
        assertEquals("grinder", updatedField)
        assertEquals("Niche Zero", updatedValue)

        composeRule.onNodeWithTag("recipe_machine_r-eq").performScrollTo().performClick()
        composeRule.onNodeWithTag("btn_pick_recipe_machine_r-eq").performClick()
        composeRule.onNodeWithTag("option_recipe_machine_r-eq_0").performClick()
        composeRule.onNodeWithText("Save").performClick()
        assertEquals("machine", updatedField)
        assertEquals("Linea Micra", updatedValue)
    }

    @Test
    fun brewStopwatchPrefillsPreferredEquipmentAndAllowsSavedDropdownWithDefaultAndNone() {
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

        composeRule.onNodeWithTag("btn_toggle_stopwatch_save_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dropdown_save_mode").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_save_mode_new_coffee").performClick()
        composeRule.waitForIdle()

        // Chip row with delete buttons is spared from Timer Save Brew
        composeRule.onAllNodesWithTag("chip_stopwatch_new_coffee_grinder_0").assertCountEquals(0)
        composeRule.onAllNodesWithTag("btn_remove_chip_stopwatch_new_coffee_grinder_0").assertCountEquals(0)
        composeRule.onAllNodesWithTag("chip_stopwatch_new_coffee_machine_0").assertCountEquals(0)

        composeRule.onNodeWithTag("input_stopwatch_new_coffee_grinder")
            .performScrollTo()
            .assertTextContains("Niche Zero")
        composeRule.onNodeWithTag("input_stopwatch_new_coffee_machine")
            .performScrollTo()
            .assertTextContains("Linea Micra")

        // Saved button sits inside the input box row next to the grinder/machine text & placeholder
        val grinderFieldBounds = composeRule.onNodeWithTag("input_stopwatch_new_coffee_grinder").getUnclippedBoundsInRoot()
        val grinderSavedBounds = composeRule.onNodeWithTag("btn_pick_stopwatch_new_coffee_grinder").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(
            "Grinder Saved button (${grinderSavedBounds.top}) must align vertically inside Grinder input row (${grinderFieldBounds.top})",
            abs(grinderSavedBounds.top.value - grinderFieldBounds.top.value) < 12f
        )
        assertTrue(
            "Grinder Saved button (${grinderSavedBounds.left}) must sit to the right of Grinder text (${grinderFieldBounds.right})",
            grinderSavedBounds.left >= grinderFieldBounds.right - 2.dp
        )

        // Open Saved grinder dropdown -> no delete button, can pick other grinder, None, and re-pick default
        composeRule.onNodeWithTag("btn_pick_stopwatch_new_coffee_grinder").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("btn_remove_option_stopwatch_new_coffee_grinder_0").assertCountEquals(0)
        composeRule.onNodeWithTag("option_stopwatch_new_coffee_grinder_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_stopwatch_new_coffee_grinder")
            .performScrollTo()
            .assertTextContains("Comandante C40")

        // Pick None -> clears field without deleting saved defaults
        composeRule.onNodeWithTag("btn_pick_stopwatch_new_coffee_grinder").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("option_stopwatch_new_coffee_grinder_none").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_stopwatch_new_coffee_grinder")
            .performScrollTo()
            .assertTextEquals("")
        composeRule.onNodeWithText("e.g. Comandante").assertIsDisplayed()

        // Re-open Saved -> default grinder is still available to select again
        composeRule.onNodeWithTag("btn_pick_stopwatch_new_coffee_grinder").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("option_stopwatch_new_coffee_grinder_0").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_stopwatch_new_coffee_grinder")
            .performScrollTo()
            .assertTextContains("Niche Zero")

        // Same for Machine: switch -> pick None -> re-select default
        composeRule.onNodeWithTag("btn_pick_stopwatch_new_coffee_machine").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("option_stopwatch_new_coffee_machine_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_stopwatch_new_coffee_machine")
            .performScrollTo()
            .assertTextContains("Flair 58")

        composeRule.onNodeWithTag("btn_pick_stopwatch_new_coffee_machine").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("option_stopwatch_new_coffee_machine_none").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_pick_stopwatch_new_coffee_machine").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("option_stopwatch_new_coffee_machine_0").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_stopwatch_new_coffee_machine")
            .performScrollTo()
            .assertTextContains("Linea Micra")
    }

    @Test
    fun wrongSuggestedGrinderAndMachineCanBeRemovedAcrossStopwatchLensCardAndSettings() {
        var cardRemovedGrinder = ""
        var cardRemovedMachine = ""
        val sampleCoffee = CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c-rem",
                roaster = "Mabo",
                name = "Condor",
                process = "Washed",
                variety = "Caturra",
                notes = ""
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "r-rem",
                    coffeeId = "c-rem",
                    recipeType = RECIPE_TYPE_ESPRESSO,
                    grinder = "Niche Zero",
                    machine = "Linea Micra",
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
                var grinders by remember { mutableStateOf(listOf("Wrong Grinder", "Niche Zero")) }
                var machines by remember { mutableStateOf(listOf("Wrong Machine", "Linea Micra")) }
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    CoffeeCard(
                        coffeeWithRecipes = sampleCoffee,
                        roasterEntity = null,
                        allRoasters = emptyList(),
                        onUpdateCoffeeField = { _, _, _ -> },
                        onUpdateRecipeField = { _, _, _, _ -> },
                        onAddRecipe = {},
                        onDeleteRecipe = { _, _ -> },
                        onDeleteCoffee = {},
                        onCopyCoffee = { _, _ -> },
                        rememberedGrinders = grinders,
                        rememberedMachines = machines,
                        preferredGrinder = grinders.firstOrNull().orEmpty(),
                        preferredMachine = machines.firstOrNull().orEmpty(),
                        onRemoveRememberedGrinder = {
                            cardRemovedGrinder = it
                            grinders = grinders.filterNot { item -> item.equals(it, ignoreCase = true) }
                        },
                        onRemoveRememberedMachine = {
                            cardRemovedMachine = it
                            machines = machines.filterNot { item -> item.equals(it, ignoreCase = true) }
                        }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("recipe_grinder_r-rem").performScrollTo().performClick()
        composeRule.onNodeWithTag("btn_pick_recipe_grinder_r-rem").performClick()
        composeRule.onNodeWithTag("btn_remove_option_recipe_grinder_r-rem_0").performClick()
        composeRule.waitForIdle()
        assertEquals("Wrong Grinder", cardRemovedGrinder)
        composeRule.onAllNodesWithText("Wrong Grinder").assertCountEquals(0)
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("recipe_machine_r-rem").performScrollTo().performClick()
        composeRule.onNodeWithTag("btn_pick_recipe_machine_r-rem").performClick()
        composeRule.onNodeWithTag("btn_remove_option_recipe_machine_r-rem_0").performClick()
        composeRule.waitForIdle()
        assertEquals("Wrong Machine", cardRemovedMachine)
        composeRule.onAllNodesWithText("Wrong Machine").assertCountEquals(0)
        composeRule.onNodeWithText("Cancel").performClick()
    }

    @Test
    fun brewModeAddRecipeToCoffeePreservesDefaultEquipmentAfterDeletingTypedValue() {
        val state = BrewStopwatchState(
            mode = BrewStopwatchMode.POUR_OVER,
            brewType = StopwatchBrewType.V60,
            elapsedMs = 150_000L,
            doseGrams = "15",
            brewActualYieldMl = "250"
        )
        val sampleCoffee = CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c-brew",
                roaster = "Guido",
                name = "Ethiopia",
                process = "Washed",
                variety = "Heirloom",
                notes = ""
            ),
            recipes = emptyList()
        )
        var removedCalled = false

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                BrewStopwatchDialog(
                    state = state,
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
                    onApplyToRecipe = { _, _ -> },
                    onSaveAsNewRecipe = { _, _, _, _ -> },
                    onSaveAsNewCoffeeWithRecipe = { _, _, _, _, _, _, _, _, _ -> },
                    preferredGrinder = "Comandante C40",
                    preferredMachine = "V60 Ceramic",
                    rememberedGrinders = listOf("Comandante C40", "Niche Zero"),
                    rememberedMachines = listOf("V60 Ceramic", "Origami"),
                    onRemoveRememberedGrinder = { removedCalled = true },
                    onRemoveRememberedMachine = { removedCalled = true },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("btn_toggle_stopwatch_save_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dropdown_save_mode").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_save_mode_new_recipe").performClick()
        composeRule.waitForIdle()

        // Delete typed default grinder & machine manually -> Saved button stays visible inside input box
        composeRule.onNodeWithTag("input_stopwatch_recipe_grinder").performScrollTo().performTextReplacement("")
        composeRule.onNodeWithTag("input_stopwatch_recipe_machine").performScrollTo().performTextReplacement("")
        composeRule.waitForIdle()

        // Re-select default grinder & machine via Saved button, then verify None still works
        composeRule.onNodeWithTag("btn_pick_stopwatch_recipe_grinder").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("option_stopwatch_recipe_grinder_0").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_stopwatch_recipe_grinder").assertTextContains("Comandante C40")

        composeRule.onNodeWithTag("btn_pick_stopwatch_recipe_machine").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("option_stopwatch_recipe_machine_0").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_stopwatch_recipe_machine").assertTextContains("V60 Ceramic")

        // Select None on machine -> clears back to empty without removing defaults
        composeRule.onNodeWithTag("btn_pick_stopwatch_recipe_machine").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("option_stopwatch_recipe_machine_none").performClick()
        composeRule.waitForIdle()
        assertFalse(removedCalled)
        composeRule.onAllNodesWithTag("btn_remove_chip_stopwatch_recipe_grinder_0").assertCountEquals(0)
    }

    @Test
    fun lensDialogAddNewUsesInlineSavedPickerWithDefaultListAndNoneAndNoDeleteChips() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = CoffeeViewModel(app)
        vm.setPreferredGrinder("Comandante C40")
        vm.setPreferredGrinder("Niche Zero")
        vm.setPreferredMachine("Flair 58")
        vm.setPreferredMachine("Linea Micra")

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                CoffeeLensDialog(
                    viewModel = vm,
                    onDismiss = {},
                    onSaveNew = {}
                )
            }
        }

        // Default Grinder & Machine prefilled in ADD_NEW mode, no quick-delete chip rows
        composeRule.onNodeWithTag("input_lens_grinder").performScrollTo().assertTextContains("Niche Zero")
        composeRule.onNodeWithTag("input_lens_machine").performScrollTo().assertTextContains("Linea Micra")
        composeRule.onAllNodesWithTag("btn_remove_chip_lens_grinder_0").assertCountEquals(0)
        composeRule.onAllNodesWithTag("btn_remove_chip_lens_machine_0").assertCountEquals(0)

        // Saved badge sits inside the Grinder input box row
        val grinderBounds = composeRule.onNodeWithTag("input_lens_grinder").getUnclippedBoundsInRoot()
        val grinderSavedBounds = composeRule.onNodeWithTag("btn_pick_lens_grinder").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(
            "Lens Grinder Saved button (${grinderSavedBounds.top}) must align inside input row (${grinderBounds.top})",
            abs(grinderSavedBounds.top.value - grinderBounds.top.value) < 12f
        )

        // Open Grinder Saved -> pick secondary grinder -> pick None -> re-pick default
        composeRule.onNodeWithTag("btn_pick_lens_grinder").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("btn_remove_option_lens_grinder_0").assertCountEquals(0)
        composeRule.onNodeWithTag("option_lens_grinder_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_lens_grinder").performScrollTo().assertTextContains("Comandante C40")

        composeRule.onNodeWithTag("btn_pick_lens_grinder").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("option_lens_grinder_none").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_lens_grinder").performScrollTo().assertTextEquals("")
        composeRule.onNodeWithText("e.g. DF64 Gen 2").assertIsDisplayed()

        composeRule.onNodeWithTag("btn_pick_lens_grinder").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("option_lens_grinder_0").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_lens_grinder").performScrollTo().assertTextContains("Niche Zero")

        // Machine: pick None -> re-pick default
        composeRule.onNodeWithTag("btn_pick_lens_machine").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("option_lens_machine_none").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_lens_machine").performScrollTo().assertTextEquals("")

        composeRule.onNodeWithTag("btn_pick_lens_machine").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("option_lens_machine_0").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_lens_machine").performScrollTo().assertTextContains("Linea Micra")
    }

    @Test
    fun brewModeUsesBrewerLabelAutofillsActiveTabMethodAndKeepsSavedPicker() {
        val sampleCoffee = CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c-tab-brewer",
                roaster = "Mabo",
                name = "Kenya AA",
                process = "Washed",
                variety = "SL28",
                notes = ""
            ),
            recipes = emptyList()
        )

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                var state by remember {
                    mutableStateOf(
                        BrewStopwatchState(
                            mode = BrewStopwatchMode.POUR_OVER,
                            brewType = StopwatchBrewType.V60,
                            elapsedMs = 150_000L,
                            doseGrams = "15",
                            brewActualYieldMl = "250"
                        )
                    )
                }
                BrewStopwatchDialog(
                    state = state,
                    allCoffees = listOf(sampleCoffee),
                    onToggleRunning = {},
                    onReset = {},
                    onSelectMode = { nextMode ->
                        state = state.copy(
                            mode = nextMode,
                            brewType = if (nextMode == BrewStopwatchMode.ESPRESSO) StopwatchBrewType.ESPRESSO else StopwatchBrewType.V60
                        )
                    },
                    onSelectBrewType = { nextType -> state = state.copy(brewType = nextType) },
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
                    preferredGrinder = "Comandante C40",
                    preferredMachine = "Linea Micra",
                    rememberedGrinders = listOf("Comandante C40"),
                    rememberedMachines = listOf("Linea Micra", "Fellow Aiden"),
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("btn_toggle_stopwatch_save_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dropdown_save_mode").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_save_mode_new_recipe").performClick()
        composeRule.waitForIdle()

        // Label must be "Dripper" (not "Brewer" or "Brewer / Water") and prefilled with active V60 tab name
        composeRule.onNodeWithText("Dripper").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("Brewer").assertCountEquals(0)
        composeRule.onAllNodesWithText("Brewer / Water").assertCountEquals(0)
        composeRule.onNodeWithTag("input_stopwatch_recipe_machine").assertTextContains("V60")

        // Switch Brew tab to Snap -> Dripper field updates to "Snap"
        composeRule.onNodeWithTag("chip_brew_type_snap").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_stopwatch_recipe_machine").performScrollTo().assertTextContains("Snap")

        // Saved button on Dripper remains available for automated brewers (e.g. Fellow Aiden)
        composeRule.onNodeWithTag("btn_pick_stopwatch_recipe_machine").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("option_stopwatch_recipe_machine_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_stopwatch_recipe_machine").performScrollTo().assertTextContains("Fellow Aiden")

        // Switch to Espresso tab -> label becomes Machine and uses preferredMachine ("Linea Micra")
        composeRule.onNodeWithTag("tab_stopwatch_espresso").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_toggle_stopwatch_save_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Machine").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("input_stopwatch_recipe_machine").assertTextContains("Linea Micra")
    }

    @Test
    fun extractionScienceOverviewCardExplainsPercentagesFixesAndWaterGuideInPlainTerms() {
        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                com.example.ui.dialogs.BrewScienceGuidesContent(onUsePreset = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("knowledge_brew_guides_list")
            .performScrollToIndex(2)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("🔬 The Science of Coffee Extraction").assertIsDisplayed()
        composeRule.onNodeWithText("Extraction % is how much of the grounds dissolved", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("<18% Under-extracted").assertIsDisplayed()
        composeRule.onNodeWithText("Fix: Grind finer or brew longer.", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("18%–22% Sweet Spot").assertIsDisplayed()
        composeRule.onNodeWithText(">22% Over-extracted").assertIsDisplayed()
        composeRule.onNodeWithText("Fix: Grind coarser or brew shorter.", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Water Guide:", substring = true).assertIsDisplayed()
    }

    @Test
    fun settingsDialogRemovesWrongSuggestedEquipmentChips() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = CoffeeViewModel(app)
        vm.setPreferredGrinder("Niche Zero")
        vm.setPreferredGrinder("Typo Grinder")
        vm.setPreferredMachine("Linea Micra")
        vm.setPreferredMachine("Typo Machine")

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                var grinders by remember { mutableStateOf(vm.equipmentState.value.rememberedGrinders) }
                var machines by remember { mutableStateOf(vm.equipmentState.value.rememberedMachines) }
                var prefGrinder by remember { mutableStateOf(vm.equipmentState.value.preferredGrinder) }
                var prefMachine by remember { mutableStateOf(vm.equipmentState.value.preferredMachine) }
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
                    onOpenExportImport = {},
                    onResetDatabase = {},
                    preferredGrinder = prefGrinder,
                    preferredMachine = prefMachine,
                    rememberedGrinders = grinders,
                    rememberedMachines = machines,
                    onSavePreferredGrinder = {
                        vm.setPreferredGrinder(it)
                        grinders = vm.equipmentState.value.rememberedGrinders
                        prefGrinder = vm.equipmentState.value.preferredGrinder
                    },
                    onSavePreferredMachine = {
                        vm.setPreferredMachine(it)
                        machines = vm.equipmentState.value.rememberedMachines
                        prefMachine = vm.equipmentState.value.preferredMachine
                    },
                    onRemoveRememberedGrinder = {
                        vm.removeRememberedGrinder(it)
                        grinders = vm.equipmentState.value.rememberedGrinders
                        prefGrinder = vm.equipmentState.value.preferredGrinder
                    },
                    onRemoveRememberedMachine = {
                        vm.removeRememberedMachine(it)
                        machines = vm.equipmentState.value.rememberedMachines
                        prefMachine = vm.equipmentState.value.preferredMachine
                    },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("btn_settings_equipment")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_settings_equipment").assertIsDisplayed()

        composeRule.onNodeWithTag("input_settings_preferred_grinder").performScrollTo()
        composeRule.onNodeWithTag("btn_remove_chip_settings_grinder_0").performClick()
        composeRule.waitForIdle()
        assertFalse(vm.equipmentState.value.rememberedGrinders.contains("Typo Grinder"))
        assertEquals("Niche Zero", vm.equipmentState.value.preferredGrinder)

        composeRule.onNodeWithTag("text_grinder_learned_slope").performScrollTo()
        composeRule.onNodeWithTag("btn_remove_chip_settings_machine_0").performClick()
        composeRule.waitForIdle()
        assertFalse(vm.equipmentState.value.rememberedMachines.contains("Typo Machine"))
        assertEquals("Linea Micra", vm.equipmentState.value.preferredMachine)
    }

    // =========================================================================
    // 2. SCAN °C | K TOGGLE MATCHES RECIPE CARDS STYLE & POSITION
    // =========================================================================

    @Test
    fun coffeeLensTempToggleMatchesRecipeCardGeometryPositionAndKelvinConversion() {
        val sampleCoffee = com.example.data.local.relation.CoffeeWithRecipes(
            coffee = com.example.data.local.entity.CoffeeEntity(
                id = "c-lens-1",
                roaster = "Guido",
                name = "Acalem",
                origin = "Ethiopia",
                process = "Washed",
                variety = "Heirloom",
                notes = ""
            ),
            recipes = emptyList()
        )
        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                CoffeeLensDialog(
                    allCoffees = listOf(sampleCoffee),
                    onDismiss = {},
                    onSaveNew = {}
                )
            }
        }

        fun assertCompactMetricsAndGrinderUpgradeRoastRows() {
            composeRule.onNodeWithTag("input_lens_water_temp").performScrollTo()
            composeRule.onAllNodesWithText("WATER TEMP").assertCountEquals(0)
            composeRule.onAllNodesWithText("GRINDER TYPE").assertCountEquals(0)
            composeRule.onNodeWithText("93°C").assertIsDisplayed()
            composeRule.onNodeWithTag("select_lens_grinder_upgrade").performScrollTo()
            composeRule.onNodeWithText("GRINDER UPGRADE").assertIsDisplayed()

            val doseBounds = composeRule.onNodeWithTag("input_lens_dose").getUnclippedBoundsInRoot()
            val yieldBounds = composeRule.onNodeWithTag("input_lens_yield").getUnclippedBoundsInRoot()
            val timeBounds = composeRule.onNodeWithTag("input_lens_time").getUnclippedBoundsInRoot()
            val grindBounds = composeRule.onNodeWithTag("input_lens_grind").getUnclippedBoundsInRoot()
            val toggleBounds = composeRule.onNodeWithTag("lens_toggle_temp_unit").getUnclippedBoundsInRoot()
            val fieldBounds = composeRule.onNodeWithTag("input_lens_water_temp").getUnclippedBoundsInRoot()
            val grinderUpgradeBounds = composeRule.onNodeWithTag("select_lens_grinder_upgrade").getUnclippedBoundsInRoot()
            val roastRowBounds = composeRule.onNodeWithTag("lens_roast_profile_row").getUnclippedBoundsInRoot()
            val cBounds = composeRule.onNodeWithTag("lens_temp_unit_celsius").getUnclippedBoundsInRoot()
            val kBounds = composeRule.onNodeWithTag("lens_temp_unit_kelvin").getUnclippedBoundsInRoot()

            assertTrue(
                "Lens °C|K toggle (${toggleBounds.right}) must sit directly left of temp field (${fieldBounds.left})",
                toggleBounds.right <= fieldBounds.left + 1.dp
            )
            val fieldWidth = (fieldBounds.right - fieldBounds.left).value
            assertTrue("Water temp field must stay compact like cards (<= 56dp), was ${fieldWidth}dp", fieldWidth <= 56f)

            // Dose, Yield, Time, Grind, and Temp must all stay on the same row
            val doseY = ((doseBounds.top + doseBounds.bottom) / 2).value
            val yieldY = ((yieldBounds.top + yieldBounds.bottom) / 2).value
            val timeY = ((timeBounds.top + timeBounds.bottom) / 2).value
            val grindY = ((grindBounds.top + grindBounds.bottom) / 2).value
            val tempY = ((fieldBounds.top + fieldBounds.bottom) / 2).value
            assertTrue("Dose ($doseY) and Yield ($yieldY) must share row", abs(doseY - yieldY) <= 10f)
            assertTrue("Yield ($yieldY) and Time ($timeY) must share row", abs(yieldY - timeY) <= 10f)
            assertTrue("Time ($timeY) and Grind ($grindY) must share row", abs(timeY - grindY) <= 10f)
            assertTrue("Grind ($grindY) and Temp ($tempY) must share row", abs(grindY - tempY) <= 10f)
            assertTrue(
                "Fields must order Dose -> Yield -> Time -> Grind -> Temp",
                doseBounds.right <= yieldBounds.left + 1.dp &&
                    yieldBounds.right <= timeBounds.left + 1.dp &&
                    timeBounds.right <= grindBounds.left + 1.dp &&
                    grindBounds.right <= toggleBounds.left + 1.dp
            )

            // Grinder Upgrade select list and Roast Profile carousel must share the same row
            assertTrue(
                "Grinder Upgrade (${grinderUpgradeBounds.right}) must sit left of Roast Profile (${roastRowBounds.left})",
                grinderUpgradeBounds.right <= roastRowBounds.left + 1.dp
            )
            val upgradeCenterY = ((grinderUpgradeBounds.top + grinderUpgradeBounds.bottom) / 2).value
            val roastCenterY = ((roastRowBounds.top + roastRowBounds.bottom) / 2).value
            assertTrue(
                "Grinder Upgrade ($upgradeCenterY) and Roast Profile ($roastCenterY) must share the same row",
                abs(upgradeCenterY - roastCenterY) <= 12f
            )

            val cW = (cBounds.right - cBounds.left).value
            val cH = (cBounds.bottom - cBounds.top).value
            val kW = (kBounds.right - kBounds.left).value
            val kH = (kBounds.bottom - kBounds.top).value
            assertTrue("°C ($cW) and K ($kW) widths must match", abs(cW - kW) <= 0.5f)
            assertTrue("°C ($cH) and K ($kH) heights must match", abs(cH - kH) <= 0.5f)
            assertTrue("°C/K buttons must be squarish ($cW x $cH)", abs(cW - cH) <= 4f)
        }

        // Verify Add Coffee mode
        assertCompactMetricsAndGrinderUpgradeRoastRows()

        // Verify Update Coffee mode also uses the same compact metrics + Grinder Upgrade & Roast row
        composeRule.onNodeWithTag("tab_lens_update_existing").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertCompactMetricsAndGrinderUpgradeRoastRows()

        // Verify Grinder Upgrade dropdown options (Original, Upgrade, Other) and upgrade detail field
        composeRule.onAllNodesWithTag("input_lens_grinder_upgrade_detail").assertCountEquals(0)
        composeRule.onNodeWithTag("select_lens_grinder_upgrade").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("option_lens_grinder_upgrade_original").assertIsDisplayed()
        composeRule.onNodeWithTag("option_lens_grinder_upgrade_upgrade").assertIsDisplayed()
        composeRule.onNodeWithTag("option_lens_grinder_upgrade_other").assertIsDisplayed()

        composeRule.onNodeWithTag("option_lens_grinder_upgrade_upgrade").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_lens_grinder_upgrade_detail").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("select_lens_grinder_upgrade").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("option_lens_grinder_upgrade_other").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_lens_grinder_upgrade_detail").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("select_lens_grinder_upgrade").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("option_lens_grinder_upgrade_original").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("input_lens_grinder_upgrade_detail").assertCountEquals(0)

        // Verify Roast Profile chip on the same row is interactive
        composeRule.onNodeWithTag("chip_roast_espresso").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Verify placeholder switches to 366 K and conversion works
        composeRule.onNodeWithTag("lens_temp_unit_kelvin").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("366 K").assertIsDisplayed()

        composeRule.onNodeWithTag("lens_temp_unit_celsius").performScrollTo().performClick()
        composeRule.waitForIdle()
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
    fun settingsDialogShowsSimplifiedMenuWithoutRemovedTools() {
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
                    onOpenExportImport = {},
                    onClearLocalDatabase = {},
                    onResetDatabase = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("btn_settings_equipment")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onAllNodesWithTag("input_settings_preferred_grinder").assertCountEquals(0)
        composeRule.onNodeWithTag("btn_settings_export_import")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("btn_clear_local_database")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onAllNodesWithText("Share & Sync").assertCountEquals(0)
        composeRule.onAllNodesWithText("Field Cleanup & Undo Log").assertCountEquals(0)
        composeRule.onAllNodesWithText("Merge Duplicate Coffees…").assertCountEquals(0)
        composeRule.onAllNodesWithText("Clean Auto-Generated Shot Notes…").assertCountEquals(0)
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
        composeRule.onNodeWithTag("text_rules_ignored_candidates").performScrollTo()
            .assertTextContains("250g", substring = true)
        composeRule.onNodeWithTag("text_rules_ignored_candidates")
            .assertTextContains("14s", substring = true)
    }

    @Test
    fun streamlinedCoffeeAndRecipeCardPlacesFieldsAndButtonsAsRequested() {
        val sampleCoffee = CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c-compact",
                roaster = "Mabo",
                name = "Las Flores",
                originCountry = "Colombia",
                originZone = "Huila",
                farm = "Finca Las Flores",
                altitude = "1850m",
                process = "Washed",
                variety = "Pink Bourbon",
                roastLevel = "Light",
                notes = "Jasmine"
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "r-compact",
                    coffeeId = "c-compact",
                    recipeType = RECIPE_TYPE_ESPRESSO,
                    grinder = "Niche Zero",
                    machine = "Linea Micra",
                    dose = "18.5",
                    yieldMl = "40",
                    time = "28",
                    grindSetting = "12",
                    waterTemp = "93",
                    roast = "Espresso"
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
                        onUpdateRecipeField = { _, _, _, _ -> },
                        onAddRecipe = {},
                        onDeleteRecipe = { _, _ -> },
                        onDeleteCoffee = {},
                        onCopyCoffee = { _, _ -> }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // 1 & 2: Process & Variety moved above Farm + Roast Level; Farm on left of Roast Level on the same row
        composeRule.onNodeWithTag("row_farm_roast_c-compact").performScrollTo()
        composeRule.waitForIdle()
        val processBounds = composeRule.onNodeWithText("PROCESS").getUnclippedBoundsInRoot()
        val farmBounds = composeRule.onNodeWithText("FARM / ESTATE").getUnclippedBoundsInRoot()
        val roastLevelBounds = composeRule.onNodeWithText("ROAST LEVEL").getUnclippedBoundsInRoot()
        assertTrue(
            "Process (${processBounds.bottom}) must sit above Farm (${farmBounds.top})",
            processBounds.bottom <= farmBounds.top + 2.dp
        )
        assertTrue(
            "Farm (${farmBounds.left}) must sit on the left of Roast Level (${roastLevelBounds.left})",
            farmBounds.right <= roastLevelBounds.left + 2.dp
        )
        assertTrue(
            "Farm (${farmBounds.top}) and Roast Level (${roastLevelBounds.top}) must be on the same row",
            abs(farmBounds.top.value - roastLevelBounds.top.value) < 6f
        )

        // 4, 6, 7: Grinder label + compact Original button + Grinder field + Private (left of Copy) on header row, Machine below
        composeRule.onNodeWithTag("recipe_machine_r-compact").performScrollTo()
        composeRule.waitForIdle()
        val grinderLabelBounds = composeRule.onNodeWithText("GRINDER").getUnclippedBoundsInRoot()
        val grinderTypeBounds = composeRule.onNodeWithTag("btn_grinder_type_r-compact").getUnclippedBoundsInRoot()
        val grinderFieldBounds = composeRule.onNodeWithTag("recipe_grinder_r-compact").getUnclippedBoundsInRoot()
        val privateBounds = composeRule.onNodeWithTag("toggle_public_r-compact").getUnclippedBoundsInRoot()
        val copyBounds = composeRule.onNodeWithTag("btn_copy_recipe_r-compact").getUnclippedBoundsInRoot()
        val machineBounds = composeRule.onNodeWithTag("recipe_machine_r-compact").getUnclippedBoundsInRoot()

        assertTrue(
            "GRINDER label (${grinderLabelBounds.top}) and Grinder field (${grinderFieldBounds.top}) must share row",
            abs(grinderLabelBounds.top.value - grinderFieldBounds.top.value) < 12f
        )
        assertTrue(
            "Original button (${grinderTypeBounds.top}) must sit on the Grinder header row (${grinderFieldBounds.top})",
            abs(grinderTypeBounds.top.value - grinderFieldBounds.top.value) < 12f
        )
        assertTrue(
            "Private button (${privateBounds.right}) must sit to the left of Copy (${copyBounds.left}) on the same row",
            privateBounds.right <= copyBounds.left + 2.dp && abs(privateBounds.top.value - copyBounds.top.value) < 12f
        )
        assertTrue(
            "Machine (${machineBounds.top}) must sit directly below the header row (${grinderFieldBounds.bottom})",
            machineBounds.top >= grinderFieldBounds.bottom - 2.dp
        )
    }

    @Test
    fun varietySelectorHasSinglePlusAndCompleteTreeIncludingBourbonColors() {
        val requiredTreeVarieties = listOf(
            "Bourbon", "Yellow Bourbon", "Red Bourbon", "Orange Bourbon", "Pink Bourbon",
            "Abyssinia AB1–AB7", "Rambung", "USDA 762", "Rume Sudan", "Pache Colis",
            "Kartika", "Kent", "Onan Ganjang", "Blawan Pasumah", "Djember", "Sidikalang",
            "Bergendal", "Blue Mountain", "Arusha", "Nyasaland", "Villa Sarchi", "Mibirizi", "Jackson",
            "Typica Mejorado", "Hibrido de Timor (Tim Tim)", "Ateng", "Andungsari",
            "Komasti", "P88", "Lempira", "IHCAFE 90", "Anacafe 14", "Rasuna / Lasuna",
            "Sarchimor", "T5296", "Tupi", "IAPAR 59", "Cuscatleco", "Limani", "San Isidro",
            "Borbor", "Gayo Dua", "Gayo Satu", "Kopyol", "Robusta (C. canephora)", "Liberica"
        )
        for (v in requiredTreeVarieties) {
            assertTrue("Expected variety '$v' from coffee variety tree", CoffeeVarietyManager.STANDARD_VARIETIES.contains(v))
        }

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                VarietySelectorDialog(
                    initialVariety = "Bourbon",
                    onDismiss = {},
                    onConfirm = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Add custom variety (saves to app)").assertIsDisplayed()
        composeRule.onAllNodesWithText("+ Add custom variety (saves to app)").assertCountEquals(0)
    }

    @Test
    fun updateExistingDoesNotPrefillSavedRecipeAndPreservesScannedRecipe() {
        val c1 = CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c1",
                roaster = "Guido",
                name = "Ethiopia Guji",
                origin = "Ethiopia · Guji",
                process = "Natural",
                variety = "Heirloom",
                notes = "Jasmine"
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "r1",
                    coffeeId = "c1",
                    grinder = "DF64",
                    machine = "Lelit Bianca",
                    dose = "18.2",
                    yieldMl = "38",
                    time = "28s",
                    grindSetting = "10.5",
                    waterTemp = "93°C"
                )
            )
        )
        val c2 = CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c2",
                roaster = "Dropshot",
                name = "Kenya Nyeri",
                origin = "Kenya · Nyeri",
                process = "Washed",
                variety = "SL28",
                notes = "Blackcurrant"
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "r2",
                    coffeeId = "c2",
                    grinder = "Comandante C40",
                    machine = "V60",
                    dose = "15",
                    yieldMl = "250",
                    time = "175s",
                    grindSetting = "24",
                    waterTemp = "95°C"
                )
            )
        )

        composeRule.setContent {
            CoffeeLogTheme(darkTheme = true) {
                CoffeeLensDialog(
                    allCoffees = listOf(c1, c2),
                    allRoasters = emptyList(),
                    preferredGrinder = "Niche Zero",
                    preferredMachine = "Linea Micra",
                    onDismiss = {},
                    onSaveNew = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Switch to Update Existing without scanning any recipe -> c1 identity fills, recipe fields stay CLEAR
        composeRule.onNodeWithTag("tab_lens_update_existing").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("input_lens_name").performScrollTo().assertTextContains("Ethiopia Guji")
        listOf("input_lens_dose", "input_lens_yield", "input_lens_time", "input_lens_grind").forEach { tag ->
            val editable = composeRule.onNodeWithTag(tag).performScrollTo()
                .fetchSemanticsNode()
                .config[androidx.compose.ui.semantics.SemanticsProperties.EditableText].text
            assertEquals("Expected $tag to stay clear without scanned recipe for c1", "", editable)
        }

        // Select second coffee (c2, which has a stored recipe) -> identity updates to c2, recipe fields STILL stay CLEAR
        composeRule.onNodeWithTag("dropdown_select_coffee_to_update").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("select_coffee_item_c2").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("input_lens_name").performScrollTo().assertTextContains("Kenya Nyeri")
        listOf("input_lens_dose", "input_lens_yield", "input_lens_time", "input_lens_grind").forEach { tag ->
            val editable = composeRule.onNodeWithTag(tag).performScrollTo()
                .fetchSemanticsNode()
                .config[androidx.compose.ui.semantics.SemanticsProperties.EditableText].text
            assertEquals("Expected $tag to stay clear without scanned recipe for c2", "", editable)
        }
        composeRule.onNodeWithTag("input_lens_grinder").performScrollTo().assertTextContains("Niche Zero")
    }

    @Test
    fun mergeCoffeeIntoParsedResultKeepsRecipeClearWhenUnscannedAndPreservesScannedRecipe() {
        val c1 = CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c1",
                roaster = "Guido",
                name = "Ethiopia Guji",
                origin = "Ethiopia",
                process = "Natural",
                variety = "Heirloom",
                notes = "Jasmine"
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "r1", coffeeId = "c1",
                    grinder = "DF64", machine = "Lelit Bianca",
                    dose = "18.2", yieldMl = "38", time = "28s", grindSetting = "10.5"
                )
            )
        )
        val c2 = CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c2",
                roaster = "Dropshot",
                name = "Kenya Nyeri",
                origin = "Kenya",
                process = "Washed",
                variety = "SL28",
                notes = "Blackcurrant"
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "r2", coffeeId = "c2",
                    grinder = "Comandante C40", machine = "V60",
                    dose = "15", yieldMl = "250", time = "175s", grindSetting = "24"
                )
            )
        )

        // Without scanned recipe, selecting c1 or switching to c2 fills coffee identity while keeping recipe fields clear
        val afterC1 = com.example.ui.dialogs.mergeCoffeeIntoParsedResult(
            current = com.example.data.lens.ParsedLensResult(),
            cwr = c1,
            overwriteIdentity = true,
            scannedBaseline = null,
            preferredGrinder = "Niche Zero",
            preferredMachine = "Linea Micra"
        )
        val afterC2 = com.example.ui.dialogs.mergeCoffeeIntoParsedResult(
            current = afterC1,
            cwr = c2,
            overwriteIdentity = true,
            scannedBaseline = null,
            preferredGrinder = "Niche Zero",
            preferredMachine = "Linea Micra"
        )
        assertEquals("Kenya Nyeri", afterC2.name)
        assertEquals("", afterC2.dose)
        assertEquals("", afterC2.yieldMl)
        assertEquals("", afterC2.time)
        assertEquals("", afterC2.grindSetting)
        assertEquals("", afterC2.waterTemp)
        assertEquals("Niche Zero", afterC2.grinder)

        // With scanned recipe (even partial: dose & time only), picking c2 updates identity and keeps ONLY scanned params
        val partialScan = com.example.data.lens.ParsedLensResult(
            dose = "20", yieldMl = "", time = "31s", grindSetting = ""
        )
        val afterPartialScanSelect = com.example.ui.dialogs.mergeCoffeeIntoParsedResult(
            current = afterC1,
            cwr = c2,
            overwriteIdentity = true,
            scannedBaseline = partialScan,
            preferredGrinder = "Niche Zero"
        )
        assertEquals("Kenya Nyeri", afterPartialScanSelect.name)
        assertEquals("20", afterPartialScanSelect.dose)
        assertEquals("", afterPartialScanSelect.yieldMl)
        assertEquals("31s", afterPartialScanSelect.time)
        assertEquals("", afterPartialScanSelect.grindSetting)

        // After scanning a full recipe, merge with overwriteIdentity = false does not overwrite with DB recipe
        val noRecipeScan = com.example.data.lens.ParsedLensResult(
            roaster = "Dropshot", name = "Kenya Nyeri"
        )
        val mergedNoRecipeScan = com.example.ui.dialogs.mergeCoffeeIntoParsedResult(
            current = noRecipeScan,
            cwr = c2,
            overwriteIdentity = false,
            scannedBaseline = noRecipeScan
        )
        assertEquals("", mergedNoRecipeScan.dose)
        assertEquals("", mergedNoRecipeScan.yieldMl)
        assertEquals("", mergedNoRecipeScan.time)
        assertEquals("", mergedNoRecipeScan.grindSetting)
    }

    @Test
    fun applyLiveCameraPageUpdatesRecipeInUpdateExistingMode() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = CoffeeViewModel(app)
        vm.setLensMode(com.example.ui.dialogs.LensMode.UPDATE_EXISTING)

        vm.applyLiveCameraPage(
            OcrScanPage(
                text = "Brew Recipe\nDose: 19.2g\nYield: 39ml\nTime: 29s\nGrind: 6.8"
            )
        )
        val afterScan1 = vm.lensState.value
        assertEquals("19.2", afterScan1.parsedResult.dose)
        assertEquals("39", afterScan1.parsedResult.yieldMl)
        assertEquals("29", afterScan1.parsedResult.time)
        assertEquals("6.8", afterScan1.parsedResult.grindSetting)
        assertEquals("19.2", afterScan1.scannedResult?.dose)

        vm.applyLiveCameraPage(
            OcrScanPage(
                text = "Brew Recipe\nDose: 18g\nYield: 36ml\nTime: 26s\nGrind: 5.5"
            )
        )
        val afterScan2 = vm.lensState.value
        assertEquals("18", afterScan2.parsedResult.dose)
        assertEquals("36", afterScan2.parsedResult.yieldMl)
        assertEquals("26", afterScan2.parsedResult.time)
        assertEquals("5.5", afterScan2.parsedResult.grindSetting)

        // Scanning label without recipe keeps all recipe fields clear instead of leaking old recipe
        vm.applyLiveCameraPage(
            OcrScanPage(
                text = "Guido Roasters\nEthiopia Guji\nNatural Heirloom"
            )
        )
        val afterNoRecipeScan = vm.lensState.value
        assertEquals("", afterNoRecipeScan.parsedResult.dose)
        assertEquals("", afterNoRecipeScan.parsedResult.yieldMl)
        assertEquals("", afterNoRecipeScan.parsedResult.time)
        assertEquals("", afterNoRecipeScan.parsedResult.grindSetting)
    }
}
