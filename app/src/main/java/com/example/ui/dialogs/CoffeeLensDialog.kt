package com.example.ui.dialogs

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.equipment.EquipmentMemoryState
import com.example.data.lens.BrewRecipeOrderPrefs
import com.example.data.lens.CoffeeLabelCustomModel
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.ParsedLensResult
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.CoffeeViewModel
import com.example.ui.LensSideScanState
import com.example.ui.LensSideStatus
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeTextSecondary
import com.example.util.CameraHelper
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
    onCustomRegionDeleted: ((country: String, region: String) -> Unit)? = null,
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
    var localTrainedExamples by remember { mutableStateOf(localCustomModel.getTrainedExamples()) }
    val vmCustomModelStats = viewModel?.customModelStats?.collectAsStateWithLifecycle()?.value
    val vmTrainedExamples = viewModel?.trainedLabelExamples?.collectAsStateWithLifecycle()?.value
    val activeModelStats = vmCustomModelStats ?: localModelStats
    val activeTrainedExamples = vmTrainedExamples ?: localTrainedExamples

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

    var localLensMode by remember { mutableStateOf(LensMode.ADD_NEW) }
    var localSelectedCoffeeId by remember { mutableStateOf<String?>(null) }
    var localRawText by remember { mutableStateOf("") }
    var localScannedResult by remember { mutableStateOf<ParsedLensResult?>(null) }
    var localParsedResult by remember { mutableStateOf(ParsedLensResult()) }
    var localScannedPhotoUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var localIsProcessingOcr by remember { mutableStateOf(false) }
    var localScanStatusMessage by remember { mutableStateOf<String?>(null) }
    var localScanErrorDetail by remember { mutableStateOf<String?>(null) }
    var isSelectCoffeePickerOpen by remember { mutableStateOf(false) }

    val lensMode = vmLensState?.mode ?: localLensMode
    val selectedCoffeeId = vmLensState?.selectedCoffeeId ?: localSelectedCoffeeId
    val rawText = vmLensState?.rawText ?: localRawText
    val scannedResult = vmLensState?.scannedResult ?: localScannedResult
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
            localScannedResult = null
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

    DisposableEffect(Unit) { onDispose { cameraHelper.shutdown() } }

    LaunchedEffect(isLiveCameraActive) {
        if (!isLiveCameraActive) {
            isTorchEnabled = false
            cameraHelper.stopCamera()
        }
    }

    val isLabelDataLocked = rawText.isNotBlank() || scannedResult?.hasAnyDetectedData() == true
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
                onParsed = {
                    localScannedResult = it
                    localParsedResult = it
                },
                onStatus = { localScanStatusMessage = it },
                onError = { localScanErrorDetail = it },
                onDone = { localIsProcessingOcr = false }
            )
        }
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
    val fallbackSingleContentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            if (viewModel != null) viewModel.enqueueLensPhotos(listOf(uri)) else processUploadedPhotosLocal(listOf(uri))
        }
    }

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
            CoffeeLensDialogBody(
                lensMode = lensMode,
                allCoffees = allCoffees,
                selectedCoffeeId = selectedCoffeeId,
                activeSelectedCoffee = activeSelectedCoffee,
                autoMatchedCoffee = autoMatchedCoffee,
                isSelectCoffeePickerOpen = isSelectCoffeePickerOpen,
                onOpenPicker = { isSelectCoffeePickerOpen = true },
                onDismissPicker = { isSelectCoffeePickerOpen = false },
                rawText = rawText,
                scannedResult = scannedResult,
                parsedResult = parsedResult,
                knownRoasterNames = knownRoasterNames,
                isLiveCameraActive = isLiveCameraActive,
                isTorchEnabled = isTorchEnabled,
                lifecycleOwner = lifecycleOwner,
                cameraHelper = cameraHelper,
                isAnySideLoaded = isAnySideLoaded,
                loadedCount = loadedCount,
                isScanningAny = isScanningAny,
                hasFailedScan = side1State.status == LensSideStatus.FAILED || side2State.status == LensSideStatus.FAILED,
                scanStatusMessage = scanStatusMessage,
                scanErrorDetail = scanErrorDetail,
                equipmentState = equipmentState,
                activeModelStats = activeModelStats,
                activeTrainedExamples = activeTrainedExamples,
                viewModel = viewModel,
                localCustomModel = localCustomModel,
                onSetMode = ::setMode,
                onSetSelectedCoffee = ::setSelectedCoffee,
                onUpdateParsed = ::updateParsed,
                onLocalRawText = { localRawText = it },
                onLocalParsedResult = { parsed ->
                    localScannedResult = parsed
                    localParsedResult = parsed
                },
                onLocalScanError = { localScanErrorDetail = it },
                onLocalModelUpdated = {
                    localModelStats = localCustomModel.getStats()
                    localTrainedExamples = localCustomModel.getTrainedExamples()
                    if (localRawText.isNotBlank()) {
                        val reparsed = runParse(localRawText)
                        localScannedResult = reparsed
                        localParsedResult = reparsed
                    }
                },
                onResetLocalPhotosAndFields = {
                    localScannedPhotoUris = emptyList()
                    resetScanFields()
                },
                onResetFieldsOnly = { resetScanFields() },
                onRunParse = ::runParse,
                onToggleTorch = {
                    isTorchEnabled = !isTorchEnabled
                    cameraHelper.toggleTorch(isTorchEnabled)
                },
                onStopCamera = {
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
                },
                onPickMultiPhotos = {
                    localScanErrorDetail = null
                    try {
                        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    } catch (t: Throwable) {
                        Log.w("CoffeeLensDialog", "PickMultipleVisualMedia unavailable, trying GetMultipleContents", t)
                        try {
                            fallbackMultiContentLauncher.launch("image/*")
                        } catch (t2: Throwable) {
                            Log.w("CoffeeLensDialog", "GetMultipleContents unavailable, trying single GetContent", t2)
                            try {
                                fallbackSingleContentLauncher.launch("image/*")
                            } catch (_: Throwable) {
                                Toast.makeText(context, "No photo picker available on this device", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                },
                onRescanLoaded = {
                    if (viewModel != null) viewModel.rescanLoadedLensPhotos()
                    else processUploadedPhotosLocal(localScannedPhotoUris)
                },
                onSaveAction = onSaveAction,
                onCustomRegionAdded = onCustomRegionAdded,
                onCustomRegionDeleted = onCustomRegionDeleted,
                onRemoveRememberedGrinder = onRemoveRememberedGrinder,
                onRemoveRememberedMachine = onRemoveRememberedMachine
            )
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
