package com.example.ui.dialogs

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.equipment.EquipmentMemoryState
import com.example.data.lens.BrewRecipeOrderPrefs
import com.example.data.lens.CoffeeLabelCustomModel
import com.example.data.lens.CoffeeLensGeminiScanner
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.CustomLabelTarget
import com.example.data.lens.GeminiVisionOutcome
import com.example.data.lens.OcrScanPage
import com.example.data.lens.ParsedLensResult
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.CoffeeViewModel
import com.example.ui.LensSide
import com.example.ui.LensSideScanState
import com.example.ui.LensSideStatus
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextSecondary
import com.example.util.CameraHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

enum class LensMode { ADD_NEW, UPDATE_EXISTING }

@Composable
fun CoffeeLensDialog(
    allCoffees: List<CoffeeWithRecipes> = emptyList(),
    allRoasters: List<RoasterEntity> = emptyList(),
    onDismiss: () -> Unit,
    onSaveNew: (ParsedLensResult) -> Unit,
    onUpdateExisting: (coffeeId: String, result: ParsedLensResult) -> Unit = { _, res -> onSaveNew(res) },
    onSave: ((ParsedLensResult) -> Unit)? = null,
    viewModel: CoffeeViewModel? = null,
    onCustomRegionAdded: ((country: String, region: String) -> Unit)? = null,
    rememberedGrinders: List<String> = emptyList(),
    rememberedMachines: List<String> = emptyList(),
    preferredGrinder: String = "",
    preferredMachine: String = "",
    onRemoveRememberedGrinder: (String) -> Unit = {},
    onRemoveRememberedMachine: (String) -> Unit = {}
) {
    val handleSaveNew = onSave ?: onSaveNew
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val localCustomModel = remember { CoffeeLabelCustomModel.getInstance(context) }
    var localModelStats by remember { mutableStateOf(localCustomModel.getStats()) }
    val vmCustomModelStats = viewModel?.customModelStats?.collectAsStateWithLifecycle()?.value
    val activeModelStats = vmCustomModelStats ?: localModelStats

    val cameraHelper = remember { CameraHelper(context) }
    var isLiveCameraActive by remember { mutableStateOf(false) }
    var isTorchEnabled by remember { mutableStateOf(false) }

    val vmLensState = viewModel?.lensState?.collectAsStateWithLifecycle()?.value
    val equipmentState = viewModel?.equipmentState?.collectAsStateWithLifecycle()?.value ?: EquipmentMemoryState(
        preferredGrinder = preferredGrinder,
        preferredMachine = preferredMachine,
        rememberedGrinders = rememberedGrinders,
        rememberedMachines = rememberedMachines
    )

    // Fallback state when viewModel is not passed (isolated previews/tests)
    var localLensMode by remember { mutableStateOf(LensMode.ADD_NEW) }
    var localSelectedCoffeeId by remember { mutableStateOf<String?>(null) }
    var localRawText by remember { mutableStateOf("") }
    var localParsedResult by remember { mutableStateOf(ParsedLensResult()) }
    var localScannedPhotoUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var localIsProcessingOcr by remember { mutableStateOf(false) }
    var localScanStatusMessage by remember { mutableStateOf<String?>(null) }
    var localScanErrorDetail by remember { mutableStateOf<String?>(null) }

    var isSelectCoffeePickerOpen by remember { mutableStateOf(false) }

    val lensMode = vmLensState?.mode ?: localLensMode
    val selectedCoffeeId = vmLensState?.selectedCoffeeId ?: localSelectedCoffeeId
    val rawText = vmLensState?.rawText ?: localRawText
    val parsedResult = vmLensState?.parsedResult ?: localParsedResult
    val side1State = vmLensState?.side1 ?: LensSideScanState(
        uri = localScannedPhotoUris.getOrNull(0),
        status = when {
            localIsProcessingOcr && localScannedPhotoUris.isNotEmpty() -> LensSideStatus.ANALYZING
            localScannedPhotoUris.isNotEmpty() -> LensSideStatus.DONE
            else -> LensSideStatus.IDLE
        }
    )
    val side2State = vmLensState?.side2 ?: LensSideScanState(
        uri = localScannedPhotoUris.getOrNull(1),
        status = when {
            localIsProcessingOcr && localScannedPhotoUris.size >= 2 -> LensSideStatus.ANALYZING
            localScannedPhotoUris.size >= 2 -> LensSideStatus.DONE
            else -> LensSideStatus.IDLE
        }
    )
    val scanStatusMessage = vmLensState?.scanStatusMessage ?: localScanStatusMessage
    val scanErrorDetail = vmLensState?.scanErrorDetail ?: localScanErrorDetail
    val isAnySideLoaded = side1State.uri != null || side2State.uri != null
    val loadedCount = listOfNotNull(side1State.uri, side2State.uri).size
    val isScanningAny = vmLensState?.isScanningAny ?: localIsProcessingOcr

    fun setMode(mode: LensMode) {
        if (viewModel != null) viewModel.setLensMode(mode) else localLensMode = mode
    }

    fun setSelectedCoffee(id: String?) {
        if (viewModel != null) {
            if (id != null) viewModel.setSelectedLensCoffee(id)
        } else {
            localSelectedCoffeeId = id
        }
    }

    fun updateParsed(transform: (ParsedLensResult) -> ParsedLensResult) {
        if (viewModel != null) viewModel.updateLensParsedResult(transform)
        else localParsedResult = transform(localParsedResult)
    }

    val knownRoasterNames = remember(allCoffees, allRoasters) {
        val fromCoffees = allCoffees.map { it.coffee.roaster }.filter { it.isNotBlank() && !it.equals("Unlabeled", ignoreCase = true) }
        val fromEntities = allRoasters.map { it.name }.filter { it.isNotBlank() && !it.equals("Unlabeled", ignoreCase = true) }
        (fromCoffees + fromEntities).distinct().sorted()
    }

    fun runParse(text: String): ParsedLensResult {
        val preferredOrder = BrewRecipeOrderPrefs.loadPreferredOrder(context)
        return CoffeeLensParser.parse(text, knownRoasterNames, allCoffees, preferredOrder, localCustomModel)
    }

    fun resetScanFields() {
        if (viewModel != null) {
            viewModel.clearAllLensState()
        } else {
            localRawText = ""
            localParsedResult = ParsedLensResult()
            localScanStatusMessage = null
            localScanErrorDetail = null
        }
    }

    val autoMatchedCoffee = remember(parsedResult.name, parsedResult.roaster, allCoffees) {
        allCoffees.firstOrNull { cwr ->
            val nameMatch = parsedResult.name.isNotBlank() && cwr.coffee.name.contains(parsedResult.name, ignoreCase = true)
            val roasterMatch = parsedResult.roaster.isNotBlank() && cwr.coffee.roaster.equals(parsedResult.roaster, ignoreCase = true)
            nameMatch && roasterMatch
        } ?: allCoffees.firstOrNull { cwr ->
            parsedResult.name.isNotBlank() && cwr.coffee.name.contains(parsedResult.name, ignoreCase = true)
        }
    }

    val activeSelectedCoffee = remember(selectedCoffeeId, autoMatchedCoffee, allCoffees) {
        allCoffees.find { it.coffee.id == selectedCoffeeId } ?: autoMatchedCoffee ?: allCoffees.firstOrNull()
    }

    var didPrefillEquipment by remember { mutableStateOf(false) }
    LaunchedEffect(equipmentState.preferredGrinder, equipmentState.preferredMachine) {
        if (!didPrefillEquipment) {
            val needGrinder = parsedResult.grinder.isBlank() && equipmentState.preferredGrinder.isNotBlank()
            val needMachine = parsedResult.machine.isBlank() && equipmentState.preferredMachine.isNotBlank()
            if (needGrinder || needMachine) {
                updateParsed { cur ->
                    cur.copy(
                        grinder = cur.grinder.ifBlank { equipmentState.preferredGrinder },
                        machine = cur.machine.ifBlank { equipmentState.preferredMachine }
                    )
                }
            }
            if (equipmentState.preferredGrinder.isNotBlank() || equipmentState.preferredMachine.isNotBlank()) {
                didPrefillEquipment = true
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { cameraHelper.shutdown() }
    }

    LaunchedEffect(isLiveCameraActive) {
        if (!isLiveCameraActive) {
            isTorchEnabled = false
            cameraHelper.stopCamera()
        }
    }

    val isLabelDataLocked = parsedResult.hasAnyDetectedData()
    LaunchedEffect(isLiveCameraActive, isLabelDataLocked) {
        if (isLiveCameraActive && isLabelDataLocked) {
            cameraHelper.pauseLiveAnalysis()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            localScanErrorDetail = null
            isLiveCameraActive = true
        } else {
            isLiveCameraActive = false
            isTorchEnabled = false
            localScanStatusMessage = null
            localScanErrorDetail = "Camera permission denied. Allow Camera in Settings or upload a label photo below."
            Toast.makeText(context, "Camera permission denied — upload a label photo or enable Camera in Settings", Toast.LENGTH_SHORT).show()
        }
    }

    val coroutineScope = rememberCoroutineScope()
    var localScanJob by remember { mutableStateOf<Job?>(null) }

    fun processUploadedPhotosLocal(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val cappedUris = uris.take(2)
        localScanJob?.cancel()
        localScannedPhotoUris = cappedUris
        localIsProcessingOcr = true
        resetScanFields()
        localScanStatusMessage = "Running OCR & rotation detection…"

        val localHandler = CoroutineExceptionHandler { _, throwable ->
            localScanStatusMessage = null
            localScanErrorDetail = throwable.localizedMessage ?: throwable.javaClass.simpleName
            localIsProcessingOcr = false
        }

        localScanJob = coroutineScope.launch(localHandler) {
            runLocalPhotoScan(
                context = context,
                cameraHelper = cameraHelper,
                uris = cappedUris,
                knownRoasterNames = knownRoasterNames,
                allCoffees = allCoffees,
                onRawText = { localRawText = it },
                onParsed = { localParsedResult = it },
                onStatus = { localScanStatusMessage = it },
                onError = { localScanErrorDetail = it },
                onDone = { localIsProcessingOcr = false }
            )
        }
    }

    fun handlePickedSide1(uri: Uri?) {
        if (uri == null) return
        if (viewModel != null) viewModel.enqueueLensSidePhoto(LensSide.SIDE_1, uri)
        else processUploadedPhotosLocal(if (localScannedPhotoUris.size >= 2) listOf(uri, localScannedPhotoUris[1]) else listOf(uri))
    }

    fun handlePickedSide2(uri: Uri?) {
        if (uri == null) return
        if (viewModel != null) viewModel.enqueueLensSidePhoto(LensSide.SIDE_2, uri)
        else processUploadedPhotosLocal(if (localScannedPhotoUris.isNotEmpty()) listOf(localScannedPhotoUris[0], uri) else listOf(uri))
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(2)) { uris ->
        if (uris.isNotEmpty()) {
            if (viewModel != null) viewModel.enqueueLensPhotos(uris) else processUploadedPhotosLocal(uris)
        }
    }
    val fallbackMultiContentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) {
            if (viewModel != null) viewModel.enqueueLensPhotos(uris) else processUploadedPhotosLocal(uris)
        }
    }
    val fallbackSide1ContentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { handlePickedSide1(it) }
    val fallbackSide2ContentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { handlePickedSide2(it) }
    val side1PickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { handlePickedSide1(it) }
    val side2PickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { handlePickedSide2(it) }

    val onSaveAction = {
        if (lensMode == LensMode.UPDATE_EXISTING) {
            val targetId = selectedCoffeeId ?: activeSelectedCoffee?.coffee?.id
            if (targetId != null) onUpdateExisting(targetId, parsedResult) else handleSaveNew(parsedResult)
        } else {
            handleSaveNew(parsedResult)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        title = { LensDialogTitle() },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                LensModeToggleRow(
                    lensMode = lensMode,
                    onSelectAddNew = { setMode(LensMode.ADD_NEW) },
                    onSelectUpdateExisting = {
                        setMode(LensMode.UPDATE_EXISTING)
                        if (viewModel == null) {
                            val target = if (selectedCoffeeId != null) {
                                allCoffees.find { it.coffee.id == selectedCoffeeId }
                            } else {
                                (autoMatchedCoffee ?: activeSelectedCoffee)?.also { setSelectedCoffee(it.coffee.id) }
                            }
                            target?.let {
                                val overwrite = parsedResult.name.isBlank() && parsedResult.roaster.isBlank()
                                updateParsed { cur -> mergeCoffeeIntoParsedResult(cur, it, overwrite) }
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
                        onOpenPicker = { isSelectCoffeePickerOpen = true },
                        onDismissPicker = { isSelectCoffeePickerOpen = false },
                        onSelectCoffee = { id ->
                            setSelectedCoffee(id)
                            if (viewModel == null) {
                                allCoffees.find { it.coffee.id == id }?.let { chosen ->
                                    updateParsed { cur -> mergeCoffeeIntoParsedResult(cur, chosen, overwriteIdentity = true) }
                                }
                            }
                        }
                    )
                }

                LensExtractionRulesCard(
                    rawText = rawText,
                    parsedResult = parsedResult
                )
                Spacer(modifier = Modifier.height(12.dp))

                LensLiveCameraSection(
                    isLiveCameraActive = isLiveCameraActive,
                    isTorchEnabled = isTorchEnabled,
                    context = context,
                    lifecycleOwner = lifecycleOwner,
                    cameraHelper = cameraHelper,
                    parsedResult = parsedResult,
                    rawText = rawText,
                    onTextRecognized = { text -> if (viewModel == null) localRawText = text },
                    onPageRecognized = { page ->
                        if (viewModel != null) {
                            viewModel.applyLiveCameraPage(page)
                        } else {
                            localRawText = page.text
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
                            localParsedResult = if (preservedUrl != parsed.passportUrl) parsed.copy(passportUrl = preservedUrl) else parsed
                        }
                    },
                    onCameraError = { err ->
                        isLiveCameraActive = false
                        isTorchEnabled = false
                        localScanErrorDetail = "Live camera unavailable: ${err.localizedMessage ?: "No camera found"}. Upload a photo instead."
                    },
                    onToggleTorch = {
                        isTorchEnabled = !isTorchEnabled
                        cameraHelper.toggleTorch(isTorchEnabled)
                    },
                    onSaveToLog = {
                        isLiveCameraActive = false
                        isTorchEnabled = false
                        cameraHelper.stopCamera()
                        onSaveAction()
                    },
                    onStopCameraUi = {
                        isLiveCameraActive = false
                        isTorchEnabled = false
                        cameraHelper.stopCamera()
                    },
                    onToggleCameraClick = {
                        val permission = Manifest.permission.CAMERA
                        if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
                            isLiveCameraActive = !isLiveCameraActive
                            if (!isLiveCameraActive) {
                                isTorchEnabled = false
                                cameraHelper.stopCamera()
                            }
                        } else {
                            try {
                                cameraPermissionLauncher.launch(permission)
                            } catch (_: Throwable) {
                                Toast.makeText(context, "Unable to request camera permission", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))

                LensPhotoUploadSection(
                    isAnySideLoaded = isAnySideLoaded,
                    loadedCount = loadedCount,
                    isScanningAny = isScanningAny,
                    side1State = side1State,
                    side2State = side2State,
                    onPickMultiPhotos = {
                        localScanErrorDetail = null
                        try {
                            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        } catch (t: Throwable) {
                            Log.w("CoffeeLensDialog", "PickMultipleVisualMedia unavailable, trying GetMultipleContents", t)
                            try {
                                fallbackMultiContentLauncher.launch("image/*")
                            } catch (t2: Throwable) {
                                Log.w("CoffeeLensDialog", "GetMultipleContents unavailable, trying single Side 1", t2)
                                try {
                                    fallbackSide1ContentLauncher.launch("image/*")
                                } catch (_: Throwable) {
                                    Toast.makeText(context, "No photo picker available on this device", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    onPickSide1 = {
                        localScanErrorDetail = null
                        try {
                            side1PickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        } catch (t: Throwable) {
                            Log.w("CoffeeLensDialog", "Side 1 PickVisualMedia unavailable", t)
                            try {
                                fallbackSide1ContentLauncher.launch("image/*")
                            } catch (_: Throwable) {
                                Toast.makeText(context, "No photo picker available on this device", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onRetrySide1 = {
                        if (viewModel != null) viewModel.retryLensSide(LensSide.SIDE_1)
                        else if (localScannedPhotoUris.isNotEmpty()) processUploadedPhotosLocal(localScannedPhotoUris)
                    },
                    onClearSide1 = {
                        if (viewModel != null) viewModel.clearLensSide(LensSide.SIDE_1)
                        else localScannedPhotoUris = localScannedPhotoUris.drop(1)
                    },
                    onPickSide2 = {
                        localScanErrorDetail = null
                        try {
                            side2PickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        } catch (t: Throwable) {
                            Log.w("CoffeeLensDialog", "Side 2 PickVisualMedia unavailable", t)
                            try {
                                fallbackSide2ContentLauncher.launch("image/*")
                            } catch (_: Throwable) {
                                Toast.makeText(context, "No photo picker available on this device", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onRetrySide2 = {
                        if (viewModel != null) viewModel.retryLensSide(LensSide.SIDE_2)
                        else if (localScannedPhotoUris.size >= 2) processUploadedPhotosLocal(localScannedPhotoUris)
                    },
                    onClearSide2 = {
                        if (viewModel != null) viewModel.clearLensSide(LensSide.SIDE_2)
                        else if (localScannedPhotoUris.size >= 2) localScannedPhotoUris = listOf(localScannedPhotoUris[0])
                    },
                    onRescanLoaded = {
                        if (viewModel != null) viewModel.rescanLoadedLensPhotos()
                        else processUploadedPhotosLocal(localScannedPhotoUris)
                    },
                    onClearAllPhotos = {
                        if (viewModel != null) viewModel.clearAllLensState()
                        else {
                            localScannedPhotoUris = emptyList()
                            resetScanFields()
                        }
                    }
                )

                LensScanStatusBanner(
                    scanStatusMessage = scanStatusMessage,
                    scanErrorDetail = scanErrorDetail
                )
                Spacer(modifier = Modifier.height(10.dp))

                LensSamplePresetsAndRawTextSection(
                    rawText = rawText,
                    onSelectPresetText = { txt ->
                        if (viewModel != null) viewModel.updateLensRawText(txt)
                        else {
                            resetScanFields()
                            localRawText = txt
                            localParsedResult = runParse(txt)
                        }
                    },
                    onRawTextChanged = { txt ->
                        if (viewModel != null) viewModel.updateLensRawText(txt)
                        else {
                            localRawText = txt
                            localParsedResult = runParse(txt)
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
                    onUpdateParsed = ::updateParsed,
                    onClearAllFields = {
                        if (viewModel == null) localScannedPhotoUris = emptyList()
                        resetScanFields()
                    },
                    onCustomRegionAdded = onCustomRegionAdded ?: if (viewModel != null) { c, r -> viewModel.addCustomRegion(c, r) } else null,
                    rememberedGrinders = equipmentState.rememberedGrinders,
                    rememberedMachines = equipmentState.rememberedMachines,
                    preferredGrinder = equipmentState.preferredGrinder,
                    preferredMachine = equipmentState.preferredMachine,
                    onRemoveRememberedGrinder = { removed ->
                        if (viewModel != null) viewModel.removeRememberedGrinder(removed)
                        else onRemoveRememberedGrinder(removed)
                    },
                    onRemoveRememberedMachine = { removed ->
                        if (viewModel != null) viewModel.removeRememberedMachine(removed)
                        else onRemoveRememberedMachine(removed)
                    },
                    customModelStats = activeModelStats,
                    onTrainCustomLabelModel = { target, sampleLine ->
                        if (viewModel != null) {
                            viewModel.trainCustomLabelModel(target, sampleLine)
                        } else {
                            localModelStats = localCustomModel.trainExample(target, sampleLine)
                            if (localRawText.isNotBlank()) {
                                localParsedResult = runParse(localRawText)
                            }
                        }
                    },
                    onResetCustomLabelModel = {
                        if (viewModel != null) {
                            viewModel.resetCustomLabelModel()
                        } else {
                            localModelStats = localCustomModel.resetTraining()
                            if (localRawText.isNotBlank()) {
                                localParsedResult = runParse(localRawText)
                            }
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
                            updateParsed {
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
        },
        confirmButton = {
            Button(
                onClick = onSaveAction,
                modifier = Modifier.testTag("btn_lens_add_confirm"),
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary)
            ) {
                Text(
                    text = if (lensMode == LensMode.UPDATE_EXISTING) "Update Coffee & Recipe" else "Add as New Coffee",
                    color = CoffeeBackground,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = CoffeeTextSecondary)
            }
        }
    )
}

@Composable
private fun LensDialogTitle() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Default.CameraAlt,
            contentDescription = null,
            tint = CoffeePrimary,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(
                text = "Coffee Lens Scanner",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = CoffeeText
            )
            Text(
                text = "Scan label to add new or update existing coffee",
                fontSize = 11.sp,
                color = CoffeeTextSecondary
            )
        }
    }
}

private fun mergeCoffeeIntoParsedResult(
    current: ParsedLensResult,
    cwr: CoffeeWithRecipes,
    overwriteIdentity: Boolean
): ParsedLensResult {
    val c = cwr.coffee
    val r = cwr.recipes.firstOrNull()
    val country = c.displayCountry
    val zone = c.displayZone
    val alt = if (c.altitude.isNotBlank()) c.altitude else c.displayAltitude
    val fullOrigin = if (country.isNotBlank() && zone.isNotBlank()) {
        "$country · $zone"
    } else {
        country.ifBlank { zone }.ifBlank { c.displayOrigin }
    }
    return current.copy(
        roaster = if (overwriteIdentity) c.roaster.ifBlank { current.roaster } else current.roaster.ifBlank { c.roaster },
        name = if (overwriteIdentity) c.name.ifBlank { current.name } else current.name.ifBlank { c.name },
        originCountry = if (overwriteIdentity) country.ifBlank { current.originCountry } else current.originCountry.ifBlank { country },
        originZone = if (overwriteIdentity) zone.ifBlank { current.originZone } else current.originZone.ifBlank { zone },
        farm = if (overwriteIdentity) c.farm.ifBlank { current.farm } else current.farm.ifBlank { c.farm },
        altitude = if (overwriteIdentity) alt.ifBlank { current.altitude } else current.altitude.ifBlank { alt },
        origin = if (overwriteIdentity) fullOrigin.ifBlank { current.origin } else current.origin.ifBlank { fullOrigin },
        process = if (overwriteIdentity) c.process.ifBlank { current.process } else current.process.ifBlank { c.process },
        variety = if (overwriteIdentity) c.variety.ifBlank { current.variety } else current.variety.ifBlank { c.variety },
        notes = if (overwriteIdentity) c.notes.ifBlank { current.notes } else current.notes.ifBlank { c.notes },
        roastLevel = if (overwriteIdentity) c.roastLevel.ifBlank { current.roastLevel } else current.roastLevel.ifBlank { c.roastLevel },
        dose = current.dose.ifBlank { r?.dose.orEmpty() },
        yieldMl = current.yieldMl.ifBlank { r?.yieldMl.orEmpty() },
        time = current.time.ifBlank { r?.time.orEmpty() },
        grindSetting = current.grindSetting.ifBlank { r?.grindSetting.orEmpty() },
        waterTemp = current.waterTemp.ifBlank { r?.waterTemp.orEmpty() },
        grinder = current.grinder.ifBlank { r?.grinder.orEmpty() },
        grinderType = if (current.grinderType != "Original") current.grinderType else r?.grinderType.orEmpty().ifBlank { "Original" },
        grinderUpgrade = current.grinderUpgrade.ifBlank { r?.grinderUpgrade.orEmpty() },
        machine = current.machine.ifBlank { r?.machine.orEmpty() },
        roast = current.roast.ifBlank { r?.roast.orEmpty() },
        passportUrl = current.passportUrl.ifBlank { c.digitalPassportUrl }
    )
}

private suspend fun runLocalPhotoScan(
    context: Context,
    cameraHelper: CameraHelper,
    uris: List<Uri>,
    knownRoasterNames: List<String>,
    allCoffees: List<CoffeeWithRecipes>,
    onRawText: (String) -> Unit,
    onParsed: (ParsedLensResult) -> Unit,
    onStatus: (String?) -> Unit,
    onError: (String?) -> Unit,
    onDone: () -> Unit
) {
    val pages = mutableListOf<OcrScanPage>()
    val uprightBitmaps = mutableListOf<Bitmap>()
    var foundBarcodeUrl = ""
    var photoDecodeFailureCount = 0
    var reportedScanError: String? = null

    try {
        for ((idx, uri) in uris.withIndex()) {
            try {
                val scanned = cameraHelper.scanPageAndBitmapFromUriAwait(uri)
                if (scanned.errorMessage != null && reportedScanError == null) {
                    reportedScanError = scanned.errorMessage
                }
                if (scanned.uprightBitmap != null) uprightBitmaps.add(scanned.uprightBitmap)
                else photoDecodeFailureCount++
                if (scanned.page.text.isNotBlank() || scanned.page.barcodeUrl.isNotBlank()) {
                    pages.add(scanned.page)
                }
                if (scanned.page.barcodeUrl.isNotBlank() && foundBarcodeUrl.isBlank()) {
                    foundBarcodeUrl = scanned.page.barcodeUrl
                }
            } catch (e: CancellationException) {
                throw e
            } catch (oom: OutOfMemoryError) {
                photoDecodeFailureCount++
                reportedScanError = CameraHelper.PHOTO_SCAN_OOM_ERROR
                Log.e("CoffeeLensDialog", "OutOfMemoryError scanning photo #${idx + 1} ($uri)", oom)
            } catch (t: Throwable) {
                photoDecodeFailureCount++
                Log.e("CoffeeLensDialog", "Exception scanning photo #${idx + 1} ($uri)", t)
            }
        }

        val combinedText = pages.map { it.text.trim() }.filter { it.isNotEmpty() }.joinToString("\n\n")
        onRawText(combinedText)

        val preferredOrder = BrewRecipeOrderPrefs.loadPreferredOrder(context)
        val localModel = CoffeeLabelCustomModel.getInstance(context)
        val offlineParsed = if (pages.isNotEmpty()) {
            CoffeeLensParser.parsePages(
                pages = pages,
                knownRoasters = knownRoasterNames,
                existingCoffees = allCoffees,
                preferredRecipeOrder = preferredOrder,
                customModel = localModel
            ).let { res ->
                if (foundBarcodeUrl.isNotBlank() && res.passportUrl.isBlank()) res.copy(passportUrl = foundBarcodeUrl) else res
            }
        } else {
            ParsedLensResult(rawText = combinedText, passportUrl = foundBarcodeUrl)
        }

        var finalResult = offlineParsed
        if (finalResult.hasAnyDetectedData()) onParsed(finalResult)

        if (uprightBitmaps.isNotEmpty()) {
            onStatus("Analyzing handwriting & label with Gemini Vision…")
            when (val outcome = CoffeeLensGeminiScanner.extractFromImages(uprightBitmaps, knownRoasterNames)) {
                is GeminiVisionOutcome.Success -> {
                    finalResult = CoffeeLensParser.mergeGeminiAndOcr(
                        gemini = outcome.result,
                        ocr = offlineParsed,
                        rawText = combinedText,
                        barcodeUrl = foundBarcodeUrl,
                        preferredRecipeOrder = preferredOrder
                    )
                    onParsed(finalResult)
                    onStatus("Scanned ${uris.size} photo(s) with Gemini Vision + OCR ✓")
                }
                is GeminiVisionOutcome.Failure -> {
                    onParsed(finalResult)
                    if (finalResult.hasAnyDetectedData() || combinedText.isNotBlank()) {
                        onStatus("Offline OCR applied (${outcome.errorMessage})")
                    } else {
                        onStatus(null)
                        onError("No text detected. ${outcome.errorMessage}")
                    }
                }
            }
        } else if (finalResult.hasAnyDetectedData()) {
            onParsed(finalResult)
            onStatus("Offline OCR applied ✓")
        } else if (reportedScanError != null) {
            onStatus(null)
            onError(reportedScanError)
        } else if (photoDecodeFailureCount == uris.size) {
            onStatus(null)
            onError(CameraHelper.PHOTO_SCAN_OOM_ERROR)
        } else {
            onStatus(null)
            onError("OCR returned empty text for selected photo(s).")
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: OutOfMemoryError) {
        onStatus(null)
        onError(CameraHelper.PHOTO_SCAN_OOM_ERROR)
    } catch (t: Throwable) {
        onStatus(null)
        onError(t.localizedMessage ?: t.javaClass.simpleName)
    } finally {
        uprightBitmaps.forEach { bmp ->
            try {
                if (!bmp.isRecycled) bmp.recycle()
            } catch (_: Throwable) {}
        }
        uprightBitmaps.clear()
        onDone()
    }
}

@Composable
fun SamplePresetChip(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .background(color = CoffeeBackground, shape = RoundedCornerShape(999.dp))
            .border(width = 1.dp, color = CoffeeBorder, shape = RoundedCornerShape(999.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            color = CoffeePrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
