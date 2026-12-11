package com.example.ui.dialogs

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.data.espresso.LearnedGrinderProfile
import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.UserGrinderEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.scale.ScaleAutomationSettings
import com.example.data.scale.ScaleConnectionState
import com.example.ui.BrewShotRecord
import com.example.ui.BrewStopwatchMode
import com.example.ui.BrewStopwatchState
import com.example.ui.EspressoShotRecord
import com.example.ui.StopwatchBrewType
import com.example.ui.components.CoffeeMultiActionSnackbarHost
import com.example.ui.components.ConfigureEdgeToEdgeDialogWindow
import com.example.ui.components.rememberDialogSafeAreaPadding
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder

@Composable
fun BrewStopwatchDialog(
    state: BrewStopwatchState,
    allCoffees: List<CoffeeWithRecipes>,
    onToggleRunning: () -> Unit,
    onReset: () -> Unit,
    onSelectMode: (BrewStopwatchMode) -> Unit,
    onSelectBrewType: (StopwatchBrewType) -> Unit,
    onSetPourCount: (Int) -> Unit,
    onUpdateStageSnapCount: (stepNumber: Int, snapCount: Int) -> Unit = { _, _ -> },
    onUpdateStageWaitSec: (stepNumber: Int, waitSec: Int) -> Unit = { _, _ -> },
    onUpdateStageWaterMl: (stepNumber: Int, waterMl: String) -> Unit,
    onSelectActiveStage: (index: Int) -> Unit,
    onAdvancePourStage: () -> Unit,
    onRemovePourSplit: (Int) -> Unit,
    onMarkFirstDrip: () -> Unit,
    onRecordEspressoShot: () -> Unit,
    onResetEspressoShots: () -> Unit = {},
    onUpdateDose: (String) -> Unit,
    onUpdateBrewYieldMl: (String) -> Unit = {},
    onUpdateTargetWater: (String) -> Unit = {},
    onUpdateNextPourGrams: (String) -> Unit = {},
    onUpdateYieldGrams: (String) -> Unit,
    onUpdateTargetTimeSec: (String) -> Unit,
    onUpdateGrindSize: (String) -> Unit,
    onUpdateActualYieldGrams: (String) -> Unit,
    onApplyToRecipe: (coffeeId: String, recipeId: String) -> Unit,
    onSaveAsNewRecipe: (coffeeId: String, grinder: String, machine: String, waterTemp: String) -> Unit,
    onSaveAsNewCoffeeWithRecipe: (
        roaster: String,
        coffeeName: String,
        originCountry: String,
        originZone: String,
        process: String,
        variety: String,
        grinder: String,
        machine: String,
        waterTemp: String
    ) -> Unit,
    onDismiss: () -> Unit,
    isSaving: Boolean = false,
    snackbarHostState: SnackbarHostState? = null,
    onDeleteEspressoShot: (shotId: Long, fallbackShotNumber: Int) -> Unit = { _, _ -> },
    onLoadShotFromHistory: (EspressoShotRecord) -> Unit = {},
    onDeleteShotFromHistory: ((shotId: Long, fallbackShotNumber: Int) -> Unit)? = null,
    onClearShotHistory: (() -> Unit)? = null,
    onSaveAsNewRecipeWithMetadata: ((
        coffeeId: String,
        grinder: String,
        machine: String,
        waterTemp: String,
        originCountry: String,
        process: String,
        matchedFromExisting: Boolean
    ) -> Unit)? = null,
    preferredGrinder: String = "",
    preferredMachine: String = "",
    rememberedGrinders: List<String> = emptyList(),
    rememberedMachines: List<String> = emptyList(),
    onRemoveRememberedGrinder: (String) -> Unit = {},
    onRemoveRememberedMachine: (String) -> Unit = {},
    onUpdateWaterTemp: (String) -> Unit = {},
    onUpdateWaterPpm: (String) -> Unit = {},
    onUpdateEspressoOrigin: (String) -> Unit = {},
    onUpdateEspressoVariety: (String) -> Unit = {},
    onUpdateEspressoProcess: (String) -> Unit = {},
    onUpdateEspressoCoffeeName: (String) -> Unit = {},
    onPickCoffeeForShot: (CoffeeEntity?) -> Unit = {},
    learnedProfile: LearnedGrinderProfile? = null,
    onApplySuggestedGrind: (Double) -> Unit = {},
    onUpdateShotContext: (grinder: String, coffeeKey: String, coffeeName: String) -> Unit = { _, _, _ -> },
    onToggleDoseLocked: () -> Unit = {},
    onEditEspressoShot: (EspressoShotRecord) -> Unit = {},
    onApplyToRecipeWithDetails: ((coffeeId: String, recipeId: String, grinder: String, machine: String, waterTemp: String, waterPpm: String) -> Unit)? = null,
    activeGrinderSpec: UserGrinderEntity? = null,
    onRecordBrewShot: () -> Unit = {},
    onResetBrewShots: () -> Unit = {},
    onDeleteBrewShot: (brewId: Long, fallbackBrewNumber: Int) -> Unit = { _, _ -> },
    onLoadBrewFromHistory: (BrewShotRecord) -> Unit = {},
    onDeleteBrewFromHistory: ((brewId: Long, fallbackBrewNumber: Int) -> Unit)? = null,
    onClearBrewHistory: (() -> Unit)? = null,
    scaleState: ScaleConnectionState = ScaleConnectionState.Disconnected(),
    scaleAutomationState: ScaleAutomationSettings = ScaleAutomationSettings(),
    isScaleBluetoothEnabled: () -> Boolean = { true },
    onStartScaleScan: () -> Unit = {},
    onStopScaleScan: () -> Unit = {},
    onConnectScale: (address: String, name: String) -> Unit = { _, _ -> },
    onReconnectRememberedScale: () -> Unit = {},
    onTareScale: () -> Unit = {},
    onToggleScaleAutoStart: () -> Unit = {},
    onToggleScaleAutoStop: () -> Unit = {},
    onDisconnectScale: () -> Unit = {}
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    var shotSessionExportPreview by remember { mutableStateOf<String?>(null) }
    var showShotHistoryPicker by remember { mutableStateOf(false) }
    var showScalePicker by remember { mutableStateOf(false) }
    var pendingSyncCoffeeKey by remember { mutableStateOf<String?>(null) }
    var customWaitTarget by remember { mutableStateOf<Triple<Int, String, Int>?>(null) }
    var editingShot by remember { mutableStateOf<EspressoShotRecord?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        DisposableEffect(snackbarHostState) {
            onDispose {
                snackbarHostState?.currentSnackbarData?.dismiss()
            }
        }
        val dialogView = LocalView.current
        val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window
        val activityWindow = (context as? Activity)?.window
        ConfigureEdgeToEdgeDialogWindow(dialogWindow)
        DisposableEffect(state.isRunning, dialogView, dialogWindow, activityWindow) {
            dialogView.keepScreenOn = state.isRunning
            if (state.isRunning) {
                dialogWindow?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                activityWindow?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                dialogWindow?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                activityWindow?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            onDispose {
                dialogView.keepScreenOn = false
                dialogWindow?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                activityWindow?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        val safeAreaPadding = rememberDialogSafeAreaPadding(
            dialogView = dialogView,
            activityWindow = activityWindow
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(safeAreaPadding)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .heightIn(max = 860.dp)
                    .fillMaxWidth()
                    .fillMaxHeight()
            ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .testTag("dialog_brew_stopwatch"),
                shape = RoundedCornerShape(16.dp),
                color = CoffeeBackground,
                border = BorderStroke(1.dp, CoffeeBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {
                    StopwatchDialogHeader(state = state, onDismiss = onDismiss)

                    Spacer(modifier = Modifier.height(10.dp))

                    StopwatchModeAndTypeBar(
                        state = state,
                        onSelectMode = onSelectMode,
                        onSelectBrewType = onSelectBrewType
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(scrollState)
                    ) {
                        StopwatchDigitalReadoutCard(
                            state = state,
                            scaleState = scaleState,
                            onOpenScalePicker = { showScalePicker = true },
                            onToggleRunning = onToggleRunning,
                            onAdvancePourStage = onAdvancePourStage,
                            onMarkFirstDrip = onMarkFirstDrip,
                            onReset = onReset
                        )

                        StopwatchScaleSection(
                            scaleState = scaleState,
                            stopwatchState = state,
                            automationSettings = scaleAutomationState,
                            onOpenScalePicker = { showScalePicker = true },
                            onTareScale = onTareScale,
                            onToggleAutoStart = onToggleScaleAutoStart,
                            onToggleAutoStop = onToggleScaleAutoStop,
                            onDisconnectScale = onDisconnectScale
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        if (!state.brewType.isEspresso) {
                            StopwatchPourOverSection(
                                state = state,
                                allCoffees = allCoffees,
                                onSetPourCount = onSetPourCount,
                                onUpdateStageSnapCount = onUpdateStageSnapCount,
                                onUpdateStageWaitSec = onUpdateStageWaitSec,
                                onOpenCustomWait = { step, nextLabel, sec ->
                                    customWaitTarget = Triple(step, nextLabel, sec)
                                },
                                onUpdateDose = onUpdateDose,
                                onUpdateBrewYieldMl = onUpdateBrewYieldMl,
                                onUpdateStageWaterMl = onUpdateStageWaterMl,
                                onSelectActiveStage = onSelectActiveStage,
                                onRemovePourSplit = onRemovePourSplit,
                                onUpdateEspressoOrigin = onUpdateEspressoOrigin,
                                onUpdateEspressoVariety = onUpdateEspressoVariety,
                                onUpdateEspressoProcess = onUpdateEspressoProcess,
                                onUpdateEspressoCoffeeName = onUpdateEspressoCoffeeName,
                                onPickCoffeeForShot = onPickCoffeeForShot,
                                onRecordBrewShot = onRecordBrewShot,
                                onResetBrewShots = onResetBrewShots,
                                onDeleteBrewShot = onDeleteBrewShot,
                                onLoadBrewFromHistory = onLoadBrewFromHistory
                            )
                        } else {
                            StopwatchEspressoSection(
                                state = state,
                                allCoffees = allCoffees,
                                learnedProfile = learnedProfile,
                                activeGrinderSpec = activeGrinderSpec,
                                onUpdateEspressoOrigin = onUpdateEspressoOrigin,
                                onUpdateEspressoVariety = onUpdateEspressoVariety,
                                onUpdateEspressoProcess = onUpdateEspressoProcess,
                                onUpdateEspressoCoffeeName = onUpdateEspressoCoffeeName,
                                onPickCoffeeForShot = onPickCoffeeForShot,
                                onUpdateDose = onUpdateDose,
                                onToggleDoseLocked = onToggleDoseLocked,
                                onUpdateYieldGrams = onUpdateYieldGrams,
                                onUpdateTargetTimeSec = onUpdateTargetTimeSec,
                                onUpdateGrindSize = onUpdateGrindSize,
                                onUpdateActualYieldGrams = onUpdateActualYieldGrams,
                                onUpdateWaterTemp = onUpdateWaterTemp,
                                onRecordEspressoShot = onRecordEspressoShot,
                                onResetEspressoShots = onResetEspressoShots,
                                onDeleteEspressoShot = onDeleteEspressoShot,
                                onEditEspressoShot = { shot -> editingShot = shot },
                                onApplySuggestedGrind = onApplySuggestedGrind,
                                onExportShotSession = {
                                    shotSessionExportPreview = buildEspressoShotSessionExportText(
                                        state = state,
                                        preferredGrinder = preferredGrinder,
                                        preferredMachine = preferredMachine,
                                        learnedProfile = learnedProfile
                                    )
                                },
                                onShareShotSession = {
                                    val text = buildEspressoShotSessionExportText(
                                        state = state,
                                        preferredGrinder = preferredGrinder,
                                        preferredMachine = preferredMachine,
                                        learnedProfile = learnedProfile
                                    )
                                    sharePlainTextWithChooser(
                                        context = context,
                                        subject = "Espresso Shot Session Log",
                                        text = text
                                    )
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        StopwatchSaveSection(
                            state = state,
                            allCoffees = allCoffees,
                            isSaving = isSaving,
                            onCopyLog = {
                                val summary = buildStopwatchSummaryText(state, learnedProfile)
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(ClipData.newPlainText("Brew Stopwatch", summary))
                                Toast.makeText(context, "Brew timing copied", Toast.LENGTH_SHORT).show()
                            },
                            onApplyToRecipe = { cId, rId, grinder, machine, temp, ppm, sec ->
                                if (onApplyToRecipeWithDetails != null) {
                                    onApplyToRecipeWithDetails(cId, rId, grinder, machine, temp, ppm)
                                } else {
                                    onApplyToRecipe(cId, rId)
                                }
                                if (snackbarHostState == null) {
                                    Toast.makeText(context, "Recipe updated (${sec}s)", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onSaveAsNewRecipe = { cId, grinder, machine, temp, originCountry, process, matchedFromExisting, sec ->
                                if (onSaveAsNewRecipeWithMetadata != null) {
                                    onSaveAsNewRecipeWithMetadata(
                                        cId,
                                        grinder,
                                        machine,
                                        temp,
                                        originCountry,
                                        process,
                                        matchedFromExisting
                                    )
                                } else {
                                    onSaveAsNewRecipe(cId, grinder, machine, temp)
                                }
                                if (snackbarHostState == null) {
                                    Toast.makeText(context, "Added new ${sec}s recipe to coffee", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onSaveAsNewCoffeeWithRecipe = { roaster, name, country, zone, process, variety, grinder, machine, temp, sec ->
                                onSaveAsNewCoffeeWithRecipe(roaster, name, country, zone, process, variety, grinder, machine, temp)
                                if (snackbarHostState == null) {
                                    Toast.makeText(context, "Created $name with ${sec}s recipe", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onOpenShotHistoryPicker = { showShotHistoryPicker = true },
                            pendingSyncCoffeeKey = pendingSyncCoffeeKey,
                            onPendingSyncHandled = { pendingSyncCoffeeKey = null },
                            preferredGrinder = preferredGrinder,
                            preferredMachine = preferredMachine,
                            rememberedGrinders = rememberedGrinders,
                            rememberedMachines = rememberedMachines,
                            onRemoveRememberedGrinder = onRemoveRememberedGrinder,
                            onRemoveRememberedMachine = onRemoveRememberedMachine,
                            onUpdateWaterTemp = onUpdateWaterTemp,
                            onUpdateWaterPpm = onUpdateWaterPpm,
                            onUpdateShotContext = onUpdateShotContext
                        )
                    }

                    if (snackbarHostState != null) {
                        CoffeeMultiActionSnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            shotSessionExportPreview?.let { previewText ->
                ShotSessionExportDialog(
                    exportText = previewText,
                    onCopyText = {
                        copyTextToClipboardWithToast(
                            context = context,
                            label = "Espresso Shot Session",
                            text = previewText,
                            toastMessage = "Shot session text copied"
                        )
                    },
                    onShareText = {
                        sharePlainTextWithChooser(
                            context = context,
                            subject = "Espresso Shot Session Log",
                            text = previewText
                        )
                    },
                    onDismiss = { shotSessionExportPreview = null }
                )
            }

            if (showShotHistoryPicker) {
                if (state.brewType.isEspresso) {
                    ShotHistoryPickerDialog(
                        shots = state.shotHistory.ifEmpty { state.espressoShots },
                        onSelectShot = { shot ->
                            onLoadShotFromHistory(shot)
                            if (shot.coffeeKey.isNotBlank()) pendingSyncCoffeeKey = shot.coffeeKey
                        },
                        onDeleteShot = { shot ->
                            (onDeleteShotFromHistory ?: onDeleteEspressoShot).invoke(shot.id, shot.shotNumber)
                        },
                        onEditShot = { shot -> editingShot = shot },
                        onClearHistory = onClearShotHistory ?: onResetEspressoShots,
                        onDismiss = { showShotHistoryPicker = false }
                    )
                } else {
                    BrewHistoryPickerDialog(
                        brews = state.brewHistory.ifEmpty { state.brewShots },
                        onSelectBrew = { brew ->
                            onLoadBrewFromHistory(brew)
                            if (brew.coffeeKey.isNotBlank()) pendingSyncCoffeeKey = brew.coffeeKey
                        },
                        onDeleteBrew = { brew ->
                            (onDeleteBrewFromHistory ?: onDeleteBrewShot).invoke(brew.id, brew.brewNumber)
                        },
                        onClearHistory = onClearBrewHistory ?: onResetBrewShots,
                        onDismiss = { showShotHistoryPicker = false }
                    )
                }
            }

            editingShot?.let { shot ->
                EditEspressoShotDialog(
                    shot = shot,
                    allCoffees = allCoffees,
                    onSave = { updatedShot ->
                        onEditEspressoShot(updatedShot)
                        editingShot = null
                    },
                    onDismiss = { editingShot = null }
                )
            }

            customWaitTarget?.let { (stepNumber, nextStageLabel, initialWaitSec) ->
                CustomWaitSecondsOverlay(
                    stepNumber = stepNumber,
                    nextStageLabel = nextStageLabel,
                    initialWaitSec = initialWaitSec,
                    onConfirm = { newSec ->
                        onUpdateStageWaitSec(stepNumber, newSec)
                        customWaitTarget = null
                    },
                    onDismiss = { customWaitTarget = null }
                )
            }

            if (showScalePicker) {
                ScalePickerDialog(
                    scaleState = scaleState,
                    isBluetoothEnabled = isScaleBluetoothEnabled(),
                    onStartScan = onStartScaleScan,
                    onStopScan = onStopScaleScan,
                    onConnectScale = onConnectScale,
                    onReconnectRemembered = onReconnectRememberedScale,
                    onDisconnectScale = onDisconnectScale,
                    onDismiss = { showScalePicker = false }
                )
            }
        }
        }
    }
}
