package com.example.ui.dialogs

import android.Manifest
import android.content.Intent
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.ParsedLensResult
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.components.CameraScannerOverlay
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.util.CameraHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Version 17 Clean & Stable Coffee Lens Scanner.
 * Allows instant live CameraX OCR scanning and single-tap gallery photo upload
 * with on-device ML Kit text recognition and direct in-place editing.
 */
@Composable
fun CoffeeLensDialog(
    allCoffees: List<CoffeeWithRecipes> = emptyList(),
    allRoasters: List<RoasterEntity> = emptyList(),
    onDismiss: () -> Unit,
    onSaveNew: (ParsedLensResult) -> Unit,
    onUpdateExisting: (coffeeId: String, result: ParsedLensResult) -> Unit = { _, res -> onSaveNew(res) },
    onSave: ((ParsedLensResult) -> Unit)? = null,
    onOpenBatchScan: (() -> Unit)? = null
) {
    val handleSave = onSave ?: onSaveNew
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val cameraHelper = remember { CameraHelper(context) }
    var isLiveCameraActive by remember { mutableStateOf(false) }
    var isTorchEnabled by remember { mutableStateOf(false) }

    var rawText by remember { mutableStateOf("") }
    var parsedResult by remember { mutableStateOf(ParsedLensResult()) }
    var selectedPhotoUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var isProcessingOcr by remember { mutableStateOf(false) }

    val knownRoasterNames = remember(allCoffees, allRoasters) {
        val fromCoffees = allCoffees.map { it.coffee.roaster }.filter { it.isNotBlank() }
        val fromEntities = allRoasters.map { it.name }.filter { it.isNotBlank() }
        (fromCoffees + fromEntities).distinct()
    }

    fun runParse(text: String): ParsedLensResult {
        return CoffeeLensParser.parse(text, knownRoasterNames, allCoffees)
    }

    DisposableEffect(Unit) {
        onDispose {
            cameraHelper.shutdown()
        }
    }

    // Camera permission launcher
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            isLiveCameraActive = true
        } else {
            Toast.makeText(context, "Camera permission needed to scan coffee labels", Toast.LENGTH_SHORT).show()
        }
    }

    // Dual-photo picker flow: Upload 1 or 2 photos (front and back of bag) for a single coffee
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 2)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            selectedPhotoUris = uris
            isProcessingOcr = true
            scope.launch(Dispatchers.IO) {
                try {
                    val texts = uris.mapNotNull { uri ->
                        try {
                            cameraHelper.scanTextFromUriAwait(uri)
                        } catch (e: Exception) {
                            Log.e("CoffeeLensDialog", "Error scanning URI $uri", e)
                            null
                        }
                    }
                    val combined = texts.filter { it.isNotBlank() }.joinToString("\n\n--- Back / Side Label ---\n\n")
                    withContext(Dispatchers.Main) {
                        if (combined.isNotBlank()) {
                            rawText = combined
                            parsedResult = runParse(combined)
                            val toastMsg = if (uris.size > 1) {
                                "Scanned 2 photos (Front & Back) ✓"
                            } else {
                                "Coffee label recognized ✓"
                            }
                            Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "No text detected on photo(s)", Toast.LENGTH_SHORT).show()
                        }
                    }
                } catch (t: Throwable) {
                    Log.e("CoffeeLensDialog", "OCR scan failed", t)
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Unable to read photos: ${t.localizedMessage ?: "Unknown error"}", Toast.LENGTH_SHORT).show()
                    }
                } finally {
                    withContext(Dispatchers.Main) {
                        isProcessingOcr = false
                    }
                }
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
                        text = "Scan label to automatically detect recipe and origins",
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
                // Live Camera Viewfinder
                AnimatedVisibility(visible = isLiveCameraActive) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                            .background(Color.Black, RoundedCornerShape(12.dp))
                            .border(1.dp, CoffeePrimary, RoundedCornerShape(12.dp))
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                val previewView = PreviewView(ctx)
                                cameraHelper.startCamera(
                                    lifecycleOwner = lifecycleOwner,
                                    previewView = previewView,
                                    onTextRecognized = { text ->
                                        if (text.isNotBlank()) {
                                            rawText = text
                                            val newParsed = runParse(text)
                                            parsedResult = parsedResult.copy(
                                                rawText = text,
                                                roaster = newParsed.roaster.ifBlank { parsedResult.roaster },
                                                name = newParsed.name.ifBlank { parsedResult.name },
                                                originCountry = newParsed.originCountry.ifBlank { parsedResult.originCountry },
                                                originZone = newParsed.originZone.ifBlank { parsedResult.originZone },
                                                farm = newParsed.farm.ifBlank { parsedResult.farm },
                                                altitude = newParsed.altitude.ifBlank { parsedResult.altitude },
                                                origin = newParsed.origin.ifBlank { parsedResult.origin },
                                                process = newParsed.process.ifBlank { parsedResult.process },
                                                variety = newParsed.variety.ifBlank { parsedResult.variety },
                                                notes = newParsed.notes.ifBlank { parsedResult.notes },
                                                dose = newParsed.dose.ifBlank { parsedResult.dose },
                                                yieldMl = newParsed.yieldMl.ifBlank { parsedResult.yieldMl },
                                                time = newParsed.time.ifBlank { parsedResult.time },
                                                grindSetting = newParsed.grindSetting.ifBlank { parsedResult.grindSetting },
                                                waterTemp = newParsed.waterTemp.ifBlank { parsedResult.waterTemp }
                                            )
                                        }
                                    },
                                    onError = {
                                        Log.e("CoffeeLens", "Camera error", it)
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
                                handleSave(parsedResult)
                            },
                            onOpenDetails = {
                                isLiveCameraActive = false
                                cameraHelper.stopCamera()
                            },
                            onCloseCamera = {
                                isLiveCameraActive = false
                                cameraHelper.stopCamera()
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                if (isLiveCameraActive) {
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Action Buttons: Live Camera & Upload Photo
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                        modifier = Modifier.weight(1f).testTag("btn_lens_live_camera"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLiveCameraActive) CoffeeSurfaceVariant else CoffeePrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (isLiveCameraActive) CoffeePrimary else CoffeeBackground
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isLiveCameraActive) "Stop Camera" else "Live Camera",
                            color = if (isLiveCameraActive) CoffeePrimary else CoffeeBackground,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }

                    Button(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("btn_lens_pick_photos"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selectedPhotoUris.isNotEmpty()) CoffeePrimary.copy(alpha = 0.2f) else CoffeeSurfaceVariant
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = CoffeePrimary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isProcessingOcr) "Reading…"
                                   else if (selectedPhotoUris.size > 1) "2 Photos ✓"
                                   else if (selectedPhotoUris.size == 1) "1 Photo Loaded"
                                   else "Upload 1–2 Photos",
                            color = CoffeePrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }

                if (onOpenBatchScan != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = onOpenBatchScan,
                        modifier = Modifier.fillMaxWidth().testTag("btn_lens_batch_scan"),
                        colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurfaceVariant),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Layers,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = CoffeePrimary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Batch Upload (Many Photos / Bags)",
                            color = CoffeePrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Raw Scanned Text Field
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
                    placeholder = { Text("Label text will appear here…", color = CoffeeTextMuted, fontSize = 12.sp) },
                    minLines = 2,
                    maxLines = 4,
                    colors = coffeeTextFieldColors()
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Detected Coffee & Recipe Header
                Text(
                    text = "DETECTED COFFEE & RECIPE",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeePrimary,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.height(6.dp))

                // Roaster & Name
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ROASTER", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.roaster,
                            onValueChange = { parsedResult = parsedResult.copy(roaster = it) },
                            placeholder = { Text("Roaster", color = CoffeeTextMuted) },
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                    }
                    Column(modifier = Modifier.weight(1.4f)) {
                        Text("NAME", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.name,
                            onValueChange = { parsedResult = parsedResult.copy(name = it) },
                            placeholder = { Text("Coffee name", color = CoffeeTextMuted) },
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Country, Region, Altitude
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("COUNTRY", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.originCountry,
                            onValueChange = {
                                val c = it
                                val full = if (c.isNotBlank() && parsedResult.originZone.isNotBlank()) {
                                    "$c · ${parsedResult.originZone}"
                                } else c.ifBlank { parsedResult.originZone }
                                parsedResult = parsedResult.copy(originCountry = c, origin = full)
                            },
                            placeholder = { Text("Ethiopia", color = CoffeeTextMuted, fontSize = 11.sp) },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 12.sp, color = CoffeeText),
                            colors = coffeeTextFieldColors()
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("REGION", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.originZone,
                            onValueChange = {
                                val z = it
                                val full = if (parsedResult.originCountry.isNotBlank() && z.isNotBlank()) {
                                    "${parsedResult.originCountry} · $z"
                                } else parsedResult.originCountry.ifBlank { z }
                                parsedResult = parsedResult.copy(originZone = z, origin = full)
                            },
                            placeholder = { Text("Sidamo", color = CoffeeTextMuted, fontSize = 11.sp) },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 12.sp, color = CoffeeText),
                            colors = coffeeTextFieldColors()
                        )
                    }
                    Column(modifier = Modifier.weight(0.9f)) {
                        Text("ALTITUDE", fontSize = 9.sp, color = CoffeeTextMuted)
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
                        placeholder = { Text("Finca / Estate / Farmer", color = CoffeeTextMuted) },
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

                Spacer(modifier = Modifier.height(8.dp))

                // Digital Bean Passport (if detected)
                if (parsedResult.passportUrl.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CoffeePrimary.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                            .border(1.dp, CoffeePrimary.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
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
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = parsedResult.passportUrl,
                                    fontSize = 11.sp,
                                    color = CoffeeText,
                                    maxLines = 1
                                )
                            }
                            Button(
                                onClick = {
                                    try {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(parsedResult.passportUrl))
                                        context.startActivity(intent)
                                    } catch (_: Exception) {
                                        Toast.makeText(context, "Cannot open link", Toast.LENGTH_SHORT).show()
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

                // Extracted Recipe Parameters
                Text(
                    text = "EXTRACTED RECIPE PARAMETERS",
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
                        Text("DOSE (g)", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.dose,
                            onValueChange = { parsedResult = parsedResult.copy(dose = it) },
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("YIELD (ml)", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.yieldMl,
                            onValueChange = { parsedResult = parsedResult.copy(yieldMl = it) },
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("TIME (s)", fontSize = 9.sp, color = CoffeeTextMuted)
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
                        Text("GRIND", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.grindSetting,
                            onValueChange = { parsedResult = parsedResult.copy(grindSetting = it) },
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("TEMP", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.waterTemp,
                            onValueChange = { parsedResult = parsedResult.copy(waterTemp = it) },
                            placeholder = { Text("93°C", color = CoffeeTextMuted, fontSize = 11.sp) },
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

                // Tasting Notes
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
                    handleSave(parsedResult)
                },
                modifier = Modifier.testTag("btn_lens_add_confirm"),
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary)
            ) {
                Text(
                    text = "Add Coffee to Log",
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

