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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.example.data.lens.CoffeeLensGeminiScanner
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.GeminiVisionOutcome
import com.example.data.lens.OcrScanPage
import com.example.data.lens.ParsedLensResult
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.components.CameraScannerOverlay
import com.example.ui.components.CountryDropdownField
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
import androidx.compose.material3.CircularProgressIndicator
import com.example.data.origin.CoffeeCountries
import com.example.data.variety.CoffeeVarietyManager
import com.example.util.CameraHelper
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
    onSave: ((ParsedLensResult) -> Unit)? = null
) {
    val handleSaveNew = onSave ?: onSaveNew
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val cameraHelper = remember { CameraHelper(context) }
    var isLiveCameraActive by remember { mutableStateOf(false) }
    var isTorchEnabled by remember { mutableStateOf(false) }

    var lensMode by remember { mutableStateOf(LensMode.ADD_NEW) }
    var selectedCoffeeId by remember { mutableStateOf<String?>(null) }
    var isSelectCoffeePickerOpen by remember { mutableStateOf(false) }

    var rawText by remember { mutableStateOf("") }
    var parsedResult by remember { mutableStateOf(ParsedLensResult()) }

    var scannedPhotoUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var isProcessingOcr by remember { mutableStateOf(false) }
    var scanStatusMessage by remember { mutableStateOf<String?>(null) }
    var scanErrorDetail by remember { mutableStateOf<String?>(null) }

    val knownRoasterNames = remember(allCoffees, allRoasters) {
        val fromCoffees = allCoffees.map { it.coffee.roaster }.filter { it.isNotBlank() && !it.equals("Unlabeled", ignoreCase = true) }
        val fromEntities = allRoasters.map { it.name }.filter { it.isNotBlank() && !it.equals("Unlabeled", ignoreCase = true) }
        (fromCoffees + fromEntities).distinct().sorted()
    }

    fun runParse(text: String): ParsedLensResult {
        return CoffeeLensParser.parse(text, knownRoasterNames, allCoffees)
    }

    fun resetScanFields() {
        rawText = ""
        parsedResult = ParsedLensResult()
        scanStatusMessage = null
        scanErrorDetail = null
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

        parsedResult = parsedResult.copy(
            roaster = if (overwriteIdentity) c.roaster.ifBlank { parsedResult.roaster } else parsedResult.roaster.ifBlank { c.roaster },
            name = if (overwriteIdentity) c.name.ifBlank { parsedResult.name } else parsedResult.name.ifBlank { c.name },
            originCountry = if (overwriteIdentity) country.ifBlank { parsedResult.originCountry } else parsedResult.originCountry.ifBlank { country },
            originZone = if (overwriteIdentity) zone.ifBlank { parsedResult.originZone } else parsedResult.originZone.ifBlank { zone },
            farm = if (overwriteIdentity) c.farm.ifBlank { parsedResult.farm } else parsedResult.farm.ifBlank { c.farm },
            altitude = if (overwriteIdentity) alt.ifBlank { parsedResult.altitude } else parsedResult.altitude.ifBlank { alt },
            origin = if (overwriteIdentity) fullOrigin.ifBlank { parsedResult.origin } else parsedResult.origin.ifBlank { fullOrigin },
            process = if (overwriteIdentity) c.process.ifBlank { parsedResult.process } else parsedResult.process.ifBlank { c.process },
            variety = if (overwriteIdentity) c.variety.ifBlank { parsedResult.variety } else parsedResult.variety.ifBlank { c.variety },
            notes = if (overwriteIdentity) c.notes.ifBlank { parsedResult.notes } else parsedResult.notes.ifBlank { c.notes },
            dose = parsedResult.dose.ifBlank { r?.dose.orEmpty() },
            yieldMl = parsedResult.yieldMl.ifBlank { r?.yieldMl.orEmpty() },
            time = parsedResult.time.ifBlank { r?.time.orEmpty() },
            grindSetting = parsedResult.grindSetting.ifBlank { r?.grindSetting.orEmpty() },
            waterTemp = parsedResult.waterTemp.ifBlank { r?.waterTemp.orEmpty() },
            grinder = parsedResult.grinder.ifBlank { r?.grinder.orEmpty() },
            grinderType = if (parsedResult.grinderType != "Original") parsedResult.grinderType else r?.grinderType.orEmpty().ifBlank { "Original" },
            grinderUpgrade = parsedResult.grinderUpgrade.ifBlank { r?.grinderUpgrade.orEmpty() },
            machine = parsedResult.machine.ifBlank { r?.machine.orEmpty() },
            roast = parsedResult.roast.ifBlank { r?.roast.orEmpty() },
            passportUrl = parsedResult.passportUrl.ifBlank { c.digitalPassportUrl }
        )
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

    // Permission launcher for CameraX live scanning
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            isLiveCameraActive = true
        } else {
            Toast.makeText(context, "Camera permission needed to scan coffee labels", Toast.LENGTH_SHORT).show()
        }
    }

    val coroutineScope = rememberCoroutineScope()

    fun processUploadedPhotos(uris: List<Uri>) {
        if (uris.isEmpty() || isProcessingOcr) return
        val cappedUris = uris.take(2)
        scannedPhotoUris = cappedUris
        isProcessingOcr = true

        // Task 2: Always reset all form fields before applying a new scan (never keep stale state)
        resetScanFields()
        scanStatusMessage = "Running OCR & rotation detection…"

        coroutineScope.launch {
            val pages = mutableListOf<OcrScanPage>()
            val uprightBitmaps = mutableListOf<android.graphics.Bitmap>()
            var foundBarcodeUrl = ""
            var photoDecodeFailureCount = 0

            try {
                // Step 1: OCR each photo separately with automatic 0/90/180/270 rotation correction
                for ((idx, uri) in cappedUris.withIndex()) {
                    try {
                        val scanned = cameraHelper.scanPageAndBitmapFromUriAwait(uri)
                        if (scanned.uprightBitmap != null) {
                            uprightBitmaps.add(scanned.uprightBitmap)
                        } else {
                            photoDecodeFailureCount++
                            Log.w("CoffeeLensDialog", "No upright bitmap produced for photo #${idx + 1}: $uri")
                        }
                        if (scanned.page.text.isNotBlank() || scanned.page.barcodeUrl.isNotBlank()) {
                            pages.add(scanned.page)
                        } else {
                            Log.w("CoffeeLensDialog", "OCR returned empty text for photo #${idx + 1}: $uri")
                        }
                        if (scanned.page.barcodeUrl.isNotBlank() && foundBarcodeUrl.isBlank()) {
                            foundBarcodeUrl = scanned.page.barcodeUrl
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        photoDecodeFailureCount++
                        Log.e("CoffeeLensDialog", "Exception scanning photo #${idx + 1} ($uri)", t)
                    }
                }

                // Step 2: Merge upright OCR texts & parse layout-aware offline fields immediately
                val combinedText = pages.map { it.text.trim() }.filter { it.isNotEmpty() }.joinToString("\n\n")
                rawText = combinedText

                val offlineParsed = if (pages.isNotEmpty()) {
                    CoffeeLensParser.parsePages(
                        pages = pages,
                        knownRoasters = knownRoasterNames,
                        existingCoffees = allCoffees
                    ).let { res ->
                        if (foundBarcodeUrl.isNotBlank() && res.passportUrl.isBlank()) {
                            res.copy(passportUrl = foundBarcodeUrl)
                        } else {
                            res
                        }
                    }
                } else {
                    ParsedLensResult(rawText = combinedText, passportUrl = foundBarcodeUrl)
                }

                Log.d(
                    "CoffeeLensDialog",
                    "Offline OCR parsed (${pages.size} page(s), textLen=${combinedText.length}): " +
                        "roaster='${offlineParsed.roaster}', name='${offlineParsed.name}', " +
                        "country='${offlineParsed.originCountry}', region='${offlineParsed.originZone}', " +
                        "process='${offlineParsed.process}', dose='${offlineParsed.dose}', yield='${offlineParsed.yieldMl}'"
                )

                var finalResult = offlineParsed
                if (finalResult.hasAnyDetectedData()) {
                    parsedResult = finalResult
                }

                // Step 3: Gemini Vision path (handles overlapping handwritten numbers & roast circles)
                if (uprightBitmaps.isNotEmpty()) {
                    scanStatusMessage = "Analyzing handwriting & label with Gemini Vision…"
                    when (val outcome = CoffeeLensGeminiScanner.extractFromImages(uprightBitmaps, knownRoasterNames)) {
                        is GeminiVisionOutcome.Success -> {
                            finalResult = CoffeeLensParser.mergeGeminiAndOcr(
                                gemini = outcome.result,
                                ocr = offlineParsed,
                                rawText = combinedText,
                                barcodeUrl = foundBarcodeUrl
                            )
                            parsedResult = finalResult
                            scanStatusMessage = "Scanned ${cappedUris.size} photo(s) with Gemini Vision + OCR ✓"
                            Log.d(
                                "CoffeeLensDialog",
                                "Gemini Vision merged: name='${finalResult.name}', roast='${finalResult.roast}', " +
                                    "dose='${finalResult.dose}', grind='${finalResult.grindSetting}', " +
                                    "yield='${finalResult.yieldMl}', time='${finalResult.time}'"
                            )
                        }
                        is GeminiVisionOutcome.Failure -> {
                            Log.w("CoffeeLensDialog", "Gemini Vision unavailable (${outcome.errorMessage}); using offline OCR")
                            parsedResult = finalResult
                            if (finalResult.hasAnyDetectedData() || combinedText.isNotBlank()) {
                                scanStatusMessage = "Offline OCR applied (${outcome.errorMessage})"
                            } else {
                                scanStatusMessage = null
                                scanErrorDetail = "No text detected. ${outcome.errorMessage}"
                            }
                        }
                    }
                } else if (finalResult.hasAnyDetectedData()) {
                    parsedResult = finalResult
                    scanStatusMessage = "Offline OCR applied ✓"
                } else if (photoDecodeFailureCount == cappedUris.size) {
                    scanStatusMessage = null
                    scanErrorDetail = "Unable to decode selected image file(s)."
                } else {
                    scanStatusMessage = null
                    scanErrorDetail = "OCR returned empty text for selected photo(s)."
                }

                if (lensMode == LensMode.UPDATE_EXISTING) {
                    val targetId = selectedCoffeeId
                    val chosen = if (targetId != null) allCoffees.find { it.coffee.id == targetId } else activeSelectedCoffee
                    if (chosen != null) {
                        applyCoffeeToDetectedFields(chosen, overwriteIdentity = false)
                    }
                }

                val photoCountStr = if (cappedUris.size == 1) "1 photo" else "${cappedUris.size} photos"
                if (parsedResult.hasAnyDetectedData()) {
                    Toast.makeText(context, "Scanned $photoCountStr ✓", Toast.LENGTH_SHORT).show()
                } else if (combinedText.isNotBlank()) {
                    Toast.makeText(context, "OCR text captured ($photoCountStr) — fill missing fields", Toast.LENGTH_SHORT).show()
                } else {
                    Log.w("CoffeeLensDialog", "Empty scan result for $cappedUris (error=$scanErrorDetail)")
                    Toast.makeText(
                        context,
                        scanErrorDetail ?: "No readable label text found — try a sharper, brighter shot",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e("CoffeeLensDialog", "Unexpected failure while processing uploaded photos", t)
                scanStatusMessage = null
                scanErrorDetail = t.localizedMessage ?: t.javaClass.simpleName
                Toast.makeText(
                    context,
                    "Scan error: ${t.localizedMessage ?: "unexpected failure"}",
                    Toast.LENGTH_SHORT
                ).show()
            } finally {
                for (bmp in uprightBitmaps) {
                    try {
                        if (!bmp.isRecycled) bmp.recycle()
                    } catch (_: Throwable) {
                    }
                }
                isProcessingOcr = false
            }
        }
    }

    // Unified photo picker for 1 or 2 label photos at once
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(2)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            processUploadedPhotos(uris)
        }
    }

    // Individual Side 1 (Front) and Side 2 (Back) single-photo pickers
    val side1PickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val next = if (scannedPhotoUris.size >= 2) {
                listOf(uri, scannedPhotoUris[1])
            } else {
                listOf(uri)
            }
            processUploadedPhotos(next)
        }
    }

    val side2PickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val next = if (scannedPhotoUris.isNotEmpty()) {
                listOf(scannedPhotoUris[0], uri)
            } else {
                listOf(uri)
            }
            processUploadedPhotos(next)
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
                            .clickable { lensMode = LensMode.ADD_NEW }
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
                                lensMode = LensMode.UPDATE_EXISTING
                                val target = if (selectedCoffeeId != null) {
                                    allCoffees.find { it.coffee.id == selectedCoffeeId }
                                } else {
                                    (autoMatchedCoffee ?: activeSelectedCoffee)?.also {
                                        selectedCoffeeId = it.coffee.id
                                    }
                                }
                                target?.let {
                                    applyCoffeeToDetectedFields(
                                        it,
                                        overwriteIdentity = parsedResult.name.isBlank() && parsedResult.roaster.isBlank()
                                    )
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
                                selectedCoffeeId = id
                                allCoffees.find { it.coffee.id == id }?.let { chosen ->
                                    applyCoffeeToDetectedFields(chosen, overwriteIdentity = true)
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
                                val previewView = PreviewView(ctx)
                                cameraHelper.startCamera(
                                    lifecycleOwner = lifecycleOwner,
                                    previewView = previewView,
                                    onTextRecognized = { text ->
                                        rawText = text
                                    },
                                    onError = {
                                        Log.e("CoffeeLens", "Camera error", it)
                                    },
                                    onPageRecognized = { page ->
                                        rawText = page.text
                                        val parsed = CoffeeLensParser.parsePages(
                                            pages = listOf(page),
                                            knownRoasters = knownRoasterNames,
                                            existingCoffees = allCoffees
                                        )
                                        val preservedUrl = parsed.passportUrl.ifBlank {
                                            CoffeeLensParser.normalizeValidHttpUrl(page.barcodeUrl)
                                                .ifBlank { parsedResult.passportUrl }
                                        }
                                        parsedResult = if (preservedUrl != parsed.passportUrl) {
                                            parsed.copy(passportUrl = preservedUrl)
                                        } else {
                                            parsed
                                        }
                                    }
                                )
                                previewView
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
                                cameraHelper.stopCamera()
                                if (lensMode == LensMode.UPDATE_EXISTING && (selectedCoffeeId != null || activeSelectedCoffee != null)) {
                                    val targetId = selectedCoffeeId ?: activeSelectedCoffee!!.coffee.id
                                    onUpdateExisting(targetId, parsedResult)
                                } else {
                                    handleSaveNew(parsedResult)
                                }
                            },
                            onOpenDetails = {
                                isLiveCameraActive = false
                                cameraHelper.stopCamera()
                            },
                            onCloseCamera = {
                                isLiveCameraActive = false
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
                            if (!isLiveCameraActive) cameraHelper.stopCamera()
                        } else {
                            cameraPermissionLauncher.launch(permission)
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

                // Photo Upload Card (Select 1 or 2 photos at once, or add Side 1 / Side 2 separately)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (scannedPhotoUris.isNotEmpty()) CoffeePrimary.copy(alpha = 0.12f) else CoffeeSurfaceVariant,
                            RoundedCornerShape(10.dp)
                        )
                        .border(
                            1.dp,
                            if (scannedPhotoUris.isNotEmpty()) CoffeePrimary else CoffeeBorder,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable(enabled = !isProcessingOcr) {
                            try {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            } catch (t: Throwable) {
                                Log.w("CoffeeLensDialog", "Multi-photo picker fallback to Side 1", t)
                                side1PickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        }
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
                                        if (scannedPhotoUris.isNotEmpty()) CoffeePrimary else CoffeeBackground,
                                        RoundedCornerShape(8.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isProcessingOcr) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = CoffeePrimary
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (scannedPhotoUris.isNotEmpty()) Icons.Default.Check else Icons.Default.PhotoLibrary,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = if (scannedPhotoUris.isNotEmpty()) CoffeeBackground else CoffeePrimary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = when {
                                        isProcessingOcr -> "Scanning label photos with OCR…"
                                        scannedPhotoUris.size == 1 -> "1 Bag Side Loaded (OCR Ready)"
                                        scannedPhotoUris.size >= 2 -> "2 Bag Sides Loaded (OCR Ready)"
                                        else -> "Upload Label Photo(s)"
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (scannedPhotoUris.isNotEmpty()) CoffeePrimary else CoffeeText
                                )
                                Text(
                                    text = if (scannedPhotoUris.isNotEmpty()) {
                                        "Tap to pick 1 or 2 photos • Auto-fills fields"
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
                                text = if (scannedPhotoUris.isNotEmpty()) "Change" else "Browse",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (scannedPhotoUris.isNotEmpty()) CoffeePrimary else CoffeeTextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Quick Side 1 (Front) / Side 2 (Back) pickers + Re-Scan / Clear controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(CoffeeBackground, RoundedCornerShape(8.dp))
                            .border(
                                1.dp,
                                if (scannedPhotoUris.isNotEmpty()) CoffeePrimary else CoffeeBorder,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable(enabled = !isProcessingOcr) {
                                side1PickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .padding(horizontal = 8.dp, vertical = 7.dp)
                            .testTag("btn_lens_pick_side1"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (scannedPhotoUris.isNotEmpty()) "✓ Side 1 (Replace)" else "+ Side 1 (Front)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (scannedPhotoUris.isNotEmpty()) CoffeePrimary else CoffeeTextSecondary,
                            maxLines = 1
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(CoffeeBackground, RoundedCornerShape(8.dp))
                            .border(
                                1.dp,
                                if (scannedPhotoUris.size >= 2) CoffeePrimary else CoffeeBorder,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable(enabled = !isProcessingOcr) {
                                side2PickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .padding(horizontal = 8.dp, vertical = 7.dp)
                            .testTag("btn_lens_pick_side2"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (scannedPhotoUris.size >= 2) "✓ Side 2 (Replace)" else "+ Side 2 (Back)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (scannedPhotoUris.size >= 2) CoffeePrimary else CoffeeTextSecondary,
                            maxLines = 1
                        )
                    }

                    if (scannedPhotoUris.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .background(CoffeePrimary, RoundedCornerShape(8.dp))
                                .clickable(enabled = !isProcessingOcr) {
                                    processUploadedPhotos(scannedPhotoUris)
                                }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                                .testTag("btn_lens_rescan"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = "Re-scan loaded photos",
                                tint = CoffeeBackground,
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .background(CoffeeSurfaceVariant, RoundedCornerShape(8.dp))
                                .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                                .clickable(enabled = !isProcessingOcr) {
                                    scannedPhotoUris = emptyList()
                                }
                                .padding(horizontal = 8.dp, vertical = 7.dp)
                                .testTag("btn_lens_clear_photos"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Clear photos",
                                tint = CoffeeTextMuted,
                                modifier = Modifier.size(15.dp)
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
                        resetScanFields()
                        rawText = "Guido Coffee Roasters\nKenya Kagumo\nOrigin: Kenya · Kirinyaga 1600–1800m\nProcess: Washed · Variety: SL28, SL34\nNotes: Almond, blackberry, pomegranate\nDose: 18.2g Yield: 40ml Time: 27s Grind: 1.2"
                        parsedResult = runParse(rawText)
                    }
                    SamplePresetChip("Mabo Condor (18.2g, 40ml, 35s, 1.1)") {
                        resetScanFields()
                        rawText = "Mabo Condor Project\nColombia · Tolima/Huila 1700m\nProcess: Washed\nVariety: Caturra, Castillo\nNotes: Vanilla, caramel, orange, mandarin\n18.2g, 40ml, 35s, grind 1.1"
                        parsedResult = runParse(rawText)
                    }
                    SamplePresetChip("Upgraded Diego (18.2g, 6.5 SSP burrs)") {
                        resetScanFields()
                        rawText = "Guido Diego Bermudez\nColombia Cauca 1800m\nProcess: Thermal Shock\nVariety: Castillo\nNotes: Raspberry, grenadine\nUpgraded SSP burrs\n18.2g, 40ml, 6.5 grind"
                        parsedResult = runParse(rawText)
                    }
                    SamplePresetChip("Arusha Rwanda (18.2g, 23s, 6 grind)") {
                        resetScanFields()
                        rawText = "Arusha Roastery\nRwanda Musozi 1900m\nNatural\nVariety: Red Bourbon\nStrawberry, pomelo\n18.2g, 40ml, 23s, 6 grind"
                        parsedResult = runParse(rawText)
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
                        rawText = it
                        parsedResult = runParse(it)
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
                                    scannedPhotoUris = emptyList()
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
                            onValueChange = { parsedResult = parsedResult.copy(roaster = it) },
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
                            onValueChange = { parsedResult = parsedResult.copy(name = it) },
                            placeholder = { Text("e.g. Coffee name", color = CoffeeTextMuted) },
                            singleLine = true,
                            colors = coffeeTextFieldColors(),
                            modifier = Modifier.testTag("input_lens_name")
                        )
                    }
                }

                // Task 6: Roaster from logo hint + quick picker from known roasters when roaster is not found in text
                if (parsedResult.roaster.isBlank() && (rawText.isNotBlank() || scannedPhotoUris.isNotEmpty() || parsedResult.hasAnyDetectedData())) {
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
                                        parsedResult = parsedResult.copy(roaster = roasterOption)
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
                                parsedResult = parsedResult.copy(roaster = suggestion)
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
                                val nextZone = if (newCountry.isBlank()) {
                                    ""
                                } else if (parsedResult.originZone.isNotBlank()) {
                                    CoffeeCountries.resolveCanonicalRegionForCountry(newCountry, parsedResult.originZone)
                                } else {
                                    ""
                                }
                                val full = if (newCountry.isNotBlank() && nextZone.isNotBlank()) {
                                    "$newCountry · $nextZone"
                                } else {
                                    newCountry.ifBlank { nextZone }
                                }
                                parsedResult = parsedResult.copy(
                                    originCountry = newCountry,
                                    originZone = nextZone,
                                    origin = full
                                )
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
                                if (rawZone.isBlank()) {
                                    parsedResult = parsedResult.copy(
                                        originZone = "",
                                        origin = parsedResult.originCountry
                                    )
                                } else {
                                    val inCurrent = if (parsedResult.originCountry.isNotBlank()) {
                                        CoffeeCountries.resolveCanonicalRegionForCountry(parsedResult.originCountry, rawZone)
                                    } else ""
                                    val otherMatch = CoffeeCountries.findCountryAndRegionAcrossAtlas(rawZone)
                                    val (finalCountry, finalZone) = when {
                                        inCurrent.isNotBlank() -> parsedResult.originCountry to inCurrent
                                        otherMatch != null && (parsedResult.originCountry.isBlank() || !otherMatch.first.canonicalName.equals(parsedResult.originCountry, ignoreCase = true)) ->
                                            otherMatch.first.canonicalName to otherMatch.second
                                        else -> parsedResult.originCountry to rawZone
                                    }
                                    val full = if (finalCountry.isNotBlank() && finalZone.isNotBlank()) {
                                        "$finalCountry · $finalZone"
                                    } else {
                                        finalCountry.ifBlank { finalZone }
                                    }
                                    parsedResult = parsedResult.copy(
                                        originCountry = finalCountry,
                                        originZone = finalZone,
                                        origin = full
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "input_lens_origin_zone",
                            placeholder = "Region"
                        )
                    }
                    Column(modifier = Modifier.weight(0.9f)) {
                        Text("ALTITUDE", fontSize = 9.sp, color = CoffeeTextMuted)
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = parsedResult.altitude,
                            onValueChange = { parsedResult = parsedResult.copy(altitude = it) },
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
                        onValueChange = { parsedResult = parsedResult.copy(farm = it) },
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
                            onValueChange = { parsedResult = parsedResult.copy(process = it) },
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("VARIETY", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.variety,
                            onValueChange = { parsedResult = parsedResult.copy(variety = it) },
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                    }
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
                                parsedResult = parsedResult.copy(process = p)
                            }
                        }
                        varietySuggestions.forEach { v ->
                            SamplePresetChip("Variety: $v") {
                                val prefix = parsedResult.variety.substringBeforeLast(",", "").trim()
                                val updated = if (parsedResult.variety.contains(",") && prefix.isNotBlank()) "$prefix, $v" else v
                                parsedResult = parsedResult.copy(variety = updated)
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

                // Extracted Numeric Parameters
                Text(
                    text = "EXTRACTED RECIPE NUMBERS",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeePrimary
                )
                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("DOSE (17–20g)", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.dose,
                            onValueChange = { parsedResult = parsedResult.copy(dose = it) },
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("YIELD (35–40ml)", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.yieldMl,
                            onValueChange = { parsedResult = parsedResult.copy(yieldMl = it) },
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("TIME (22–40s)", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.time,
                            onValueChange = { parsedResult = parsedResult.copy(time = it) },
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("GRIND (0.1–30.0)", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.grindSetting,
                            onValueChange = { parsedResult = parsedResult.copy(grindSetting = it) },
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("WATER TEMP", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.waterTemp,
                            onValueChange = { parsedResult = parsedResult.copy(waterTemp = it) },
                            placeholder = { Text("e.g. 93°C", color = CoffeeTextMuted, fontSize = 11.sp) },
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("GRINDER TYPE", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.grinderType,
                            onValueChange = { parsedResult = parsedResult.copy(grinderType = it) },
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
                            onValueChange = { parsedResult = parsedResult.copy(grinderUpgrade = it) },
                            placeholder = { Text("e.g. SSP Burrs", color = CoffeeTextMuted) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Roast Profile (blank unless detected; user can tap Filter / Espresso / Omni)
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text("ROAST PROFILE", fontSize = 9.sp, color = CoffeeTextMuted)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf("Filter", "Espresso", "Omni").forEach { option ->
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
                                        parsedResult = parsedResult.copy(
                                            roast = if (isSelected) "" else option
                                        )
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .testTag("chip_roast_${option.lowercase()}")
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
                        onValueChange = { parsedResult = parsedResult.copy(notes = it) },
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
