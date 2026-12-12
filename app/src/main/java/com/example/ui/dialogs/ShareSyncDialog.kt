package com.example.ui.dialogs

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.example.ui.components.CoffeeAlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.ui.components.coffeeTextFieldColors
import com.example.data.repository.CoffeeRepository
import com.example.data.repository.ImportMode
import com.example.ui.theme.CoffeeBackground
import com.example.ui.theme.CoffeeBorder
import com.example.ui.theme.CoffeeOnPrimary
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
    mergeDuplicatesStatus: String? = null,
    onScanDuplicateCoffees: () -> Unit = {},
    onBackToSettings: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onDataUpdated: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var rawImportText by remember { mutableStateOf("") }
    var importedFileName by remember { mutableStateOf<String?>(null) }
    var importedFileSize by remember { mutableStateOf<String?>(null) }
    var showExportViewer by remember { mutableStateOf(false) }
    var previewCustomFileContent by remember { mutableStateOf<String?>(null) }
    var previewCustomFileName by remember { mutableStateOf<String?>(null) }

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
                Toast.makeText(context, "Loaded $fileName", Toast.LENGTH_SHORT).show()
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
                Toast.makeText(context, "Saved file directly to device", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to save file: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    CoffeeAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoffeeSurface,
        modifier = Modifier.testTag("dialog_export_import"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (onBackToSettings != null) {
                    IconButton(
                        onClick = onBackToSettings,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_back_export_import_to_settings")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Settings",
                            tint = CoffeeText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Icon(
                    imageVector = Icons.Default.Description,
                    contentDescription = null,
                    tint = CoffeePrimary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Export & Import",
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
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "EXPORT (${coffees.size} COFFEES)",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeePrimary,
                    letterSpacing = 0.6.sp
                )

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
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_save_json_file"),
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
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_save_csv_file"),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CoffeeText)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoffeePrimary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Save .CSV", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Button(
                    onClick = {
                        previewCustomFileContent = null
                        previewCustomFileName = null
                        showExportViewer = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_view_export_file"),
                    colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary)
                ) {
                    Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoffeeOnPrimary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Preview & Share File", color = CoffeeOnPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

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
                                Toast.makeText(context, "JSON copied (${coffees.size} coffees)", Toast.LENGTH_SHORT).show()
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
                                Toast.makeText(context, "CSV copied", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("btn_export_csv")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp), tint = CoffeeTextMuted)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Copy CSV", fontSize = 11.sp, color = CoffeeTextSecondary)
                    }
                }

                HorizontalDivider(color = CoffeeBorder.copy(alpha = 0.6f))

                Text(
                    text = "IMPORT",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeePrimary,
                    letterSpacing = 0.6.sp
                )

                OutlinedButton(
                    onClick = {
                        openFileLauncher.launch(arrayOf("application/json", "text/csv", "text/plain", "*/*"))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_pick_import_file"),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CoffeePrimary)
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoffeePrimary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Select File (.json / .csv)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                if (importedFileName != null) {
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
                                text = importedFileName ?: "",
                                color = CoffeePrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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

                OutlinedTextField(
                    value = rawImportText,
                    onValueChange = {
                        rawImportText = it
                        if (importedFileName != null && it != rawImportText) {
                            importedFileName = null
                        }
                    },
                    placeholder = { Text("Or paste JSON or CSV here…", color = CoffeeTextMuted, fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth().testTag("input_raw_import"),
                    minLines = 2,
                    maxLines = 4,
                    colors = coffeeTextFieldColors()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            scope.launch {
                                val res = repository.importData(rawImportText, ImportMode.MERGE)
                                if (res.isSuccess) {
                                    Toast.makeText(context, "Imported ${res.getOrNull()} coffees (Merged)", Toast.LENGTH_SHORT).show()
                                    onDataUpdated()
                                    onDismiss()
                                } else {
                                    Toast.makeText(context, "Import failed: ${res.exceptionOrNull()?.message}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_import_merge"),
                        colors = ButtonDefaults.buttonColors(containerColor = CoffeeSurfaceVariant)
                    ) {
                        Text("Merge", color = CoffeeText, fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = {
                            scope.launch {
                                val res = repository.importData(rawImportText, ImportMode.REPLACE)
                                if (res.isSuccess) {
                                    Toast.makeText(context, "Replaced with ${res.getOrNull()} coffees", Toast.LENGTH_SHORT).show()
                                    onDataUpdated()
                                    onDismiss()
                                } else {
                                    Toast.makeText(context, "Import failed: ${res.exceptionOrNull()?.message}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_import_replace"),
                        colors = ButtonDefaults.buttonColors(containerColor = CoffeePrimary)
                    ) {
                        Text("Replace All", color = CoffeeOnPrimary, fontWeight = FontWeight.Bold)
                    }
                }

                HorizontalDivider(color = CoffeeBorder.copy(alpha = 0.6f))

                Text(
                    text = "DUPLICATE CLEANUP",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = CoffeePrimary,
                    letterSpacing = 0.6.sp
                )

                OutlinedButton(
                    onClick = onScanDuplicateCoffees,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_export_import_merge_duplicates"),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, CoffeeBorder)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.MergeType,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = CoffeePrimary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Merge Duplicate Coffees", color = CoffeeText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                if (!mergeDuplicatesStatus.isNullOrBlank()) {
                    Text(
                        text = mergeDuplicatesStatus,
                        fontSize = 11.sp,
                        color = CoffeePrimary,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CoffeePrimary.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                            .padding(8.dp)
                            .testTag("text_merge_duplicates_status")
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("btn_close_export_import")
            ) {
                Text("Close", color = CoffeeTextSecondary)
            }
        }
    )

    if (showExportViewer) {
        ExportFileViewerDialog(
            coffees = coffees,
            roasters = roasters,
            repository = repository,
            initialFormat = "JSON",
            customContent = previewCustomFileContent,
            customTitle = previewCustomFileName?.let { "File Preview: $it" },
            onDismiss = { showExportViewer = false }
        )
    }
}
