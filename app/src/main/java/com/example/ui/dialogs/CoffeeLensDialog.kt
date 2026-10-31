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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoLibrary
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.ParsedLensResult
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Delete
import com.example.util.CameraHelper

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
    onOpenBatchScan: (() -> Unit)? = null
) {
    val handleSaveNew = onSave ?: onSaveNew
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val cameraHelper = remember { CameraHelper(context) }
    var isLiveCameraActive by remember { mutableStateOf(false) }
    var isTorchEnabled by remember { mutableStateOf(false) }

    var lensMode by remember { mutableStateOf(LensMode.ADD_NEW) }
    var selectedCoffeeId by remember { mutableStateOf<String?>(null) }
    var coffeeDropdownExpanded by remember { mutableStateOf(false) }

    var rawText by remember { mutableStateOf("") }
    var parsedResult by remember { mutableStateOf(ParsedLensResult()) }

    var sideAUri by remember { mutableStateOf<Uri?>(null) }
    var sideBUri by remember { mutableStateOf<Uri?>(null) }
    var rawTextA by remember { mutableStateOf("") }
    var rawTextB by remember { mutableStateOf("") }

    val knownRoasterNames = remember(allCoffees, allRoasters) {
        val fromCoffees = allCoffees.map { it.coffee.roaster }.filter { it.isNotBlank() }
        val fromEntities = allRoasters.map { it.name }.filter { it.isNotBlank() }
        (fromCoffees + fromEntities).distinct()
    }

    fun runParse(text: String): ParsedLensResult {
        return CoffeeLensParser.parse(text, knownRoasterNames, allCoffees)
    }

    fun updateCombinedText(textA: String, textB: String) {
        val combined = listOf(textA, textB).filter { it.isNotBlank() }.joinToString("\n\n")
        rawText = combined
        parsedResult = runParse(combined)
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

    // Android Zero-Permission Photo Pickers for Side A and Side B
    val photoPickerSideALauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            sideAUri = uri
            cameraHelper.scanTextFromUri(
                uri = uri,
                onSuccess = { recognizedText ->
                    rawTextA = recognizedText
                    updateCombinedText(rawTextA, rawTextB)
                    Toast.makeText(context, "Side A scanned ✓", Toast.LENGTH_SHORT).show()
                },
                onError = {
                    Toast.makeText(context, "Could not read Side A image", Toast.LENGTH_SHORT).show()
                }
            )
        }
    }

    val photoPickerSideBLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            sideBUri = uri
            cameraHelper.scanTextFromUri(
                uri = uri,
                onSuccess = { recognizedText ->
                    rawTextB = recognizedText
                    updateCombinedText(rawTextA, rawTextB)
                    Toast.makeText(context, "Side B scanned ✓", Toast.LENGTH_SHORT).show()
                },
                onError = {
                    Toast.makeText(context, "Could not read Side B image", Toast.LENGTH_SHORT).show()
                }
            )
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
                                if (selectedCoffeeId == null && autoMatchedCoffee != null) {
                                    selectedCoffeeId = autoMatchedCoffee.coffee.id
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
                                    .clickable { coffeeDropdownExpanded = true }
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
                                    if (activeSelectedCoffee != null) {
                                        Text(
                                            text = "Current: ${activeSelectedCoffee.coffee.displayOrigin.ifBlank { "No origin" }} · ${activeSelectedCoffee.recipes.size} existing recipe(s)",
                                            color = CoffeeTextSecondary,
                                            fontSize = 11.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = CoffeePrimary)
                            }
                        }

                        DropdownMenu(
                            expanded = coffeeDropdownExpanded,
                            onDismissRequest = { coffeeDropdownExpanded = false },
                            modifier = Modifier.background(CoffeeSurfaceVariant).fillMaxWidth(0.85f)
                        ) {
                            allCoffees.forEach { item ->
                                val isSelected = item.coffee.id == (selectedCoffeeId ?: activeSelectedCoffee?.coffee?.id)
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = "${item.coffee.roaster} - ${item.coffee.name}",
                                                color = if (isSelected) CoffeePrimary else CoffeeText,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                            )
                                            Text(
                                                text = "${item.coffee.displayOrigin} (${item.recipes.size} recipe${if (item.recipes.size != 1) "s" else ""})",
                                                color = CoffeeTextMuted,
                                                fontSize = 11.sp
                                            )
                                        }
                                    },
                                    onClick = {
                                        selectedCoffeeId = item.coffee.id
                                        coffeeDropdownExpanded = false
                                    }
                                )
                            }
                        }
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
                        Text("• 16 – 20: Grams (Dose)", fontSize = 11.sp, color = CoffeeTextSecondary)
                        Text("• 30 – 45: Milliliters (Yield)", fontSize = 11.sp, color = CoffeeTextSecondary)
                        Text("• 23 – 40: Seconds (Brew time)", fontSize = 11.sp, color = CoffeeTextSecondary)
                        Text("• 0.1 – 19: Grind settings (Standard / Upgraded)", fontSize = 11.sp, color = CoffeeTextSecondary)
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
                                        parsedResult = runParse(text)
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
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                if (isLiveCameraActive) {
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Action Buttons: Live Camera & Dual Photo Upload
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
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp), tint = if (isLiveCameraActive) CoffeePrimary else CoffeeBackground)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isLiveCameraActive) "Stop Camera" else "Live Camera",
                            color = if (isLiveCameraActive) CoffeePrimary else CoffeeBackground,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }

                    if (onOpenBatchScan != null) {
                        Button(
                            onClick = onOpenBatchScan,
                            modifier = Modifier.weight(1f).testTag("btn_lens_switch_batch"),
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurfaceVariant)
                        ) {
                            Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoffeePrimary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Batch Upload", color = CoffeePrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Dual Bag Side Photos: Side A & Side B (Optional)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Side A (Front)
                    Button(
                        onClick = {
                            photoPickerSideALauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("btn_lens_pick_side_a"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (sideAUri != null) CoffeePrimary.copy(alpha = 0.15f) else CoffeeSurfaceVariant
                        ),
                        border = if (sideAUri != null) androidx.compose.foundation.BorderStroke(1.dp, CoffeePrimary) else null
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (sideAUri != null) Icons.Default.Check else Icons.Default.PhotoLibrary,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = if (sideAUri != null) CoffeePrimary else CoffeeText
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (sideAUri != null) "Side A ✓" else "Side A (Front)",
                                    color = if (sideAUri != null) CoffeePrimary else CoffeeText,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                            Text(
                                text = "Roaster, farm, name",
                                color = CoffeeTextMuted,
                                fontSize = 9.sp
                            )
                        }
                    }

                    // Side B (Back - Optional)
                    Button(
                        onClick = {
                            photoPickerSideBLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("btn_lens_pick_side_b"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (sideBUri != null) CoffeePrimary.copy(alpha = 0.15f) else CoffeeSurfaceVariant
                        ),
                        border = if (sideBUri != null) androidx.compose.foundation.BorderStroke(1.dp, CoffeePrimary) else null
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (sideBUri != null) Icons.Default.Check else Icons.Default.PhotoLibrary,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = if (sideBUri != null) CoffeePrimary else CoffeeTextSecondary
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (sideBUri != null) "Side B ✓" else "Side B (Back)",
                                    color = if (sideBUri != null) CoffeePrimary else CoffeeTextSecondary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                            Text(
                                text = "Recipe & notes · Optional",
                                color = CoffeeTextMuted,
                                fontSize = 9.sp
                            )
                        }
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
                        rawText = "Guido Coffee Roasters\nKenya Kagumo\nOrigin: Kenya · Kirinyaga 1600–1800m\nProcess: Washed · Variety: SL28, SL34\nNotes: Almond, blackberry, pomegranate\nDose: 18.2g Yield: 40ml Time: 27s Grind: 1.2"
                        parsedResult = runParse(rawText)
                    }
                    SamplePresetChip("Mabo Condor (18.2g, 40ml, 35s, 1.1)") {
                        rawText = "Mabo Condor Project\nColombia · Tolima/Huila 1700m\nWashed Caturra, Castillo\nVanilla, caramel, orange, mandarin\n18.2g, 40ml, 35s, grind 1.1"
                        parsedResult = runParse(rawText)
                    }
                    SamplePresetChip("Upgraded Diego (18.2g, 6.5 SSP burrs)") {
                        rawText = "Guido Diego Bermudez\nColombia Cauca 1800m\nThermal Shock Castillo\nRaspberry, grenadine\nUpgraded SSP burrs\n18.2g, 40ml, 6.5 grind"
                        parsedResult = runParse(rawText)
                    }
                    SamplePresetChip("Arusha Rwanda (18.2g, 23s, 6 grind)") {
                        rawText = "Arusha Roastery\nRwanda Musozi 1900m\nNatural Red Bourbon\nStrawberry, pomelo\n18.2g, 40ml, 23s, 6 grind"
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

                // Detected Fields Card
                Text(
                    text = "DETECTED COFFEE & RECIPE",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeePrimary,
                    letterSpacing = 0.5.sp
                )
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
                            placeholder = { Text("e.g. Roaster", color = CoffeeTextMuted) },
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                    }
                    Column(modifier = Modifier.weight(1.5f)) {
                        Text("NAME", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.name,
                            onValueChange = { parsedResult = parsedResult.copy(name = it) },
                            placeholder = { Text("e.g. Coffee name", color = CoffeeTextMuted) },
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Origin split into Origin Country & Zone / County
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ORIGIN COUNTRY", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.originCountry,
                            onValueChange = {
                                val c = it
                                val full = if (c.isNotBlank() && parsedResult.originZone.isNotBlank()) {
                                    "$c · ${parsedResult.originZone}"
                                } else c.ifBlank { parsedResult.originZone }
                                parsedResult = parsedResult.copy(originCountry = c, origin = full)
                            },
                            placeholder = { Text("e.g. Ethiopia", color = CoffeeTextMuted) },
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                    }
                    Column(modifier = Modifier.weight(1.2f)) {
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
                            placeholder = { Text("e.g. Sidamo, Pijao", color = CoffeeTextMuted) },
                            singleLine = true,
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

                Spacer(modifier = Modifier.height(8.dp))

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
                        Text("DOSE (16–20g)", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.dose,
                            onValueChange = { parsedResult = parsedResult.copy(dose = it) },
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("YIELD (30–45ml)", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.yieldMl,
                            onValueChange = { parsedResult = parsedResult.copy(yieldMl = it) },
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("TIME (23–40s)", fontSize = 9.sp, color = CoffeeTextMuted)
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
                        Text("GRIND (0.1–19)", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.grindSetting,
                            onValueChange = { parsedResult = parsedResult.copy(grindSetting = it) },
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
