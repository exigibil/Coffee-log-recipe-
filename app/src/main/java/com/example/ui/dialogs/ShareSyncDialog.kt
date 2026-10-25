package com.example.ui.dialogs

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.repository.CoffeeRepository
import com.example.data.repository.ImportMode
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeePrimary
import com.example.ui.theme.CoffeeSurface
import com.example.ui.theme.CoffeeSurfaceVariant
import com.example.ui.theme.CoffeeText
import com.example.ui.theme.CoffeeTextMuted
import com.example.ui.theme.CoffeeTextSecondary
import kotlinx.coroutines.launch

@Composable
fun ShareSyncDialog(
    coffees: List<CoffeeWithRecipes>,
    roasters: List<RoasterEntity>,
    repository: CoffeeRepository,
    onDismiss: () -> Unit,
    onDataUpdated: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) } // 0: Secure Cloud Sync, 1: Export / Import

    // Sync State
    var syncPassphrase by remember { mutableStateOf("coffeelog-secret") }
    var generatedSyncPayload by remember { mutableStateOf("") }
    var importSyncPayload by remember { mutableStateOf("") }
    var importStatusMsg by remember { mutableStateOf<String?>(null) }

    // Export/Import State
    var rawImportText by remember { mutableStateOf("") }
    var importedFileName by remember { mutableStateOf<String?>(null) }
    var importedFileSize by remember { mutableStateOf<String?>(null) }
    var showExportViewer by remember { mutableStateOf(false) }
    var exportViewerFormat by remember { mutableStateOf("JSON") }
    var previewCustomFileContent by remember { mutableStateOf<String?>(null) }
    var previewCustomFileName by remember { mutableStateOf<String?>(null) }

    // Launcher to select a .json or .csv file directly from device storage
    val openFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                var fileName = "imported_file"
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && nameIndex >= 0) {
                        fileName = cursor.getString(nameIndex)
                    }
                }
                val content = context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    inputStream.bufferedReader().readText()
                } ?: ""
                rawImportText = content
                importedFileName = fileName
                val bytes = content.toByteArray().size
                importedFileSize = if (bytes < 1024) "$bytes B" else "%.1f KB".format(bytes / 1024f)
                Toast.makeText(context, "Loaded $fileName directly from device", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to read file: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    var pendingSaveData by remember { mutableStateOf("") }
    var pendingSaveMimeType by remember { mutableStateOf("application/json") }
    val directSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(pendingSaveMimeType)
    ) { uri: Uri? ->
        if (uri != null && pendingSaveData.isNotEmpty()) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                    outputStream.write(pendingSaveData.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "Saved file directly to device ✓", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to save file: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.CloudSync,
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Sync & Share Data",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeeText
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = CoffeeSurfaceVariant,
                    contentColor = CoffeePrimary,
                    indicator = { tabPositions ->
                        TabRowDefaults.SecondaryIndicator(
                            Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                            color = CoffeePrimary
                        )
                    }
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Secure Sync", fontWeight = FontWeight.SemiBold, fontSize = 13.sp) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Export & Import", fontWeight = FontWeight.SemiBold, fontSize = 13.sp) }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (selectedTab == 0) {
                    // SECURE CLOUD SYNC TAB
                    Text(
                        text = "Encrypted Cross-Device Sync",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Safely sync your coffee recipes between phones using end-to-end AES-256 encryption with a custom passphrase.",
                        fontSize = 12.sp,
                        color = CoffeeTextSecondary,
                        lineHeight = 16.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "SYNC PASSPHRASE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeTextMuted,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = syncPassphrase,
                        onValueChange = { syncPassphrase = it },
                        placeholder = { Text("Enter secret passphrase", color = CoffeeTextMuted) },
                        leadingIcon = {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = CoffeePrimary, modifier = Modifier.size(18.dp))
                        },
                        modifier = Modifier.fillMaxWidth().testTag("input_sync_passphrase"),
                        singleLine = true,
                        colors = coffeeTextFieldColors()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Action: Generate Sync Payload
                    Button(
                        onClick = {
                            scope.launch {
                                try {
                                    val payload = repository.generateEncryptedSyncPayload(syncPassphrase, coffees, roasters)
                                    generatedSyncPayload = payload
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("Encrypted Sync", payload))
                                    Toast.makeText(context, "Encrypted sync code copied! Ready to share.", Toast.LENGTH_SHORT).show()
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("btn_generate_sync"),
                        colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoffeeBackground)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Generate & Copy Sync Code", color = CoffeeBackground, fontWeight = FontWeight.Bold)
                    }

                    if (generatedSyncPayload.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CoffeeBackground, RoundedCornerShape(8.dp))
                                .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Code ready (" + generatedSyncPayload.take(24) + "…)",
                                color = CoffeePrimary,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    val sendIntent: Intent = Intent().apply {
                                        action = Intent.ACTION_SEND
                                        putExtra(Intent.EXTRA_TEXT, generatedSyncPayload)
                                        type = "text/plain"
                                    }
                                    val shareIntent = Intent.createChooser(sendIntent, "Share Coffee Sync Code")
                                    context.startActivity(shareIntent)
                                }
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Share", tint = CoffeePrimary)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "RECEIVE SYNC FROM ANOTHER DEVICE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeTextMuted,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = importSyncPayload,
                        onValueChange = { importSyncPayload = it },
                        placeholder = { Text("Paste encrypted sync code here", color = CoffeeTextMuted) },
                        modifier = Modifier.fillMaxWidth().testTag("input_paste_sync"),
                        minLines = 2,
                        maxLines = 4,
                        colors = coffeeTextFieldColors()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                scope.launch {
                                    val res = repository.importEncryptedSyncPayload(importSyncPayload, syncPassphrase, ImportMode.MERGE)
                                    if (res.isSuccess) {
                                        importStatusMsg = "Successfully merged ${res.getOrNull()} coffees!"
                                        Toast.makeText(context, importStatusMsg, Toast.LENGTH_SHORT).show()
                                        onDataUpdated()
                                    } else {
                                        importStatusMsg = "Decryption failed. Check passphrase."
                                        Toast.makeText(context, importStatusMsg, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("btn_sync_merge"),
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurfaceVariant)
                        ) {
                            Text("Merge", color = CoffeeText, fontWeight = FontWeight.SemiBold)
                        }

                        Button(
                            onClick = {
                                scope.launch {
                                    val res = repository.importEncryptedSyncPayload(importSyncPayload, syncPassphrase, ImportMode.REPLACE)
                                    if (res.isSuccess) {
                                        importStatusMsg = "Successfully replaced all with ${res.getOrNull()} coffees!"
                                        Toast.makeText(context, importStatusMsg, Toast.LENGTH_SHORT).show()
                                        onDataUpdated()
                                    } else {
                                        importStatusMsg = "Decryption failed. Check passphrase."
                                        Toast.makeText(context, importStatusMsg, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("btn_sync_replace"),
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary)
                        ) {
                            Text("Replace All", color = CoffeeBackground, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (importStatusMsg != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(text = importStatusMsg!!, color = CoffeePrimary, fontSize = 12.sp)
                    }

                } else {
                    // EXPORT & IMPORT (JSON / CSV)
                    Text(
                        text = "Backup & Export Files",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeePrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Inspect the export file directly, save real .json / .csv files to your device, or share as documents.",
                        fontSize = 12.sp,
                        color = CoffeeTextSecondary,
                        lineHeight = 16.sp
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Primary Button: View & Inspect Export File
                    Button(
                        onClick = {
                            exportViewerFormat = "JSON"
                            previewCustomFileContent = null
                            previewCustomFileName = null
                            showExportViewer = true
                        },
                        modifier = Modifier.fillMaxWidth().testTag("btn_view_export_file"),
                        colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary)
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoffeeBackground)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("View & Inspect Export File", color = CoffeeBackground, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Direct File Save buttons (.JSON & .CSV)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    pendingSaveMimeType = "application/json"
                                    pendingSaveData = repository.exportToJSON(coffees, roasters)
                                    directSaveLauncher.launch("coffee_recipes_${System.currentTimeMillis()}.json")
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("btn_save_json_file"),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CoffeeText)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoffeePrimary)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save .JSON", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }

                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    pendingSaveMimeType = "text/csv"
                                    pendingSaveData = repository.exportToCSV(coffees)
                                    directSaveLauncher.launch("coffee_recipes_${System.currentTimeMillis()}.csv")
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("btn_save_csv_file"),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CoffeeText)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoffeePrimary)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save .CSV", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Quick copy text buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    val json = repository.exportToJSON(coffees, roasters)
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("Coffee Log JSON", json))
                                    Toast.makeText(context, "JSON copied to clipboard! (${coffees.size} coffees)", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("btn_export_json")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp), tint = CoffeeTextMuted)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copy JSON", fontSize = 11.sp, color = CoffeeTextSecondary)
                        }

                        TextButton(
                            onClick = {
                                scope.launch {
                                    val csv = repository.exportToCSV(coffees)
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("Coffee Log CSV", csv))
                                    Toast.makeText(context, "CSV copied to clipboard!", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("btn_export_csv")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp), tint = CoffeeTextMuted)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copy CSV", fontSize = 11.sp, color = CoffeeTextSecondary)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "IMPORT RECIPES FROM FILE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = CoffeeTextMuted,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))

                    // Choose file from device
                    OutlinedButton(
                        onClick = {
                            openFileLauncher.launch(arrayOf("application/json", "text/csv", "text/plain", "*/*"))
                        },
                        modifier = Modifier.fillMaxWidth().testTag("btn_pick_import_file"),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CoffeePrimary)
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoffeePrimary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Select File from Device (.json / .csv)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    if (importedFileName != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CoffeeBackground, RoundedCornerShape(8.dp))
                                .border(1.dp, CoffeeBorder, RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = importedFileName!!,
                                    color = CoffeePrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Size: ${importedFileSize ?: "Ready"} • Tap Merge or Replace below",
                                    color = CoffeeTextMuted,
                                    fontSize = 10.sp
                                )
                            }

                            TextButton(
                                onClick = {
                                    previewCustomFileContent = rawImportText
                                    previewCustomFileName = importedFileName
                                    showExportViewer = true
                                },
                                modifier = Modifier.testTag("btn_preview_picked_file")
                            ) {
                                Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(14.dp), tint = CoffeePrimary)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Preview", fontSize = 11.sp, color = CoffeePrimary)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = rawImportText,
                        onValueChange = {
                            rawImportText = it
                            if (importedFileName != null && it != rawImportText) {
                                importedFileName = null
                            }
                        },
                        placeholder = { Text("Or paste JSON or CSV data here…", color = CoffeeTextMuted, fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth().testTag("input_raw_import"),
                        minLines = 3,
                        maxLines = 5,
                        colors = coffeeTextFieldColors()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                scope.launch {
                                    val res = repository.importData(rawImportText, ImportMode.MERGE)
                                    if (res.isSuccess) {
                                        Toast.makeText(context, "Imported ${res.getOrNull()} coffees (Merged)!", Toast.LENGTH_SHORT).show()
                                        onDataUpdated()
                                        onDismiss()
                                    } else {
                                        Toast.makeText(context, "Import failed: ${res.exceptionOrNull()?.message}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("btn_import_merge"),
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurfaceVariant)
                        ) {
                            Text("Merge", color = CoffeeText, fontWeight = FontWeight.SemiBold)
                        }

                        Button(
                            onClick = {
                                scope.launch {
                                    val res = repository.importData(rawImportText, ImportMode.REPLACE)
                                    if (res.isSuccess) {
                                        Toast.makeText(context, "Replaced with ${res.getOrNull()} coffees!", Toast.LENGTH_SHORT).show()
                                        onDataUpdated()
                                        onDismiss()
                                    } else {
                                        Toast.makeText(context, "Import failed: ${res.exceptionOrNull()?.message}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("btn_import_replace"),
                            colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary)
                        ) {
                            Text("Replace All", color = CoffeeBackground, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = CoffeeTextSecondary)
            }
        }
    )

    if (showExportViewer) {
        ExportFileViewerDialog(
            coffees = coffees,
            roasters = roasters,
            repository = repository,
            initialFormat = exportViewerFormat,
            customContent = previewCustomFileContent,
            customTitle = previewCustomFileName?.let { "File Preview: $it" },
            onDismiss = { showExportViewer = false }
        )
    }
}
