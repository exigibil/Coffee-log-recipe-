package com.example.ui.dialogs

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.espresso.GrindTimeLearner
import com.example.data.espresso.LearnedGrinderProfile
import com.example.data.espresso.LearnerShot
import com.example.data.local.entity.isBrewRecipe
import com.example.data.local.entity.originCountry
import com.example.data.local.entity.region
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.repository.CoffeeMatchingUtils
import com.example.ui.BrewStopwatchMode
import com.example.ui.BrewStopwatchState
import com.example.ui.EspressoShotRecord
import com.example.ui.PreparedPourStage
import com.example.ui.StopwatchBrewType
import com.example.ui.components.CoffeeMultiActionSnackbarHost
import com.example.ui.components.WaterPpmInputSection
import com.example.ui.evaluateEspressoDialIn
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeeOnPrimary
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.ui.theme.CoffeeWarning
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    onUpdateWaterPpm: (String) -> Unit = {},
    onUpdateEspressoOrigin: (String) -> Unit = {},
    learnedProfile: LearnedGrinderProfile? = null,
    onApplySuggestedGrind: (Double) -> Unit = {},
    onUpdateShotContext: (grinder: String, coffeeKey: String, coffeeName: String) -> Unit = { _, _, _ -> }
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    var shotSessionExportPreview by remember { mutableStateOf<String?>(null) }
    var showShotHistoryPicker by remember { mutableStateOf(false) }
    var pendingSyncCoffeeKey by remember { mutableStateOf<String?>(null) }
    var customWaitTarget by remember { mutableStateOf<Triple<Int, String, Int>?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f)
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
                            onToggleRunning = onToggleRunning,
                            onAdvancePourStage = onAdvancePourStage,
                            onMarkFirstDrip = onMarkFirstDrip,
                            onReset = onReset
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        if (!state.brewType.isEspresso) {
                            StopwatchPourOverSection(
                                state = state,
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
                                onRemovePourSplit = onRemovePourSplit
                            )
                        } else {
                            StopwatchEspressoSection(
                                state = state,
                                learnedProfile = learnedProfile,
                                onUpdateEspressoOrigin = onUpdateEspressoOrigin,
                                onUpdateDose = onUpdateDose,
                                onUpdateYieldGrams = onUpdateYieldGrams,
                                onUpdateTargetTimeSec = onUpdateTargetTimeSec,
                                onUpdateGrindSize = onUpdateGrindSize,
                                onUpdateActualYieldGrams = onUpdateActualYieldGrams,
                                onRecordEspressoShot = onRecordEspressoShot,
                                onResetEspressoShots = onResetEspressoShots,
                                onDeleteEspressoShot = onDeleteEspressoShot,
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
                            onApplyToRecipe = { cId, rId, sec ->
                                onApplyToRecipe(cId, rId)
                                if (snackbarHostState == null) {
                                    Toast.makeText(context, "Applied ${sec}s to recipe", Toast.LENGTH_SHORT).show()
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
                            onUpdateWaterPpm = onUpdateWaterPpm,
                            onUpdateShotContext = onUpdateShotContext
                        )
                    }

                    if (snackbarHostState != null) {
                        CoffeeMultiActionSnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .imePadding()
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
                ShotHistoryPickerDialog(
                    shots = state.shotHistory,
                    onSelectShot = { shot ->
                        onLoadShotFromHistory(shot)
                        if (shot.coffeeKey.isNotBlank()) {
                            pendingSyncCoffeeKey = shot.coffeeKey
                        }
                    },
                    onDeleteShot = { shot ->
                        (onDeleteShotFromHistory ?: onDeleteEspressoShot).invoke(shot.id, shot.shotNumber)
                    },
                    onClearHistory = onClearShotHistory ?: onResetEspressoShots,
                    onDismiss = { showShotHistoryPicker = false }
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
        }
    }
}

@Composable
private fun StopwatchDialogHeader(
    state: BrewStopwatchState,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CoffeePrimary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "Brew & Extraction Stopwatch",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = CoffeeText
                )
                Text(
                    text = if (!state.brewType.isEspresso)
                        "${state.brewType.displayName} · ${state.pourCount} prepared pour${if (state.pourCount > 1) "s" else ""} · Target ${state.targetWaterSumMl} ml"
                    else
                        "Espresso KPI targets, timer & dial-in guide",
                    fontSize = 11.sp,
                    color = CoffeeTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .size(48.dp)
                .testTag("btn_close_stopwatch")
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Close Stopwatch",
                tint = CoffeeTextSecondary
            )
        }
    }
}

@Composable
private fun StopwatchModeAndTypeBar(
    state: BrewStopwatchState,
    onSelectMode: (BrewStopwatchMode) -> Unit,
    onSelectBrewType: (StopwatchBrewType) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Primary Mode Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CoffeeSurfaceVariant, RoundedCornerShape(10.dp))
                .border(1.dp, CoffeeBorder, RoundedCornerShape(10.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            BrewStopwatchMode.entries.forEach { modeOption ->
                val selected = state.mode == modeOption
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) CoffeePrimary else Color.Transparent)
                        .clickable { onSelectMode(modeOption) }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .testTag(
                            if (modeOption == BrewStopwatchMode.POUR_OVER) "tab_stopwatch_pourover"
                            else "tab_stopwatch_espresso"
                        ),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (modeOption == BrewStopwatchMode.POUR_OVER) Icons.Default.WaterDrop else Icons.Default.LocalCafe,
                        contentDescription = null,
                        tint = if (selected) CoffeeOnPrimary else CoffeeTextSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (modeOption == BrewStopwatchMode.POUR_OVER) "Brew" else "Espresso",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) CoffeeOnPrimary else CoffeeText,
                        maxLines = 1
                    )
                }
            }
        }

        // Specific Brew Type Selector (V60, Snap, Chemex, Kalita Wave, AeroPress, BREW)
        if (state.mode == BrewStopwatchMode.POUR_OVER) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StopwatchBrewType.entries.filter { !it.isEspresso }.forEach { type ->
                    val isSelected = state.brewType == type
                    Box(
                        modifier = Modifier
                            .heightIn(min = 34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) CoffeePrimary.copy(alpha = 0.2f) else CoffeeSurface)
                            .border(
                                1.dp,
                                if (isSelected) CoffeePrimary else CoffeeBorder,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { onSelectBrewType(type) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("chip_brew_type_${type.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = type.displayName,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) CoffeePrimary else CoffeeTextSecondary,
                            softWrap = false,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StopwatchDigitalReadoutCard(
    state: BrewStopwatchState,
    onToggleRunning: () -> Unit,
    onAdvancePourStage: () -> Unit,
    onMarkFirstDrip: () -> Unit,
    onReset: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (state.isRunning) CoffeePrimary else CoffeeBorder)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            IconButton(
                onClick = onReset,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(48.dp)
                    .testTag("btn_stopwatch_reset")
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Reset stopwatch",
                    tint = CoffeeTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!state.brewType.isEspresso) {
                    val activeStage = state.preparedPours.getOrNull(state.activePourIndex)
                    val nextPourStage = state.waitNextPourIndex?.let { state.preparedPours.getOrNull(it) }
                    val completedMl = state.preparedPours.filter { it.isCompleted }.sumOf {
                        it.targetWaterMl.trim().replace(',', '.').toDoubleOrNull()?.toInt() ?: 0
                    }
                    if (state.isWaitingBetweenPours) {
                        val nextLabel = nextPourStage?.label ?: "Next Pour"
                        Text(
                            text = "WAITING BEFORE ${nextLabel.uppercase(Locale.US)}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeWarning,
                            letterSpacing = 0.7.sp,
                            modifier = Modifier.padding(horizontal = 40.dp)
                        )
                        Text(
                            text = formatStopwatchTenths(state.waitRemainingMs),
                            fontSize = 42.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = CoffeeWarning,
                            modifier = Modifier.testTag("text_wait_countdown_readout")
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .background(CoffeeWarning.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                                .border(1.dp, CoffeeWarning.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Total Brew ${formatStopwatchTenths(state.elapsedMs)} · Wait ${formatStopwatchWholeSeconds(state.waitTargetMs)} → $nextLabel",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CoffeeWarning,
                                modifier = Modifier.testTag("text_stopwatch_time")
                            )
                        }
                    } else {
                        Text(
                            text = "TOTAL BREW TIME (SUM OF POURS)",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeTextMuted,
                            letterSpacing = 0.7.sp,
                            modifier = Modifier.padding(horizontal = 40.dp)
                        )
                        Text(
                            text = formatStopwatchTenths(state.elapsedMs),
                            fontSize = 42.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = if (state.isRunning) CoffeePrimary else CoffeeText,
                            modifier = Modifier.testTag("text_stopwatch_time")
                        )
                        if (activeStage != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .background(CoffeePrimary.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                                    .border(1.dp, CoffeePrimary.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "Active ${activeStage.label} (${activeStage.targetWaterMl.ifBlank { "0" }}ml): ${formatStopwatchTenths(activeStage.elapsedMs)} · Target ${state.targetWaterSumMl}ml (Done ${completedMl}ml)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CoffeePrimary,
                                    modifier = Modifier.testTag("text_active_stage_readout")
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = formatStopwatchTenths(state.elapsedMs),
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = if (state.isRunning) CoffeePrimary else CoffeeText,
                        modifier = Modifier
                            .padding(horizontal = 40.dp)
                            .testTag("text_stopwatch_time")
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val totalSec = (state.elapsedMs / 1000L).toInt()
                    val preMs = state.espressoFirstDripMs
                    val sub = if (preMs != null) {
                        val flowMs = (state.elapsedMs - preMs).coerceAtLeast(0L)
                        "Pre-infusion: ${formatStopwatchSecondsDecimal(preMs)} · Flow: ${formatStopwatchSecondsDecimal(flowMs)}"
                    } else {
                        "Total: ${totalSec}s · Target: ${state.espressoTargetTimeSec.ifBlank { "28" }}s · Tap First Drip on drop #1"
                    }
                    Text(
                        text = sub,
                        fontSize = 11.sp,
                        color = CoffeeTextSecondary
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onToggleRunning,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (state.isRunning) CoffeeDanger else CoffeePrimary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_stopwatch_start_pause")
                    ) {
                        Icon(
                            imageVector = if (state.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = if (state.isRunning) Color.White else CoffeeOnPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (state.isRunning) "Pause" else if (state.elapsedMs > 0L) "Resume" else "Start",
                            color = if (state.isRunning) Color.White else CoffeeOnPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    if (!state.brewType.isEspresso) {
                        val isLastStage = !state.isWaitingBetweenPours && state.activePourIndex >= state.preparedPours.lastIndex
                        val currentLabel = state.preparedPours.getOrNull(state.activePourIndex)?.label ?: "Pour"
                        val nextLabel = if (state.isWaitingBetweenPours) {
                            state.waitNextPourIndex?.let { state.preparedPours.getOrNull(it)?.label }
                        } else {
                            state.preparedPours.getOrNull(state.activePourIndex + 1)?.label
                        }
                        val btnLabel = when {
                            state.isWaitingBetweenPours -> "Skip Wait → ${nextLabel ?: "Next"}"
                            isLastStage -> "Finish $currentLabel"
                            else -> "Next: $nextLabel"
                        }
                        Button(
                            onClick = onAdvancePourStage,
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurfaceVariant),
                            border = BorderStroke(1.dp, if (state.isWaitingBetweenPours) CoffeeWarning else CoffeePrimary),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .weight(1.35f)
                                .height(48.dp)
                                .testTag("btn_stopwatch_next_pour")
                        ) {
                            Icon(
                                imageVector = if (isLastStage) Icons.Default.Check else Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = if (state.isWaitingBetweenPours) CoffeeWarning else CoffeePrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = btnLabel,
                                color = CoffeePrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Button(
                            onClick = onMarkFirstDrip,
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurfaceVariant),
                            border = BorderStroke(1.dp, CoffeePrimary),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .weight(1.35f)
                                .height(48.dp)
                                .testTag("btn_stopwatch_first_drip")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Flag,
                                contentDescription = null,
                                tint = CoffeePrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (state.espressoFirstDripMs == null) "First Drip" else "Mark Drip",
                                color = CoffeePrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StopwatchPourOverSection(
    state: BrewStopwatchState,
    onSetPourCount: (Int) -> Unit,
    onUpdateStageSnapCount: (Int, Int) -> Unit,
    onUpdateStageWaitSec: (Int, Int) -> Unit,
    onOpenCustomWait: (stepNumber: Int, nextStageLabel: String, currentWaitSec: Int) -> Unit,
    onUpdateDose: (String) -> Unit,
    onUpdateBrewYieldMl: (String) -> Unit,
    onUpdateStageWaterMl: (Int, String) -> Unit,
    onSelectActiveStage: (Int) -> Unit,
    onRemovePourSplit: (Int) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CoffeeBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            val doseVal = state.doseGrams.trim().replace(',', '.').toDoubleOrNull()
            val targetSumMl = state.targetWaterSumMl
            val brewYieldOrTarget = state.brewActualYieldMl.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
                ?: targetSumMl.toDouble()
            val ratioText = CoffeeMatchingUtils.formatBrewRatio(doseVal, brewYieldOrTarget)
                ?.let { "Ratio $it" }
                ?: "Auto-summed target"

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${state.brewType.displayName.uppercase(Locale.US)} POUR PLAN",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeePrimary,
                    letterSpacing = 0.7.sp
                )
                Text(
                    text = ratioText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CoffeeSuccess,
                    modifier = Modifier.testTag("text_pourover_kpi_ratio")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Number of Pour-Overs Selector (1, 2, 3, 4, 5) — kept identical across V60 and Snap
            Text(
                text = "Number of pour-overs (prepares stages 1..${state.pourCount}):",
                fontSize = 11.sp,
                color = CoffeeTextSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                (1..5).forEach { count ->
                    val chosen = state.pourCount == count
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (chosen) CoffeePrimary else CoffeeSurfaceVariant)
                            .border(
                                1.dp,
                                if (chosen) CoffeePrimary else CoffeeBorder,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { onSetPourCount(count) }
                            .testTag("btn_pour_count_$count"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$count",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (chosen) CoffeeOnPrimary else CoffeeText
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                StopwatchCompactNumberField(
                    value = state.doseGrams,
                    onValueChange = onUpdateDose,
                    label = "Dose (g)",
                    placeholder = "15",
                    modifier = Modifier.weight(0.85f),
                    fieldTestTag = "input_stopwatch_dose"
                )

                StopwatchCompactNumberField(
                    value = state.brewActualYieldMl,
                    onValueChange = onUpdateBrewYieldMl,
                    label = "Yield (ml)",
                    placeholder = targetSumMl.toString(),
                    modifier = Modifier.weight(0.95f),
                    fieldTestTag = "input_stopwatch_brew_yield"
                )

                Column(
                    modifier = Modifier
                        .weight(1.2f)
                        .background(CoffeePrimary.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                        .border(1.dp, CoffeePrimary.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "TARGET WATER",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeTextMuted,
                        maxLines = 1
                    )
                    Text(
                        text = "$targetSumMl ml",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary,
                        modifier = Modifier.testTag("text_target_water_sum")
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = CoffeeBorder.copy(alpha = 0.6f))
            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "PREPARED POUR STAGES (${state.preparedPours.size})",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeTextMuted,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(4.dp))

            state.preparedPours.forEachIndexed { idx, stage ->
                val nextStage = state.preparedPours.getOrNull(idx + 1)
                val isWaitingAfterThis = state.isWaitingBetweenPours && state.waitFromPourIndex == idx
                PreparedPourStageRow(
                    stage = stage,
                    isActive = !state.isWaitingBetweenPours && idx == state.activePourIndex,
                    isWaitingAfter = isWaitingAfterThis,
                    waitRemainingMs = if (isWaitingAfterThis) state.waitRemainingMs else 0L,
                    showSnapSelector = state.brewType == StopwatchBrewType.SNAP,
                    nextStageLabel = nextStage?.label,
                    onSelectStage = { onSelectActiveStage(idx) },
                    onUpdateSnapCount = { snaps -> onUpdateStageSnapCount(stage.stepNumber, snaps) },
                    onUpdateWaitSec = { sec -> onUpdateStageWaitSec(stage.stepNumber, sec) },
                    onOpenCustomWait = {
                        nextStage?.let { next ->
                            onOpenCustomWait(stage.stepNumber, next.label, stage.waitSec)
                        }
                    },
                    onUpdateWaterMl = { ml -> onUpdateStageWaterMl(stage.stepNumber, ml) },
                    onResetStage = { onRemovePourSplit(stage.stepNumber) }
                )
            }
        }
    }
}

@Composable
private fun PourStageSnapDropdown(
    stepNumber: Int,
    snapCount: Int,
    onSelectSnapCount: (Int) -> Unit
) {
    var expanded by remember(stepNumber) { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .heightIn(min = 28.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(CoffeeSurface)
                .border(
                    1.dp,
                    if (snapCount > 0) CoffeePrimary else CoffeeBorder,
                    RoundedCornerShape(6.dp)
                )
                .clickable { expanded = true }
                .padding(horizontal = 7.dp, vertical = 3.dp)
                .testTag("dropdown_pour_snap_$stepNumber"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "Snap",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoffeeTextMuted,
                maxLines = 1
            )
            Text(
                text = "$snapCount",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (snapCount > 0) CoffeePrimary else CoffeeText,
                maxLines = 1
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = "Select Snap count for stage $stepNumber",
                tint = CoffeeTextSecondary,
                modifier = Modifier.size(14.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(CoffeeSurfaceVariant)
        ) {
            (0..6).forEach { count ->
                val isSelected = snapCount == count
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "$count",
                            color = if (isSelected) CoffeePrimary else CoffeeText,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 13.sp
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelectSnapCount(count)
                    },
                    modifier = Modifier.testTag("option_pour_snap_${stepNumber}_$count")
                )
            }
        }
    }
}

private val WAIT_SECOND_PRESETS = listOf(0, 5, 10, 15, 20, 30, 45, 60)

@Composable
private fun PourStageWaitDropdown(
    stepNumber: Int,
    nextStageLabel: String,
    waitSec: Int,
    isWaitingActive: Boolean = false,
    waitRemainingMs: Long = 0L,
    onSelectWaitSec: (Int) -> Unit,
    onOpenCustomWait: () -> Unit
) {
    var expanded by remember(stepNumber) { mutableStateOf(false) }

    Box {
        Row(
            modifier = Modifier
                .heightIn(min = 28.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (isWaitingActive) CoffeeWarning.copy(alpha = 0.16f) else CoffeeSurface)
                .border(
                    1.dp,
                    when {
                        isWaitingActive -> CoffeeWarning
                        waitSec > 0 -> CoffeePrimary
                        else -> CoffeeBorder
                    },
                    RoundedCornerShape(6.dp)
                )
                .clickable { expanded = true }
                .padding(horizontal = 7.dp, vertical = 3.dp)
                .testTag("dropdown_pour_wait_$stepNumber"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Timer,
                contentDescription = null,
                tint = when {
                    isWaitingActive -> CoffeeWarning
                    waitSec > 0 -> CoffeePrimary
                    else -> CoffeeTextMuted
                },
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = "Wait→$nextStageLabel",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isWaitingActive) CoffeeWarning else CoffeeTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isWaitingActive) {
                    val remSec = ((waitRemainingMs + 999L) / 1000L).toInt().coerceAtLeast(0)
                    "${remSec}s/${waitSec}s"
                } else {
                    "${waitSec}s"
                },
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = when {
                    isWaitingActive -> CoffeeWarning
                    waitSec > 0 -> CoffeePrimary
                    else -> CoffeeText
                },
                maxLines = 1,
                softWrap = false
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = "Select wait seconds after pour $stepNumber",
                tint = CoffeeTextSecondary,
                modifier = Modifier.size(14.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(CoffeeSurfaceVariant)
        ) {
            WAIT_SECOND_PRESETS.forEach { sec ->
                val isSelected = waitSec == sec
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (sec == 0) "0s (No wait)" else "${sec}s",
                            color = if (isSelected) CoffeePrimary else CoffeeText,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 13.sp
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelectWaitSec(sec)
                    },
                    modifier = Modifier.testTag("option_pour_wait_${stepNumber}_$sec")
                )
            }
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Custom seconds…",
                        color = CoffeePrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                },
                onClick = {
                    expanded = false
                    onOpenCustomWait()
                },
                modifier = Modifier.testTag("option_pour_wait_${stepNumber}_custom")
            )
        }
    }
}

@Composable
private fun CustomWaitSecondsOverlay(
    stepNumber: Int,
    nextStageLabel: String,
    initialWaitSec: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var customInput by remember(stepNumber, initialWaitSec) {
        mutableStateOf(initialWaitSec.takeIf { it > 0 }?.toString() ?: "")
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .clickable(enabled = false) {},
            shape = RoundedCornerShape(14.dp),
            color = CoffeeSurface,
            border = BorderStroke(1.dp, CoffeeBorder)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Wait before $nextStageLabel",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText
                )
                OutlinedTextField(
                    value = customInput,
                    onValueChange = { raw -> customInput = raw.filter { it.isDigit() }.take(3) },
                    singleLine = true,
                    label = { Text("Seconds (0–600)", fontSize = 12.sp) },
                    suffix = { Text("s", fontSize = 12.sp, color = CoffeeTextMuted) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CoffeePrimary,
                        unfocusedBorderColor = CoffeeBorder,
                        focusedTextColor = CoffeeText,
                        unfocusedTextColor = CoffeeText,
                        cursorColor = CoffeePrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_custom_wait_$stepNumber")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = CoffeeTextSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val parsed = customInput.toIntOrNull()?.coerceIn(0, 600) ?: 0
                            onConfirm(parsed)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                        modifier = Modifier.testTag("btn_confirm_custom_wait_$stepNumber")
                    ) {
                        Text("Set", color = CoffeeOnPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PreparedPourStageRow(
    stage: PreparedPourStage,
    isActive: Boolean,
    isWaitingAfter: Boolean = false,
    waitRemainingMs: Long = 0L,
    showSnapSelector: Boolean,
    nextStageLabel: String? = null,
    onSelectStage: () -> Unit,
    onUpdateSnapCount: (Int) -> Unit,
    onUpdateWaitSec: (Int) -> Unit,
    onOpenCustomWait: () -> Unit,
    onUpdateWaterMl: (String) -> Unit,
    onResetStage: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    isWaitingAfter -> CoffeeWarning.copy(alpha = 0.14f)
                    isActive -> CoffeePrimary.copy(alpha = 0.14f)
                    stage.isCompleted -> CoffeeSuccess.copy(alpha = 0.10f)
                    else -> CoffeeSurfaceVariant
                }
            )
            .border(
                1.dp,
                when {
                    isWaitingAfter -> CoffeeWarning
                    isActive -> CoffeePrimary
                    stage.isCompleted -> CoffeeSuccess.copy(alpha = 0.5f)
                    else -> CoffeeBorder
                },
                RoundedCornerShape(8.dp)
            )
            .clickable { onSelectStage() }
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .testTag("prepared_pour_row_${stage.stepNumber}"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "#${stage.stepNumber} ${stage.label}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    text = formatStopwatchWholeSeconds(stage.elapsedMs),
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isActive) CoffeePrimary else CoffeeTextSecondary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.testTag("text_pour_time_${stage.stepNumber}")
                )
                if (isWaitingAfter) {
                    Text(
                        text = "WAIT",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeWarning,
                        maxLines = 1,
                        softWrap = false
                    )
                } else if (isActive) {
                    Text(
                        text = "ACTIVE",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                } else if (stage.isCompleted) {
                    Text(
                        text = "DONE",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeSuccess,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Row(
                modifier = Modifier
                    .width(68.dp)
                    .heightIn(min = 28.dp)
                    .background(CoffeeSurface, RoundedCornerShape(6.dp))
                    .border(1.dp, CoffeeBorder, RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                BasicTextField(
                    value = stage.targetWaterMl,
                    onValueChange = onUpdateWaterMl,
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 12.sp, color = CoffeeText, fontWeight = FontWeight.SemiBold),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    cursorBrush = SolidColor(CoffeePrimary),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_pour_ml_${stage.stepNumber}")
                )
                Text("ml", fontSize = 9.5.sp, color = CoffeeTextMuted, maxLines = 1)
            }

            if (stage.isCompleted || stage.elapsedMs > 0L || stage.waitElapsedMs > 0L) {
                IconButton(
                    onClick = onResetStage,
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Clear stage ${stage.stepNumber} time",
                        tint = CoffeeTextMuted,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        if (showSnapSelector || nextStageLabel != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showSnapSelector) {
                    PourStageSnapDropdown(
                        stepNumber = stage.stepNumber,
                        snapCount = stage.snapCount,
                        onSelectSnapCount = onUpdateSnapCount
                    )
                }
                if (nextStageLabel != null) {
                    PourStageWaitDropdown(
                        stepNumber = stage.stepNumber,
                        nextStageLabel = nextStageLabel,
                        waitSec = stage.waitSec,
                        isWaitingActive = isWaitingAfter,
                        waitRemainingMs = waitRemainingMs,
                        onSelectWaitSec = onUpdateWaitSec,
                        onOpenCustomWait = onOpenCustomWait
                    )
                }
            }
        }
    }
}

@Composable
private fun StopwatchEspressoSection(
    state: BrewStopwatchState,
    learnedProfile: LearnedGrinderProfile? = null,
    onUpdateEspressoOrigin: (String) -> Unit = {},
    onUpdateDose: (String) -> Unit,
    onUpdateYieldGrams: (String) -> Unit,
    onUpdateTargetTimeSec: (String) -> Unit,
    onUpdateGrindSize: (String) -> Unit,
    onUpdateActualYieldGrams: (String) -> Unit,
    onRecordEspressoShot: () -> Unit,
    onResetEspressoShots: () -> Unit,
    onDeleteEspressoShot: (Long, Int) -> Unit,
    onApplySuggestedGrind: (Double) -> Unit = {},
    onExportShotSession: () -> Unit = {},
    onShareShotSession: () -> Unit = {}
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, CoffeeBorder)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                val doseVal = state.doseGrams.trim().replace(',', '.').toDoubleOrNull()
                val targetYieldVal = state.espressoYieldGrams.trim().replace(',', '.').toDoubleOrNull()
                val actualYieldVal = if (state.elapsedMs > 0L) {
                    state.espressoActualYieldGrams.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 } ?: targetYieldVal
                } else {
                    targetYieldVal
                }
                val secs = state.elapsedMs / 1000.0
                val ratioStr = CoffeeMatchingUtils.formatBrewRatio(doseVal, actualYieldVal)
                val flowRateStr = if (actualYieldVal != null && actualYieldVal > 0 && secs >= 1.0) {
                    "${String.format(Locale.US, "%.1f", actualYieldVal / secs)} g/s"
                } else null

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ESPRESSO KPI TARGETS",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary,
                        letterSpacing = 0.7.sp
                    )
                    if (ratioStr != null || flowRateStr != null) {
                        Text(
                            text = listOfNotNull(ratioStr, flowRateStr).joinToString(" · "),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CoffeeSuccess,
                            modifier = Modifier.testTag("text_espresso_kpi_ratio")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Origin",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CoffeeTextMuted
                    )
                    StopwatchCompactInputBox(
                        value = state.espressoOrigin,
                        onValueChange = onUpdateEspressoOrigin,
                        placeholder = "e.g. Ethiopia Guji",
                        fieldTestTag = "input_stopwatch_espresso_origin",
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // All 4 Espresso KPI Targets in ONE single row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("row_espresso_kpi_targets"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    StopwatchCompactNumberField(
                        value = state.doseGrams,
                        onValueChange = onUpdateDose,
                        label = "Dose (g)",
                        placeholder = "18",
                        modifier = Modifier.weight(1f),
                        fieldTestTag = "input_stopwatch_espresso_dose"
                    )
                    StopwatchCompactNumberField(
                        value = state.espressoYieldGrams,
                        onValueChange = onUpdateYieldGrams,
                        label = "Target (g)",
                        placeholder = "36",
                        modifier = Modifier.weight(1f),
                        fieldTestTag = "input_stopwatch_espresso_yield"
                    )
                    StopwatchCompactNumberField(
                        value = state.espressoTargetTimeSec,
                        onValueChange = onUpdateTargetTimeSec,
                        label = "Time (s)",
                        placeholder = "28",
                        modifier = Modifier.weight(1f),
                        fieldTestTag = "input_stopwatch_espresso_target_time"
                    )
                    StopwatchCompactNumberField(
                        value = state.espressoGrindSize,
                        onValueChange = onUpdateGrindSize,
                        label = "Grind",
                        placeholder = "2.5",
                        modifier = Modifier.weight(1f),
                        fieldTestTag = "input_stopwatch_espresso_grind"
                    )
                }

                if (state.elapsedMs > 0L) {
                    Spacer(modifier = Modifier.height(8.dp))
                    StopwatchNumberField(
                        value = state.espressoActualYieldGrams,
                        onValueChange = onUpdateActualYieldGrams,
                        label = "Actual Yield Obtained (g/ml) — complete after stopping",
                        placeholder = state.espressoYieldGrams.ifBlank { "36" },
                        modifier = Modifier.fillMaxWidth(),
                        fieldTestTag = "input_stopwatch_espresso_actual_yield"
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = onRecordEspressoShot,
                    enabled = state.elapsedMs > 0L,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .testTag("btn_stopwatch_save_shot"),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, CoffeeBorder)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Log Shot to Session History",
                        color = CoffeeText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                StopwatchSessionShotLogSection(
                    shots = state.espressoShots,
                    onResetEspressoShots = onResetEspressoShots,
                    onDeleteEspressoShot = onDeleteEspressoShot,
                    onExportShotSession = onExportShotSession,
                    onShareShotSession = onShareShotSession
                )
            }
        }

        // Dial-In Evaluation Card shown whenever Espresso stopwatch stops with elapsed > 0
        val evaluation = evaluateEspressoDialIn(state, learnedProfile)
        if (evaluation != null) {
            StopwatchEspressoAdviceCard(
                evaluation = evaluation,
                onApplySuggestedGrind = onApplySuggestedGrind
            )
        }
    }
}

@Composable
private fun StopwatchSaveSection(
    state: BrewStopwatchState,
    allCoffees: List<CoffeeWithRecipes>,
    isSaving: Boolean,
    onCopyLog: () -> Unit,
    onApplyToRecipe: (coffeeId: String, recipeId: String, totalSec: Int) -> Unit,
    onSaveAsNewRecipe: (
        coffeeId: String,
        grinder: String,
        machine: String,
        waterTemp: String,
        originCountry: String,
        process: String,
        matchedFromExisting: Boolean,
        totalSec: Int
    ) -> Unit,
    onSaveAsNewCoffeeWithRecipe: (
        roaster: String,
        coffeeName: String,
        originCountry: String,
        originZone: String,
        process: String,
        variety: String,
        grinder: String,
        machine: String,
        waterTemp: String,
        totalSec: Int
    ) -> Unit,
    onOpenShotHistoryPicker: () -> Unit,
    pendingSyncCoffeeKey: String? = null,
    onPendingSyncHandled: () -> Unit = {},
    preferredGrinder: String = "",
    preferredMachine: String = "",
    rememberedGrinders: List<String> = emptyList(),
    rememberedMachines: List<String> = emptyList(),
    onRemoveRememberedGrinder: (String) -> Unit = {},
    onRemoveRememberedMachine: (String) -> Unit = {},
    onUpdateWaterPpm: (String) -> Unit = {},
    onUpdateShotContext: (grinder: String, coffeeKey: String, coffeeName: String) -> Unit = { _, _, _ -> }
) {
    val isEspressoMode = state.brewType.isEspresso
    val recipeChoices = remember(allCoffees, isEspressoMode) {
        allCoffees.flatMap { cwr ->
            val matching = if (isEspressoMode) {
                cwr.recipes.filter { !it.isBrewRecipe() }
            } else {
                cwr.recipes.filter { it.isBrewRecipe() }
            }
            val coffeeTitle = formatStopwatchCoffeeDisplayName(cwr.coffee.roaster, cwr.coffee.name)
            if (matching.isNotEmpty()) {
                matching.map { rec ->
                    val detail = if (isEspressoMode) {
                        rec.grinder.ifBlank { "Espresso" }
                    } else {
                        "${rec.brewMethod.ifBlank { "Brew" }} · ${rec.grinder.ifBlank { "Recipe" }}"
                    }
                    StopwatchUpdateTarget(
                        coffeeId = cwr.coffee.id,
                        recipeId = rec.id,
                        label = "$coffeeTitle ($detail)",
                        coffeeTitle = coffeeTitle,
                        detailLabel = detail,
                        hasMatchingTypeRecipe = true
                    )
                }
            } else {
                val missingMsg = if (isEspressoMode) "No espresso recipe · Adds new" else "No brew recipe · Adds new"
                listOf(
                    StopwatchUpdateTarget(
                        coffeeId = cwr.coffee.id,
                        recipeId = "",
                        label = "$coffeeTitle ($missingMsg)",
                        coffeeTitle = coffeeTitle,
                        detailLabel = missingMsg,
                        hasMatchingTypeRecipe = false
                    )
                )
            }
        }
    }
    var selectedSaveMode by remember { mutableStateOf(StopwatchSaveMode.UPDATE_EXISTING) }
    var selectedRecipeChoice by remember(recipeChoices) { mutableStateOf(recipeChoices.firstOrNull()) }
    var recipeDropdownExpanded by remember { mutableStateOf(false) }

    var selectedCoffee by remember(allCoffees) { mutableStateOf(allCoffees.firstOrNull()) }
    var coffeeDropdownExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(pendingSyncCoffeeKey, recipeChoices, allCoffees) {
        val syncId = pendingSyncCoffeeKey
        if (!syncId.isNullOrBlank()) {
            recipeChoices.firstOrNull { it.coffeeId == syncId }?.let { matchingChoice ->
                selectedRecipeChoice = matchingChoice
            }
            allCoffees.firstOrNull { it.coffee.id == syncId }?.let { matchingCoffee ->
                selectedCoffee = matchingCoffee
            }
            onPendingSyncHandled()
        }
    }

    val defaultMachineForMode = if (isEspressoMode) preferredMachine else state.brewType.displayName
    var grinderInput by remember { mutableStateOf(preferredGrinder) }
    var machineInput by remember { mutableStateOf(defaultMachineForMode) }
    var grinderTouched by remember { mutableStateOf(false) }
    var machineTouched by remember { mutableStateOf(false) }
    LaunchedEffect(preferredGrinder) {
        if (!grinderTouched && grinderInput.isBlank() && preferredGrinder.isNotBlank()) {
            grinderInput = preferredGrinder
        }
    }
    LaunchedEffect(isEspressoMode) {
        machineTouched = false
        machineInput = if (isEspressoMode) preferredMachine else state.brewType.displayName
    }
    LaunchedEffect(defaultMachineForMode) {
        if (!machineTouched) {
            machineInput = defaultMachineForMode
        }
    }
    var waterTempInput by remember { mutableStateOf("") }

    var newCoffeeName by remember { mutableStateOf("") }
    var newCoffeeRoaster by remember { mutableStateOf("") }
    var newCoffeeOriginCountry by remember { mutableStateOf("") }
    var newCoffeeOriginZone by remember { mutableStateOf("") }
    var newCoffeeProcess by remember { mutableStateOf("") }
    var newCoffeeVariety by remember { mutableStateOf("") }

    val matchedExistingCoffee = remember(allCoffees, newCoffeeRoaster, newCoffeeName, newCoffeeOriginCountry) {
        if (newCoffeeName.isBlank()) {
            null
        } else {
            allCoffees.firstOrNull { cwr ->
                CoffeeMatchingUtils.isSameCoffee(
                    roasterA = cwr.coffee.roaster,
                    nameA = cwr.coffee.name,
                    originA = CoffeeMatchingUtils.effectiveOrigin(cwr.coffee),
                    roasterB = newCoffeeRoaster,
                    nameB = newCoffeeName,
                    originB = newCoffeeOriginCountry,
                    countryA = cwr.coffee.originCountry,
                    zoneA = cwr.coffee.region,
                    countryB = newCoffeeOriginCountry
                )
            }
        }
    }

    var lastAutoSwitchedMatchKey by remember { mutableStateOf<String?>(null) }
    val currentTypedMatchKey = matchedExistingCoffee?.let {
        "${it.coffee.id}|${CoffeeMatchingUtils.normalizeMatchToken(newCoffeeRoaster)}|${CoffeeMatchingUtils.normalizeMatchToken(newCoffeeName)}"
    }
    LaunchedEffect(currentTypedMatchKey) {
        if (currentTypedMatchKey != null && currentTypedMatchKey != lastAutoSwitchedMatchKey) {
            lastAutoSwitchedMatchKey = currentTypedMatchKey
            selectedCoffee = matchedExistingCoffee
            selectedSaveMode = StopwatchSaveMode.ADD_RECIPE_TO_COFFEE
        } else if (currentTypedMatchKey == null) {
            lastAutoSwitchedMatchKey = null
        }
    }

    val contextGrinder: String
    val contextCoffeeKey: String
    val contextCoffeeName: String
    when (selectedSaveMode) {
        StopwatchSaveMode.UPDATE_EXISTING -> {
            val chosenCoffee = selectedRecipeChoice?.let { ch -> allCoffees.find { it.coffee.id == ch.coffeeId } }
            val chosenRecipe = selectedRecipeChoice?.let { ch -> chosenCoffee?.recipes?.find { it.id == ch.recipeId } }
            contextGrinder = chosenRecipe?.grinder?.trim()?.takeIf { it.isNotBlank() } ?: preferredGrinder.trim()
            contextCoffeeKey = chosenCoffee?.coffee?.id.orEmpty()
            contextCoffeeName = chosenCoffee?.coffee?.let {
                formatStopwatchCoffeeDisplayName(it.roaster, it.name)
            }.orEmpty()
        }
        StopwatchSaveMode.ADD_RECIPE_TO_COFFEE -> {
            contextGrinder = grinderInput.trim().ifBlank { preferredGrinder.trim() }
            contextCoffeeKey = selectedCoffee?.coffee?.id.orEmpty()
            contextCoffeeName = selectedCoffee?.coffee?.let {
                formatStopwatchCoffeeDisplayName(it.roaster, it.name)
            }.orEmpty()
        }
        StopwatchSaveMode.ADD_NEW_COFFEE -> {
            contextGrinder = grinderInput.trim().ifBlank { preferredGrinder.trim() }
            val normRoaster = CoffeeMatchingUtils.normalizeMatchToken(newCoffeeRoaster)
            val normName = CoffeeMatchingUtils.normalizeMatchToken(newCoffeeName)
            contextCoffeeKey = matchedExistingCoffee?.coffee?.id
                ?: if (normName.isNotBlank()) "new:$normRoaster|$normName" else ""
            contextCoffeeName = formatStopwatchCoffeeDisplayName(newCoffeeRoaster, newCoffeeName)
        }
    }
    LaunchedEffect(contextGrinder, contextCoffeeKey, contextCoffeeName) {
        onUpdateShotContext(contextGrinder, contextCoffeeKey, contextCoffeeName)
    }

    val totalRoundedSec = ((state.elapsedMs + 500L) / 1000L).toInt().coerceAtLeast(0)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CoffeeSurface),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CoffeeBorder)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SAVE BREW TO DATABASE",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeePrimary,
                    letterSpacing = 0.6.sp,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                StopwatchSaveModeDropdown(
                    selectedSaveMode = selectedSaveMode,
                    onSelectMode = { selectedSaveMode = it }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            when (selectedSaveMode) {
                StopwatchSaveMode.UPDATE_EXISTING -> StopwatchUpdateRecipeForm(
                    recipeChoices = recipeChoices,
                    selectedRecipeChoice = selectedRecipeChoice,
                    expanded = recipeDropdownExpanded,
                    isEspressoMode = isEspressoMode,
                    onExpandedChange = { recipeDropdownExpanded = it },
                    onSelectChoice = { selectedRecipeChoice = it }
                )

                StopwatchSaveMode.ADD_RECIPE_TO_COFFEE -> StopwatchExistingCoffeeForm(
                    allCoffees = allCoffees,
                    selectedCoffee = selectedCoffee,
                    matchedExistingCoffee = matchedExistingCoffee,
                    expanded = coffeeDropdownExpanded,
                    isEspressoMode = isEspressoMode,
                    brewDisplayName = state.brewType.displayName,
                    grinderInput = grinderInput,
                    machineInput = machineInput,
                    onExpandedChange = { coffeeDropdownExpanded = it },
                    onSelectCoffee = { selectedCoffee = it },
                    onGrinderChange = {
                        grinderTouched = true
                        grinderInput = it
                    },
                    onMachineChange = {
                        machineTouched = true
                        machineInput = it
                    },
                    rememberedGrinders = rememberedGrinders,
                    rememberedMachines = rememberedMachines,
                    preferredGrinder = preferredGrinder,
                    preferredMachine = preferredMachine,
                    onRemoveRememberedGrinder = onRemoveRememberedGrinder,
                    onRemoveRememberedMachine = onRemoveRememberedMachine
                )

                StopwatchSaveMode.ADD_NEW_COFFEE -> StopwatchNewCoffeeForm(
                    isEspressoMode = isEspressoMode,
                    brewDisplayName = state.brewType.displayName,
                    roaster = newCoffeeRoaster,
                    coffeeName = newCoffeeName,
                    originCountry = newCoffeeOriginCountry,
                    process = newCoffeeProcess,
                    grinder = grinderInput,
                    machine = machineInput,
                    matchedExistingCoffee = matchedExistingCoffee,
                    onRoasterChange = { newCoffeeRoaster = it },
                    onCoffeeNameChange = { newCoffeeName = it },
                    onOriginChange = { newCoffeeOriginCountry = it },
                    onProcessChange = { newCoffeeProcess = it },
                    onGrinderChange = {
                        grinderTouched = true
                        grinderInput = it
                    },
                    onMachineChange = {
                        machineTouched = true
                        machineInput = it
                    },
                    rememberedGrinders = rememberedGrinders,
                    rememberedMachines = rememberedMachines,
                    preferredGrinder = preferredGrinder,
                    preferredMachine = preferredMachine,
                    onRemoveRememberedGrinder = onRemoveRememberedGrinder,
                    onRemoveRememberedMachine = onRemoveRememberedMachine
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (selectedSaveMode == StopwatchSaveMode.UPDATE_EXISTING) {
                WaterPpmInputSection(
                    waterPpm = state.waterPpm,
                    isEspresso = isEspressoMode,
                    onValueChange = onUpdateWaterPpm,
                    fieldTestTag = "input_stopwatch_water_ppm",
                    hintTestTag = "hint_stopwatch_water_ppm",
                    infoTestTag = "info_stopwatch_water_ppm",
                    compact = true
                )
            } else {
                StopwatchTempAndWaterRow(
                    waterTemp = waterTempInput,
                    onWaterTempChange = { waterTempInput = it },
                    waterPpm = state.waterPpm,
                    isEspresso = isEspressoMode,
                    onWaterPpmChange = onUpdateWaterPpm
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            StopwatchSaveActionsArea(
                state = state,
                selectedSaveMode = selectedSaveMode,
                selectedRecipeChoice = selectedRecipeChoice,
                hasSelectedExistingCoffee = selectedCoffee != null,
                newCoffeeNameBlank = newCoffeeName.isBlank(),
                isSaving = isSaving,
                totalRoundedSec = totalRoundedSec,
                onOpenShotHistoryPicker = onOpenShotHistoryPicker,
                onCopyLog = onCopyLog,
                onPrimaryApplyExisting = {
                    selectedRecipeChoice?.let { target ->
                        onApplyToRecipe(target.coffeeId, target.recipeId, totalRoundedSec)
                    }
                },
                onPrimaryAddRecipeOnCoffee = {
                    selectedCoffee?.let { target ->
                        val isMatchedPrompt = matchedExistingCoffee?.coffee?.id == target.coffee.id
                        onSaveAsNewRecipe(
                            target.coffee.id,
                            grinderInput,
                            machineInput,
                            waterTempInput,
                            if (isMatchedPrompt) newCoffeeOriginCountry else "",
                            if (isMatchedPrompt) newCoffeeProcess else "",
                            isMatchedPrompt,
                            totalRoundedSec
                        )
                    }
                },
                onPrimaryAddNewCoffee = {
                    onSaveAsNewCoffeeWithRecipe(
                        newCoffeeRoaster,
                        newCoffeeName,
                        newCoffeeOriginCountry,
                        newCoffeeOriginZone,
                        newCoffeeProcess,
                        newCoffeeVariety,
                        grinderInput,
                        machineInput,
                        waterTempInput,
                        totalRoundedSec
                    )
                }
            )
        }
    }
}

@Composable
private fun StopwatchCompactNumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    fieldTestTag: String? = null
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = CoffeeTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .background(CoffeeSurfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 9.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 13.sp,
                    color = CoffeeTextMuted,
                    maxLines = 1
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 13.sp,
                    color = CoffeeText,
                    fontWeight = FontWeight.SemiBold
                ),
                cursorBrush = SolidColor(CoffeePrimary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (fieldTestTag != null) Modifier.testTag(fieldTestTag) else Modifier)
            )
        }
    }
}

@Composable
private fun StopwatchNumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    fieldTestTag: String? = null
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = CoffeeTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(3.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            placeholder = { Text(placeholder, fontSize = 12.sp, color = CoffeeTextMuted) },
            textStyle = TextStyle(fontSize = 13.sp, color = CoffeeText, fontWeight = FontWeight.SemiBold),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CoffeePrimary,
                unfocusedBorderColor = CoffeeBorder,
                focusedTextColor = CoffeeText,
                unfocusedTextColor = CoffeeText,
                cursorColor = CoffeePrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (fieldTestTag != null) Modifier.testTag(fieldTestTag) else Modifier)
        )
    }
}

@Composable
private fun StopwatchTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    fieldTestTag: String? = null
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = CoffeeTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(3.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            placeholder = { Text(placeholder, fontSize = 12.sp, color = CoffeeTextMuted) },
            textStyle = TextStyle(fontSize = 12.sp, color = CoffeeText, fontWeight = FontWeight.Medium),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CoffeePrimary,
                unfocusedBorderColor = CoffeeBorder,
                focusedTextColor = CoffeeText,
                unfocusedTextColor = CoffeeText,
                cursorColor = CoffeePrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (fieldTestTag != null) Modifier.testTag(fieldTestTag) else Modifier)
        )
    }
}

fun formatStopwatchTenths(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalTenths = safe / 100L
    val tenths = (totalTenths % 10L).toInt()
    val totalSec = totalTenths / 10L
    val secs = (totalSec % 60L).toInt()
    val mins = (totalSec / 60L).toInt()
    return String.format(Locale.US, "%02d:%02d.%d", mins, secs, tenths)
}

fun formatStopwatchWholeSeconds(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSec = (safe / 1000L).toInt()
    val secs = totalSec % 60
    val mins = totalSec / 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

fun formatStopwatchSecondsDecimal(ms: Long): String {
    val secs = ms.coerceAtLeast(0L) / 1000.0
    return String.format(Locale.US, "%.1fs", secs)
}

fun buildStopwatchSummaryText(
    state: BrewStopwatchState,
    learnedProfile: LearnedGrinderProfile? = null
): String {
    val totalSec = ((state.elapsedMs + 500L) / 1000L).toInt()
    return if (!state.brewType.isEspresso) {
        val header = buildString {
            append("${state.brewType.displayName} Brew — ${formatStopwatchWholeSeconds(state.elapsedMs)} (${totalSec}s)")
            if (state.doseGrams.isNotBlank() || state.targetWaterSumMl > 0) {
                append(" · ${state.doseGrams.ifBlank { "?" }}g : ${state.targetWaterSumMl}ml")
            }
        }
        val ppmLine = state.waterPpm.trim().takeIf { it.isNotBlank() }?.let { listOf("Water: $it ppm") } ?: emptyList()
        val stageLines = state.preparedPours.flatMapIndexed { idx, stage ->
            val snapTag = if (state.brewType == StopwatchBrewType.SNAP && stage.snapCount > 0) {
                " · Snap ${stage.snapCount}"
            } else ""
            val mainLine = "- #${stage.stepNumber} ${stage.label}: ${formatStopwatchWholeSeconds(stage.elapsedMs)} · ${stage.targetWaterMl.ifBlank { "0" }}ml$snapTag"
            val nextStage = state.preparedPours.getOrNull(idx + 1)
            if (nextStage != null && stage.waitSec > 0) {
                listOf(mainLine, "  ↳ Wait ${stage.waitSec}s before ${nextStage.label}")
            } else {
                listOf(mainLine)
            }
        }
        (listOf(header) + ppmLine + stageLines).joinToString("\n")
    } else {
        val pre = state.espressoFirstDripMs?.let { " · Pre-infusion ${formatStopwatchSecondsDecimal(it)}" } ?: ""
        val yieldOut = state.espressoActualYieldGrams.trim().ifBlank { state.espressoYieldGrams.trim() }
        val qty = if (state.doseGrams.isNotBlank() || yieldOut.isNotBlank()) {
            " · ${state.doseGrams.ifBlank { "?" }}g → ${yieldOut.ifBlank { "?" }}g"
        } else ""
        val grind = state.espressoGrindSize.trim().takeIf { it.isNotBlank() }?.let { " · Grind $it" } ?: ""
        val header = "Espresso Extraction — ${formatStopwatchSecondsDecimal(state.elapsedMs)} (${totalSec}s)$pre$qty$grind"
        val ppmLine = state.waterPpm.trim().takeIf { it.isNotBlank() }?.let { listOf("Water: $it ppm") } ?: emptyList()

        val lastShot = state.espressoShots.maxByOrNull { it.shotNumber }
        val effectiveProfile = if (learnedProfile?.secondsPerGrindUnit != null) {
            learnedProfile
        } else if (state.espressoShots.size >= 2) {
            val orderedShots = state.espressoShots.sortedBy { it.shotNumber }
            val learnerShots = orderedShots.map { s ->
                LearnerShot(
                    grindSetting = GrindTimeLearner.parseNumber(s.grindSize),
                    timeSec = s.totalMs / 1000.0,
                    doseGrams = GrindTimeLearner.parseNumber(s.doseGrams),
                    yieldGrams = GrindTimeLearner.parseNumber(s.yieldGrams),
                    targetTimeSec = GrindTimeLearner.parseNumber(s.targetTimeSec),
                    timestamp = s.timestamp,
                    coffeeKey = s.coffeeKey,
                    grinder = s.grinder
                )
            }
            val refCoffeeKey = state.activeCoffeeKey.ifBlank { lastShot?.coffeeKey.orEmpty() }
            val refGrinder = state.activeGrinder.ifBlank { lastShot?.grinder.orEmpty() }
            val est = GrindTimeLearner.computeSessionSlope(
                rawShots = learnerShots,
                defaultGrinder = refGrinder,
                targetCoffeeKey = refCoffeeKey,
                targetGrinder = refGrinder
            )
            est?.let {
                LearnedGrinderProfile(
                    grinderKey = GrindTimeLearner.resolveGrinderKey(refGrinder, ""),
                    grinderName = GrindTimeLearner.resolveGrinderName(refGrinder, ""),
                    secondsPerGrindUnit = it.slopeSecondsPerUnit,
                    sampleCount = it.sampleCount,
                    lastUpdated = System.currentTimeMillis(),
                    grindStep = it.observedGrindStep
                )
            }
        } else null

        val eval = evaluateEspressoDialIn(state, effectiveProfile)
        val evalLines = eval?.let { listOf("KPI: ${it.verdictTitle}") + it.suggestions.map { s -> "* $s" } } ?: emptyList()

        val currentGrind = GrindTimeLearner.parseNumber(state.espressoGrindSize)
        val currentTarget = GrindTimeLearner.parseNumber(state.espressoTargetTimeSec)
        val copySuggestionLine = when {
            state.elapsedMs > 0L && currentGrind != null && currentTarget != null && effectiveProfile?.secondsPerGrindUnit != null -> {
                GrindTimeLearner.suggestGrindAdjustment(
                    measuredTimeSec = state.elapsedMs / 1000.0,
                    targetTimeSec = currentTarget,
                    currentGrind = currentGrind,
                    profile = effectiveProfile,
                    toleranceSec = 0.0
                )?.let { listOf(it.copyLogText) } ?: emptyList()
            }
            lastShot != null && effectiveProfile?.secondsPerGrindUnit != null -> {
                val lg = GrindTimeLearner.parseNumber(lastShot.grindSize)
                val lt = GrindTimeLearner.parseNumber(lastShot.targetTimeSec)
                if (lg != null && lt != null) {
                    GrindTimeLearner.suggestGrindAdjustment(
                        measuredTimeSec = lastShot.totalMs / 1000.0,
                        targetTimeSec = lt,
                        currentGrind = lg,
                        profile = effectiveProfile,
                        toleranceSec = 0.0
                    )?.let { listOf(it.copyLogText) } ?: emptyList()
                } else emptyList()
            }
            else -> emptyList()
        }

        val shots = state.espressoShots.map { sh ->
            val sp = sh.firstDripMs?.let { " · Pre-infusion ${formatStopwatchSecondsDecimal(it)}" } ?: ""
            "- Shot #${sh.shotNumber}: ${formatStopwatchSecondsDecimal(sh.totalMs)}$sp"
        }
        (listOf(header) + ppmLine + evalLines + copySuggestionLine + shots).joinToString("\n")
    }
}
