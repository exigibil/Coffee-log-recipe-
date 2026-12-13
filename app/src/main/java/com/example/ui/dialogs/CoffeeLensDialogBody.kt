package com.example.ui.dialogs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.LifecycleOwner
import com.example.data.equipment.EquipmentMemoryState
import com.example.data.lens.BrewRecipeOrderPrefs
import com.example.data.lens.CoffeeLabelCustomModel
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.CustomLabelTarget
import com.example.data.lens.CustomModelStats
import com.example.data.lens.OcrScanPage
import com.example.data.lens.ParsedLensResult
import com.example.data.lens.TrainedLabelExample
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.CoffeeViewModel
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeTextSecondary
import com.example.util.CameraHelper

@Composable
internal fun CoffeeLensDialogBody(
    lensMode: LensMode,
    allCoffees: List<CoffeeWithRecipes>,
    selectedCoffeeId: String?,
    activeSelectedCoffee: CoffeeWithRecipes?,
    autoMatchedCoffee: CoffeeWithRecipes?,
    isSelectCoffeePickerOpen: Boolean,
    onOpenPicker: () -> Unit,
    onDismissPicker: () -> Unit,
    rawText: String,
    scannedResult: ParsedLensResult? = null,
    parsedResult: ParsedLensResult,
    knownRoasterNames: List<String>,
    isLiveCameraActive: Boolean,
    isTorchEnabled: Boolean,
    lifecycleOwner: LifecycleOwner,
    cameraHelper: CameraHelper,
    isAnySideLoaded: Boolean,
    loadedCount: Int,
    isScanningAny: Boolean,
    hasFailedScan: Boolean,
    scanStatusMessage: String?,
    scanErrorDetail: String?,
    equipmentState: EquipmentMemoryState,
    activeModelStats: CustomModelStats,
    activeTrainedExamples: List<TrainedLabelExample>,
    viewModel: CoffeeViewModel?,
    localCustomModel: CoffeeLabelCustomModel,
    onSetMode: (LensMode) -> Unit,
    onSetSelectedCoffee: (String?) -> Unit,
    onUpdateParsed: ((ParsedLensResult) -> ParsedLensResult) -> Unit,
    onLocalRawText: (String) -> Unit,
    onLocalParsedResult: (ParsedLensResult) -> Unit,
    onLocalScanError: (String?) -> Unit,
    onLocalModelUpdated: () -> Unit,
    onResetLocalPhotosAndFields: () -> Unit,
    onResetFieldsOnly: () -> Unit,
    onRunParse: (String) -> ParsedLensResult,
    onToggleTorch: () -> Unit,
    onStopCamera: () -> Unit,
    onToggleCameraClick: () -> Unit,
    onPickMultiPhotos: () -> Unit,
    onRescanLoaded: () -> Unit,
    onSaveAction: () -> Unit,
    onCustomRegionAdded: ((country: String, region: String) -> Unit)?,
    onCustomRegionDeleted: ((country: String, region: String) -> Unit)? = null,
    onRemoveRememberedGrinder: (String) -> Unit,
    onRemoveRememberedMachine: (String) -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
    ) {
        LensModeToggleRow(
            lensMode = lensMode,
            onSelectAddNew = { onSetMode(LensMode.ADD_NEW) },
            onSelectUpdateExisting = {
                onSetMode(LensMode.UPDATE_EXISTING)
                if (viewModel == null) {
                    val target = if (selectedCoffeeId != null) {
                        allCoffees.find { it.coffee.id == selectedCoffeeId }
                    } else {
                        (autoMatchedCoffee ?: activeSelectedCoffee)?.also { onSetSelectedCoffee(it.coffee.id) }
                    }
                    target?.let {
                        val overwrite = parsedResult.name.isBlank() && parsedResult.roaster.isBlank()
                        onUpdateParsed { cur ->
                            mergeCoffeeIntoParsedResult(
                                current = cur,
                                cwr = it,
                                overwriteIdentity = overwrite,
                                scannedBaseline = scannedResult,
                                preferredGrinder = equipmentState.preferredGrinder,
                                preferredMachine = equipmentState.preferredMachine
                            )
                        }
                    }
                }
            }
        )
        Spacer(modifier = Modifier.height(8.dp))

        if (lensMode == LensMode.UPDATE_EXISTING) {
            LensUpdateExistingSection(
                allCoffees = allCoffees,
                selectedCoffeeId = selectedCoffeeId,
                activeSelectedCoffee = activeSelectedCoffee,
                isSelectCoffeePickerOpen = isSelectCoffeePickerOpen,
                onOpenPicker = onOpenPicker,
                onDismissPicker = onDismissPicker,
                onSelectCoffee = { id ->
                    onSetSelectedCoffee(id)
                    if (viewModel == null) {
                        allCoffees.find { it.coffee.id == id }?.let { chosen ->
                            onUpdateParsed { cur ->
                                mergeCoffeeIntoParsedResult(
                                    current = cur,
                                    cwr = chosen,
                                    overwriteIdentity = true,
                                    scannedBaseline = scannedResult,
                                    preferredGrinder = equipmentState.preferredGrinder,
                                    preferredMachine = equipmentState.preferredMachine
                                )
                            }
                        }
                    }
                }
            )
        }

        LensExtractionRulesCard(rawText = rawText, parsedResult = parsedResult)
        Spacer(modifier = Modifier.height(8.dp))

        LensLiveCameraPreview(
            isLiveCameraActive = isLiveCameraActive,
            isTorchEnabled = isTorchEnabled,
            context = context,
            lifecycleOwner = lifecycleOwner,
            cameraHelper = cameraHelper,
            parsedResult = parsedResult,
            rawText = rawText,
            onTextRecognized = { text -> if (viewModel == null) onLocalRawText(text) },
            onPageRecognized = { page: OcrScanPage ->
                if (viewModel != null) {
                    viewModel.applyLiveCameraPage(page)
                } else {
                    onLocalRawText(page.text)
                    val preferredOrder = BrewRecipeOrderPrefs.loadPreferredOrder(context)
                    val parsed = CoffeeLensParser.parsePages(
                        pages = listOf(page),
                        knownRoasters = knownRoasterNames,
                        existingCoffees = allCoffees,
                        preferredRecipeOrder = preferredOrder,
                        customModel = localCustomModel
                    )
                    val preservedUrl = parsed.passportUrl.ifBlank {
                        CoffeeLensParser.normalizeValidHttpUrl(page.barcodeUrl).ifBlank { parsedResult.passportUrl }
                    }
                    onLocalParsedResult(if (preservedUrl != parsed.passportUrl) parsed.copy(passportUrl = preservedUrl) else parsed)
                }
            },
            onCameraError = { err ->
                onStopCamera()
                onLocalScanError("Live camera unavailable: ${err.localizedMessage ?: "No camera found"}. Upload a photo instead.")
            },
            onToggleTorch = onToggleTorch,
            onSaveToLog = {
                onStopCamera()
                onSaveAction()
            },
            onStopCameraUi = onStopCamera
        )

        LensCaptureActionsRow(
            isLiveCameraActive = isLiveCameraActive,
            isAnySideLoaded = isAnySideLoaded,
            loadedCount = loadedCount,
            isScanningAny = isScanningAny,
            hasFailedScan = hasFailedScan,
            onToggleCameraClick = onToggleCameraClick,
            onPickMultiPhotos = onPickMultiPhotos,
            onRescanLoaded = onRescanLoaded,
            onClearAllPhotos = {
                if (viewModel != null) viewModel.clearAllLensState() else onResetLocalPhotosAndFields()
            }
        )

        LensScanStatusBanner(scanStatusMessage = scanStatusMessage, scanErrorDetail = scanErrorDetail)
        Spacer(modifier = Modifier.height(8.dp))

        LensSamplePresetsAndRawTextSection(
            rawText = rawText,
            onSelectPresetText = { txt ->
                if (viewModel != null) viewModel.updateLensRawText(txt)
                else {
                    onResetFieldsOnly()
                    onLocalRawText(txt)
                    onLocalParsedResult(onRunParse(txt))
                }
            },
            onRawTextChanged = { txt ->
                if (viewModel != null) viewModel.updateLensRawText(txt)
                else {
                    onLocalRawText(txt)
                    onLocalParsedResult(onRunParse(txt))
                }
            }
        )
        Spacer(modifier = Modifier.height(10.dp))

        LensDetectedFieldsSection(
            context = context,
            rawText = rawText,
            isAnySideLoaded = isAnySideLoaded,
            parsedResult = parsedResult,
            knownRoasterNames = knownRoasterNames,
            onUpdateParsed = onUpdateParsed,
            onClearAllFields = {
                if (viewModel != null) viewModel.clearAllLensState() else onResetLocalPhotosAndFields()
            },
            onCustomRegionAdded = onCustomRegionAdded ?: if (viewModel != null) { c, r -> viewModel.addCustomRegion(c, r) } else null,
            onCustomRegionDeleted = onCustomRegionDeleted ?: if (viewModel != null) { c, r -> viewModel.deleteCustomRegion(c, r) } else null,
            rememberedGrinders = equipmentState.rememberedGrinders,
            rememberedMachines = equipmentState.rememberedMachines,
            preferredGrinder = equipmentState.preferredGrinder,
            preferredMachine = equipmentState.preferredMachine,
            onRemoveRememberedGrinder = { removed ->
                if (viewModel != null) viewModel.removeRememberedGrinder(removed) else onRemoveRememberedGrinder(removed)
            },
            onRemoveRememberedMachine = { removed ->
                if (viewModel != null) viewModel.removeRememberedMachine(removed) else onRemoveRememberedMachine(removed)
            },
            customModelStats = activeModelStats,
            trainedExamples = activeTrainedExamples,
            onTrainCustomLabelModel = { target: CustomLabelTarget, sampleLine: String, correctedVal: String ->
                if (viewModel != null) {
                    viewModel.trainCustomLabelModel(target, sampleLine, correctedValue = correctedVal)
                } else {
                    localCustomModel.trainExample(target, sampleLine, correctedValue = correctedVal)
                    onLocalModelUpdated()
                }
            },
            onRemoveCustomLabelExample = { ex ->
                if (viewModel != null) {
                    viewModel.removeCustomLabelExample(ex)
                } else {
                    localCustomModel.removeExample(ex)
                    onLocalModelUpdated()
                }
            },
            onResetCustomLabelModel = {
                if (viewModel != null) {
                    viewModel.resetCustomLabelModel()
                } else {
                    localCustomModel.resetTraining()
                    onLocalModelUpdated()
                }
            },
            onSwapAmbiguousRecipeOrder = {
                if (viewModel != null) {
                    viewModel.swapAmbiguousRecipeOrder()
                } else {
                    val alts = parsedResult.recipeAlternatives
                    val curIdx = alts.indexOfFirst { it.orderLabel == parsedResult.recipeAppliedOrder }
                    val next = alts[if (curIdx < 0) 0 else (curIdx + 1) % alts.size]
                    BrewRecipeOrderPrefs.savePreferredOrder(context, next.fieldsOrder)
                    onUpdateParsed {
                        it.copy(
                            dose = next.dose,
                            grindSetting = next.grind,
                            yieldMl = next.yieldMl,
                            time = next.time,
                            recipeAppliedOrder = next.orderLabel,
                            recipeNeedsCheck = true
                        )
                    }
                }
            }
        )
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
internal fun CoffeeLensModalShell(
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    body: @Composable () -> Unit
) {
    BackHandler { onDismiss() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(25f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f))
                .pointerInput(Unit) { detectTapGestures { onDismiss() } }
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .heightIn(max = 820.dp)
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .pointerInput(Unit) { detectTapGestures { } }
                    .testTag("dialog_coffee_lens"),
                shape = RoundedCornerShape(20.dp),
                color = CoffeeSurface,
                border = BorderStroke(1.dp, CoffeeBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    LensDialogTitle()
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clipToBounds()
                    ) {
                        body()
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = CoffeeBorder.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_lens_cancel")
                        ) {
                            Text("Cancel", color = CoffeeTextSecondary, maxLines = 1)
                        }
                        Button(
                            onClick = onConfirm,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .heightIn(min = 48.dp)
                                .testTag("btn_lens_add_confirm"),
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary)
                        ) {
                            Text(
                                text = confirmLabel,
                                color = CoffeeBackground,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
