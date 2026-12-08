package com.example.ui.dialogs

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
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
                        val noRecipeEnteredYet = scannedResult == null &&
                            parsedResult.dose.isBlank() &&
                            parsedResult.yieldMl.isBlank() &&
                            parsedResult.time.isBlank() &&
                            parsedResult.grindSetting.isBlank()
                        onUpdateParsed { cur ->
                            mergeCoffeeIntoParsedResult(
                                current = cur,
                                cwr = it,
                                overwriteIdentity = overwrite,
                                overwriteRecipeFromCoffee = noRecipeEnteredYet,
                                scannedBaseline = scannedResult,
                                preferredGrinder = equipmentState.preferredGrinder,
                                preferredMachine = equipmentState.preferredMachine
                            )
                        }
                    }
                }
            }
        )
        Spacer(modifier = Modifier.height(10.dp))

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
                                    overwriteRecipeFromCoffee = true,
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
        Spacer(modifier = Modifier.height(12.dp))

        LensLiveCameraSection(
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
            onStopCameraUi = onStopCamera,
            onToggleCameraClick = onToggleCameraClick
        )
        Spacer(modifier = Modifier.height(8.dp))

        LensPhotoUploadSection(
            isAnySideLoaded = isAnySideLoaded,
            loadedCount = loadedCount,
            isScanningAny = isScanningAny,
            hasFailedScan = hasFailedScan,
            onPickMultiPhotos = onPickMultiPhotos,
            onRescanLoaded = onRescanLoaded,
            onClearAllPhotos = {
                if (viewModel != null) viewModel.clearAllLensState() else onResetLocalPhotosAndFields()
            }
        )

        LensScanStatusBanner(scanStatusMessage = scanStatusMessage, scanErrorDetail = scanErrorDetail)
        Spacer(modifier = Modifier.height(10.dp))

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
        Spacer(modifier = Modifier.height(14.dp))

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
    }
}
