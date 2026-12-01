package com.example.ui.dialogs

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.relation.CoffeeWithRecipes
import com.example.data.repository.CoffeeRepository
import com.example.ui.theme.CoffeeSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ExportFileViewerDialog(
    coffees: List<CoffeeWithRecipes>,
    roasters: List<RoasterEntity>,
    repository: CoffeeRepository,
    initialFormat: String = "JSON",
    customContent: String? = null,
    customTitle: String? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedFormat by remember { mutableStateOf(initialFormat) } // "JSON" or "CSV"
    var fileContent by remember { mutableStateOf(customContent ?: "") }
    var isLoading by remember { mutableStateOf(customContent == null) }
    var copiedToClipboard by remember { mutableStateOf(false) }
    var fileSearchQuery by remember { mutableStateOf("") }

    val dateStamp = remember {
        SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
    }

    val currentFileName by remember(selectedFormat, customTitle) {
        derivedStateOf {
            if (customTitle != null) {
                customTitle
            } else if (selectedFormat == "CSV") {
                "coffee_recipes_$dateStamp.csv"
            } else {
                "coffee_recipes_$dateStamp.json"
            }
        }
    }

    val currentMimeType by remember(selectedFormat) {
        derivedStateOf {
            if (selectedFormat == "CSV") "text/csv" else "application/json"
        }
    }

    // Generate export content when format changes (if not customContent)
    LaunchedEffect(selectedFormat, coffees, roasters) {
        if (customContent == null) {
            isLoading = true
            withContext(Dispatchers.IO) {
                fileContent = if (selectedFormat == "CSV") {
                    repository.exportToCSV(coffees)
                } else {
                    repository.exportToJSON(coffees, roasters)
                }
            }
            isLoading = false
            copiedToClipboard = false
        }
    }

    // Storage Access Framework CreateDocument launcher for real file saving
    val saveFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(currentMimeType)
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                    outputStream.write(fileContent.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "Saved file directly to device ✓", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to save file: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val lines = remember(fileContent) {
        if (fileContent.isEmpty()) emptyList() else fileContent.lines()
    }

    val filteredLineIndices = remember(lines, fileSearchQuery) {
        if (fileSearchQuery.isBlank()) {
            null
        } else {
            val q = fileSearchQuery.trim().lowercase()
            lines.mapIndexedNotNull { idx, line ->
                if (line.lowercase().contains(q)) idx else null
            }.toSet()
        }
    }

    val byteCount = remember(fileContent) { fileContent.toByteArray(Charsets.UTF_8).size }
    val formattedSize = remember(byteCount) {
        if (byteCount < 1024) "$byteCount B" else "%.1f KB".format(byteCount / 1024f)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth(0.95f)
            .fillMaxHeight(0.92f)
            .testTag("dialog_export_file_viewer"),
        containerColor = CoffeeSurface,
        title = {
            ExportFileViewerHeader(
                customTitle = customTitle,
                customContent = customContent,
                selectedFormat = selectedFormat,
                onSelectFormat = { selectedFormat = it },
                currentFileName = currentFileName,
                formattedSize = formattedSize,
                linesCount = lines.size,
                coffeesCount = coffees.size,
                onDismiss = onDismiss
            )
        },
        text = {
            ExportFileSearchAndContentViewer(
                fileSearchQuery = fileSearchQuery,
                onSearchQueryChange = { fileSearchQuery = it },
                isLoading = isLoading,
                lines = lines,
                filteredLineIndices = filteredLineIndices
            )
        },
        confirmButton = {
            ExportFileViewerConfirmButtons(
                copiedToClipboard = copiedToClipboard,
                onSaveAsFile = { saveFileLauncher.launch(currentFileName) },
                onShareFile = {
                    scope.launch {
                        try {
                            val cacheFile = File(context.cacheDir, currentFileName)
                            cacheFile.writeText(fileContent, Charsets.UTF_8)
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                cacheFile
                            )

                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = currentMimeType
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_SUBJECT, "Coffee Log Export - $currentFileName")
                                putExtra(Intent.EXTRA_TEXT, fileContent)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share $currentFileName"))
                        } catch (e: Exception) {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Coffee Log Export - $currentFileName")
                                putExtra(Intent.EXTRA_TEXT, fileContent)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share $currentFileName"))
                        }
                    }
                },
                onCopyText = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val clip = ClipData.newPlainText("Coffee Export", fileContent)
                    clipboard.setPrimaryClip(clip)
                    copiedToClipboard = true
                    Toast.makeText(context, "Copied file content to clipboard ✓", Toast.LENGTH_SHORT).show()
                },
                onDismiss = onDismiss
            )
        }
    )
}
