package com.example.ui.dialogs

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.lens.BrewRecipeOrderPrefs
import com.example.data.lens.CoffeeLensGeminiScanner
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.GeminiVisionOutcome
import com.example.data.lens.OcrScanPage
import com.example.data.lens.ParsedLensResult
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.CoffeeViewModel
import com.example.ui.LensSide
import com.example.ui.LensSideScanState
import com.example.ui.LensSideStatus
import com.example.ui.components.CameraScannerOverlay
import com.example.ui.components.CountryDropdownField
import com.example.ui.components.ROAST_PROFILE_OPTIONS
import com.example.ui.components.RegionDropdownField
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeDanger
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSuccess
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.origin.CoffeeCountries
import com.example.data.variety.CoffeeVarietyManager
import com.example.util.CameraHelper
import com.example.util.TempDisplayUnit
import com.example.util.TempUnitHelper
import kotlinx.coroutines.CancellationException

import com.example.data.local.entity.RoasterEntity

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
    onCustomRegionAdded: ((country: String, region: String) -> Unit)? = null
) {
    val handleSaveNew = onSave ?: onSaveNew
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val cameraHelper = remember { CameraHelper(context) }
    var isLiveCameraActive by remember { mutableStateOf(false) }
    var isTorchEnabled by remember { mutableStateOf(false) }

    val vmLensState = viewModel?.lensState?.collectAsStateWithLifecycle()?.value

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
        if (viewModel != null) {
            viewModel.updateLensParsedResult(transform)
        } else {
            localParsedResult = transform(localParsedResult)
        }
    }

    val knownRoasterNames = remember(allCoffees, allRoasters) {
        val fromCoffees = allCoffees.map { it.coffee.roaster }.filter { it.isNotBlank() && !it.equals("Unlabeled", ignoreCase = true) }
        val fromEntities = allRoasters.map { it.name }.filter { it.isNotBlank() && !it.equals("Unlabeled", ignoreCase = true) }
        (fromCoffees + fromEntities).distinct().sorted()
    }

    fun runParse(text: String): ParsedLensResult {
        val preferredOrder = BrewRecipeOrderPrefs.loadPreferredOrder(context)
        return CoffeeLensParser.parse(text, knownRoasterNames, allCoffees, preferredOrder)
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

    fun applyCoffeeToDetectedFields(cwr: CoffeeWithRecipes, overwriteIdentity: Boolean) {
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

        updateParsed { current ->
            current.copy(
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
    }

    // Auto-detect matching coffee in library if present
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

    DisposableEffect(Unit) {
        onDispose {
            cameraHelper.shutdown()
        }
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

    // Permission launcher for CameraX live scanning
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
            val pages = mutableListOf<OcrScanPage>()
            val uprightBitmaps = mutableListOf<android.graphics.Bitmap>()
            var foundBarcodeUrl = ""
            var photoDecodeFailureCount = 0
            var reportedScanError: String? = null

            try {
                for ((idx, uri) in cappedUris.withIndex()) {
                    try {
                        val scanned = cameraHelper.scanPageAndBitmapFromUriAwait(uri)
                        if (scanned.errorMessage != null && reportedScanError == null) {
                            reportedScanError = scanned.errorMessage
                        }
                        if (scanned.uprightBitmap != null) {
                            uprightBitmaps.add(scanned.uprightBitmap)
                        } else {
                            photoDecodeFailureCount++
                        }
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
                localRawText = combinedText

                val preferredOrder = BrewRecipeOrderPrefs.loadPreferredOrder(context)
                val offlineParsed = if (pages.isNotEmpty()) {
                    CoffeeLensParser.parsePages(
                        pages = pages,
                        knownRoasters = knownRoasterNames,
                        existingCoffees = allCoffees,
                        preferredRecipeOrder = preferredOrder
                    ).let { res ->
                        if (foundBarcodeUrl.isNotBlank() && res.passportUrl.isBlank()) {
                            res.copy(passportUrl = foundBarcodeUrl)
                        } else res
                    }
                } else {
                    ParsedLensResult(rawText = combinedText, passportUrl = foundBarcodeUrl)
                }

                var finalResult = offlineParsed
                if (finalResult.hasAnyDetectedData()) {
                    localParsedResult = finalResult
                }

                if (uprightBitmaps.isNotEmpty()) {
                    localScanStatusMessage = "Analyzing handwriting & label with Gemini Vision…"
                    when (val outcome = CoffeeLensGeminiScanner.extractFromImages(uprightBitmaps, knownRoasterNames)) {
                        is GeminiVisionOutcome.Success -> {
                            finalResult = CoffeeLensParser.mergeGeminiAndOcr(
                                gemini = outcome.result,
                                ocr = offlineParsed,
                                rawText = combinedText,
                                barcodeUrl = foundBarcodeUrl,
                                preferredRecipeOrder = preferredOrder
                            )
                            localParsedResult = finalResult
                            localScanStatusMessage = "Scanned ${cappedUris.size} photo(s) with Gemini Vision + OCR ✓"
                        }
                        is GeminiVisionOutcome.Failure -> {
                            localParsedResult = finalResult
                            if (finalResult.hasAnyDetectedData() || combinedText.isNotBlank()) {
                                localScanStatusMessage = "Offline OCR applied (${outcome.errorMessage})"
                            } else {
                                localScanStatusMessage = null
                                localScanErrorDetail = "No text detected. ${outcome.errorMessage}"
                            }
                        }
                    }
                } else if (finalResult.hasAnyDetectedData()) {
                    localParsedResult = finalResult
                    localScanStatusMessage = "Offline OCR applied ✓"
                } else if (reportedScanError != null) {
                    localScanStatusMessage = null
                    localScanErrorDetail = reportedScanError
                } else if (photoDecodeFailureCount == cappedUris.size) {
                    localScanStatusMessage = null
                    localScanErrorDetail = CameraHelper.PHOTO_SCAN_OOM_ERROR
                } else {
                    localScanStatusMessage = null
                    localScanErrorDetail = "OCR returned empty text for selected photo(s)."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (oom: OutOfMemoryError) {
                localScanStatusMessage = null
                localScanErrorDetail = CameraHelper.PHOTO_SCAN_OOM_ERROR
            } catch (t: Throwable) {
                localScanStatusMessage = null
                localScanErrorDetail = t.localizedMessage ?: t.javaClass.simpleName
            } finally {
                uprightBitmaps.forEach { bmp ->
                    try {
                        if (!bmp.isRecycled) bmp.recycle()
                    } catch (_: Throwable) {}
                }
                uprightBitmaps.clear()
                localIsProcessingOcr = false
            }
        }
    }

    fun handlePickedSide1(uri: Uri?) {
        if (uri != null) {
            if (viewModel != null) {
                viewModel.enqueueLensSidePhoto(LensSide.SIDE_1, uri)
            } else {
                val next = if (localScannedPhotoUris.size >= 2) {
                    listOf(uri, localScannedPhotoUris[1])
                } else {
                    listOf(uri)
                }
                processUploadedPhotosLocal(next)
            }
        }
    }

    fun handlePickedSide2(uri: Uri?) {
        if (uri != null) {
            if (viewModel != null) {
                viewModel.enqueueLensSidePhoto(LensSide.SIDE_2, uri)
            } else {
                val next = if (localScannedPhotoUris.isNotEmpty()) {
                    listOf(localScannedPhotoUris[0], uri)
                } else {
                    listOf(uri)
                }
                processUploadedPhotosLocal(next)
            }
        }
    }

    // Unified photo picker for 1 or 2 label photos at once
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(2)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            if (viewModel != null) {
                viewModel.enqueueLensPhotos(uris)
            } else {
                processUploadedPhotosLocal(uris)
            }
        }
    }

    // Fallback GetMultipleContents / GetContent when Photo Picker isn't available on minimal emulators
    val fallbackMultiContentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            if (viewModel != null) {
                viewModel.enqueueLensPhotos(uris)
            } else {
                processUploadedPhotosLocal(uris)
            }
        }
    }

    val fallbackSide1ContentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? -> handlePickedSide1(uri) }

    val fallbackSide2ContentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? -> handlePickedSide2(uri) }

    // Individual Side 1 (Front) and Side 2 (Back) single-photo pickers (non-blocking)
    val side1PickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? -> handlePickedSide1(uri) }

    val side2PickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? -> handlePickedSide2(uri) }

    fun launchMultiPhotoPickerSafely() {
        localScanErrorDetail = null
        try {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        } catch (t: Throwable) {
            Log.w("CoffeeLensDialog", "PickMultipleVisualMedia unavailable, trying GetMultipleContents", t)
            try {
                fallbackMultiContentLauncher.launch("image/*")
            } catch (t2: Throwable) {
                Log.w("CoffeeLensDialog", "GetMultipleContents unavailable, trying single Side 1", t2)
                try {
                    fallbackSide1ContentLauncher.launch("image/*")
                } catch (t3: Throwable) {
                    Toast.makeText(context, "No photo picker available on this device", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun launchSide1PickerSafely() {
        localScanErrorDetail = null
        try {
            side1PickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        } catch (t: Throwable) {
            Log.w("CoffeeLensDialog", "Side 1 PickVisualMedia unavailable, falling back to GetContent", t)
            try {
                fallbackSide1ContentLauncher.launch("image/*")
            } catch (t2: Throwable) {
                Toast.makeText(context, "No photo picker available on this device", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun launchSide2PickerSafely() {
        localScanErrorDetail = null
        try {
            side2PickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        } catch (t: Throwable) {
            Log.w("CoffeeLensDialog", "Side 2 PickVisualMedia unavailable, falling back to GetContent", t)
            try {
                fallbackSide2ContentLauncher.launch("image/*")
            } catch (t2: Throwable) {
                Toast.makeText(context, "No photo picker available on this device", Toast.LENGTH_SHORT).show()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        title = {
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
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Mode Toggle: Add New vs Update Existing
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CoffeeSurfaceVariant, RoundedCornerShape(8.dp))
                        .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                if (lensMode == LensMode.ADD_NEW) CoffeePrimary else Color.Transparent,
                                RoundedCornerShape(6.dp)
                            )
                            .clickable { setMode(LensMode.ADD_NEW) }
                            .padding(vertical = 8.dp)
                            .testTag("tab_lens_add_new"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+ Add New",
                            color = if (lensMode == LensMode.ADD_NEW) CoffeeBackground else CoffeeText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                if (lensMode == LensMode.UPDATE_EXISTING) CoffeePrimary else Color.Transparent,
                                RoundedCornerShape(6.dp)
                            )
                            .clickable {
                                setMode(LensMode.UPDATE_EXISTING)
                                if (viewModel == null) {
                                    val target = if (selectedCoffeeId != null) {
                                        allCoffees.find { it.coffee.id == selectedCoffeeId }
                                    } else {
                                        (autoMatchedCoffee ?: activeSelectedCoffee)?.also {
                                            setSelectedCoffee(it.coffee.id)
                                        }
                                    }
                                    target?.let {
                                        applyCoffeeToDetectedFields(
                                            it,
                                            overwriteIdentity = parsedResult.name.isBlank() && parsedResult.roaster.isBlank()
                                        )
                                    }
                                }
                            }
                            .padding(vertical = 8.dp)
                            .testTag("tab_lens_update_existing"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "↻ Update Existing",
                            color = if (lensMode == LensMode.UPDATE_EXISTING) CoffeeBackground else CoffeeText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // If Update Existing is selected, show existing coffee picker & recipe rule explanation
                if (lensMode == LensMode.UPDATE_EXISTING) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Text(
                                text = "SELECT COFFEE TO UPDATE",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeePrimary,
                                letterSpacing = 0.5.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(CoffeeBackground, RoundedCornerShape(8.dp))
                                    .border(1.dp, CoffeePrimary, RoundedCornerShape(8.dp))
                                    .clickable { isSelectCoffeePickerOpen = true }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("dropdown_select_coffee_to_update"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = activeSelectedCoffee?.let { "${it.coffee.roaster} - ${it.coffee.name}" } ?: "Select coffee to update…",
                                        color = CoffeeText,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = activeSelectedCoffee?.let {
                                            "Current: ${it.coffee.displayOrigin.ifBlank { "No origin" }} · ${it.recipes.size} existing recipe(s)"
                                        } ?: "Tap to search and select from ${allCoffees.size} coffees",
                                        color = if (activeSelectedCoffee != null) CoffeeTextSecondary else CoffeePrimary,
                                        fontSize = 11.sp,
                                        maxLines = 1
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .background(CoffeePrimary.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = "Search coffees",
                                        tint = CoffeePrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Search", fontSize = 11.sp, color = CoffeePrimary, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    if (isSelectCoffeePickerOpen) {
                        SelectCoffeeToUpdateDialog(
                            allCoffees = allCoffees,
                            selectedCoffeeId = selectedCoffeeId ?: activeSelectedCoffee?.coffee?.id,
                            onSelectCoffee = { id ->
                                setSelectedCoffee(id)
                                if (viewModel == null) {
                                    allCoffees.find { it.coffee.id == id }?.let { chosen ->
                                        applyCoffeeToDetectedFields(chosen, overwriteIdentity = true)
                                    }
                                }
                            },
                            onDismiss = { isSelectCoffeePickerOpen = false }
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Recipe Rule Explanation Notice
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CoffeeBackground, RoundedCornerShape(8.dp))
                            .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = CoffeePrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Recipe Rule: If scanned parameters (grams, yield, time, grind) match an existing recipe for this coffee, the recipe is not updated. If parameters are different, a new recipe will be posted in this coffee container.",
                                fontSize = 11.sp,
                                color = CoffeeTextSecondary,
                                lineHeight = 15.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Rule Explanation Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(color = CoffeeSurfaceVariant, shape = RoundedCornerShape(8.dp))
                        .border(width = 1.dp, color = CoffeeBorder, shape = RoundedCornerShape(8.dp))
                        .padding(10.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = CoffeePrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Active Label Extraction Rules",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeePrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("• 17 – 20: Grams (Dose)", fontSize = 11.sp, color = CoffeeTextSecondary)
                        Text("• 35 – 40: Milliliters (Yield)", fontSize = 11.sp, color = CoffeeTextSecondary)
                        Text("• 22 – 40: Seconds (Brew time)", fontSize = 11.sp, color = CoffeeTextSecondary)
                        Text("• 0.1 – 30.0: Grind settings (Standard / Upgraded)", fontSize = 11.sp, color = CoffeeTextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Live CameraX Scanner Viewfinder with Interactive Overlay
                AnimatedVisibility(visible = isLiveCameraActive) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(350.dp)
                            .background(Color.Black, RoundedCornerShape(14.dp))
                            .border(1.dp, CoffeePrimary, RoundedCornerShape(14.dp))
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                PreviewView(ctx).apply {
                                    // TextureView (COMPATIBLE) avoids SurfaceView window/Z-order crashes inside Compose Dialogs
                                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                }.also { previewView ->
                                    try {
                                        cameraHelper.startCamera(
                                            lifecycleOwner = lifecycleOwner,
                                            previewView = previewView,
                                            onTextRecognized = { text ->
                                                if (viewModel == null) localRawText = text
                                            },
                                            onError = { err ->
                                                Log.e("CoffeeLens", "Camera error", err)
                                                isLiveCameraActive = false
                                                isTorchEnabled = false
                                                localScanErrorDetail = "Live camera unavailable: ${err.localizedMessage ?: "No camera found"}. Upload a photo instead."
                                                Toast.makeText(
                                                    context,
                                                    "Live camera unavailable — upload label photo(s) instead",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            },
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
                                                        preferredRecipeOrder = preferredOrder
                                                    )
                                                    val preservedUrl = parsed.passportUrl.ifBlank {
                                                        CoffeeLensParser.normalizeValidHttpUrl(page.barcodeUrl)
                                                            .ifBlank { parsedResult.passportUrl }
                                                    }
                                                    localParsedResult = if (preservedUrl != parsed.passportUrl) {
                                                        parsed.copy(passportUrl = preservedUrl)
                                                    } else {
                                                        parsed
                                                    }
                                                }
                                            }
                                        )
                                    } catch (t: Throwable) {
                                        Log.e("CoffeeLens", "PreviewView / Camera init failed", t)
                                        isLiveCameraActive = false
                                        localScanErrorDetail = "Camera failed to start: ${t.localizedMessage ?: "Unavailable"}"
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        CameraScannerOverlay(
                            parsedResult = parsedResult,
                            isTorchEnabled = isTorchEnabled,
                            onToggleTorch = {
                                isTorchEnabled = !isTorchEnabled
                                cameraHelper.toggleTorch(isTorchEnabled)
                            },
                            onSaveToLog = {
                                isLiveCameraActive = false
                                isTorchEnabled = false
                                cameraHelper.stopCamera()
                                if (lensMode == LensMode.UPDATE_EXISTING) {
                                    val targetId = selectedCoffeeId ?: activeSelectedCoffee?.coffee?.id
                                    if (targetId != null) {
                                        onUpdateExisting(targetId, parsedResult)
                                    } else {
                                        handleSaveNew(parsedResult)
                                    }
                                } else {
                                    handleSaveNew(parsedResult)
                                }
                            },
                            onOpenDetails = {
                                isLiveCameraActive = false
                                isTorchEnabled = false
                                cameraHelper.stopCamera()
                            },
                            onCloseCamera = {
                                isLiveCameraActive = false
                                isTorchEnabled = false
                                cameraHelper.stopCamera()
                            },
                            rawOcrText = rawText,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                if (isLiveCameraActive) {
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Live Camera Scan Button (full width, Batch Upload removed)
                Button(
                    onClick = {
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
                            } catch (t: Throwable) {
                                Toast.makeText(context, "Unable to request camera permission", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("btn_lens_live_camera"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isLiveCameraActive) CoffeeSurfaceVariant else CoffeePrimary
                    )
                ) {
                    Icon(
                        Icons.Default.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (isLiveCameraActive) CoffeePrimary else CoffeeBackground
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isLiveCameraActive) "Stop Camera" else "Live Camera Scan",
                        color = if (isLiveCameraActive) CoffeePrimary else CoffeeBackground,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Photo Upload Card (ALWAYS clickable — never disables Side 1 or Side 2 during background scan)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (isAnySideLoaded) CoffeePrimary.copy(alpha = 0.12f) else CoffeeSurfaceVariant,
                            RoundedCornerShape(10.dp)
                        )
                        .border(
                            1.dp,
                            if (isAnySideLoaded) CoffeePrimary else CoffeeBorder,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { launchMultiPhotoPickerSafely() }
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                        .testTag("btn_lens_pick_photos")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .background(
                                        if (isAnySideLoaded) CoffeePrimary else CoffeeBackground,
                                        RoundedCornerShape(8.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isScanningAny) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = CoffeePrimary
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isAnySideLoaded) Icons.Default.Check else Icons.Default.PhotoLibrary,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = if (isAnySideLoaded) CoffeeBackground else CoffeePrimary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = when {
                                        isScanningAny -> "Background scanning (${loadedCount.coerceAtLeast(1)} side)…"
                                        loadedCount == 1 -> "1 Bag Side Loaded (OCR Ready)"
                                        loadedCount >= 2 -> "2 Bag Sides Loaded (OCR Ready)"
                                        else -> "Upload Label Photo(s)"
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isAnySideLoaded) CoffeePrimary else CoffeeText
                                )
                                Text(
                                    text = if (isAnySideLoaded) {
                                        "Pick Side 1 or Side 2 anytime • Survives rotation"
                                    } else {
                                        "Select 1 photo (full info) or 2 photos (both sides)"
                                    },
                                    fontSize = 11.sp,
                                    color = CoffeeTextMuted
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .background(CoffeeBackground.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                .border(1.dp, CoffeeBorder, RoundedCornerShape(6.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = if (isAnySideLoaded) "Change" else "Browse",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isAnySideLoaded) CoffeePrimary else CoffeeTextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Quick Side 1 (Front) / Side 2 (Back) pickers — ALWAYS enabled & non-blocking
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SidePickerCard(
                        sideLabel = "Side 1 (Front)",
                        sideState = side1State,
                        buttonTestTag = "btn_lens_pick_side1",
                        retryTestTag = "btn_retry_side1",
                        clearTestTag = "btn_clear_side1",
                        onPick = { launchSide1PickerSafely() },
                        onRetry = {
                            if (viewModel != null) viewModel.retryLensSide(LensSide.SIDE_1)
                            else if (localScannedPhotoUris.isNotEmpty()) processUploadedPhotosLocal(localScannedPhotoUris)
                        },
                        onClear = {
                            if (viewModel != null) viewModel.clearLensSide(LensSide.SIDE_1)
                            else localScannedPhotoUris = localScannedPhotoUris.drop(1)
                        },
                        modifier = Modifier.weight(1f)
                    )

                    SidePickerCard(
                        sideLabel = "Side 2 (Back)",
                        sideState = side2State,
                        buttonTestTag = "btn_lens_pick_side2",
                        retryTestTag = "btn_retry_side2",
                        clearTestTag = "btn_clear_side2",
                        onPick = { launchSide2PickerSafely() },
                        onRetry = {
                            if (viewModel != null) viewModel.retryLensSide(LensSide.SIDE_2)
                            else if (localScannedPhotoUris.size >= 2) processUploadedPhotosLocal(localScannedPhotoUris)
                        },
                        onClear = {
                            if (viewModel != null) viewModel.clearLensSide(LensSide.SIDE_2)
                            else if (localScannedPhotoUris.size >= 2) localScannedPhotoUris = listOf(localScannedPhotoUris[0])
                        },
                        modifier = Modifier.weight(1f)
                    )

                    if (isAnySideLoaded) {
                        Box(
                            modifier = Modifier
                                .background(CoffeePrimary, RoundedCornerShape(8.dp))
                                .clickable {
                                    if (viewModel != null) viewModel.rescanLoadedLensPhotos()
                                    else processUploadedPhotosLocal(localScannedPhotoUris)
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                                .testTag("btn_lens_rescan"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = "Re-scan loaded photos",
                                tint = CoffeeBackground,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .background(CoffeeSurfaceVariant, RoundedCornerShape(8.dp))
                                .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                                .clickable {
                                    if (viewModel != null) viewModel.clearAllLensState()
                                    else {
                                        localScannedPhotoUris = emptyList()
                                        resetScanFields()
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp)
                                .testTag("btn_lens_clear_photos"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Clear photos",
                                tint = CoffeeTextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                if (scanStatusMessage != null || scanErrorDetail != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    val isErr = scanErrorDetail != null
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isErr) CoffeeDanger.copy(alpha = 0.12f) else CoffeePrimary.copy(alpha = 0.12f),
                                RoundedCornerShape(8.dp)
                            )
                            .border(
                                1.dp,
                                if (isErr) CoffeeDanger else CoffeePrimary.copy(alpha = 0.6f),
                                RoundedCornerShape(8.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                            .testTag("lens_scan_status_banner")
                    ) {
                        Text(
                            text = scanErrorDetail ?: scanStatusMessage.orEmpty(),
                            fontSize = 11.sp,
                            color = if (isErr) CoffeeDanger else CoffeePrimary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Sample Label Presets carousel
                Text(
                    text = "SAMPLE LABEL PRESETS",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeTextMuted,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SamplePresetChip("Guido Kenya (18.2g, 40ml, 27s, 1.2)") {
                        val txt = "Guido Coffee Roasters\nKenya Kagumo\nOrigin: Kenya · Kirinyaga 1600–1800m\nProcess: Washed · Variety: SL28, SL34\nNotes: Almond, blackberry, pomegranate\nDose: 18.2g Yield: 40ml Time: 27s Grind: 1.2"
                        if (viewModel != null) viewModel.updateLensRawText(txt)
                        else { resetScanFields(); localRawText = txt; localParsedResult = runParse(txt) }
                    }
                    SamplePresetChip("Mabo Condor (18.2g, 40ml, 35s, 1.1)") {
                        val txt = "Mabo Condor Project\nColombia · Tolima/Huila 1700m\nProcess: Washed\nVariety: Caturra, Castillo\nNotes: Vanilla, caramel, orange, mandarin\n18.2g, 40ml, 35s, grind 1.1"
                        if (viewModel != null) viewModel.updateLensRawText(txt)
                        else { resetScanFields(); localRawText = txt; localParsedResult = runParse(txt) }
                    }
                    SamplePresetChip("Upgraded Diego (18.2g, 6.5 SSP burrs)") {
                        val txt = "Guido Diego Bermudez\nColombia Cauca 1800m\nProcess: Thermal Shock\nVariety: Castillo\nNotes: Raspberry, grenadine\nUpgraded SSP burrs\n18.2g, 40ml, 6.5 grind"
                        if (viewModel != null) viewModel.updateLensRawText(txt)
                        else { resetScanFields(); localRawText = txt; localParsedResult = runParse(txt) }
                    }
                    SamplePresetChip("Arusha Rwanda (18.2g, 23s, 6 grind)") {
                        val txt = "Arusha Roastery\nRwanda Musozi 1900m\nNatural\nVariety: Red Bourbon\nStrawberry, pomelo\n18.2g, 40ml, 23s, 6 grind"
                        if (viewModel != null) viewModel.updateLensRawText(txt)
                        else { resetScanFields(); localRawText = txt; localParsedResult = runParse(txt) }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Raw Label Text input / editor
                Text(
                    text = "SCANNED LABEL TEXT",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeTextMuted,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = rawText,
                    onValueChange = {
                        if (viewModel != null) {
                            viewModel.updateLensRawText(it)
                        } else {
                            localRawText = it
                            localParsedResult = runParse(it)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("input_lens_text"),
                    minLines = 3,
                    maxLines = 5,
                    colors = coffeeTextFieldColors()
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Detected Fields Card Header + Clear Fields action
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DETECTED COFFEE & RECIPE",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary,
                        letterSpacing = 0.5.sp
                    )
                    if (rawText.isNotBlank() || parsedResult.hasAnyDetectedData()) {
                        Text(
                            text = "Clear All",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CoffeeTextSecondary,
                            modifier = Modifier
                                .clickable {
                                    if (viewModel == null) localScannedPhotoUris = emptyList()
                                    resetScanFields()
                                }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .testTag("btn_lens_clear_fields")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))

                // Roaster & Coffee Name
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ROASTER", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.roaster,
                            onValueChange = { v -> updateParsed { it.copy(roaster = v) } },
                            placeholder = { Text("e.g. Guido", color = CoffeeTextMuted) },
                            singleLine = true,
                            colors = coffeeTextFieldColors(),
                            modifier = Modifier.testTag("input_lens_roaster")
                        )
                    }
                    Column(modifier = Modifier.weight(1.5f)) {
                        Text("NAME", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.name,
                            onValueChange = { v -> updateParsed { it.copy(name = v) } },
                            placeholder = { Text("e.g. Coffee name", color = CoffeeTextMuted) },
                            singleLine = true,
                            colors = coffeeTextFieldColors(),
                            modifier = Modifier.testTag("input_lens_name")
                        )
                    }
                }

                // Task 6: Roaster from logo hint + quick picker from known roasters when roaster is not found in text
                if (parsedResult.roaster.isBlank() && (rawText.isNotBlank() || isAnySideLoaded || parsedResult.hasAnyDetectedData())) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CoffeePrimary.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                            .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                            .padding(8.dp)
                            .testTag("hint_roaster_not_found")
                    ) {
                        Text(
                            text = if (knownRoasterNames.isNotEmpty()) {
                                "Roaster not found on label — pick from your roasters or type above:"
                            } else {
                                "Roaster not found on label — type roaster name above"
                            },
                            fontSize = 10.sp,
                            color = CoffeePrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (knownRoasterNames.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                knownRoasterNames.forEach { roasterOption ->
                                    SamplePresetChip(roasterOption) {
                                        updateParsed { it.copy(roaster = roasterOption) }
                                    }
                                }
                            }
                        }
                    }
                }

                // Autocomplete Suggestion Chips for Roaster when typing partial name
                val roasterSuggestions = remember(parsedResult.roaster, knownRoasterNames) {
                    if (parsedResult.roaster.isBlank()) {
                        emptyList()
                    } else {
                        knownRoasterNames.filter {
                            it.contains(parsedResult.roaster, ignoreCase = true) && !it.equals(parsedResult.roaster, ignoreCase = false)
                        }.take(4)
                    }
                }
                if (roasterSuggestions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        roasterSuggestions.forEach { suggestion ->
                            SamplePresetChip("Roaster: $suggestion") {
                                updateParsed { it.copy(roaster = suggestion) }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Origin split into Country, Region (dependent on Country), and Altitude on the same line
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("COUNTRY", fontSize = 9.sp, color = CoffeeTextMuted)
                        Spacer(modifier = Modifier.height(4.dp))
                        CountryDropdownField(
                            selectedCountry = parsedResult.originCountry,
                            onCountrySelected = { newCountry ->
                                updateParsed { cur ->
                                    val nextZone = if (newCountry.isBlank()) {
                                        ""
                                    } else if (cur.originZone.isNotBlank()) {
                                        CoffeeCountries.resolveCanonicalRegionForCountry(newCountry, cur.originZone)
                                    } else {
                                        ""
                                    }
                                    val full = if (newCountry.isNotBlank() && nextZone.isNotBlank()) {
                                        "$newCountry · $nextZone"
                                    } else {
                                        newCountry.ifBlank { nextZone }
                                    }
                                    cur.copy(
                                        originCountry = newCountry,
                                        originZone = nextZone,
                                        origin = full
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "input_lens_origin_country",
                            placeholder = "Country"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("REGION", fontSize = 9.sp, color = CoffeeTextMuted)
                        Spacer(modifier = Modifier.height(4.dp))
                        RegionDropdownField(
                            selectedCountry = parsedResult.originCountry,
                            selectedRegion = parsedResult.originZone,
                            onRegionSelected = { rawZone ->
                                updateParsed { cur ->
                                    if (rawZone.isBlank()) {
                                        cur.copy(
                                            originZone = "",
                                            origin = cur.originCountry
                                        )
                                    } else {
                                        val inCurrent = if (cur.originCountry.isNotBlank()) {
                                            CoffeeCountries.resolveCanonicalRegionForCountry(cur.originCountry, rawZone)
                                        } else ""
                                        val otherMatch = CoffeeCountries.findCountryAndRegionAcrossAtlas(rawZone)
                                        val (finalCountry, finalZone) = when {
                                            inCurrent.isNotBlank() -> cur.originCountry to inCurrent
                                            otherMatch != null && (cur.originCountry.isBlank() || !otherMatch.first.canonicalName.equals(cur.originCountry, ignoreCase = true)) ->
                                                otherMatch.first.canonicalName to otherMatch.second
                                            else -> cur.originCountry to rawZone
                                        }
                                        val full = if (finalCountry.isNotBlank() && finalZone.isNotBlank()) {
                                            "$finalCountry · $finalZone"
                                        } else {
                                            finalCountry.ifBlank { finalZone }
                                        }
                                        cur.copy(
                                            originCountry = finalCountry,
                                            originZone = finalZone,
                                            origin = full
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "input_lens_origin_zone",
                            placeholder = "Region",
                            onCustomRegionAdded = onCustomRegionAdded ?: if (viewModel != null) { c, r -> viewModel.addCustomRegion(c, r) } else null
                        )
                    }
                    Column(modifier = Modifier.weight(0.9f)) {
                        Text("ALTITUDE", fontSize = 9.sp, color = CoffeeTextMuted)
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = parsedResult.altitude,
                            onValueChange = { v -> updateParsed { it.copy(altitude = v) } },
                            placeholder = { Text("1800m", color = CoffeeTextMuted, fontSize = 11.sp) },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 12.sp, color = CoffeeText),
                            colors = coffeeTextFieldColors()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Farm / Estate / Producer
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text("FARM / ESTATE / PRODUCER", fontSize = 9.sp, color = CoffeeTextMuted)
                    OutlinedTextField(
                        value = parsedResult.farm,
                        onValueChange = { v -> updateParsed { it.copy(farm = v) } },
                        placeholder = { Text("e.g. Finca El Paraiso, Hacienda La Esmeralda", color = CoffeeTextMuted) },
                        singleLine = true,
                        colors = coffeeTextFieldColors()
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Process & Variety
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("PROCESS", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.process,
                            onValueChange = { v -> updateParsed { it.copy(process = v) } },
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("VARIETY", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.variety,
                            onValueChange = { v -> updateParsed { it.copy(variety = v) } },
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Roast Level
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text("ROAST LEVEL", fontSize = 9.sp, color = CoffeeTextMuted)
                    OutlinedTextField(
                        value = parsedResult.roastLevel,
                        onValueChange = { v -> updateParsed { it.copy(roastLevel = v) } },
                        placeholder = { Text("Light / Medium / Dark", color = CoffeeTextMuted, fontSize = 11.sp) },
                        singleLine = true,
                        colors = coffeeTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("input_lens_roast_level")
                    )
                }

                // Autocomplete Suggestion Chips for Process & Variety
                val processSuggestions = remember(parsedResult.process) {
                    val q = parsedResult.process.trim()
                    if (q.isBlank()) emptyList()
                    else listOf("Washed", "Natural", "Honey", "Anaerobic", "Double Washed", "Thermal Shock", "Pulped Natural")
                        .filter { it.contains(q, ignoreCase = true) && !it.equals(q, ignoreCase = false) }
                        .take(3)
                }
                val varietySuggestions = remember(parsedResult.variety) {
                    val q = parsedResult.variety.substringAfterLast(",").trim()
                    if (q.length < 2) emptyList()
                    else CoffeeVarietyManager.getAllVarieties(context)
                        .filter { it.contains(q, ignoreCase = true) && !it.equals(q, ignoreCase = false) }
                        .take(4)
                }
                if (processSuggestions.isNotEmpty() || varietySuggestions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        processSuggestions.forEach { p ->
                            SamplePresetChip("Process: $p") {
                                updateParsed { it.copy(process = p) }
                            }
                        }
                        varietySuggestions.forEach { v ->
                            SamplePresetChip("Variety: $v") {
                                updateParsed { cur ->
                                    val prefix = cur.variety.substringBeforeLast(",", "").trim()
                                    val updated = if (cur.variety.contains(",") && prefix.isNotBlank()) "$prefix, $v" else v
                                    cur.copy(variety = updated)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Digital Bean Passport (from QR Code or URL)
                if (parsedResult.passportUrl.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CoffeePrimary.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                            .border(1.dp, CoffeePrimary.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("card_bean_passport")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.QrCodeScanner,
                                    contentDescription = null,
                                    tint = CoffeePrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Digital Bean Passport",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CoffeePrimary
                                    )
                                    Text(
                                        text = parsedResult.passportUrl,
                                        fontSize = 10.sp,
                                        color = CoffeeTextMuted,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Button(
                                onClick = {
                                    val safeUrl = CoffeeLensParser.normalizeValidHttpUrl(parsedResult.passportUrl)
                                    if (safeUrl.isNotBlank()) {
                                        try {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl))
                                            context.startActivity(intent)
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "Cannot open passport link", Toast.LENGTH_SHORT).show()
                                        }
                                    } else {
                                        Toast.makeText(context, "Invalid passport URL", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text("Open Link", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CoffeeBackground)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // Extracted Numeric Parameters + Ambiguous 4-Number Solver Check/Swap Banner
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "EXTRACTED RECIPE NUMBERS",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary
                    )
                    if (parsedResult.recipeAppliedOrder.isNotBlank()) {
                        Text(
                            text = parsedResult.recipeAppliedOrder,
                            fontSize = 9.sp,
                            color = CoffeeTextMuted
                        )
                    }
                }

                if (parsedResult.recipeNeedsCheck || parsedResult.recipeAlternatives.size > 1) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFE5A93C).copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                            .border(1.dp, Color(0xFFE5A93C).copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("badge_recipe_check"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Check order",
                                tint = Color(0xFFE5A93C),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "check: ambiguous 4-number order",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFE5A93C)
                            )
                        }
                        if (parsedResult.recipeAlternatives.size > 1) {
                            Row(
                                modifier = Modifier
                                    .background(CoffeePrimary, RoundedCornerShape(6.dp))
                                    .clickable {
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
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("btn_swap_recipe_order"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SwapHoriz,
                                    contentDescription = "Swap 4-number order",
                                    tint = CoffeeBackground,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Swap",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CoffeeBackground
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("DOSE (17–20g)", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.dose,
                            onValueChange = { v -> updateParsed { it.copy(dose = v) } },
                            singleLine = true,
                            colors = coffeeTextFieldColors(),
                            modifier = Modifier.testTag("input_lens_dose")
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("YIELD (35–40ml)", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.yieldMl,
                            onValueChange = { v -> updateParsed { it.copy(yieldMl = v) } },
                            singleLine = true,
                            colors = coffeeTextFieldColors(),
                            modifier = Modifier.testTag("input_lens_yield")
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("TIME (22–40s)", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.time,
                            onValueChange = { v -> updateParsed { it.copy(time = v) } },
                            singleLine = true,
                            colors = coffeeTextFieldColors(),
                            modifier = Modifier.testTag("input_lens_time")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                var lensTempUnit by remember { mutableStateOf(TempDisplayUnit.CELSIUS) }
                var waterTempDraft by remember(parsedResult.waterTemp, lensTempUnit) {
                    mutableStateOf(TempUnitHelper.formatEditableValue(parsedResult.waterTemp, lensTempUnit))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("GRIND (0.1–30.0)", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.grindSetting,
                            onValueChange = { v -> updateParsed { it.copy(grindSetting = v) } },
                            singleLine = true,
                            colors = coffeeTextFieldColors(),
                            modifier = Modifier.testTag("input_lens_grind")
                        )
                    }
                    Column(modifier = Modifier.weight(1.1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("WATER TEMP", fontSize = 9.sp, color = CoffeeTextMuted)
                            Row(
                                modifier = Modifier
                                    .background(CoffeeSurfaceVariant, RoundedCornerShape(999.dp))
                                    .border(0.5.dp, CoffeeBorder, RoundedCornerShape(999.dp))
                                    .padding(1.dp)
                                    .testTag("lens_toggle_temp_unit"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TempDisplayUnit.entries.forEach { unitOpt ->
                                    val isActive = lensTempUnit == unitOpt
                                    Box(
                                        modifier = Modifier
                                            .background(
                                                if (isActive) CoffeePrimary else Color.Transparent,
                                                RoundedCornerShape(999.dp)
                                            )
                                            .clickable { lensTempUnit = unitOpt }
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                            .testTag("lens_temp_unit_${unitOpt.name.lowercase()}")
                                    ) {
                                        Text(
                                            text = unitOpt.label,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isActive) CoffeeBackground else CoffeeTextMuted
                                        )
                                    }
                                }
                            }
                        }
                        OutlinedTextField(
                            value = waterTempDraft,
                            onValueChange = { input ->
                                waterTempDraft = input
                                val celsiusStorage = TempUnitHelper.parseUserInputToCelsiusStorage(input, lensTempUnit)
                                updateParsed { it.copy(waterTemp = celsiusStorage) }
                            },
                            placeholder = {
                                Text(
                                    text = if (lensTempUnit == TempDisplayUnit.KELVIN) "366.15 K" else "93°C",
                                    color = CoffeeTextMuted,
                                    fontSize = 11.sp
                                )
                            },
                            suffix = {
                                Text(lensTempUnit.label, fontSize = 10.sp, color = CoffeeTextMuted)
                            },
                            singleLine = true,
                            colors = coffeeTextFieldColors(),
                            modifier = Modifier.testTag("input_lens_water_temp")
                        )
                    }
                    Column(modifier = Modifier.weight(0.9f)) {
                        Text("GRINDER TYPE", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.grinderType,
                            onValueChange = { v -> updateParsed { it.copy(grinderType = v) } },
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                    }
                }

                if (parsedResult.grinderType == "Upgrade") {
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text("UPGRADE DETAIL", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.grinderUpgrade,
                            onValueChange = { v -> updateParsed { it.copy(grinderUpgrade = v) } },
                            placeholder = { Text("e.g. SSP Burrs", color = CoffeeTextMuted) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Roast Profile (blank unless detected; user can tap any of the 5 brew/roast options)
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text("ROAST PROFILE", fontSize = 9.sp, color = CoffeeTextMuted)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ROAST_PROFILE_OPTIONS.forEach { option ->
                            val isSelected = parsedResult.roast.equals(option, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .background(
                                        color = if (isSelected) CoffeePrimary else CoffeeBackground,
                                        shape = RoundedCornerShape(999.dp)
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) CoffeePrimary else CoffeeBorder,
                                        shape = RoundedCornerShape(999.dp)
                                    )
                                    .clickable {
                                        updateParsed { it.copy(roast = if (isSelected) "" else option) }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .testTag("chip_roast_${option.lowercase().replace(" ", "_")}")
                            ) {
                                Text(
                                    text = option,
                                    color = if (isSelected) CoffeeBackground else CoffeeTextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Notes
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text("TASTING NOTES", fontSize = 9.sp, color = CoffeeTextMuted)
                    OutlinedTextField(
                        value = parsedResult.notes,
                        onValueChange = { v -> updateParsed { it.copy(notes = v) } },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 3,
                        colors = coffeeTextFieldColors()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (lensMode == LensMode.UPDATE_EXISTING) {
                        val targetId = selectedCoffeeId ?: activeSelectedCoffee?.coffee?.id
                        if (targetId != null) {
                            onUpdateExisting(targetId, parsedResult)
                        } else {
                            handleSaveNew(parsedResult)
                        }
                    } else {
                        handleSaveNew(parsedResult)
                    }
                },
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
private fun SidePickerCard(
    sideLabel: String,
    sideState: LensSideScanState,
    buttonTestTag: String,
    retryTestTag: String,
    clearTestTag: String,
    onPick: () -> Unit,
    onRetry: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLoaded = sideState.uri != null
    val statusText = when (sideState.status) {
        LensSideStatus.IDLE -> "+ $sideLabel"
        LensSideStatus.QUEUED -> "$sideLabel · Queued"
        LensSideStatus.ANALYZING -> "$sideLabel · Scanning…"
        LensSideStatus.DONE -> "✓ $sideLabel"
        LensSideStatus.FAILED -> "$sideLabel · Failed"
    }
    val borderColor = when (sideState.status) {
        LensSideStatus.FAILED -> CoffeeDanger
        LensSideStatus.DONE -> CoffeeSuccess
        LensSideStatus.QUEUED, LensSideStatus.ANALYZING -> CoffeePrimary
        LensSideStatus.IDLE -> CoffeeBorder
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CoffeeBackground, RoundedCornerShape(8.dp))
                .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                .clickable(enabled = true) { onPick() }
                .padding(horizontal = 8.dp, vertical = 7.dp)
                .testTag(buttonTestTag),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (sideState.status == LensSideStatus.ANALYZING) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 1.8.dp,
                    color = CoffeePrimary
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            Text(
                text = statusText,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = when (sideState.status) {
                    LensSideStatus.FAILED -> CoffeeDanger
                    LensSideStatus.DONE -> CoffeeSuccess
                    LensSideStatus.QUEUED, LensSideStatus.ANALYZING -> CoffeePrimary
                    LensSideStatus.IDLE -> CoffeeTextSecondary
                },
                maxLines = 1
            )
        }

        if (isLoaded && (sideState.status == LensSideStatus.FAILED || sideState.status == LensSideStatus.DONE)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (sideState.status == LensSideStatus.FAILED) {
                    Row(
                        modifier = Modifier
                            .clickable { onRetry() }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag(retryTestTag),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Retry scan",
                            tint = CoffeePrimary,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Retry", fontSize = 10.sp, color = CoffeePrimary, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                Text(
                    text = "Remove",
                    fontSize = 10.sp,
                    color = CoffeeTextMuted,
                    modifier = Modifier
                        .clickable { onClear() }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .testTag(clearTestTag)
                )
            }
        }
    }
}

@Composable
fun SamplePresetChip(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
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
