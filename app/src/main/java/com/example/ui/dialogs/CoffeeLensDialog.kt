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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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

@Composable
fun CoffeeLensDialog(
    onDismiss: () -> Unit,
    onSave: (ParsedLensResult) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val cameraHelper = remember { CameraHelper(context) }
    var isLiveCameraActive by remember { mutableStateOf(false) }
    var isTorchEnabled by remember { mutableStateOf(false) }

    var rawText by remember {
        mutableStateOf(
            "Guido Coffee Roasters\n" +
            "Kenya Kagumo\n" +
            "Origin: Kenya · Kirinyaga 1600–1800m\n" +
            "Process: Washed · Variety: SL28, SL34\n" +
            "Notes: Almond, blackberry, pomegranate\n" +
            "Dose: 18.2g Yield: 40ml Time: 27s Grind: 1.2"
        )
    }
    var parsedResult by remember { mutableStateOf(CoffeeLensParser.parse(rawText)) }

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

    // Android Zero-Permission Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            cameraHelper.scanTextFromUri(
                uri = uri,
                onSuccess = { recognizedText ->
                    if (recognizedText.isNotBlank()) {
                        rawText = recognizedText
                        parsedResult = CoffeeLensParser.parse(recognizedText)
                        Toast.makeText(context, "Text scanned from photo ✓", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "No text detected in selected image", Toast.LENGTH_SHORT).show()
                    }
                },
                onError = {
                    Toast.makeText(context, "Could not read text from image", Toast.LENGTH_SHORT).show()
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
                        text = "CameraX label OCR & recipe rule extraction",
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
                                        parsedResult = CoffeeLensParser.parse(text)
                                    },
                                    onError = {
                                        Log.e("CoffeeLens", "Camera error", it)
                                    }
                                )
                                previewView
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        // UI Overlay highlighting detected coffee fields & Save to Log action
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
                                onSave(parsedResult)
                            },
                            onOpenDetails = {
                                // Close live camera to view and fine-tune form fields below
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

                // Action Buttons: Live Camera & Photo Picker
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

                    Button(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("btn_lens_pick_photo"),
                        colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurfaceVariant)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoffeeText)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pick Photo", color = CoffeeText, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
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
                        parsedResult = CoffeeLensParser.parse(rawText)
                    }
                    SamplePresetChip("Mabo Condor (18.2g, 40ml, 35s, 1.1)") {
                        rawText = "Mabo Condor Project\nColombia · Tolima/Huila 1700m\nWashed Caturra, Castillo\nVanilla, caramel, orange, mandarin\n18.2g, 40ml, 35s, grind 1.1"
                        parsedResult = CoffeeLensParser.parse(rawText)
                    }
                    SamplePresetChip("Upgraded Diego (18.2g, 6.5 SSP burrs)") {
                        rawText = "Guido Diego Bermudez\nColombia Cauca 1800m\nThermal Shock Castillo\nRaspberry, grenadine\nUpgraded SSP burrs\n18.2g, 40ml, 6.5 grind"
                        parsedResult = CoffeeLensParser.parse(rawText)
                    }
                    SamplePresetChip("Arusha Rwanda (18.2g, 23s, 6 grind)") {
                        rawText = "Arusha Roastery\nRwanda Musozi 1900m\nNatural Red Bourbon\nStrawberry, pomelo\n18.2g, 40ml, 23s, 6 grind"
                        parsedResult = CoffeeLensParser.parse(rawText)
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
                        parsedResult = CoffeeLensParser.parse(it)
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
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                    }
                    Column(modifier = Modifier.weight(1.5f)) {
                        Text("NAME", fontSize = 9.sp, color = CoffeeTextMuted)
                        OutlinedTextField(
                            value = parsedResult.name,
                            onValueChange = { parsedResult = parsedResult.copy(name = it) },
                            singleLine = true,
                            colors = coffeeTextFieldColors()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Origin
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text("ORIGIN", fontSize = 9.sp, color = CoffeeTextMuted)
                    OutlinedTextField(
                        value = parsedResult.origin,
                        onValueChange = { parsedResult = parsedResult.copy(origin = it) },
                        modifier = Modifier.fillMaxWidth(),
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

                // Heuristic Numeric Parameters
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
                onClick = { onSave(parsedResult) },
                modifier = Modifier.testTag("btn_lens_add_confirm"),
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary)
            ) {
                Text("Add to Coffee Log", color = CoffeeBackground, fontWeight = FontWeight.Bold)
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

