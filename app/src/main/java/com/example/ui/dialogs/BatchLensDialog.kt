package com.example.ui.dialogs

import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.lens.CoffeeLensParser
import com.example.data.lens.ParsedLensResult
import com.example.ui.components.EditableTextCell
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.local.entity.RoasterEntity
import com.example.util.CameraHelper
import kotlinx.coroutines.launch
import java.util.UUID

data class BatchScannedItem(
    val tempId: String = UUID.randomUUID().toString(),
    var isSelected: Boolean = true,
    var roaster: String = "Unlabeled",
    var name: String = "",
    var originCountry: String = "",
    var originZone: String = "",
    var farm: String = "",
    var altitude: String = "",
    var process: String = "Washed",
    var variety: String = "",
    var dose: String = "18.2",
    var yieldMl: String = "40",
    var time: String = "28",
    var grindSetting: String = "1.2",
    var grinder: String = "Eureka Mignon Specialita",
    var grinderType: String = "Standard",
    var machine: String = "Lelit Bianca V3",
    var roast: String = "Medium",
    var notes: String = ""
) {
    fun toParsedLensResult(): ParsedLensResult {
        val fullOrigin = if (originCountry.isNotBlank() && originZone.isNotBlank()) {
            "$originCountry · $originZone"
        } else originCountry.ifBlank { originZone }
        return ParsedLensResult(
            roaster = roaster.ifBlank { "Unlabeled" },
            name = name.ifBlank { "Scanned Coffee" },
            origin = fullOrigin,
            originCountry = originCountry,
            originZone = originZone,
            farm = farm,
            altitude = altitude,
            process = process,
            variety = variety,
            dose = dose,
            yieldMl = yieldMl,
            time = time,
            grindSetting = grindSetting,
            grinder = grinder,
            grinderType = grinderType,
            machine = machine,
            roast = roast,
            notes = notes
        )
    }
}

@Composable
fun BatchLensDialog(
    allCoffees: List<CoffeeWithRecipes> = emptyList(),
    allRoasters: List<RoasterEntity> = emptyList(),
    onDismiss: () -> Unit,
    onConfirmImport: (List<ParsedLensResult>) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cameraHelper = remember { CameraHelper(context) }

    val knownRoasters = remember(allCoffees, allRoasters) {
        val fromCoffees = allCoffees.map { it.coffee.roaster }.filter { it.isNotBlank() }
        val fromEntities = allRoasters.map { it.name }.filter { it.isNotBlank() }
        (fromCoffees + fromEntities).distinct()
    }

    val batchItems = remember { mutableStateListOf<BatchScannedItem>() }
    var isScanning by remember { mutableStateOf(false) }
    var scanProgress by remember { mutableFloatStateOf(0f) }
    var currentScanningIndex by remember { mutableIntStateOf(0) }
    var totalScanningCount by remember { mutableIntStateOf(0) }
    var scanningStatusText by remember { mutableStateOf("Processing...") }

    // Mode 1: Multiple photos (each containing a coffee label)
    val multiplePhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult

        scope.launch {
            try {
                isScanning = true
                totalScanningCount = uris.size
                currentScanningIndex = 0
                scanningStatusText = "Scanning ${uris.size} photos..."

                for ((idx, uri) in uris.withIndex()) {
                    currentScanningIndex = idx + 1
                    scanProgress = (idx + 1).toFloat() / uris.size

                    val recognized = cameraHelper.scanTextFromUriAwait(uri)
                    if (recognized.isNotBlank()) {
                        val parsed = CoffeeLensParser.parse(recognized, knownRoasters, allCoffees)
                        batchItems.add(
                            BatchScannedItem(
                                roaster = parsed.roaster.ifBlank { "Unlabeled" },
                                name = parsed.name.ifBlank { "Scanned Coffee #${batchItems.size + 1}" },
                                originCountry = parsed.originCountry,
                                originZone = parsed.originZone,
                                farm = parsed.farm,
                                altitude = parsed.altitude,
                                process = parsed.process.ifBlank { "Washed" },
                                variety = parsed.variety,
                                dose = parsed.dose.ifBlank { "18.2" },
                                yieldMl = parsed.yieldMl.ifBlank { "40" },
                                time = parsed.time.ifBlank { "28" },
                                grindSetting = parsed.grindSetting.ifBlank { "1.2" },
                                notes = parsed.notes
                            )
                        )
                    }
                }

                Toast.makeText(context, "Scanned ${batchItems.size} coffees from photos", Toast.LENGTH_SHORT).show()
            } catch (t: Throwable) {
                Log.e("BatchLensDialog", "Error in batch photo scanning", t)
                Toast.makeText(context, "Error processing photos", Toast.LENGTH_SHORT).show()
            } finally {
                isScanning = false
            }
        }
    }

    // Mode 2: Single photo containing multiple labels
    val singlePhotoMultiLabelPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult

        scope.launch {
            try {
                isScanning = true
                totalScanningCount = 1
                currentScanningIndex = 1
                scanProgress = 0.4f
                scanningStatusText = "Scanning multi-label image..."

                val recognized = cameraHelper.scanTextFromUriAwait(uri)
                if (recognized.isNotBlank()) {
                    val parsedList = CoffeeLensParser.parseMultipleLabels(recognized, knownRoasters, allCoffees)
                    parsedList.forEach { parsed ->
                        batchItems.add(
                            BatchScannedItem(
                                roaster = parsed.roaster.ifBlank { "Unlabeled" },
                                name = parsed.name.ifBlank { "Scanned Coffee #${batchItems.size + 1}" },
                                originCountry = parsed.originCountry,
                                originZone = parsed.originZone,
                                farm = parsed.farm,
                                altitude = parsed.altitude,
                                process = parsed.process.ifBlank { "Washed" },
                                variety = parsed.variety,
                                dose = parsed.dose.ifBlank { "18.2" },
                                yieldMl = parsed.yieldMl.ifBlank { "40" },
                                time = parsed.time.ifBlank { "28" },
                                grindSetting = parsed.grindSetting.ifBlank { "1.2" },
                                notes = parsed.notes
                            )
                        )
                    }
                    Toast.makeText(context, "Detected ${parsedList.size} labels from photo", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "No text recognized in image", Toast.LENGTH_SHORT).show()
                }
            } catch (t: Throwable) {
                Log.e("BatchLensDialog", "Error scanning multi-label image", t)
                Toast.makeText(context, "Error processing photo", Toast.LENGTH_SHORT).show()
            } finally {
                scanProgress = 1f
                isScanning = false
            }
        }
    }

    val selectedCount = batchItems.count { it.isSelected }

    AlertDialog(
        onDismissRequest = {
            if (!isScanning) onDismiss()
        },
        containerColor = CoffeeSurface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = null,
                        tint = CoffeePrimary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Batch Label Scanner",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoffeeText
                        )
                        Text(
                            text = "Upload photos from multiple roasters & review table",
                            fontSize = 11.sp,
                            color = CoffeeTextSecondary
                        )
                    }
                }
                if (!isScanning) {
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = CoffeeTextSecondary)
                    }
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Scanning Progress Banner
                if (isScanning) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CoffeeSurfaceVariant, RoundedCornerShape(8.dp))
                            .border(1.dp, CoffeePrimary, RoundedCornerShape(8.dp))
                            .padding(12.dp)
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = CoffeePrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Scanning label $currentScanningIndex of $totalScanningCount with on-device OCR…",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CoffeeText
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { scanProgress },
                                modifier = Modifier.fillMaxWidth().height(6.dp),
                                color = CoffeePrimary,
                                trackColor = CoffeeBorder
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Dual Mode Controls row
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                multiplePhotoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isScanning,
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("btn_batch_upload_photos")
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoffeeBackground)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Multiple Photos (1/bag)",
                                color = CoffeeBackground,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }

                        Button(
                            onClick = {
                                singlePhotoMultiLabelPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isScanning,
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurfaceVariant),
                            border = androidx.compose.foundation.BorderStroke(1.dp, CoffeeBorder),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("btn_single_photo_multi_labels")
                        ) {
                            Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoffeePrimary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "1 Photo (Many Bags)",
                                color = CoffeePrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }

                        if (batchItems.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    val allSelected = batchItems.all { it.isSelected }
                                    batchItems.forEachIndexed { i, item ->
                                        batchItems[i] = item.copy(isSelected = !allSelected)
                                    }
                                }
                            ) {
                                Text(
                                    text = if (batchItems.all { it.isSelected }) "Deselect All" else "Select All",
                                    color = CoffeePrimary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Table / Preview area
                if (batchItems.isEmpty() && !isScanning) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .background(CoffeeSurfaceVariant, RoundedCornerShape(10.dp))
                            .border(1.dp, CoffeeBorder, RoundedCornerShape(10.dp))
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.Layers,
                                contentDescription = null,
                                tint = CoffeeTextMuted,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No photos scanned yet",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoffeeText
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tap 'Select Photos' above to pick up to 20 bag labels from any roasters. Each photo will be parsed into an editable preview row.",
                                fontSize = 12.sp,
                                color = CoffeeTextSecondary,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                } else if (batchItems.isNotEmpty()) {
                    val hScroll = rememberScrollState()

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                            .background(CoffeeBackground, RoundedCornerShape(8.dp))
                    ) {
                        Column(modifier = Modifier.horizontalScroll(hScroll)) {
                            // Header Row
                            Row(
                                modifier = Modifier
                                    .background(CoffeeSurfaceVariant)
                                    .border(0.5.dp, CoffeeBorder)
                                    .padding(vertical = 8.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.width(44.dp)) {
                                    Text("SELECT", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CoffeeTextMuted)
                                }
                                Box(modifier = Modifier.width(130.dp).padding(horizontal = 4.dp)) {
                                    Text("ROASTER", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CoffeeTextMuted)
                                }
                                Box(modifier = Modifier.width(140.dp).padding(horizontal = 4.dp)) {
                                    Text("COFFEE NAME", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CoffeeTextMuted)
                                }
                                Box(modifier = Modifier.width(110.dp).padding(horizontal = 4.dp)) {
                                    Text("COUNTRY", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CoffeeTextMuted)
                                }
                                Box(modifier = Modifier.width(120.dp).padding(horizontal = 4.dp)) {
                                    Text("REGION", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CoffeeTextMuted)
                                }
                                Box(modifier = Modifier.width(120.dp).padding(horizontal = 4.dp)) {
                                    Text("FARM / ESTATE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CoffeeTextMuted)
                                }
                                Box(modifier = Modifier.width(90.dp).padding(horizontal = 4.dp)) {
                                    Text("ALTITUDE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CoffeeTextMuted)
                                }
                                Box(modifier = Modifier.width(100.dp).padding(horizontal = 4.dp)) {
                                    Text("PROCESS", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CoffeeTextMuted)
                                }
                                Box(modifier = Modifier.width(110.dp).padding(horizontal = 4.dp)) {
                                    Text("VARIETY", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CoffeeTextMuted)
                                }
                                Box(modifier = Modifier.width(70.dp).padding(horizontal = 4.dp)) {
                                    Text("DOSE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CoffeeTextMuted)
                                }
                                Box(modifier = Modifier.width(70.dp).padding(horizontal = 4.dp)) {
                                    Text("YIELD", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CoffeeTextMuted)
                                }
                                Box(modifier = Modifier.width(70.dp).padding(horizontal = 4.dp)) {
                                    Text("TIME", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CoffeeTextMuted)
                                }
                                Box(modifier = Modifier.width(70.dp).padding(horizontal = 4.dp)) {
                                    Text("GRIND", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CoffeeTextMuted)
                                }
                                Box(modifier = Modifier.width(50.dp)) {
                                    Text("DEL", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CoffeeTextMuted)
                                }
                            }

                            // Editable Data Rows
                            LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                                itemsIndexed(batchItems, key = { _, it -> it.tempId }) { index, item ->
                                    Row(
                                        modifier = Modifier
                                            .border(0.5.dp, CoffeeBorder.copy(alpha = 0.5f))
                                            .background(if (item.isSelected) CoffeeSurface else CoffeeSurfaceVariant.copy(alpha = 0.3f))
                                            .padding(vertical = 4.dp, horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Checkbox
                                        Box(modifier = Modifier.width(44.dp)) {
                                            Checkbox(
                                                checked = item.isSelected,
                                                onCheckedChange = { chk ->
                                                    batchItems[index] = item.copy(isSelected = chk)
                                                },
                                                colors = CheckboxDefaults.colors(
                                                    checkedColor = CoffeePrimary,
                                                    uncheckedColor = CoffeeBorder
                                                )
                                            )
                                        }

                                        // Roaster
                                        Box(modifier = Modifier.width(130.dp).padding(horizontal = 4.dp)) {
                                            EditableTextCell(
                                                value = item.roaster,
                                                label = "Roaster",
                                                onValueChange = { batchItems[index] = item.copy(roaster = it) }
                                            )
                                        }

                                        // Name
                                        Box(modifier = Modifier.width(140.dp).padding(horizontal = 4.dp)) {
                                            EditableTextCell(
                                                value = item.name,
                                                label = "Name",
                                                onValueChange = { batchItems[index] = item.copy(name = it) }
                                            )
                                        }

                                        // Country
                                        Box(modifier = Modifier.width(110.dp).padding(horizontal = 4.dp)) {
                                            EditableTextCell(
                                                value = item.originCountry,
                                                label = "Country",
                                                onValueChange = { batchItems[index] = item.copy(originCountry = it) }
                                            )
                                        }

                                        // Region
                                        Box(modifier = Modifier.width(120.dp).padding(horizontal = 4.dp)) {
                                            EditableTextCell(
                                                value = item.originZone,
                                                label = "Region",
                                                onValueChange = { batchItems[index] = item.copy(originZone = it) }
                                            )
                                        }

                                        // Farm
                                        Box(modifier = Modifier.width(120.dp).padding(horizontal = 4.dp)) {
                                            EditableTextCell(
                                                value = item.farm,
                                                label = "Farm",
                                                onValueChange = { batchItems[index] = item.copy(farm = it) }
                                            )
                                        }

                                        // Altitude
                                        Box(modifier = Modifier.width(90.dp).padding(horizontal = 4.dp)) {
                                            EditableTextCell(
                                                value = item.altitude,
                                                label = "Altitude",
                                                onValueChange = { batchItems[index] = item.copy(altitude = it) }
                                            )
                                        }

                                        // Process
                                        Box(modifier = Modifier.width(100.dp).padding(horizontal = 4.dp)) {
                                            EditableTextCell(
                                                value = item.process,
                                                label = "Process",
                                                onValueChange = { batchItems[index] = item.copy(process = it) }
                                            )
                                        }

                                        // Variety
                                        Box(modifier = Modifier.width(110.dp).padding(horizontal = 4.dp)) {
                                            EditableTextCell(
                                                value = item.variety,
                                                label = "Variety",
                                                onValueChange = { batchItems[index] = item.copy(variety = it) }
                                            )
                                        }

                                        // Dose
                                        Box(modifier = Modifier.width(70.dp).padding(horizontal = 4.dp)) {
                                            EditableTextCell(
                                                value = item.dose,
                                                label = "Dose",
                                                onValueChange = { batchItems[index] = item.copy(dose = it) }
                                            )
                                        }

                                        // Yield
                                        Box(modifier = Modifier.width(70.dp).padding(horizontal = 4.dp)) {
                                            EditableTextCell(
                                                value = item.yieldMl,
                                                label = "Yield",
                                                onValueChange = { batchItems[index] = item.copy(yieldMl = it) }
                                            )
                                        }

                                        // Time
                                        Box(modifier = Modifier.width(70.dp).padding(horizontal = 4.dp)) {
                                            EditableTextCell(
                                                value = item.time,
                                                label = "Time",
                                                onValueChange = { batchItems[index] = item.copy(time = it) }
                                            )
                                        }

                                        // Grind
                                        Box(modifier = Modifier.width(70.dp).padding(horizontal = 4.dp)) {
                                            EditableTextCell(
                                                value = item.grindSetting,
                                                label = "Grind",
                                                onValueChange = { batchItems[index] = item.copy(grindSetting = it) }
                                            )
                                        }

                                        // Delete action
                                        Box(modifier = Modifier.width(50.dp)) {
                                            IconButton(
                                                onClick = { batchItems.removeAt(index) },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Remove row",
                                                    tint = CoffeeTextMuted,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val toImport = batchItems.filter { it.isSelected }.map { it.toParsedLensResult() }
                    if (toImport.isNotEmpty()) {
                        onConfirmImport(toImport)
                    }
                },
                enabled = selectedCount > 0 && !isScanning,
                colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary),
                modifier = Modifier.testTag("btn_confirm_batch_import")
            ) {
                Text(
                    text = if (selectedCount > 0) "Import Selected ($selectedCount)" else "Import",
                    color = CoffeeBackground,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isScanning
            ) {
                Text("Cancel", color = CoffeeTextSecondary)
            }
        }
    )
}
